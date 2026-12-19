package tv.flow.game.gl

import android.opengl.GLES20
import kotlin.math.sin

/** Dots of each plankton layer, back to front. */
private val LAYER_COUNT = intArrayOf(40, 28, 16, 10)

/** Smallest and largest dot diameter of each layer, in design pixels. */
private val LAYER_SIZE_MIN = floatArrayOf(4f, 8f, 26f, 60f)
private val LAYER_SIZE_MAX = floatArrayOf(10f, 22f, 70f, 140f)

/** Opacity and parallax of each layer. */
private val LAYER_ALPHA = floatArrayOf(0.10f, 0.16f, 0.07f, 0.05f)
private val LAYER_PARALLAX = floatArrayOf(0.15f, 0.35f, 0.70f, 1.30f)

/** White-blue plankton. */
private const val TINT = 0xD8F0F0

/** How far beyond the frame the dots may lie. */
private const val MARGIN = 160f

private const val TAU = 6.2831855f

/** Red, green and blue, 0..1, of an opaque ARGB colour. */
internal fun redOf(color: Int): Float = ((color shr 16) and 255) / 255f

internal fun greenOf(color: Int): Float = ((color shr 8) and 255) / 255f

internal fun blueOf(color: Int): Float = (color and 255) / 255f

/** The corners of a quad as a strip of four vertices. */
internal val QUAD_CORNERS = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)

/**
 * The water and the plankton. The water is drawn first; the two far layers of plankton follow
 * it, the third goes in front of the planes, and the nearest is drawn at half size into another
 * target and put over the frame scaled up, which blurs it like a foreground out of focus.
 */
class Water(private val gl: Gl, private val quad: Int) {
    private val water = gl.program(QUAD_VERTEX, WATER_FRAGMENT)
    private val design = gl.location(water, "uDesign")
    private val topAt = gl.location(water, "uTop")
    private val bottomAt = gl.location(water, "uBottom")
    private val timeAt = gl.location(water, "uTime")
    private val shimmer = gl.location(water, "uShimmer")
    private val shafts = gl.location(water, "uShafts")

    private val dots = gl.program(DOT_VERTEX, DOT_FRAGMENT)
    private val dotDesign = gl.location(dots, "uDesign")
    private val dotTarget = gl.location(dots, "uTarget")
    private val tint = gl.location(dots, "uTint")

    private val copy = gl.program(QUAD_VERTEX, COPY_FRAGMENT)
    private val copySource = gl.location(copy, "uSource")

    private val corners = gl.newBuffer(QUAD_CORNERS)

    /** The layers 0 and 1, the layer 2, the layer 3: each with its own instances. */
    private val groups = arrayOf(
        Group(gl, corners, LAYER_COUNT[0] + LAYER_COUNT[1]),
        Group(gl, corners, LAYER_COUNT[2]),
        Group(gl, corners, LAYER_COUNT[3]),
    )
    private val data = FloatArray((LAYER_COUNT[0] + LAYER_COUNT[1]) * FLOATS_PER_DOT)

    private var width = 1920f
    private var height = 1080f

    /** The frame's size in design pixels. */
    fun size(designWidth: Float, designHeight: Float) {
        width = designWidth
        height = designHeight
    }

    /** Draws the water over the whole bound target. `top` and `bottom` are opaque ARGB colours. */
    fun draw(gl: Gl, top: Int, bottom: Int, time: Float, shimmer: Float, shafts: Float) {
        gl.use(water)
        GLES20.glUniform2f(design, width, height)
        GLES20.glUniform3f(topAt, redOf(top), greenOf(top), blueOf(top))
        GLES20.glUniform3f(bottomAt, redOf(bottom), greenOf(bottom), blueOf(bottom))
        GLES20.glUniform1f(timeAt, time)
        GLES20.glUniform1f(this.shimmer, shimmer)
        GLES20.glUniform1f(this.shafts, shafts)
        gl.drawQuads(quad, 1)
    }

    /** The two layers behind the planes, into the bound target. */
    fun drawBack(gl: Gl, cameraX: Float, cameraY: Float, time: Float) = drawGroup(gl, 0, cameraX, cameraY, time)

    /** The third layer, in front of the planes, into the bound target. */
    fun drawFront(gl: Gl, cameraX: Float, cameraY: Float, time: Float) = drawGroup(gl, 1, cameraX, cameraY, time)

    /** The nearest layer, into the bound target of half size. */
    fun drawNear(gl: Gl, cameraX: Float, cameraY: Float, time: Float) = drawGroup(gl, 2, cameraX, cameraY, time)

    /** Puts the near layer, drawn at half size into the texture `source`, over the bound target. */
    fun compositeNear(gl: Gl, source: Int) {
        gl.use(copy)
        gl.bindTexture(source, 0)
        GLES20.glUniform1i(copySource, 0)
        gl.drawQuads(quad, 1)
    }

    private fun drawGroup(gl: Gl, group: Int, cameraX: Float, cameraY: Float, time: Float) {
        val target = gl.bound ?: return
        val first = if (group == 0) 0 else group + 1
        val last = group + 1
        val tileW = width + 2f * MARGIN
        val tileH = height + 2f * MARGIN
        var n = 0
        for (layer in first..last) {
            val parallax = LAYER_PARALLAX[layer]
            val minSize = LAYER_SIZE_MIN[layer]
            val sizeRange = LAYER_SIZE_MAX[layer] - minSize
            for (i in 0 until LAYER_COUNT[layer]) {
                val k = layer * 1000 + i
                val dx = wrap(
                    -MARGIN + hash(k, 11) * tileW + time * (3f + 5f * hash(k, 12)) - cameraX * parallax,
                    -MARGIN, tileW,
                )
                val dy = wrap(
                    -MARGIN + hash(k, 13) * tileH + time * (1.5f + 3f * hash(k, 14)) - cameraY * parallax,
                    -MARGIN, tileH,
                )
                val size = minSize + sizeRange * hash(k, 15)
                val twinkle = 0.7f + 0.3f * sin(time * 0.6f + hash(k, 16) * TAU)
                // the sprite is 2.6 times the dot's diameter: its radius is 1.3
                data[n++] = dx
                data[n++] = dy
                data[n++] = size * 1.3f
                data[n++] = LAYER_ALPHA[layer] * twinkle
            }
        }
        val holder = groups[group]
        gl.updateBuffer(holder.buffer, data, n)
        gl.use(dots)
        GLES20.glUniform2f(dotDesign, width, height)
        GLES20.glUniform2f(dotTarget, target.width.toFloat(), target.height.toFloat())
        GLES20.glUniform3f(tint, redOf(TINT), greenOf(TINT), blueOf(TINT))
        gl.drawQuads(holder.vao, n / FLOATS_PER_DOT)
    }

    fun release(gl: Gl) {
        for (group in groups) {
            gl.deleteBuffer(group.buffer)
            gl.deleteVao(group.vao)
        }
        gl.deleteBuffer(corners)
    }

    private class Group(gl: Gl, corners: Int, capacity: Int) {
        val vao = gl.newVao()
        val buffer = gl.newBuffer(FloatArray(capacity * FLOATS_PER_DOT))

        init {
            gl.bindVao(vao)
            gl.bindBuffer(corners)
            gl.attribute(0, 2, 2 * FLOAT_BYTES, 0)
            gl.bindBuffer(buffer)
            gl.attribute(1, 4, FLOATS_PER_DOT * FLOAT_BYTES, 0, 1)
        }
    }

    private companion object {
        const val FLOATS_PER_DOT = 4
        const val FLOAT_BYTES = 4

        /** A fraction 0..1 from a fixed hash of two integers: the same pair always gives the same value. */
        fun hash(i: Int, k: Int): Float {
            var h = (i + 1) * 374761393 + (k + 1) * 668265263
            h = (h xor (h ushr 13)) * 1274126177
            h = h xor (h ushr 16)
            return (h ushr 1) * (1f / 2147483648f)
        }

        fun wrap(value: Float, low: Float, span: Float): Float {
            var r = (value - low) % span
            if (r < 0f) r += span
            return r + low
        }
    }
}
