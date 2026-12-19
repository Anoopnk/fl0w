package tv.flow.game.gl

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.Game
import tv.flow.game.sim.Plane
import tv.flow.game.sim.Tuning

/** Planes are drawn from this far above the camera to this far below it. */
private const val NEAR = -1.2f
private const val FAR = 1.5f

/** A plane this close to the camera's depth is the one the camera is on. */
private const val NEAR_ENOUGH = 0.25f

/** The blur of a plane one level from the camera, in design pixels; a plane blurred less is drawn sharp. */
private const val BLUR_RADIUS = 10f
private const val SHARP_BELOW = 1f

/** How far the colour of a plane one level below is pushed towards the colour of the water. */
private const val TINT_BELOW = 0.4f

/** The credit text of a line ends here in world units; its size is in design pixels. */
private const val CREDIT_TEXT_X = 110f
private const val CREDIT_TEXT_SIZE = 36f

/**
 * The frame as the pipeline makes it before the bloom, and the planes of water in depth. Each
 * plane is drawn alone into a layer of half the size, blurred in proportion to its distance
 * from the camera and laid over the scene; the one the camera is on goes straight into it.
 * GL thread only.
 */
internal class PlaneStack {
    /** The water and every plane, before the bloom. */
    var scene: Target? = null
        private set
    private var layer: Target? = null
    private var blurA: Target? = null
    private var blurB: Target? = null

    private var view = PlaneView(1f, 0f, 0f, 1f, 0f, 0f, DESIGN_WIDTH, DESIGN_HEIGHT)

    /** Internal pixels per design pixel. */
    private var pixelScale = 1f

    /** The visible area in design pixels: the design frame scaled to cover the panel. */
    fun design(designWidth: Float, designHeight: Float) {
        view = PlaneView(1f, 0f, 0f, 1f, 0f, 0f, designWidth, designHeight)
    }

    /** (Re)makes the targets for a frame of `width` by `height` internal pixels; the old ones are released. */
    fun size(gl: Gl, width: Int, height: Int, pixelScale: Float) {
        release()
        this.pixelScale = pixelScale
        scene = gl.target(width, height, true)
        layer = gl.target(width / 2, height / 2, true)
        blurA = gl.target(width / 2, height / 2, true)
        blurB = gl.target(width / 2, height / 2, true)
    }

    fun release() {
        scene?.release()
        layer?.release()
        blurA?.release()
        blurB?.release()
        scene = null
        layer = null
        blurA = null
        blurB = null
    }

    /** Draws every plane near the camera, deepest first, into the scene; `water` is its colour, opaque ARGB. */
    fun draw(gl: Gl, game: Game, painter: ScenePainter, post: Post, overlay: OverlayView, time: Float, water: Int) {
        val scene = scene ?: return
        val planes = game.planes
        val cameraDepth = game.cameraDepth
        val camera = game.camera
        val nearest = nearest(planes, cameraDepth)
        val view = view
        view.cameraX = camera.x
        view.cameraY = camera.y
        for (i in planes.indices) {
            val plane = planes[i]
            val d = plane.depth - cameraDepth
            if (d < NEAR || d > FAR) continue
            view.scale = 600f / (600f + 300f * d)
            view.alpha = alphaOf(d, i == nearest)
            if (view.alpha <= 0f) continue
            val radius = BLUR_RADIUS * min(abs(d), 1f)
            credits(game, plane, view, radius, overlay)
            if (radius < SHARP_BELOW) {
                gl.bindTarget(scene)
                gl.blendNormal()
                painter.drawPlane(gl, game, plane, view, time)
            } else {
                blurred(
                    gl, game, plane, view, radius, if (d > 0f) TINT_BELOW * min(d, 1f) else 0f, water, scene,
                    painter, post, time,
                )
            }
        }
    }

    /**
     * A plane out of focus: drawn alone at half size, blurred there by a Gaussian of `radius`
     * design pixels, its colour pushed towards the water, and laid over the scene.
     */
    private fun blurred(
        gl: Gl, game: Game, plane: Plane, view: PlaneView, radius: Float, tint: Float, water: Int,
        scene: Target, painter: ScenePainter, post: Post, time: Float,
    ) {
        val layer = layer ?: return
        val first = blurA ?: return
        val second = blurB ?: return
        gl.bindTarget(layer)
        gl.blendOff()
        gl.clear(0f, 0f, 0f, 0f)
        gl.blendNormal()
        painter.drawPlane(gl, game, plane, view, time)
        // the deviation of the Gaussian is half the radius, counted in texels of the half-size targets
        val step = radius * pixelScale / 6.55f
        gl.bindTarget(first)
        post.blur(gl, layer.texture, layer.width, layer.height, 1f, 0f, step)
        gl.bindTarget(second)
        post.blur(gl, first.texture, first.width, first.height, 0f, 1f, step)
        gl.bindTarget(scene)
        gl.blendNormal()
        post.composePlane(gl, second.texture, water, tint)
    }

    /**
     * How much of a plane shows: all of the one the camera is on, below it less over a level and
     * a half, above it less over one.
     */
    private fun alphaOf(d: Float, nearest: Boolean): Float = when {
        nearest -> 1f
        d >= 1f -> max(0f, 0.35f * (1f - (d - 1f) * 2f))
        d >= 0f -> 1f - 0.65f * d
        else -> 1f + d
    }

    /** Index of the plane the camera is practically on, or −1 while the camera is between two. */
    private fun nearest(planes: List<Plane>, cameraDepth: Float): Int {
        var best = -1
        var bestDistance = 0f
        for (i in planes.indices) {
            val distance = abs(planes[i].depth - cameraDepth)
            if (distance > NEAR_ENOUGH) continue
            if (best < 0 || distance < bestDistance) {
                best = i
                bestDistance = distance
            }
        }
        return best
    }

    /** Tells the overlay where the credit lines of the plane lie and how much of them shows. */
    private fun credits(game: Game, plane: Plane, view: PlaneView, blur: Float, overlay: OverlayView) {
        val lines = plane.creditLines
        if (lines <= 0) return
        val food = plane.food
        val first = plane.levelIndex * lines
        val below = game.cameraDepth < plane.depth
        for (i in 0 until lines) {
            var eaten = true
            for (j in food.indices) {
                val f = food[j]
                if (f.type == FoodType.CREDIT && f.line == i) {
                    eaten = false
                    break
                }
            }
            // on a plane below the text is drawn at 0.4: the current level's text comes first
            val strength = if (below) 0.4f else if (eaten) 0.22f else 0.9f
            val x = view.designWidth * 0.5f + (CREDIT_TEXT_X - view.cameraX) * view.scale + view.offsetX
            val y = view.designHeight * 0.5f +
                ((i - 1.5f) * Tuning.CREDIT_LINE_GAP - view.cameraY) * view.scale + view.offsetY
            overlay.credit(first + i, x, y, CREDIT_TEXT_SIZE * view.scale, strength * view.alpha, blur)
        }
    }
}
