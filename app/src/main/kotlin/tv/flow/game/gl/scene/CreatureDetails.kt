package tv.flow.game.gl.scene

import tv.flow.game.sim.BodyPlan
import tv.flow.game.sim.Decoration
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAU = 6.2831855f
private const val HALF_PI = 1.5707964f

/** Length of the three cilia on each side, as a fraction of the segment's radius. */
private val CILIA_LENGTH = floatArrayOf(0.4f, 0.55f, 0.45f)

/** Puts one quad instance into `data` after `count` others; the count when it would not fit. */
internal fun putQuad(
    data: FloatArray, count: Int,
    x: Float, y: Float, r: Float, kind: Float, ex: Float, ey: Float, rot: Float, extra: Float,
): Int {
    if (count >= data.size / SceneGlsl.QUAD_FLOATS) return count
    var i = count * SceneGlsl.QUAD_FLOATS
    data[i++] = x
    data[i++] = y
    data[i++] = r
    data[i++] = kind
    data[i++] = ex
    data[i++] = ey
    data[i++] = rot
    data[i] = extra
    return count + 1
}

/**
 * What lies on the body: the light of food in transit, a nucleus on every segment, the stored
 * food as points, the health circles, the Electric Eel's spots. Returns how many there are.
 */
internal fun detailInstances(
    shape: CreatureShape, time: Float, data: FloatArray,
    transitAt: Int, transitX: Float, transitY: Float, transitGold: Boolean,
): Int {
    var count = 0
    val o = shape.o
    val jelly = o.bodyPlan == BodyPlan.JELLY
    val headR = shape.pr[0]
    val pulse = 1f + 0.08f * sin(time * 2.6f + o.id * 0.7f)
    val bell = headR * 1.1f * pulse
    if (transitAt >= 0) {
        count = putQuad(data, count, transitX, transitY, shape.pr[transitAt] * 1.15f, 4f, 2.2f, 2.2f, 0f, if (transitGold) 1f else 0f)
    }
    for (i in 0 until shape.n) {
        val segment = o.segments[i]
        val r = shape.pr[i]
        val x = shape.px[i]
        val y = shape.py[i]
        // a jellyfish's thin segments are its tentacles: only what they carry is shown
        if (!(jelly && i > 0)) {
            count = putQuad(data, count, x, y, r, 0f, 0.95f, 0.95f, 0f, if (segment.stage >= 4) 1f else 0f)
        }
        val dots = min(segment.dots, 5)
        for (k in 0 until dots) {
            val angle = k * TAU / dots - HALF_PI
            count = putQuad(data, count, x + cos(angle) * r * 0.4f, y + sin(angle) * r * 0.4f, r * 0.2f, 1f, 2.2f, 2.2f, 0f, 0f)
        }
        if (segment.hasCircle) {
            // the bell's circle sits on its rim, ahead of the head
            var cx = x
            var cy = y
            var cr = r * 0.6f
            if (jelly && i == 0) {
                cx = x + shape.fx[0] * bell * 0.7f
                cy = y + shape.fy[0] * bell * 0.7f
                cr = r * 0.55f
            }
            if (segment.circleLit) {
                count = putQuad(data, count, cx, cy, cr, 2f, 2.6f, 2.6f, 0f, o.id * 1.3f + i)
            } else {
                count = putQuad(data, count, cx, cy, cr, 3f, 1.4f, 1.4f, 0f, 0f)
            }
        }
    }
    if (Decoration.SPOTS in o.decorations) {
        val n = shape.n
        for (k in 0 until 6) {
            val index = if (n < 2) 0 else 1 + (k * (n - 2) / 5f + 0.5f).toInt()
            val lit = k < o.charges
            val reach = if (lit) 3.4f else 1.3f
            count = putQuad(data, count, shape.px[index], shape.py[index], shape.pr[index] * 0.2f, 5f, reach, reach, 0f, if (lit) 1f else 0f)
        }
    }
    return count
}

/** Three cilia on each side of every segment but the head; five tentacles; the Predator's barbs. */
internal fun strokeInstances(shape: CreatureShape, time: Float, data: FloatArray): Int {
    var count = 0
    val o = shape.o
    val headR = shape.pr[0]
    val hx = shape.px[0]
    val hy = shape.py[0]
    if (Decoration.CILIA in o.decorations) {
        for (i in 1 until shape.n) {
            val segment = o.segments[i]
            val radius = shape.pr[i]
            val grow = if (segment.stage >= 2) 1.4f else 1f
            val width = max(1.5f, 0.06f * radius)
            for (side in -1..1 step 2) {
                for (k in 0 until 3) {
                    val root = segment.dir + side * (HALF_PI + (k - 1) * 0.5f)
                    val length = radius * CILIA_LENGTH[k] * grow
                    count = putQuad(
                        data, count,
                        shape.px[i] + cos(root) * radius * 0.8f, shape.py[i] + sin(root) * radius * 0.8f,
                        length, width, root + side * 0.28f, -0.7f * i + k * 0.7f, side * 0.3f, 0f,
                    )
                }
            }
        }
    }
    if (o.bodyPlan == BodyPlan.JELLY) {
        // five lines that trail behind the bell, each a chain of short strokes
        val pulse = 1f + 0.08f * sin(time * 2.6f + o.id * 0.7f)
        val bell = headR * 1.1f * pulse
        val length = o.reach() + headR * 0.6f
        val width = max(1.6f, 0.05f * headR)
        for (j in 0 until 5) {
            val root = (j - 2) * 0.3f * headR
            var ax = 0f
            var ay = 0f
            for (k in 0..10) {
                val f = k * 0.1f
                val lateral = root * (1f + 0.9f * f) + sin(f * 4.2f - time * 2.6f + j * 1.3f) * headR * 0.32f * f
                val along = bell * 0.6f + length * f
                val bx = hx - shape.fx[0] * along + shape.nx[0] * lateral
                val by = hy - shape.fy[0] * along + shape.ny[0] * lateral
                if (k > 0) {
                    val dx = bx - ax
                    val dy = by - ay
                    count = putQuad(data, count, ax, ay, sqrt(dx * dx + dy * dy), width * (1f - 0.06f * k), atan2(dy, dx), 0f, 0f, 0f)
                }
                ax = bx
                ay = by
            }
        }
    }
    if (Decoration.BARBS in o.decorations && o.mouthOpen > 0.05f) {
        // three short barbs on each side of the mouth
        val width = max(1.6f, 0.055f * headR)
        for (side in -1..1 step 2) {
            for (k in 0 until 3) {
                val a = o.angle + side * (0.55f + 0.4f * k)
                count = putQuad(data, count, hx + cos(a) * headR * 0.72f, hy + sin(a) * headR * 0.72f, headR * 0.5f, width, a, 0f, 0f, 0f)
            }
        }
    }
    return count
}
