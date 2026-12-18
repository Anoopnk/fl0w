package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class DeterminismTest {
    /** The steering of step `i`: a slowly turning direction, the button in bursts, a few stray presses. */
    private fun script(i: Int, input: InputState) {
        val a = 0.3f + i * 0.01f
        input.aimX = cos(a)
        input.aimY = sin(a)
        input.boost = (i / 45) % 2 == 0
        input.pressOk = i % 200 == 7
        input.pressLeft = i % 200 == 8
    }

    private fun assertSameWorld(a: Game, b: Game) {
        assertEquals(a.state, b.state)
        assertEquals(a.depth, b.depth)
        assertEquals(a.cameraDepth, b.cameraDepth, 0f)
        assertEquals(a.campaign, b.campaign)
        assertEquals(a.camera.x, b.camera.x, 0f)
        assertEquals(a.camera.y, b.camera.y, 0f)
        assertEquals(a.planes.size, b.planes.size)
        for (i in a.planes.indices) {
            val pa = a.planes[i]
            val pb = b.planes[i]
            assertEquals(pa.depth, pb.depth, 0f)
            assertEquals(pa.creatures.size, pb.creatures.size)
            for (k in pa.creatures.indices) assertSameCreature(pa.creatures[k], pb.creatures[k])
            assertEquals(pa.food.size, pb.food.size)
            for (k in pa.food.indices) {
                assertEquals(pa.food[k].x, pb.food[k].x, 0f)
                assertEquals(pa.food[k].y, pb.food[k].y, 0f)
                assertEquals(pa.food[k].type, pb.food[k].type)
                assertEquals(pa.food[k].dots, pb.food[k].dots)
            }
            assertEquals(pa.eggs.size, pb.eggs.size)
        }
        assertSameCreature(a.player, b.player)
        assertEquals(a.player.id, b.player.id)
    }

    private fun assertSameCreature(x: Organism, y: Organism) {
        assertEquals(x.kind, y.kind)
        assertEquals(x.segments.size, y.segments.size)
        for (i in x.segments.indices) {
            val p = x.segments[i]
            val q = y.segments[i]
            assertEquals(p.x, q.x, 0f)
            assertEquals(p.y, q.y, 0f)
            assertEquals(p.r, q.r, 0f)
            assertEquals(p.stage, q.stage)
            assertEquals(p.dots, q.dots)
            assertEquals(p.hasCircle && p.circleLit, q.hasCircle && q.circleLit)
        }
        assertEquals(x.angle, y.angle, 0f)
        assertEquals(x.speed, y.speed, 0f)
        assertEquals(x.status, y.status)
        assertEquals(x.dotsInTransit, y.dotsInTransit)
        assertEquals(x.evolutionsInTransit, y.evolutionsInTransit)
        assertEquals(x.abilityTime, y.abilityTime, 0f)
        assertEquals(x.charges, y.charges)
        assertEquals(x.cloaked, y.cloaked)
    }

    @Test
    fun twoGamesWithTheSameSeedAndInputStayIdentical() {
        val a = Game(77L)
        val b = Game(77L)
        a.toPool()
        b.toPool()
        a.toPlay()
        b.toPlay()
        a.changeLevel(2)
        b.changeLevel(2)
        assertSameWorld(a, b)
        assertEquals(a.drainEvents(), b.drainEvents())
        for (i in 0 until 600) {
            // Every game reads its own input: a step consumes the presses.
            val inputA = InputState()
            val inputB = InputState()
            script(i, inputA)
            script(i, inputB)
            a.update(DT, inputA)
            b.update(DT, inputB)
            assertEquals(a.drainEvents(), b.drainEvents())
        }
        assertSameWorld(a, b)
        // Creatures were acting all along on the level and on the one below.
        assertTrue(a.allPlanes.any { it.creatures.isNotEmpty() })
    }

    @Test
    fun theSameSeedFromTheControlsScreenOnGivesTheSameGame() {
        val a = Game(1234L)
        val b = Game(1234L)
        val c = Game(1235L)
        for (i in 0 until 600) {
            // Every game reads its own input: a step consumes the presses.
            val inputA = InputState()
            val inputB = InputState()
            val inputC = InputState()
            script(i, inputA)
            script(i, inputB)
            script(i, inputC)
            a.update(DT, inputA)
            b.update(DT, inputB)
            c.update(DT, inputC)
        }
        assertSameWorld(a, b)
        assertEquals(a.drainEvents(), b.drainEvents())
        // Steered in a slow circle on the logo screen for ten seconds, the fish never reaches its food.
        assertEquals(GameState.LOGO, a.state)
        assertEquals(a.player.head.x, c.player.head.x, 0f)
        assertTrue(a.playerPlane.food[0].x != c.playerPlane.food[0].x || a.playerPlane.food[0].y != c.playerPlane.food[0].y)
    }

    @Test
    fun aLongerRunAmongCreaturesStaysIdentical() {
        val a = Game(-9L)
        val b = Game(-9L)
        for (g in listOf(a, b)) {
            g.applySave(SaveData(unlocked = 4))
            g.toPool()
            g.hatch(CreatureKind.ELECTRIC_EEL, 0f, 120f)
            g.toPlay()
            g.changeLevel(4)
            g.step(80)
        }
        for (i in 0 until 600) {
            // Every game reads its own input: a step consumes the presses.
            val inputA = InputState()
            val inputB = InputState()
            script(i, inputA)
            script(i, inputB)
            a.update(DT, inputA)
            b.update(DT, inputB)
            assertEquals(a.drainEvents(), b.drainEvents())
        }
        assertSameWorld(a, b)
    }
}
