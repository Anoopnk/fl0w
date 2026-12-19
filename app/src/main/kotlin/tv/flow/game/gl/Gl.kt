package tv.flow.game.gl

import android.opengl.GLES20
import android.opengl.GLES30
import java.nio.FloatBuffer

/**
 * GLES 3.0 helpers. One instance per GPU context; every method runs on the GL thread.
 *
 * Everything made here is remembered, so that [release] frees all of it at once, whether the
 * context is still there or was lost. Colours are premultiplied: a normal blend is ONE, ONE_MINUS_SRC_ALPHA.
 */
class Gl {
    /** Room for one GL name, and for one queried value. */
    internal val one = IntArray(1)
    internal val value = IntArray(1)

    internal val programs = Names()
    internal val vaos = Names()
    internal val buffers = Names()
    internal val targets = ArrayList<Target>(16)

    // The FloatBuffer view of each array buffer in use, so that updating a buffer allocates nothing.
    private val viewKeys = IntArray(VIEW_SLOTS)
    private val viewArrays = arrayOfNulls<FloatArray>(VIEW_SLOTS)
    private val views = arrayOfNulls<FloatBuffer>(VIEW_SLOTS)

    /** The target bound now; null for the default framebuffer. */
    var bound: Target? = null
        private set

    private var surfaceWidth = 0
    private var surfaceHeight = 0

    /** True when 16-bit float textures can be rendered to and filtered on this GPU. */
    val hdr: Boolean

    init {
        val extensions = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        val renderable = extensions.contains("EXT_color_buffer_float") ||
            extensions.contains("EXT_color_buffer_half_float")
        hdr = renderable && extensions.contains("OES_texture_half_float_linear")
    }

    /** The size of the default framebuffer, which [bindTarget] with null shows. */
    fun surface(width: Int, height: Int) {
        surfaceWidth = width
        surfaceHeight = height
    }

    /** Compiles and links; throws IllegalStateException with the shader log on failure. */
    fun program(vertexSource: String, fragmentSource: String): Int {
        val program = linkProgram(vertexSource, fragmentSource)
        programs.add(program)
        return program
    }

    fun use(program: Int) {
        GLES20.glUseProgram(program)
    }

    fun location(program: Int, name: String): Int = GLES20.glGetUniformLocation(program, name)

    /** The location of a vertex attribute by name, for a shader that does not fix it with a layout qualifier. */
    fun attribLocation(program: Int, name: String): Int = GLES20.glGetAttribLocation(program, name)

    fun newVao(): Int {
        GLES30.glGenVertexArrays(1, one, 0)
        vaos.add(one[0])
        return one[0]
    }

    fun deleteVao(vao: Int) {
        one[0] = vao
        GLES30.glDeleteVertexArrays(1, one, 0)
        vaos.remove(vao)
    }

    /** Makes an array buffer holding `data`; it cannot grow beyond that size. */
    fun newBuffer(data: FloatArray): Int {
        GLES20.glGenBuffers(1, one, 0)
        val buffer = one[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer)
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER, data.size * FLOAT_BYTES, floatView(buffer, data), GLES20.GL_DYNAMIC_DRAW,
        )
        buffers.add(buffer)
        return buffer
    }

    /** Replaces the first `floats` floats of a buffer's contents. */
    fun updateBuffer(buffer: Int, data: FloatArray, floats: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer)
        GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, floats * FLOAT_BYTES, floatView(buffer, data))
    }

    fun deleteBuffer(buffer: Int) {
        one[0] = buffer
        GLES20.glDeleteBuffers(1, one, 0)
        buffers.remove(buffer)
    }

    /** The buffer's data as a FloatBuffer, made once for the array it is updated with. */
    private fun floatView(buffer: Int, data: FloatArray): FloatBuffer {
        val slot = buffer and (VIEW_SLOTS - 1)
        var result = views[slot]
        if (viewKeys[slot] != buffer || viewArrays[slot] !== data || result == null) {
            result = FloatBuffer.wrap(data)
            viewKeys[slot] = buffer
            viewArrays[slot] = data
            views[slot] = result
        }
        return result
    }

    /**
     * Describes one vertex attribute of the VAO bound now: `size` floats every `strideBytes`,
     * `offsetBytes` from the start of the array buffer bound now; divisor 1 makes it per instance.
     */
    fun attribute(location: Int, size: Int, strideBytes: Int, offsetBytes: Int, divisor: Int = 0) {
        GLES20.glEnableVertexAttribArray(location)
        GLES20.glVertexAttribPointer(location, size, GLES20.GL_FLOAT, false, strideBytes, offsetBytes)
        if (divisor != 0) GLES30.glVertexAttribDivisor(location, divisor)
    }

    fun bindVao(vao: Int) {
        GLES30.glBindVertexArray(vao)
    }

    /** Binds an array buffer: [attribute] takes its data from the one bound now. */
    fun bindBuffer(buffer: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer)
    }

    fun drawQuads(vao: Int, instances: Int) {
        if (instances <= 0) return
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArraysInstanced(GLES20.GL_TRIANGLE_STRIP, 0, 4, instances)
    }

    fun drawLines(vao: Int, vertices: Int) {
        if (vertices <= 0) return
        GLES30.glBindVertexArray(vao)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, vertices)
    }

    fun drawTriangles(vao: Int, vertices: Int) {
        if (vertices <= 0) return
        GLES30.glBindVertexArray(vao)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertices)
    }

    /**
     * An off-screen target of `width` by `height` pixels: a colour texture with no depth. With
     * `hdr` it keeps 16-bit floats; when the GPU refuses them the target has 8-bit channels and
     * [Target.hdr] is false.
     */
    fun target(width: Int, height: Int, hdr: Boolean): Target {
        var made = makeTarget(width, height, hdr && this.hdr)
        if (made == null && hdr && this.hdr) made = makeTarget(width, height, false)
        val target = made ?: throw IllegalStateException("no render target of $width by $height can be made")
        targets.add(target)
        return target
    }

    /** Binds `target` and sets the viewport to it; null is the default framebuffer. */
    fun bindTarget(target: Target?) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, target?.framebuffer ?: 0)
        if (target == null) {
            GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        } else {
            GLES20.glViewport(0, 0, target.width, target.height)
        }
        bound = target
    }

    fun clear(r: Float, g: Float, b: Float, a: Float) {
        GLES20.glClearColor(r, g, b, a)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
    }

    fun blendNormal() {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun blendAdd() {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
    }

    fun blendOff() {
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    fun texNearest(texture: Int) {
        filter(texture, GLES20.GL_NEAREST)
    }

    fun texLinear(texture: Int) {
        filter(texture, GLES20.GL_LINEAR)
    }

    private fun filter(texture: Int, mode: Int) {
        val wasBound = binding(GLES20.GL_TEXTURE_BINDING_2D)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, mode)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, mode)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, wasBound)
    }

    /** Binds a 2D texture to the unit `unit`, which becomes the active one. */
    fun bindTexture(texture: Int, unit: Int) {
        GLES30.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    }

    /** Pixels of the target bound now for one design pixel of a frame `designWidth` design pixels wide. */
    fun density(designWidth: Float): Float {
        val target = bound
        return (if (target == null) surfaceWidth else target.width) / designWidth
    }

    /** What is bound now on the active texture unit. */
    internal fun binding(name: Int): Int {
        GLES20.glGetIntegerv(name, value, 0)
        return value[0]
    }

    /** Deletes everything made here. After a lost context the calls are harmless no-ops. */
    fun release() {
        for (i in targets.indices.reversed()) releaseTarget(targets[i])
        targets.clear()
        for (i in 0 until programs.size) GLES20.glDeleteProgram(programs[i])
        for (i in 0 until vaos.size) {
            one[0] = vaos[i]
            GLES30.glDeleteVertexArrays(1, one, 0)
        }
        for (i in 0 until buffers.size) {
            one[0] = buffers[i]
            GLES20.glDeleteBuffers(1, one, 0)
        }
        programs.clear()
        vaos.clear()
        buffers.clear()
        viewKeys.fill(0)
        viewArrays.fill(null)
        views.fill(null)
        bound = null
    }

    private companion object {
        const val FLOAT_BYTES = 4

        /** How many array buffers can keep their view at once; two that share a slot simply remake theirs. */
        const val VIEW_SLOTS = 16
    }
}
