package app.petpoints.domain.service

import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.DomainException
import app.petpoints.domain.model.UserProfile
import app.petpoints.domain.port.inbound.Session
import app.petpoints.domain.port.inbound.SessionUseCase
import app.petpoints.domain.port.outbound.AuthPort
import app.petpoints.domain.port.outbound.CoupleRepository
import app.petpoints.domain.port.outbound.UserProfileRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Computes the live [Session] by combining who I am (auth) -> my profile -> my couple
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionService(
    private val auth: AuthPort,
    private val profiles: UserProfileRepository,
    private val couples: CoupleRepository,
) : SessionUseCase {
    override fun observeSession(): Flow<Session> =
        auth.observeUserId().flatMapLatest { userId ->
            profiles.observe(userId).flatMapLatest { profile ->
                val coupleId = profile?.coupleId
                when {
                    profile == null -> flowOf(Session.NeedsProfile(userId))
                    coupleId == null -> flowOf(Session.NeedsCouple(profile))
                    else -> couples.observe(coupleId).map { couple -> toSession(profile, couple) }
                }
            }
        }.onStart { emit(Session.Loading) }.distinctUntilChanged()

    private fun toSession(profile: UserProfile, couple: Couple?): Session {
        if (couple == null) return Session.NeedsCouple(profile)
        val me = couple.member(profile.id) ?: return Session.NeedsCouple(profile)
        val partner = couple.partnerOf(profile.id) ?: return Session.WaitingForPartner(profile, couple)
        return Session.Paired(profile, couple, me, partner)
    }
}


/**
 * Small helper shared by the feature services, gives them the paired context without each one re-implementing the lookup
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PairedContext(private val sessions: SessionUseCase) {

    /** One-shot, the current paired session, or [DomainException.NotPaired] */
    suspend fun require(): Session.Paired =
        sessions.observeSession().first { it !is Session.Loading } as? Session.Paired
            ?: throw DomainException.NotPaired()

    /**
     * Runs [block] against the current couple and re-subscribes only when the couple
     * itself changes
     *
     * Emits [whenNotPaired] otherwise
     */
    fun <T> observe(whenNotPaired: T, block: (Session.Paired) -> Flow<T>): Flow<T> =
        sessions.observeSession()
            .filter { it !is Session.Loading }
            .map { it as? Session.Paired }
            .distinctUntilChangedBy { it?.couple?.id }
            .flatMapLatest { paired -> if (paired == null) flowOf(whenNotPaired) else block(paired) }
}