package tv.flow.game.sim

/** Controller-agnostic input, filled in by the platform layer, read once per simulation step. */
class InputState {
    /** Steering vector, each component in -1..1, total length at most 1. Zero means "hold still". */
    var aimX: Float = 0f
    var aimY: Float = 0f

    /** True while the ability button is held. */
    var boost: Boolean = false

    /** One-shot presses raised by the platform since the previous step; the simulation clears them. */
    var pressUp: Boolean = false
    var pressDown: Boolean = false
    var pressLeft: Boolean = false
    var pressRight: Boolean = false
    var pressOk: Boolean = false
    var pressBack: Boolean = false

    fun clearPresses() {
        pressUp = false
        pressDown = false
        pressLeft = false
        pressRight = false
        pressOk = false
        pressBack = false
    }
}
