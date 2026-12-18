package tv.flow.game.synth

import kotlin.math.PI
import kotlin.math.exp

/**
 * A one-pole filter whose state lives in a field. `a` is the blending coefficient
 * (`0` freezes, `1` passes everything), so the cutoff may move per sample without clicks.
 */
internal class OnePole {
    private var y: Float = 0f

    fun lowPass(x: Float, a: Float): Float {
        y += a * (x - y)
        return y
    }

    fun highPass(x: Float, a: Float): Float = x - lowPass(x, a)

    fun reset() {
        y = 0f
    }

    companion object {
        private const val TWO_PI: Float = (2.0 * PI).toFloat()

        /** Coefficient for a cut-off of `hz`, for a low-pass. */
        fun coefficient(hz: Float, sampleRate: Int): Float {
            val f = if (hz < 5f) 5f else if (hz > 0.45f * sampleRate) 0.45f * sampleRate else hz
            return 1f - exp(-TWO_PI * f / sampleRate)
        }
    }
}

/** Three one-pole low-passes in series: 18 dB per octave, enough to make the abyss sound distant. */
internal class LowPass3 {
    private val p1 = OnePole()
    private val p2 = OnePole()
    private val p3 = OnePole()

    /** `coefficient` comes from [OnePole.coefficient]; it may change per sample. */
    fun process(x: Float, coefficient: Float): Float =
        p3.lowPass(p2.lowPass(p1.lowPass(x, coefficient), coefficient), coefficient)

    fun reset() {
        p1.reset()
        p2.reset()
        p3.reset()
    }
}
