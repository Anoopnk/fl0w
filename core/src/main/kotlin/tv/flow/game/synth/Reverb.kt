package tv.flow.game.synth

/**
 * A Freeverb-style network: eight feedback comb filters and four all-passes per channel, the
 * right channel slightly longer than the left. All buffers are allocated at construction.
 */
internal class Reverb(sampleRate: Int) {
    private val scale: Float = sampleRate / 44100f
    private val room: Float = 0.6f

    /** Wet level before the engine's mix; leaves the result at `outL` and `outR`. */
    var outL: Float = 0f
        private set
    var outR: Float = 0f
        private set

    private val combL: Array<FloatArray>
    private val combR: Array<FloatArray>
    private val combIdxL = IntArray(COMBS)
    private val combIdxR = IntArray(COMBS)
    private val dampL = FloatArray(COMBS)
    private val dampR = FloatArray(COMBS)
    private val allL: Array<FloatArray>
    private val allR: Array<FloatArray>
    private val allIdxL = IntArray(ALLPASSES)
    private val allIdxR = IntArray(ALLPASSES)

    private val feedback: Float = room * 0.28f + 0.7f
    private val damp2: Float = 0.35f
    private val damp1: Float = 1f - damp2

    init {
        combL = Array(COMBS) { i -> FloatArray(length(COMB_TUNING[i])) }
        combR = Array(COMBS) { i -> FloatArray(length(COMB_TUNING[i] + STEREO_SPREAD)) }
        allL = Array(ALLPASSES) { i -> FloatArray(length(ALLPASS_TUNING[i])) }
        allR = Array(ALLPASSES) { i -> FloatArray(length(ALLPASS_TUNING[i] + STEREO_SPREAD)) }
    }

    private fun length(samplesAt44100: Int): Int {
        val n = Math.round(samplesAt44100 * scale)
        return if (n < 1) 1 else n
    }

    /** Adds one stereo frame; the wet result is then readable from [outL] and [outR]. */
    fun process(l: Float, r: Float) {
        val inputL = l * INPUT_GAIN
        val inputR = r * INPUT_GAIN
        var wetL = 0f
        var wetR = 0f
        for (i in 0 until COMBS) {
            wetL += comb(combL[i], i, inputL, true)
            wetR += comb(combR[i], i, inputR, false)
        }
        for (i in 0 until ALLPASSES) {
            wetL = allPass(allL[i], i, wetL, true)
            wetR = allPass(allR[i], i, wetR, false)
        }
        outL = wetL
        outR = wetR
    }

    private fun comb(buf: FloatArray, i: Int, input: Float, left: Boolean): Float {
        val idx = if (left) combIdxL[i] else combIdxR[i]
        val y = buf[idx]
        val d = y * damp2 + (if (left) dampL[i] else dampR[i]) * damp1
        if (left) dampL[i] = d else dampR[i] = d
        buf[idx] = input + d * feedback
        val next = if (idx + 1 == buf.size) 0 else idx + 1
        if (left) combIdxL[i] = next else combIdxR[i] = next
        return y
    }

    private fun allPass(buf: FloatArray, i: Int, input: Float, left: Boolean): Float {
        val idx = if (left) allIdxL[i] else allIdxR[i]
        val bufOut = buf[idx]
        val out = bufOut - input
        buf[idx] = input + bufOut * 0.5f
        val next = if (idx + 1 == buf.size) 0 else idx + 1
        if (left) allIdxL[i] = next else allIdxR[i] = next
        return out
    }

    fun reset() {
        for (b in combL) b.fill(0f)
        for (b in combR) b.fill(0f)
        for (b in allL) b.fill(0f)
        for (b in allR) b.fill(0f)
        combIdxL.fill(0)
        combIdxR.fill(0)
        dampL.fill(0f)
        dampR.fill(0f)
        allIdxL.fill(0)
        allIdxR.fill(0)
        outL = 0f
        outR = 0f
    }

    companion object {
        private const val COMBS = 8
        private const val ALLPASSES = 4
        /** Sample lengths at 44.1 kHz, as in Freeverb. */
        private val COMB_TUNING = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617)
        private val ALLPASS_TUNING = intArrayOf(556, 441, 341, 225)
        private const val STEREO_SPREAD = 23
        /** The network resonates; this keeps its output near the level of its input. */
        private const val INPUT_GAIN = 0.05f
    }
}
