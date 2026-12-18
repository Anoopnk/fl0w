package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GameFlowTest {
    private val idle = InputState()

    private fun playing(seed: Long = 1L): Game = Game(seed).also { it.toPool(); it.toPlay() }

    private fun press(g: Game, set: InputState.() -> Unit) {
        val input = InputState()
        input.set()
        g.update(DT, input)
    }

    private inline fun <reified T : GameEvent> List<GameEvent>.of(): List<T> = filterIsInstance<T>()

    /** The fish at (0, 300) facing up and one food of 3 dots at (0, 20), on one plane at depth −1. */
    private fun assertLogoLayout(g: Game) {
        assertEquals(1, g.planes.size)
        assertSame(g.playerPlane, g.planes[0])
        assertEquals(-1f, g.playerPlane.depth, 0f)
        assertEquals(CreatureKind.SNAKE, g.player.kind)
        assertEquals(0f, g.player.head.x, 0f)
        assertEquals(Tuning.LOGO_PLAYER_Y, g.player.head.y, 0f)
        val neck = g.player.segments[1]
        assertTrue("facing up", neck.y > g.player.head.y && kotlin.math.abs(neck.x - g.player.head.x) < 1e-3f)
        val logoFood = g.playerPlane.food
        assertEquals(1, logoFood.size)
        assertEquals(FoodType.BASIC, logoFood[0].type)
        assertEquals(3, logoFood[0].dots)
        assertEquals(0f, logoFood[0].x, 0f)
        assertEquals(Tuning.LOGO_FOOD_Y, logoFood[0].y, 0f)
    }

    @Test
    fun controlsLogoPool() {
        val g = Game(1L)
        assertEquals(GameState.CONTROLS, g.state)
        assertEquals(-1, g.depth)
        assertEquals(-1f, g.cameraDepth, 0f)
        assertEquals(listOf(CreatureKind.SNAKE), g.unlocked)
        assertLogoLayout(g)
        g.update(DT, idle)
        assertEquals(GameState.CONTROLS, g.state)
        assertTrue(g.drainEvents().isEmpty())
        press(g) { pressOk = true }
        assertEquals(GameState.LOGO, g.state)
        assertLogoLayout(g)
        press(g) { pressOk = true }
        assertEquals("OK does nothing on the logo", GameState.LOGO, g.state)
        g.toPool(idle)
        assertEquals(GameState.POOL, g.state)
        assertEquals(-1f, g.playerPlane.depth, 0f)
        assertEquals(-1, g.playerPlane.levelIndex)
        assertEquals(1, g.playerPlane.eggs.size)
        assertEquals(CreatureKind.SNAKE, g.playerPlane.eggs[0].kind)
        assertEquals(1, g.playerPlane.food.size)
        assertEquals(FoodType.RED, g.playerPlane.food[0].type)
        assertEquals(Tuning.POOL_RED_Y, g.playerPlane.food[0].y, 0f)
        assertEquals(3, g.player.segments.size)
        assertEquals(0f, g.player.head.x, 0f)
        assertEquals(Tuning.POOL_PLAYER_Y, g.player.head.y, 1e-3f)
        assertEquals(1, g.drainEvents().of<GameEvent.Eat>().size)
    }

    @Test
    fun anEggHatchesThatCreature() {
        val g = Game(1L)
        g.applySave(SaveData(unlocked = 3))
        g.toPool()
        assertEquals(listOf(CreatureKind.SNAKE, CreatureKind.JELLYFISH, CreatureKind.MANTA), g.unlocked)
        assertEquals(CreatureKind.MANTA, g.campaign)
        assertEquals(CreatureKind.MANTA, g.player.kind)
        val eggs = g.playerPlane.eggs
        assertEquals(3, eggs.size)
        assertEquals(CreatureKind.SNAKE, eggs[0].kind)
        assertEquals(CreatureKind.MANTA, eggs[2].kind)
        assertTrue(eggs[0].y < g.player.head.y)
        assertTrue(eggs[1].y < eggs[0].y)
        assertTrue(eggs[0].x < eggs[1].x && eggs[1].x < eggs[2].x)
        val jelly = eggs.first { it.kind == CreatureKind.JELLYFISH }
        jelly.x = g.player.head.x
        jelly.y = g.player.head.y - 10f
        g.update(DT, idle)
        val hatches = g.drainEvents().of<GameEvent.Hatch>()
        assertEquals(listOf(GameEvent.Hatch(0f, 110f, CreatureKind.JELLYFISH)), hatches)
        assertEquals(CreatureKind.JELLYFISH, g.campaign)
        assertTrue(g.player.isPlayer)
        assertEquals(CreatureKind.JELLYFISH, g.player.kind)
        assertEquals(3, g.player.segments.size)
        assertEquals(BodyPlan.JELLY, g.player.bodyPlan)
        assertEquals(GameState.POOL, g.state)
        assertEquals(2, g.playerPlane.eggs.size)
        assertEquals(3, g.unlocked.size)
    }

    @Test
    fun theRedFoodStartsTheFirstLevel() {
        val g = Game(1L)
        g.toPool()
        g.drainEvents()
        g.offer(FoodType.RED)
        g.update(DT, idle)
        val events = g.drainEvents()
        assertEquals(listOf(FoodType.RED), events.of<GameEvent.Eat>().map { it.food })
        assertEquals(listOf(GameEvent.GameStart(0f, 120f, CreatureKind.SNAKE)), events.of<GameEvent.GameStart>())
        assertEquals(listOf(GameEvent.Dive(0f, 120f, -1, 0)), events.of<GameEvent.Dive>())
        assertEquals(GameState.LEVEL_CHANGE, g.state)
        assertEquals(0, g.depth)
        assertEquals(0, g.playerPlane.levelIndex)
        g.step(40)
        assertEquals(GameState.LEVEL_CHANGE, g.state)
        assertTrue(g.cameraDepth > -1f && g.cameraDepth < 0f)
        g.step(40)
        assertEquals(GameState.PLAY, g.state)
        assertEquals(0f, g.cameraDepth, 0f)
        assertEquals(0, g.depth)
        assertTrue(g.player.invulnerable > 1.5f)
        assertEquals("the level and the one below, deepest first", 2, g.planes.size)
        assertEquals(1, g.planes[0].levelIndex)
        assertEquals(0, g.planes[1].levelIndex)
        assertSame(g.playerPlane, g.planes[1])
        assertEquals(10, g.playerPlane.food.count { it.type == FoodType.BASIC })
    }

    @Test
    fun redFoodDivesAndBlueFoodRises() {
        val g = playing()
        g.drainEvents()
        val size = g.player.segments.size
        g.offer(FoodType.RED)
        g.update(DT, idle)
        assertEquals(GameState.LEVEL_CHANGE, g.state)
        assertEquals(1, g.depth)
        assertEquals(1, g.playerPlane.levelIndex)
        assertEquals(listOf(GameEvent.Dive(0f, 120f, 0, 1)), g.drainEvents().of<GameEvent.Dive>())
        g.step(80)
        assertEquals(GameState.PLAY, g.state)
        assertEquals(1f, g.cameraDepth, 0f)
        assertEquals(size, g.player.segments.size)
        assertEquals(1, g.player.head.stage)
        assertEquals(1, g.player.litCircles())
        assertEquals(3, g.planes.size)
        assertEquals(2, g.planes[0].levelIndex)
        g.drainEvents()
        g.offer(FoodType.BLUE)
        g.update(DT, idle)
        assertEquals(GameState.LEVEL_CHANGE, g.state)
        assertEquals(0, g.depth)
        assertEquals(listOf(GameEvent.Rise(0f, 120f, 1, 0)), g.drainEvents().of<GameEvent.Rise>())
        g.step(40)
        assertEquals(GameState.PLAY, g.state)
        assertEquals(0f, g.cameraDepth, 0f)
        assertEquals(0, g.playerPlane.levelIndex)
    }

    @Test
    fun backPausesOnAnEmptyPlaneAndBackReturns() {
        val g = playing()
        g.drainEvents()
        press(g) { pressBack = true }
        assertEquals(GameState.PAUSE, g.state)
        assertFalse(g.exitRequested)
        val plane = g.playerPlane
        assertEquals(-1, plane.levelIndex)
        assertEquals(-0.5f, plane.depth, 0f)
        assertTrue(plane.creatures.isEmpty() && plane.eggs.isEmpty())
        assertEquals(2, plane.food.size)
        val red = plane.food.first { it.type == FoodType.RED }
        val blue = plane.food.first { it.type == FoodType.BLUE }
        assertEquals(-Tuning.PAUSE_FOOD_SIDE, red.x, 0f)
        assertEquals(Tuning.POOL_PLAYER_Y - Tuning.PAUSE_FOOD_UP, red.y, 0f)
        assertEquals(Tuning.PAUSE_FOOD_SIDE, blue.x, 0f)
        assertEquals(listOf(GameEvent.Rise(0f, 120f, 0, 0)), g.drainEvents().of<GameEvent.Rise>())
        assertEquals(0, g.depth)
        g.step(40)
        assertEquals(-0.5f, g.cameraDepth, 1e-4f)
        assertEquals(2, g.planes.size)
        assertEquals(0, g.planes[0].levelIndex)
        assertSame(plane, g.planes[1])
        g.drainEvents()
        press(g) { pressBack = true }
        assertEquals(GameState.LEVEL_CHANGE, g.state)
        assertEquals(0, g.playerPlane.levelIndex)
        assertEquals(listOf(GameEvent.Dive(0f, 120f, 0, 0)), g.drainEvents().of<GameEvent.Dive>())
        assertTrue(g.planes.none { it.isPause })
        assertTrue(g.allPlanes.none { it.isPause })
        g.step(80)
        assertEquals(GameState.PLAY, g.state)
        assertEquals(0f, g.cameraDepth, 0f)
        assertTrue(g.player.invulnerable > 1.5f)
    }

    @Test
    fun thePausePlanesRedFoodReturnsAndItsBlueFoodGoesToThePool() {
        val g = playing()
        press(g) { pressBack = true }
        g.step(40)
        g.drainEvents()
        g.offer(FoodType.RED)
        g.update(DT, idle)
        assertEquals(GameState.LEVEL_CHANGE, g.state)
        assertEquals(1, g.drainEvents().of<GameEvent.Dive>().size)
        g.step(80)
        assertEquals(GameState.PLAY, g.state)
        assertEquals(0, g.depth)
        // Back to the pause plane, then the blue food.
        val p = g.player
        p.addSegment()
        val segments = p.segments.size
        press(g) { pressBack = true }
        assertEquals(GameState.PAUSE, g.state)
        g.step(40)
        g.drainEvents()
        g.offer(FoodType.BLUE)
        g.update(DT, idle)
        assertEquals(GameState.POOL, g.state)
        assertEquals(-1, g.depth)
        assertEquals(-1f, g.cameraDepth, 0f)
        val rises = g.drainEvents().of<GameEvent.Rise>()
        assertEquals(1, rises.size)
        assertEquals(0, rises[0].fromDepth)
        assertEquals(-1, rises[0].toDepth)
        assertSame(p, g.player)
        assertEquals(segments, g.player.segments.size)
        assertEquals(0f, g.player.head.x, 0f)
        assertEquals(Tuning.POOL_PLAYER_Y, g.player.head.y, 1e-3f)
        assertEquals(1, g.playerPlane.eggs.size)
        assertEquals(1, g.playerPlane.food.size)
        assertEquals(-1f, g.playerPlane.depth, 0f)
    }

    @Test
    fun losingTheLastCircleRetreatsOneLevelUpWithOneCircleBack() {
        val g = playing()
        // On the first level there is nowhere to retreat to.
        g.player.head.circleLit = false
        g.update(DT, idle)
        assertEquals(GameState.HURT, g.state)
        assertEquals(0, g.depth)
        val events = g.drainEvents()
        assertEquals(1, events.of<GameEvent.PlayerDefeated>().size)
        assertTrue(events.of<GameEvent.Rise>().isEmpty())
        assertEquals(1, g.player.litCircles())
        assertTrue(g.player.invulnerable > 2.9f)
        g.step(95)
        assertEquals(GameState.PLAY, g.state)
        assertTrue(g.player.invulnerable > 1f)
        // One level down, the same thing moves the player up.
        g.changeLevel(1)
        g.step(80)
        assertEquals(GameState.PLAY, g.state)
        val p = g.player
        p.addSegment()
        p.segments[1].stage = 2
        p.refreshRadii()
        val size = p.segments.size
        val radius = p.headRadius
        g.drainEvents()
        for (s in p.segments) if (s.hasCircle) s.circleLit = false
        g.update(DT, idle)
        assertEquals(GameState.HURT, g.state)
        assertEquals(0, g.depth)
        assertEquals(0, g.playerPlane.levelIndex)
        assertEquals(listOf(GameEvent.PlayerDefeated(0f, 120f), GameEvent.Rise(0f, 120f, 1, 0)), g.drainEvents())
        assertEquals(1, p.litCircles())
        assertEquals(1, p.circles())
        assertEquals(size, p.segments.size)
        assertEquals(radius, p.headRadius, 0f)
        assertEquals(2, p.segments[1].stage)
        g.step(40)
        assertEquals(0f, g.cameraDepth, 0f)
        g.step(60)
        assertEquals(GameState.PLAY, g.state)
    }

    @Test
    fun theBallEndsTheCampaignAndTheNextCreatureHatches() {
        val g = playing()
        g.changeLevel(15)
        g.step(80)
        assertEquals(GameState.PLAY, g.state)
        assertEquals(15, g.lastLevel)
        assertEquals(1, g.playerPlane.food.count { it.type == FoodType.BALL })
        g.drainEvents()
        g.offer(FoodType.BALL)
        g.update(DT, idle)
        assertEquals(GameState.COMPLETE, g.state)
        assertEquals(15, g.depth)
        assertEquals(1, g.drainEvents().of<GameEvent.CampaignComplete>().size)
        g.step(100)
        assertEquals(GameState.COMPLETE, g.state)
        g.step(150)
        assertEquals(GameState.POOL, g.state)
        assertEquals(-1, g.depth)
        assertEquals(listOf(CreatureKind.SNAKE, CreatureKind.JELLYFISH), g.unlocked)
        assertEquals(CreatureKind.JELLYFISH, g.campaign)
        assertEquals(CreatureKind.JELLYFISH, g.player.kind)
        assertEquals(3, g.player.segments.size)
        assertEquals(1, g.drainEvents().of<GameEvent.Hatch>().size)
        assertEquals(2, g.playerPlane.eggs.size)
        assertEquals(SaveData(2, false), g.toSave())
        assertFalse(g.creditsSeen)
    }

    @Test
    fun theFifthCampaignUnlocksTheCreditsAndTheirBallMarksThemSeen() {
        val g = Game(1L)
        g.applySave(SaveData(unlocked = 5))
        g.toPool()
        assertEquals(CreatureKind.PREDATOR, g.campaign)
        g.toPlay()
        g.changeLevel(15)
        g.step(80)
        g.offer(FoodType.BALL)
        g.update(DT, idle)
        assertEquals(GameState.COMPLETE, g.state)
        g.step(250)
        assertEquals(GameState.POOL, g.state)
        assertEquals(Campaigns.order, g.unlocked)
        assertEquals(6, g.unlocked.size)
        assertEquals(CreatureKind.CREDIT_SNAKE, g.campaign)
        assertEquals(CreatureKind.CREDIT_SNAKE, g.player.kind)
        assertEquals(0, g.player.circles())
        assertEquals(SaveData(6, false), g.toSave())
        assertEquals(6, g.playerPlane.eggs.size)
        // The credits have seven levels; their ball ends the game.
        g.toPlay()
        assertEquals(6, g.lastLevel)
        g.changeLevel(6)
        g.step(80)
        g.drainEvents()
        g.offer(FoodType.BALL)
        g.update(DT, idle)
        assertEquals(GameState.COMPLETE, g.state)
        g.step(250)
        assertEquals(GameState.POOL, g.state)
        assertTrue(g.creditsSeen)
        assertEquals(SaveData(6, true), g.toSave())
        assertEquals(CreatureKind.CREDIT_SNAKE, g.campaign)
        assertEquals(CreatureKind.CREDIT_SNAKE, g.player.kind)
        assertTrue(g.drainEvents().of<GameEvent.Hatch>().isEmpty())
    }

    @Test
    fun backOnTheTopScreensAsksToExitUntilAcknowledged() {
        val g = Game(1L)
        press(g) { pressBack = true }
        assertTrue(g.exitRequested)
        assertEquals(GameState.CONTROLS, g.state)
        g.acknowledgeExit()
        assertFalse(g.exitRequested)
        press(g) { pressOk = true }
        press(g) { pressBack = true }
        assertTrue(g.exitRequested)
        assertEquals(GameState.LOGO, g.state)
        g.acknowledgeExit()
        g.toPool()
        press(g) { pressBack = true }
        assertTrue(g.exitRequested)
        assertEquals(GameState.POOL, g.state)
        g.acknowledgeExit()
        assertFalse(g.exitRequested)
        g.toPlay()
        press(g) { pressBack = true }
        assertEquals(GameState.PAUSE, g.state)
        assertFalse(g.exitRequested)
    }

    @Test
    fun twelveIdleSecondsRetireTheCreatureButAHeldDirectionOrButtonIsInput() {
        val g = playing()
        // The travel food is taken away so that the creature stays on its level.
        g.playerPlane.foodList.removeAll { it.type == FoodType.RED || it.type == FoodType.BLUE }
        // A direction held without any change is input: no pause, however long it is held.
        val held = InputState()
        held.aimX = 1f
        g.step(740, held)
        assertEquals(GameState.PLAY, g.state)
        assertTrue(g.player.head.x > 1000f)
        // Twelve seconds without any input do pause.
        g.step(690)
        assertEquals(GameState.PLAY, g.state)
        g.step(40)
        assertEquals(GameState.PAUSE, g.state)
        assertEquals(0, g.depth)
        g.step(40)
        press(g) { pressBack = true }
        g.step(80)
        assertEquals(GameState.PLAY, g.state)
        // The ability button held on its own is input too.
        val boost = InputState()
        boost.boost = true
        g.step(740, boost)
        assertEquals(GameState.PLAY, g.state)
        assertEquals(0, g.depth)
    }

    @Test
    fun aDefeatedPredatorLosesItsLastSegmentAndKeepsItsSize() {
        val g = Game(4L)
        g.toPool()
        g.hatch(CreatureKind.PREDATOR, 0f, Tuning.POOL_PLAYER_Y)
        g.toPlay()
        val p = g.player
        assertEquals(CreatureKind.PREDATOR, p.kind)
        assertEquals(GameState.PLAY, g.state)
        p.addSegment()
        p.addSegment()
        val radius = p.headRadius
        for (seg in p.segments) if (seg.hasCircle) seg.circleLit = false
        g.update(DT, idle)
        assertEquals(GameState.HURT, g.state)
        assertEquals(4, p.segments.size)
        assertEquals(radius, p.headRadius, 0f)
        assertEquals(1, p.litCircles())
        g.step(100)
        assertEquals(GameState.PLAY, g.state)
        // Four segments or fewer are kept.
        for (seg in p.segments) if (seg.hasCircle) seg.circleLit = false
        g.update(DT, idle)
        assertEquals(GameState.HURT, g.state)
        assertEquals(4, p.segments.size)
        assertEquals(radius, p.headRadius, 0f)
        assertEquals(1, p.litCircles())
    }

    @Test
    fun thePlayerIsImmuneUntilTwoSecondsAfterArriving() {
        val g = playing()
        val p = g.player
        assertEquals(Tuning.ARRIVE_IMMUNITY, p.invulnerable, 0f)
        // A creature with the player's circle in its mouth: nothing happens while the player is immune.
        g.playerPlane.creatureList.add(computerCreature(900, CreatureKind.SNAKE, Size.NORMAL, false, false, p.head.x + 12f, p.head.y, PI_F))
        g.update(DT, idle)
        assertEquals(1, p.litCircles())
        assertEquals(0, g.drainEvents().of<GameEvent.CircleLost>().size)
        g.playerPlane.creatureList.clear()
        g.step(60)
        assertEquals(Tuning.ARRIVE_IMMUNITY - 61 * DT, p.invulnerable, 1e-3f)
        g.step(70)
        assertEquals(0f, p.invulnerable, 0f)
        // Two seconds after arriving the player can be bitten again.
        g.playerPlane.creatureList.add(computerCreature(901, CreatureKind.SNAKE, Size.NORMAL, false, false, p.head.x + 12f, p.head.y, PI_F))
        g.update(DT, idle)
        val events = g.drainEvents()
        assertEquals(1, events.of<GameEvent.CircleLost>().size)
        assertEquals(1, events.of<GameEvent.PlayerDefeated>().size)
        assertEquals(GameState.HURT, g.state)
        assertEquals(1, p.litCircles())
        assertTrue(p.invulnerable > 2.9f)
    }

    @Test
    fun thePlayerSPlaneAndTheOneBelowItAreSimulatedAndThePausePlaneKeepsItsLevelAlive() {
        val g = playing()
        val below = g.levelPlane(1)
        val further = g.levelPlane(2)
        assertTrue(below.populated)
        below.creatureList.clear()
        val swimmer = computerCreature(700, CreatureKind.SNAKE, Size.TINY, false, false, 0f, 0f, 0f)
        below.creatureList.add(swimmer)
        val food = makeFood(FoodType.BASIC, 80f, 0f, 1)
        below.foodList.add(food)
        val still = computerCreature(701, CreatureKind.SNAKE, Size.TINY, false, false, 50f, 50f, 0f)
        further.creatureList.add(still)
        val sx = still.head.x
        val sy = still.head.y
        // Playing level 0: level 1, below, is simulated; level 2 is not.
        assertTrue(g.planes.contains(below))
        assertFalse(g.planes.contains(further))
        var n = 0
        while (below.food.any { it === food } && n < 240) {
            g.step(1)
            n++
        }
        assertTrue("the creature below ate after $n steps", n in 10 until 240)
        assertEquals(1, swimmer.head.dots)
        assertEquals(sx, still.head.x, 0f)
        assertEquals(sy, still.head.y, 0f)
        // Paused half a level above level 0: that level still lives, level 1 is frozen.
        val level = g.levelPlane(0)
        level.creatureList.clear()
        val keeper = computerCreature(702, CreatureKind.SNAKE, Size.TINY, false, false, 0f, 0f, 0f)
        level.creatureList.add(keeper)
        val levelFood = makeFood(FoodType.BASIC, 80f, 0f, 1)
        level.foodList.add(levelFood)
        press(g) { pressBack = true }
        assertEquals(GameState.PAUSE, g.state)
        assertTrue(g.planes.contains(level))
        val wx = swimmer.head.x
        g.step(1)
        assertFalse("level 1 is out of sight from the pause plane", g.planes.contains(below))
        n = 0
        while (level.food.any { it === levelFood } && n < 240) {
            g.step(1)
            n++
        }
        assertTrue("the creature on the level ate after $n steps", n in 10 until 240)
        assertEquals(1, keeper.head.dots)
        assertEquals(wx, swimmer.head.x, 0f)
        assertEquals(sx, still.head.x, 0f)
        assertEquals(1, g.player.litCircles())
        press(g) { pressBack = true }
        g.step(80)
        assertEquals(GameState.PLAY, g.state)
        assertEquals(sx, still.head.x, 0f)
    }

    @Test
    fun pauseRetiresAPlayingCreatureAndDoesNothingElsewhere() {
        val g = playing()
        g.pause()
        assertEquals(GameState.PAUSE, g.state)
        g.pause()
        assertEquals(GameState.PAUSE, g.state)
        g.step(40)
        g.pause()
        press(g) { pressBack = true }
        g.step(80)
        assertEquals(GameState.PLAY, g.state)
        val h = Game(1L)
        h.pause()
        assertEquals(GameState.CONTROLS, h.state)
        h.toPool()
        h.pause()
        assertEquals(GameState.POOL, h.state)
    }

    @Test
    fun pressesAreClearedAndTheClocksAdvanceInEveryState() {
        val g = Game(1L)
        val input = InputState()
        input.pressOk = true
        input.pressUp = true
        input.pressBack = true
        input.pressLeft = true
        input.pressRight = true
        input.pressDown = true
        assertEquals(GameState.LOGO, g.state)
        assertEquals(0f, g.stateTime, 0f)
        assertFalse(input.pressOk || input.pressUp || input.pressBack || input.pressLeft || input.pressRight || input.pressDown)
        g.update(DT, input)
        g.update(DT, input)
        assertEquals(2 * DT, g.stateTime, 1e-6f)
        val h = Game(1L)
        h.update(DT, idle)
        h.update(DT, idle)
        assertEquals(GameState.CONTROLS, h.state)
        assertEquals(2 * DT, h.stateTime, 1e-6f)
        val k = playing()
        assertNotSame(k.playerPlane, k.planes[0])
        k.update(DT, idle)
        assertEquals(DT, k.stateTime, 1e-6f)
    }
}
