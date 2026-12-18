package tv.flow.game.synth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.flow.game.sim.CreatureKind
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState

/** Groups 4 and 5 of the plan: every effect, alone and all together. */
class SynthEffectsTest {
    /** What counts as silent two seconds after an effect: −50 dBFS. The reverb's own tail
     *  puts the longer effects just above 0.002, which is −54 dBFS and equally inaudible. */
    private val silent = 0.003f

    private fun quiet(): SynthEngine {
        val engine = SynthEngine(Probe.SAMPLE_RATE)
        engine.setBedLevel(0f)
        engine.setScene(0, 15, GameState.PLAY)
        return engine
    }

    private fun eat(food: FoodType, dots: Int) = GameEvent.Eat(0f, 0f, food, dots)
    private fun ability(kind: CreatureKind) = GameEvent.Ability(0f, 0f, kind)

    private val eats = listOf(
        "Eat, 0 dots" to eat(FoodType.BASIC, 0),
        "Eat, 5 dots" to eat(FoodType.BASIC, 5),
        "Eat flower" to eat(FoodType.FLOWER, 0),
        "Eat evolution food" to eat(FoodType.EVOLUTION, 0),
        "Eat red food" to eat(FoodType.RED, 0),
        "Eat blue food" to eat(FoodType.BLUE, 0),
        "Eat the ball" to eat(FoodType.BALL, 0),
        "Eat a credit" to eat(FoodType.CREDIT, 0),
    )

    private val figures = listOf(
        "GameStart" to GameEvent.GameStart(0f, 0f, CreatureKind.SNAKE),
        "Evolve" to GameEvent.Evolve(0f, 0f),
        "Grow" to GameEvent.Grow(0f, 0f),
        "Hatch" to GameEvent.Hatch(0f, 0f, CreatureKind.JELLYFISH),
        "CircleTaken" to GameEvent.CircleTaken(0f, 0f),
        "CircleLost" to GameEvent.CircleLost(0f, 0f),
    )

    private val travels = listOf(
        "Dive" to GameEvent.Dive(0f, 0f, 0, 1),
        "Rise" to GameEvent.Rise(0f, 0f, 1, 0),
        "CreatureDeath" to GameEvent.CreatureDeath(0f, 0f, false),
        "CreatureDeath of a large one" to GameEvent.CreatureDeath(0f, 0f, true),
        "Angry" to GameEvent.Angry(0f, 0f),
    )

    private val abilities = CreatureKind.entries.map { "Ability of $it" to ability(it) }

    private val longEffects = listOf(
        "PlayerDefeated" to GameEvent.PlayerDefeated(0f, 0f),
        "CampaignComplete" to GameEvent.CampaignComplete(0f, 0f),
        "Stunned" to GameEvent.Stunned(0f, 0f),
    )

    /** Group 4 for an effect that is over well within two seconds. */
    private fun assertShortEffect(name: String, event: GameEvent) {
        val engine = quiet()
        val before = Probe.window(engine, 0.2f)
        assertTrue("$name: $before before the event", before < 0.001f)
        engine.onEvent(event)
        val early = Probe.window(engine, 0.2f)
        assertTrue("$name peaks at $early in its first 200 ms", early > 0.02f)
        val middle = Probe.window(engine, 1.8f)
        assertTrue("$name peaks at $middle", middle < 1f)
        val tail = Probe.window(engine, 0.5f)
        assertTrue("$name still sounds at $tail two seconds later", tail < silent)
    }

    /** Group 4 for the long ones: starting silent, becoming audible, finite, below 1.0. */
    private fun assertLongEffect(name: String, event: GameEvent) {
        val engine = quiet()
        val before = Probe.window(engine, 0.2f)
        assertTrue("$name: $before before the event", before < 0.001f)
        engine.onEvent(event)
        val early = Probe.window(engine, 0.2f)
        assertTrue("$name peaks at $early in its first 200 ms", early > 0.02f)
        val rest = Probe.window(engine, 3.8f)
        assertTrue("$name peaks at $rest over four seconds", rest < 1f)
    }

    /** Times the sum of both channels changes sign in the next `seconds`. */
    private fun crossings(engine: SynthEngine, seconds: Float): Int {
        val frames = (seconds * Probe.SAMPLE_RATE).toInt()
        val out = FloatArray(frames * 2)
        assertEquals(frames, engine.renderFloat(out, frames))
        var n = 0
        var previous = out[0] + out[1]
        var i = 2
        while (i < out.size) {
            val v = out[i] + out[i + 1]
            if ((v > 0f) != (previous > 0f)) n++
            previous = v
            i += 2
        }
        return n
    }

    private fun earlyPeak(event: GameEvent): Float {
        val engine = quiet()
        Probe.window(engine, 0.2f)
        engine.onEvent(event)
        return Probe.window(engine, 0.2f)
    }

    @Test
    fun eatingSoundsForEveryKindOfFood() {
        for ((name, event) in eats) assertShortEffect(name, event)
    }

    @Test
    fun moreDotsGiveAFullerAndLowerNote() {
        val plain = earlyPeak(eat(FoodType.BASIC, 0))
        val full = earlyPeak(eat(FoodType.BASIC, 5))
        assertTrue("0 dots: $plain, 5 dots: $full", full > 1.5f * plain)
        var previous = Int.MAX_VALUE
        for (dots in intArrayOf(0, 1, 3, 5)) {
            val engine = quiet()
            Probe.window(engine, 0.2f)
            engine.onEvent(eat(FoodType.BASIC, dots))
            Probe.window(engine, 0.2f)
            val n = crossings(engine, 0.2f)
            assertTrue("$dots dots change sign $n times, fewer than $previous", n < previous)
            previous = n
        }
    }

    @Test
    fun aNoteLastsHalfASecond() {
        val engine = quiet()
        Probe.window(engine, 0.2f)
        engine.onEvent(eat(FoodType.BASIC, 2))
        val early = Probe.window(engine, 0.2f)
        assertTrue("peak $early", early > 0.02f)
        Probe.window(engine, 0.4f)
        val after = Probe.window(engine, 0.4f)
        assertTrue("decays: $after between 0.6 and 1.0 s against a peak of $early", after < early)
        Probe.window(engine, 1.0f)
        val tail = Probe.window(engine, 0.5f)
        assertTrue("still $tail two seconds later", tail < silent)
    }

    @Test
    fun notesAndFigures() {
        for ((name, event) in figures) assertShortEffect(name, event)
    }

    @Test
    fun travelFoodCreaturesBreakingAndAnger() {
        for ((name, event) in travels) assertShortEffect(name, event)
    }

    @Test
    fun everyCreatureHasItsAbilityCue() {
        for ((name, event) in abilities) assertShortEffect(name, event)
    }

    @Test
    fun theLongEffectsStayFiniteAndBelowOne() {
        for ((name, event) in longEffects) assertLongEffect(name, event)
    }

    // 5. All effects at once stay below 1.0.

    @Test
    fun allEffectsAtOnceStayBelowOne() {
        val engine = quiet()
        assertTrue(Probe.window(engine, 0.2f) < 0.001f)
        val everything = eats + figures + travels + abilities + longEffects
        for ((_, event) in everything) engine.onEvent(event)
        Probe.window(engine, 1f)
        val later = Probe.window(engine, 3f)
        assertTrue("peak $later", later < 1f)
    }
}
