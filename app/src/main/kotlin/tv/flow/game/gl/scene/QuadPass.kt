package tv.flow.game.gl.scene

import android.opengl.GLES30
import tv.flow.game.gl.Gl
import tv.flow.game.gl.PlaneView

/** The four corners of the quad, in the strip order of `Gl.drawQuads`: x, y in 0..1. */
internal val QUAD_CORNERS = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

/**
 * One shader that draws instanced quads: its program, a vertex array that reads a corner
 * buffer at attribute 0 and one instance buffer at attributes 1 and 2, and the array the
 * instances are written to. Created on first use and again after a lost context: the engine's
 * `Gl` is new then, so the pass forgets its old names without deleting them (they died with
 * the context) and makes everything anew.
 */
internal class QuadPass(
    private val vertexSource: String,
    private val fragmentSource: String,
    maxInstances: Int,
    /** True when one of the pass's shaders reads `uTime`. */
    private val usesTime: Boolean = true,
) {
    var program = 0
        private set
    private var vao = 0
    private var corner = 0
    private var buffer = 0
    private var owner: Gl? = null
    private var screenView: PlaneView? = null
    val data = FloatArray(maxInstances * SceneGlsl.QUAD_FLOATS)
    var uPlane = 0
        private set
    var uFrame = 0
        private set
    var uCamera = 0
        private set
    var uTime = 0
        private set

    /**
     * Makes the program and its arrays when they do not exist; true when it has just made
     * them, so that the pass can fetch its own uniforms then. Allocates nothing otherwise.
     */
    fun ensure(gl: Gl): Boolean {
        if (owner !== gl) forget()
        owner = gl
        if (program != 0) return false
        program = gl.program(SceneGlsl.VERSION + vertexSource, SceneGlsl.VERSION + fragmentSource)
        gl.use(program)
        uPlane = gl.location(program, "uPlane")
        uFrame = gl.location(program, "uFrame")
        uCamera = gl.location(program, "uCamera")
        uTime = if (usesTime) gl.location(program, "uTime") else -1
        vao = gl.newVao()
        corner = gl.newBuffer(QUAD_CORNERS)
        buffer = gl.newBuffer(data)
        gl.bindVao(vao)
        gl.bindBuffer(corner)
        gl.attribute(0, 2, 2 * 4, 0)
        gl.bindBuffer(buffer)
        val stride = SceneGlsl.QUAD_FLOATS * 4
        gl.attribute(1, 4, stride, 0, 1)
        gl.attribute(2, 4, stride, 16, 1)
        return true
    }

    /**
     * Sets the transform every scene shader shares, as the engine hands a plane over: its
     * scale and offset, its opacity, the camera, the design frame and the target bound now.
     */
    fun view(gl: Gl, view: PlaneView, time: Float) {
        val target = gl.bound
        GLES30.glUniform4f(uPlane, view.scale, view.offsetX, view.offsetY, view.alpha)
        GLES30.glUniform4f(
            uFrame, view.designWidth, view.designHeight,
            (target?.width ?: view.designWidth.toInt()).toFloat(), (target?.height ?: view.designHeight.toInt()).toFloat(),
        )
        GLES30.glUniform2f(uCamera, view.cameraX, view.cameraY)
        if (uTime >= 0) GLES30.glUniform1f(uTime, time)
    }

    /** The same for what belongs to no plane: design pixels are the world, and the plane is whole. */
    fun screen(gl: Gl, width: Float, height: Float, time: Float) {
        var whole = screenView
        if (whole == null || whole.designWidth != width || whole.designHeight != height) {
            whole = PlaneView(1f, 0f, 0f, 1f, 0f, 0f, width, height)
            screenView = whole
        }
        view(gl, whole, time)
    }

    /**
     * The transform for a target of the scene's own: world units are its texels, and the
     * corner (left, top) of the box it holds lies in its top left corner (the shared vertex
     * shader puts the origin in the middle, so the offset takes half a target back out).
     */
    fun own(gl: Gl, left: Float, top: Float, texels: Float, width: Int, height: Int) {
        GLES30.glUniform4f(uPlane, texels, -left * texels - width * 0.5f, -top * texels - height * 0.5f, 1f)
        GLES30.glUniform4f(uFrame, width.toFloat(), height.toFloat(), width.toFloat(), height.toFloat())
        GLES30.glUniform2f(uCamera, 0f, 0f)
        if (uTime >= 0) GLES30.glUniform1f(uTime, 0f)
    }

    /** Uploads `instances` instances and draws them. */
    fun draw(gl: Gl, instances: Int) {
        if (instances <= 0) return
        gl.updateBuffer(buffer, data, instances * SceneGlsl.QUAD_FLOATS)
        gl.drawQuads(vao, instances)
    }

    /** Deletes what was made on this `Gl`; names made on another context are only dropped. */
    fun release(gl: Gl) {
        if (owner === gl && program != 0) {
            gl.deleteVao(vao)
            gl.deleteBuffer(corner)
            gl.deleteBuffer(buffer)
        }
        forget()
        owner = null
    }

    private fun forget() {
        program = 0
        vao = 0
        corner = 0
        buffer = 0
    }
}
