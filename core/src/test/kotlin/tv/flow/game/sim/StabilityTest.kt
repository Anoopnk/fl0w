package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class StabilityTest {
    private fun checkOrganism(o: Organism, where: String) {
        assertTrue("$where ${o.kind}: finite", o.isFinite())
        assertTrue("$where: at least the head", o.segments.size >= 1)
        assertTrue("$where: speed", o.speed >= 0f && o.speed < 20000f)
        assertTrue("$where: transit", o.dotsInTransit >= 0 && o.evolutionsInTransit >= 0)
        assertTrue("$where: charges", o.charges in 0..Tuning.EEL_SPOTS)
        assertTrue("$where: puff", o.puff >= 0f && o.puff <= 1f)
        assertTrue("$where: timers", o.statusTime >= 0f && o.abilityTime >= 0f && o.invulnerable >= 0f)
        assertEquals("$where: circles", o.circles(), o.litCircles() + o.dimCircles())
        assertTrue("$where: circle cap", o.circles() <= Bestiary.circleCap(o.kind))
        for (s in o.segments) {
            assertTrue("$where: stage", s.stage in 0..Tuning.MAX_STAGE)
            assertTrue("$where: dots ${s.dots} for stage ${s.stage}", s.dots in 0..maxOf(1, s.stage))
        }
        if (o.alive && o.isPlayer) assertTrue("$where: three segments", o.segments.size >= 3)
        if (!o.isPlayer) assertTrue("$where: a creature with circles has a lit one", o.circles() == 0 || o.litCircles() > 0)
    }

    private fun check(g: Game, step: Int) {
        val where = "step $step of ${g.campaign} in ${g.state} at ${g.depth}"
        assertTrue(where, finite(g.camera.x) && finite(g.camera.y) && finite(g.cameraDepth) && finite(g.stateTime))
        assertTrue(where, finite(g.camera.zoom))
        assertTrue(where, g.depth >= -1 && g.depth <= g.lastLevel)
        checkOrganism(g.player, "$where player")
        if (g.player.kind == CreatureKind.CREDIT_SNAKE) assertEquals(where, 0, g.player.circles())
        for (plane in g.planes) {
            for (c in plane.creatures) checkOrganism(c, "$where creature ${c.id}")
            for (f in plane.food) assertTrue(where, finite(f.x) && finite(f.y) && f.r > 0f && f.dots >= 0)
            for (e in plane.eggs) assertTrue(where, finite(e.x) && finite(e.y))
        }
        assertTrue(where, g.planes.any { it === g.playerPlane })
        var last = Float.MAX_VALUE
        for (p in g.planes) {
            assertTrue("$where: deepest first", p.depth <= last)
            last = p.depth
        }
    }

    private fun exercise(kind: CreatureKind, seed: Long): Game {
        val g = Game(seed)
        g.toPool()
        g.hatch(kind, 0f, Tuning.POOL_PLAYER_Y)
        g.toPlay()
        val levels = g.lastLevel + 1
        assertEquals(7, levels.takeIf { kind == CreatureKind.CREDIT_SNAKE } ?: 16)
        val input = InputState()
        var level = 0
        for (i in 0 until 3600) {
            val a = i * 0.013f
            input.aimX = sin(a * 1.7f)
            input.aimY = cos(a * 0.9f)
            input.boost = (i % 150) < 50
            input.pressBack = g.state == GameState.PAUSE
            if (g.state == GameState.POOL) g.toPlay()
            if (i % 225 == 0 && g.state == GameState.PLAY) {
                level = (level + 1) % levels
                g.changeLevel(level)
            }
            g.update(DT, input)
            check(g, i)
            g.drainEvents()
        }
        return g
    }

    @Test
    fun threeThousandSixHundredStepsOfRandomInputAsTheSnake() {
        val g = exercise(CreatureKind.SNAKE, 101L)
        assertTrue(g.player.segments.size >= 3)
    }

    @Test
    fun randomInputAsTheJellyFish() {
        exercise(CreatureKind.JELLYFISH, 102L)
    }

    @Test
    fun randomInputAsTheManta() {
        val g = exercise(CreatureKind.MANTA, 103L)
        assertTrue(g.player.segments.size >= 3)
    }

    @Test
    fun randomInputAsTheElectricEel() {
        val g = exercise(CreatureKind.ELECTRIC_EEL, 104L)
        assertTrue(g.player.charges in 0..Tuning.EEL_SPOTS)
    }

    @Test
    fun randomInputAsThePredator() {
        val g = exercise(CreatureKind.PREDATOR, 105L)
        assertTrue(g.player.segments.size >= 3)
    }

    @Test
    fun randomInputAsTheCreditSnake() {
        val g = exercise(CreatureKind.CREDIT_SNAKE, 106L)
        assertEquals(0, g.player.circles())
    }

    @Test
    fun noInputAtAllIsStableToo() {
        val g = Game(7L)
        g.toPool()
        g.toPlay()
        val input = InputState()
        for (i in 0 until 3600) {
            g.update(DT, input)
            if (i % 10 == 0) check(g, i)
            g.drainEvents()
        }
        // Twelve seconds without input retire the creature; nothing else moves it.
        assertEquals(GameState.PAUSE, g.state)
        assertEquals(0, g.depth)
    }

    @Test
    fun holdingStillOnTheControlsAndLogoScreensIsStable() {
        val g = Game(8L)
        val input = InputState()
        for (i in 0 until 600) {
            g.update(DT, input)
            g.drainEvents()
        }
        assertEquals(GameState.CONTROLS, g.state)
        input.pressOk = true
        g.update(DT, input)
        for (i in 0 until 1800) {
            input.aimX = cos(i * 0.02f)
            input.aimY = 0f
            g.update(DT, input)
            g.drainEvents()
            if (g.state != GameState.LOGO) break
        }
        assertTrue(g.state == GameState.LOGO || g.state == GameState.POOL)
    }
}
