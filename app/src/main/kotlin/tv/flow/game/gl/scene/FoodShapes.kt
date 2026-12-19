package tv.flow.game.gl.scene

import tv.flow.game.gl.Gl
import tv.flow.game.gl.PlaneView
import tv.flow.game.sim.Egg
import tv.flow.game.sim.Food
import tv.flow.game.sim.FoodType
import kotlin.math.abs
import kotlin.math.sin

/** Food and eggs of one plane that can be drawn at once. */
private const val MAX_ITEMS = 320

/** The kind of the egg in the food shader, after the seven `FoodType` ordinals. */
private const val EGG = 7f

/** An egg's half-width in world units; it is 1.35 times as tall. */
private const val EGG_RADIUS = 30f

/**
 * The food of a plane as exact glowing shapes, in one instanced draw: the shader's kind is the
 * `FoodType` ordinal, the egg comes last.
 */
internal class FoodShapes {
    private val pass = QuadPass(
        SceneGlsl.QUAD_VERTEX,
        FoodGlsl.HELPERS + FoodMainGlsl.START + FoodMainGlsl.TRAVEL_AND_BALL + FoodMainGlsl.END,
        MAX_ITEMS,
    )
    private var count = 0

    private fun add(x: Float, y: Float, r: Float, kind: Float, ex: Float, ey: Float, extra: Float) {
        if (count >= MAX_ITEMS) return
        var i = count * SceneGlsl.QUAD_FLOATS
        val data = pass.data
        data[i++] = x
        data[i++] = y
        data[i++] = r
        data[i++] = kind
        data[i++] = ex
        data[i++] = ey
        data[i++] = 0f
        data[i] = extra
        count++
    }

    /** Every food and egg of the plane that lies within `halfWidth` by `halfHeight` of the camera. */
    fun draw(
        gl: Gl, food: List<Food>, eggs: List<Egg>, view: PlaneView, time: Float,
        halfWidth: Float, halfHeight: Float,
    ) {
        count = 0
        val cx = view.cameraX
        val cy = view.cameraY
        for (i in food.indices) {
            val f = food[i]
            val reach = f.r * 4f
            if (abs(f.x - cx) > halfWidth + reach || abs(f.y - cy) > halfHeight + reach) continue
            // a travel cell's flagellum trails behind it: the quad sits a little back and is taller
            val travel = f.type == FoodType.RED || f.type == FoodType.BLUE
            val back = if (f.type == FoodType.RED) 0.95f else if (travel) -0.95f else 0f
            add(f.x, f.y - back * f.r, f.r, f.type.ordinal.toFloat(), 2f, if (travel) 3.3f else 2f, f.dots.toFloat())
        }
        for (i in eggs.indices) {
            val egg = eggs[i]
            if (abs(egg.x - cx) > halfWidth + EGG_RADIUS * 2f || abs(egg.y - cy) > halfHeight + EGG_RADIUS * 2f) continue
            val bob = sin(time * 1.3f + egg.x * 0.011f) * 5f
            add(egg.x, egg.y + bob, EGG_RADIUS, EGG, 2.2f, 2.2f, egg.kind.ordinal.toFloat())
        }
        if (count == 0) return
        pass.ensure(gl)
        gl.use(pass.program)
        pass.view(gl, view, time)
        gl.blendNormal()
        pass.draw(gl, count)
    }

    fun release(gl: Gl) = pass.release(gl)
}
