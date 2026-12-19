package tv.flow.game.gl.scene

import tv.flow.game.gl.Gl
import tv.flow.game.gl.Target
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Segments and decorations one creature can add to its field. */
private const val MAX_KERNELS = 256

/**
 * Width and height, in texels, of the fields a creature can be drawn into: squares, and
 * landscape and portrait ones from 2:1 to 4:1. Each is made the first time it is needed and
 * kept; all together would take under 28 MB.
 */
private val FIELD_SIZES = intArrayOf(
    96, 96, 128, 128, 192, 192, 256, 256, 384, 384,
    512, 512, 768, 768, 1024, 1024,
    192, 96, 256, 128, 384, 192, 512, 192, 512, 256,
    768, 128, 768, 256, 768, 384, 1024, 192, 1024, 256, 1024, 384, 1024, 512,
    96, 192, 128, 256, 192, 384, 192, 512, 256, 512,
    128, 768, 256, 768, 384, 768, 192, 1024, 256, 1024, 384, 1024, 512, 1024,
)

/** The most texels a side of a field has. */
private const val FIELD_MAX = 1024f

/**
 * The field pass: for one creature, its kernels are splatted into a small target that holds
 * its box. Red is the body's field, green what the open mouth takes away, blue the share of
 * the plain segments. The target that was bound is restored, and what was drawn is described
 * by `width`, `height` and `map` for the shading pass.
 */
internal class CreatureField {
    private val pass = QuadPass(SceneGlsl.QUAD_VERTEX, FieldGlsl.SPLAT, MAX_KERNELS, usesTime = false)
    private val fields = arrayOfNulls<Target>(FIELD_SIZES.size / 2)
    private var owner: Gl? = null
    private var target: Target? = null
    private var left = 0f
    private var top = 0f
    private var texels = 1f
    var width = 0
        private set
    var height = 0
        private set

    /** World → place in the field's texture: the place is world * (x, y) + (z, w); (4, 5) is one texel. */
    val map = FloatArray(6)

    /** Chooses the field's texel size and place: the smallest field that holds the creature's box. */
    private fun pick(gl: Gl, shape: CreatureShape, density: Float) {
        val boxW = max(1f, shape.right - shape.left)
        val boxH = max(1f, shape.bottom - shape.top)
        var k = max(density, 9f / shape.pr[0])
        k = min(k, min((FIELD_MAX - 3f) / boxW, (FIELD_MAX - 3f) / boxH))
        val needW = ceil(boxW * k).toInt() + 2
        val needH = ceil(boxH * k).toInt() + 2
        var best = -1
        var bestArea = 0L
        for (b in fields.indices) {
            val w = FIELD_SIZES[b * 2]
            val h = FIELD_SIZES[b * 2 + 1]
            if (w < needW || h < needH) continue
            val area = w.toLong() * h
            if (best < 0 || area < bestArea) {
                best = b
                bestArea = area
            }
        }
        if (owner !== gl) drop()
        owner = gl
        var made = fields[best]
        if (made == null) {
            made = gl.target(FIELD_SIZES[best * 2], FIELD_SIZES[best * 2 + 1], false)
            fields[best] = made
        }
        target = made
        width = made.width
        height = made.height
        texels = min(k, min((width - 2f) / boxW, (height - 2f) / boxH))
        left = (shape.left + shape.right) * 0.5f - width * 0.5f / texels
        top = (shape.top + shape.bottom) * 0.5f - height * 0.5f / texels
        map[0] = texels / width
        map[1] = -texels / height
        map[2] = -left * texels / width
        map[3] = 1f + top * texels / height
        map[4] = 1f / width
        map[5] = 1f / height
    }

    /**
     * Splats the creature's kernels into its field. `density` is the texels a world unit should
     * have: the bound target's pixels per world unit.
     */
    fun draw(gl: Gl, shape: CreatureShape, density: Float) {
        val previous = gl.bound
        pick(gl, shape, density)
        val field = target ?: return
        System.arraycopy(shape.kernels, 0, pass.data, 0, shape.kernelCount * SceneGlsl.QUAD_FLOATS)
        gl.bindTarget(field)
        gl.clear(0f, 0f, 0f, 0f)
        pass.ensure(gl)
        gl.use(pass.program)
        pass.own(gl, left, top, texels, width, height)
        gl.blendAdd()
        pass.draw(gl, shape.kernelCount)
        gl.bindTarget(previous)
    }

    /** Binds the field for the shading pass. */
    fun bind(gl: Gl) {
        val field = target ?: return
        gl.bindTexture(field.texture, 0)
    }

    fun release(gl: Gl) {
        pass.release(gl)
        if (owner === gl) {
            for (i in fields.indices) fields[i]?.release()
        }
        drop()
        owner = null
    }

    /** Forgets the fields: their names are only dropped, since they died with their context. */
    private fun drop() {
        for (i in fields.indices) fields[i] = null
        target = null
    }
}
