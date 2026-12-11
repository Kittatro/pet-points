package app.petpoints.infrastructure

import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.CoupleId
import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.Invite
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.Reward
import app.petpoints.domain.model.UserId
import app.petpoints.domain.model.UserProfile
import app.petpoints.domain.port.outbound.CoupleRepository
import app.petpoints.domain.port.outbound.CouponRepository
import app.petpoints.domain.port.outbound.LedgerRepository
import app.petpoints.domain.port.outbound.RewardRepository
import app.petpoints.domain.port.outbound.UserProfileRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.shareIn
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private const val LIST_LIMIT = 50L
private const val HISTORY_LIMIT = 100

@Singleton
class SupabaseUserProfileRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val signals: RealtimeSignals,
) : UserProfileRepository {

    override fun observe(id: UserId): Flow<UserProfile?> = liveQuery(signals.profile(id.value)) { get(id) }

    override suspend fun get(id: UserId): UserProfile? =
        supabase.from(Db.PROFILES)
            .select { filter { eq(Db.ID, id.value) } }
            .decodeSingleOrNull<ProfileRow>()
            ?.toDomain()
}

@Singleton
class SupabaseCoupleRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val signals: RealtimeSignals,
) : CoupleRepository {

    override fun observe(id: CoupleId): Flow<Couple?> {
        val me = supabase.auth.currentUserOrNull()?.id
        val signal = if (me == null) signals.couple(id.value) else merge(signals.couple(id.value), signals.profile(me))
        return liveQuery(signal) { get(id) }
    }

    override suspend fun get(id: CoupleId): Couple? =
        supabase.from(Db.COUPLES)
            .select { filter { eq(Db.ID, id.value) } }
            .decodeSingleOrNull<CoupleRow>()
            ?.toDomain()

    /** Codes can't be listed, only looked up one at a time through a database function */
    override suspend fun findInvite(code: String): Invite? {
        if (code.isBlank()) return null
        return supabase.postgrest
            .rpc(Db.FIND_INVITE, buildJsonObject { put("invite_code", code) })
            .decodeList<InviteRow>()
            .firstOrNull()
            ?.toDomain()
    }
}

/**
 * History is watched by many places at once (Home shows 3 lines, widgets 5, the notifier
 * 20, the History page 100...). One shared live query per couple reads the 100 latest
 * entries, and each caller takes the first `limit`
 * It stops 5 s after the last watcher
 */
@Singleton
class SupabaseLedgerRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val signals: RealtimeSignals,
) : LedgerRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val shared = ConcurrentHashMap<CoupleId, Flow<List<PointTransaction>>>()

    override fun observeHistory(coupleId: CoupleId, limit: Int): Flow<List<PointTransaction>> =
        shared.getOrPut(coupleId) {
            liveQuery(signals.couple(coupleId.value)) {
                supabase.from(Db.TRANSACTIONS)
                    .select {
                        filter { eq(Db.COUPLE_ID, coupleId.value) }
                        order(Db.CREATED_AT, Order.DESCENDING)
                        limit(HISTORY_LIMIT.toLong())
                    }
                    .decodeList<TransactionRow>()
                    .map { it.toDomain() }
            }.shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)
        }.map { it.take(limit) }
}

@Singleton
class SupabaseRewardRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val signals: RealtimeSignals,
) : RewardRepository {

    override fun observeAll(coupleId: CoupleId): Flow<List<Reward>> =
        liveQuery(signals.couple(coupleId.value)) {
            supabase.from(Db.REWARDS)
                .select { filter { eq(Db.COUPLE_ID, coupleId.value) } }
                .decodeList<RewardRow>()
                .map { it.toDomain() }
                .sortedBy { it.cost }
        }

    override suspend fun get(coupleId: CoupleId, rewardId: String): Reward? =
        supabase.from(Db.REWARDS)
            .select {
                filter {
                    eq(Db.COUPLE_ID, coupleId.value)
                    eq(Db.ID, rewardId)
                }
            }
            .decodeSingleOrNull<RewardRow>()
            ?.toDomain()
}

@Singleton
class SupabaseCouponRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val signals: RealtimeSignals,
) : CouponRepository {

    override fun observeAll(coupleId: CoupleId): Flow<List<Coupon>> =
        liveQuery(signals.couple(coupleId.value)) {
            supabase.from(Db.COUPONS)
                .select {
                    filter { eq(Db.COUPLE_ID, coupleId.value) }
                    order(Db.REDEEMED_AT, Order.DESCENDING)
                    limit(LIST_LIMIT)
                }
                .decodeList<CouponRow>()
                .map { it.toDomain() }
        }

    override suspend fun get(coupleId: CoupleId, couponId: String): Coupon? =
        supabase.from(Db.COUPONS)
            .select {
                filter {
                    eq(Db.COUPLE_ID, coupleId.value)
                    eq(Db.ID, couponId)
                }
            }
            .decodeSingleOrNull<CouponRow>()
            ?.toDomain()
}