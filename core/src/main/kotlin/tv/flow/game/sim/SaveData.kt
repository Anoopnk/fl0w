package tv.flow.game.sim

/** What the game remembers between sessions. */
data class SaveData(
    /** How many creatures are unlocked, 1 to 6: Snake, Jelly Fish, Manta, Electric Eel, Predator, Credit Snake. */
    val unlocked: Int = 1,
    /** The credits have been played to their last ball. */
    val creditsSeen: Boolean = false,
)
