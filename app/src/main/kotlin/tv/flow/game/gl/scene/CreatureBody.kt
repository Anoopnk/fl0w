package tv.flow.game.gl.scene

import android.opengl.GLES30
import tv.flow.game.gl.Gl
import tv.flow.game.gl.PlaneView
import tv.flow.game.sim.Organism
import tv.flow.game.sim.Status
import tv.flow.game.sim.Tuning
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val MAX_DETAILS = 768
private const val MAX_STROKES = 768

/**
 * One creature, drawn as one glassy body: the strokes that lie under it, its field, the body
 * shaded from the field, and what lies on the body. `shape` is its pose and its kernels.
 */
internal class CreatureBody {
    private val field = CreatureField()
    private val body = QuadPass(SceneGlsl.QUAD_VERTEX, BodyGlsl.FRAGMENT, 1, usesTime = false)
    private val details = QuadPass(SceneGlsl.QUAD_VERTEX, DetailGlsl.FRAGMENT, MAX_DETAILS)
    private val strokes = QuadPass(StrokeGlsl.VERTEX, StrokeGlsl.FRAGMENT, MAX_STROKES)
    private val colours = BodyColours()
    val shape = CreatureShape()

    private var uField = 0
    private var uMap = 0
    private var uBox = 0
    private var uScale = 0
    private var uBodyColour = 0
    private var uLook = 0
    private var uWater = 0
    private var uDetailColour = 0
    private var uDetailAlpha = 0
    private var uStrokeColour = 0
    private var uPick = 0

    /**
     * `density` is the texels a world unit of the field should have; `water` is the dark colour
     * of an open mouth; `boost` brightens the rim of a creature that is swimming fast.
     */
    fun draw(
        gl: Gl, organism: Organism, view: PlaneView, time: Float, dt: Float, simulated: Boolean,
        density: Float, waterR: Float, waterG: Float, waterB: Float, boost: Float,
    ) {
        val s = shape
        if (!s.pose(organism, time, dt, simulated, colours)) return
        val o = organism
        // where the food in transit is: on its way from one segment to the next
        var at = -1
        var progress = 0f
        if (o.dotsInTransit > 0 || o.evolutionsInTransit > 0) {
            at = o.transitIndex.coerceIn(0, s.n - 1)
            val period = if (o.status == Status.ANGRY) Tuning.DIGEST_FAST else Tuning.DIGEST_TIME
            progress = if (period > 0f) (1f - o.digestionTimer / period).coerceIn(0f, 1f) else 0f
        }
        val next = min(at + 1, s.n - 1)
        val travelX = if (at < 0) 0f else s.px[at] + (s.px[next] - s.px[at]) * progress
        val travelY = if (at < 0) 0f else s.py[at] + (s.py[next] - s.py[at]) * progress
        s.field(time, 2.6f / density, at, sin(progress * 3.1415927f))

        val strokeCount = strokeInstances(s, time, strokes.data)
        if (strokeCount > 0) {
            if (strokes.ensure(gl)) {
                uStrokeColour = gl.location(strokes.program, "uColour")
                uPick = gl.location(strokes.program, "uPick")
            }
            gl.use(strokes.program)
            strokes.view(gl, view, s.wave)
            val bright = (if (o.isPlayer) 0.6f else 0.35f) * s.alpha
            GLES30.glUniform4f(uStrokeColour, s.colour[0], s.colour[1], s.colour[2], bright)
            GLES30.glUniform1f(uPick, 0f)
            gl.blendNormal()
            strokes.draw(gl, strokeCount)
        }

        field.draw(gl, s, density)
        if (body.ensure(gl)) {
            uField = gl.location(body.program, "uField")
            uMap = gl.location(body.program, "uMap")
            uBox = gl.location(body.program, "uBox")
            uScale = gl.location(body.program, "uScale")
            uBodyColour = gl.location(body.program, "uColour")
            uLook = gl.location(body.program, "uLook")
            uWater = gl.location(body.program, "uWater")
        }
        gl.use(body.program)
        body.view(gl, view, time)
        GLES30.glUniform1i(uField, 0)
        field.bind(gl)
        GLES30.glUniform4f(uMap, field.map[0], field.map[1], field.map[2], field.map[3])
        val cx = (s.left + s.right) * 0.5f
        val cy = (s.top + s.bottom) * 0.5f
        GLES30.glUniform4f(uBox, cx, cy, field.map[4], field.map[5])
        GLES30.glUniform2f(uScale, 1f / (field.map[0] * field.width), 56f * (s.pr[0] / 28f).pow(0.6f))
        GLES30.glUniform4f(uBodyColour, s.colour[0], s.colour[1], s.colour[2], s.alpha)
        GLES30.glUniform4f(uLook, s.pr[0], if (o.isPlayer) 1f else 0f, boost, view.alpha)
        GLES30.glUniform3f(uWater, waterR, waterG, waterB)
        putQuad(body.data, 0, cx, cy, 1f, 0f, (s.right - s.left) * 0.5f + 1f, (s.bottom - s.top) * 0.5f + 1f, 0f, 0f)
        gl.blendNormal()
        body.draw(gl, 1)
        gl.bindTexture(0, 0)

        val detailCount = detailInstances(s, time, details.data, at, travelX, travelY, o.evolutionsInTransit > 0)
        if (detailCount > 0) {
            if (details.ensure(gl)) {
                uDetailColour = gl.location(details.program, "uColour")
                uDetailAlpha = gl.location(details.program, "uAlpha")
            }
            gl.use(details.program)
            details.view(gl, view, time)
            GLES30.glUniform4f(uDetailColour, s.colour[0], s.colour[1], s.colour[2], 1f)
            GLES30.glUniform1f(uDetailAlpha, s.alpha)
            gl.blendNormal()
            details.draw(gl, detailCount)
        }
    }

    fun release(gl: Gl) {
        field.release(gl)
        body.release(gl)
        details.release(gl)
        strokes.release(gl)
    }
}
