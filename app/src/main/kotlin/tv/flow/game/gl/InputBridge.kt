package tv.flow.game.gl

import android.content.Context
import android.view.MotionEvent
import tv.flow.game.GameInput
import tv.flow.game.input.Button
import tv.flow.game.input.InputMapper
import tv.flow.game.sim.InputState

/**
 * Carries the controls from the UI thread, where keys and sticks arrive, to the GL thread,
 * where the game is stepped. The mapper belongs to the UI thread: after every event it writes
 * what it makes of the controls into a small mailbox under a lock, and the GL thread empties
 * the mailbox before each step. A press reaches exactly one step.
 */
internal class InputBridge(context: Context) {
    private val lock = Any()
    private val mapper = InputMapper()
    private val gameInput = GameInput(mapper, context)
    private val draft = InputState()
    private val pending = InputState()

    /** What the GL thread reads before each step; nobody else touches it. */
    val input = InputState()

    /** A key went down or up on the UI thread; false when the key is not one of ours. */
    fun key(keyCode: Int, down: Boolean, repeat: Int): Boolean = synchronized(lock) {
        val handled = gameInput.key(keyCode, down, repeat)
        publish()
        handled
    }

    /** A joystick moved on the UI thread; false when the event is not a joystick's. */
    fun motion(event: MotionEvent): Boolean = synchronized(lock) {
        val handled = gameInput.motion(event)
        publish()
        handled
    }

    /** A Back press that reached the activity without a key event. */
    fun back() = synchronized(lock) {
        mapper.press(Button.BACK)
        mapper.release(Button.BACK)
        publish()
    }

    /** Forgets every held button, latched press and axis: on pause, focus loss or device removal. */
    fun clear() = synchronized(lock) {
        mapper.clear()
        draft.clearPresses()
        pending.aimX = 0f
        pending.aimY = 0f
        pending.boost = false
        pending.clearPresses()
    }

    /** GL thread: what arrived is the input of the next simulation step. */
    fun take() = synchronized(lock) {
        input.aimX = pending.aimX
        input.aimY = pending.aimY
        input.boost = pending.boost
        input.pressUp = pending.pressUp
        input.pressDown = pending.pressDown
        input.pressLeft = pending.pressLeft
        input.pressRight = pending.pressRight
        input.pressOk = pending.pressOk
        input.pressBack = pending.pressBack
        pending.clearPresses()
    }

    /** Starts listening for removed input devices; call when the view is attached. */
    fun attach() = gameInput.attach()

    /** Stops listening for removed input devices; call when the view is detached. */
    fun detach() = gameInput.detach()

    /** What the mapper makes of the controls becomes the mailbox; a press waits there for its step. */
    private fun publish() {
        mapper.update(draft)
        pending.aimX = draft.aimX
        pending.aimY = draft.aimY
        pending.boost = draft.boost
        pending.pressUp = pending.pressUp || draft.pressUp
        pending.pressDown = pending.pressDown || draft.pressDown
        pending.pressLeft = pending.pressLeft || draft.pressLeft
        pending.pressRight = pending.pressRight || draft.pressRight
        pending.pressOk = pending.pressOk || draft.pressOk
        pending.pressBack = pending.pressBack || draft.pressBack
        draft.clearPresses()
    }
}
