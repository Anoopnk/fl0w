package tv.flow.game.gl

import android.opengl.GLES20
import android.opengl.GLES30

/** An off-screen render target: its colour texture is what was drawn. hdr asks for 16-bit floats. */
class Target internal constructor(
    private val owner: Gl,
    val width: Int,
    val height: Int,
    /** The colour texture, to sample from. */
    val texture: Int,
    /** false when 16-bit floats were refused. */
    val hdr: Boolean,
    internal val framebuffer: Int,
) {
    internal var released = false

    /** Frees the target; it cannot be used afterwards. */
    fun release() = owner.releaseTarget(this)
}

/** The names of the GL objects of one kind that were made and not deleted, so that all can be freed at once. */
internal class Names {
    private var items = IntArray(0)

    val size: Int get() = items.size

    operator fun get(i: Int): Int = items[i]

    fun add(id: Int) {
        items += id
    }

    fun clear() {
        items = IntArray(0)
    }

    fun remove(id: Int) {
        val at = items.indexOf(id)
        if (at < 0) return
        val rest = IntArray(items.size - 1)
        if (at > 0) System.arraycopy(items, 0, rest, 0, at)
        if (at < rest.size) System.arraycopy(items, at + 1, rest, at, rest.size - at)
        items = rest
    }
}

/**
 * Makes the texture and the framebuffer of a target of `width` by `height` pixels: a colour
 * texture with no depth, filtered linearly and clamped to its edge. With `floats` it keeps
 * 16-bit floats per channel. Returns null when the GPU refuses the combination.
 */
internal fun Gl.makeTarget(width: Int, height: Int, floats: Boolean): Target? {
    GLES20.glGenTextures(1, one, 0)
    val texture = one[0]
    val wasBound = binding(GLES20.GL_TEXTURE_BINDING_2D)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    val type = if (floats) GLES30.GL_HALF_FLOAT else GLES20.GL_UNSIGNED_BYTE
    val format = if (floats) GLES30.GL_RGBA16F else GLES30.GL_RGBA8
    GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, format, width, height, 0, GLES20.GL_RGBA, type, null)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, wasBound)

    GLES20.glGenFramebuffers(1, one, 0)
    val framebuffer = one[0]
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
    GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture, 0)
    val complete = GLES30.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bound?.framebuffer ?: 0)
    if (!complete) {
        one[0] = framebuffer
        GLES20.glDeleteFramebuffers(1, one, 0)
        one[0] = texture
        GLES20.glDeleteTextures(1, one, 0)
        return null
    }
    return Target(this, width, height, texture, floats, framebuffer)
}

/** Frees a target once, whether the context that holds it is still there or was lost. */
internal fun Gl.releaseTarget(target: Target) {
    if (target.released) return
    target.released = true
    if (bound === target) bindTarget(null)
    one[0] = target.framebuffer
    GLES20.glDeleteFramebuffers(1, one, 0)
    one[0] = target.texture
    GLES20.glDeleteTextures(1, one, 0)
    targets.remove(target)
}
