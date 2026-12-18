package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AbilityTest {
    /** A game on an empty plane whose player is a fresh creature of `kind`, standing still. */
    private fun gameAs(kind: CreatureKind): Game = Game(11L).also {
        it.playerPlane.foodList.clear()
        it.hatch(kind, 0f, 0f)
        it.player.angle = 0f
        it.player.placeStraight(0f, 0f)
        it.drainEvents()
    }

    private fun abilities(g: Game): List<CreatureKind> =
        g.drainEvents().filterIsInstance<GameEvent.Ability>().map { it.kind }

    /** One step of the ability button and the creature, steering as given. */
    private fun step(g: Game, held: Boolean, ax: Float = 1f, ay: Float = 0f) {
        val input = InputState()
        input.boost = held
        input.aimX = ax
        input.aimY = ay
        g.tickOrganism(g.player, DT)
        g.playerAbility(input)
        g.player.move(DT, input.aimX, input.aimY, 1f)
    }

    @Test
    fun theSnakeSwimsFasterWhileTheButtonIsHeld() {
        val g = gameAs(CreatureKind.SNAKE)
        val p = g.player
        val cruise = p.cruiseSpeed()
        step(g, held = false)
        assertFalse(p.boostHeld)
        assertTrue(abilities(g).isEmpty())
        step(g, held = true)
        assertTrue(p.boostHeld)
        assertEquals(listOf(CreatureKind.SNAKE), abilities(g))
        for (i in 0 until 32) step(g, held = true)
        assertEquals(Tuning.BOOST_MIN, p.speed, 1f)
        assertTrue(p.speed > cruise * 3f)
        for (i in 0 until 120) step(g, held = true)
        assertEquals("the limit", Tuning.BOOST_MIN, p.speed, 0.5f)
        assertTrue(p.head.x > 600f)
        step(g, held = false)
        assertFalse(p.boostHeld)
        assertTrue(abilities(g).isEmpty())
        for (i in 0 until 30) step(g, held = false)
        val after = p.speed
        assertTrue("falls back slowly: $after", after < Tuning.BOOST_MIN - 100f && after > cruise)
        for (i in 0 until 240) step(g, held = false)
        assertEquals(cruise, p.speed, 0.5f)
    }

    @Test
    fun theSnakesLimitGrowsWithItsBody() {
        val g = gameAs(CreatureKind.CREDIT_SNAKE)
        val p = g.player
        while (p.segments.size < 20) p.addSegment()
        val limit = Tuning.BOOST_MULT * p.cruiseSpeed()
        assertTrue(limit > Tuning.BOOST_MIN)
        for (i in 0 until 120) step(g, held = true)
        assertEquals(listOf(CreatureKind.CREDIT_SNAKE), abilities(g))
        assertEquals(limit, p.speed, 0.5f)
    }

    @Test
    fun theJellyFishSpinsThenIsDizzy() {
        val g = gameAs(CreatureKind.JELLYFISH)
        val p = g.player
        val plane = g.playerPlane
        val mouth = p.mouthRadius
        val far = makeFood(FoodType.BASIC, 300f, 0f, 1)
        val near = makeFood(FoodType.EVOLUTION, 120f, 40f, 0)
        val travel = makeFood(FoodType.RED, 200f, 0f, 0)
        plane.foodList.add(far)
        plane.foodList.add(near)
        plane.foodList.add(travel)
        val small = computerCreature(50, CreatureKind.SNAKE, Size.NORMAL, false, false, 150f, 0f, 0f)
        val large = computerCreature(51, CreatureKind.SNAKE, Size.MEDIUM, false, false, 150f, 80f, 0f)
        plane.creatureList.add(small)
        plane.creatureList.add(large)
        step(g, held = true)
        assertEquals(listOf(CreatureKind.JELLYFISH), abilities(g))
        assertTrue(p.spinning)
        assertEquals(Tuning.SPIN_TIME, p.abilityTime, 1e-3f)
        assertEquals(mouth * Tuning.SPIN_MOUTH, p.mouthRadius, 1e-3f)
        assertFalse(p.abilityReady())
        for (i in 0 until 30) {
            g.spinPull(plane, DT)
            g.tickOrganism(p, DT)
        }
        assertEquals("food is pulled in", 300f - Tuning.SPIN_FOOD_PULL * 30 * DT, far.x, 0.5f)
        assertTrue(near.x < 120f && near.y < 40f)
        assertEquals("travel food stays", 200f, travel.x, 0f)
        assertTrue("a creature no larger is pulled in", small.head.x < 149f)
        assertEquals("a larger one is not", 150f, large.head.x, 0f)
        for (i in 0 until 70) g.tickOrganism(p, DT)
        assertEquals(0f, p.abilityTime, 0f)
        assertEquals(Status.STUNNED, p.status)
        assertTrue(p.statusTime > Tuning.DIZZY_TIME - 0.2f && p.statusTime <= Tuning.DIZZY_TIME)
        assertEquals(mouth, p.mouthRadius, 1e-3f)
        assertEquals(1, g.drainEvents().count { it is GameEvent.Stunned })
        assertEquals(p.rawCruise() * Tuning.STUN_SPEED, p.cruiseSpeed(), 1e-3f)
        // Dizzy: the button does nothing, even on a fresh press.
        assertFalse(p.abilityReady())
        step(g, held = false)
        step(g, held = true)
        assertTrue(abilities(g).isEmpty())
        assertEquals(0f, p.abilityTime, 0f)
        for (i in 0 until 120) g.tickOrganism(p, DT)
        assertEquals(Status.NORMAL, p.status)
        assertTrue(p.abilityReady())
    }

    @Test
    fun theMantaRushesAndSpendsATailSegmentThatRegrows() {
        val g = gameAs(CreatureKind.MANTA)
        val p = g.player
        // A fresh Manta has no tail segment to spend: no rush.
        assertEquals(3, p.segments.size)
        assertFalse(p.abilityReady())
        step(g, held = true)
        assertTrue(abilities(g).isEmpty())
        assertFalse(p.rushing)
        assertEquals(0f, p.abilityTime, 0f)
        assertEquals(Status.NORMAL, p.status)
        assertEquals(3, p.segments.size)
        // With a tail to spare, the rush costs one segment.
        step(g, held = false)
        p.addSegment()
        assertTrue(p.abilityReady())
        step(g, held = true)
        assertEquals(listOf(CreatureKind.MANTA), abilities(g))
        assertTrue(p.rushing)
        assertEquals(Status.ANGRY, p.status)
        assertEquals(Tuning.RUSH_TIME, p.abilityTime, 1e-3f)
        assertEquals(3, p.segments.size)
        // Steering is at a third of the turn rate while the rush lasts.
        val a0 = p.angle
        step(g, held = false, ax = 0f, ay = 1f)
        assertTrue(p.rushing)
        assertEquals(Tuning.TURN * Tuning.RUSH_TURN * DT, abs(wrapAngle(p.angle - a0)), 1e-4f)
        for (i in 0 until 49) step(g, held = false, ax = 0f, ay = 1f)
        assertTrue(p.rushing)
        assertEquals(Status.ANGRY, p.status)
        assertEquals(3f * p.rawCruise(), p.speed, 1f)
        for (i in 0 until 15) step(g, held = false, ax = 0f, ay = 1f)
        assertFalse(p.rushing)
        assertEquals(Status.NORMAL, p.status)
        assertEquals(0f, p.abilityTime, 0f)
        // Three segments again: nothing to spend until the tail has grown back.
        assertFalse(p.abilityReady())
        step(g, held = false)
        step(g, held = true)
        assertTrue(abilities(g).isEmpty())
        assertEquals(3, p.segments.size)
        for (i in 0 until 380) g.tickOrganism(p, DT)
        assertEquals(3, p.segments.size)
        assertTrue(g.drainEvents().isEmpty())
        for (i in 0 until 60) g.tickOrganism(p, DT)
        assertEquals(4, p.segments.size)
        assertEquals(0, p.segments[3].stage)
        assertEquals(1, g.drainEvents().count { it is GameEvent.Grow })
        assertTrue(p.abilityReady())
    }

    @Test
    fun theElectricEelCloaksAndItsSpotsReturn() {
        val g = gameAs(CreatureKind.ELECTRIC_EEL)
        val p = g.player
        val cruise = p.cruiseSpeed()
        step(g, held = true)
        assertEquals(listOf(CreatureKind.ELECTRIC_EEL), abilities(g))
        assertTrue(p.cloaked)
        assertEquals(Tuning.CLOAK_TIME, p.abilityTime, 1e-3f)
        assertEquals(Tuning.EEL_SPOTS - 1, p.charges)
        assertEquals(cruise * Tuning.CLOAK_SPEED, p.cruiseSpeed(), 1e-3f)
        assertFalse(p.abilityReady())
        for (i in 0 until 280) g.tickOrganism(p, DT)
        assertTrue("cloaked for five seconds", p.cloaked)
        for (i in 0 until 40) g.tickOrganism(p, DT)
        assertFalse(p.cloaked)
        assertEquals(0f, p.abilityTime, 0f)
        assertEquals(cruise, p.cruiseSpeed(), 1e-3f)
        assertTrue(p.abilityReady())
        for (i in 0 until 80) g.tickOrganism(p, DT)
        assertEquals("a spot every six seconds", Tuning.EEL_SPOTS, p.charges)
        p.charges = 0
        assertFalse(p.abilityReady())
        step(g, held = false)
        step(g, held = true)
        assertTrue(abilities(g).isEmpty())
        assertFalse(p.cloaked)
    }

    @Test
    fun thePredatorLungesAtTheNearestCircle() {
        val g = gameAs(CreatureKind.PREDATOR)
        val p = g.player
        val plane = g.playerPlane
        step(g, held = true)
        assertTrue("nothing to lunge at", abilities(g).isEmpty())
        assertEquals(0f, p.abilityTime, 0f)
        // A circle beyond 15 head radii does not start a lunge either.
        plane.creatureList.add(computerCreature(61, CreatureKind.SNAKE, Size.SMALL, false, false, 1000f, 0f, 0f))
        step(g, held = false)
        step(g, held = true)
        assertTrue("a circle out of reach", abilities(g).isEmpty())
        assertEquals(0f, p.abilityTime, 0f)
        // The nearest lit circle inside reach is the target, not a farther one.
        val prey = computerCreature(60, CreatureKind.SNAKE, Size.SMALL, false, false, 100f, 60f, 0f)
        plane.creatureList.add(prey)
        step(g, held = false)
        assertTrue(abilities(g).isEmpty())
        val hx = p.head.x
        val hy = p.head.y
        step(g, held = true, ax = 0f, ay = -1f)
        assertEquals(listOf(CreatureKind.PREDATOR), abilities(g))
        assertTrue(p.lunging)
        assertEquals(Tuning.LUNGE_TIME, p.abilityTime, 1e-3f)
        assertEquals(kotlin.math.atan2(60f - hy, 100f - hx), p.angle, 1e-4f)
        val cruise = p.cruiseSpeed()
        val x0 = p.head.x
        val y0 = p.head.y
        val lungeAngle = p.angle
        for (i in 0 until 30) step(g, held = true, ax = 0f, ay = -1f)
        assertEquals(4f * cruise, p.speed, 2f)
        assertTrue("straight at the circle", p.head.x > x0 + 40f && p.head.y > y0 + 20f)
        assertEquals(lungeAngle, p.angle, 1e-5f)
        for (i in 0 until 15) step(g, held = true, ax = 0f, ay = -1f)
        assertFalse(p.lunging)
        assertTrue(abilities(g).isEmpty())
    }

    @Test
    fun aStunnedCreatureCannotStartItsAbility() {
        val kinds = listOf(
            CreatureKind.JELLYFISH, CreatureKind.MANTA, CreatureKind.ELECTRIC_EEL,
            CreatureKind.PREDATOR, CreatureKind.SNAKE,
        )
        for (kind in kinds) {
            val g = gameAs(kind)
            val p = g.player
            p.status = Status.STUNNED
            p.statusTime = 2f
            assertFalse(p.abilityReady())
            step(g, held = true)
            assertTrue(abilities(g).isEmpty())
            assertEquals(0f, p.abilityTime, 0f)
            assertFalse(p.cloaked || p.boostHeld)
            assertEquals(1 + Tuning.START_BODY_SEGMENTS, p.segments.size)
            // The ability button is read on the press only.
            p.status = Status.NORMAL
            step(g, held = true)
            assertTrue(abilities(g).isEmpty())
            if (kind == CreatureKind.MANTA) p.addSegment()
            step(g, held = false)
            step(g, held = true)
            if (kind == CreatureKind.PREDATOR) assertTrue(abilities(g).isEmpty())
            else assertEquals(listOf(kind), abilities(g))
        }
    }
}
