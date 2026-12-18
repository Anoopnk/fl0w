package tv.flow.game.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import tv.flow.game.sim.Egg
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.Plane

private const val RED_TINT = 0xFF4C44
private const val BLUE_TINT = 0x3FA9F5

/**
 * What guides the player: the eggs of the selection pool, the credit text next to its
 * circles, and the arrows at the edge of the view for travel cells that lie off it.
 */
internal class FoodGuides(
    private val sprites: Sprites,
    private val paints: Paints,
    light: Typeface,
    private val credits: Array<String>,
) {
    private val lightFace = light
    private val path = Path()
    private val metrics = Paint.FontMetrics()

    /** Eggs: soft ellipses, 1 : 1.35, in their creature's evolution colour, bobbing gently. */
    fun drawEggs(canvas: Canvas, eggs: List<Egg>, time: Float) {
        for (i in eggs.indices) {
            val egg = eggs[i]
            val tint = kindTint(egg.kind)
            val bob = sin(time * 1.3f + egg.x * 0.011f) * 5f
            canvas.save()
            canvas.translate(egg.x, egg.y + bob)
            canvas.scale(1f, 1.35f)
            paints.additive()
            paints.blit(canvas, sprites.aura(tint), 0f, 0f, 150f, 150f, 0.35f)
            paints.normal()
            paints.blit(canvas, sprites.circle(tint), 0f, 0f, 60f, 60f, 1f)
            paints.blit(canvas, sprites.nucleus(0xFFFFFF), 0f, 0f, 30f, 30f, 0.7f)
            canvas.restore()
        }
    }

    /**
     * Credit line `i` of the plane ends 90 pixels left of its circle at world (200, (i - 1.5) × 170),
     * and dims once the circle has been eaten. A plane shows its own four of the credit lines:
     * the ones from `levelIndex × creditLines` on.
     */
    fun drawCreditText(canvas: Canvas, plane: Plane) {
        val text = paints.text
        text.typeface = lightFace
        text.textSize = 36f
        text.textAlign = Paint.Align.RIGHT
        text.letterSpacing = 0f
        text.color = opaque(0xFFFFFF)
        text.getFontMetrics(metrics)
        val lift = (metrics.ascent + metrics.descent) * 0.5f
        val food = plane.food
        val first = plane.levelIndex * plane.creditLines
        for (i in 0 until plane.creditLines) {
            if (first + i >= credits.size || first + i < 0) break
            var eaten = true
            for (j in food.indices) {
                val f = food[j]
                if (f.type == FoodType.CREDIT && f.line == i) {
                    eaten = false
                    break
                }
            }
            // on a plane below, drawn at 0.3 alpha, 0.4 reads as 0.12: the current level's text comes first
            paints.textAlpha(if (paints.softOnly) 0.4f else if (eaten) 0.22f else 0.9f)
            canvas.drawText(credits[first + i], 110f, (i - 1.5f) * 170f - lift, text)
        }
        text.textAlign = Paint.Align.CENTER
    }

    /**
     * For a red or blue travel cell of the plane that lies outside the view: a pulsing chevron
     * where the line from the centre to it crosses a border inset by 60 pixels. Design pixels.
     */
    fun drawEdgeArrows(
        canvas: Canvas, plane: Plane, scale: Float, cameraX: Float, cameraY: Float, time: Float,
        x0: Float, y0: Float, x1: Float, y1: Float,
    ) {
        paints.alphaScale = 1f
        val food = plane.food
        val centreX = DESIGN_WIDTH * 0.5f
        val centreY = DESIGN_HEIGHT * 0.5f
        val limitX = (x1 - x0) * 0.5f - 60f
        val limitY = (y1 - y0) * 0.5f - 60f
        for (i in food.indices) {
            val f = food[i]
            if (f.type != FoodType.RED && f.type != FoodType.BLUE) continue
            val tint = if (f.type == FoodType.RED) RED_TINT else BLUE_TINT
            val sx = centreX + (f.x - cameraX) * scale
            val sy = centreY + (f.y - cameraY) * scale
            if (sx >= x0 && sx <= x1 && sy >= y0 && sy <= y1) continue
            val dx = sx - centreX
            val dy = sy - centreY
            val t = min(limitX / max(abs(dx), 0.001f), limitY / max(abs(dy), 0.001f))
            val ax = centreX + dx * t
            val ay = centreY + dy * t
            val pulse = 0.75f + 0.25f * sin(time * 4f)
            val angle = atan2(dy, dx) * RAD_TO_DEG
            paints.additive()
            paints.blit(canvas, sprites.aura(tint), ax, ay, 190f, 190f, 0.6f * pulse)
            paints.normal()
            chevron(canvas, ax, ay, angle, 50f, tint, pulse, 11f)
            chevron(canvas, ax, ay, angle, 50f, 0xFFFFFF, 0.8f * pulse, 3.5f)
        }
    }

    /** A V pointing along `angle`, in degrees. */
    private fun chevron(
        canvas: Canvas, x: Float, y: Float, angle: Float, size: Float,
        color: Int, alpha: Float, width: Float,
    ) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle)
        path.reset()
        path.moveTo(-size * 0.5f, -size * 0.5f)
        path.lineTo(size * 0.5f, 0f)
        path.lineTo(-size * 0.5f, size * 0.5f)
        paints.strokeColor(alpha, color)
        paints.stroke.strokeWidth = width
        canvas.drawPath(path, paints.stroke)
        canvas.restore()
    }
}
