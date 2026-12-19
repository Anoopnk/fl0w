package tv.flow.game.gl.scene

import tv.flow.game.sim.BodyPlan
import tv.flow.game.sim.Decoration
import tv.flow.game.sim.Organism
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val MAX_SEGMENTS = 96
/** Segments and decorations one creature can add to its field: a long Predator with fins on every segment. */
private const val MAX_KERNELS = 256
private const val HALF_PI = 1.5707964f
private const val TAU = 6.2831855f

/** Kernel kinds of the field shader. A body kernel adds to the field and to its weight. */
internal const val KERNEL_BODY = 0f
internal const val KERNEL_MEMBRANE = 1f
internal const val KERNEL_WEDGE = 2f
internal const val KERNEL_SPOT = 3f

/** Where a kernel's falloff crosses the threshold, as a fraction of its support. */
private const val CONTOUR = 0.6775f

/**
 * One creature as the scene draws it: its segments placed with the swimming undulation, its
 * colour, and the kernels that make its field. The segments are head first; the kernels are
 * what `CreatureField` splats: every segment, then what its kind adds.
 */
internal class CreatureShape {
    lateinit var o: Organism
    var n = 0
    val px = FloatArray(MAX_SEGMENTS)
    val py = FloatArray(MAX_SEGMENTS)
    val pr = FloatArray(MAX_SEGMENTS)
    val fx = FloatArray(MAX_SEGMENTS)
    val fy = FloatArray(MAX_SEGMENTS)
    val nx = FloatArray(MAX_SEGMENTS)
    val ny = FloatArray(MAX_SEGMENTS)
    var wave = 0f
    var alpha = 1f
    val colour = FloatArray(3)
    val kernels = FloatArray(MAX_KERNELS * SceneGlsl.QUAD_FLOATS)
    var kernelCount = 0
    var left = 0f
    var top = 0f
    var right = 0f
    var bottom = 0f

    /** Places the segments. False when there is nothing to draw. */
    fun pose(organism: Organism, time: Float, dt: Float, simulated: Boolean, colours: BodyColours): Boolean {
        o = organism
        val segments = organism.segments
        if (!organism.alive || segments.isEmpty()) return false
        n = min(segments.size, MAX_SEGMENTS)
        val cruise = organism.cruiseSpeed()
        val pace = if (cruise > 0f) min(organism.speed / cruise, 1.5f) else 0f
        val amplitude = 0.22f * (0.25f + 0.75f * pace)
        wave = if (simulated) organism.wavePhase else time + organism.id * 1.3f
        for (i in 0 until n) {
            val segment = segments[i]
            val normal = (if (i == 0) organism.angle else segment.dir) + HALF_PI
            val cx = cos(normal)
            val cy = sin(normal)
            val offset = sin(wave - 0.7f * i) * segment.r * amplitude
            px[i] = segment.x + cx * offset
            py[i] = segment.y + cy * offset
            pr[i] = segment.r
            nx[i] = cx
            ny[i] = cy
            fx[i] = -cy
            fy[i] = cx
        }
        colours.colour(organism, dt, colour, 0)
        val blink = organism.isPlayer && organism.invulnerable > 0f && sin(time * TAU * 4f) > 0f
        alpha = (if (organism.cloaked) 0.25f else 1f) * (if (blink) 0.4f else 1f)
        return true
    }

    private fun kernel(kind: Float, x: Float, y: Float, vx: Float, vy: Float, rot: Float, extra: Float) {
        if (kernelCount >= MAX_KERNELS) return
        val sx = vx / CONTOUR
        val sy = vy / CONTOUR
        var i = kernelCount * SceneGlsl.QUAD_FLOATS
        val d = kernels
        d[i++] = x
        d[i++] = y
        d[i++] = 1f
        d[i++] = kind
        d[i++] = sx
        d[i++] = sy
        d[i++] = rot
        d[i] = extra
        kernelCount++
        val c = abs(cos(rot))
        val s = abs(sin(rot))
        val ex = c * sx + s * sy
        val ey = s * sx + c * sy
        left = min(left, x - ex)
        right = max(right, x + ex)
        top = min(top, y - ey)
        bottom = max(bottom, y + ey)
    }

    /**
     * Makes the field's kernels and the box they fill. `thin` is the least width, in world
     * units, that a spike can have and still be seen. The segments come first, in order.
     */
    fun field(time: Float, thin: Float, transitAt: Int, transitAmount: Float) {
        kernelCount = 0
        left = Float.MAX_VALUE
        top = Float.MAX_VALUE
        right = -Float.MAX_VALUE
        bottom = -Float.MAX_VALUE
        val plan = o.bodyPlan
        val puffer = plan == BodyPlan.PUFFER
        val swell = 1f + 0.45f * o.puff
        // the core is a smaller share of a big creature's body, a bigger one of a small creature's
        val core = (28f / pr[0]).pow(0.35f).coerceIn(0.55f, 1.3f)
        for (i in 0 until n) {
            // a jellyfish's thin segments are its tentacles, drawn as lines
            if (plan == BodyPlan.JELLY && i > 0) continue
            // the food in transit swells the segment it is in
            val bulge = if (i == transitAt) 1f + 0.14f * transitAmount else 1f
            val r = pr[i] * bulge * (if (puffer && i == 0) swell else 1f)
            kernel(KERNEL_BODY, px[i], py[i], r, r, 0f, core)
        }
        val deco = o.decorations
        val hx = px[0]
        val hy = py[0]
        val r = pr[0]
        val fx0 = fx[0]
        val fy0 = fy[0]
        val nx0 = nx[0]
        val ny0 = ny[0]
        val angle = o.angle
        if (plan == BodyPlan.JELLY) {
            // the bell: a dome round the head, two lobes at its sides, pulsing; a round mouth
            val pulse = 1f + 0.08f * sin(time * 2.6f + o.id * 0.7f)
            val bell = r * 1.1f * pulse
            kernel(KERNEL_MEMBRANE, hx - fx0 * bell * 0.15f, hy - fy0 * bell * 0.15f, bell * 1.3f, bell * 1.25f, angle, 0f)
            kernel(KERNEL_MEMBRANE, hx + nx0 * bell * 1.0f, hy + ny0 * bell * 1.0f, bell * 0.75f, bell * 0.75f, angle, 0f)
            kernel(KERNEL_MEMBRANE, hx - nx0 * bell * 1.0f, hy - ny0 * bell * 1.0f, bell * 0.75f, bell * 0.75f, angle, 0f)
            // the spin widens the mouth
            val widen = if (o.abilityTime > 0f) 1.6f else 1f
            if (o.mouthOpen > 0.01f) kernel(KERNEL_SPOT, hx, hy, r, r, angle, o.mouthOpen * widen)
        } else if (puffer) {
            if (o.mouthOpen > 0.01f) kernel(KERNEL_SPOT, hx, hy, r, r, angle, o.mouthOpen)
            if (o.puff > 0.01f) {
                // sixteen spikes that grow as it puffs
                val radius = r * swell
                val spike = radius * (0.2f + 0.9f * o.puff)
                val width = max(radius * 0.07f, thin)
                for (k in 0 until 16) {
                    val a = k * TAU / 16f + o.id * 0.4f
                    val c = cos(a)
                    val s = sin(a)
                    val reach = radius * 0.78f + spike * 0.5f
                    kernel(KERNEL_MEMBRANE, hx + c * reach, hy + s * reach, spike * 0.5f, width, a, 0f)
                }
            }
        } else {
            if (plan == BodyPlan.MANTA) {
                // the pointed mouth
                kernel(KERNEL_MEMBRANE, hx + fx0 * r * 0.72f, hy + fy0 * r * 0.72f, r * 0.62f, r * 0.3f, angle, 0f)
            } else if (o.mouthOpen > 0.01f) {
                kernel(KERNEL_WEDGE, hx, hy, r * 1.12f, r * 1.12f, angle, o.mouthOpen)
            }
            trim(deco)
        }
    }

    /** Fins on the first segments, wings that beat, small wings on evolved segments: all membranes. */
    private fun trim(deco: Set<Decoration>) {
        val wings = Decoration.WINGS in deco
        val finned = Decoration.FINS in deco
        val segments = o.segments
        for (i in 1 until n) {
            val stage = segments[i].stage
            val r = pr[i]
            if ((finned || stage >= 3) && (i <= 3 || stage >= 3)) {
                val sweep = 0.6f + 0.2f * sin(wave - 0.7f * i)
                for (side in -1..1 step 2) {
                    kernel(
                        KERNEL_MEMBRANE,
                        px[i] + nx[i] * side * r * 0.62f - fx[i] * r * 0.12f,
                        py[i] + ny[i] * side * r * 0.62f - fy[i] * r * 0.12f,
                        r * 0.8f, r * 0.4f, segments[i].dir + side * (HALF_PI + sweep), 0f,
                    )
                }
            }
            val small = stage >= 4 && !wings
            if ((wings && i <= 3) || small) {
                val beat = sin(wave - 0.7f * i)
                val length = r * 3f * (0.84f + 0.16f * beat) * (if (small) 0.6f else 1f)
                for (side in -1..1 step 2) {
                    val a = segments[i].dir + side * (HALF_PI + 0.22f * beat)
                    val out = length * 0.5f - r * 0.3f
                    kernel(
                        KERNEL_MEMBRANE,
                        px[i] + cos(a) * out, py[i] + sin(a) * out,
                        length * 0.48f, r * (if (small) 0.6f else 1.0f), a, 0f,
                    )
                }
            }
        }
    }
}
