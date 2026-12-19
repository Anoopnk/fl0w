package tv.flow.game.gl

import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.roundToInt
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState

/** After this many seconds the water's time wraps; its patterns are made to repeat exactly then. */
private const val TIME_WRAP = 300f

/**
 * A frame slower than this, ninety times in a row, makes the picture coarser; one faster than
 * this, three hundred times in a row, makes it fine again.
 */
private const val SLOW_FRAME_NANOS = 20_000_000L
private const val FAST_FRAME_NANOS = 14_000_000L
private const val SLOW_FRAMES = 90
private const val FAST_FRAMES = 300

/** Internal pixels per design pixel at full size, and the share the coarse size has of it. */
private const val FINE = 1f
private const val COARSE = 2f / 3f

/**
 * Draws one frame: the water with its plankton, the planes deepest first and blurred by their
 * distance from the camera, what belongs to no plane, the plankton in front, and then the
 * bloom, the tone curve, the grade, the vignette, the washes of the states and the scaling to
 * the screen. Everything is made again in [onSurfaceCreated], so a lost context costs a frame
 * and leaks nothing. The simulation steps on this thread before each frame (see [GameSurface]).
 */
class GlRenderer(private val surface: GameSurface) : GLSurfaceView.Renderer {
    private var gl: Gl? = null
    private var water: Water? = null
    private var post: Post? = null
    private var painter: ScenePainter? = null
    private val planes = PlaneStack()
    private val state = FrameState()

    private var frameView = FrameView(DESIGN_WIDTH, DESIGN_HEIGHT)

    /** The visible area in design pixels: the design frame scaled to cover the panel. */
    private var designWidth = DESIGN_WIDTH
    private var designHeight = DESIGN_HEIGHT
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var coarse = false
    private var resized = false
    private var slowFrames = 0
    private var fastFrames = 0

    /** Seconds since the first frame: they drive what moves on every screen. */
    private var time = 0f
    private var lastFrameNanos = 0L

    /** TEMPORARY: the probe of the first frames (DebugProbe.kt); removed once the scene is visible. */
    private var probe: DebugProbe? = null

    override fun onSurfaceCreated(unused: GL10, config: EGLConfig) {
        if (surface.failed) return
        try {
            val version = GLES30.glGetString(GLES20.GL_VERSION)
            if (version == null || !version.startsWith("OpenGL ES 3.")) {
                throw IllegalStateException("the context is not OpenGL ES 3.0: $version")
            }
            drop()
            val made = Gl()
            gl = made
            val lastPass = Post(made)
            post = lastPass
            water = Water(made, lastPass.quad)
            // PlaceholderPainter(made) draws plain discs; Scene draws creatures, food and effects.
            painter = tv.flow.game.gl.scene.Scene()
            made.surface(surfaceWidth, surfaceHeight)
            sizeTargets()
        } catch (e: RuntimeException) {
            fail(e)
        }
    }

    override fun onSurfaceChanged(unused: GL10, width: Int, height: Int) {
        if (gl == null) return
        try {
            surfaceWidth = width
            surfaceHeight = height
            // the design frame covers the panel: what sticks out is seen too
            val cover = max(width / DESIGN_WIDTH, height / DESIGN_HEIGHT)
            designWidth = width / cover
            designHeight = height / cover
            frameView = FrameView(designWidth, designHeight)
            planes.design(designWidth, designHeight)
            gl!!.surface(width, height)
            water?.size(designWidth, designHeight)
            sizeTargets()
        } catch (e: RuntimeException) {
            fail(e)
        }
    }

    override fun onDrawFrame(unused: GL10) {
        val g = gl ?: return
        try {
            val started = System.nanoTime()
            tick(started)
            val played = surface.step()
            if (resized) {
                sizeTargets()
                resized = false
            }
            state.advance(played)
            draw(g)
            // The frame is over when the GPU is: that is the time the rule about the size is about.
            GLES30.glFinish()
            measure(System.nanoTime() - started)
        } catch (e: RuntimeException) {
            fail(e)
        }
    }

    /** Feeds the events of the last steps to the painter and to the washes. GL thread. */
    internal fun onEvents(events: List<GameEvent>) {
        painter?.onEvents(events)
        state.onEvents(events)
    }

    /** Forgets everything made for the context: a lost one took it, a kept one gets it deleted. */
    private fun drop() {
        val g = gl ?: return
        try {
            painter?.release(g)
            planes.release()
            water?.release(g)
            post?.release(g)
            g.release()
        } finally {
            painter = null
            water = null
            post = null
            gl = null
        }
    }

    /** The frame could not be made: the context is given up, and the Canvas view is asked for. */
    private fun fail(error: RuntimeException) {
        try {
            drop()
        } catch (e: RuntimeException) {
            // the context that would have taken the deletions is in no state for them
        }
        surface.glFailed(error)
    }

    /**
     * (Re)makes the targets. The whole pipeline renders at most the design frame in pixels,
     * whatever the panel's resolution; a slow frame makes it two thirds of that.
     */
    private fun sizeTargets() {
        val g = gl ?: return
        if (post == null) return
        val panel = minOf(FINE, surfaceWidth / designWidth, surfaceHeight / designHeight)
        val pixelScale = panel * if (coarse) COARSE else FINE
        // multiples of eight, so that every scale of the bloom is exact
        val width = max(8, (designWidth * pixelScale / 8f).roundToInt() * 8)
        val height = max(8, (designHeight * pixelScale / 8f).roundToInt() * 8)
        planes.size(g, width, height, pixelScale)
        post?.size(width, height)
    }

    private fun tick(now: Long) {
        if (lastFrameNanos != 0L) time += ((now - lastFrameNanos) * NANOS_TO_SECONDS).coerceIn(0f, 0.1f)
        lastFrameNanos = now
    }

    /**
     * Section 4 of the design: ninety slow frames in a row make the picture coarser, three
     * hundred fast ones in a row make it fine again.
     */
    private fun measure(nanos: Long) {
        if (!surface.stepping || surface.fixedSize) return
        if (nanos > SLOW_FRAME_NANOS) {
            slowFrames++
            fastFrames = 0
        } else if (nanos < FAST_FRAME_NANOS) {
            fastFrames++
            slowFrames = 0
        } else {
            slowFrames = 0
            fastFrames = 0
        }
        if (!coarse && slowFrames >= SLOW_FRAMES) {
            coarse = true
            resized = true
            slowFrames = 0
        } else if (coarse && fastFrames >= FAST_FRAMES) {
            coarse = false
            resized = true
            fastFrames = 0
        }
    }

    private fun draw(gl: Gl) {
        val game = surface.game
        val water = water ?: return
        val post = post ?: return
        val painter = painter ?: return
        val scene = planes.scene ?: return
        val camera = game.camera

        // 1. the water, then the plankton that lies behind the world
        state.water(game)
        state.washes(game)
        gl.bindTarget(scene)
        gl.blendOff()
        water.draw(gl, state.lightened(TOP_LIGHTER), state.water, time % TIME_WRAP, state.shimmer, state.shafts)
        gl.blendNormal()
        water.drawBack(gl, camera.x, camera.y, time)

        // 2 and 3. the planes, deepest first; the controls screen has water and text only
        val overlay = surface.textOverlay
        overlay.begin(game.state, game.stateTime, state.black)
        if (game.state != GameState.CONTROLS) {
            planes.draw(gl, game, painter, post, overlay, time, state.water)
        }
        // 4. the edge arrows and what belongs to no plane
        gl.blendNormal()
        painter.drawOverlay(gl, game, frameView, time)
        // TEMPORARY probe of the first frames
        val probe = probe ?: DebugProbe().also { probe = it }
        probe.frame(gl, game, scene, surfaceWidth, surfaceHeight, designWidth, designHeight)

        // the plankton in front of the world: the third layer as it is, the nearest blurred like a foreground
        gl.blendNormal()
        water.drawFront(gl, camera.x, camera.y, time)
        val near = post.spare()
        gl.bindTarget(near)
        gl.blendOff()
        gl.clear(0f, 0f, 0f, 0f)
        gl.blendNormal()
        water.drawNear(gl, camera.x, camera.y, time)
        gl.bindTarget(scene)
        water.compositeNear(gl, near.texture)

        // 5. the bloom, the tone, the grade, the vignette, the washes, and out to the screen
        post.bloom(gl, scene.texture)
        post.finish(
            gl, scene.texture, state.water, designWidth / designHeight, state.hurt,
            state.flashRed, state.flashGreen, state.flashBlue, state.flashWeight,
            state.white, state.black, scene.width == surfaceWidth && scene.height == surfaceHeight,
        )
        // TEMPORARY probe of the first frames
        probe.afterFinish(surfaceWidth, surfaceHeight)

        // 6. the text: published for the view to draw when it changed, or while its hint pulses
        if (overlay.end()) overlay.postInvalidate()
    }

    private companion object {
        /** The top of the screen is this much lighter than the bottom. */
        const val TOP_LIGHTER = 1.2f
        const val NANOS_TO_SECONDS = 1f / 1_000_000_000f
    }
}
