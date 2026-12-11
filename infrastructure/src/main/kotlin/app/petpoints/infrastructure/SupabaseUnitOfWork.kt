package app.petpoints.infrastructure

import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.CoupleId
import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.DomainException
import app.petpoints.domain.model.Member
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.Reward
import app.petpoints.domain.model.UserProfile
import app.petpoints.domain.port.outbound.UnitOfWork
import app.petpoints.domain.port.outbound.WriteScope
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SupabaseUnitOfWork @Inject constructor(
    private val supabase: SupabaseClient,
) : UnitOfWork {

    override suspend fun run(block: WriteScope.() -> Unit) {
        val operations = SupabaseWriteScope().apply(block).operations
        if (operations.isEmpty()) return
        try {
            supabase.postgrest.rpc(Db.APPLY_WRITES, buildJsonObject { put("ops", JsonArray(operations)) })
        } catch (e: PostgrestRestException) {
            // 42501 = a check in apply_writes refused the write and shows its message as-is
            if (e.code == INSUFFICIENT_PRIVILEGE) throw DomainException.NotAllowed(e.error)
            throw e
        }
    }

    private companion object {
        const val INSUFFICIENT_PRIVILEGE = "42501"
    }
}

/** Translates each domain write into one `{"op": ..., "data": {...}}` entry */
private class SupabaseWriteScope : WriteScope {

    val operations = mutableListOf<JsonElement>()

    private fun add(op: String, data: JsonObjectBuilder.() -> Unit) {
        operations += buildJsonObject {
            put("op", op)
            put("data", buildJsonObject(data))
        }
    }

    private inline fun <reified T> json(value: T): JsonElement = DbJson.encodeToJsonElement(value)

    override fun saveProfile(profile: UserProfile) =
        add("save_profile") { (json(profile.toRow()) as JsonObject).forEach { [k, v] -> put(k, v) } }

    override fun createCouple(couple: Couple) = add("create_couple") {
        put("couple_id", couple.id.value)
        put("invite_code", couple.inviteCode)
        // A couple is always created by its first (and, for now, only) member
        put("member", json(couple.members.single().toRow()))
    }

    override fun joinCouple(coupleId: CoupleId, member: Member, inviteCode: String) = add("join_couple") {
        put("couple_id", coupleId.value)
        put("invite_code", inviteCode)
        put("member", json(member.toRow()))
    }

    override fun updateMember(coupleId: CoupleId, member: Member) = add("update_member") {
        put("couple_id", coupleId.value)
        put("member", json(member.toRow()))
    }

    override fun recordTransaction(coupleId: CoupleId, transaction: PointTransaction) = add("record_transaction") {
        put("couple_id", coupleId.value)
        put("transaction", json(transaction.toRow()))
    }

    override fun saveReward(coupleId: CoupleId, reward: Reward) = add("save_reward") {
        put("couple_id", coupleId.value)
        put("reward", json(reward.toRow()))
    }

    override fun deleteReward(coupleId: CoupleId, rewardId: String) = add("delete_reward") {
        put("couple_id", coupleId.value)
        put("reward_id", rewardId)
    }

    override fun saveCoupon(coupleId: CoupleId, coupon: Coupon) = add("save_coupon") {
        put("couple_id", coupleId.value)
        put("coupon", json(coupon.toRow()))
    }
}