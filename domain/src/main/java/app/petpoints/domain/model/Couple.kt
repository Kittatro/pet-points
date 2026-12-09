package app.petpoints.domain.model

/**
 * A user's own profile, created during onboarding (before pairing)
 *
 * @property coupleId null until the user has created or joined a couple
 */
data class UserProfile(val id: UserId, val displayName: String, val species: PetSpecies, val coupleId: CoupleId?)

/**
 * The public view of a user inside a couple (a copy of the profile's display data)
 */
data class Member(val id: UserId, val displayName: String, val species: PetSpecies)

/**
 * Aggregate root of the shared space between two partners
 *
 * Each member has ONE balance
 * Their partner is the only one who can add or remove points to it
 *
 * @property inviteCode short code the first member shares so the partner can join
 * @property balances pet points per member
 */
data class Couple(
    val id: CoupleId,
    val inviteCode: String,
    val members: List<Member>,
    val balances: Map<UserId, Int>,
) {
    /** True once both partners have joined */
    val isComplete: Boolean get() = members.size == MAX_MEMBERS

    fun member(id: UserId): Member? = members.firstOrNull { it.id == id }

    /** The other person in the couple, or null while waiting for them to join */
    fun partnerOf(id: UserId): Member? = members.firstOrNull { it.id != id }

    fun balanceOf(id: UserId): Int = balances[id] ?: 0

    companion object { const val MAX_MEMBERS = 2 }
}

/**
 * What an invite code points to
 */
data class Invite(val coupleId: CoupleId)
