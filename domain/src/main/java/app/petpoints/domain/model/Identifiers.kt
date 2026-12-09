package app.petpoints.domain.model

// @JvmInline is Kotlin's zero cost wrapper, at runtime it is just a String, but the compiler refuses to mix up UserId with CoupleId
/**
 * Identifies one person (one installed app = one anonymous account on the backend)
 */
@JvmInline
value class UserId(val value: String)

/**
 * Identifies the shared space of two partners
 */
@JvmInline
value class CoupleId(val value: String)
