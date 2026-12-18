package tv.flow.game.synth

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * The ambient bed: six sustained voices, each two slightly detuned sines and a triangle an octave
 * below, swelling and fading under its own slow sine. All voices glide together between chords.
 */
internal class Bed(private val sampleRate: Int) {
    private val oscA = Array(VOICES) { Oscillator() }
    private val oscB = Array(VOICES) { Oscillator() }
    private val sub = Array(VOICES) { Oscillator() }
    private val lfoPhase = FloatArray(VOICES)
    private val lfoInc = FloatArray(VOICES)
    private val incA = FloatArray(VOICES)
    private val incB = FloatArray(VOICES)
    private val incSub = FloatArray(VOICES)
    private val fromHz = FloatArray(VOICES)
    private val toHz = FloatArray(VOICES)
    private val panL = FloatArray(VOICES)
    private val panR = FloatArray(VOICES)
    private val voiceGain = FloatArray(VOICES)
    private val filterL = LowPass3()
    private val filterR = LowPass3()

    private var glideT = GLIDE_SECONDS
    private var glideDur = GLIDE_SECONDS
    private var chordT = 0f
    private var band = Harmony.MAJOR_PENTATONIC
    private var root = 57
    private var fade = 0f

    var chordIndex: Int = 0
        private set

    init {
        val twoPi = (2.0 * PI).toFloat()
        for (v in 0 until VOICES) {
            val rate = 0.03f + 0.012f * v
            lfoInc[v] = twoPi * rate / sampleRate
            lfoPhase[v] = twoPi * v / VOICES
            incA[v] = twoPi * centsToRatio(7f) / sampleRate
            incB[v] = twoPi * centsToRatio(-9f) / sampleRate
            incSub[v] = twoPi * 0.5f / sampleRate
            val pan = 0.35f * if (v % 2 == 0) 1f else -1f
            panL[v] = 1f - pan
            panR[v] = 1f + pan
            voiceGain[v] = if (v < 3) 0.12f else 0.09f
            fromHz[v] = 1f
            toHz[v] = 1f
        }
    }

    /** Aims every voice at the given chord; the arrival takes `seconds`. */
    fun setHarmony(newBand: Int, newRoot: Int, chord: Int, seconds: Float) {
        val chordDegrees = Harmony.chord(newBand, chord)
        val newScale = Harmony.scale(newBand)
        for (v in 0 until VOICES) {
            fromHz[v] = currentHz(v)
            val octave = if (v >= 3) newScale.size else 0
            val note = newRoot + Harmony.degreeToSemitones(newScale, chordDegrees[v % 3] + octave)
            toHz[v] = Maths.midiToHz(note.toFloat())
        }
        band = newBand
        root = newRoot
        chordIndex = chord
        chordT = 0f
        glideT = 0f
        glideDur = if (seconds > 0.01f) seconds else 0.01f
    }

    private fun currentHz(v: Int): Float {
        val u = if (glideT >= glideDur) 1f else glideT / glideDur
        return fromHz[v] + (toHz[v] - fromHz[v]) * u
    }

    /**
     * Adds `frames` of the bed to the two mono buffers. `c0`/`c1` are the low-pass coefficients and
     * `g0`/`g1` the gains at the start and the end of the block.
     */
    fun add(l: FloatArray, r: FloatArray, frames: Int, c0: Float, c1: Float, g0: Float, g1: Float) {
        val u0 = if (glideT >= glideDur) 1f else glideT / glideDur
        glideT += frames.toFloat() / sampleRate
        val u1 = if (glideT >= glideDur) 1f else glideT / glideDur
        chordT += frames.toFloat() / sampleRate
        val fadeRate = Maths.smoothRate(2f, sampleRate)
        val dc = (c1 - c0) / frames
        val dg = (g1 - g0) / frames
        var c = c0
        var g = g0
        for (i in 0 until frames) {
            var left = 0f
            var right = 0f
            val u = u0 + (u1 - u0) * i / frames
            for (v in 0 until VOICES) {
                val hz = fromHz[v] + (toHz[v] - fromHz[v]) * u
                lfoPhase[v] += lfoInc[v]
                if (lfoPhase[v] >= TWO_PI) lfoPhase[v] -= TWO_PI
                val lfo = 0.5f + 0.5f * sin(lfoPhase[v])
                val s = oscA[v].sine(hz * incA[v]) + oscB[v].sine(hz * incB[v]) + sub[v].triangle(hz * incSub[v])
                val out = 0.5f * s * lfo * voiceGain[v]
                left += out * panL[v]
                right += out * panR[v]
            }
            fade += fadeRate * (1f - fade)
            val gain = g * fade
            l[i] += filterL.process(left, c) * gain
            r[i] += filterR.process(right, c) * gain
            c += dc
            g += dg
        }
        if (chordT >= CHORD_SECONDS) {
            chordT -= CHORD_SECONDS
            setHarmony(band, root, (chordIndex + 1) % Harmony.CHORDS_PER_PROGRESSION, GLIDE_SECONDS)
        }
    }

    fun reset() {
        filterL.reset()
        filterR.reset()
        fade = 0f
        chordT = 0f
    }

    companion object {
        const val VOICES = 6
        /** Seconds a chord is held; then the voices glide to the next one. */
        const val CHORD_SECONDS = 14f
        const val GLIDE_SECONDS = 4f
        private const val TWO_PI: Float = (2.0 * PI).toFloat()

        private fun centsToRatio(cents: Float): Float = 2.0.pow(cents.toDouble() / 1200.0).toFloat()
    }
}
