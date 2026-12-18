package tv.flow.game.synth

import kotlin.math.PI
import kotlin.math.sin

/** A phase accumulator. The increment is passed in, so frequency may glide from sample to sample. */
internal class Oscillator {
    var phase: Float = 0f
        private set

    /** Advances and returns a sine. */
    fun sine(increment: Float): Float {
        var p = phase + increment
        if (p >= TWO_PI) p -= TWO_PI
        phase = p
        return sin(p)
    }

    /** Advances and returns a triangle in −1..1. Its few high harmonics are what gives the bed its body. */
    fun triangle(increment: Float): Float {
        var p = phase + increment
        if (p >= TWO_PI) p -= TWO_PI
        phase = p
        val t = p * (2f / PI.toFloat())
        return when {
            p < HALF_PI -> t
            p < THREE_HALF_PI -> 2f - t
            else -> t - 4f
        }
    }

    /** Cycles per sample of a frequency. */
    fun increment(hz: Float, sampleRate: Int): Float = TWO_PI * hz / sampleRate

    fun reset() {
        phase = 0f
    }

    companion object {
        private const val TWO_PI: Float = (2.0 * PI).toFloat()
        private const val HALF_PI: Float = (0.5 * PI).toFloat()
        private const val THREE_HALF_PI: Float = (1.5 * PI).toFloat()
    }
}
