package app.petpoints.domain.port.outbound

import app.petpoints.domain.model.UserId
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * Identity of the person using this phone
 */
interface AuthPort {
    /** Returns the current user */
    suspend fun ensureSignedIn(): UserId

    /** The current user id */
    fun observeUserId(): Flow<UserId>
}

/** Abstracted so tests can control time */
fun interface Clock {
    fun now(): Instant
}

/** Abstracted so tests get predictable ids */
interface IdGenerator {
    fun newId(): String

    /** Short human friendly code to share with the partner */
    fun newInviteCode(): String
}