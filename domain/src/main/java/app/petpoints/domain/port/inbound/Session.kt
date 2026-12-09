package app.petpoints.domain.port.inbound

import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.Member
import app.petpoints.domain.model.UserId
import app.petpoints.domain.model.UserProfile

/**
 * Where the current user is in the app's lifecycle
 *
 * The UI simply renders one screen per state, so navigation during onboarding is entirely driven by data
 *
 * Loading -> NeedsProfile -> NeedsCouple -> WaitingForPartner -> Paired
 */
sealed interface Session {
    data object Loading : Session

    /** First launch, choose a name and a pet species */
    data class NeedsProfile(val userId: UserId) : Session

    /** Profile exists, create a couple or join one with a code */
    data class NeedsCouple(val profile: UserProfile) : Session

    /** Couple created, partner hasn't joined yet, show the invite code */
    data class WaitingForPartner(val profile: UserProfile, val couple: Couple) : Session

    /** Normal use */
    data class Paired(
        val profile: UserProfile,
        val couple: Couple,
        val me: Member,
        val partner: Member,
    ) : Session {
        val myBalance: Int get() = couple.balanceOf(me.id)
        val partnerBalance: Int get() = couple.balanceOf(partner.id)
    }
}
