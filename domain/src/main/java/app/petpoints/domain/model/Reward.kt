package app.petpoints.domain.model

import java.time.Instant

/**
 * A reward in the shared shop
 *
 * Rewards are shared and must be agreed on by BOTH partners. Every creation, edit or
 * deletion starts as a [RewardProposal] and is only applied once the other partner
 * approves it
 *
 * @property approved false while the reward itself is still a creation proposal
 * @property pending the change waiting for approval, if any (at most one at a time)
 */
data class Reward(
    val id: String,
    val title: String,
    val description: String,
    val cost: Int,
    val approved: Boolean,
    val pending: RewardProposal?,
) {
    /** Only approved rewards can be redeemed */
    val isRedeemable: Boolean get() = approved
}

/** A change to the shop waiting for the partner's approval */
sealed interface RewardProposal {
    val proposedBy: UserId
    val proposedAt: Instant

    /** The reward itself is new and not yet agreed */
    data class Create(
        override val proposedBy: UserId,
        override val proposedAt: Instant,
    ) : RewardProposal

    /** New terms for an existing reward */
    data class Edit(
        override val proposedBy: UserId,
        override val proposedAt: Instant,
        val newTitle: String,
        val newDescription: String,
        val newCost: Int,
    ) : RewardProposal

    /** Remove the reward from the shop */
    data class Delete(
        override val proposedBy: UserId,
        override val proposedAt: Instant,
    ) : RewardProposal
}
