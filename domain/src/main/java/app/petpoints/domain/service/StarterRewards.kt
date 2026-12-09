package app.petpoints.domain.service

import app.petpoints.domain.model.Reward
import app.petpoints.domain.port.outbound.IdGenerator

/**
 * The rewards every new couple starts with, to give ideas
 */
internal object StarterRewards {

    private val templates = listOf(
        Triple("A sweet kiss", "The passionate kind.", 10),
        Triple("Cuddle session", "Ten minutes of cuddles, phones away.", 50),
        Triple("Back rubs", "Proper ones, not the usual 10 sec sessions...", 150),
        Triple("You pick the movie", "And the snacks :)", 300),
        Triple("Surprise date", "Your partner plans a whole date for you!", 500),
    )

    fun create(ids: IdGenerator): List<Reward> =
        templates.map { (title, description, cost) ->
            Reward(
                id = ids.newId(),
                title = title,
                description = description,
                cost = cost,
                approved = true,
                pending = null,
            )
        }
}
