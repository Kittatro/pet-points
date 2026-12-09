package app.petpoints.domain.port.outbound

import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.CoupleId
import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.Invite
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.Reward
import app.petpoints.domain.model.UserId
import app.petpoints.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

/*
 * Conventions:
 *  - `observe*` returns a Flow that emits the current value, then every change
 *    (the backend pushes updates live, which is what makes the app "realtime")
 *  - `get*` is a one-shot read used to validate business rules before writing
 */

interface UserProfileRepository {
    fun observe(id: UserId): Flow<UserProfile?>
    suspend fun get(id: UserId): UserProfile?
}

interface CoupleRepository {
    fun observe(id: CoupleId): Flow<Couple?>
    suspend fun get(id: CoupleId): Couple?

    /** Resolves an invite or reconnect code, or null if it doesn't exist (anymore) */
    suspend fun findInvite(code: String): Invite?
}

interface LedgerRepository {
    /** Most recent transactions first */
    fun observeHistory(coupleId: CoupleId, limit: Int): Flow<List<PointTransaction>>
}

interface RewardRepository {
    fun observeAll(coupleId: CoupleId): Flow<List<Reward>>
    suspend fun get(coupleId: CoupleId, rewardId: String): Reward?
}

interface CouponRepository {
    fun observeAll(coupleId: CoupleId): Flow<List<Coupon>>
    suspend fun get(coupleId: CoupleId, couponId: String): Coupon?
}
