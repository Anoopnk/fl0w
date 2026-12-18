package tv.flow.game.synth

import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState
import kotlin.math.roundToInt

/**
 * All the sound of the game, synthesised sample by sample. Pure Kotlin: no clock, no platform,
 * no allocation in [render]. See the architecture's audio contract for the public methods.
 */
class SynthEngine(val sampleRate: Int) {
    private val noise = Noise(SEED)
    private val bed = Bed(sampleRate)
    private val pool = EffectPool(sampleRate, noise)
    private val reverb = Reverb(sampleRate)
    private val scene = Scene()
    private val mixL = FloatArray(MAX_BLOCK)
    private val mixR = FloatArray(MAX_BLOCK)
    private val scratch = FloatArray(2 * MAX_BLOCK)

    private var muted = false
    private var paused = false
    private var released = false
    private var bedLevel = 1f

    /** Values smoothed once per block: bed gain, low-pass coefficient, output gain. */
    private var bedGain = 0f
    private var coefficient = 0f
    private var outGain = 0f

    init {
        scene.set(-1, 0, GameState.CONTROLS)
        bed.setHarmony(scene.band, scene.root, 0, 0f)
        pool.setHarmony(scene.band, scene.root)
    }

    /** Fills `pcm` with interleaved stereo 16-bit samples and returns the number of frames written. */
    fun render(pcm: ShortArray, frames: Int): Int {
        val count = frames.coerceAtMost(pcm.size / 2)
        if (count <= 0 || released) return 0
        var done = 0
        while (done < count) {
            val n = Math.min(MAX_BLOCK, count - done)
            renderFloat(scratch, n)
            var s = 2 * done
            for (i in 0 until 2 * n) {
                val v = (toSample(scratch[i]) * 32767f).roundToInt()
                pcm[s] = v.toShort()
                s++
            }
            done += n
        }
        return count
    }

    /** Same as render, in floats before conversion. For tests and diagnostics. */
    fun renderFloat(out: FloatArray, frames: Int): Int {
        val count = frames.coerceAtMost(out.size / 2)
        if (count <= 0 || released) return 0
        var done = 0
        while (done < count) {
            val n = Math.min(MAX_BLOCK, count - done)
            if (muted) {
                mixL.fill(0f, 0, n)
                mixR.fill(0f, 0, n)
            } else {
                process(n)
            }
            var o = 2 * done
            for (i in 0 until n) {
                out[o] = mixL[i]
                out[o + 1] = mixR[i]
                o += 2
            }
            done += n
        }
        return count
    }

    fun setScene(depth: Int, maxDepth: Int, state: GameState) {
        if (released) return
        scene.set(depth, maxDepth, state)
        pool.setHarmony(scene.band, scene.root)
        if (scene.harmonyChanged) {
            val finale = state == GameState.COMPLETE
            val glide = if (finale) Scene.FINALE_SECONDS else Bed.GLIDE_SECONDS
            val chord = if (finale) 0 else bed.chordIndex
            val octaves = if (finale) 12 else 0
            bed.setHarmony(scene.band, scene.root + octaves, chord, glide)
        }
    }

    fun onEvent(event: GameEvent) {
        if (released || muted) return
        pool.trigger(event)
    }

    fun setPaused(paused: Boolean) {
        this.paused = paused
    }

    fun setMuted(muted: Boolean) {
        if (this.muted == muted) return
        this.muted = muted
        if (muted) {
            pool.clear()
            reverb.reset()
            bed.reset()
        }
        // Whatever was in flight is gone: come back in with a short fade.
        outGain = 0f
    }

    /** Test hook: 0..1 level of the ambient bed. */
    fun setBedLevel(level: Float) {
        bedLevel = Maths.unit(level)
    }

    fun release() {
        released = true
        pool.clear()
    }

    /** Renders `n` frames of the whole signal flow into [mixL] and [mixR]; `n` is at most [MAX_BLOCK]. */
    private fun process(n: Int) {
        val seconds = n.toFloat() / sampleRate
        val bedTarget = scene.gainTarget * bedLevel
        val kTone = Maths.blockRate(TONE_RATE, seconds)
        val kOut = Maths.blockRate(OUTPUT_RATE, seconds)
        val targetCoefficient = OnePole.coefficient(scene.cutoffTarget, sampleRate)
        val g1 = bedGain + kTone * (bedTarget - bedGain)
        val c1 = coefficient + kTone * (targetCoefficient - coefficient)
        val o1 = outGain + kOut * ((if (paused) 0f else 1f) - outGain)

        mixL.fill(0f, 0, n)
        mixR.fill(0f, 0, n)
        if (bedTarget > 0f || bedGain > 0f) bed.add(mixL, mixR, n, coefficient, c1, bedGain, g1)
        pool.add(mixL, mixR, n)

        val dOut = (o1 - outGain) / n
        var o = outGain
        for (i in 0 until n) {
            reverb.process(mixL[i], mixR[i])
            mixL[i] = Maths.limit(mixL[i] * DRY + reverb.outL * WET) * o
            mixR[i] = Maths.limit(mixR[i] * DRY + reverb.outR * WET) * o
            o += dOut
        }
        bedGain = g1
        coefficient = c1
        outGain = o1
        scene.advance(seconds)
    }

    /** Clamps to −1..1; a NaN (which no clamp catches, and rounding would throw on) becomes silence. */
    private fun toSample(x: Float): Float = if (x != x) 0f else if (x > 1f) 1f else if (x < -1f) -1f else x

    companion object {
        /** The largest block rendered in one pass; longer requests are split. */
        const val MAX_BLOCK = 4096
        private const val SEED = 0x5EED
        /** Wet share of the reverb in the mix. */
        private const val WET = 0.45f
        private const val DRY = 1f - WET
        /** Per second: tone and level follow a scene change in about a second; the pause gate is quick. */
        private const val TONE_RATE = 4f
        private const val OUTPUT_RATE = 25f
    }
}
