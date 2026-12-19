package tv.flow.game.gl

import android.opengl.GLES20
import android.opengl.GLES30
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import tv.flow.game.gl.scene.QuadPass
import tv.flow.game.gl.scene.SceneGlsl
import tv.flow.game.sim.Game
import tv.flow.game.sim.GameState

/**
 * TEMPORARY: why the scene is invisible on the emulator. The first frames tell the device log
 * what the game holds, what lies in the middle of the scene, and whether a red test quad drawn
 * through the scene's own pass reaches the scene and the screen. Tag `fl0w-dbg`.
 */
internal class DebugProbe {
    private val red = QuadPass(
        SceneGlsl.QUAD_VERTEX,
        "precision highp float;\nuniform vec4 uPlane;\nout vec4 outColour;\n" +
            "void main() { outColour = vec4(1.0, 0.0, 0.0, 1.0) * uPlane.w; }\n",
        1,
    )
    private val view = PlaneView(1f, 0f, 0f, 1f, 0f, 0f, DESIGN_WIDTH, DESIGN_HEIGHT)
    private var frames = 0
    private val framebuffer = IntArray(1)
    private val bytes = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
    private val floats = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder()).asFloatBuffer()

    private fun log(text: String) = Log.i("fl0w-dbg", text)

    private fun pixel(label: String, x: Int, y: Int) {
        val target = lastGl?.bound
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, framebuffer, 0)
        if (target != null && target.hdr) {
            floats.rewind()
            GLES20.glReadPixels(x, y, 1, 1, GLES20.GL_RGBA, GLES20.GL_FLOAT, floats)
            log("$label fb=${framebuffer[0]} float($x,$y)=${floats.get(0)},${floats.get(1)},${floats.get(2)},${floats.get(3)} err=${GLES20.glGetError()}")
        } else {
            bytes.rewind()
            GLES20.glReadPixels(x, y, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, bytes)
            val r = bytes.get(0).toInt() and 255
            val g = bytes.get(1).toInt() and 255
            val b = bytes.get(2).toInt() and 255
            val a = bytes.get(3).toInt() and 255
            log("$label fb=${framebuffer[0]} byte($x,$y)=$r,$g,$b,$a err=${GLES20.glGetError()}")
        }
    }

    private var lastGl: Gl? = null

    /** After the planes and the overlay were drawn into the scene, before the post-processing. */
    fun frame(
        gl: Gl, game: Game, scene: Target, surfaceWidth: Int, surfaceHeight: Int, designWidth: Float, designHeight: Float,
    ) {
        if (frames >= 4 || game.state == GameState.CONTROLS) return
        frames++
        lastGl = gl
        GLES20.glGetError()
        val player = game.player
        val planes = game.planes
        val builder = StringBuilder()
        for (i in planes.indices) {
            val p = planes[i]
            builder.append(" [depth=").append(p.depth).append(" level=").append(p.levelIndex)
                .append(" food=").append(p.food.size).append(" creatures=").append(p.creatures.size).append(']')
        }
        log(
            "#$frames state=${game.state} cameraDepth=${game.cameraDepth} camera=${game.camera.x},${game.camera.y} " +
                "zoom=${game.camera.zoom} player=${player.kind} alive=${player.alive} segs=${player.segments.size} " +
                "head=${player.head.x},${player.head.y} r=${player.head.r} planes=${planes.size}$builder " +
                "scene=${scene.width}x${scene.height} hdr=${scene.hdr} bound=${gl.bound?.width}x${gl.bound?.height} " +
                "surface=${surfaceWidth}x$surfaceHeight design=${designWidth}x${designHeight} err=${GLES20.glGetError()}"
        )
        val cx = scene.width / 2
        val cy = scene.height / 2
        pixel("after planes", cx, cy)

        // the red test quad through the scene's own pass, at the camera
        red.ensure(gl)
        gl.use(red.program)
        view.cameraX = game.camera.x
        view.cameraY = game.camera.y
        red.view(gl, view, 0f)
        red.data[0] = game.camera.x
        red.data[1] = game.camera.y
        red.data[2] = 60f
        red.data[3] = 0f
        red.data[4] = 1f
        red.data[5] = 1f
        red.data[6] = 0f
        red.data[7] = 0f
        gl.blendOff()
        log(
            "red program=${red.program} uPlane=${red.uPlane} uFrame=${red.uFrame} uCamera=${red.uCamera} " +
                "frame=${designWidth}x${designHeight}/${gl.bound?.width}x${gl.bound?.height}"
        )
        red.draw(gl, 1)
        pixel("after red quad", cx, cy)
        pixel("after red quad, off centre", cx + 20, cy + 20)
        GLES30.glGetIntegerv(GLES30.GL_VERTEX_ARRAY_BINDING, framebuffer, 0)
        log("after red draw err=${GLES20.glGetError()} vao=${framebuffer[0]}")
    }

    /** After the last pass, on the screen; once for every probed frame. */
    fun afterFinish(surfaceWidth: Int, surfaceHeight: Int) {
        if (finished >= frames) return
        finished++
        lastGl = null
        pixel("after finish", surfaceWidth / 2, surfaceHeight / 2)
        pixel("after finish, low", surfaceWidth / 2, surfaceHeight / 4)
    }

    private var finished = 0
}
