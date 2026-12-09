package app.petpoints.domain.model

/**
 * Business rule violations, the UI catches these and shows [message] to the user
 *
 * Being a sealed hierarchy, the UI could also react to a specific case if needed
 */
sealed class DomainException(message: String) : RuntimeException(message) {
    class NotPaired : DomainException("You need to be paired with your partner first.")
    class InvalidInput(message: String) : DomainException(message)
    class NotEnoughPoints(needed: Int, available: Int) : DomainException("Not enough points: this costs $needed and you have $available.")
    class NotAllowed(message: String) : DomainException(message)
    class NotFound(what: String) : DomainException("$what not found. It may have been removed.")
    class InvalidInviteCode : DomainException("This invite code doesn't exist or was already used.")
    class AlreadyPaired : DomainException("You are already in a couple.")
}
