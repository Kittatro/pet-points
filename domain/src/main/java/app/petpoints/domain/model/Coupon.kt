package app.petpoints.domain.model

import java.time.Instant

enum class CouponStatus {
    /** Redeemed by the pet, waiting for the owner to honour it whenever they choose */
    OPEN,

    /** The owner honoured it */
    FULFILLED;

    companion object {
        fun fromStorage(raw: String?): CouponStatus = entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

/**
 * What a pet gets after spending points on a reward
 *
 * The reward's title/cost are copied (snapshot) so the coupon stays meaningful even
 * if the reward is later edited or deleted
 *
 * @property petId who redeemed it
 * @property ownerId who owes it
 */
data class Coupon(
    val id: String,
    val rewardId: String,
    val title: String,
    val cost: Int,
    val petId: UserId,
    val ownerId: UserId,
    val status: CouponStatus,
    val redeemedAt: Instant,
    val fulfilledAt: Instant?,
)
