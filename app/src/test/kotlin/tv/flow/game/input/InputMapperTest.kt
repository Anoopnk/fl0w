package tv.flow.game.input

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.flow.game.sim.InputState

class InputMapperTest {

    private val mapper = InputMapper()
    private val input = InputState()

    @Test
    fun dpadDirectionsGiveUnitVectors() {
        assertAim(Button.UP, 0f, -1f)
        assertAim(Button.DOWN, 0f, 1f)
        assertAim(Button.LEFT, -1f, 0f)
        assertAim(Button.RIGHT, 1f, 0f)
    }

    @Test
    fun dpadDiagonalsGiveEqualComponentsOfLengthOne() {
        assertAim(listOf(Button.UP, Button.LEFT), -0.70710677f, -0.70710677f)
        assertAim(listOf(Button.UP, Button.RIGHT), 0.70710677f, -0.70710677f)
        assertAim(listOf(Button.DOWN, Button.LEFT), -0.70710677f, 0.70710677f)
        assertAim(listOf(Button.DOWN, Button.RIGHT), 0.70710677f, 0.70710677f)
    }

    @Test
    fun oppositeDirectionsCancel() {
        assertAim(listOf(Button.LEFT, Button.RIGHT), 0f, 0f)
        assertAim(listOf(Button.UP, Button.DOWN), 0f, 0f)
    }

    @Test
    fun nothingHeldMeansHoldStill() {
        mapper.update(input)
        assertEquals(0f, input.aimX, EPS)
        assertEquals(0f, input.aimY, EPS)
        assertFalse(input.boost)
    }

    @Test
    fun aPressIsSeenByOneStepOnly() {
        mapper.press(Button.OK)
        mapper.update(input)
        assertTrue(input.pressOk)
        assertFalse(input.pressBack)

        input.clearPresses() // the simulation does this after every step
        mapper.update(input)
        assertFalse(input.pressOk)

        // OK is still held, so it keeps boosting without pressing again.
        assertTrue(input.boost)
    }

    @Test
    fun everyPressReachesTheNextStepEvenWhenReleasedAtOnce() {
        val presses = listOf(
            Pair(Button.UP, { input.pressUp }), Pair(Button.DOWN, { input.pressDown }),
            Pair(Button.LEFT, { input.pressLeft }), Pair(Button.RIGHT, { input.pressRight }),
            Pair(Button.OK, { input.pressOk }), Pair(Button.BACK, { input.pressBack }),
        )
        for ((button, isPressed) in presses) {
            mapper.press(button)
            mapper.release(button)
            mapper.update(input)
            assertTrue("press of $button", isPressed())
            assertEquals("no steering from $button", 0f, input.aimX, 0f)
            assertEquals("no steering from $button", 0f, input.aimY, 0f)
            input.clearPresses()
        }
    }

    @Test
    fun okButtonOrTriggerBoostsWhileHeld() {
        mapper.press(Button.OK)
        mapper.update(input)
        assertTrue(input.boost)

        mapper.release(Button.OK)
        mapper.update(input)
        assertFalse(input.boost)

        mapper.setTrigger(InputMapper.TRIGGER_BOOST - 0.01f)
        mapper.update(input)
        assertFalse(input.boost)

        mapper.setTrigger(InputMapper.TRIGGER_BOOST + 0.01f)
        mapper.update(input)
        assertTrue(input.boost)

        mapper.setTrigger(0f)
        mapper.update(input)
        assertFalse(input.boost)
    }

    @Test
    fun aPulledTriggerIsOneOkPress() {
        mapper.setTrigger(0.6f)
        mapper.update(input)
        assertTrue(input.pressOk)

        input.clearPresses()
        mapper.update(input)
        assertFalse("a held trigger does not press again", input.pressOk)
        assertTrue(input.boost)

        mapper.setTrigger(0f)
        mapper.update(input)
        assertFalse(input.boost)

        mapper.setTrigger(0.6f)
        mapper.update(input)
        assertTrue("a second pull presses again", input.pressOk)

        // Releasing through clear() also arms the trigger again.
        input.clearPresses()
        mapper.clear()
        mapper.setTrigger(0.6f)
        mapper.update(input)
        assertTrue(input.pressOk)
    }

    @Test
    fun clearForgetsEverything() {
        mapper.press(Button.UP)
        mapper.press(Button.OK)
        mapper.press(Button.BACK)
        mapper.release(Button.BACK)
        mapper.setStick(1f, 0f)
        mapper.setTrigger(1f)

        mapper.clear()
        mapper.update(input)

        assertEquals(0f, input.aimX, EPS)
        assertEquals(0f, input.aimY, EPS)
        assertFalse(input.boost)
        assertFalse(input.pressUp)
        assertFalse(input.pressOk)
        assertFalse(input.pressBack)
    }

    @Test
    fun releasedButtonsStopSteering() {
        mapper.press(Button.RIGHT)
        mapper.release(Button.RIGHT)
        mapper.update(input)
        assertEquals(0f, input.aimX, EPS)
        assertFalse(input.boost)
    }

    private fun assertAim(buttons: List<Button>, x: Float, y: Float) {
        for (button in buttons) mapper.press(button)
        mapper.update(input)
        assertEquals(x, input.aimX, 1e-6f)
        assertEquals(y, input.aimY, 1e-6f)
        if (x != 0f || y != 0f) assertEquals(1f, hypot(input.aimX, input.aimY), 1e-6f)
        input.clearPresses()
        mapper.clear()
    }

    private fun assertAim(button: Button, x: Float, y: Float) = assertAim(listOf(button), x, y)

    private companion object {
        const val EPS = 1e-6f
    }
}
