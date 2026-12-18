package tv.flow.game.input

import org.junit.Assert.assertEquals
import org.junit.Test

class StickSelectorTest {

    private val selector = StickSelector()

    @Test
    fun nothingDeflectedGivesTheLeftStick() {
        selector.select(0f, 0f, 0f, 0f, 0f, 0f)
        assertEquals(0f, selector.x, 0f)
        assertEquals(0f, selector.y, 0f)
    }

    @Test
    fun theMostDeflectedControlWins() {
        selector.select(0.5f, 0f, 0f, 0f, 0f, 0f)
        assertEquals(0.5f, selector.x, 0f)

        selector.select(0.5f, 0f, -0.8f, 0.2f, 0f, 0f)
        assertEquals(-0.8f, selector.x, 0f)
        assertEquals(0.2f, selector.y, 0f)

        selector.select(0.5f, 0f, -0.8f, 0.2f, 0f, 1f)
        assertEquals(0f, selector.x, 0f)
        assertEquals(1f, selector.y, 0f)
    }

    @Test
    fun deflectionIsMeasuredAsLength() {
        // A diagonal left stick (length 0.85) beats a right stick pushed straight (0.8).
        selector.select(0.6f, 0.6f, 0.8f, 0f, 0f, 0f)
        assertEquals(0.6f, selector.x, 0f)
        assertEquals(0.6f, selector.y, 0f)
    }

    @Test
    fun aTiePrefersTheHatThenTheRightStick() {
        selector.select(1f, 0f, 0f, 1f, -1f, 0f)
        assertEquals(-1f, selector.x, 0f)

        selector.select(1f, 0f, 0f, 1f, 0f, 0f)
        assertEquals(1f, selector.y, 0f)
    }
}
