package tv.flow.game.input

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Test
import tv.flow.game.sim.InputState

/** How the mapper turns the stick into aim. */
class InputMapperStickTest {

    private val mapper = InputMapper()
    private val input = InputState()

    @Test
    fun stickInsideTheDeadZoneIsIgnored() {
        mapper.setStick(InputMapper.STICK_DEAD_ZONE, 0f)
        mapper.update(input)
        assertEquals(0f, input.aimX, EPS)
        assertEquals(0f, input.aimY, EPS)
    }

    @Test
    fun stickIsRescaledBeyondTheDeadZone() {
        // Just beyond the dead-zone: almost no deflection.
        mapper.setStick(InputMapper.STICK_DEAD_ZONE + 0.001f, 0f)
        mapper.update(input)
        assertEquals(0.001f / (1f - InputMapper.STICK_DEAD_ZONE), input.aimX, EPS)

        // Half-way between the dead-zone and the edge.
        mapper.setStick(0.59f, 0f)
        mapper.update(input)
        assertEquals(0.5f, input.aimX, EPS)
        assertEquals(0f, input.aimY, EPS)

        // At the edge and beyond it: full deflection.
        mapper.setStick(1f, 0f)
        mapper.update(input)
        assertEquals(1f, input.aimX, EPS)
        mapper.setStick(2f, 0f)
        mapper.update(input)
        assertEquals(1f, input.aimX, EPS)
    }

    @Test
    fun stickKeepsItsDirection() {
        mapper.setStick(0.9f, 0.9f)
        mapper.update(input)
        assertEquals(1f, hypot(input.aimX, input.aimY), 1e-5f)
        assertEquals(0f, input.aimX - input.aimY, 1e-6f)

        mapper.setStick(-0.6f, 0.8f)
        mapper.update(input)
        assertEquals(-0.6f, input.aimX, 1e-5f)
        assertEquals(0.8f, input.aimY, 1e-5f)
    }

    @Test
    fun stickOverridesTheDpad() {
        mapper.press(Button.UP)
        mapper.setStick(1f, 0f)
        mapper.update(input)
        assertEquals(1f, input.aimX, EPS)
        assertEquals(0f, input.aimY, EPS)

        // Back inside the dead-zone, the D-pad steers again.
        mapper.setStick(0.1f, 0f)
        mapper.update(input)
        assertEquals(0f, input.aimX, EPS)
        assertEquals(-1f, input.aimY, EPS)
    }

    private companion object {
        const val EPS = 1e-6f
    }
}
