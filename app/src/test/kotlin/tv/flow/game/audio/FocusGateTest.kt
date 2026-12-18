package tv.flow.game.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.flow.game.audio.FocusAction.NONE
import tv.flow.game.audio.FocusAction.PLAY
import tv.flow.game.audio.FocusAction.RESUME
import tv.flow.game.audio.FocusAction.STOP
import tv.flow.game.audio.FocusAnswer.DELAYED
import tv.flow.game.audio.FocusAnswer.FAILED
import tv.flow.game.audio.FocusAnswer.GRANTED
import tv.flow.game.audio.FocusChange.GAIN
import tv.flow.game.audio.FocusChange.LOSS
import tv.flow.game.audio.FocusChange.LOSS_TRANSIENT
import tv.flow.game.audio.FocusChange.LOSS_TRANSIENT_CAN_DUCK

class FocusGateTest {
    private val gate = FocusGate()

    @Test
    fun nothingPlaysBeforeTheGameAsksForIt() {
        assertFalse(gate.allowed)
        assertEquals(NONE, gate.onChange(LOSS_TRANSIENT))
        assertEquals(NONE, gate.onChange(GAIN))
        assertEquals(NONE, gate.onChange(LOSS))
        assertFalse(gate.allowed)
    }

    @Test
    fun aGrantedRequestPlaysAndADeniedOneStaysSilent() {
        gate.started()
        assertEquals(PLAY, gate.requested(GRANTED))
        assertTrue(gate.allowed)
        val denied = FocusGate()
        denied.started()
        assertEquals(NONE, denied.requested(FAILED))
        assertFalse(denied.allowed)
    }

    @Test
    fun aTransientLossStopsAndTheGainResumes() {
        gate.started()
        gate.requested(GRANTED)
        assertEquals(STOP, gate.onChange(LOSS_TRANSIENT))
        assertFalse(gate.allowed)
        // Nothing more to stop the second time.
        assertEquals(NONE, gate.onChange(LOSS_TRANSIENT))
        assertEquals(RESUME, gate.onChange(GAIN))
        assertTrue(gate.allowed)
        // A gain with nothing waiting is not a resume.
        assertEquals(NONE, gate.onChange(GAIN))
    }

    @Test
    fun pausingTheGameCancelsAResume() {
        gate.started()
        gate.requested(GRANTED)
        assertEquals(STOP, gate.onChange(LOSS_TRANSIENT))
        gate.stopped()
        assertEquals(NONE, gate.onChange(GAIN))
        assertFalse(gate.wanted)
        // Starting again asks for focus anew.
        gate.started()
        assertTrue(gate.wanted)
        assertFalse(gate.allowed)
        assertEquals(PLAY, gate.requested(GRANTED))
    }

    @Test
    fun aPermanentLossStopsAndNothingResumesByItself() {
        gate.started()
        gate.requested(GRANTED)
        assertEquals(STOP, gate.onChange(LOSS))
        assertFalse(gate.allowed)
        assertEquals(NONE, gate.onChange(GAIN))
    }

    @Test
    fun duckingIsLeftToTheSystem() {
        gate.started()
        gate.requested(GRANTED)
        assertEquals(NONE, gate.onChange(LOSS_TRANSIENT_CAN_DUCK))
        assertTrue(gate.allowed)
        assertEquals(NONE, gate.onChange(FocusChange.UNKNOWN))
    }

    @Test
    fun aDelayedGrantWaitsForTheGain() {
        gate.started()
        assertEquals(NONE, gate.requested(DELAYED))
        assertFalse(gate.allowed)
        assertEquals(RESUME, gate.onChange(GAIN))
        assertTrue(gate.allowed)
    }
}
