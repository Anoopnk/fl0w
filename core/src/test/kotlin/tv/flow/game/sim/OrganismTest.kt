package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

class OrganismTest {
    private fun snake(): Organism = freshPlayer(1, CreatureKind.SNAKE, 0f, 0f, 0f)

    @Test
    fun aFreshPlayerHasThreeSegmentsAndOneLitCircle() {
        for (kind in Campaigns.order) {
            val p = freshPlayer(1, kind, 0f, 100f, -HALF_PI)
            assertEquals(3, p.segments.size)
            assertEquals(1, p.head.stage)
            assertEquals(0, p.segments[1].stage)
            assertEquals(0, p.segments[2].stage)
            assertEquals(100f, p.head.y, 0f)
            assertTrue("body behind a head facing up", p.head.y < p.segments[1].y && p.segments[1].y < p.segments[2].y)
            if (kind == CreatureKind.CREDIT_SNAKE) {
                assertEquals(0, p.circles())
            } else {
                assertEquals(1, p.circles())
                assertEquals(1, p.litCircles())
                assertEquals(0, p.dimCircles())
                assertTrue(p.head.hasCircle && p.head.circleLit)
            }
            assertEquals(1f, p.scale, 0f)
            assertEquals(Bestiary.planOf(kind), p.bodyPlan)
        }
        val p = snake()
        assertEquals(Tuning.RADIUS * 1.03f, p.headRadius, 1e-4f)
        assertEquals(28f, Tuning.RADIUS, 0f)
        assertEquals(2f * p.headRadius, p.mouthRadius, 1e-4f)
        assertEquals(124.8f, p.cruiseSpeed(), 1e-3f)
        assertTrue(p.reach() > 0f)
        assertTrue(p.abilityReady())
    }

    @Test
    fun linksKeepTheirLengthAndBendLimitWhileSteering() {
        val kinds = listOf(CreatureKind.SNAKE, CreatureKind.JELLYFISH, CreatureKind.MANTA, CreatureKind.PREDATOR)
        val sizes = listOf(Size.LARGE, Size.VERY_BIG, Size.EXTRA_LARGE, Size.NORMAL)
        for (k in kinds.indices) {
            val o = computerCreature(k + 2, kinds[k], sizes[k], false, false, 0f, 0f, 0f)
            for (step in 0 until 120) {
                val a = step * 0.35f
                o.move(DT, cos(a), sin(a), 1f)
                checkBody(o)
            }
            // Without an aim the creature comes to rest and nothing moves any more.
            for (step in 0 until 240) o.move(DT, 0f, 0f, 1f)
            assertEquals(0f, o.speed, 1e-3f)
            checkBody(o)
            for (i in o.segments.indices) {
                val x = o.segments[i].x
                val y = o.segments[i].y
                o.move(DT, 0f, 0f, 1f)
                assertEquals(x, o.segments[i].x, 0f)
                assertEquals(y, o.segments[i].y, 0f)
            }
        }
    }

    private fun checkBody(o: Organism) {
        val s = o.segments
        assertTrue(o.isFinite())
        for (i in 1 until s.size) {
            val want = Tuning.LINK * (s[i - 1].r + s[i].r)
            val len = dist(s[i - 1].x, s[i - 1].y, s[i].x, s[i].y)
            assertEquals("link $i of ${o.kind}", want, len, 5e-3f)
            val toAhead = atan2(s[i - 1].y - s[i].y, s[i - 1].x - s[i].x)
            assertEquals(0f, abs(wrapAngle(s[i].dir - toAhead)), 1e-3f)
            val link = atan2(s[i].y - s[i - 1].y, s[i].x - s[i - 1].x)
            val ahead = if (i == 1) o.angle + PI_F else atan2(s[i - 1].y - s[i - 2].y, s[i - 1].x - s[i - 2].x)
            assertTrue(abs(wrapAngle(link - ahead)) <= Tuning.MAX_BEND + 2e-3f)
        }
    }

    @Test
    fun theHeadingChangesByAtMostTurnTimesDtPerStep() {
        val o = snake()
        for (step in 0 until 60) {
            val before = o.angle
            // Aim at the opposite side of where the creature is heading.
            o.move(DT, -cos(before), -sin(before), 1f)
            val change = abs(wrapAngle(o.angle - before))
            assertEquals(Tuning.TURN * DT, change, 1e-4f)
        }
        val big = computerCreature(5, CreatureKind.SNAKE, Size.GIANT, false, false, 0f, 0f, 0f)
        val before = big.angle
        big.move(DT, -1f, 0f, 1f)
        val want = Tuning.TURN * Size.GIANT.scale.pow(Tuning.SCALE_TURN_POWER) * DT
        assertEquals(want, abs(wrapAngle(big.angle - before)), 1e-4f)
        assertTrue(want < Tuning.TURN * DT)
        val boost = snake()
        val b0 = boost.angle
        boost.boostHeld = true
        boost.move(DT, -1f, 0f, 1f)
        assertEquals(Tuning.TURN * Tuning.BOOST_TURN * DT, abs(wrapAngle(boost.angle - b0)), 1e-4f)
    }

    @Test
    fun aCreatureSwimsAtCruiseSpeedTimesTheAimLength() {
        val o = snake()
        val x0 = o.head.x
        val y0 = o.head.y
        o.move(DT, 1f, 0f, 1f)
        val oneStep = o.cruiseSpeed() * (1f - kotlin.math.exp(-Tuning.SPEED_EASE * DT))
        assertEquals(oneStep, o.speed, 1e-3f)
        assertEquals(x0 + oneStep * DT, o.head.x, 1e-4f)
        assertEquals(y0, o.head.y, 0f)
        for (i in 0 until 240) o.move(DT, 1f, 0f, 1f)
        assertEquals(o.cruiseSpeed(), o.speed, 0.5f)
        assertTrue(o.head.x > 400f)
        assertEquals(0f, o.head.y, 1e-3f)
        for (i in 0 until 240) o.move(DT, 0.3f, 0.4f, 1f)
        assertEquals(0.5f * o.cruiseSpeed(), o.speed, 0.3f)
        for (i in 0 until 120) o.move(DT, 0f, 0f, 1f)
        assertEquals(0f, o.speed, 1e-3f)
    }

    @Test
    fun aStunnedCreatureTurnsSlowlyAndSwimsSluggishly() {
        val o = snake()
        val cruise = o.cruiseSpeed()
        o.status = Status.STUNNED
        assertEquals(cruise * Tuning.STUN_SPEED, o.cruiseSpeed(), 1e-3f)
        val before = o.angle
        o.move(DT, -1f, 0f, 1f)
        assertEquals(Tuning.TURN * Tuning.STUN_TURN * DT, abs(wrapAngle(o.angle - before)), 1e-4f)
        val sluggish = cruise * Tuning.STUN_SPEED
        assertEquals(sluggish * (1f - kotlin.math.exp(-Tuning.SPEED_EASE * DT)), o.speed, 1e-3f)
        assertFalse(o.abilityReady())
    }

    @Test
    fun speedRisesWithSegmentsAndStages() {
        val o = snake()
        val fresh = o.cruiseSpeed()
        o.addSegment()
        val longer = o.cruiseSpeed()
        assertTrue(longer > fresh)
        assertEquals(fresh + Tuning.SPEED * Tuning.SPEED_PER_SEGMENT, longer, 1e-3f)
        assertTrue(o.evolve())
        assertEquals(longer + Tuning.SPEED * Tuning.SPEED_PER_STAGE, o.cruiseSpeed(), 1e-3f)
        assertEquals(2, o.head.stage)
        val big = computerCreature(3, CreatureKind.SNAKE, Size.NORMAL, false, false, 0f, 0f, 0f)
        assertEquals(10, big.segments.size)
        assertEquals(2, big.litCircles())
        assertEquals(5, big.head.stage)
        assertEquals(Size.NORMAL.scale, big.scale, 0f)
        assertTrue(big.cruiseSpeed() > longer)
        // The segment term stops at 24 body segments; the stage term does not.
        val long = snake()
        while (long.segments.size - 1 < Tuning.MAX_BODY_SEGMENTS) long.addSegment()
        val capped = long.cruiseSpeed()
        long.addSegment()
        assertEquals(capped, long.cruiseSpeed(), 1e-4f)
        assertEquals(Tuning.SPEED * (Bestiary.baseSpeed(CreatureKind.SNAKE) + Tuning.SPEED_PER_SEGMENT * 24f + Tuning.SPEED_PER_STAGE), capped, 1e-3f)
        assertTrue(long.evolve())
        assertEquals(capped + Tuning.SPEED * Tuning.SPEED_PER_STAGE, long.cruiseSpeed(), 1e-3f)
    }

    @Test
    fun radiusGrowsWithStage() {
        val o = snake()
        val r0 = o.headRadius
        o.head.stage = 2
        o.refreshRadii()
        assertEquals(r0 * (1f + 2 * Tuning.STAGE_GROWTH) / (1f + Tuning.STAGE_GROWTH), o.headRadius, 1e-4f)
        assertTrue(o.headRadius > r0)
        // The body tapers from the first body segment to the last.
        assertTrue(o.segments[1].r > o.segments[2].r)
        assertEquals(o.segments[1].r * Bestiary.taperOf(CreatureKind.SNAKE), o.segments[2].r, 1e-4f)
        o.addSegment()
        assertEquals(o.segments[1].r * Bestiary.taperOf(CreatureKind.SNAKE), o.segments[3].r, 1e-4f)
        assertEquals(4, o.segments.size)
        val tiny = computerCreature(4, CreatureKind.SNAKE, Size.TINY, false, false, 0f, 0f, 0f)
        assertEquals(Tuning.RADIUS * Size.TINY.scale * (1f + Tuning.STAGE_GROWTH), tiny.headRadius, 1e-4f)
        val jelly = computerCreature(5, CreatureKind.JELLYFISH, Size.TINY, false, false, 0f, 0f, 0f)
        assertEquals(9, jelly.segments.size)
        assertEquals(Bestiary.headFactor(CreatureKind.JELLYFISH) * (1f + Tuning.STAGE_GROWTH), jelly.headRadius / jelly.segments[1].r, 1e-4f)
    }

    @Test
    fun sizesGiveBodiesAndCircles() {
        val kinds = listOf(
            CreatureKind.SNAKE, CreatureKind.JELLYFISH, CreatureKind.MANTA,
            CreatureKind.ELECTRIC_EEL, CreatureKind.PREDATOR,
        )
        for (k in kinds) {
            var last = 0
            for (size in Size.values()) {
                val o = computerCreature(9, k, size, false, false, 0f, 0f, 0f)
                assertTrue(o.segments.size >= last)
                last = o.segments.size
                assertEquals(minOf(Bestiary.circlesOf(size), Bestiary.circleCap(k)), o.litCircles())
                assertEquals(o.circles(), o.litCircles() + o.dimCircles())
                assertTrue(o.isFinite())
            }
        }
        assertEquals(48, computerCreature(1, CreatureKind.SNAKE, Size.EXTRA_LARGE, false, false, 0f, 0f, 0f).segments.size)
        assertEquals(6, computerCreature(1, CreatureKind.SNAKE, Size.EXTRA_LARGE, false, false, 0f, 0f, 0f).litCircles())
        assertEquals(3, computerCreature(1, CreatureKind.MANTA, Size.EXTRA_LARGE, false, false, 0f, 0f, 0f).litCircles())
        assertEquals(2, computerCreature(1, CreatureKind.PUFFERFISH, Size.NORMAL, false, false, 0f, 0f, 0f).litCircles())
        assertEquals(2, computerCreature(1, CreatureKind.PUFFERFISH, Size.NORMAL, false, false, 0f, 0f, 0f).segments.size)
        assertEquals(4, computerCreature(1, CreatureKind.FOOD_SPITTER, Size.GIANT, false, false, 0f, 0f, 0f).segments.size)
    }

    @Test
    fun abilityReadinessByKind() {
        assertTrue(freshPlayer(1, CreatureKind.SNAKE, 0f, 0f, 0f).abilityReady())
        assertTrue(freshPlayer(1, CreatureKind.JELLYFISH, 0f, 0f, 0f).abilityReady())
        val manta = freshPlayer(1, CreatureKind.MANTA, 0f, 0f, 0f)
        assertFalse("no tail segment to spend", manta.abilityReady())
        manta.addSegment()
        assertTrue(manta.abilityReady())
        assertTrue(freshPlayer(1, CreatureKind.PREDATOR, 0f, 0f, 0f).abilityReady())
        val eel = freshPlayer(1, CreatureKind.ELECTRIC_EEL, 0f, 0f, 0f)
        assertEquals(Tuning.EEL_SPOTS, eel.charges)
        assertTrue(eel.abilityReady())
        eel.charges = 0
        assertFalse(eel.abilityReady())
        eel.charges = 1
        eel.status = Status.STUNNED
        assertFalse(eel.abilityReady())
        val snake = snake()
        snake.status = Status.STUNNED
        assertFalse(snake.abilityReady())
    }
}
