package tv.flow.game.synth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.flow.game.sim.CreatureKind
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState

/** Group 6 of the plan (determinism) and the tone of the bed in every state. */
class SynthDeterminismTest {
    private val events = arrayOf(
        GameEvent.Eat(0f, 0f, FoodType.BASIC, 3),
        GameEvent.CreatureDeath(1f, 2f, true),
        GameEvent.Ability(0f, 0f, CreatureKind.JELLYFISH),
        GameEvent.Dive(0f, 0f, 3, 4),
        GameEvent.Hatch(0f, 0f, CreatureKind.MANTA),
    )
    private val scenes = arrayOf(
        Triple(3, 15, GameState.PLAY),
        Triple(4, 15, GameState.LEVEL_CHANGE),
        Triple(4, 15, GameState.PLAY),
        Triple(4, 15, GameState.PAUSE),
        Triple(4, 15, GameState.COMPLETE),
        Triple(-1, 0, GameState.POOL),
        Triple(0, 15, GameState.PLAY),
    )

    /** Feeds a fixed script of scene changes, events, a pause and a mute; returns a hash of all it played. */
    private fun playOut(engine: SynthEngine, changeOneEvent: Boolean): Long {
        val out = FloatArray(Probe.BLOCK * 2)
        var scene = 0
        var hash = 1L
        for (block in 0 until 260) {
            if (block % 25 == 0) {
                val (depth, maxDepth, state) = scenes[scene % scenes.size]
                scene++
                engine.setScene(depth, maxDepth, state)
            }
            if (block % 7 == 3) {
                var event = events[(block / 7) % events.size]
                if (changeOneEvent && block == 17) event = GameEvent.Grow(0f, 0f)
                engine.onEvent(event)
            }
            if (block == 150) engine.setPaused(true)
            if (block == 160) engine.setPaused(false)
            if (block == 200) engine.setMuted(true)
            if (block == 210) engine.setMuted(false)
            assertEquals(Probe.BLOCK, engine.renderFloat(out, Probe.BLOCK))
            for (v in out) hash = hash * 31L + v.toRawBits()
        }
        return hash
    }

    // 6. Two engines fed the same calls produce identical buffers.

    @Test
    fun theSameScriptPlaysTheSameTwice() {
        assertEquals(playOut(SynthEngine(Probe.SAMPLE_RATE), false), playOut(SynthEngine(Probe.SAMPLE_RATE), false))
    }

    @Test
    fun twoEnginesFedTheSameCallsProduceIdenticalBuffers() {
        val first = SynthEngine(Probe.SAMPLE_RATE)
        val second = SynthEngine(Probe.SAMPLE_RATE)
        val a = FloatArray(Probe.BLOCK * 2)
        val b = FloatArray(Probe.BLOCK * 2)
        var scene = 0
        var identical = 0
        var nonSilent = 0
        for (block in 0 until 260) {
            if (block % 25 == 0) {
                val (depth, maxDepth, state) = scenes[scene % scenes.size]
                scene++
                first.setScene(depth, maxDepth, state)
                second.setScene(depth, maxDepth, state)
            }
            if (block % 7 == 3) {
                val event = events[(block / 7) % events.size]
                first.onEvent(event)
                second.onEvent(event)
            }
            if (block == 150) {
                first.setPaused(true)
                second.setPaused(true)
            }
            if (block == 160) {
                first.setPaused(false)
                second.setPaused(false)
            }
            if (block == 200) {
                first.setMuted(true)
                second.setMuted(true)
            }
            if (block == 210) {
                first.setMuted(false)
                second.setMuted(false)
            }
            assertEquals(Probe.BLOCK, first.renderFloat(a, Probe.BLOCK))
            assertEquals(Probe.BLOCK, second.renderFloat(b, Probe.BLOCK))
            if (a.contentEquals(b)) identical++
            if (a.any { it != 0f }) nonSilent++
        }
        assertEquals(260, identical)
        assertTrue("only $nonSilent blocks carry sound", nonSilent > 200)
    }

    @Test
    fun aDifferentEventMakesADifferentSound() {
        val same = playOut(SynthEngine(Probe.SAMPLE_RATE), changeOneEvent = false)
        val other = playOut(SynthEngine(Probe.SAMPLE_RATE), changeOneEvent = true)
        assertNotEquals(same, other)
    }

    /** Peak of the bed between two and four seconds after the scene became `state` at level 3. */
    private fun bedPeakIn(state: GameState): Float {
        val engine = SynthEngine(Probe.SAMPLE_RATE)
        engine.setScene(3, 15, GameState.PLAY)
        Probe.window(engine, 1f)
        engine.setScene(3, 15, state)
        Probe.window(engine, 2f)
        return Probe.window(engine, 2f)
    }

    @Test
    fun theBedIsSofterOnMenusAndWhenDucked() {
        val play = bedPeakIn(GameState.PLAY)
        assertTrue("peak $play", play > 0.02f)
        for (state in listOf(GameState.PAUSE, GameState.HURT, GameState.LEVEL_CHANGE)) {
            val ducked = bedPeakIn(state)
            assertTrue("$state peaks at $ducked against $play", ducked < 0.7f * play)
        }
        for (state in listOf(GameState.CONTROLS, GameState.LOGO, GameState.POOL)) {
            val menu = bedPeakIn(state)
            assertTrue("$state peaks at $menu against $play", menu < 0.9f * play)
        }
    }

    @Test
    fun theEndingIsACrescendo() {
        val play = bedPeakIn(GameState.PLAY)
        val complete = bedPeakIn(GameState.COMPLETE)
        assertTrue("$complete against $play", complete > 1.15f * play)
    }
}
