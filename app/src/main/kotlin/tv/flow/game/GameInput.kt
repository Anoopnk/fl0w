package tv.flow.game

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.MotionEvent
import tv.flow.game.input.Button
import tv.flow.game.input.InputMapper
import tv.flow.game.input.KeyMap
import tv.flow.game.input.StickSelector

/**
 * Translates Android key and motion events into [InputMapper] calls.
 * The game consumes every key of [KeyMap] and never passes Back on.
 */
class GameInput(private val mapper: InputMapper, context: Context) {

    private val buttons = Button.entries
    private val sticks = StickSelector()
    private val inputManager: InputManager? = context.getSystemService(InputManager::class.java)

    // A controller that is unplugged sends no "released" event, so forget its axes.
    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = Unit

        override fun onInputDeviceChanged(deviceId: Int) = Unit

        override fun onInputDeviceRemoved(deviceId: Int) = mapper.clear()
    }

    /** A key went down or up; key repeats are ignored. Returns false when the key is not one of ours. */
    fun key(keyCode: Int, down: Boolean, repeat: Int): Boolean {
        val mask = KeyMap.buttonsFor(keyCode)
        if (mask == 0) return false
        if (!down || repeat == 0) {
            for (i in buttons.indices) {
                if ((mask and (1 shl i)) == 0) continue
                if (down) mapper.press(buttons[i]) else mapper.release(buttons[i])
            }
        }
        return true
    }

    /** A joystick moved: the most deflected of the two sticks and the D-pad hat steers. */
    fun motion(event: MotionEvent): Boolean {
        val joystick = event.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)
        if (!joystick || event.actionMasked != MotionEvent.ACTION_MOVE) return false
        sticks.select(
            event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y),
            event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ),
            event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y),
        )
        mapper.setStick(sticks.x, sticks.y)
        mapper.setTrigger(triggerOf(event))
        return true
    }

    /** Starts listening for removed input devices; call when the view is attached. */
    fun attach() {
        inputManager?.registerInputDeviceListener(deviceListener, null)
    }

    /** Stops listening for removed input devices; call when the view is detached. */
    fun detach() {
        inputManager?.unregisterInputDeviceListener(deviceListener)
    }

    /** The strongest of the four trigger axes, 0..1. */
    private fun triggerOf(event: MotionEvent): Float {
        val left = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE))
        val right = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS))
        return maxOf(left, right).coerceIn(0f, 1f)
    }
}
