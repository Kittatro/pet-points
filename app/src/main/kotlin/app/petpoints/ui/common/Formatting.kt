package app.petpoints.ui.common

import app.petpoints.domain.model.Couple
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.TransactionKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Presentation helpers shared by the screens, so the same event is always described with the same words
 */
object Formatting {

    private val dateTimeFormat: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault())

    /** "+10" / "-5" */
    fun signed(amount: Int): String = if (amount > 0) "+$amount" else amount.toString()

    /** In the phone's time zone */
    fun dateTime(instant: Instant): String = dateTimeFormat.format(instant)

    /**
     * One-line description of a history entry
     */
    fun describe(transaction: PointTransaction, couple: Couple): String {
        val petName = couple.member(transaction.petId)?.displayName ?: "?"
        val ownerName = transaction.ownerId?.let { couple.member(it)?.displayName } ?: "?"
        return when (transaction.kind) {
            TransactionKind.REWARD_REDEEMED -> "$petName ${transaction.reason.replaceFirstChar { it.lowercase() }}"
            TransactionKind.GIFT -> "$ownerName -> $petName · ${transaction.reason}"
        }
    }
}
