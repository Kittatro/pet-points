package app.petpoints.domain.service

import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.CouponStatus
import app.petpoints.domain.model.DomainException
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.Reward
import app.petpoints.domain.model.RewardProposal
import app.petpoints.domain.model.TransactionKind
import app.petpoints.domain.port.inbound.RewardUseCase
import app.petpoints.domain.port.inbound.Session
import app.petpoints.domain.port.outbound.Clock
import app.petpoints.domain.port.outbound.IdGenerator
import app.petpoints.domain.port.outbound.RewardRepository
import app.petpoints.domain.port.outbound.UnitOfWork
import kotlinx.coroutines.flow.Flow

class RewardService(
    private val paired: PairedContext,
    private val rewards: RewardRepository,
    private val unitOfWork: UnitOfWork,
    private val ids: IdGenerator,
    private val clock: Clock,
) : RewardUseCase {

    override fun observeRewards(): Flow<List<Reward>> =
        paired.observe(whenNotPaired = emptyList()) { rewards.observeAll(it.couple.id) }

    override suspend fun proposeNewReward(title: String, description: String, cost: Int) {
        val session = paired.require()
        val reward = Reward(
            id = ids.newId(),
            title = Rules.title(title),
            description = Rules.description(description),
            cost = Rules.cost(cost),
            approved = false,
            pending = RewardProposal.Create(session.me.id, clock.now()),
        )
        unitOfWork.run { saveReward(session.couple.id, reward) }
    }

    override suspend fun proposeEdit(rewardId: String, title: String, description: String, cost: Int) {
        val session = paired.require()
        val reward = loadWithoutPendingChange(session, rewardId)
        val proposal = RewardProposal.Edit(
            proposedBy = session.me.id,
            proposedAt = clock.now(),
            newTitle = Rules.title(title),
            newDescription = Rules.description(description),
            newCost = Rules.cost(cost),
        )
        unitOfWork.run { saveReward(session.couple.id, reward.copy(pending = proposal)) }
    }

    override suspend fun proposeDeletion(rewardId: String) {
        val session = paired.require()
        val reward = loadWithoutPendingChange(session, rewardId)
        val proposal = RewardProposal.Delete(session.me.id, clock.now())
        unitOfWork.run { saveReward(session.couple.id, reward.copy(pending = proposal)) }
    }

    override suspend fun approve(rewardId: String) {
        val session = paired.require()
        val reward = load(session, rewardId)
        val proposal = reward.pending ?: throw DomainException.NotAllowed("There is nothing to approve.")
        if (proposal.proposedBy == session.me.id) {
            throw DomainException.NotAllowed("Your partner has to approve your own proposal.")
        }
        val coupleId = session.couple.id
        unitOfWork.run {
            when (proposal) {
                is RewardProposal.Create -> saveReward(coupleId, reward.copy(approved = true, pending = null))
                is RewardProposal.Edit -> saveReward(
                    coupleId,
                    reward.copy(
                        title = proposal.newTitle,
                        description = proposal.newDescription,
                        cost = proposal.newCost,
                        pending = null,
                    ),
                )
                is RewardProposal.Delete -> deleteReward(coupleId, reward.id)
            }
        }
    }

    override suspend fun reject(rewardId: String) {
        val session = paired.require()
        val reward = load(session, rewardId)
        val proposal = reward.pending ?: throw DomainException.NotAllowed("There is nothing to reject.")
        val coupleId = session.couple.id
        unitOfWork.run {
            when (proposal) {
                // A refused new reward simply never existed
                is RewardProposal.Create -> deleteReward(coupleId, reward.id)
                is RewardProposal.Edit, is RewardProposal.Delete -> saveReward(coupleId, reward.copy(pending = null))
            }
        }
    }

    override suspend fun redeem(rewardId: String) {
        val session = paired.require()
        val reward = load(session, rewardId)
        if (!reward.isRedeemable) throw DomainException.NotAllowed("This reward hasn't been approved yet.")
        if (session.myBalance < reward.cost) throw DomainException.NotEnoughPoints(reward.cost, session.myBalance)

        val now = clock.now()
        val coupon = Coupon(
            id = ids.newId(),
            rewardId = reward.id,
            title = reward.title,
            cost = reward.cost,
            petId = session.me.id,
            ownerId = session.partner.id,
            status = CouponStatus.OPEN,
            redeemedAt = now,
            fulfilledAt = null,
        )
        val debit = PointTransaction(
            id = ids.newId(),
            ownerId = null,
            petId = session.me.id,
            amount = -reward.cost,
            reason = "Redeemed: ${reward.title}",
            kind = TransactionKind.REWARD_REDEEMED,
            createdAt = now,
        )
        // Coupon and debit are committed together or not at all
        unitOfWork.run {
            saveCoupon(session.couple.id, coupon)
            recordTransaction(session.couple.id, debit)
        }
    }

    private suspend fun load(session: Session.Paired, rewardId: String): Reward =
        rewards.get(session.couple.id, rewardId) ?: throw DomainException.NotFound("Reward")

    private suspend fun loadWithoutPendingChange(session: Session.Paired, rewardId: String): Reward {
        val reward = load(session, rewardId)
        if (!reward.approved || reward.pending != null) {
            throw DomainException.NotAllowed("A change is already waiting for approval on this reward.")
        }
        return reward
    }
}
