package tv.flow.game.gl.scene

import android.opengl.GLES30
import tv.flow.game.gl.FrameView
import tv.flow.game.gl.Gl
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.Game
import tv.flow.game.sim.GameState
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** How far an arrow's tip lies inside the edge of the view, in design pixels. */
private const val ARROW_INSET = 60f

/** The arrow's size: from its back to its tip, and from its back to each arm's end. */
private const val ARROW_BACK = 25f
private const val ARROW_ARM = 55.9f
private const val ARROW_BEND = 0.4636f

/**
 * For a red or blue travel cell of the player's plane that lies outside the view: a pulsing
 * chevron where the line from the centre to it crosses a border inset by 60 design pixels,
 * with a soft halo of its colour. Design pixels; the plane's scale is the Canvas renderer's.
 */
internal fun Particles.drawEdgeArrows(gl: Gl, game: Game, view: FrameView, time: Float) {
    if (game.state != GameState.PLAY) return
    val plane = game.playerPlane
    val scale = 600f / (600f + 300f * (plane.depth - game.cameraDepth))
    val width = view.designWidth
    val height = view.designHeight
    val food = plane.food
    val cameraX = game.camera.x
    val cameraY = game.camera.y
    var blobs = 0
    var strokes = 0
    for (i in food.indices) {
        val f = food[i]
        if (f.type != FoodType.RED && f.type != FoodType.BLUE) continue
        val tint = if (f.type == FoodType.RED) 1f else 2f
        val sx = width * 0.5f + (f.x - cameraX) * scale
        val sy = height * 0.5f + (f.y - cameraY) * scale
        if (sx >= 0f && sx <= width && sy >= 0f && sy <= height) continue
        val dx = sx - width * 0.5f
        val dy = sy - height * 0.5f
        val t = min(
            (width * 0.5f - ARROW_INSET) / max(abs(dx), 0.001f),
            (height * 0.5f - ARROW_INSET) / max(abs(dy), 0.001f),
        )
        val ax = width * 0.5f + dx * t
        val ay = height * 0.5f + dy * t
        val pulse = 0.75f + 0.25f * sin(time * 4f)
        val angle = atan2(dy, dx)
        blobs = putQuad(dots.data, blobs, ax, ay, 95f, 2f, 1f, 1f, tint, 0.6f * pulse)
        // a V pointing along the angle: a wide stroke of the tint under a thin white one
        for (layer in 0 until 2) {
            val wide = if (layer == 0) 11f else 3.5f
            val colour = if (layer == 0) tint else 0f
            val alpha = (if (layer == 0) 1f else 0.8f) * pulse
            for (side in -1..1 step 2) {
                val rx = ax - cos(angle) * ARROW_BACK - sin(angle) * side * ARROW_BACK
                val ry = ay - sin(angle) * ARROW_BACK + cos(angle) * side * ARROW_BACK
                strokes = putQuad(lines.data, strokes, rx, ry, ARROW_ARM, wide, angle - side * ARROW_BEND, colour, 0f, alpha)
            }
        }
    }
    if (blobs + strokes == 0) return
    gl.blendNormal()
    if (dots.ensure(gl)) {
        dotsColour = gl.location(dots.program, "uColour")
    }
    gl.use(dots.program)
    dots.screen(gl, width, height, time)
    GLES30.glUniform4f(dotsColour, 1f, 1f, 1f, 1f)
    dots.draw(gl, blobs)
    if (lines.ensure(gl)) {
        lineColour = gl.location(lines.program, "uColour")
        linePick = gl.location(lines.program, "uPick")
    }
    gl.use(lines.program)
    lines.screen(gl, width, height, time)
    GLES30.glUniform4f(lineColour, 1f, 1f, 1f, 1f)
    GLES30.glUniform1f(linePick, 1f)
    lines.draw(gl, strokes)
}
