package tv.flow.game.render

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Kinds of tinted sprites: the kind picks the size and the alpha profile. */
private const val KIND_CIRCLE = 0
private const val KIND_NUCLEUS = 1
private const val KIND_DOT = 2
private const val KIND_AURA = 3
private const val KIND_STREAK = 4
private const val KIND_WING = 5
private const val KIND_FIN = 6
private const val KIND_SOFT = 7

/** Edge length of each square kind; the streak is 32 × 128. */
private val KIND_SIZE = intArrayOf(96, 48, 48, 128, 32, 128, 64, 96)

private val VIGNETTE_COLORS = intArrayOf(Color.argb(0, 0, 0, 0), Color.argb(140, 0, 0, 0))
private val VIGNETTE_STOPS = floatArrayOf(0.5f, 1f)

private fun smooth(u: Float): Float {
    val c = if (u < 0f) 0f else if (u > 1f) 1f else u
    return c * c * (3f - 2f * c)
}

/** Alpha of the pixel (x, y) of a sprite of the given kind and size, 0..1. */
private fun spriteAlpha(kind: Int, x: Int, y: Int, w: Int, h: Int): Float {
    val nx = ((x + 0.5f) / w) * 2f - 1f
    val ny = ((y + 0.5f) / h) * 2f - 1f
    val t = min(1f, hypot(nx, ny))
    return when (kind) {
        // a body circle: 0.76 in the core, a brighter rim at 0.82 of the radius so each segment stays visible
        KIND_CIRCLE -> {
            val u = (t - 0.82f) / 0.085f
            min(1f, 0.76f * (1f - smooth((t - 0.25f) / 0.7f)) + 0.45f * exp(-u * u))
        }
        KIND_SOFT ->
            if (t <= 0.6f) 0.25f + 0.30f * smooth(1f - t / 0.6f)
            else 0.25f * (1f - smooth((t - 0.6f) / 0.4f))
        KIND_NUCLEUS ->
            if (t <= 0.45f) 1f - 0.35f * smooth(t / 0.45f)
            else 0.65f * (1f - smooth((t - 0.45f) / 0.55f))
        KIND_DOT ->
            if (t <= 0.35f) 0.55f + 0.40f * smooth(1f - t / 0.35f)
            else 0.55f * (1f - smooth((t - 0.35f) / 0.65f))
        KIND_AURA -> (1f - t).pow(2.2f)
        KIND_STREAK -> smooth(1f - abs(nx)) * (1f - abs(ny) * abs(ny))
        KIND_WING -> {
            // a soft lobe along +x: `u` from root to tip, `v` across
            val u = (x + 0.5f) / w
            val v = abs(ny)
            val e = 2f * u - 1f
            val half = 0.47f * sqrt(max(0f, 1f - e * e))
            if (half < 0.004f) 0f
            else (0.55f - 0.22f * u) * smooth(min(1f, u / 0.14f)) * (1f - smooth(min(1f, v / half)))
        }
        else -> finAlpha(x + 0.5f, y + 0.5f)
    }
}

// Distance to the nearest point of a triangle edge, and which side of it the point lies on.
private var edgeDistance = 0f
private var edgeSide = 0f

private fun edge(x: Float, y: Float, x0: Float, y0: Float, x1: Float, y1: Float) {
    val ex = x1 - x0
    val ey = y1 - y0
    val wx = x - x0
    val wy = y - y0
    val t = max(0f, min(1f, (wx * ex + wy * ey) / (ex * ex + ey * ey)))
    edgeDistance = hypot(wx - ex * t, wy - ey * t)
    edgeSide = ex * wy - ey * wx
}

/** Alpha of the fin sprite: a triangle pointing along +x, its apex at (60, 32), its base at x = 6. */
private fun finAlpha(x: Float, y: Float): Float {
    edge(x, y, 60f, 32f, 6f, 8f)
    val d1 = edgeDistance
    val s1 = edgeSide
    edge(x, y, 6f, 8f, 6f, 56f)
    val d2 = edgeDistance
    val s2 = edgeSide
    edge(x, y, 6f, 56f, 60f, 32f)
    val inside = s1 <= 0f && s2 <= 0f && edgeSide <= 0f
    val d = min(d1, min(d2, edgeDistance))
    return 0.55f * smooth((if (inside) d else -d) / 3f + 0.5f)
}

private fun rgba(alpha: Int, color: Int): Int = (alpha shl 24) or (color and 0xFFFFFF)

/**
 * Every sprite of the game, generated as pixels: soft circles, nuclei, dots, auras, streaks,
 * wings and fins in any colour, the light shaft, and the vignette.
 */
internal class Sprites {
    private val scratch = IntArray(128 * 128)
    private val keys = IntArray(CAPACITY) { -1 }
    private val values = arrayOfNulls<Bitmap>(CAPACITY)
    private var count = 0

    /** A body circle: alpha 0.76 in the core with a brighter rim at 0.82 of the radius, so each segment stays visible. */
    fun circle(color: Int): Bitmap = get(KIND_CIRCLE, color)

    /** A faint soft circle: alpha 0.55 in the centre, 0.25 at 60 % of the radius. Plankton. */
    fun soft(color: Int): Bitmap = get(KIND_SOFT, color)

    /** A nucleus: nearly solid core, gone at the edge. */
    fun nucleus(color: Int): Bitmap = get(KIND_NUCLEUS, color)

    /** A disk with a bright centre that falls off quickly: food bumps, sparks, spots. */
    fun dot(color: Int): Bitmap = get(KIND_DOT, color)

    /** An additive glow that fades as (1 - r)^2.2. */
    fun aura(color: Int): Bitmap = get(KIND_AURA, color)

    /** A soft streak, 32 × 128, soft across and along. */
    fun streak(color: Int): Bitmap = get(KIND_STREAK, color)

    /** A soft lobe that points along +x. */
    fun wing(color: Int): Bitmap = get(KIND_WING, color)

    /** A small soft triangle that points along +x. */
    fun fin(color: Int): Bitmap = get(KIND_FIN, color)

    /** A light shaft: white, 64 × 256, bright at the top and gone at the bottom. */
    val shaft: Bitmap = buildShaft()

    /** Black vignette for [Paints.unitFill]: nothing in the middle, 0.55 at the edge. */
    val vignette = Paint().apply {
        shader = RadialGradient(0f, 0f, 1f, VIGNETTE_COLORS, VIGNETTE_STOPS, Shader.TileMode.CLAMP)
    }

    private fun get(kind: Int, color: Int): Bitmap {
        val key = ((color and 0xFFFFFF) shl 3) or kind
        var slot = (key xor (key ushr 7)) and MASK
        while (true) {
            val k = keys[slot]
            if (k == key) {
                val bitmap = values[slot]
                if (bitmap != null) return bitmap
                break
            }
            if (k < 0) break
            slot = (slot + 1) and MASK
        }
        val bitmap = make(kind, color)
        if (count < CAPACITY - 1) {
            keys[slot] = key
            values[slot] = bitmap
            count++
        }
        return bitmap
    }

    /** One tinted sprite of 32 × 128 (streaks) or [KIND_SIZE] square. */
    private fun make(kind: Int, color: Int): Bitmap {
        val w = if (kind == KIND_STREAK) 32 else KIND_SIZE[kind]
        val h = if (kind == KIND_STREAK) 128 else KIND_SIZE[kind]
        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)
        var i = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                scratch[i++] = red shl 16 or (green shl 8) or blue or
                    ((spriteAlpha(kind, x, y, w, h) * 255f + 0.5f).toInt() shl 24)
            }
        }
        return fromPixels(scratch, w, h)
    }

    private fun buildShaft(): Bitmap {
        val w = 64
        val h = 256
        val pixels = IntArray(w * h)
        var i = 0
        for (y in 0 until h) {
            val v = (y + 0.5f) / h
            for (x in 0 until w) {
                val u = abs((x + 0.5f) / w * 2f - 1f)
                val a = (0.30f + 0.70f * smooth(1f - u * u)) * (1f - v)
                pixels[i++] = rgba((a * 255f + 0.5f).toInt(), 0xFFFFFF)
            }
        }
        return fromPixels(pixels, w, h)
    }

    private fun fromPixels(pixels: IntArray, w: Int, h: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        bitmap.density = Bitmap.DENSITY_NONE
        return bitmap
    }

    /** Releases every bitmap; the sprites cannot be used afterwards. */
    fun release() {
        for (i in 0 until CAPACITY) {
            values[i]?.recycle()
            values[i] = null
        }
        shaft.recycle()
    }

    private companion object {
        /** Slots of the colour table; a colour beyond them is drawn uncached. */
        const val CAPACITY = 512
        const val MASK = CAPACITY - 1
    }
}
