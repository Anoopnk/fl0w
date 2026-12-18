package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DigestionTest {
    /** A game whose logo plane is emptied, to be used as the arena. */
    private fun arena(): Game = Game(7L).also { it.playerPlane.foodList.clear() }

    private fun tick(g: Game, steps: Int) {
        for (i in 0 until steps) g.digest(g.player, g.playerPlane, DT)
    }

    private fun dots(p: Organism): List<Int> = p.segments.map { it.dots }

    private fun growBody(p: Organism, segments: Int) {
        while (p.segments.size < segments) p.addSegment()
    }

    @Test
    fun aOneDotFoodFillsOnlyTheHead() {
        val g = arena()
        val p = g.player
        g.swallow(p, g.playerPlane, 1)
        assertEquals(listOf(1, 0, 0), dots(p))
        assertEquals(0, p.dotsInTransit)
        assertEquals(-1, p.transitIndex)
        assertEquals(0f, p.digestionTimer, 0f)
        tick(g, 60)
        assertEquals(listOf(1, 0, 0), dots(p))
        assertEquals(3, p.segments.size)
        assertTrue(g.playerPlane.food.isEmpty())
        assertTrue(g.drainEvents().isEmpty())
    }

    @Test
    fun aFiveDotFoodMovesOneSegmentEveryQuarterSecond() {
        val g = arena()
        val p = g.player
        growBody(p, 6)
        g.swallow(p, g.playerPlane, 5)
        assertEquals(listOf(1, 0, 0, 0, 0, 0), dots(p))
        assertEquals(4, p.dotsInTransit)
        assertEquals(0, p.transitIndex)
        assertTrue(p.digesting())
        tick(g, 12)
        assertEquals(listOf(1, 0, 0, 0, 0, 0), dots(p))
        tick(g, 8)
        assertEquals(listOf(1, 1, 0, 0, 0, 0), dots(p))
        assertEquals(1, p.transitIndex)
        tick(g, 15)
        assertEquals(listOf(1, 1, 1, 0, 0, 0), dots(p))
        tick(g, 30)
        assertEquals(listOf(1, 1, 1, 1, 1, 0), dots(p))
        assertEquals(0, p.dotsInTransit)
        assertEquals(-1, p.transitIndex)
        assertFalse(p.digesting())
        assertEquals(6, p.segments.size)
        assertTrue(g.drainEvents().isEmpty())
    }

    @Test
    fun anEvolvedSegmentHoldsAsManyDotsAsItsStage() {
        val g = arena()
        val p = g.player
        growBody(p, 5)
        assertTrue(p.evolve())
        assertEquals(2, p.head.stage)
        g.swallow(p, g.playerPlane, 3)
        assertEquals(listOf(2, 0, 0, 0, 0), dots(p))
        tick(g, 16)
        assertEquals(listOf(2, 1, 0, 0, 0), dots(p))
    }

    @Test
    fun fillingEverySegmentAddsOneAndClearsTheDots() {
        val g = arena()
        val p = g.player
        g.swallow(p, g.playerPlane, 3)
        tick(g, 40)
        assertEquals(4, p.segments.size)
        assertEquals(listOf(0, 0, 0, 0), dots(p))
        assertEquals(0, p.dotsInTransit)
        assertEquals(0, p.segments[3].stage)
        assertFalse(p.segments[3].hasCircle)
        val events = g.drainEvents()
        assertEquals(1, events.count { it is GameEvent.Grow })
    }

    @Test
    fun leftoverDotsLeaveAtTheTailAsFood() {
        val g = arena()
        val p = g.player
        p.head.dots = 1
        p.segments[1].dots = 1
        g.swallow(p, g.playerPlane, 5)
        tick(g, 40)
        assertEquals(4, p.segments.size)
        assertEquals(listOf(0, 0, 0, 0), dots(p))
        assertEquals(0, p.dotsInTransit)
        val food = g.playerPlane.food
        assertEquals(1, food.size)
        assertEquals(FoodType.BASIC, food[0].type)
        assertEquals(4, food[0].dots)
        assertEquals(Tuning.R_BASIC + 4 * Tuning.R_PER_DOT, food[0].r, 1e-4f)
    }

    @Test
    fun angryOrBoostingCreaturesDigestTwiceAsFast() {
        val g = arena()
        val p = g.player
        growBody(p, 6)
        p.status = Status.ANGRY
        g.swallow(p, g.playerPlane, 5)
        tick(g, 10)
        assertEquals(listOf(1, 1, 0, 0, 0, 0), dots(p))
        p.status = Status.NORMAL
        p.boostHeld = true
        tick(g, 8)
        assertEquals(listOf(1, 1, 1, 0, 0, 0), dots(p))
    }

    @Test
    fun atTwentyFourBodySegmentsTheLeastEvolvedSegmentEvolves() {
        val g = arena()
        val p = g.player
        growBody(p, 25)
        for (i in 1 until 25) p.segments[i].dots = 1
        g.swallow(p, g.playerPlane, 1)
        assertEquals(25, p.segments.size)
        assertEquals(listOf(0, 0, 0), dots(p).subList(0, 3))
        assertTrue(p.segments.all { it.dots == 0 })
        assertTrue(p.segments[1].hasCircle && p.segments[1].circleLit)
        assertEquals(1, p.segments[1].stage)
        assertEquals(2, p.litCircles())
        val events = g.drainEvents()
        assertEquals(1, events.count { it is GameEvent.Evolve })
        assertEquals(0, events.count { it is GameEvent.Grow })
    }

    /** Feeds one evolution food and lets it act; returns the ticks it needed. */
    private fun feed(g: Game): Int {
        val p = g.player
        g.swallowEvolution(p)
        var n = 0
        while (p.evolutionsInTransit > 0 && n < 400) {
            g.digest(p, g.playerPlane, 10f)
            n++
        }
        return n
    }

    @Test
    fun evolutionFoodGivesACircleThenStagesAndStopsAtTheCap() {
        val g = arena()
        val p = g.player
        growBody(p, 10)
        assertEquals(1, feed(g))
        assertEquals(2, p.head.stage)
        feed(g)
        feed(g)
        assertEquals(1, feed(g))
        assertEquals(5, p.head.stage)
        assertEquals(2, feed(g))
        assertEquals(1, p.segments[1].stage)
        assertTrue(p.segments[1].hasCircle && p.segments[1].circleLit)
        assertEquals(2, p.litCircles())
        assertEquals(Tuning.RADIUS * (1f + 5 * Tuning.STAGE_GROWTH), p.headRadius, 1e-4f)
        repeat(31) { feed(g) }
        assertEquals(8, p.litCircles())
        assertEquals(8, p.circles())
        repeat(4) { feed(g) }
        assertEquals("no ninth circle", 8, p.litCircles())
        assertEquals(8, p.circles())
        assertTrue(p.segments[1].stage > 1)
        assertEquals(0, p.evolutionsInTransit)
        assertEquals(-1, p.transitIndex)
        // Thirty-five steps of evolution made eight circles, the seventh still at stage 1. The next four
        // foods take that one to stage 5; the fortieth finds nothing left to evolve and leaves unused.
        assertEquals(5, p.segments[7].stage)
        assertEquals(39, g.drainEvents().count { it is GameEvent.Evolve })
        assertEquals(1, g.playerPlane.food.count { it.type == FoodType.EVOLUTION })
    }

    @Test
    fun theMantaStopsAtThreeCircles() {
        val g = arena()
        g.hatch(CreatureKind.MANTA, 0f, 0f)
        val p = g.player
        g.drainEvents()
        repeat(20) { feed(g) }
        assertEquals(3, p.litCircles())
        assertEquals(3, p.circles())
        assertEquals(5, p.segments[0].stage)
        assertEquals(5, p.segments[1].stage)
        assertEquals(5, p.segments[2].stage)
        // Six of the twenty were more than a fully evolved Manta can use: they are back as food.
        assertEquals(6, g.playerPlane.food.count { it.type == FoodType.EVOLUTION })
        assertEquals(14, g.drainEvents().count { it is GameEvent.Evolve })
    }

    @Test
    fun evolutionFoodTakesAQuarterSecondPerSegmentItPasses() {
        val g = arena()
        val p = g.player
        g.swallowEvolution(p)
        tick(g, 10)
        assertEquals(1, p.head.stage)
        assertEquals(1, p.evolutionsInTransit)
        assertEquals(0, p.transitIndex)
        tick(g, 10)
        assertEquals(2, p.head.stage)
        assertEquals(0, p.evolutionsInTransit)
        repeat(3) { feed(g) }
        assertEquals(5, p.head.stage)
        g.swallowEvolution(p)
        tick(g, 20)
        assertEquals("still travelling", 0, p.segments[1].stage)
        assertEquals(1, p.transitIndex)
        tick(g, 12)
        assertEquals(1, p.segments[1].stage)
        assertEquals(0, p.evolutionsInTransit)
    }
}
