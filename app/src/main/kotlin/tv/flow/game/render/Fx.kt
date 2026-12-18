package tv.flow.game.render

import kotlin.math.cos
import kotlin.math.sin

internal const val SPARKS = 256
internal const val RINGS = 64
internal const val BUBBLES = 128
internal const val TRAILS = 64
internal const val TRAVEL = 96

/** The band of the screen, in design pixels, that the streaks of a level change cross and wrap in. */
internal const val TRAVEL_TOP = -500f
internal const val TRAVEL_BOTTOM = 1580f
internal const val TRAVEL_SPAN = TRAVEL_BOTTOM - TRAVEL_TOP

/** Lengths of the effects that follow the player, in seconds. */
internal const val EVOLVE_SECONDS = 0.6f
internal const val STUN_SECONDS = 1.2f
internal const val SWIRL_SECONDS = 1.5f
internal const val LUNGE_SECONDS = 0.6f
internal const val SHAKE_SECONDS = 0.25f

/**
 * The particles and screen effects. Everything lives in fixed pools that are reused: particles
 * in world units of the player's plane, the streaks of a level change across the screen.
 * Running, drawing and the events that start an effect are in FxEvents.kt.
 */
internal class Fx(val sprites: Sprites, val paints: Paints) {
    // sparks: additive dots that fly out and slow down
    val sx = FloatArray(SPARKS)
    val sy = FloatArray(SPARKS)
    val svx = FloatArray(SPARKS)
    val svy = FloatArray(SPARKS)
    val sage = FloatArray(SPARKS) { 1f }
    val slife = FloatArray(SPARKS)
    val ssize = FloatArray(SPARKS)
    val scolor = IntArray(SPARKS)
    var snext = 0

    // rings: expanding outlines that fade
    val rx = FloatArray(RINGS)
    val ry = FloatArray(RINGS)
    val rage = FloatArray(RINGS) { 1f }
    val rlife = FloatArray(RINGS)
    val rsize = FloatArray(RINGS)
    val rcolor = IntArray(RINGS)
    var rnext = 0

    // bubbles: thin outlined circles that rise
    val bx = FloatArray(BUBBLES)
    val by = FloatArray(BUBBLES)
    val bvx = FloatArray(BUBBLES)
    val bvy = FloatArray(BUBBLES)
    val bage = FloatArray(BUBBLES) { 1f }
    val blife = FloatArray(BUBBLES)
    val bsize = FloatArray(BUBBLES)
    var bnext = 0

    // trails: short streaks along the heading (the manta's rush)
    val tx = FloatArray(TRAILS)
    val ty = FloatArray(TRAILS)
    val tvx = FloatArray(TRAILS)
    val tvy = FloatArray(TRAILS)
    val tage = FloatArray(TRAILS) { 1f }
    val tlife = FloatArray(TRAILS)
    val tlength = FloatArray(TRAILS)
    val tangle = FloatArray(TRAILS)
    val tcolor = IntArray(TRAILS)
    var tnext = 0

    // travel: the streaks of a level change, in design pixels
    val vx = FloatArray(TRAVEL)
    val vy = FloatArray(TRAVEL)
    val vspeed = FloatArray(TRAVEL)
    val vlength = FloatArray(TRAVEL)
    val vage = FloatArray(TRAVEL) { 1f }
    val vlife = FloatArray(TRAVEL)
    var vnext = 0

    /** Seconds since the first frame; it stands still while the world does. */
    var clock = 0f
    var shakeLeft = 0f
    var bubbleCarry = 0f
    var trailCarry = 0f
    var seed = 0x2545F491

    // Timers of the effects that follow the player; negative when off.
    var bubbleRun = 0f
    var streakRun = 0f
    var evolveAge = -1f
    var stunAge = -1f
    var swirlAge = -1f
    var lungeAge = -1f
    var bloomAge = -1f
    var flashFrom = 0
    var flashTo = 0
    var flashLife = 0f
    var flashAge = 0f

    /** 0..1 from a fixed sequence: the same events give the same effects. */
    fun next(): Float {
        seed = seed * 1664525 + 1013904223
        return (seed ushr 8) * (1f / 16777216f)
    }

    fun spark(x: Float, y: Float, vx: Float, vy: Float, life: Float, size: Float, color: Int) {
        val i = snext
        snext = (i + 1) % SPARKS
        sx[i] = x
        sy[i] = y
        svx[i] = vx
        svy[i] = vy
        sage[i] = 0f
        slife[i] = life
        ssize[i] = size
        scolor[i] = color
    }

    /** `count` sparks thrown out from (x, y). */
    fun burst(x: Float, y: Float, count: Int, speed: Float, size: Float, color: Int, life: Float) {
        for (k in 0 until count) {
            val angle = next() * TAU
            val v = speed * (0.4f + next())
            spark(x, y, cos(angle) * v, sin(angle) * v, life * (0.7f + 0.6f * next()), size * (0.7f + 0.6f * next()), color)
        }
    }

    fun ring(x: Float, y: Float, life: Float, size: Float, color: Int) {
        val i = rnext
        rnext = (i + 1) % RINGS
        rx[i] = x
        ry[i] = y
        rage[i] = 0f
        rlife[i] = life
        rsize[i] = size
        rcolor[i] = color
    }

    fun bubble(x: Float, y: Float, vx: Float, vy: Float, life: Float, size: Float) {
        val i = bnext
        bnext = (i + 1) % BUBBLES
        bx[i] = x
        by[i] = y
        bvx[i] = vx
        bvy[i] = vy
        bage[i] = 0f
        blife[i] = life
        bsize[i] = size
    }

    fun trail(x: Float, y: Float, vx: Float, vy: Float, life: Float, length: Float, angle: Float, color: Int) {
        val i = tnext
        tnext = (i + 1) % TRAILS
        tx[i] = x
        ty[i] = y
        tvx[i] = vx
        tvy[i] = vy
        tage[i] = 0f
        tlife[i] = life
        tlength[i] = length
        tangle[i] = angle
        tcolor[i] = color
    }

    /** About twenty thin, short streaks near the screen edges cross it in the travel direction: 1.2 s down, 0.5 s up. */
    fun travel(down: Boolean) {
        for (k in 0 until 20) {
            val i = vnext
            vnext = (i + 1) % TRAVEL
            // half of them start beside the left or the right edge, the others in a band near the top or the bottom
            if (next() < 0.5f) {
                vx[i] = if (next() < 0.5f) -60f + next() * 330f else 1650f + next() * 330f
                vy[i] = TRAVEL_TOP + next() * TRAVEL_SPAN
            } else {
                vx[i] = -100f + next() * 2120f
                vy[i] = if (next() < 0.5f) -460f + next() * 700f else 880f + next() * 660f
            }
            vspeed[i] = (900f + 1500f * next()) * (if (down) 1f else -1f)
            vlength[i] = 60f + 90f * next()
            vage[i] = 0f
            vlife[i] = if (down) 1.2f else 0.5f
        }
    }

    fun shake() {
        shakeLeft = SHAKE_SECONDS
    }

    /** A coloured wash over the screen that blends from `from` to `to` and fades in `life` seconds. */
    fun flash(from: Int, to: Int, life: Float) {
        flashFrom = from
        flashTo = to
        flashLife = life
        flashAge = 0f
    }

    /** Forgets every particle and effect, for a new game. */
    fun reset() {
        for (i in 0 until SPARKS) sage[i] = slife[i]
        for (i in 0 until RINGS) rage[i] = rlife[i]
        for (i in 0 until BUBBLES) bage[i] = blife[i]
        for (i in 0 until TRAILS) tage[i] = tlife[i]
        for (i in 0 until TRAVEL) vage[i] = vlife[i]
        shakeLeft = 0f
        bubbleRun = 0f
        streakRun = 0f
        evolveAge = -1f
        stunAge = -1f
        swirlAge = -1f
        lungeAge = -1f
        bloomAge = -1f
        flashLife = 0f
        flashAge = 0f
    }
}
