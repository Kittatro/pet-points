package app.petpoints.infrastructure

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * The database layout as Kotlin, in one place. It must match supabase/schema.sql
 */

/** Table and function names
 * A typo here fails loudly instead of silently querying nothing
 */
internal object Db {
    const val PROFILES = "profiles"
    const val COUPLES = "couples"
    const val TRANSACTIONS = "transactions"
    const val REWARDS = "rewards"
    const val COUPONS = "coupons"

    // Database functions (called through `rpc`)
    const val APPLY_WRITES = "apply_writes"
    const val FIND_INVITE = "find_invite"

    // Column names used in filters and ordering
    const val ID = "id"
    const val COUPLE_ID = "couple_id"
    const val CREATED_AT = "created_at"
    const val REDEEMED_AT = "redeemed_at"
}

// profiles

@Serializable
internal data class ProfileRow(
    val id: String,
    @SerialName("display_name") val displayName: String = "",
    val species: String? = null,
    @SerialName("couple_id") val coupleId: String? = null,
)

// couples

/** A member as stored inside `couples.members` (keyed by user id) and sent in writes */
@Serializable
internal data class MemberRow(
    val id: String? = null, // only present in writes, the stored map uses the id as key
    @SerialName("display_name") val displayName: String = "",
    val species: String? = null,
)

@Serializable
internal data class CoupleRow(
    val id: String,
    @SerialName("invite_code") val inviteCode: String = "",
    @SerialName("member_ids") val memberIds: List<String> = emptyList(),
    val members: Map<String, MemberRow> = emptyMap(),
    val balances: Map<String, Int> = emptyMap(),
)

/** What find_invite() returns */
@Serializable
internal data class InviteRow(
    @SerialName("couple_id") val coupleId: String,
)

// couple data

@Serializable
internal data class TransactionRow(
    val id: String,
    @SerialName("owner_id") val ownerId: String? = null,
    @SerialName("pet_id") val petId: String,
    val amount: Int,
    val reason: String = "",
    val kind: String,
    @SerialName("created_at") val createdAt: String,
)

/** A pending change on a reward, stored as JSON in `rewards.pending` */
@Serializable
internal data class ProposalRow(
    val type: String,
    @SerialName("proposed_by") val proposedBy: String,
    @SerialName("proposed_at") val proposedAt: String,
    @SerialName("new_title") val newTitle: String? = null,
    @SerialName("new_description") val newDescription: String? = null,
    @SerialName("new_cost") val newCost: Int? = null,
)

@Serializable
internal data class RewardRow(
    val id: String,
    val title: String = "",
    val description: String = "",
    val cost: Int = 0,
    val approved: Boolean = false,
    val pending: ProposalRow? = null,
)

@Serializable
internal data class CouponRow(
    val id: String,
    @SerialName("reward_id") val rewardId: String = "",
    val title: String = "",
    val cost: Int = 0,
    @SerialName("pet_id") val petId: String,
    @SerialName("owner_id") val ownerId: String,
    val status: String,
    @SerialName("redeemed_at") val redeemedAt: String,
    @SerialName("fulfilled_at") val fulfilledAt: String? = null,
)