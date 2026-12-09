package app.petpoints.domain.service

import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.CoupleId
import app.petpoints.domain.model.DomainException
import app.petpoints.domain.model.Member
import app.petpoints.domain.model.PetSpecies
import app.petpoints.domain.model.UserProfile
import app.petpoints.domain.port.inbound.PairingUseCase
import app.petpoints.domain.port.inbound.ProfileUseCase
import app.petpoints.domain.port.outbound.AuthPort
import app.petpoints.domain.port.outbound.CoupleRepository
import app.petpoints.domain.port.outbound.IdGenerator
import app.petpoints.domain.port.outbound.UnitOfWork
import app.petpoints.domain.port.outbound.UserProfileRepository

class ProfileService(
    private val auth: AuthPort,
    private val profiles: UserProfileRepository,
    private val unitOfWork: UnitOfWork,
) : ProfileUseCase {

    override suspend fun createProfile(displayName: String, species: PetSpecies) {
        val userId = auth.ensureSignedIn()
        val existing = profiles.get(userId)
        val profile = UserProfile(
            id = userId,
            displayName = Rules.name(displayName),
            species = species,
            coupleId = existing?.coupleId, // never lose an existing pairing
        )
        unitOfWork.run { saveProfile(profile) }
    }

    override suspend fun updateProfile(displayName: String, species: PetSpecies) {
        val userId = auth.ensureSignedIn()
        val profile = profiles.get(userId) ?: throw DomainException.NotFound("Profile")
        val updated = profile.copy(displayName = Rules.name(displayName), species = species)
        unitOfWork.run {
            saveProfile(updated)
            // Keep the copy shown to the partner in sync (same atomic commit)
            updated.coupleId?.let { updateMember(it, updated.toMember()) }
        }
    }
}

class PairingService(
    private val auth: AuthPort,
    private val profiles: UserProfileRepository,
    private val couples: CoupleRepository,
    private val unitOfWork: UnitOfWork,
    private val ids: IdGenerator,
) : PairingUseCase {

    override suspend fun createCouple(): String {
        val profile = requireUnpairedProfile()
        val couple = Couple(
            id = CoupleId(ids.newId()),
            inviteCode = ids.newInviteCode(),
            members = listOf(profile.toMember()),
            balances = mapOf(profile.id to 0),
        )
        val starterRewards = StarterRewards.create(ids)

        unitOfWork.run {
            createCouple(couple)
            saveProfile(profile.copy(coupleId = couple.id))
            starterRewards.forEach { saveReward(couple.id, it) }
        }
        return couple.inviteCode
    }

    override suspend fun joinCouple(inviteCode: String) {
        val profile = requireUnpairedProfile()
        val code = inviteCode.trim().uppercase()
        val invite = couples.findInvite(code) ?: throw DomainException.InvalidInviteCode()
        unitOfWork.run {
            joinCouple(invite.coupleId, profile.toMember(), code)
            saveProfile(profile.copy(coupleId = invite.coupleId))
        }
    }

    private suspend fun requireUnpairedProfile(): UserProfile {
        val profile = profiles.get(auth.ensureSignedIn()) ?: throw DomainException.NotFound("Profile")
        val coupleId = profile.coupleId ?: return profile
        val couple = couples.get(coupleId)
        if (couple?.member(profile.id) != null) throw DomainException.AlreadyPaired()
        return profile
    }
}

/** Extension function, adds a method to UserProfile without touching the model class */
internal fun UserProfile.toMember() = Member(id = id, displayName = displayName, species = species)
