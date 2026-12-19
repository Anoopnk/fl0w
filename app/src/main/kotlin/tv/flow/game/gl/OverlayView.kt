package tv.flow.game.gl

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import tv.flow.game.R
import tv.flow.game.sim.GameState
import kotlin.math.max
import kotlin.math.sin

private const val TEXT_WHITE = 0xFFFFFF
private const val HINT_TINT = 0xE6FAFF
private const val GLOW_TINT = 0xBFEFFF
private const val WORDMARK_SIZE = 170f
private const val WORDMARK_Y = 400f
private const val POOL_HINT_SECONDS = 8f
private const val MAX_CREDIT_LINES = 16
private const val MAX_BLUR = 24

/**
 * The text of one frame, as the GL thread fills it and the view draws it. Strengths are whole
 * numbers from 0 to 255, so that a frame that shows the same text is recognised as unchanged.
 */
private class OverlayText {
    var state = GameState.CONTROLS
    var black = 0
    var hint = 0
    var lines = 0
    val line = IntArray(MAX_CREDIT_LINES)
    val x = FloatArray(MAX_CREDIT_LINES)
    val y = FloatArray(MAX_CREDIT_LINES)
    val size = FloatArray(MAX_CREDIT_LINES)
    val strength = IntArray(MAX_CREDIT_LINES)
    val blur = IntArray(MAX_CREDIT_LINES)

    /** Whether both would draw the same. */
    fun sameAs(other: OverlayText): Boolean {
        if (state != other.state || black != other.black || hint != other.hint || lines != other.lines) return false
        for (i in 0 until lines) {
            if (line[i] != other.line[i] || x[i] != other.x[i] || y[i] != other.y[i]) return false
            if (size[i] != other.size[i] || strength[i] != other.strength[i] || blur[i] != other.blur[i]) return false
        }
        return true
    }
}

/**
 * The text on top of the GPU view, drawn with Canvas: the controls screen, the wordmark, the
 * hint of the pool and the credit lines. The GL thread fills a snapshot each frame with
 * [begin], [credit] and [end]; the view draws the last one published on the UI thread.
 * Places and sizes are design pixels of the visible area, as the GPU view's are.
 */
class OverlayView(context: Context) : View(context) {
    /**
     * Four snapshots in a ring. The GL thread fills one, the view draws the one published before
     * it, and two rest: one is filled again only three frames after it was published, so that a
     * slow draw is never reading it while it changes.
     */
    private val ring = arrayOf(OverlayText(), OverlayText(), OverlayText(), OverlayText())
    private var turn = 0
    private val writing: OverlayText get() = ring[turn]
    @Volatile private var shown: OverlayText? = null

    private val wordmark: String = context.resources.getString(R.string.app_name)
    private val controlsHint: String = context.resources.getString(R.string.controls_hint)
    private val poolHint: String = context.resources.getString(R.string.pool_hint)
    private val controlLines: Array<String> = controlLinesOf(context.resources.getStringArray(R.array.controls_lines))
    private val credits: Array<String> = context.resources.getStringArray(R.array.credits_lines)
    private val thin: Typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL) ?: Typeface.DEFAULT
    private val light: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) ?: Typeface.DEFAULT
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint()
    private val outerGlow = glowPaint(GLOW_TINT, 0.28f)
    private val innerGlow = glowPaint(TEXT_WHITE, 0.25f)
    private val metrics = Paint.FontMetrics()
    private val blurs = arrayOfNulls<BlurMaskFilter>(MAX_BLUR + 1)

    /** Pixels per design pixel while drawing, and where the visible area starts in the design frame. */
    private var cover = 1f
    private var edgeLeft = 0f
    private var edgeTop = 0f

    /** GL thread. Starts the text of a frame: the screen, its age in seconds, and the black over everything, 0..1. */
    fun begin(state: GameState, stateTime: Float, black: Float) {
        val t = writing
        t.state = state
        t.black = strength(black)
        // the hint of the pool comes in over a second and goes over the last two of its eight
        val visible = state == GameState.POOL && stateTime < POOL_HINT_SECONDS
        val fade = when {
            !visible -> 0f
            stateTime < 1f -> stateTime
            stateTime > POOL_HINT_SECONDS - 2f -> (POOL_HINT_SECONDS - stateTime) * 0.5f
            else -> 1f
        }
        t.hint = strength(0.72f * fade)
        t.lines = 0
    }

    /** GL thread. Adds a credit line, the `line` of the credits, ending at (x, y) in design pixels. */
    fun credit(line: Int, x: Float, y: Float, size: Float, alpha: Float, blur: Float) {
        val t = writing
        if (t.lines >= MAX_CREDIT_LINES) return
        val i = t.lines++
        t.line[i] = line
        t.x[i] = x
        t.y[i] = y
        t.size[i] = size
        t.strength[i] = strength(alpha)
        // the blur of its plane, rounded in design pixels
        t.blur[i] = (blur + 0.5f).toInt().coerceIn(0, MAX_BLUR)
    }

    /** GL thread. Publishes the frame's text; true when the view must be drawn again. */
    fun end(): Boolean {
        val next = writing
        val current = shown
        if (current != null && next.state != GameState.CONTROLS && next.sameAs(current)) return false
        shown = next
        turn = (turn + 1) % ring.size
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val t = shown ?: return
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        cover = max(viewWidth / DESIGN_WIDTH, viewHeight / DESIGN_HEIGHT)
        edgeLeft = (DESIGN_WIDTH - viewWidth / cover) * 0.5f
        edgeTop = (DESIGN_HEIGHT - viewHeight / cover) * 0.5f
        when (t.state) {
            GameState.CONTROLS -> drawControls(canvas)
            GameState.LOGO -> drawWordmark(canvas)
            else -> Unit
        }
        if (t.hint > 0) drawText(canvas, poolHint, DESIGN_WIDTH * 0.5f, 940f, 30f, HINT_TINT, t.hint)
        drawCredits(canvas, t)
        if (t.black > 0) {
            fill.color = t.black shl 24
            canvas.drawRect(0f, 0f, viewWidth, viewHeight, fill)
        }
    }

    /** The three lines of the controls and the hint, which pulses slowly. */
    private fun drawControls(canvas: Canvas) {
        for (i in controlLines.indices) {
            drawText(canvas, controlLines[i], DESIGN_WIDTH * 0.5f, 480f + i * 96f, 44f, TEXT_WHITE, strength(0.9f))
        }
        val pulse = 0.5f * (0.72f + 0.28f * sin(System.nanoTime() * 1.6e-9f))
        drawText(canvas, controlsHint, DESIGN_WIDTH * 0.5f, 900f, 30f, HINT_TINT, strength(pulse))
    }

    /** The wordmark, white and thin, over a soft glow. */
    private fun drawWordmark(canvas: Canvas) {
        val x = (DESIGN_WIDTH * 0.5f - edgeLeft) * cover
        val y = (WORDMARK_Y + WORDMARK_SIZE * 0.05f - edgeTop) * cover
        drawGlow(canvas, outerGlow, x, y, WORDMARK_SIZE * 5.2f * cover, WORDMARK_SIZE * 2f * cover)
        drawGlow(canvas, innerGlow, x, y, WORDMARK_SIZE * 3f * cover, WORDMARK_SIZE * 1.2f * cover)
        drawText(canvas, wordmark, DESIGN_WIDTH * 0.5f, WORDMARK_Y, WORDMARK_SIZE, TEXT_WHITE, 255, 0.04f, thin)
    }

    /** Text centred on (x, y) of the design frame, `size` design pixels high. */
    private fun drawText(
        canvas: Canvas, line: String, x: Float, y: Float, size: Float, colour: Int, strength: Int,
        letterSpacing: Float = 0f, face: Typeface = light,
    ) {
        text.typeface = face
        text.textSize = size * cover
        text.letterSpacing = letterSpacing
        text.textAlign = Paint.Align.CENTER
        text.color = colour or OPAQUE
        text.alpha = strength
        text.getFontMetrics(metrics)
        val baseline = (y - edgeTop) * cover - (metrics.ascent + metrics.descent) * 0.5f
        canvas.drawText(line, (x - edgeLeft) * cover, baseline, text)
    }

    /** The credit lines, right-aligned, as soft as the plane they lie on. */
    private fun drawCredits(canvas: Canvas, t: OverlayText) {
        text.typeface = light
        text.textAlign = Paint.Align.RIGHT
        text.letterSpacing = 0f
        text.color = TEXT_WHITE or OPAQUE
        for (i in 0 until t.lines) {
            val index = t.line[i]
            if (index !in credits.indices || t.strength[i] == 0) continue
            text.textSize = t.size[i] * cover
            text.alpha = t.strength[i]
            text.getFontMetrics(metrics)
            val lift = (metrics.ascent + metrics.descent) * 0.5f
            // the deviation of the Gaussian is half the radius, in pixels of the view
            val radius = (t.blur[i] * cover * 0.5f + 0.5f).toInt().coerceIn(0, MAX_BLUR)
            text.maskFilter = if (radius == 0) null else blur(radius)
            canvas.drawText(credits[index], (t.x[i] - edgeLeft) * cover, (t.y[i] - edgeTop) * cover - lift, text)
        }
        text.maskFilter = null
    }

    private fun drawGlow(canvas: Canvas, paint: Paint, x: Float, y: Float, width: Float, height: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(width * 0.5f, height * 0.5f)
        canvas.drawCircle(0f, 0f, 1f, paint)
        canvas.restore()
    }

    private fun blur(radius: Int): BlurMaskFilter =
        blurs[radius] ?: BlurMaskFilter(radius.toFloat(), BlurMaskFilter.Blur.NORMAL).also { blurs[radius] = it }

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()

        /** A colour with this alpha, from a fraction 0..1. */
        fun withAlpha(fraction: Float, colour: Int): Int = strength(fraction) shl 24 or (colour and 0xFFFFFF)

        /** A strength, 0..255, from a fraction 0..1. */
        fun strength(fraction: Float): Int = (fraction * 255f + 0.5f).toInt().coerceIn(0, 255)

        /** The three control lines; an item that still holds several, joined by " · ", is split. */
        fun controlLinesOf(items: Array<String>): Array<String> {
            val out = ArrayList<String>()
            for (item in items) {
                for (part in item.split(" · ")) {
                    val line = part.trim()
                    if (line.isNotEmpty()) out.add(line)
                }
            }
            return out.toTypedArray()
        }

        /** A disc of light, brightest in the middle, that adds itself to what lies under it. */
        fun glowPaint(colour: Int, alpha: Float): Paint = Paint().apply {
            shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    withAlpha(alpha, colour), withAlpha(alpha * 0.25f, colour), 0,
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
    }
}
