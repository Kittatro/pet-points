package app.petpoints.domain.model

import java.time.Instant

/** Why a balance changed */
enum class TransactionKind {
    /** The owner gave (+) or removed (-) points by hand, with a reason */
    GIFT,

    /** The pet spent points to redeem a reward (always negative) */
    REWARD_REDEEMED;

    companion object {
        fun fromStorage(raw: String?): TransactionKind = entries.firstOrNull { it.name == raw } ?: GIFT
    }
}

/**
 * One line of the points history, immutable, history is never edited
 *
 * @property ownerId who caused the change. null for REWARD_REDEEMED (the pet spent its own points)
 * @property petId whose balance changed
 * @property amount signed delta applied to the pet's balance
 */
data class PointTransaction(
    val id: String,
    val ownerId: UserId?,
    val petId: UserId,
    val amount: Int,
    val reason: String,
    val kind: TransactionKind,
    val createdAt: Instant,
)
