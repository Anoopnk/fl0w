package tv.flow.game.input

import kotlin.math.sqrt
import tv.flow.game.sim.InputState

/**
 * Turns held buttons, a stick and a trigger into an [InputState].
 *
 * A press is latched until the next [update] hands it to exactly one simulation step.
 * Aim comes from the stick when it is deflected beyond a radial dead-zone, otherwise from
 * the held D-pad directions.
 */
class InputMapper {
    private val held = BooleanArray(Button.entries.size)
    private val latched = BooleanArray(Button.entries.size)
    private val buttons = Button.entries
    private var stickX = 0f
    private var stickY = 0f
    private var trigger = 0f
    private var triggerHeld = false

    /** Notes the button as held and latches its press. */
    fun press(button: Button) {
        held[button.ordinal] = true
        latched[button.ordinal] = true
    }

    fun release(button: Button) {
        held[button.ordinal] = false
    }

    /** Raw axes of the stick in use, −1..1. */
    fun setStick(x: Float, y: Float) {
        stickX = x
        stickY = y
    }

    /** The trigger, 0..1 and 0 when released. */
    fun setTrigger(value: Float) {
        trigger = value
    }

    /** Forgets every held button, latched press and axis: on pause, focus loss or device removal. */
    fun clear() {
        held.fill(false)
        latched.fill(false)
        stickX = 0f
        stickY = 0f
        trigger = 0f
        triggerHeld = false
    }

    /** Writes aim, boost and the latched presses into `input`; call it once per simulation step. */
    fun update(input: InputState) {
        val length = sqrt(stickX * stickX + stickY * stickY)
        if (length > STICK_DEAD_ZONE) {
            // Rescale what lies beyond the dead-zone onto 0..1, keeping the direction.
            val rescale = ((length - STICK_DEAD_ZONE) / (1f - STICK_DEAD_ZONE)).coerceAtMost(1f) / length
            input.aimX = stickX * rescale
            input.aimY = stickY * rescale
        } else {
            var x = 0f
            var y = 0f
            if (held[Button.RIGHT.ordinal]) x += 1f
            if (held[Button.LEFT.ordinal]) x -= 1f
            if (held[Button.DOWN.ordinal]) y += 1f
            if (held[Button.UP.ordinal]) y -= 1f
            if (x != 0f && y != 0f) {
                x *= INV_SQRT2
                y *= INV_SQRT2
            }
            input.aimX = x
            input.aimY = y
        }

        input.boost = held[Button.OK.ordinal] || trigger > TRIGGER_BOOST

        // A pulled trigger counts as one OK press, until it is released and pulled again.
        val pulled = trigger > TRIGGER_BOOST
        if (pulled && !triggerHeld) latched[Button.OK.ordinal] = true
        triggerHeld = pulled

        for (i in latched.indices) {
            if (!latched[i]) continue
            when (buttons[i]) {
                Button.UP -> input.pressUp = true
                Button.DOWN -> input.pressDown = true
                Button.LEFT -> input.pressLeft = true
                Button.RIGHT -> input.pressRight = true
                Button.OK -> input.pressOk = true
                Button.BACK -> input.pressBack = true
            }
        }
        latched.fill(false)
    }

    companion object {
        /** A stick deflected less than this does not steer. */
        const val STICK_DEAD_ZONE = 0.18f

        /** The trigger boosts from this value on. */
        const val TRIGGER_BOOST = 0.5f

        private const val INV_SQRT2 = 0.70710677f
    }
}
