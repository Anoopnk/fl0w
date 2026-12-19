package tv.flow.game.gl

import android.opengl.GLES20

/** Scales of the bloom: half, quarter and eighth of the frame. */
private const val SCALES = 3

/**
 * Post-processing: the bright pass, the blur at three scales, and the last pass that adds the
 * bloom, maps the tone, grades, vignettes and scales to the screen. The blur is also what
 * softens a plane that lies out of focus.
 */
class Post(private val gl: Gl) {
    /** The full-screen quad every pass draws. */
    val quad: Int = gl.newVao()

    private val corners = gl.newBuffer(QUAD_CORNERS)

    private val blur = gl.program(QUAD_VERTEX, BLUR_FRAGMENT)
    private val blurSource = gl.location(blur, "uSource")
    private val blurStep = gl.location(blur, "uStep")

    private val bright = gl.program(QUAD_VERTEX, BRIGHT_FRAGMENT)
    private val brightSource = gl.location(bright, "uSource")

    private val plane = gl.program(QUAD_VERTEX, PLANE_FRAGMENT)
    private val planeLayer = gl.location(plane, "uLayer")
    private val planeWater = gl.location(plane, "uWater")
    private val planeTint = gl.location(plane, "uTint")

    private val last = gl.program(QUAD_VERTEX, FINAL_FRAGMENT)
    private val sceneAt = gl.location(last, "uScene")
    private val bloom0 = gl.location(last, "uBloom0")
    private val bloom1 = gl.location(last, "uBloom1")
    private val bloom2 = gl.location(last, "uBloom2")
    private val water = gl.location(last, "uWater")
    private val aspect = gl.location(last, "uAspect")
    private val hurt = gl.location(last, "uHurt")
    private val flash = gl.location(last, "uFlash")
    private val white = gl.location(last, "uWhite")
    private val black = gl.location(last, "uBlack")

    /** Two targets per scale, to blur through; made by [size]. */
    private var bloomTargets: Array<Target> = emptyArray()
    private var width = 0
    private var height = 0

    init {
        gl.bindVao(quad)
        gl.bindBuffer(corners)
        gl.attribute(0, 2, 2 * FLOAT_BYTES, 0)
        // each bloom texture keeps its unit
        gl.use(last)
        GLES20.glUniform1i(bloom0, 1)
        GLES20.glUniform1i(bloom1, 2)
        GLES20.glUniform1i(bloom2, 3)
    }

    /** (Re)makes the bloom targets for a frame of `width` by `height` pixels; the old ones are released. */
    fun size(width: Int, height: Int) {
        for (target in bloomTargets) target.release()
        this.width = width
        this.height = height
        val made = ArrayList<Target>(SCALES * 2)
        for (scale in 1..SCALES) {
            val w = width shr scale
            val h = height shr scale
            made.add(gl.target(w, h, true))
            made.add(gl.target(w, h, true))
        }
        bloomTargets = made.toTypedArray()
    }

    /**
     * Draws into the bound target the texture `source`, blurred along (dx, dy): a Gaussian whose
     * width grows with `spread`, counted in texels of the source.
     */
    fun blur(gl: Gl, source: Int, sourceWidth: Int, sourceHeight: Int, dx: Float, dy: Float, spread: Float) {
        gl.blendOff()
        gl.use(blur)
        gl.bindTexture(source, 0)
        GLES20.glUniform1i(blurSource, 0)
        GLES20.glUniform2f(blurStep, dx * spread / sourceWidth, dy * spread / sourceHeight)
        gl.drawQuads(quad, 1)
    }

    /** Puts a plane's blurred layer, the texture `layer`, over the bound target. `water` is an opaque ARGB colour. */
    fun composePlane(gl: Gl, layer: Int, water: Int, tint: Float) {
        gl.use(plane)
        gl.bindTexture(layer, 0)
        GLES20.glUniform1i(planeLayer, 0)
        GLES20.glUniform3f(planeWater, redOf(water), greenOf(water), blueOf(water))
        GLES20.glUniform1f(planeTint, tint)
        gl.drawQuads(quad, 1)
    }

    /** The bright pass and the blur at three scales, from the scene's texture. Blending is left off. */
    fun bloom(gl: Gl, scene: Int) {
        val targets = bloomTargets
        if (targets.isEmpty()) return
        gl.blendOff()
        gl.texLinear(scene)
        gl.bindTarget(targets[0])
        gl.use(bright)
        gl.bindTexture(scene, 0)
        GLES20.glUniform1i(brightSource, 0)
        gl.drawQuads(quad, 1)
        // Each scale is blurred across, then down, and ends in its first target. The first starts
        // from the bright pass; each next starts from the scale before it and halves it on the way.
        for (scale in 0 until SCALES) {
            val finished = targets[scale * 2]
            val down = targets[scale * 2 + 1]
            val ownWidth = width shr (scale + 1)
            val ownHeight = height shr (scale + 1)
            val fromWidth = if (scale == 0) ownWidth else ownWidth shl 1
            val fromHeight = if (scale == 0) ownHeight else ownHeight shl 1
            gl.bindTarget(down)
            blur(gl, targets[maxOf(0, scale - 1) * 2].texture, fromWidth, fromHeight, 1f, 0f, 1f)
            gl.bindTarget(finished)
            blur(gl, down.texture, ownWidth, ownHeight, 0f, 1f, 1f)
        }
    }

    /**
     * Draws the frame to the default framebuffer. `sharp` is true when it has the surface's own
     * size, so that nothing is interpolated. `flash` is a premultiplied colour: rgb and its weight.
     */
    fun finish(
        gl: Gl, scene: Int, water: Int, aspect: Float, hurt: Float,
        flashRed: Float, flashGreen: Float, flashBlue: Float, flashWeight: Float,
        white: Float, black: Float, sharp: Boolean,
    ) {
        val targets = bloomTargets
        if (targets.isEmpty()) return
        if (sharp) gl.texNearest(scene)
        gl.bindTarget(null)
        gl.blendOff()
        gl.use(last)
        gl.bindTexture(scene, 0)
        gl.bindTexture(targets[0].texture, 1)
        gl.bindTexture(targets[2].texture, 2)
        gl.bindTexture(targets[4].texture, 3)
        GLES20.glUniform1i(sceneAt, 0)
        GLES20.glUniform3f(this.water, redOf(water), greenOf(water), blueOf(water))
        GLES20.glUniform1f(this.aspect, aspect)
        GLES20.glUniform1f(this.hurt, hurt)
        GLES20.glUniform4f(flash, flashRed, flashGreen, flashBlue, flashWeight)
        GLES20.glUniform1f(this.white, white)
        GLES20.glUniform1f(this.black, black)
        gl.drawQuads(quad, 1)
    }

    /** The target at half the frame's size that the first blur writes into; free until the bloom is made. */
    fun spare(): Target = bloomTargets[1]

    fun release(gl: Gl) {
        for (target in bloomTargets) target.release()
        bloomTargets = emptyArray()
        gl.deleteBuffer(corners)
        gl.deleteVao(quad)
    }

    private companion object {
        const val FLOAT_BYTES = 4
    }
}
