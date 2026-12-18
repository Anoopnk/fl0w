package tv.flow.game.input

/**
 * Chooses the most deflected of a joystick's three direction controls: the left stick
 * (`AXIS_X` / `AXIS_Y`), the right stick (`AXIS_Z` / `AXIS_RZ`) and the D-pad hat
 * (`AXIS_HAT_X` / `AXIS_HAT_Y`). Whichever is deflected most is used.
 */
class StickSelector {
    /** Raw x axis of the most deflected control, −1..1. */
    var x = 0f
        private set

    /** Raw y axis of the most deflected control, −1..1. */
    var y = 0f
        private set

    fun select(leftX: Float, leftY: Float, rightX: Float, rightY: Float, hatX: Float, hatY: Float) {
        val left = leftX * leftX + leftY * leftY
        val right = rightX * rightX + rightY * rightY
        val hat = hatX * hatX + hatY * hatY
        when {
            hat >= right && hat >= left -> {
                x = hatX
                y = hatY
            }
            right >= left -> {
                x = rightX
                y = rightY
            }
            else -> {
                x = leftX
                y = leftY
            }
        }
    }
}
