package app.petpoints.domain.model

/**
 * The pet each user picks for themselves
 *
 * It changes nothing in the rules and is purely visual
 */
enum class PetSpecies(val displayName: String, val emoji: String) {
    PUPPY("Puppy", "🐶"),
    KITTY("Kitty", "🐱"),
    BUNNY("Bunny", "🐰"),
    COW("Cow", "🐮"); // TODO add more species?

    /** The String with the animal name used everywhere as currency */
    val pointsName: String get() = "${displayName.lowercase()} points"

    companion object {
        /** Safe parsing for values coming from storage (unknown -> PUPPY) */
        fun fromStorage(raw: String?): PetSpecies = entries.firstOrNull { it.name == raw } ?: PUPPY
    }
}
