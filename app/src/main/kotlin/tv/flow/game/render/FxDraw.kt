package tv.flow.game.render

import android.graphics.Canvas
import android.graphics.RectF
import tv.flow.game.sim.Organism
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val BUBBLE_TINT = 0xD8F0F0
private const val YELLOW_TINT = 0xFFE24A
private val arcOval = RectF()

/** Draws the particles, in world units of the player's plane; those off screen are skipped. */
internal fun Fx.draw(
    canvas: Canvas, player: Organism?,
    cameraX: Float, cameraY: Float, halfWidth: Float, halfHeight: Float,
) {
    val stroke = paints.stroke
    for (i in 0 until BUBBLES) {
        if (bage[i] >= blife[i]) continue
        if (abs(bx[i] - cameraX) > halfWidth || abs(by[i] - cameraY) > halfHeight) continue
        val t = bage[i] / blife[i]
        paints.strokeColor(0.45f * (1f - t), BUBBLE_TINT)
        stroke.strokeWidth = 1.4f
        canvas.drawCircle(bx[i], by[i], bsize[i] * (0.6f + 0.4f * t), stroke)
    }
    paints.additive()
    for (i in 0 until SPARKS) {
        if (sage[i] >= slife[i]) continue
        if (abs(sx[i] - cameraX) > halfWidth || abs(sy[i] - cameraY) > halfHeight) continue
        val t = sage[i] / slife[i]
        val size = ssize[i] * 2f * (0.5f + 0.5f * (1f - t))
        paints.blit(canvas, sprites.dot(scolor[i]), sx[i], sy[i], size, size, 1f - t)
    }
    for (i in 0 until RINGS) {
        if (rage[i] >= rlife[i]) continue
        val fade = 1f - rage[i] / rlife[i]
        paints.strokeColor(fade * sqrt(fade), rcolor[i])
        stroke.strokeWidth = 1.5f + 3f * fade
        canvas.drawCircle(rx[i], ry[i], rsize[i] * (1f - fade * fade), stroke)
    }
    for (i in 0 until TRAILS) {
        if (tage[i] >= tlife[i]) continue
        val t = tage[i] / tlife[i]
        paints.blitRotated(
            canvas, sprites.streak(tcolor[i]), tx[i], ty[i], 10f, tlength[i] * (1f - 0.5f * t),
            (tangle[i] + HALF_PI) * RAD_TO_DEG, 16f, 64f, 0.7f * (1f - t),
        )
    }
    if (player != null && player.segments.isNotEmpty()) drawAbilities(canvas, player)
    paints.normal()
}

/** The effects that follow the player: the ring of an evolution, the sparks of a stun, the jellyfish's swirl, a lunge. */
internal fun Fx.drawAbilities(canvas: Canvas, player: Organism) {
    val head = player.head
    val segments = player.segments
    if (evolveAge >= 0f && segments.isNotEmpty()) {
        // a bright ring that runs down the body
        val index = min((evolveAge / EVOLVE_SECONDS * (segments.size - 1)).toInt(), segments.size - 1)
        val segment = segments[index]
        val glow = segment.r * 5f
        paints.blit(canvas, sprites.aura(GOLD_TINT), segment.x, segment.y, glow, glow, 0.6f)
        paints.strokeColor(0.9f, 0xFFFFFF)
        paints.stroke.strokeWidth = 3f
        canvas.drawCircle(segment.x, segment.y, segment.r * 1.1f, paints.stroke)
    }
    if (stunAge >= 0f) {
        // yellow sparks turning around the player
        val fade = 1f - stunAge / STUN_SECONDS
        val distance = head.r * 2.2f
        val spark = sprites.dot(YELLOW_TINT)
        for (k in 0 until 6) {
            val angle = stunAge * 5f + k * TAU / 6f
            paints.blit(canvas, spark, head.x + cos(angle) * distance, head.y + sin(angle) * distance, 16f, 16f, fade)
        }
    }
    if (swirlAge >= 0f) {
        // swirl arcs that grow out of the bell
        val f = swirlAge / SWIRL_SECONDS
        val radius = head.r * (1.5f + 2.5f * f)
        arcOval.set(head.x - radius, head.y - radius, head.x + radius, head.y + radius)
        paints.strokeColor(0.7f * (1f - f), LIT_TINT)
        paints.stroke.strokeWidth = 4f
        canvas.save()
        canvas.rotate(swirlAge * 400f, head.x, head.y)
        for (k in 0 until 3) canvas.drawArc(arcOval, k * 120f, 70f, false, paints.stroke)
        canvas.restore()
    }
    if (lungeAge >= 0f) {
        // a line ahead of the Predator, to where it lunges
        val fade = 1f - lungeAge / LUNGE_SECONDS
        val reach = head.r * 9f
        paints.blitRotated(
            canvas, sprites.streak(0xFFFFFF), head.x + cos(player.angle) * reach, head.y + sin(player.angle) * reach,
            14f, 1f + reach * 2f * fade, (player.angle + HALF_PI) * RAD_TO_DEG, 16f, 64f, 0.8f * fade,
        )
    }
}

/** The streaks of a level change, across the screen in design pixels. */
internal fun Fx.drawStreaks(canvas: Canvas) {
    paints.alphaScale = 1f
    paints.additive()
    val streak = sprites.streak(0xFFFFFF)
    for (i in 0 until TRAVEL) {
        if (vage[i] >= vlife[i]) continue
        val t = vage[i] / vlife[i]
        paints.blit(canvas, streak, vx[i], vy[i], 30f, vlength[i] * 1.7f, (1f - t * t) * 0.34f)
    }
    paints.normal()
}

/** The washes over everything: a flash, and the white bloom of a finished campaign. */
internal fun Fx.drawOverlays(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float) {
    paints.alphaScale = 1f
    if (flashLife > 0f && flashAge < flashLife) {
        val t = flashAge / flashLife
        val alpha = if (t < 0.25f) t * 4f else (1f - t) / 0.75f
        paints.fillRect(canvas, withAlpha(alpha, blend(flashFrom, flashTo, t)), x0, y0, x1, y1)
    }
    if (bloomAge >= 0f) {
        paints.fillRect(canvas, withAlpha(min(1f, bloomAge / 4f), 0xFFFFFF), x0, y0, x1, y1)
    }
}
