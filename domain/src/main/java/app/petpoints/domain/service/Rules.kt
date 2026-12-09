package app.petpoints.domain.service

import app.petpoints.domain.model.DomainException

/**
 * Input validation shared by all services
 *
 * Each function returns the cleaned value or throws [DomainException.InvalidInput]
 */
internal object Rules {
    const val MAX_POINTS = 1_000

    /**
     * Points are given in fixed steps, matching the four illustrated stars (+/- 1, 10, 50, 100)
     * Applies to gifts, presets and requests, reward costs can be anything
     */
    val ALLOWED_AMOUNTS = setOf(1, 10, 50, 100)
    const val MAX_NAME = 30
    const val MAX_TEXT = 120

    fun name(raw: String): String = text(raw, "Name", MAX_NAME)

    fun reason(raw: String): String = text(raw, "Reason", MAX_TEXT)

    fun title(raw: String): String = text(raw, "Title", MAX_TEXT)

    /** Description is optional, so blank is fine */
    fun description(raw: String): String {
        val clean = raw.trim()
        if (clean.length > MAX_TEXT * 2) invalid("Description is too long.")
        return clean
    }

    /** Signed amount for gifts and presets */
    fun signedAmount(amount: Int): Int {
        if (kotlin.math.abs(amount) !in ALLOWED_AMOUNTS) invalid("Points can be 1, 10, 50 or 100.")
        return amount
    }

    /** Positive amount for requests */
    fun positiveAmount(amount: Int): Int {
        if (amount !in ALLOWED_AMOUNTS) invalid("Points can be 1, 10, 50 or 100.")
        return amount
    }

    /** Reward cost */
    fun cost(amount: Int): Int {
        if (amount !in 0..MAX_POINTS) invalid("Cost must be between 0 and $MAX_POINTS.")
        return amount
    }

    private fun text(raw: String, field: String, max: Int): String {
        val clean = raw.trim()
        if (clean.isEmpty()) invalid("$field can't be empty.")
        if (clean.length > max) invalid("$field is too long (max $max characters).")
        return clean
    }

    private fun invalid(message: String): Nothing = throw DomainException.InvalidInput(message)
}
