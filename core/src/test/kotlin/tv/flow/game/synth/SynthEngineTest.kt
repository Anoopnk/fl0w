package tv.flow.game.synth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState
import kotlin.math.abs
import kotlin.math.max

/** Groups 1, 2, 3 and 7 of the plan, on the engine as a whole. */
class SynthEngineTest {
    /** A playing engine on the first level, unless told otherwise. */
    private fun playing(depth: Int = 0, maxDepth: Int = 15): SynthEngine {
        val engine = SynthEngine(Probe.SAMPLE_RATE)
        engine.setScene(depth, maxDepth, GameState.PLAY)
        return engine
    }

    // 1. renderFloat fills frames × 2 values and returns frames; all finite; peak ≤ 1.0.

    @Test
    fun renderFloatFillsExactlyTheFramesAskedFor() {
        val engine = playing()
        val out = FloatArray(300 * 2 + 6)
        out.fill(Float.NaN)
        assertEquals(300, engine.renderFloat(out, 300))
        for (i in 0 until 600) {
            assertTrue("sample $i is ${out[i]}", out[i].isFinite())
            assertTrue("sample $i is ${out[i]}", abs(out[i]) <= 1f)
        }
        for (i in 600 until out.size) assertTrue("sample $i was written", out[i].isNaN())
    }

    @Test
    fun requestsLongerThanOneBlockAreSplitAndStayFinite() {
        val engine = playing()
        engine.onEvent(GameEvent.CreatureDeath(0f, 0f, true))
        val out = FloatArray(9000 * 2)
        assertEquals(9000, engine.renderFloat(out, 9000))
        var peak = 0f
        for (v in out) {
            assertTrue("sample $v", v.isFinite())
            peak = max(peak, abs(v))
        }
        assertTrue("peak $peak", peak <= 1f)
        assertTrue("peak $peak", peak > 0.02f)
    }

    @Test
    fun requestsBeyondTheBufferAreCutToItAndEmptyOnesWriteNothing() {
        val engine = playing()
        val out = FloatArray(10)
        assertEquals(5, engine.renderFloat(out, 100))
        assertEquals(0, engine.renderFloat(out, 0))
        val pcm = ShortArray(6)
        assertEquals(3, engine.render(pcm, 50))
        assertEquals(0, engine.render(pcm, 0))
    }

    @Test
    fun renderAndRenderFloatAgree() {
        val asShorts = playing()
        val asFloats = playing()
        val pcm = ShortArray(Probe.BLOCK * 2)
        val out = FloatArray(Probe.BLOCK * 2)
        for (block in 0 until 3) {
            if (block == 1) {
                asShorts.onEvent(GameEvent.CircleLost(0f, 0f))
                asFloats.onEvent(GameEvent.CircleLost(0f, 0f))
            } else if (block == 2) {
                asShorts.onEvent(GameEvent.Rise(0f, 0f, 1, 0))
                asFloats.onEvent(GameEvent.Rise(0f, 0f, 1, 0))
            }
            assertEquals(Probe.BLOCK, asShorts.render(pcm, Probe.BLOCK))
            assertEquals(Probe.BLOCK, asFloats.renderFloat(out, Probe.BLOCK))
            for (i in out.indices) {
                assertEquals("sample $i", Math.round(out[i] * 32767f), pcm[i].toInt())
            }
        }
    }

    // 2. After one second of scene PLAYING at depth 0 the bed is audible: peak above 0.02.

    @Test
    fun theBedIsAudibleAfterASecondOfPlay() {
        for (depth in intArrayOf(0, 7, 15)) {
            val engine = playing(depth)
            Probe.window(engine, 1f)
            val peak = Probe.window(engine, 0.5f)
            assertTrue("depth $depth peaks at $peak", peak > 0.02f)
        }
    }

    @Test
    fun theBedPlaysOnTheMenuScreensToo() {
        val engine = SynthEngine(Probe.SAMPLE_RATE)
        engine.setScene(-1, 0, GameState.POOL)
        Probe.window(engine, 1f)
        val peak = Probe.window(engine, 0.5f)
        assertTrue("peak $peak", peak > 0.02f)
    }

    // 3. Muted output is all zeros; paused output falls below 0.001 within one second.

    @Test
    fun mutedOutputIsAllZerosAndUnmutingBringsTheBedBack() {
        val engine = playing()
        Probe.window(engine, 1f)
        engine.setMuted(true)
        engine.onEvent(GameEvent.Eat(0f, 0f, FoodType.BASIC, 5))
        val probe = Probe()
        probe.listen(engine, 1f)
        assertEquals(0.0, probe.peak.toDouble(), 0.0)
        engine.setMuted(false)
        Probe.window(engine, 1f)
        val peak = Probe.window(engine, 0.5f)
        assertTrue("peak $peak", peak > 0.02f)
    }

    @Test
    fun pausedOutputFallsSilentWithinASecondAndComesBack() {
        val engine = playing()
        Probe.window(engine, 1f)
        engine.setPaused(true)
        Probe.window(engine, 1f)
        val silent = Probe.window(engine, 0.2f)
        assertTrue("peak $silent", silent < 0.001f)
        engine.setPaused(false)
        val back = Probe.window(engine, 1f)
        assertTrue("peak $back", back > 0.02f)
    }

    // 7. After release, render returns 0.

    @Test
    fun afterReleaseRenderReturnsZeroWhateverElseIsCalled() {
        val engine = playing()
        val pcm = ShortArray(Probe.BLOCK * 2)
        assertEquals(Probe.BLOCK, engine.render(pcm, Probe.BLOCK))
        engine.release()
        assertEquals(0, engine.render(pcm, Probe.BLOCK))
        assertEquals(0, engine.renderFloat(FloatArray(64), 32))
        engine.setScene(1, 15, GameState.PLAY)
        engine.onEvent(GameEvent.Grow(0f, 0f))
        engine.setMuted(false)
        engine.setPaused(false)
        assertEquals(0, engine.render(pcm, Probe.BLOCK))
    }
}
