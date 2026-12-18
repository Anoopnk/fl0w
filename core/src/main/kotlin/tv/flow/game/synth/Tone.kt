package tv.flow.game.synth

import kotlin.math.PI
import kotlin.math.exp

/**
 * One tonal generator: a sine that may glide, plus one partial that fades faster, under an
 * envelope that can swell, with an optional tremolo for shimmer. Every pitched effect uses it.
 */
internal class Tone(sampleRate: Int) {
    private val osc = Oscillator()
    private val partialOsc = Oscillator()
    private val tremolo = Oscillator()
    private val k: Float = (2.0 * PI).toFloat() / sampleRate

    private var hzFrom = 1f
    private var hzTo = 1f
    private var glide = 1f
    private var ratio = 2f
    private var partial = 0f
    private var partialTau = 1f
    private var amp = 0f
    private var attack = 0.001f
    private var tau = 1f
    private var swellAmount = 0f
    private var swellTau = 1f
    private var tremoloRate = 0f
    private var tremoloDepth = 0f

    /** Back to silence; call before the setters below. */
    fun reset() {
        osc.reset()
        partialOsc.reset()
        tremolo.reset()
        amp = 0f
        partial = 0f
        glide = 1f
        ratio = 2f
        partialTau = 1f
        attack = 0.001f
        tau = 1f
        swellAmount = 0f
        swellTau = 1f
        tremoloDepth = 0f
        tremoloRate = 0f
    }

    /** The pitch starts at [fromHz] and moves linearly to [toHz] over `seconds`. */
    fun pitch(fromHz: Float, toHz: Float, seconds: Float) {
        hzFrom = fromHz
        hzTo = toHz
        glide = if (seconds > 0.001f) seconds else 0.001f
    }

    /** Adds a partial at [partialRatio] times the base; its level falls with time constant `seconds`. */
    fun timbre(partialRatio: Float, level: Float, seconds: Float) {
        ratio = partialRatio
        partial = level
        partialTau = seconds
    }

    /**
     * Rise of `attackSeconds`, then a decay with time constant `decayTau`. When `swell` is above
     * zero the note starts at that fraction of its level and grows to full over about 3 × `swellTau`.
     */
    fun envelope(amplitude: Float, attackSeconds: Float, decayTau: Float, swell: Float, swellTau: Float) {
        amp = amplitude
        attack = if (attackSeconds > 0.0001f) attackSeconds else 0.0001f
        tau = decayTau
        swellAmount = swell
        this.swellTau = swellTau
    }

    fun tremolo(hz: Float, depth: Float) {
        tremoloRate = hz
        tremoloDepth = depth
    }

    /** The sample at `t` seconds after the last [reset]. */
    fun render(t: Float): Float {
        val u = if (t >= glide) 1f else t / glide
        val hz = hzFrom + (hzTo - hzFrom) * u
        var s = osc.sine(hz * k)
        if (partial > 0f) {
            val p = partial * exp(-t / partialTau)
            s += p * partialOsc.sine(hz * ratio * k)
        }
        if (tremoloDepth > 0f) {
            val w = 0.5f + 0.5f * tremolo.sine(tremoloRate * k)
            s *= 1f - tremoloDepth * w
        }
        var env = if (t < attack) t / attack else exp(-(t - attack) / tau)
        if (swellAmount > 0f) env *= swellAmount + (1f - swellAmount) * (1f - exp(-t / swellTau))
        return s * env * amp
    }
}
