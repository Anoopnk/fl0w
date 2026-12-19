package tv.flow.game.gl.scene

import android.opengl.GLES30
import tv.flow.game.gl.Gl
import tv.flow.game.gl.PlaneView
import tv.flow.game.sim.Organism
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val HALF_PI = 1.5707964f

/**
 * The particles and the effects that follow the player, in world units of the plane; those
 * outside `halfWidth` by `halfHeight` of the camera are skipped.
 */
internal fun Particles.draw(
    gl: Gl, view: PlaneView, time: Float, player: Organism?, halfWidth: Float, halfHeight: Float,
) {
    val dd = dots.data
    val ld = lines.data
    var nd = 0
    var nl = 0
    val cx = view.cameraX
    val cy = view.cameraY
    for (i in 0 until WORLD) {
        if (age[i] >= life[i]) continue
        if (abs(x[i] - cx) > halfWidth || abs(y[i] - cy) > halfHeight) continue
        val t = age[i] / life[i]
        when (kind[i]) {
            BUBBLE -> nd = putQuad(dd, nd, x[i], y[i], size[i] * (0.6f + 0.4f * t), 1f, 1.4f, 1.4f, 5f, t)
            SPARK -> {
                // a short streak along its way: motion makes it glint
                val speed = sqrt(vx[i] * vx[i] + vy[i] * vy[i])
                val ux = if (speed > 1f) vx[i] / speed else 1f
                val uy = if (speed > 1f) vy[i] / speed else 0f
                val wide = size[i] * 1.3f * (0.6f + 0.4f * (1f - t))
                nl = putQuad(
                    ld, nl, x[i] - ux * wide * 0.45f, y[i] - uy * wide * 0.45f, wide * 0.9f, wide,
                    atan2(uy, ux), colour[i].toFloat(), 0f, 1f - t,
                )
            }
            RING -> {
                val fade = 1f - t
                nd = putQuad(dd, nd, x[i], y[i], size[i] * (1f - fade * fade), 0f, 2f, 2f, colour[i].toFloat(), fade)
            }
            TRAIL -> nl = putQuad(
                ld, nl, x[i] - cos(angle[i]) * size[i] * 0.5f, y[i] - sin(angle[i]) * size[i] * 0.5f,
                size[i] * (1f - 0.5f * t), 5f, angle[i], colour[i].toFloat(), 0f, 0.8f * (1f - t),
            )
        }
    }
    val segments = player?.segments
    if (player != null && segments != null && segments.isNotEmpty()) {
        val head = segments[0]
        val r = head.r
        if (evolveAge >= 0f) {
            // a bright ring that runs down the body, on a gold light
            val index = min((evolveAge / 0.6f * (segments.size - 1)).toInt(), segments.size - 1)
            val segment = segments[index]
            nd = putQuad(dd, nd, segment.x, segment.y, segment.r * 2.5f, 2f, 1f, 1f, 7f, 0.6f * (1f - evolveAge / 0.6f))
            nd = putQuad(dd, nd, segment.x, segment.y, segment.r * 1.1f, 0f, 2f, 2f, 0f, 1f - evolveAge / 0.6f)
        }
        if (stunAge >= 0f) {
            // yellow sparks turning around the player
            val fade = 1f - stunAge / 1.2f
            val distance = r * 2.2f
            for (k in 0 until 6) {
                val a = stunAge * 5f + k * 6.2831855f / 6f
                nd = putQuad(dd, nd, head.x + cos(a) * distance, head.y + sin(a) * distance, 9f, 2f, 1f, 1f, 4f, fade)
            }
        }
        if (swirlAge >= 0f) {
            // swirl arcs that grow out of the bell
            val f = swirlAge / 1.5f
            val radius = r * (1.5f + 2.5f * f)
            val fade = 0.7f * (1f - f)
            for (k in 0 until 3) {
                var ax = 0f
                var ay = 0f
                for (j in 0..4) {
                    val a = swirlAge * 6.981f + k * 2.094f + j * 0.305f
                    val bx = head.x + cos(a) * radius
                    val by = head.y + sin(a) * radius
                    if (j > 0) {
                        nl = putQuad(ld, nl, ax, ay, radius * 0.305f, 4f, a - HALF_PI, 3f, 0f, fade)
                    }
                    ax = bx
                    ay = by
                }
            }
        }
        if (lungeAge >= 0f) {
            // a line ahead of the Predator, to where it lunges
            val fade = 1f - lungeAge / 0.6f
            val reach = r * 9f
            val span = 1f + reach * 2f * fade
            nl = putQuad(
                ld, nl, head.x + cos(player.angle) * (reach - span * 0.5f), head.y + sin(player.angle) * (reach - span * 0.5f),
                span, 14f, player.angle, 0f, 0f, 0.8f * fade,
            )
        }
    }
    if (nd + nl == 0) return
    gl.blendNormal()
    if (nl > 0) {
        if (lines.ensure(gl)) {
            lineColour = gl.location(lines.program, "uColour")
            linePick = gl.location(lines.program, "uPick")
        }
        gl.use(lines.program)
        lines.view(gl, view, time)
        GLES30.glUniform4f(lineColour, 1f, 1f, 1f, 1f)
        GLES30.glUniform1f(linePick, 1f)
        lines.draw(gl, nl)
    }
    if (nd > 0) {
        if (dots.ensure(gl)) {
            dotsColour = gl.location(dots.program, "uColour")
        }
        gl.use(dots.program)
        dots.view(gl, view, time)
        GLES30.glUniform4f(dotsColour, 1f, 1f, 1f, 1f)
        dots.draw(gl, nd)
    }
}

/** What belongs to no plane, in design pixels: the streaks of a level change. */
internal fun Particles.drawStreaks(gl: Gl, width: Float, height: Float, time: Float) {
    var nl = 0
    for (i in 0 until TRAVEL) {
        if (travelAge[i] >= travelLife[i]) continue
        val t = travelAge[i] / travelLife[i]
        val len = travelLength[i] * 1.3f
        val down = travelSpeed[i] > 0f
        nl = putQuad(
            lines.data, nl, travelX[i], travelY[i] - (if (down) 1f else -1f) * len * 0.5f, len, 7f,
            if (down) HALF_PI else -HALF_PI, 0f, 0f, (1f - t * t) * 0.4f,
        )
    }
    if (nl == 0) return
    gl.blendNormal()
    if (lines.ensure(gl)) {
        lineColour = gl.location(lines.program, "uColour")
        linePick = gl.location(lines.program, "uPick")
    }
    gl.use(lines.program)
    lines.screen(gl, width, height, time)
    GLES30.glUniform4f(lineColour, 1f, 1f, 1f, 1f)
    GLES30.glUniform1f(linePick, 1f)
    lines.draw(gl, nl)
}
