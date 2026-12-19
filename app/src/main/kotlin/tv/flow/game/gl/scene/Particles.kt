package tv.flow.game.gl.scene

import tv.flow.game.gl.Gl
import tv.flow.game.sim.Organism
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val SPARKS = 256
private const val RINGS = 64
private const val BUBBLES = 128
private const val TRAILS = 64
internal const val TRAVEL = 96

/** The particles of the player's plane: sparks, rings, bubbles and trails in one pool. */
internal const val WORLD = SPARKS + RINGS + BUBBLES + TRAILS

/** Lengths of the effects that follow the player, in seconds; negative ages mean off. */
private const val EVOLVE_SECONDS = 0.6f
private const val STUN_SECONDS = 1.2f
private const val SWIRL_SECONDS = 1.5f
private const val LUNGE_SECONDS = 0.6f

/** The band of the screen, in design pixels, that the streaks of a level change cross and wrap in. */
private const val TRAVEL_TOP = -500f
private const val TRAVEL_BOTTOM = 1580f
private const val TRAVEL_SPAN = TRAVEL_BOTTOM - TRAVEL_TOP

/** Kinds of a particle of the pool. */
internal const val SPARK = 0
internal const val RING = 1
internal const val BUBBLE = 2
internal const val TRAIL = 3

/**
 * The effects: sparks, bubbles, rings and streaks in fixed pools that are reused, in world
 * units of the player's plane; the streaks of a level change across the screen, in design
 * pixels. `ParticleEvents` feeds the events, `ParticleDraw` draws.
 */
internal class Particles {
    val kind = IntArray(WORLD)
    val x = FloatArray(WORLD)
    val y = FloatArray(WORLD)
    val vx = FloatArray(WORLD)
    val vy = FloatArray(WORLD)
    val age = FloatArray(WORLD) { 1f }
    val life = FloatArray(WORLD)
    val size = FloatArray(WORLD)
    val angle = FloatArray(WORLD)
    val colour = IntArray(WORLD)
    private var cursor = 0

    // the streaks of a level change, in design pixels
    val travelX = FloatArray(TRAVEL)
    val travelY = FloatArray(TRAVEL)
    val travelSpeed = FloatArray(TRAVEL)
    val travelLength = FloatArray(TRAVEL)
    val travelAge = FloatArray(TRAVEL) { 1f }
    val travelLife = FloatArray(TRAVEL)
    private var travelNext = 0

    var bubbleCarry = 0f
    var trailCarry = 0f
    private var seed = 0x2545F491

    // timers of the effects that follow the player; negative when off
    var bubbleRun = 0f
    var streakRun = 0f
    var evolveAge = -1f
    var stunAge = -1f
    var swirlAge = -1f
    var lungeAge = -1f

    val dots = QuadPass(SceneGlsl.QUAD_VERTEX, ParticleGlsl.FRAGMENT, WORLD + 32, usesTime = false)
    val lines = QuadPass(StrokeGlsl.VERTEX, StrokeGlsl.FRAGMENT, WORLD + TRAVEL + 64)

    // uniform locations of the two passes
    var dotsColour = 0
    var lineColour = 0
    var linePick = 0

    /** 0..1 from a fixed sequence: the same events give the same effects. */
    fun next(): Float {
        seed = seed * 1664525 + 1013904223
        return (seed ushr 8) * (1f / 16777216f)
    }

    private fun spawn(sort: Int, px: Float, py: Float, sx: Float, sy: Float, forLife: Float, howBig: Float, tint: Int): Int {
        val i = cursor
        cursor = (i + 1) % WORLD
        kind[i] = sort
        x[i] = px
        y[i] = py
        vx[i] = sx
        vy[i] = sy
        age[i] = 0f
        life[i] = forLife
        size[i] = howBig
        colour[i] = tint
        return i
    }

    fun spark(px: Float, py: Float, sx: Float, sy: Float, forLife: Float, howBig: Float, tint: Int) {
        spawn(SPARK, px, py, sx, sy, forLife, howBig, tint)
    }

    /** `count` sparks thrown out from (px, py). */
    fun burst(px: Float, py: Float, count: Int, speed: Float, howBig: Float, tint: Int, forLife: Float) {
        for (k in 0 until count) {
            val angle = next() * 6.2831855f
            val v = speed * (0.4f + next())
            spark(px, py, cos(angle) * v, sin(angle) * v, forLife * (0.7f + 0.6f * next()), howBig * (0.7f + 0.6f * next()), tint)
        }
    }

    fun ring(px: Float, py: Float, forLife: Float, howBig: Float, tint: Int) {
        spawn(RING, px, py, 0f, 0f, forLife, howBig, tint)
    }

    fun bubble(px: Float, py: Float, sx: Float, sy: Float, forLife: Float, howBig: Float) {
        spawn(BUBBLE, px, py, sx, sy, forLife, howBig, 5)
    }

    fun trail(px: Float, py: Float, sx: Float, sy: Float, forLife: Float, length: Float, heading: Float, tint: Int) {
        val i = spawn(TRAIL, px, py, sx, sy, forLife, length, tint)
        angle[i] = heading
    }

    /** About twenty thin, short streaks near the screen edges cross it in the travel direction. */
    fun travel(down: Boolean) {
        for (k in 0 until 20) {
            val i = travelNext
            travelNext = (i + 1) % TRAVEL
            // half start beside the left or the right edge, the others in a band near the top or the bottom
            if (next() < 0.5f) {
                travelX[i] = if (next() < 0.5f) -60f + next() * 330f else 1650f + next() * 330f
                travelY[i] = TRAVEL_TOP + next() * TRAVEL_SPAN
            } else {
                travelX[i] = -100f + next() * 2120f
                travelY[i] = if (next() < 0.5f) -460f + next() * 700f else 880f + next() * 660f
            }
            travelSpeed[i] = (900f + 1500f * next()) * (if (down) 1f else -1f)
            travelLength[i] = 60f + 90f * next()
            travelAge[i] = 0f
            travelLife[i] = if (down) 1.2f else 0.5f
        }
    }

    /** Forgets every particle and effect, for a new game. */
    fun reset() {
        for (i in 0 until WORLD) age[i] = life[i]
        for (i in 0 until TRAVEL) travelAge[i] = travelLife[i]
        bubbleRun = 0f
        streakRun = 0f
        evolveAge = -1f
        stunAge = -1f
        swirlAge = -1f
        lungeAge = -1f
    }

    /** Runs the effects forward by `dt` seconds; bubbles and streaks leave the player's tail. */
    fun update(dt: Float, player: Organism?) {
        if (dt <= 0f) return
        evolveAge = tick(evolveAge, dt, EVOLVE_SECONDS)
        stunAge = tick(stunAge, dt, STUN_SECONDS)
        swirlAge = tick(swirlAge, dt, SWIRL_SECONDS)
        lungeAge = tick(lungeAge, dt, LUNGE_SECONDS)
        for (i in 0 until WORLD) {
            if (age[i] >= life[i]) continue
            age[i] += dt
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            if (kind[i] == SPARK) {
                val drag = max(0f, 1f - 2.2f * dt)
                vx[i] *= drag
                vy[i] *= drag
            }
        }
        for (i in 0 until TRAVEL) {
            if (travelAge[i] >= travelLife[i]) continue
            travelAge[i] += dt
            travelY[i] += travelSpeed[i] * dt
            if (travelSpeed[i] > 0f && travelY[i] > TRAVEL_BOTTOM) travelY[i] -= TRAVEL_SPAN
            else if (travelSpeed[i] < 0f && travelY[i] < TRAVEL_TOP) travelY[i] += TRAVEL_SPAN
        }
        val segments = player?.segments
        if (player == null || segments == null || segments.isEmpty()) return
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
                    backX * (80f + 80f * next()) + normalX * side * 2f,
                    backY * (80f + 80f * next()) - 40f - 40f * next(),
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
                trail(
                    tail.x + normalX * side, tail.y + normalY * side, backX * speed, backY * speed,
                    0.35f + 0.2f * next(), 50f + 60f * next(), player.angle, 1,
                )
            }
        } else {
            trailCarry = 0f
        }
    }

    /** Advances a timer; it turns off once its length is over. */
    private fun tick(value: Float, dt: Float, length: Float): Float =
        if (value < 0f) value else if (value + dt > length) -1f else value + dt

    fun release(gl: Gl) {
        dots.release(gl)
        lines.release(gl)
    }
}
