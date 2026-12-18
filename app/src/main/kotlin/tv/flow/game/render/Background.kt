package tv.flow.game.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import tv.flow.game.sim.Campaigns
import tv.flow.game.sim.Plane
import kotlin.math.abs
import kotlin.math.sin

private const val DEG = 0.017453293f
private const val RAD_TO_DEG = 57.29578f
private const val TAU = 6.2831855f

/** Dots of each plankton layer, back to front. */
private val LAYER_COUNT = intArrayOf(40, 28, 16, 10)

/** Smallest and largest dot diameter of each layer, in design pixels. */
private val LAYER_SIZE_MIN = floatArrayOf(4f, 8f, 26f, 60f)
private val LAYER_SIZE_MAX = floatArrayOf(10f, 22f, 70f, 140f)

/** Alpha and parallax of each layer. */
private val LAYER_ALPHA = floatArrayOf(0.10f, 0.16f, 0.07f, 0.05f)
private val LAYER_PARALLAX = floatArrayOf(0.15f, 0.35f, 0.70f, 1.30f)

/** The layers behind the world are 0 and 1; [FRONT_LAYERS] holds the two in front of it. */
private val FRONT_LAYERS = intArrayOf(2, 3)

/** White-blue plankton. */
private const val PLANKTON_TINT = 0xD8F0F0

/** Pale cyan that the top of the water is lifted towards, and the colour of the bright band at the top. */
private const val PALE_WATER = 0xC8ECFF
private const val BAND_TINT = 0xD6F4FF

/** The strength of the light shafts on the first level of a campaign. */
private const val FULL_STRENGTH = 0.6f

/** A fraction 0..1 from a fixed hash of two integers: the same pair always gives the same value. */
internal fun hash(i: Int, k: Int): Float {
    var h = (i + 1) * 374761393 + (k + 1) * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h ushr 1) * (1f / 2147483648f)
}

/** An ARGB colour made opaque. */
internal fun opaque(color: Int): Int = color or (0xFF shl 24)

/** An ARGB colour darkened to the fraction `fraction`, opaque. */
internal fun darkened(color: Int, fraction: Float): Int = Color.argb(
    255,
    (Color.red(color) * fraction).toInt(),
    (Color.green(color) * fraction).toInt(),
    (Color.blue(color) * fraction).toInt(),
)

/** Two opaque colours blended by `t`. */
internal fun blend(a: Int, b: Int, t: Float): Int = Color.argb(
    255,
    (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
    (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
    (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
)

private fun wrap(value: Float, low: Float, span: Float): Float {
    var r = (value - low) % span
    if (r < 0f) r += span
    return r + low
}

/** The water, the light shafts, the plankton and the vignette. */
internal class Background(private val sprites: Sprites, private val paints: Paints) {
    private val water = Paint()
    private val menuWater = LinearGradient(
        0f, -1f, 0f, 1f,
        blend(opaque(Campaigns.menuWater), PALE_WATER, 0.22f),
        blend(darkened(Campaigns.menuWater, 0.75f), opaque(Campaigns.menuWater), 0.10f),
        Shader.TileMode.CLAMP,
    )

    /** The soft bright band at the very top of the screen, for the levels that have light shafts. */
    private val band = Paint().apply {
        shader = LinearGradient(0f, -1f, 0f, -0.5f, opaque(BAND_TINT), withAlpha(0f, BAND_TINT), Shader.TileMode.CLAMP)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }

    // The water gradient of each plane near the camera, kept by identity.
    private val cachedPlanes = arrayOfNulls<Plane>(CACHE_SIZE)
    private val cachedGradients = arrayOfNulls<LinearGradient>(CACHE_SIZE)
    private var cacheNext = 0

    /** 0 = every plankton layer; 1 = no front layer and half of the middle one. */
    var quality: Int = 0

    private fun gradient(plane: Plane): LinearGradient {
        for (i in 0 until CACHE_SIZE) {
            if (cachedPlanes[i] === plane) {
                val found = cachedGradients[i]
                if (found != null) return found
            }
        }
        val top = opaque(plane.waterTop)
        // richer water with a lighter top: the top is lifted towards pale cyan, the bottom pulled a little towards it
        val made = LinearGradient(
            0f, -1f, 0f, 1f, blend(top, PALE_WATER, 0.22f), blend(opaque(plane.waterBottom), top, 0.10f), Shader.TileMode.CLAMP,
        )
        cachedPlanes[cacheNext] = plane
        cachedGradients[cacheNext] = made
        cacheNext = (cacheNext + 1) % CACHE_SIZE
        return made
    }

    /**
     * The water: a cross-fade of the colours of the planes near the camera, the nearest one
     * dominant. Each plane's gradient is laid over the deeper ones by its share of the weight.
     */
    fun drawWater(
        canvas: Canvas, planes: List<Plane>, cameraDepth: Float,
        x0: Float, y0: Float, x1: Float, y1: Float,
    ) {
        var sum = 0f
        var first = true
        for (i in planes.indices) {
            val plane = planes[i]
            val d = plane.depth - cameraDepth
            if (d < NEAR || d > FAR) continue
            val weight = 1f - abs(d) / 1.6f
            if (weight <= 0f) continue
            sum += weight
            water.shader = gradient(plane)
            paints.unitFill(canvas, water, x0, y0, x1, y1, if (first) 255 else alphaInt(weight / sum))
            first = false
        }
        if (first) {
            water.shader = menuWater
            paints.unitFill(canvas, water, x0, y0, x1, y1, 255)
        }
        water.shader = null
    }

    /**
     * Five soft wedges from the top edge, tilted, swaying, and a soft bright band at the very
     * top of the screen; both additive. `strength` is 0.6 on the first level of a campaign.
     */
    fun drawShafts(
        canvas: Canvas, time: Float, strength: Float,
        x0: Float, y0: Float, x1: Float, y1: Float,
    ) {
        if (strength <= 0f) return
        val k = min(1f, strength / FULL_STRENGTH)
        paints.alphaScale = 1f
        paints.unitFill(canvas, band, x0, y0, x1, y1, alphaInt(0.30f * k))
        paints.additive()
        for (i in 0 until SHAFTS) {
            val side = if (hash(i, 502) < 0.5f) -1f else 1f
            val tilt = (10f + 10f * hash(i, 501)) * DEG * side + sin(time * 0.22f + i * 1.9f) * 0.06f
            val x = x0 + (x1 - x0) * (0.08f + 0.84f * hash(i, 503))
            val width = 120f + 200f * hash(i, 504)
            val length = y1 * 0.72f
            val flicker = 0.85f + 0.15f * sin(time * 0.4f + i * 2.3f)
            paints.blitRotated(
                canvas, sprites.shaft, x, -20f, width, length, tilt * RAD_TO_DEG, 32f, 0f,
                0.26f * k * flicker,
            )
        }
        paints.normal()
    }

    /** One plankton layer; `layer` 0 is the farthest. */
    fun drawPlankton(
        canvas: Canvas, layer: Int, time: Float, cameraX: Float, cameraY: Float,
        x0: Float, y0: Float, x1: Float, y1: Float,
    ) {
        val sprite = sprites.soft(PLANKTON_TINT)
        paints.alphaScale = 1f
        val lowX = x0 - 160f
        val lowY = y0 - 160f
        val tileW = x1 - x0 + 320f
        val tileH = y1 - y0 + 320f
        val parallax = LAYER_PARALLAX[layer]
        val alpha = LAYER_ALPHA[layer]
        val minSize = LAYER_SIZE_MIN[layer]
        val sizeRange = LAYER_SIZE_MAX[layer] - minSize
        val thin = quality > 0 && layer == 1
        for (i in 0 until LAYER_COUNT[layer]) {
            if (thin && (i and 1) == 1) continue
            val k = layer * 1000 + i
            val dx = wrap(
                lowX + hash(k, 11) * tileW + time * (3f + 5f * hash(k, 12)) - cameraX * parallax,
                lowX, tileW,
            )
            val dy = wrap(
                lowY + hash(k, 13) * tileH + time * (1.5f + 3f * hash(k, 14)) - cameraY * parallax,
                lowY, tileH,
            )
            if (dx < x0 - 160f || dx > x1 + 160f || dy < y0 - 160f || dy > y1 + 160f) continue
            val size = minSize + sizeRange * hash(k, 15)
            val twinkle = 0.7f + 0.3f * sin(time * 0.6f + hash(k, 16) * TAU)
            paints.blit(canvas, sprite, dx, dy, size * 2.6f, size * 2.6f, alpha * twinkle)
        }
    }

    /** The two layers behind the world. */
    fun drawPlanktonBack(
        canvas: Canvas, time: Float, cameraX: Float, cameraY: Float,
        x0: Float, y0: Float, x1: Float, y1: Float,
    ) {
        for (layer in 0 until FRONT_LAYERS[0]) {
            drawPlankton(canvas, layer, time, cameraX, cameraY, x0, y0, x1, y1)
        }
    }

    /** The two layers in front of the world; the near one goes first when the frame is slow. */
    fun drawPlanktonFront(
        canvas: Canvas, time: Float, cameraX: Float, cameraY: Float,
        x0: Float, y0: Float, x1: Float, y1: Float,
    ) {
        for (i in FRONT_LAYERS.indices) {
            val layer = FRONT_LAYERS[i]
            if (quality > 0 && layer == FRONT_LAYERS[FRONT_LAYERS.size - 1]) continue
            drawPlankton(canvas, layer, time, cameraX, cameraY, x0, y0, x1, y1)
        }
    }

    /** Black at the corners, nothing in the middle. */
    fun drawVignette(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float) {
        paints.unitFill(canvas, sprites.vignette, x0, y0, x1, y1, 255)
    }

    private companion object {
        const val SHAFTS = 5
        const val CACHE_SIZE = 8

        /** A plane is drawn from this far above the camera ... */
        const val NEAR = -1.2f

        /** ... to this far below it. */
        const val FAR = 1.5f
    }
}
