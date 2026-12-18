package tv.flow.game.render

import android.graphics.Canvas
import android.graphics.Color
import tv.flow.game.sim.Game
import tv.flow.game.sim.Plane
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The haze over the planes below: dark blue at 0.28 alpha. */
private val HAZE = Color.argb(71, 10, 26, 51)

/**
 * The planes of water in perspective. Each plane is drawn in its own world units, scaled about
 * the screen centre by its distance from the camera and faded by it; the deepest comes first.
 */
internal class PlaneDraw(
    private val paints: Paints,
    var view: Viewport,
    private val food: FoodRenderer,
    private val guides: FoodGuides,
    private val creatures: CreatureRenderer,
    private val fx: Fx,
) {
    /** Scale of a plane about the screen centre: 1 on the camera's plane, 0.667 one level below. */
    fun scale(d: Float): Float = 600f / (600f + 300f * d)

    /** True for a plane that lies near enough to the camera to be drawn. */
    fun inRange(d: Float): Boolean = d >= NEAR && d <= FAR

    /** Draws every plane near the camera, deepest first. `cilia` is false on slow frames. */
    fun drawAll(canvas: Canvas, game: Game, time: Float, delta: Float, simulated: Boolean, cilia: Boolean) {
        val planes = game.planes
        val cameraDepth = game.cameraDepth
        val camera = game.camera
        val cameraX = camera.x
        val cameraY = camera.y
        val playerPlane = game.playerPlane
        val player = game.player
        val near = nearest(planes, cameraDepth)

        // The planes below come first, then a haze that pushes them back, then the plane the
        // camera is on and the ones above it.
        var hazed = false
        for (pass in 0 until 2) {
            for (i in planes.indices) {
                val plane = planes[i]
                val d = plane.depth - cameraDepth
                if (!inRange(d) || (d > 0f) != (pass == 0)) continue
                val s = scale(d)
                paints.alphaScale = max(0f, if (d > 0f) 1f - 0.7f * d else 1f + d)
                if (i == near) paints.alphaScale = 1f
                paints.soft = min(1f, max(0f, d))
                // a plane below is drawn with soft sprites only: no cilia, rings or other outlines
                paints.softOnly = d > 0f
                canvas.save()
                canvas.translate(DESIGN_WIDTH * 0.5f, DESIGN_HEIGHT * 0.5f)
                canvas.scale(s, s)
                canvas.translate(-cameraX, -cameraY)
                // what lies outside this many world units of the camera is not on screen
                val halfWidth = view.designWidth * 0.5f / s + 80f
                val halfHeight = view.designHeight * 0.5f / s + 80f
                val waterColor = darkened(blend(opaque(plane.waterTop), opaque(plane.waterBottom), 0.5f), 0.4f)
                if (plane.creditLines > 0) guides.drawCreditText(canvas, plane)
                food.drawFood(canvas, plane.food, time, cameraX, cameraY, halfWidth, halfHeight)
                guides.drawEggs(canvas, plane.eggs, time)
                creatures.draw(
                canvas, plane.creatures, if (plane === playerPlane) player else null,
                time, delta, simulated, waterColor, cilia && d <= 0f, cameraX, cameraY, halfWidth, halfHeight,
                )
                if (plane === playerPlane) fx.draw(canvas, player, cameraX, cameraY, halfWidth, halfHeight)
                canvas.restore()
                if (pass == 0) hazed = true
            }
            if (pass == 0 && hazed) {
                // a faint dark-blue haze over the planes below, before the plane of the camera
                paints.alphaScale = 1f
                paints.fillRect(canvas, HAZE, view.designLeft, view.designTop, view.designRight, view.designBottom)
            }
        }
        paints.alphaScale = 1f
        paints.soft = 0f
        paints.softOnly = false
    }

    /**
     * Index, in `planes`, of the plane the camera is practically on, among those in range;
     * -1 for none. Halfway through a level change no plane qualifies, so both fade.
     */
    private fun nearest(planes: List<Plane>, cameraDepth: Float): Int {
        var best = -1
        var bestDistance = 0f
        for (i in planes.indices) {
            val distance = abs(planes[i].depth - cameraDepth)
            if (!inRange(planes[i].depth - cameraDepth) || distance > NEAR_ENOUGH) continue
            if (best < 0 || distance < bestDistance) {
                best = i
                bestDistance = distance
            }
        }
        return best
    }

    private companion object {
        /** A plane is drawn from this far above the camera ... */
        const val NEAR = -1.2f

        /** ... to this far below it. */
        const val FAR = 1.5f

        /** A plane closer than this to the camera's depth is the one the camera is on. */
        const val NEAR_ENOUGH = 0.25f
    }
}
