package tv.flow.game.synth

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Listens to an engine: renders block after block and folds what comes out into a peak and a
 * finiteness flag. One probe per stretch of time that a test wants to measure.
 */
internal class Probe {
    private val block = FloatArray(BLOCK * 2)

    /** Largest absolute sample heard so far. */
    var peak: Float = 0f
        private set

    /** False as soon as a sample was NaN or infinite. */
    var finite: Boolean = true
        private set

    /** Frames asked for in the last [listen]; what the engine said it wrote. */
    var wrote: Int = 0
        private set

    /** Renders `seconds` more audio from `engine`. */
    fun listen(engine: SynthEngine, seconds: Float) {
        val frames = (seconds * SAMPLE_RATE).roundToInt()
        var done = 0
        while (done < frames) {
            val n = minOf(BLOCK, frames - done)
            wrote = engine.renderFloat(block, n)
            check(wrote == n) { "asked for $n frames, the engine wrote $wrote" }
            for (i in 0 until 2 * n) {
                val v = block[i]
                if (!v.isFinite()) finite = false
                val a = abs(v)
                if (a > peak) peak = a
            }
            done += n
        }
    }

    /** The peak of the next `seconds` of `engine`. */
    companion object {
        const val SAMPLE_RATE = 44100

        /** The block the audio engine streams in. */
        const val BLOCK = 1024

        fun window(engine: SynthEngine, seconds: Float): Float {
            val probe = Probe()
            probe.listen(engine, seconds)
            check(probe.finite) { "the output is not finite" }
            return probe.peak
        }
    }
}
