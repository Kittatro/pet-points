package app.petpoints.domain.port.outbound

import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.CoupleId
import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.Member
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.Reward
import app.petpoints.domain.model.UserId
import app.petpoints.domain.model.UserProfile

/**
 * OUTBOUND PORT – write side, using the Unit of Work pattern.
 *
 * Services describe ALL the changes of one business operation inside [run]; the adapter
 * commits them atomically (all or nothing). Example: redeeming a reward must both create
 * the coupon AND debit the balance – never one without the other.
 *
 * Usage from a service:
 * ```
 * unitOfWork.run {
 *     saveCoupon(coupleId, coupon)
 *     recordTransaction(coupleId, debit)
 * }
 * ```
 * (`WriteScope.() -> Unit` is a "lambda with receiver": inside the braces, `this` is the
 * WriteScope, so its methods can be called directly. Kotlin's builder idiom.)
 */
interface UnitOfWork {
    suspend fun run(block: WriteScope.() -> Unit)
}

/** The operations that can be grouped inside one atomic [UnitOfWork.run]. */
interface WriteScope {
    fun saveProfile(profile: UserProfile)

    /** Creates the couple document and registers its invite code */
    fun createCouple(couple: Couple)

    /** Adds the second partner and consumes the invite code */
    fun joinCouple(coupleId: CoupleId, member: Member, inviteCode: String)

    /** Updates the copy of a member's display data stored in the couple */
    fun updateMember(coupleId: CoupleId, member: Member)

    /** Appends to history AND applies [PointTransaction.amount] to the pet's balance */
    fun recordTransaction(coupleId: CoupleId, transaction: PointTransaction)

    fun saveReward(coupleId: CoupleId, reward: Reward)
    fun deleteReward(coupleId: CoupleId, rewardId: String)

    fun saveCoupon(coupleId: CoupleId, coupon: Coupon)
}
