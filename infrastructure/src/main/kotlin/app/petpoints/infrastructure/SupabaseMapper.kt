package app.petpoints.infrastructure

import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.CouponStatus
import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.CoupleId
import app.petpoints.domain.model.Invite
import app.petpoints.domain.model.Member
import app.petpoints.domain.model.PetSpecies
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.Reward
import app.petpoints.domain.model.RewardProposal
import app.petpoints.domain.model.TransactionKind
import app.petpoints.domain.model.UserId
import app.petpoints.domain.model.UserProfile
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.OffsetDateTime

/**
 * One JSON configuration for reads AND writes
 *  - ignoreUnknownKeys: rows carry columns we don't map (couple_id, version...)
 *  - encodeDefaults: always send every field, even "" or null, so the database never has to guess what a missing key meant
 */
internal val DbJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

// Time

/** Postgres sends "2026-12-09T10:00:00.123456+00:00", OffsetDateTime reads every variant */
internal fun String.toInstant(): Instant = runCatching { OffsetDateTime.parse(this).toInstant() }
    .recoverCatching { Instant.parse(this) }
    .getOrDefault(Instant.EPOCH)

internal fun Instant.toDb(): String = toString() // ISO-8601 in UTC, e.g. 2026-12-09T10:00:00Z

// Profiles

internal fun ProfileRow.toDomain() = UserProfile(
    id = UserId(id),
    displayName = displayName,
    species = PetSpecies.fromStorage(species),
    coupleId = coupleId?.let(::CoupleId),
)

internal fun UserProfile.toRow() = ProfileRow(
    id = id.value,
    displayName = displayName,
    species = species.name,
    coupleId = coupleId?.value,
)

// Couples

internal fun Member.toRow() = MemberRow(
    id = id.value,
    displayName = displayName,
    species = species.name,
)

internal fun CoupleRow.toDomain(): Couple = Couple(
    id = CoupleId(id),
    inviteCode = inviteCode,
    // member_ids keeps the order (creator first), `members` holds the details
    members = memberIds.mapNotNull { uid ->
        val m = members[uid] ?: return@mapNotNull null
        Member(
            id = UserId(uid),
            displayName = m.displayName.ifEmpty { "?" },
            species = PetSpecies.fromStorage(m.species),
        )
    },
    balances = memberIds.associate { UserId(it) to (balances[it] ?: 0) },
)

internal fun InviteRow.toDomain(): Invite = Invite(CoupleId(coupleId))

// Transactions

internal fun TransactionRow.toDomain() = PointTransaction(
    id = id,
    ownerId = ownerId?.let(::UserId),
    petId = UserId(petId),
    amount = amount,
    reason = reason,
    kind = TransactionKind.fromStorage(kind),
    createdAt = createdAt.toInstant(),
)

internal fun PointTransaction.toRow() = TransactionRow(
    id = id,
    ownerId = ownerId?.value,
    petId = petId.value,
    amount = amount,
    reason = reason,
    kind = kind.name,
    createdAt = createdAt.toDb(),
)

// Rewards

private const val CREATE = "CREATE"
private const val EDIT = "EDIT"
private const val DELETE = "DELETE"

internal fun RewardRow.toDomain() = Reward(
    id = id,
    title = title,
    description = description,
    cost = cost,
    approved = approved,
    pending = pending?.toDomain(),
)

private fun ProposalRow.toDomain(): RewardProposal? {
    val by = UserId(proposedBy)
    val at = proposedAt.toInstant()
    return when (type) {
        CREATE -> RewardProposal.Create(by, at)
        DELETE -> RewardProposal.Delete(by, at)
        EDIT -> RewardProposal.Edit(
            proposedBy = by,
            proposedAt = at,
            newTitle = newTitle.orEmpty(),
            newDescription = newDescription.orEmpty(),
            newCost = newCost ?: 0,
        )
        else -> null
    }
}

internal fun Reward.toRow() = RewardRow(
    id = id,
    title = title,
    description = description,
    cost = cost,
    approved = approved,
    pending = pending?.toRow(),
)

private fun RewardProposal.toRow(): ProposalRow = when (this) {
    is RewardProposal.Create -> ProposalRow(CREATE, proposedBy.value, proposedAt.toDb())
    is RewardProposal.Delete -> ProposalRow(DELETE, proposedBy.value, proposedAt.toDb())
    is RewardProposal.Edit -> ProposalRow(
        type = EDIT,
        proposedBy = proposedBy.value,
        proposedAt = proposedAt.toDb(),
        newTitle = newTitle,
        newDescription = newDescription,
        newCost = newCost,
    )
}

// Coupons

internal fun CouponRow.toDomain() = Coupon(
    id = id,
    rewardId = rewardId,
    title = title,
    cost = cost,
    petId = UserId(petId),
    ownerId = UserId(ownerId),
    status = CouponStatus.fromStorage(status),
    redeemedAt = redeemedAt.toInstant(),
    fulfilledAt = fulfilledAt?.toInstant(),
)

internal fun Coupon.toRow() = CouponRow(
    id = id,
    rewardId = rewardId,
    title = title,
    cost = cost,
    petId = petId.value,
    ownerId = ownerId.value,
    status = status.name,
    redeemedAt = redeemedAt.toDb(),
    fulfilledAt = fulfilledAt?.toDb(),
)