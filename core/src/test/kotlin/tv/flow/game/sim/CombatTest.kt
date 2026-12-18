package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatTest {
    /** A game whose logo plane is emptied and used as the arena; the player sits at the origin facing right. */
    private fun arena(): Game = Game(3L).also {
        it.playerPlane.foodList.clear()
        it.player.angle = 0f
        it.player.placeStraight(0f, 0f)
    }

    private fun add(g: Game, kind: CreatureKind, size: Size, x: Float, y: Float, heading: Float): Organism {
        val c = computerCreature(100 + g.playerPlane.creatures.size, kind, size, false, false, x, y, heading)
        g.playerPlane.creatureList.add(c)
        return c
    }

    private fun lit(o: Organism): Segment = o.segments.first { it.hasCircle && it.circleLit }

    @Test
    fun oneBiteDimsExactlyOneCircleAndRechargesTheEater() {
        val g = arena()
        val plane = g.playerPlane
        // The victim faces away from the player, so its head circle is the nearest.
        val v = add(g, CreatureKind.SNAKE, Size.NORMAL, 30f, 0f, -1.2f)
        assertEquals(2, v.litCircles())
        g.player.head.circleLit = false
        g.resolveBites(plane, true, true)
        assertFalse(v.head.circleLit)
        assertTrue(v.segments[1].circleLit)
        assertEquals(1, v.litCircles())
        assertEquals(1, v.dimCircles())
        assertEquals(10, v.segments.size)
        assertEquals(Status.HURT, v.status)
        assertEquals(Tuning.HURT_TIME, v.statusTime, 0f)
        // Recharged: two dots in transit, the head keeping one, and the dim circle lit again.
        assertEquals(1, g.player.dotsInTransit)
        assertEquals(1, g.player.head.dots)
        assertTrue(g.player.head.circleLit)
        assertEquals(1, g.player.litCircles())
        val events = g.drainEvents()
        assertEquals(1, events.count { it is GameEvent.CircleTaken })
        assertEquals(1, events.size)
        // Nothing more happens while the eater is digesting.
        g.resolveBites(plane, true, true)
        assertEquals(1, v.dimCircles())
        assertTrue(g.drainEvents().isEmpty())
    }

    @Test
    fun aBittenCreatureIsHurtAndMovesAwayFromItsAttacker() {
        val g = arena()
        val plane = g.playerPlane
        val v = add(g, CreatureKind.SNAKE, Size.SMALL, 30f, 0f, -1.2f)
        g.resolveBites(plane, true, true)
        assertEquals(Status.HURT, v.status)
        g.think(plane, true, DT)
        assertEquals(1f, v.aimX, 1e-3f)
        assertEquals(0f, v.aimY, 1e-3f)
        assertEquals(Tuning.FLEE_SPEED, v.speedMul, 0f)
        val cruise = v.cruiseSpeed()
        var far = 0f
        for (i in 0 until 60) {
            g.tickOrganism(v, DT)
            g.think(plane, true, DT)
            v.move(DT, v.aimX, v.aimY, v.speedMul)
            far = v.head.x
        }
        assertTrue("moved to $far at cruise $cruise", far > 30f + cruise)
        assertTrue(v.statusTime < Tuning.HURT_TIME)
    }

    @Test
    fun theLastCircleKillsAndLeavesOneFoodPerSegment() {
        val g = arena()
        val plane = g.playerPlane
        val v = add(g, CreatureKind.SNAKE, Size.MEDIUM, 200f, 200f, 0f)
        assertEquals(14, v.segments.size)
        g.biteCircle(g.player, v, lit(v), plane)
        assertTrue(v.alive)
        assertEquals(1, v.litCircles())
        g.biteCircle(g.player, v, lit(v), plane)
        g.sweepDead(plane, true)
        assertFalse(v.alive)
        assertTrue(plane.creatures.isEmpty())
        val food = plane.food
        assertEquals("14 bodies, the head's evolution food and a flower", 16, food.size)
        assertEquals(14, food.count { it.type == FoodType.BASIC && it.dots in 1..5 })
        assertEquals(1, food.count { it.type == FoodType.EVOLUTION })
        assertEquals(1, food.count { it.type == FoodType.FLOWER })
        val events = g.drainEvents()
        val deaths = events.filterIsInstance<GameEvent.CreatureDeath>()
        assertEquals(1, deaths.size)
        assertTrue(deaths[0].big)
        assertEquals(200f, deaths[0].x, 1f)
        assertEquals(2, events.count { it is GameEvent.CircleTaken })
    }

    @Test
    fun aSmallCreatureLeavesNoFlowerAndNoBigDeath() {
        val g = arena()
        val plane = g.playerPlane
        val v = add(g, CreatureKind.SNAKE, Size.SMALL, 200f, 200f, 0f)
        g.biteCircle(g.player, v, lit(v), plane)
        g.sweepDead(plane, true)
        assertEquals(7, plane.food.size)
        assertEquals(0, plane.food.count { it.type == FoodType.FLOWER })
        val deaths = g.drainEvents().filterIsInstance<GameEvent.CreatureDeath>()
        assertEquals(1, deaths.size)
        assertFalse(deaths[0].big)
    }

    @Test
    fun nothingBitesWhileDigesting() {
        val g = arena()
        val plane = g.playerPlane
        plane.foodList.add(makeFood(FoodType.BASIC, 20f, 0f, 2))
        g.player.dotsInTransit = 1
        g.player.transitIndex = 0
        g.resolveBites(plane, true, true)
        assertEquals(1, plane.food.size)
        g.player.dotsInTransit = 0
        g.player.transitIndex = -1
        g.resolveBites(plane, true, true)
        assertEquals(0, plane.food.size)
        assertEquals(1, g.player.dotsInTransit)
        assertEquals(1, g.player.head.dots)
        assertEquals(1, g.drainEvents().count { it is GameEvent.Eat })
        // A creature that is digesting leaves food alone too.
        g.player.placeStraight(-2000f, -2000f)
        val c = add(g, CreatureKind.SNAKE, Size.TINY, 0f, 0f, 0f)
        c.evolutionsInTransit = 1
        plane.foodList.add(makeFood(FoodType.BASIC, 5f, 0f, 1))
        g.resolveBites(plane, true, false)
        assertEquals(1, plane.food.size)
        assertEquals(0, c.dotsInTransit)
        c.evolutionsInTransit = 0
        g.resolveBites(plane, true, false)
        assertEquals(0, plane.food.size)
        assertEquals(1, c.dotsInTransit + c.head.dots)
        assertEquals(0, c.evolutionsInTransit)
    }

    @Test
    fun theNearestTargetInFrontIsBitten() {
        val g = arena()
        val plane = g.playerPlane
        plane.foodList.add(makeFood(FoodType.BASIC, 40f, 0f, 1))
        val v = add(g, CreatureKind.SNAKE, Size.SMALL, 20f, 0f, -1.2f)
        assertEquals(1, v.litCircles())
        // The victim does not bite at all, so only the player chooses.
        v.harmless = true
        g.resolveBites(plane, true, true)
        assertEquals("the farther food is left", 1, plane.food.size)
        assertEquals("the nearer circle is taken", 0, v.litCircles())
        // The eater is digesting its charge; once that is over the food is next.
        g.player.dotsInTransit = 0
        g.player.transitIndex = -1
        g.resolveBites(plane, true, true)
        assertEquals(0, plane.food.size)
        assertEquals(0, v.litCircles())
    }

    @Test
    fun aTargetBehindTheHeadOrOutOfReachIsIgnored() {
        val g = arena()
        val plane = g.playerPlane
        val p = g.player
        val f = makeFood(FoodType.BASIC, -20f, 0f, 1)
        plane.foodList.add(f)
        g.resolveBites(plane, true, true)
        assertEquals(1, plane.food.size)
        f.x = 60f
        g.resolveBites(plane, true, true)
        p.move(DT, 0f, 0f, 1f)
        assertEquals(1, plane.food.size)
        assertTrue("near the mouth: ${p.mouthOpen}", p.mouthOpen > 0.1f)
        f.x = 400f
        g.resolveBites(plane, true, true)
        assertEquals(1, plane.food.size)
        f.x = 5000f
        f.y = 30f
        g.resolveBites(plane, true, true)
        assertEquals(1, plane.food.size)
        f.x = p.mouthRadius * 0.99f
        f.y = 0f
        g.resolveBites(plane, true, true)
        assertEquals(0, plane.food.size)
    }

    @Test
    fun anImmunePlayerIsNotBitten() {
        val g = arena()
        val plane = g.playerPlane
        add(g, CreatureKind.SNAKE, Size.NORMAL, 12f, 0f, PI_F)
        g.player.invulnerable = 1f
        g.resolveBites(plane, true, true)
        assertTrue(g.player.head.circleLit)
        assertEquals(0, g.drainEvents().count { it is GameEvent.CircleLost })
        g.player.invulnerable = 0f
        g.resolveBites(plane, true, true)
        assertFalse(g.player.head.circleLit)
        assertEquals(Status.HURT, g.player.status)
        assertEquals(Tuning.HURT_TIME, g.player.statusTime, 0f)
        assertEquals(1, g.drainEvents().count { it is GameEvent.CircleLost })
    }

    @Test
    fun aCloakedEelBiteStunsTheVictim() {
        val g = arena()
        val plane = g.playerPlane
        val eel = add(g, CreatureKind.ELECTRIC_EEL, Size.NORMAL, 20f, 0f, PI_F)
        eel.cloaked = true
        eel.abilityTime = 2f
        // The player is digesting, so it cannot bite back and re-light the circle it is about to lose.
        g.player.dotsInTransit = 1
        g.player.transitIndex = 0
        g.resolveBites(plane, true, true)
        assertEquals(Status.STUNNED, g.player.status)
        assertEquals(Tuning.STUN_TIME, g.player.statusTime, 0f)
        assertFalse(g.player.head.circleLit)
        assertFalse(eel.cloaked)
        assertEquals(0f, eel.abilityTime, 0f)
        val events = g.drainEvents()
        assertEquals(1, events.count { it is GameEvent.Stunned })
        assertEquals(1, events.count { it is GameEvent.CircleLost })
    }

    @Test
    fun aPuffedPufferFishCannotBeBitten() {
        val g = arena()
        val plane = g.playerPlane
        val puffer = add(g, CreatureKind.PUFFERFISH, Size.NORMAL, 30f, 0f, 0f)
        assertEquals(2, puffer.litCircles())
        puffer.puff = 1f
        g.resolveBites(plane, true, true)
        assertEquals(2, puffer.litCircles())
        puffer.puff = 0f
        g.resolveBites(plane, true, true)
        assertEquals(1, puffer.litCircles())
    }

    @Test
    fun aPufferFishPuffsUpAndPushesAnIntruderAway() {
        val g = arena()
        val plane = g.playerPlane
        val puffer = add(g, CreatureKind.PUFFERFISH, Size.NORMAL, 100f, 0f, 0f)
        val r = puffer.headRadius
        g.player.placeStraight(100f + r * 2f, 0f)
        for (i in 0 until 12) g.puffery(plane, true, DT)
        assertEquals(Tuning.PUFFER_RANGE * r, dist(g.player.head.x, g.player.head.y, 100f, 0f), 1e-3f)
        assertTrue("puff ${puffer.puff}", puffer.puff > 0.9f && puffer.puff <= 1f)
        g.player.placeStraight(100f + r * 2f, 0f)
        g.resolveBites(plane, true, true)
        assertEquals(2, puffer.litCircles())
        // Two seconds after the last intruder left, the puffer fish flattens again.
        g.player.placeStraight(-500f, 0f)
        for (i in 0 until 150) g.puffery(plane, true, DT)
        assertEquals(0f, puffer.puff, 0f)
        g.player.placeStraight(80f, 0f)
        g.resolveBites(plane, true, true)
        assertEquals(1, puffer.litCircles())
    }

    @Test
    fun aFoodSpitterSpitsWhenItLosesACircleAndNeverBites() {
        val g = arena()
        val plane = g.playerPlane
        val spitter = add(g, CreatureKind.FOOD_SPITTER, Size.NORMAL, 30f, 0f, -1.2f)
        assertEquals(2, spitter.litCircles())
        g.resolveBites(plane, true, true)
        assertEquals(1, spitter.litCircles())
        assertEquals(Tuning.SPIT_COUNT, plane.food.size)
        assertTrue(plane.food.all { it.type == FoodType.BASIC && (it.dots == 1 || it.dots == 2) })
        // Food lies in its mouth and a circle lies behind that: it takes neither.
        val prey = add(g, CreatureKind.SNAKE, Size.TINY, 45f, 0f, 0f)
        plane.foodList.add(makeFood(FoodType.BASIC, 40f, 0f, 1))
        spitter.angle = 0f
        spitter.placeStraight(30f, 0f)
        g.resolveBites(plane, true, false)
        assertEquals(Tuning.SPIT_COUNT + 1, plane.food.size)
        assertTrue(prey.head.circleLit)
        assertEquals(0, spitter.dotsInTransit)
    }

    @Test
    fun theCreditSnakeIsNeverATarget() {
        val g = arena()
        val plane = g.playerPlane
        assertEquals(0, add(g, CreatureKind.CREDIT_SNAKE, Size.NORMAL, 30f, 0f, 0f).circles())
        g.resolveBites(plane, true, true)
        assertTrue(g.drainEvents().isEmpty())
        g.hatch(CreatureKind.CREDIT_SNAKE, 0f, 0f)
        g.drainEvents()
        val hunter = add(g, CreatureKind.PREDATOR, Size.BIG, 300f, 0f, PI_F)
        g.resolveBites(plane, true, true)
        assertEquals(0, g.drainEvents().count { it is GameEvent.CircleLost })
        assertEquals(hunter.circles(), hunter.litCircles())
        assertEquals(0, g.player.circles())
        assertEquals(CreatureKind.CREDIT_SNAKE, g.player.kind)
    }

    @Test
    fun computerCreaturesNeverTouchTravelFoodAndThePlayerEatsIt() {
        val g = arena()
        val plane = g.playerPlane
        g.player.placeStraight(-3000f, 0f)
        val c = add(g, CreatureKind.SNAKE, Size.TINY, -10f, 0f, 0f)
        for (type in listOf(FoodType.RED, FoodType.BLUE, FoodType.BALL, FoodType.CREDIT)) {
            plane.foodList.add(makeFood(type, -5f, 0f, 0))
        }
        g.resolveBites(plane, true, false)
        assertEquals(4, plane.food.size)
        assertEquals(1, c.litCircles())
        g.player.placeStraight(0f, 0f)
        for (f in plane.food) {
            f.x = 5f
            f.y = 0f
        }
        g.resolveBites(plane, true, true)
        assertEquals(3, plane.food.size)
        assertEquals(1, g.drainEvents().count { it is GameEvent.Eat })
        assertNotNull(g.pendingFood)
    }

    @Test
    fun basicFoodRelightsADimCircleAndAFlowerMakesTheEaterAngry() {
        val g = arena()
        val plane = g.playerPlane
        val p = g.player
        val mouth = p.mouthRadius
        val cruise = p.cruiseSpeed()
        p.head.circleLit = false
        plane.foodList.add(makeFood(FoodType.BASIC, 20f, 0f, 1))
        g.resolveBites(plane, true, true)
        assertTrue(p.head.circleLit)
        assertEquals(1, g.drainEvents().count { it is GameEvent.Eat })
        assertEquals(Status.NORMAL, p.status)
        plane.foodList.add(makeFood(FoodType.FLOWER, 20f, 0f, 0))
        g.resolveBites(plane, true, true)
        assertEquals(0, plane.food.size)
        assertEquals(Status.ANGRY, p.status)
        assertEquals(Tuning.FLOWER_TIME, p.statusTime, 0f)
        assertEquals(mouth * Tuning.ANGRY_MOUTH, p.mouthRadius, 1e-4f)
        assertEquals(cruise * Tuning.ANGRY_SPEED, p.cruiseSpeed(), 1e-3f)
        val events = g.drainEvents()
        assertEquals(1, events.count { it is GameEvent.Angry })
        assertEquals(listOf(FoodType.FLOWER), events.filterIsInstance<GameEvent.Eat>().map { it.food })
        // A computer creature that eats a flower turns angry too, without an event.
        g.player.placeStraight(-3000f, 0f)
        val c = add(g, CreatureKind.SNAKE, Size.TINY, 0f, 0f, 0f)
        val cCruise = c.cruiseSpeed()
        plane.foodList.add(makeFood(FoodType.FLOWER, 5f, 0f, 0))
        g.resolveBites(plane, true, false)
        assertEquals(Status.ANGRY, c.status)
        assertEquals(cCruise * Tuning.ANGRY_SPEED, c.cruiseSpeed(), 1e-3f)
        assertTrue(g.drainEvents().isEmpty())
    }

    @Test
    fun aHarmlessCreatureNeverBites() {
        val g = arena()
        val plane = g.playerPlane
        g.player.placeStraight(-3000f, 0f)
        val harmless = add(g, CreatureKind.PREDATOR, Size.GIANT, 0f, 0f, 0f)
        harmless.harmless = true
        plane.foodList.add(makeFood(FoodType.BASIC, 5f, 0f, 3))
        val prey = add(g, CreatureKind.SNAKE, Size.TINY, 8f, 0f, 0f)
        g.resolveBites(plane, false, false)
        assertEquals(1, plane.food.size)
        assertTrue(prey.head.circleLit)
        assertEquals(0, harmless.dotsInTransit)
        assertEquals(0, harmless.evolutionsInTransit)
    }
}
