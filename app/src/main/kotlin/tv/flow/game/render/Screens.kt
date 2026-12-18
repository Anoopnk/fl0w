package tv.flow.game.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import tv.flow.game.R
import kotlin.math.sin

private const val TEXT_WHITE = 0xFFFFFF
private const val HINT_TINT = 0xE6FAFF
private const val GLOW_TINT = 0xBFEFFF
private const val WORDMARK_SIZE = 170f

/** The controls screen, the wordmark of the logo screen and the hint of the pool. Text comes from the resources. */
internal class Screens(context: Context, private val sprites: Sprites, private val paints: Paints) {
    private val wordmark: String = context.resources.getString(R.string.app_name)
    private val controlsHint: String = context.resources.getString(R.string.controls_hint)
    private val poolHint: String = context.resources.getString(R.string.pool_hint)
    private val controlLines: Array<String> = lines(context.resources.getStringArray(R.array.controls_lines))
    private val thin: Typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL) ?: Typeface.DEFAULT
    private val light: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) ?: Typeface.DEFAULT
    private val metrics = Paint.FontMetrics()
    private val textPaint = paints.text

    /** The three control lines; an item that still holds several, joined by " · ", is split. */
    private fun lines(items: Array<out String>): Array<String> {
        val out = ArrayList<String>()
        for (item in items) {
            for (part in item.split(" · ")) {
                val line = part.trim()
                if (line.isNotEmpty()) out.add(line)
            }
        }
        return out.toTypedArray()
    }

    /** Text centred on (x, y) in design pixels. */
    private fun text(
        canvas: Canvas, line: String, x: Float, y: Float, size: Float, face: Typeface,
        color: Int, alpha: Float, letterSpacing: Float = 0f,
    ) {
        textPaint.typeface = face
        textPaint.textSize = size
        textPaint.letterSpacing = letterSpacing
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = opaque(color)
        paints.textAlpha(alpha)
        textPaint.getFontMetrics(metrics)
        val baseline = y - (metrics.ascent + metrics.descent) * 0.5f
        canvas.drawText(line, x, baseline, textPaint)
        textPaint.letterSpacing = 0f
    }

    /** `CONTROLS`: the three lines of the controls and the hint, which pulses slowly. */
    fun drawControls(canvas: Canvas, time: Float) {
        paints.alphaScale = 1f
        for (i in controlLines.indices) {
            text(canvas, controlLines[i], DESIGN_WIDTH * 0.5f, 480f + i * 96f, 44f, light, TEXT_WHITE, 0.9f)
        }
        text(canvas, controlsHint, DESIGN_WIDTH * 0.5f, 900f, 30f, light, HINT_TINT, 0.5f * (0.72f + 0.28f * sin(time * 1.6f)))
    }

    /** `LOGO`: the wordmark, white with a soft glow behind it; the plane is drawn over it. */
    fun drawWordmark(canvas: Canvas) {
        paints.alphaScale = 1f
        paints.additive()
        val y = 400f + WORDMARK_SIZE * 0.05f
        paints.blit(canvas, sprites.aura(GLOW_TINT), DESIGN_WIDTH * 0.5f, y, WORDMARK_SIZE * 5.2f, WORDMARK_SIZE * 2f, 0.28f)
        paints.blit(canvas, sprites.aura(TEXT_WHITE), DESIGN_WIDTH * 0.5f, y, WORDMARK_SIZE * 3f, WORDMARK_SIZE * 1.2f, 0.25f)
        paints.normal()
        text(canvas, wordmark, DESIGN_WIDTH * 0.5f, 400f, WORDMARK_SIZE, thin, TEXT_WHITE, 1f, 0.04f)
    }

    /** `POOL`: the hint for the first eight seconds of the state, fading in over one and out over the last two. */
    fun drawPoolHint(canvas: Canvas, stateTime: Float) {
        if (stateTime < 0f || stateTime >= POOL_HINT_SECONDS) return
        paints.alphaScale = 1f
        val alpha = when {
            stateTime < 1f -> stateTime
            stateTime > POOL_HINT_SECONDS - 2f -> (POOL_HINT_SECONDS - stateTime) * 0.5f
            else -> 1f
        }
        text(canvas, poolHint, DESIGN_WIDTH * 0.5f, 940f, 30f, light, HINT_TINT, 0.72f * alpha)
    }

    private companion object {
        const val POOL_HINT_SECONDS = 8f
    }
}
