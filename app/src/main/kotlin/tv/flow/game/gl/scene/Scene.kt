package tv.flow.game.gl.scene

import tv.flow.game.gl.FrameView
import tv.flow.game.gl.Gl
import tv.flow.game.gl.PlaneView
import tv.flow.game.gl.ScenePainter
import tv.flow.game.sim.Game
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState
import tv.flow.game.sim.Organism
import tv.flow.game.sim.Plane
import kotlin.math.abs
import kotlin.math.min

private const val MAX_CREATURES = 512

/**
 * Everything that lives in the water. A plane: its food and eggs, its computer creatures
 * largest first, the player last, the effects on the player's plane. Over all planes: the
 * edge arrows and the streaks of a level change. The washes of the states are the engine's.
 * `CreatureBody` draws a creature.
 */
class Scene : ScenePainter {
    private val food = FoodShapes()
    private val body = CreatureBody()
    private val particles = Particles()
    private val order = IntArray(MAX_CREATURES)
    private val water = FloatArray(3)
    private var lastTime = Float.NaN
    private var frameDt = 0f
    private var boost = 0f

    override fun drawPlane(gl: Gl, game: Game, plane: Plane, view: PlaneView, time: Float) {
        if (view.alpha <= 0.001f || view.scale <= 0f) return
        beginFrame(time, game)
        val playerPlane = plane === game.playerPlane
        val player = game.player
        val simulated = game.state != GameState.CONTROLS
        // what lies outside this many world units of the camera is not on screen
        val halfWidth = view.designWidth * 0.5f / view.scale + 80f
        val halfHeight = view.designHeight * 0.5f / view.scale + 80f
        // texels of the bound target for a world unit: what the creature fields are made at
        val density = gl.density(view.designWidth) * view.scale

        food.draw(gl, plane.food, plane.eggs, view, time, halfWidth, halfHeight)

        // largest first, so small ones stay visible: an insertion sort on the head radius
        val creatures = plane.creatures
        val count = min(creatures.size, MAX_CREATURES)
        for (i in 0 until count) {
            val radius = headRadius(creatures[i])
            var j = i - 1
            while (j >= 0 && headRadius(creatures[order[j]]) < radius) {
                order[j + 1] = order[j]
                j--
            }
            order[j + 1] = i
        }
        mouthWater(plane)
        for (i in 0 until count) {
            val organism = creatures[order[i]]
            if (organism.alive && onScreen(organism, view, halfWidth, halfHeight)) {
                body.draw(gl, organism, view, time, frameDt, simulated, density, water[0], water[1], water[2], 0f)
            }
        }
        if (playerPlane && player.alive && player.segments.isNotEmpty()) {
            val cruise = player.cruiseSpeed()
            val fast = particles.bubbleRun > 0f || particles.streakRun > 0f || (cruise > 0f && player.speed > cruise * 1.6f)
            boost += ((if (fast) 1f else 0f) - boost) * min(1f, frameDt * 6f)
            body.draw(gl, player, view, time, frameDt, simulated, density, water[0], water[1], water[2], boost)
            particles.draw(gl, view, time, player, halfWidth, halfHeight)
        }
        gl.blendNormal()
    }

    override fun drawOverlay(gl: Gl, game: Game, view: FrameView, time: Float) {
        beginFrame(time, game)
        if (game.state == GameState.CONTROLS) return
        particles.drawEdgeArrows(gl, game, view, time)
        particles.drawStreaks(gl, view.designWidth, view.designHeight, time)
        gl.blendNormal()
    }

    override fun onEvents(events: List<GameEvent>) = particles.onEvents(events)

    override fun release(gl: Gl) {
        food.release(gl)
        body.release(gl)
        particles.release(gl)
        lastTime = Float.NaN
        boost = 0f
    }

    /**
     * Runs the effects once per frame, at the first call of a new frame: the clock that stands
     * still or starts again when the screen changes makes no time pass.
     */
    private fun beginFrame(time: Float, game: Game) {
        if (time == lastTime) return
        frameDt = if (lastTime.isNaN() || time < lastTime) 0f else min(0.1f, time - lastTime)
        lastTime = time
        val simulated = game.state != GameState.CONTROLS
        particles.update(if (simulated) frameDt else 0f, game.player)
    }

    /** The dark colour of an open mouth: the plane's water, mixed and darkened. */
    private fun mouthWater(plane: Plane) {
        for (c in 0 until 3) {
            val shift = 16 - c * 8
            val top = (plane.waterTop shr shift) and 255
            val bottom = (plane.waterBottom shr shift) and 255
            water[c] = (top + (bottom - top) * 0.5f) / 255f * 0.4f
        }
    }

    private fun headRadius(organism: Organism): Float =
        if (organism.segments.isEmpty()) 0f else organism.segments[0].r

    private fun onScreen(organism: Organism, view: PlaneView, halfWidth: Float, halfHeight: Float): Boolean {
        val segments = organism.segments
        if (segments.isEmpty()) return false
        val head = segments[0]
        val reach = organism.reach() + head.r * 4f
        return abs(head.x - view.cameraX) <= halfWidth + reach && abs(head.y - view.cameraY) <= halfHeight + reach
    }
}
