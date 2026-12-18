package tv.flow.game.synth

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Filtered noise with a hump for an envelope: it rises to a peak, then falls to silence. It is the
 * breath of a boost and the rumble under a level change, and it adds a touch of grit to thuds.
 */
internal class Breath(private val sampleRate: Int, private val noise: Noise) {
    private val lowPass = OnePole()
    private val highPass = OnePole()
    private val halfPi: Float = (0.5 * PI).toFloat()

    private var lowA = 0f
    private var highA = 0f
    private var amp = 0f
    private var peakT = 0.1f
    private var duration = 0f

    /** Back to silence. */
    fun reset() {
        lowPass.reset()
        highPass.reset()
        amp = 0f
    }

    /**
     * @param lowPassHz cut-off above which the noise is softened; 0 leaves the highs in.
     * @param highPassHz cut-off below which the noise is removed; 0 keeps the lows.
     * @param peakSeconds when the hump reaches its full [amplitude].
     * @param seconds when it is silent again.
     */
    fun set(lowPassHz: Float, highPassHz: Float, amplitude: Float, peakSeconds: Float, seconds: Float) {
        lowA = if (lowPassHz > 0f) OnePole.coefficient(lowPassHz, sampleRate) else 1f
        highA = if (highPassHz > 0f) OnePole.coefficient(highPassHz, sampleRate) else 0f
        amp = amplitude
        peakT = if (peakSeconds > 0.0001f) peakSeconds else 0.0001f
        duration = if (seconds > peakT) seconds else peakT
    }

    /** The sample at `t` seconds after the last [set]; zero from `duration` on. */
    fun render(t: Float): Float {
        if (t >= duration || amp <= 0f) return 0f
        val s = highPass.highPass(lowPass.lowPass(noise.next(), lowA), highA)
        val env = if (t < peakT) {
            sin(halfPi * t / peakT)
        } else {
            cos(halfPi * (t - peakT) / (duration - peakT))
        }
        return s * env * amp
    }
}
