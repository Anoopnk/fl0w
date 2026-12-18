package tv.flow.game

import android.os.SystemClock
import android.view.KeyEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import tv.flow.game.input.KeyMap
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.GameState

/**
 * Drives the game with real key events, as a remote control would: leave the controls screen,
 * get into play, steer, pause and resume.
 * The emulator may draw slowly, so every wait measures play time, not wall-clock time.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)

    @Test
    fun okStartsTheGameAndTheDpadSteers() {
        withGame { view ->
            assertEquals(GameState.CONTROLS, state(view))

            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue("OK did not leave the controls screen", waitFor(5_000) { view.game.state == GameState.LOGO })

            // Eating food cannot be done with keys alone in a test, so the food comes to the mouth.
            feed(view, null)
            assertTrue("the food did not lead to the selection pool", waitFor(5_000) { view.game.state == GameState.POOL })
            // A creature only bites when nothing is in transit; the logo food carries three dots.
            assertTrue("the player never stopped digesting", waitFor(20_000) { view.game.player.transitIndex == -1 })
            feed(view, FoodType.RED)
            // The camera moves between planes for 1.2 s of play before PLAY.
            assertTrue("the red food did not start the level", waitFor(20_000) { view.game.state == GameState.PLAY })

            val startX = number { view.game.player.head.x }
            val startTime = number { view.game.stateTime }
            instrumentation.sendKeySync(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
            assertTrue(
                "the game simulated too little while Right was held",
                waitFor(20_000) { view.game.stateTime - startTime >= STEER_SECONDS },
            )
            instrumentation.sendKeySync(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT))
            val moved = number { view.game.player.head.x } - startX
            assertTrue("holding Right moved the head $moved world units, expected more than 20", moved > 20f)

            press(KeyEvent.KEYCODE_BACK)
            assertTrue("Back did not pause", waitFor(5_000) { view.game.state == GameState.PAUSE })
            // Let the camera finish rising half a level, so the screenshot shows the pause plane.
            SystemClock.sleep(800)
            screenshot("paused.png")
            press(KeyEvent.KEYCODE_BACK)
            assertTrue("Back did not resume", waitFor(5_000) { view.game.state == GameState.PLAY })
        }
    }

    /** Keys only: the real path from launch to the logo screen, and Back leaving the game. */
    @Test
    fun okReachesTheLogoScreenAndBackLeavesTheGame() {
        withGame { view ->
            assertEquals(GameState.CONTROLS, state(view))
            screenshot("controls.png")

            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue("OK did not reach the logo screen", waitFor(5_000) { view.game.state == GameState.LOGO })
            SystemClock.sleep(1_000)
            screenshot("logo.png")

            press(KeyEvent.KEYCODE_BACK)
            assertTrue("Back did not finish the activity", waitFor(5_000) { !view.isAttachedToWindow })
        }
    }

    @Test
    fun keyCodesAreTheOnesOfThePlatform() {
        val expected = mutableSetOf<Int>()

        fun same(ours: Int, platform: Int) {
            assertEquals(platform, ours)
            expected.add(platform)
        }

        same(KeyMap.BACK, KeyEvent.KEYCODE_BACK)
        same(KeyMap.DPAD_UP, KeyEvent.KEYCODE_DPAD_UP)
        same(KeyMap.DPAD_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)
        same(KeyMap.DPAD_LEFT, KeyEvent.KEYCODE_DPAD_LEFT)
        same(KeyMap.DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT)
        same(KeyMap.DPAD_CENTER, KeyEvent.KEYCODE_DPAD_CENTER)
        same(KeyMap.SPACE, KeyEvent.KEYCODE_SPACE)
        same(KeyMap.ENTER, KeyEvent.KEYCODE_ENTER)
        same(KeyMap.MENU, KeyEvent.KEYCODE_MENU)
        same(KeyMap.BUTTON_A, KeyEvent.KEYCODE_BUTTON_A)
        same(KeyMap.BUTTON_B, KeyEvent.KEYCODE_BUTTON_B)
        same(KeyMap.BUTTON_X, KeyEvent.KEYCODE_BUTTON_X)
        same(KeyMap.BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L1)
        same(KeyMap.BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R1)
        same(KeyMap.BUTTON_L2, KeyEvent.KEYCODE_BUTTON_L2)
        same(KeyMap.BUTTON_R2, KeyEvent.KEYCODE_BUTTON_R2)
        same(KeyMap.BUTTON_START, KeyEvent.KEYCODE_BUTTON_START)
        same(KeyMap.BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_SELECT)
        same(KeyMap.ESCAPE, KeyEvent.KEYCODE_ESCAPE)
        same(KeyMap.NUMPAD_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)
        same(KeyMap.DPAD_UP_LEFT, KeyEvent.KEYCODE_DPAD_UP_LEFT)
        same(KeyMap.DPAD_DOWN_LEFT, KeyEvent.KEYCODE_DPAD_DOWN_LEFT)
        same(KeyMap.DPAD_UP_RIGHT, KeyEvent.KEYCODE_DPAD_UP_RIGHT)
        same(KeyMap.DPAD_DOWN_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN_RIGHT)

        assertEquals(expected, KeyMap.allKeyCodes)
    }

    /** Puts the first food of `type` (of any type when null) 10 units in front of the player's mouth. */
    private fun feed(view: GameView, type: FoodType?) {
        instrumentation.runOnMainSync {
            val game = view.game
            val food = requireNotNull(game.playerPlane.food.firstOrNull { type == null || it.type == type }) {
                "the plane holds no food of type $type"
            }
            // The player faces up on both screens.
            food.x = game.player.head.x
            food.y = game.player.head.y - 10f
        }
    }

    /** Launches the activity, waits until its game view is on screen and focused, runs `block`, closes it. */
    private fun withGame(block: (GameView) -> Unit) {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            var found: GameView? = null
            scenario.onActivity { activity -> found = activity.findViewById<GameView>(R.id.game_view) }
            val view = requireNotNull(found) { "the activity has no game view" }
            assertTrue("the game view never got window focus", waitFor(10_000) { view.isLaidOut && view.hasWindowFocus() })
            block(view)
        } finally {
            scenario.close()
        }
    }

    /** Sends a key down and up through the system, as a remote control does. */
    private fun press(keyCode: Int) {
        instrumentation.sendKeyDownUpSync(keyCode)
    }

    /** Runs `condition` on the main thread until it holds; tells whether it did within `timeoutMs`. */
    private fun waitFor(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (true) {
            var met = false
            instrumentation.runOnMainSync { met = condition() }
            if (met) return true
            if (SystemClock.uptimeMillis() >= deadline) return false
            SystemClock.sleep(POLL_MS)
        }
    }

    /** Reads the game's state on the main thread, where the game is owned. */
    private fun state(view: GameView): GameState {
        var state: GameState? = null
        instrumentation.runOnMainSync { state = view.game.state }
        return requireNotNull(state)
    }

    /** Reads a number of the game on the main thread, where the game is owned. */
    private fun number(read: () -> Float): Float {
        var value = 0f
        instrumentation.runOnMainSync { value = read() }
        return value
    }

    /**
     * Saves a screenshot of the whole screen in the app's internal files directory. The smoke
     * workflow reads it from there as the app itself: on an Android 16 TV image both a plain
     * pull and the same read are refused on the external files directory.
     */
    private fun screenshot(name: String) {
        val file = File(instrumentation.targetContext.filesDir, name)
        assertTrue("could not write ${file.path}", device.takeScreenshot(file))
    }

    private companion object {
        /** How long Right is held, in seconds of play. */
        const val STEER_SECONDS = 0.5f
        const val POLL_MS = 50L
    }
}
