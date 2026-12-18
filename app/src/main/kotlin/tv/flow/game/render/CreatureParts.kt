package tv.flow.game.render

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import tv.flow.game.sim.Decoration
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * The parts of a creature's body, each drawn for the organism that [CreatureRenderer] holds:
 * cilia, fins, wings, the head and mouth, the Electric Eel's spots, jellyfish, puffer fish.
 */
internal object CreatureParts {
    private val path = Path()
    private val oval = RectF()

    /** Length of the three cilia on each side, as a fraction of the segment's radius. */
    private val CILIA_LENGTH = floatArrayOf(0.4f, 0.55f, 0.45f)

    private fun fins(r: CreatureRenderer, canvas: Canvas, i: Int) {
        val radius = r.pr[i]
        val dir = r.o.segments[i].dir
        for (side in -1..1 step 2) {
            val angle = dir + side * (HALF_PI + 0.6f) + side * 0.2f * sin(r.wave - 0.7f * i)
            val x = r.px[i] + r.nx[i] * side * radius * 0.55f
            val y = r.py[i] + r.ny[i] * side * radius * 0.55f
            r.paints.blitRotated(
                canvas, r.sprites.fin(r.colour), x, y, radius * 1.5f, radius * 0.95f,
                angle * RAD_TO_DEG, 5.1f, 32f, 0.6f * r.alpha,
            )
        }
    }

    /** Fins on segments 1-3 (on any evolved segment from stage 3); wings on 1-3, small ones from stage 4. */
    fun underBody(r: CreatureRenderer, canvas: Canvas) {
        val deco = r.o.decorations
        val wings = Decoration.WINGS in deco
        val finned = Decoration.FINS in deco
        for (i in r.n - 1 downTo 1) {
            val segment = r.o.segments[i]
            val radius = r.pr[i]
            val dir = segment.dir
            if ((finned || segment.stage >= 3) && (i <= 3 || segment.stage >= 3)) fins(r, canvas, i)
            val small = segment.stage >= 4 && !wings
            if ((wings && i <= 3) || small) {
                val beat = sin(r.wave - 0.7f * i)
                val extent = radius * 3f * (0.84f + 0.16f * beat) * (if (small) 0.6f else 1f)
                for (side in -1..1 step 2) {
                    r.paints.blitRotated(
                        canvas, r.sprites.wing(r.colour), r.px[i], r.py[i], extent * 0.92f, radius * 2.2f,
                        (dir + side * (HALF_PI + 0.22f * beat)) * RAD_TO_DEG, 0f, 64f, 0.9f * r.alpha,
                    )
                }
            }
        }
    }

    /**
     * Three short hairs per side of every segment but the head, standing out from the spine with
     * a slight backward sweep; a wave travels along the body. Longer from stage 2.
     */
    fun cilia(r: CreatureRenderer, canvas: Canvas) {
        path.reset()
        for (i in 1 until r.n) {
            val segment = r.o.segments[i]
            val dir = segment.dir
            val radius = r.pr[i]
            val grow = if (segment.stage >= 2) 1.4f else 1f
            for (side in -1..1 step 2) {
                for (k in 0 until 3) {
                    val root = dir + side * (HALF_PI + (k - 1) * 0.5f)
                    val hair = root + side * (0.28f + 0.3f * sin(r.wave - 0.7f * i + k * 0.7f))
                    val length = radius * CILIA_LENGTH[k] * grow
                    val rootX = r.px[i] + cos(root) * radius * 0.8f
                    val rootY = r.py[i] + sin(root) * radius * 0.8f
                    path.moveTo(rootX, rootY)
                    path.lineTo(rootX + cos(hair) * length, rootY + sin(hair) * length)
                }
            }
        }
        r.paints.strokeColor(0.5f * r.alpha, r.colour)
        r.paints.stroke.strokeWidth = max(0.9f, 0.07f * r.pr[1])
        canvas.drawPath(path, r.paints.stroke)
    }

    /** The head: a dark wedge where the mouth opens, then two soft lobes; a pointed mouth for the manta. */
    fun head(r: CreatureRenderer, canvas: Canvas, pointed: Boolean) {
        val radius = r.pr[0]
        val mouth = r.o.mouthOpen
        val lateral = 0.45f * radius
        val lobe = radius * 0.8f * 2.6f * r.paints.softScale()
        val alpha = r.alpha * (1f - 0.3f * r.paints.soft)
        canvas.save()
        canvas.translate(r.px[0], r.py[0])
        canvas.rotate(r.o.angle * RAD_TO_DEG)
        if (pointed) {
            r.paints.blitRotated(canvas, r.sprites.fin(r.colour), radius * 0.5f, 0f, radius * 1.25f, radius * 0.9f, 0f, 5.1f, 32f, 0.85f * r.alpha)
        }
        if (Decoration.BARBS in r.o.decorations && mouth > 0.05f) {
            // three short barbs on each side of a Predator's mouth
            path.reset()
            for (side in -1..1 step 2) {
                for (k in 0 until 3) {
                    val angle = side * (0.55f + 0.4f * k)
                    path.moveTo(cos(angle) * radius * 0.7f, sin(angle) * radius * 0.7f)
                    path.lineTo(cos(angle) * radius * 1.2f, sin(angle) * radius * 1.2f)
                }
            }
            r.paints.strokeColor(0.7f * r.alpha, r.colour)
            r.paints.stroke.strokeWidth = radius * 0.07f
            canvas.drawPath(path, r.paints.stroke)
        }
        if (mouth > 0f) {
            // the wedge shows only inside the head: clip it to the two lobes
            canvas.save()
            path.reset()
            path.addCircle(0f, -lateral, radius * 0.8f, Path.Direction.CW)
            path.addCircle(0f, lateral, radius * 0.8f, Path.Direction.CW)
            canvas.clipPath(path)
            r.paints.fillColor(0.6f * r.alpha, r.waterColor)
            val reach = radius * 1.05f
            oval.set(-reach, -reach, reach, reach)
            val degrees = (0.5f + 0.35f * mouth) * RAD_TO_DEG
            canvas.drawArc(oval, -degrees, 2f * degrees, true, r.paints.fill)
            canvas.restore()
        }
        r.paints.blit(canvas, r.circle, 0f, -lateral, lobe, lobe, alpha)
        r.paints.blit(canvas, r.circle, 0f, lateral, lobe, lobe, alpha)
        canvas.restore()
    }

    /** Up to six yellow disks along the Electric Eel, as many lit as there are charges; they stay clear when cloaked. */
    fun spots(r: CreatureRenderer, canvas: Canvas) {
        for (k in 0 until 6) {
            val index = if (r.n < 2) 0 else 1 + (k * (r.n - 2) / 5f + 0.5f).toInt()
            val radius = r.pr[index] * 0.2f
            val lit = k < r.o.charges
            if (lit) {
                r.paints.additive()
                val extent = radius * 6f
                r.paints.blit(canvas, r.sprites.aura(SPOT_TINT), r.px[index], r.py[index], extent, extent, 0.6f)
                r.paints.normal()
            }
            r.disk(canvas, r.px[index], r.py[index], radius, if (lit) SPOT_TINT else DIM_TINT, if (lit) 0.95f else 0.5f)
        }
    }

    /** The mouth of a jellyfish or a puffer fish: a soft dark spot that opens. */
    private fun mouthSpot(r: CreatureRenderer, canvas: Canvas, radius: Float) {
        val mouth = r.o.mouthOpen
        if (mouth <= 0f || r.paints.softOnly) return
        val size = radius * 0.42f * (0.4f + 0.6f * mouth) * 2f
        r.paints.blit(canvas, r.sprites.dot(r.waterColor), 0f, 0f, size, size, 0.75f * mouth * r.alpha)
    }

    /** A bell of 2.2 × radius around the head, its health circle on the rim; the thin segments are five tentacles. */
    fun jelly(r: CreatureRenderer, canvas: Canvas) {
        val o = r.o
        val segments = o.segments
        val hx = r.px[0]
        val hy = r.py[0]
        val radius = r.pr[0]
        val pulse = 1f + 0.08f * sin(r.time * 2.6f + o.id * 0.7f)
        var reach = 0f
        for (i in 1 until r.n) {
            reach += hypot(segments[i].x - segments[i - 1].x, segments[i].y - segments[i - 1].y)
        }
        val ca = cos(o.angle + PI.toFloat())
        val sa = sin(o.angle + PI.toFloat())
        val nx = -sa
        val ny = ca
        val length = reach + radius * 0.6f
        val bell = radius * 1.1f * pulse
        path.reset()
        for (j in 0 until 5) {
            val root = (j - 2) * 0.3f * radius
            path.moveTo(hx + nx * root * 0.7f + ca * bell * 0.6f, hy + ny * root * 0.7f + sa * bell * 0.6f)
            for (k in 1..10) {
                val f = k / 10f
                val lateral = root * (1f + 0.9f * f) + sin(f * 4.2f - r.time * 2.6f + j * 1.3f) * radius * 0.32f * f
                val along = bell * 0.6f + length * f
                path.lineTo(hx + ca * along + nx * lateral, hy + sa * along + ny * lateral)
            }
        }
        r.paints.strokeColor(0.55f * r.alpha, r.colour)
        r.paints.stroke.strokeWidth = max(0.9f, 0.05f * radius)
        canvas.drawPath(path, r.paints.stroke)
        canvas.save()
        canvas.translate(hx, hy)
        canvas.rotate(o.angle * RAD_TO_DEG)
        r.paints.additive()
        r.halo(canvas, 0f, 0f, bell, 0.2f * r.alpha)
        r.paints.normal()
        r.bodyCircle(canvas, 0f, bell * 0.06f, bell * 0.92f)
        r.bodyCircle(canvas, -bell * 0.6f, bell * 0.28f, bell * 0.58f)
        r.bodyCircle(canvas, bell * 0.6f, bell * 0.28f, bell * 0.58f)
        mouthSpot(r, canvas, radius)
        canvas.restore()
        if (segments[0].hasCircle) {
            r.healthCircle(
                canvas, hx + cos(o.angle) * bell * 0.7f, hy + sin(o.angle) * bell * 0.7f,
                radius * 0.55f, segments[0].circleLit, r.alpha,
            )
        }
        for (i in 1 until r.n) {
            val segment = segments[i]
            if (segment.hasCircle || segment.dots > 0 || (o.dotsInTransit > 0 && o.transitIndex == i)) {
                r.segmentDetail(canvas, i)
            }
        }
    }

    /** One sphere; the spikes grow with `puff`. */
    fun puffer(r: CreatureRenderer, canvas: Canvas) {
        val o = r.o
        val base = r.pr[0]
        val radius = base * (1f + 0.45f * o.puff)
        if (o.puff > 0.01f) {
            path.reset()
            val spike = radius * (0.2f + 0.9f * o.puff)
            for (k in 0 until 16) {
                val angle = k * TAU / 16f + o.id * 0.4f
                path.moveTo(r.px[0] + cos(angle) * radius * 0.8f, r.py[0] + sin(angle) * radius * 0.8f)
                path.lineTo(
                    r.px[0] + cos(angle) * (radius * 0.8f + spike),
                    r.py[0] + sin(angle) * (radius * 0.8f + spike),
                )
            }
            r.paints.strokeColor(0.55f * r.alpha, r.colour)
            r.paints.stroke.strokeWidth = max(0.8f, 0.05f * base)
            canvas.drawPath(path, r.paints.stroke)
        }
        r.paints.additive()
        r.halo(canvas, r.px[0], r.py[0], radius, 0.16f * r.alpha)
        if (r.n > 1) r.halo(canvas, r.px[1], r.py[1], r.pr[1], 0.16f * r.alpha)
        r.paints.normal()
        if (r.n > 1) r.bodyCircle(canvas, r.px[1], r.py[1], r.pr[1])
        r.bodyCircle(canvas, r.px[0], r.py[0], radius)
        canvas.save()
        canvas.translate(r.px[0], r.py[0])
        mouthSpot(r, canvas, base)
        canvas.restore()
        r.segmentDetail(canvas, 0)
        if (r.n > 1) r.segmentDetail(canvas, 1)
    }
}
