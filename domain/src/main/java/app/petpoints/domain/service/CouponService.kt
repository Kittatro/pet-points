package app.petpoints.domain.service

import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.CouponStatus
import app.petpoints.domain.model.DomainException
import app.petpoints.domain.port.inbound.CouponUseCase
import app.petpoints.domain.port.outbound.Clock
import app.petpoints.domain.port.outbound.CouponRepository
import app.petpoints.domain.port.outbound.UnitOfWork
import kotlinx.coroutines.flow.Flow

class CouponService(
    private val paired: PairedContext,
    private val coupons: CouponRepository,
    private val unitOfWork: UnitOfWork,
    private val clock: Clock,
) : CouponUseCase {

    override fun observeCoupons(): Flow<List<Coupon>> =
        paired.observe(whenNotPaired = emptyList()) { coupons.observeAll(it.couple.id) }

    override suspend fun fulfill(couponId: String) {
        val session = paired.require()
        val coupon = coupons.get(session.couple.id, couponId) ?: throw DomainException.NotFound("Coupon")
        if (coupon.ownerId != session.me.id) {
            throw DomainException.NotAllowed("Only the person who owes this coupon can mark it as fulfilled.")
        }
        if (coupon.status == CouponStatus.FULFILLED) return // tapping twice is harmless
        val fulfilled = coupon.copy(status = CouponStatus.FULFILLED, fulfilledAt = clock.now())
        unitOfWork.run { saveCoupon(session.couple.id, fulfilled) }
    }
}
