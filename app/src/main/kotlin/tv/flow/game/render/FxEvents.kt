package tv.flow.game.render

import android.graphics.Canvas
import android.graphics.RectF
import tv.flow.game.sim.CreatureKind
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.Organism
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val BUBBLE_TINT = 0xD8F0F0
private const val RED_TINT = 0xFF4C44
private const val YELLOW_TINT = 0xFFE24A
private const val BLUE_FLASH = 0x0B3350
private const val DARK_FLASH = 0x02060A
private val swirlOval = RectF()

/** Feeds one gameplay event to the effects; call before `draw` for the same step. */
internal fun Fx.onEvent(event: GameEvent) {
    when (event) {
        is GameEvent.GameStart -> {
            reset()
            ring(event.x, event.y, 0.8f, 160f, WHITE)
        }
        is GameEvent.Eat -> {
            burst(event.x, event.y, 6, 170f, 9f, 0xFFFFFF, 0.5f)
            ring(event.x, event.y, 0.4f, 70f, 0xFFFFFF)
        }
        is GameEvent.Evolve -> evolveAge = 0f
        is GameEvent.Grow -> ring(event.x, event.y, 0.6f, 90f, WHITE)
        is GameEvent.CircleTaken -> {
            burst(event.x, event.y, 4, 200f, 10f, 0xFFFFFF, 0.4f)
            ring(event.x, event.y, 0.5f, 80f, LIT_TINT)
        }
        is GameEvent.CircleLost -> {
            flash(BLUE_FLASH, BLUE_FLASH, 0.45f)
            shake()
        }
        is GameEvent.CreatureDeath -> {
            val size = if (event.big) 2f else 1f
            burst(event.x, event.y, (14 * size).toInt(), 200f * size, 10f, 0xFFFFFF, 0.9f)
            ring(event.x, event.y, 0.8f, 150f * size, 0xFFFFFF)
        }
        is GameEvent.PlayerDefeated -> {
            shake()
            flash(BLUE_FLASH, DARK_FLASH, 1.5f)
        }
        is GameEvent.Dive -> travel(true)
        is GameEvent.Rise -> travel(false)
        is GameEvent.Ability -> startAbility(event.kind, event.x, event.y)
        is GameEvent.Angry -> ring(event.x, event.y, 0.8f, 220f, RED_TINT)
        is GameEvent.Stunned -> stunAge = 0f
        is GameEvent.CampaignComplete -> bloomAge = 0f
        is GameEvent.Hatch -> {
            val tint = kindTint(event.kind)
            burst(event.x, event.y, 14, 200f, 10f, tint, 0.8f)
            ring(event.x, event.y, 0.7f, 170f, tint)
        }
    }
}

/** By creature: bubbles, swirl arcs, red streaks, a cloak shimmer, a line to the lunge target. */
private fun Fx.startAbility(kind: CreatureKind, x: Float, y: Float) {
    when (kind) {
        CreatureKind.JELLYFISH -> swirlAge = 0f
        CreatureKind.MANTA -> streakRun = 1f
        CreatureKind.ELECTRIC_EEL -> {
            ring(x, y, 0.5f, 110f, 0xFFFFFF)
            burst(x, y, 10, 160f, 7f, SPOT_TINT, 0.6f)
        }
        CreatureKind.PREDATOR -> lungeAge = 0f
        else -> bubbleRun = 0.8f
    }
}

/** Runs the effects forward by `dt` seconds; bubbles and streaks leave the player's tail. */
internal fun Fx.update(dt: Float, player: Organism?) {
    if (dt <= 0f) return
    clock += dt
    if (shakeLeft > 0f) shakeLeft = max(0f, shakeLeft - dt)
    if (flashAge < flashLife) flashAge += dt
    if (bloomAge >= 0f) bloomAge += dt
    if (evolveAge >= 0f) {
        evolveAge += dt
        if (evolveAge > EVOLVE_SECONDS) evolveAge = -1f
    }
    if (stunAge >= 0f) {
        stunAge += dt
        if (stunAge > STUN_SECONDS) stunAge = -1f
    }
    if (swirlAge >= 0f) {
        swirlAge += dt
        if (swirlAge > SWIRL_SECONDS) swirlAge = -1f
    }
    if (lungeAge >= 0f) {
        lungeAge += dt
        if (lungeAge > LUNGE_SECONDS) lungeAge = -1f
    }
    for (i in 0 until SPARKS) {
        if (sage[i] >= slife[i]) continue
        sage[i] += dt
        sx[i] += svx[i] * dt
        sy[i] += svy[i] * dt
        val drag = max(0f, 1f - 2.2f * dt)
        svx[i] *= drag
        svy[i] *= drag
    }
    for (i in 0 until BUBBLES) {
        if (bage[i] >= blife[i]) continue
        bage[i] += dt
        bx[i] += bvx[i] * dt
        by[i] += bvy[i] * dt
    }
    for (i in 0 until RINGS) {
        if (rage[i] < rlife[i]) rage[i] += dt
    }
    for (i in 0 until TRAILS) {
        if (tage[i] >= tlife[i]) continue
        tage[i] += dt
        tx[i] += tvx[i] * dt
        ty[i] += tvy[i] * dt
    }
    for (i in 0 until TRAVEL) {
        if (vage[i] >= vlife[i]) continue
        vage[i] += dt
        vy[i] += vspeed[i] * dt
        if (vspeed[i] > 0f && vy[i] > TRAVEL_BOTTOM) vy[i] -= TRAVEL_SPAN
        else if (vspeed[i] < 0f && vy[i] < TRAVEL_TOP) vy[i] += TRAVEL_SPAN
    }
    val segments = player?.segments
    if (player != null && segments != null && segments.isNotEmpty()) {
        val tail = segments[segments.size - 1]
        val backX = -cos(player.angle)
        val backY = -sin(player.angle)
        val normalX = -backY
        val normalY = backX
        if (bubbleRun > 0f) {
            bubbleRun = max(0f, bubbleRun - dt)
            bubbleCarry += 45f * dt
            while (bubbleCarry >= 1f) {
                bubbleCarry -= 1f
                val side = (next() - 0.5f) * 50f
                bubble(
                    tail.x + normalX * side, tail.y + normalY * side,
                    backX * (80f + 80f * next()) + normalX * side * 2f, backY * (80f + 80f * next()) - 40f - 40f * next(),
                    1f + 0.8f * next(), 3f + 4f * next(),
                )
            }
        } else {
            bubbleCarry = 0f
        }
        if (streakRun > 0f) {
            streakRun = max(0f, streakRun - dt)
            trailCarry += 30f * dt
            while (trailCarry >= 1f) {
                trailCarry -= 1f
                val side = (next() - 0.5f) * 40f
                val speed = 300f + 200f * next()
                trail(tail.x + normalX * side, tail.y + normalY * side, backX * speed, backY * speed, 0.35f + 0.2f * next(), 50f + 60f * next(), player.angle, RED_TINT)
            }
        } else {
            trailCarry = 0f
        }
    }
}

/** Horizontal offset of the shake of a bite, in design pixels. */
internal fun Fx.shakeX(): Float = if (shakeLeft > 0f) sin(clock * 190f) * 6f * (shakeLeft / SHAKE_SECONDS) else 0f

/** Vertical offset of the shake of a bite, in design pixels. */
internal fun Fx.shakeY(): Float = if (shakeLeft > 0f) cos(clock * 150f) * 6f * (shakeLeft / SHAKE_SECONDS) else 0f
