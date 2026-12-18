package tv.flow.game.render

import android.graphics.Canvas
import android.graphics.Path
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import tv.flow.game.sim.Food
import tv.flow.game.sim.FoodType

private const val FOOD_WHITE = 0xFFFFFF
private const val RED_TINT = 0xFF4C44
private const val BLUE_TINT = 0x3FA9F5
private const val BALL_TINT = 0xFFF0C0

/** The food of every kind, drawn in the world units of its plane. */
internal class FoodRenderer(private val sprites: Sprites, private val paints: Paints) {
    private val path = Path()

    /** Every food of a plane that lies on screen, in world units. */
    fun drawFood(
        canvas: Canvas, food: List<Food>, time: Float,
        cameraX: Float, cameraY: Float, halfWidth: Float, halfHeight: Float,
    ) {
        for (i in food.indices) {
            val f = food[i]
            if (abs(f.x - cameraX) > halfWidth || abs(f.y - cameraY) > halfHeight) continue
            when (f.type) {
                FoodType.BASIC -> basic(canvas, f.x, f.y, f.r, f.dots, time)
                FoodType.EVOLUTION -> evolution(canvas, f.x, f.y, f.r, time)
                FoodType.FLOWER -> flower(canvas, f.x, f.y, f.r, time)
                FoodType.RED -> travel(canvas, f.x, f.y, f.r, time, 1f, RED_TINT)
                FoodType.BLUE -> travel(canvas, f.x, f.y, f.r, time, -1f, BLUE_TINT)
                FoodType.BALL -> ball(canvas, f.x, f.y, f.r, time)
                FoodType.CREDIT -> credit(canvas, f.x, f.y, f.r)
            }
        }
    }

    /** A white cell with its dots as bumps on the rim and a faint glow. */
    private fun basic(canvas: Canvas, x: Float, y: Float, r: Float, dots: Int, time: Float) {
        val count = min(max(dots, 1), 5)
        val bump = sprites.dot(FOOD_WHITE)
        paints.additive()
        val glow = r * 5f
        paints.blit(canvas, sprites.aura(FOOD_WHITE), x, y, glow, glow, 0.2f)
        paints.normal()
        for (k in 0 until count) {
            val angle = k * TAU / count + time * 0.2f
            paints.blit(canvas, bump, x + cos(angle) * r * 0.85f, y + sin(angle) * r * 0.85f, r * 0.9f, r * 0.9f, 0.95f)
        }
        paints.blit(canvas, sprites.circle(FOOD_WHITE), x, y, r * 2.4f, r * 2.4f, 1f)
    }

    /** A gold triangle, outlined, turning slowly. */
    private fun evolution(canvas: Canvas, x: Float, y: Float, r: Float, time: Float) {
        paints.additive()
        val glow = r * 5f
        paints.blit(canvas, sprites.aura(GOLD_TINT), x, y, glow, glow, 0.35f)
        paints.normal()
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(time * 0.6f * RAD_TO_DEG)
        path.reset()
        for (k in 0 until 3) {
            val angle = k * TAU / 3f - HALF_PI
            val vx = cos(angle) * r * 1.2f
            val vy = sin(angle) * r * 1.2f
            if (k == 0) path.moveTo(vx, vy) else path.lineTo(vx, vy)
        }
        path.close()
        paints.fillColor(0.9f, GOLD_TINT)
        canvas.drawPath(path, paints.fill)
        paints.strokeColor(0.9f, 0xFFF2C0)
        paints.stroke.strokeWidth = max(1f, r * 0.1f)
        canvas.drawPath(path, paints.stroke)
        canvas.restore()
        if (paints.softOnly) {
            // a plane below draws soft sprites only: a soft gold triangle stands in for the outlined one
            paints.blitRotated(
                canvas, sprites.fin(GOLD_TINT), x, y, r * 2.6f, r * 2.0f, time * 0.6f * RAD_TO_DEG, 5.1f, 32f, 0.85f,
            )
        }
    }

    /** A white puff-ball: ten petal bumps around a disc. */
    private fun flower(canvas: Canvas, x: Float, y: Float, r: Float, time: Float) {
        val bump = sprites.dot(FOOD_WHITE)
        for (k in 0 until 10) {
            val angle = k * TAU / 10f + time * 0.15f
            paints.blit(canvas, bump, x + cos(angle) * r * 0.78f, y + sin(angle) * r * 0.78f, r * 1.05f, r * 1.05f, 0.95f)
        }
        paints.blit(canvas, sprites.circle(FOOD_WHITE), x, y, r * 2.1f, r * 2.1f, 1f)
        paints.blit(canvas, sprites.dot(0xFFE9A8), x, y, r * 0.7f, r * 0.7f, 0.8f)
    }

    /** A red or blue travel cell: a disc with a white core, a waving flagellum, three flashing chevrons. `down` is 1 or -1. */
    private fun travel(canvas: Canvas, x: Float, y: Float, r: Float, time: Float, down: Float, tint: Int) {
        paints.additive()
        // a strong glow: the travel cells are the way to navigate
        val glow = r * 6.5f
        paints.blit(canvas, sprites.aura(tint), x, y, glow, glow, 0.7f)
        paints.normal()
        path.reset()
        path.moveTo(x, y - down * r)
        for (k in 1..8) {
            val f = k / 8f
            path.lineTo(x + sin(f * 5f - time * 4f) * r * 0.35f * f, y - down * r * (1f + 2.2f * f))
        }
        paints.strokeColor(0.7f, FOOD_WHITE)
        paints.stroke.strokeWidth = max(1f, 0.06f * r)
        canvas.drawPath(path, paints.stroke)
        paints.blit(canvas, sprites.dot(tint), x, y, r * 2.7f, r * 2.7f, 1f)
        paints.blit(canvas, sprites.dot(FOOD_WHITE), x, y, r * 1.0f, r * 1.0f, 0.9f)
        // a flash that travels in the travel direction at 2 Hz
        val step = (time * 2f).toInt()
        for (k in 0 until 3) {
            val cy = y + (k - 1) * 0.5f * r * down
            path.reset()
            path.moveTo(x - 0.52f * r, cy - 0.3f * r * down)
            path.lineTo(x, cy + 0.3f * r * down)
            path.lineTo(x + 0.52f * r, cy - 0.3f * r * down)
            paints.strokeColor(if ((k + step) % 3 == 0) 1f else 0.35f, FOOD_WHITE)
            paints.stroke.strokeWidth = r * 0.2f
            canvas.drawPath(path, paints.stroke)
        }
    }

    /** The game-complete ball: a white-gold sphere with two rings turning around it and a bright core. */
    private fun ball(canvas: Canvas, x: Float, y: Float, r: Float, time: Float) {
        paints.additive()
        val glow = r * 5f
        paints.blit(canvas, sprites.aura(BALL_TINT), x, y, glow, glow, 0.5f)
        paints.normal()
        paints.blit(canvas, sprites.circle(BALL_TINT), x, y, r * 2.6f, r * 2.6f, 1f)
        paints.blit(canvas, sprites.dot(FOOD_WHITE), x, y, r * 2.1f, r * 2.1f, 0.95f)
        paints.strokeColor(0.8f, FOOD_WHITE)
        paints.stroke.strokeWidth = r * 0.06f
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(time * 0.8f * RAD_TO_DEG)
        canvas.scale(1f, 0.35f)
        canvas.drawCircle(0f, 0f, r * 1.3f, paints.stroke)
        canvas.restore()
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(-time * 0.6f * RAD_TO_DEG + 63f)
        canvas.scale(0.35f, 1f)
        paints.strokeColor(0.8f, BALL_TINT)
        canvas.drawCircle(0f, 0f, r * 1.3f, paints.stroke)
        canvas.restore()
    }

    /** A credit circle: a white ring with a glow. */
    private fun credit(canvas: Canvas, x: Float, y: Float, r: Float) {
        paints.additive()
        val glow = r * 5f
        paints.blit(canvas, sprites.aura(FOOD_WHITE), x, y, glow, glow, 0.2f)
        paints.normal()
        if (paints.softOnly) {
            // a plane below draws soft sprites only: a soft disc stands in for the ring
            paints.blit(canvas, sprites.dot(FOOD_WHITE), x, y, r * 2.1f, r * 2.1f, 0.7f)
        } else {
            paints.strokeColor(1f, FOOD_WHITE)
            paints.stroke.strokeWidth = max(1.5f, r * 0.12f)
            canvas.drawCircle(x, y, r, paints.stroke)
        }
    }
}
