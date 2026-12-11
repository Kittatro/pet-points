package app.petpoints.infrastructure

import app.petpoints.domain.port.outbound.IdGenerator
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RandomIdGenerator @Inject constructor() : IdGenerator {
    private val random = SecureRandom()

    override fun newId(): String = UUID.randomUUID().toString().replace("-", "")

    /** 6 characters without look alikes (no 0/O, 1/I/L) so it's easy to read aloud */
    override fun newInviteCode(): String =
        (1..6).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    private companion object {
        const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    }
}