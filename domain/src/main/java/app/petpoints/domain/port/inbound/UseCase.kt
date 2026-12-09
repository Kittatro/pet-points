package app.petpoints.domain.port.inbound

import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.PetSpecies
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.Reward
import kotlinx.coroutines.flow.Flow

interface SessionUseCase {
    /** Live session state, drives onboarding and gives the Paired context */
    fun observeSession(): Flow<Session>
}

interface ProfileUseCase {
    suspend fun createProfile(displayName: String, species: PetSpecies)
    suspend fun updateProfile(displayName: String, species: PetSpecies, avatarColor: Int?)
}

interface PairingUseCase {
    /** Creates a couple with starter rewards, returns the invite code to share */
    suspend fun createCouple(): String

    /** Joins with an invite code */
    suspend fun joinCouple(inviteCode: String)
}

interface PointsUseCase {
    /**
     * Gives or removes points to/from my partner
     */
    suspend fun givePointsToPartner(amount: Int, reason: String)

    /** Shared history of both balances, most recent first */
    fun observeHistory(limit: Int = 100): Flow<List<PointTransaction>>
}

interface RewardUseCase {
    fun observeRewards(): Flow<List<Reward>>

    suspend fun proposeNewReward(title: String, description: String, cost: Int)
    suspend fun proposeEdit(rewardId: String, title: String, description: String, cost: Int)
    suspend fun proposeDeletion(rewardId: String)

    suspend fun approve(rewardId: String)

    suspend fun reject(rewardId: String)

    suspend fun redeem(rewardId: String)
}

interface CouponUseCase {
    fun observeCoupons(): Flow<List<Coupon>>

    suspend fun fulfill(couponId: String)
}
