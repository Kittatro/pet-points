package app.petpoints.di

import app.petpoints.domain.port.inbound.CouponUseCase
import app.petpoints.domain.port.inbound.PairingUseCase
import app.petpoints.domain.port.inbound.PointsUseCase
import app.petpoints.domain.port.inbound.ProfileUseCase
import app.petpoints.domain.port.inbound.RewardUseCase
import app.petpoints.domain.port.inbound.SessionUseCase
import app.petpoints.domain.port.outbound.AuthPort
import app.petpoints.domain.port.outbound.Clock
import app.petpoints.domain.port.outbound.CoupleRepository
import app.petpoints.domain.port.outbound.CouponRepository
import app.petpoints.domain.port.outbound.IdGenerator
import app.petpoints.domain.port.outbound.LedgerRepository
import app.petpoints.domain.port.outbound.RewardRepository
import app.petpoints.domain.port.outbound.UnitOfWork
import app.petpoints.domain.port.outbound.UserProfileRepository
import app.petpoints.domain.service.CouponService
import app.petpoints.domain.service.PairedContext
import app.petpoints.domain.service.PairingService
import app.petpoints.domain.service.PointsService
import app.petpoints.domain.service.ProfileService
import app.petpoints.domain.service.RewardService
import app.petpoints.domain.service.SessionService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Composition root for the domain
 *
 * The domain classes have no DI annotations at all (they stay framework-free), so we
 * construct them by hand here and expose them ONLY through their inbound-port
 * interfaces
 *
 * ViewModels depend on `PointsUseCase`, never on `PointsService`
 *
 * Outbound ports come from SupabaseAdapterModule
 */
@Module
@InstallIn(SingletonComponent::class)
object DomainModule {

    @Provides @Singleton
    fun sessionUseCase(auth: AuthPort, profiles: UserProfileRepository, couples: CoupleRepository): SessionUseCase =
        SessionService(auth, profiles, couples)

    @Provides @Singleton
    fun pairedContext(sessions: SessionUseCase): PairedContext = PairedContext(sessions)

    @Provides @Singleton
    fun profileUseCase(auth: AuthPort, profiles: UserProfileRepository, uow: UnitOfWork): ProfileUseCase =
        ProfileService(auth, profiles, uow)

    @Provides @Singleton
    fun pairingUseCase(
        auth: AuthPort,
        profiles: UserProfileRepository,
        couples: CoupleRepository,
        uow: UnitOfWork,
        ids: IdGenerator,
    ): PairingUseCase = PairingService(auth, profiles, couples, uow, ids)

    @Provides @Singleton
    fun pointsUseCase(
        paired: PairedContext,
        ledger: LedgerRepository,
        uow: UnitOfWork,
        ids: IdGenerator,
        clock: Clock,
    ): PointsUseCase = PointsService(paired, ledger, uow, ids, clock)

    @Provides @Singleton
    fun rewardUseCase(
        paired: PairedContext,
        rewards: RewardRepository,
        uow: UnitOfWork,
        ids: IdGenerator,
        clock: Clock,
    ): RewardUseCase = RewardService(paired, rewards, uow, ids, clock)

    @Provides @Singleton
    fun couponUseCase(paired: PairedContext, coupons: CouponRepository, uow: UnitOfWork, clock: Clock): CouponUseCase =
        CouponService(paired, coupons, uow, clock)
}