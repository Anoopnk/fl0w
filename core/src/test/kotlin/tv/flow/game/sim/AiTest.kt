package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class AiTest {
    /** A game whose logo plane is emptied; its player stays at (0, 200) unless a test moves it. */
    private fun arena(): Game = Game(5L).also {
        it.playerPlane.foodList.clear()
        it.snapCamera()
    }

    private fun add(g: Game, kind: CreatureKind, size: Size, chases: Boolean, harmless: Boolean, x: Float, y: Float, heading: Float): Organism {
        val c = computerCreature(200 + g.playerPlane.creatures.size, kind, size, chases, harmless, x, y, heading)
        g.playerPlane.creatureList.add(c)
        return c
    }

    /** Lets one creature behave, swim and bite for `steps` steps; the player never bites. */
    private fun run(g: Game, c: Organism, steps: Int, withPlayer: Boolean = false) {
        for (i in 0 until steps) {
            g.tickOrganism(c, DT)
            g.think(g.playerPlane, withPlayer, DT)
            g.stepFood(g.playerPlane, withPlayer, DT)
            c.move(DT, c.aimX, c.aimY, c.speedMul)
            g.resolveBites(g.playerPlane, withPlayer, false)
            g.digest(c, g.playerPlane, DT)
        }
    }

    @Test
    fun aCreatureReachesFoodPlacedInFrontOfIt() {
        val g = arena()
        val plane = g.playerPlane
        val c = add(g, CreatureKind.SNAKE, Size.TINY, false, false, 0f, 0f, 0f)
        plane.foodList.add(makeFood(FoodType.BASIC, 100f, 0f, 3))
        g.think(plane, false, DT)
        assertEquals(1f, c.aimX, 1e-4f)
        assertEquals(0f, c.aimY, 1e-3f)
        assertEquals(1f, c.speedMul, 0f)
        var steps = 0
        while (plane.food.isNotEmpty() && steps < 300) {
            run(g, c, 1)
            steps++
        }
        assertTrue("took $steps steps", steps in 40..200)
        assertEquals(3, c.dotsInTransit + c.head.dots)
        assertTrue(c.head.x > 70f)
    }

    @Test
    fun foodOutOfReachDoesNotPullACreature() {
        val g = arena()
        val plane = g.playerPlane
        val c = add(g, CreatureKind.SNAKE, Size.TINY, false, false, 0f, 0f, 0f)
        plane.foodList.add(makeFood(FoodType.BASIC, 300f, 0f, 3))
        g.think(plane, false, DT)
        assertEquals(Tuning.WANDER_PACE, sqrt(c.aimX * c.aimX + c.aimY * c.aimY), 1e-4f)
    }

    @Test
    fun aCreatureTurnsRoundToFoodBehindItAndEatsIt() {
        val g = arena()
        val plane = g.playerPlane
        val c = add(g, CreatureKind.JELLYFISH, Size.SMALL, false, false, 0f, 0f, 0f)
        plane.foodList.add(makeFood(FoodType.BASIC, -100f, 0f, 1))
        var steps = 0
        while (plane.food.isNotEmpty() && steps < 600) {
            run(g, c, 1)
            steps++
        }
        assertTrue("took $steps steps", steps in 20 until 600)
        assertEquals(1, c.head.dots)
    }

    @Test
    fun aGroupThatChasesGoesForThePlayersCirclesFromAnywhere() {
        val g = arena()
        val plane = g.playerPlane
        val hunter = add(g, CreatureKind.SNAKE, Size.TINY, true, false, 0f, -800f, 0f)
        val wanderer = add(g, CreatureKind.SNAKE, Size.TINY, false, false, 300f, -800f, 0f)
        g.think(plane, true, DT)
        val dx = g.player.head.x - hunter.head.x
        val dy = g.player.head.y - hunter.head.y
        val d = sqrt(dx * dx + dy * dy)
        assertEquals(dx / d, hunter.aimX, 1e-4f)
        assertEquals(dy / d, hunter.aimY, 1e-4f)
        assertEquals(1f, hunter.speedMul, 0f)
        // Without `chases`, and with nothing in reach, a creature wanders at a gentle pace.
        assertEquals(Tuning.WANDER_PACE, sqrt(wanderer.aimX * wanderer.aimX + wanderer.aimY * wanderer.aimY), 1e-4f)
        val y0 = hunter.head.y
        run(g, hunter, 60, withPlayer = true)
        assertTrue("hunter at ${hunter.head.y}", hunter.head.y > y0 + 60f)
        assertTrue(hunter.head.y < g.player.head.y - 300f)
        var n = 0
        while (g.player.litCircles() == 1 && n < 1200) {
            g.tickOrganism(g.player, DT)
            run(g, hunter, 1, withPlayer = true)
            n++
        }
        assertEquals("bitten after $n steps", 0, g.player.litCircles())
        assertEquals(Status.HURT, g.player.status)
        assertEquals(1, g.drainEvents().count { it is GameEvent.CircleLost })
    }

    @Test
    fun aHarmlessCreatureNeverBitesEvenWhenItChases() {
        val g = arena()
        val plane = g.playerPlane
        val tame = add(g, CreatureKind.PREDATOR, Size.GIANT, true, true, 60f, 200f, PI_F)
        plane.foodList.add(makeFood(FoodType.BASIC, 60f, 180f, 5))
        run(g, tame, 120, withPlayer = true)
        assertTrue(g.player.head.circleLit)
        assertEquals(1, plane.food.size)
        assertEquals(0, tame.dotsInTransit)
        assertEquals(0, tame.evolutionsInTransit)
        assertTrue(g.drainEvents().isEmpty())
    }

    @Test
    fun aBittenCreatureMovesAwayFromItsAttacker() {
        val g = arena()
        val plane = g.playerPlane
        val c = add(g, CreatureKind.SNAKE, Size.NORMAL, true, false, 300f, -300f, 0f)
        c.status = Status.HURT
        c.statusTime = Tuning.HURT_TIME
        c.fleeX = 250f
        c.fleeY = -300f
        val x0 = c.head.x
        g.think(plane, true, DT)
        assertEquals(1f, c.aimX, 1e-4f)
        assertEquals(0f, c.aimY, 1e-4f)
        assertEquals(Tuning.FLEE_SPEED, c.speedMul, 0f)
        run(g, c, 30, withPlayer = true)
        assertTrue("moved to ${c.head.x}", c.head.x > x0 + 40f)
        // Once the hurt has worn off, the group that chases goes for the player again.
        c.statusTime = 0.001f
        g.tickOrganism(c, DT)
        assertEquals(Status.NORMAL, c.status)
        g.think(plane, true, DT)
        assertTrue("aim ${c.aimX}, ${c.aimY}", c.aimX < 0f && c.aimY > 0.5f)
        assertEquals(1f, c.speedMul, 0f)
    }

    @Test
    fun aCreatureFarFromTheCameraTurnsBack() {
        val g = arena()
        val plane = g.playerPlane
        val c = add(g, CreatureKind.SNAKE, Size.TINY, false, false, 0f, 200f - 1600f, 0f)
        g.think(plane, false, DT)
        assertEquals(0f, c.aimX, 1e-4f)
        assertEquals(1f, c.aimY, 1e-4f)
        val near = add(g, CreatureKind.SNAKE, Size.TINY, false, false, 100f, 200f, 0f)
        g.think(plane, false, DT)
        assertEquals(Tuning.WANDER_PACE, sqrt(near.aimX * near.aimX + near.aimY * near.aimY), 1e-4f)
    }

    @Test
    fun aSmallCreatureBitesACircleOffABigOne() {
        val g = arena()
        val plane = g.playerPlane
        g.player.placeStraight(-5000f, -5000f)
        val small = add(g, CreatureKind.SNAKE, Size.TINY, false, false, 16f, 0f, PI_F)
        val big = add(g, CreatureKind.PREDATOR, Size.BIG, false, false, 0f, 0f, 0f)
        assertEquals(3, big.litCircles())
        assertEquals(2f * small.headRadius, small.mouthRadius, 1e-4f)
        assertTrue("the big one's mouth dwarfs the small one", big.mouthRadius > small.mouthRadius * 4f)
        // While the big one does not bite back, the small one takes a circle off it: there is no size rule.
        big.harmless = true
        g.think(plane, false, DT)
        small.move(DT, small.aimX, small.aimY, small.speedMul)
        g.resolveBites(plane, false, false)
        assertEquals("the small one bit first", 2, big.litCircles())
        assertEquals(Status.HURT, big.status)
        assertTrue(small.head.circleLit)
        assertTrue(small.digesting())
        // Biting back recharges a creature: the big one gets its lost circle back, and its one
        // bite is the last of the small one's single circle.
        big.harmless = false
        big.status = Status.NORMAL
        big.angle = 0f
        big.placeStraight(0f, 0f)
        g.resolveBites(plane, false, false)
        assertEquals(0, small.litCircles())
        assertEquals(3, big.litCircles())
        g.sweepDead(plane, false)
        assertEquals(1, plane.creatures.size)
        assertTrue(big.alive)
        assertFalse(small.alive)
        assertEquals("4 bodies and the head's evolution food", 5, plane.food.size)
        assertTrue(g.drainEvents().isEmpty())
    }
}
