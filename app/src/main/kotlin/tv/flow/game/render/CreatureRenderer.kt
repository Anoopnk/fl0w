package tv.flow.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import tv.flow.game.sim.BodyPlan
import tv.flow.game.sim.CreatureKind
import tv.flow.game.sim.Decoration
import tv.flow.game.sim.Organism
import tv.flow.game.sim.Status
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal const val TAU = 6.2831855f
internal const val HALF_PI = 1.5707963f
internal const val RAD_TO_DEG = 57.29578f

/** Creatures are white; these tints show their state. */
internal const val WHITE = 0xF4FBFF
internal const val LIT_TINT = 0xCFF3FF
internal const val DIM_TINT = 0x445566
internal const val GOLD_TINT = 0xFFD36A
internal const val WARM_TINT = 0xFFA85A
internal const val SPOT_TINT = 0xFFE24A

/** The tint of each status, by ordinal; normal stays white. */
private val STATUS_TINT = intArrayOf(WHITE, 0x00BFFF, 0xFF4C44, 0xFFE24A)
private const val STATUS_MASK = 255
private const val MAX_SEGMENTS = 96
private const val MAX_CREATURES = 512

/** The colour a creature's white warms to as it evolves. */
internal fun kindTint(kind: CreatureKind): Int = when (kind) {
    CreatureKind.SNAKE -> 0x9FD8FF
    CreatureKind.JELLYFISH -> 0xFFB0C8
    CreatureKind.MANTA -> 0x9FFFE0
    CreatureKind.ELECTRIC_EEL -> 0xF2FF8A
    CreatureKind.PREDATOR -> 0xFF8AA0
    else -> WHITE
}

/**
 * Draws the creatures: bodies by plan, the status tint, health circles, stored dots and the
 * light of food in transit. Computer creatures come largest first, the player last.
 * The parts of the body are drawn by [CreatureParts].
 */
internal class CreatureRenderer(val sprites: Sprites, val paints: Paints) {
    val px = FloatArray(MAX_SEGMENTS)
    val py = FloatArray(MAX_SEGMENTS)
    val nx = FloatArray(MAX_SEGMENTS)
    val ny = FloatArray(MAX_SEGMENTS)
    val pr = FloatArray(MAX_SEGMENTS)
    private val order = IntArray(MAX_CREATURES)

    // The status tint of every organism, eased over 0.66 s: by id, without boxing.
    private val statusOf = IntArray(STATUS_MASK + 1)
    private val blendValue = FloatArray(STATUS_MASK + 1)

    // The organism being drawn.
    var n = 0
    lateinit var o: Organism
    var circle: Bitmap = sprites.circle(WHITE)
    var haloSprite: Bitmap = sprites.aura(WHITE)
    var colour = WHITE
    var alpha = 1f
    var wave = 0f
    var time = 0f
    var waterColor = 0
    var cilia = true

    /** One colour, warmed by evolution, tinted by the status. */
    private fun bodyColour(delta: Float): Int {
        var stageSum = 0
        for (i in 0 until n) stageSum += o.segments[i].stage
        val base = blend(WHITE, kindTint(o.kind), min(1f, stageSum / 40f))
        val slot = o.id and STATUS_MASK
        val target = if (o.status == Status.NORMAL) 0f else 1f
        if (target > 0f) statusOf[slot] = o.status.ordinal
        var value = blendValue[slot]
        value += max(-delta / 0.66f, min(delta / 0.66f, target - value))
        blendValue[slot] = value
        return blend(base, STATUS_TINT[statusOf[slot]], (value * 12f).toInt() / 12f)
    }

    private fun start(organism: Organism, delta: Float, simulated: Boolean) {
        o = organism
        val segments = organism.segments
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
            nx[i] = cx
            ny[i] = cy
            pr[i] = segment.r
        }
        colour = bodyColour(delta)
        circle = sprites.circle(colour)
        haloSprite = sprites.aura(colour)
        val blink = organism.isPlayer && organism.invulnerable > 0f && sin(time * TAU * 4f) > 0f
        alpha = (if (organism.cloaked) 0.25f else 1f) * (if (blink) 0.4f else 1f)
    }

    /** `player` is drawn after the creatures of its plane; `delta` eases the status tint. */
    fun draw(
        canvas: Canvas, creatures: List<Organism>, player: Organism?,
        time: Float, delta: Float, simulated: Boolean, waterColor: Int, cilia: Boolean,
        cameraX: Float, cameraY: Float, halfWidth: Float, halfHeight: Float,
    ) {
        this.time = time
        this.waterColor = waterColor
        this.cilia = cilia
        val count = min(creatures.size, MAX_CREATURES)
        for (i in 0 until count) {
            // largest first, so small ones stay visible: an insertion sort on the head radius
            val radius = radiusOf(creatures[i])
            var j = i - 1
            while (j >= 0 && radiusOf(creatures[order[j]]) < radius) {
                order[j + 1] = order[j]
                j--
            }
            order[j + 1] = i
        }
        for (i in 0 until count) {
            val organism = creatures[order[i]]
            if (organism.alive && onScreen(organism, cameraX, cameraY, halfWidth, halfHeight)) {
                start(organism, delta, simulated)
                drawByPlan(canvas)
            }
        }
        if (player != null && player.alive && player.segments.isNotEmpty()) {
            start(player, delta, simulated)
            drawByPlan(canvas)
        }
    }

    private fun radiusOf(organism: Organism): Float = if (organism.segments.isEmpty()) 0f else organism.headRadius

    private fun onScreen(organism: Organism, cameraX: Float, cameraY: Float, halfWidth: Float, halfHeight: Float): Boolean {
        val segments = organism.segments
        if (segments.isEmpty()) return false
        val head = segments[0]
        val reach = organism.reach() + head.r * 4f
        return abs(head.x - cameraX) <= halfWidth + reach && abs(head.y - cameraY) <= halfHeight + reach
    }

    private fun drawByPlan(canvas: Canvas) {
        when (o.bodyPlan) {
            BodyPlan.JELLY -> drawJelly(canvas)
            BodyPlan.PUFFER -> drawPuffer(canvas)
            else -> drawChain(canvas)
        }
    }

    /** One soft circle of the body; the circles of a plane below are larger and fainter. */
    fun bodyCircle(canvas: Canvas, x: Float, y: Float, r: Float) {
        val extent = r * 2.6f * paints.softScale()
        paints.blit(canvas, circle, x, y, extent, extent, alpha * (1f - 0.3f * paints.soft))
    }

    fun ring(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, alpha: Float, width: Float) {
        paints.strokeColor(alpha, color)
        paints.stroke.strokeWidth = width
        canvas.drawCircle(x, y, radius, paints.stroke)
    }

    fun disk(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, alpha: Float) {
        paints.fillColor(alpha, color)
        canvas.drawCircle(x, y, radius, paints.fill)
    }

    /** The soft additive halo behind a body circle: three radii wide. The caller blends additively. */
    fun halo(canvas: Canvas, x: Float, y: Float, r: Float, alpha: Float) {
        val extent = r * 3.2f * paints.softScale()
        paints.blit(canvas, haloSprite, x, y, extent, extent, alpha)
    }

    /** A health circle: a ring of 0.6 × radius, lit with a glow inside, or dim. */
    fun healthCircle(canvas: Canvas, x: Float, y: Float, r: Float, lit: Boolean, alpha: Float) {
        paints.additive()
        val glow = r * 2.1f
        paints.blit(canvas, sprites.aura(if (lit) LIT_TINT else DIM_TINT), x, y, glow, glow, (if (lit) 0.55f else 0.2f) * alpha)
        if (lit) {
            val inner = r * 1.25f
            paints.blit(canvas, sprites.dot(LIT_TINT), x, y, inner, inner, 0.38f * alpha)
        }
        paints.normal()
        ring(canvas, x, y, r * 0.6f, if (lit) LIT_TINT else DIM_TINT, (if (lit) 1f else 0.3f) * alpha, r * (if (lit) 0.14f else 0.12f))
    }

    /** What lies on a body segment: the light of food in transit, a brighter core, stored dots, a health circle. */
    fun segmentDetail(canvas: Canvas, i: Int) {
        val segment = o.segments[i]
        val x = px[i]
        val y = py[i]
        val r = pr[i]
        val a = alpha * (1f - 0.3f * paints.soft)
        if (o.dotsInTransit > 0 && o.transitIndex == i) {
            paints.additive()
            val extent = r * 2.6f
            paints.blit(
                canvas, sprites.aura(if (o.evolutionsInTransit > 0) GOLD_TINT else WARM_TINT),
                x, y, extent, extent, 0.28f * alpha,
            )
            paints.normal()
        }
        // a small brighter nucleus marks each segment; bigger from stage 4
        val nucleus = r * (if (segment.stage >= 4) 1.2f else 0.8f)
        paints.blit(canvas, sprites.dot(WHITE), x, y, nucleus, nucleus, (if (segment.stage >= 4) 0.5f else 0.45f) * a)
        val dots = min(segment.dots, 5)
        if (dots > 0) {
            paints.fillColor(0.85f * a, 0xFFFFFF)
            for (k in 0 until dots) {
                val angle = k * TAU / dots - HALF_PI
                canvas.drawCircle(x + cos(angle) * r * 0.4f, y + sin(angle) * r * 0.4f, r * 0.13f, paints.fill)
            }
        }
        if (segment.hasCircle) healthCircle(canvas, x, y, r, segment.circleLit, a)
    }

    /** A chain: what lies under the body, the body tail first, what lies on each segment, the head. */
    private fun drawChain(canvas: Canvas) {
        val deco = o.decorations
        // the light behind the body
        paints.additive()
        for (i in n - 1 downTo 0) halo(canvas, px[i], py[i], pr[i], 0.16f * alpha)
        paints.normal()
        if (Decoration.CILIA in deco && cilia) drawCilia(canvas)
        underBody(canvas)
        for (i in n - 1 downTo 1) bodyCircle(canvas, px[i], py[i], pr[i])
        for (i in n - 1 downTo 1) segmentDetail(canvas, i)
        head(canvas, o.bodyPlan == BodyPlan.MANTA)
        segmentDetail(canvas, 0)
        if (Decoration.SPOTS in deco) spots(canvas)
    }

    private fun drawCilia(canvas: Canvas) = CreatureParts.cilia(this, canvas)
    private fun underBody(canvas: Canvas) = CreatureParts.underBody(this, canvas)
    private fun head(canvas: Canvas, pointed: Boolean) = CreatureParts.head(this, canvas, pointed)
    private fun spots(canvas: Canvas) = CreatureParts.spots(this, canvas)
    private fun drawJelly(canvas: Canvas) = CreatureParts.jelly(this, canvas)
    private fun drawPuffer(canvas: Canvas) = CreatureParts.puffer(this, canvas)
}
