package app.petpoints.infrastructure.di

import app.petpoints.infrastructure.BuildConfig
import app.petpoints.infrastructure.DbJson
import app.petpoints.infrastructure.RandomIdGenerator
import app.petpoints.infrastructure.SupabaseAuthAdapter
import app.petpoints.infrastructure.SupabaseCoupleRepository
import app.petpoints.infrastructure.SupabaseCouponRepository
import app.petpoints.infrastructure.SupabaseLedgerRepository
import app.petpoints.infrastructure.SupabaseRewardRepository
import app.petpoints.infrastructure.SupabaseUnitOfWork
import app.petpoints.infrastructure.SupabaseUserProfileRepository
import app.petpoints.domain.port.outbound.AuthPort
import app.petpoints.domain.port.outbound.Clock
import app.petpoints.domain.port.outbound.CoupleRepository
import app.petpoints.domain.port.outbound.CouponRepository
import app.petpoints.domain.port.outbound.IdGenerator
import app.petpoints.domain.port.outbound.LedgerRepository
import app.petpoints.domain.port.outbound.RewardRepository
import app.petpoints.domain.port.outbound.UnitOfWork
import app.petpoints.domain.port.outbound.UserProfileRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import java.time.Instant
import javax.inject.Singleton

/**
 * Hilt module = "which implementation for which interface" (like Spring @Configuration).
 *
 * `@Binds` maps a port to its Supabase adapter. To swap the backend, write another module
 * binding the same ports to different adapters: nothing in the domain or the UI changes
 * (Open/Closed + Dependency Inversion).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SupabaseAdapterModule {

    @Binds abstract fun authPort(impl: SupabaseAuthAdapter): AuthPort
    @Binds abstract fun idGenerator(impl: RandomIdGenerator): IdGenerator
    @Binds abstract fun unitOfWork(impl: SupabaseUnitOfWork): UnitOfWork
    @Binds abstract fun profiles(impl: SupabaseUserProfileRepository): UserProfileRepository
    @Binds abstract fun couples(impl: SupabaseCoupleRepository): CoupleRepository
    @Binds abstract fun ledger(impl: SupabaseLedgerRepository): LedgerRepository
    @Binds abstract fun rewards(impl: SupabaseRewardRepository): RewardRepository
    @Binds abstract fun coupons(impl: SupabaseCouponRepository): CouponRepository

    companion object {
        /**
         * The one client for the whole app. URL and key come from `local.properties`
         * (see README): the "anon" key is public by design, the database's row level
         * security is what protects the data.
         */
        @Provides @Singleton
        fun supabase(): SupabaseClient {
            check(BuildConfig.SUPABASE_URL.isNotBlank()) {
                "Supabase isn't configured: add supabase.url and supabase.anonKey to local.properties (see README)."
            }
            return createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) {
                defaultSerializer = KotlinXSerializer(DbJson)
                install(Auth)
                install(Postgrest)
                install(Realtime)
            }
        }

        @Provides
        fun clock(): Clock = Clock { Instant.now() }
    }
}