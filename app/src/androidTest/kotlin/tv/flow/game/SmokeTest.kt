package tv.flow.game

import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import tv.flow.game.gl.GameHost
import tv.flow.game.input.KeyMap
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.Game
import tv.flow.game.sim.GameState

/**
 * Drives the game with real key events, as a remote control would: leave the controls screen,
 * get into play, steer, pause and resume; and takes a screenshot on each screen on the way.
 * It works with the GPU view and with the Canvas one alike: the game is read and moved only on
 * the thread that owns it, through [GameHost.onGameThread].
 * The emulator may draw slowly, so every wait measures play time, not wall-clock time.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)

    @Test
    fun okStartsTheGameAndTheDpadSteers() {
        withGame { view, _ ->
            assertEquals(GameState.CONTROLS, view.onGameThread { it.state })

            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue("OK did not leave the controls screen", waitFor(5_000, view) { it.state == GameState.LOGO })

            // Eating food cannot be done with keys alone in a test, so the food comes to the mouth.
            feed(view, null)
            assertTrue(
                "the food did not lead to the selection pool",
                waitFor(5_000, view) { it.state == GameState.POOL },
            )
            // The screen comes out of the black and the hint fades in over the first second of the pool.
            assertTrue("the pool never settled", waitFor(PLAY_TIMEOUT, view) { it.stateTime >= SETTLED_SECONDS })
            screenshot("pool.png")
            // A creature only bites when nothing is in transit; the logo food carries three dots.
            assertTrue(
                "the player never stopped digesting",
                waitFor(PLAY_TIMEOUT, view) { it.player.transitIndex == -1 },
            )
            feed(view, FoodType.RED)
            // The camera moves between planes for 1.2 s of play before PLAY.
            assertTrue(
                "the red food did not start the level",
                waitFor(PLAY_TIMEOUT, view) { it.state == GameState.PLAY },
            )

            val startX = view.onGameThread { it.player.head.x }
            val startTime = view.onGameThread { it.stateTime }
            instrumentation.sendKeySync(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
            assertTrue(
                "the game simulated too little while Right was held",
                waitFor(PLAY_TIMEOUT, view) { it.stateTime - startTime >= STEER_SECONDS },
            )
            instrumentation.sendKeySync(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT))
            val moved = view.onGameThread { it.player.head.x } - startX
            assertTrue("holding Right moved the head $moved world units, expected more than 20", moved > 20f)

            // Five seconds into the level: the first level has food only, so nothing disturbs the wait.
            assertTrue(
                "the level never played five seconds",
                waitFor(PLAY_TIMEOUT, view) { it.stateTime >= LEVEL_SECONDS },
            )
            screenshot("level.png")

            press(KeyEvent.KEYCODE_BACK)
            assertTrue("Back did not pause", waitFor(5_000, view) { it.state == GameState.PAUSE })
            // Let the camera rise half a level, so the screenshot shows the pause plane in focus.
            assertTrue("the camera never rose to the pause plane", waitFor(30_000, view) { it.stateTime >= 0.8f })
            screenshot("paused.png")
            press(KeyEvent.KEYCODE_BACK)
            assertTrue("Back did not resume", waitFor(5_000, view) { it.state == GameState.PLAY })
        }
    }

    /** Keys only: the real path from launch to the logo screen, and Back leaving the game. */
    @Test
    fun okReachesTheLogoScreenAndBackLeavesTheGame() {
        withGame { view, screen ->
            assertEquals(GameState.CONTROLS, view.onGameThread { it.state })
            // A new screen comes out of the black over its first half second, and the GPU view
            // needs frames to show anything.
            assertTrue(
                "the controls screen never settled",
                waitFor(PLAY_TIMEOUT, view) { it.stateTime >= SETTLED_SECONDS },
            )
            screenshot("controls.png")

            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue("OK did not reach the logo screen", waitFor(5_000, view) { it.state == GameState.LOGO })
            assertTrue("the logo screen never settled", waitFor(PLAY_TIMEOUT, view) { it.stateTime >= SETTLED_SECONDS })
            screenshot("logo.png")

            press(KeyEvent.KEYCODE_BACK)
            assertTrue("Back did not finish the activity", waitForView(5_000) { !screen.isAttachedToWindow })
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
    private fun feed(view: GameHost, type: FoodType?) {
        view.onGameThread { game ->
            val food = requireNotNull(game.playerPlane.food.firstOrNull { type == null || it.type == type }) {
                "the plane holds no food of type $type"
            }
            // The player faces up on both screens.
            food.x = game.player.head.x
            food.y = game.player.head.y - 10f
        }
    }

    /**
     * Launches the activity, waits until its game view is on screen and focused, runs `block`
     * with the game's host and the view itself, closes the activity.
     */
    private fun withGame(block: (GameHost, View) -> Unit) {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            var found: View? = null
            scenario.onActivity { activity -> found = activity.findViewById(R.id.game_view) }
            val screen = requireNotNull(found) { "the activity has no game view" }
            val host = screen as GameHost
            val shown = waitForView(10_000) { screen.isLaidOut && screen.hasWindowFocus() }
            assertTrue("the game view never got window focus", shown)
            block(host, screen)
        } finally {
            scenario.close()
        }
    }

    /** Runs `condition` on the main thread, where a view belongs, until it holds; tells whether it did in time. */
    private fun waitForView(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (true) {
            var met = false
            instrumentation.runOnMainSync { met = condition() }
            if (met) return true
            if (SystemClock.uptimeMillis() >= deadline) return false
            SystemClock.sleep(POLL_MS)
        }
    }

    /** Sends a key down and up through the system, as a remote control does. */
    private fun press(keyCode: Int) {
        instrumentation.sendKeyDownUpSync(keyCode)
    }

    /** Runs `condition` with the game on the thread that owns it until it holds; tells whether it did in time. */
    private fun waitFor(timeoutMs: Long, view: GameHost, condition: (Game) -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (true) {
            if (view.onGameThread(condition)) return true
            if (SystemClock.uptimeMillis() >= deadline) return false
            SystemClock.sleep(POLL_MS)
        }
    }

    /**
     * Waits for the frames just drawn to reach the screen, then saves a screenshot of the whole
     * screen in the app's internal files directory. The smoke workflow reads it from there as
     * the app itself: on an Android 16 TV image both a plain pull and the same read are refused
     * on the external files directory.
     */
    private fun screenshot(name: String) {
        SystemClock.sleep(SETTLE_MS)
        val file = File(instrumentation.targetContext.filesDir, name)
        assertTrue("could not write ${file.path}", device.takeScreenshot(file))
    }

    private companion object {
        /** How long Right is held, in seconds of play. */
        const val STEER_SECONDS = 0.5f

        /** How long the first level is left to play before its screenshot, in seconds. */
        const val LEVEL_SECONDS = 5f

        /** The age of a screen, in seconds of play, at which its fade from black and its hint are over. */
        const val SETTLED_SECONDS = 1f

        /** Wall-clock time to wait for seconds of play: a software renderer plays in slow motion. */
        const val PLAY_TIMEOUT = 60_000L
        const val POLL_MS = 50L

        /** Wall-clock time for the last frames drawn to reach the screen before a screenshot. */
        const val SETTLE_MS = 1_500L
    }
}
