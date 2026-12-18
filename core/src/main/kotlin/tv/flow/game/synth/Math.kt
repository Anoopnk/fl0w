package tv.flow.game.synth

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/** Small maths helpers shared by the synth. Everything works in floats. */
internal object Maths {
    /** Frequency of a MIDI note number. */
    fun midiToHz(note: Float): Float = (440.0 * 2.0.pow((note - 69.0) / 12.0)).toFloat()

    /** The soft limiter of the contract: x / (1 + |x|), then ×0.9. */
    fun limit(x: Float): Float {
        val a = abs(x)
        return 0.9f * x / (1f + a)
    }

    /** A frequency moved by a number of semitones. */
    fun shift(hz: Float, semitones: Float): Float = (hz * 2.0.pow(semitones / 12.0)).toFloat()

    /** Gain of a level given in decibels, as a float. */
    fun db(decibels: Float): Float = (10.0.pow(decibels / 20.0)).toFloat()

    /**
     * One-pole smoothing coefficient: a value stepped once per sample moves a fraction
     * `rate` per second towards its target, reaching 1 − 1/e of the way in 1 / `rate` seconds.
     */
    fun smoothRate(rate: Float, sampleRate: Int): Float {
        val e = exp(-rate / sampleRate.toFloat())
        return 1f - e
    }

    /**
     * Fraction of the way to its target that a value smoothed at `rate` per second has travelled
     * after `seconds`, in one step.
     */
    fun blockRate(rate: Float, seconds: Float): Float {
        val e = exp(-rate * seconds)
        return 1f - e
    }

    /** Clamps a value to 0..1. */
    fun unit(v: Float): Float = if (v <= 0f) 0f else if (v >= 1f) 1f else v
}
