package tv.flow.game.synth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A voice that is taken over for a new sound fades out instead of being cut, which would click. */
class EffectVoiceTest {
    private val sampleRate = 44100
    private val dt = 1f / sampleRate
    private val l = FloatArray(1)
    private val r = FloatArray(1)
    private val otherL = FloatArray(1)
    private val otherR = FloatArray(1)
    private val voice = EffectVoice(sampleRate, Noise(7))

    private var left: Float = 0f
    private var right: Float = 0f

    /** Renders one sample of [voice] into `left` and `right`. */
    private fun step() {
        l[0] = 0f
        r[0] = 0f
        voice.render(l, r, 0, dt)
        left = l[0]
        right = r[0]
    }

    @Test
    fun aVoiceThatIsTakenOverFadesOutOverTenMilliseconds() {
        // A steady 100 Hz tone, a quarter of a period in, so that it stands at its crest.
        voice.begin(Fx.THUD, 0f, 1f, 0.5f)
        voice.tone.pitch(100f, 100f, 1f)
        voice.tone.envelope(0.3f, 0.001f, 100f, 0f, 1f)
        repeat(110) { step() }
        val lastL = left
        val lastR = right
        assertTrue("left $lastL", lastL > 0.2f)
        assertTrue("right $lastR", lastR > 0.35f)

        // Taken over for a sound that is silent for now.
        voice.begin(Fx.TICK, 0f, 0.2f, -0.5f)
        step()
        val fade = 1f - dt / 0.01f
        assertEquals(lastL * fade, left, 1e-6f)
        assertEquals(lastR * fade, right, 1e-6f)

        // It keeps its place in the stereo field and sinks linearly: 221 of the 441 samples in.
        repeat(220) { step() }
        val halfway = 1f - 221f / 441f
        assertEquals(lastL * halfway, left, 1e-5f)
        assertEquals(lastR * halfway, right, 1e-5f)

        // Gone at ten milliseconds, exactly.
        repeat(300) { step() }
        assertEquals(0f, left, 0f)
        assertEquals(0f, right, 0f)
    }

    @Test
    fun aVoiceThatWasNotSoundingLeavesNothingToFade() {
        // Idle before.
        voice.begin(Fx.TICK, 0f, 0.2f, 0f)
        step()
        assertEquals(0f, left, 0f)
        assertEquals(0f, right, 0f)

        // Ended by itself after sounding: 60 samples in, a 200 Hz tone is near its crest.
        voice.begin(Fx.TICK, 0f, 0.02f, 0f)
        voice.tone.pitch(200f, 200f, 1f)
        voice.tone.envelope(0.2f, 0.001f, 0.05f, 0f, 1f)
        repeat(60) { step() }
        assertTrue("left $left", left > 0.1f)
        repeat(2000) { step() }
        assertEquals(Fx.NONE, voice.kind)
        voice.begin(Fx.TICK, 0f, 0.2f, 0f)
        step()
        assertEquals(0f, left, 0f)
        assertEquals(0f, right, 0f)
    }

    @Test
    fun aVoiceTakenOverWhileItWaitsToStartSoundsLikeAFreshOne() {
        voice.begin(Fx.CHIME, 5f, 6f, 0f)
        repeat(50) { step() }
        assertEquals(0f, left, 0f)

        val fresh = EffectVoice(sampleRate, Noise(7))
        for (v in listOf(voice, fresh)) {
            v.begin(Fx.TICK, 0f, 0.3f, 0f)
            v.tone.pitch(300f, 300f, 1f)
            v.tone.timbre(2f, 0.5f, 0.1f)
            v.tone.envelope(0.2f, 0.002f, 0.1f, 0f, 1f)
        }
        var loudest = 0f
        repeat(600) {
            step()
            otherL[0] = 0f
            otherR[0] = 0f
            fresh.render(otherL, otherR, 0, dt)
            assertEquals(otherL[0], left, 0f)
            assertEquals(otherR[0], right, 0f)
            loudest = maxOf(loudest, left)
        }
        assertTrue("peak $loudest", loudest > 0.1f)
    }
}
