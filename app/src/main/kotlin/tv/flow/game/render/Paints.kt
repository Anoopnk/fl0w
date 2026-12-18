package tv.flow.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF

/** A fraction 0..1 turned into a paint alpha 0..255. */
internal fun alphaInt(f: Float): Int {
    val c = if (f < 0f) 0f else if (f > 1f) 1f else f
    return (c * 255f + 0.5f).toInt()
}

/** An ARGB colour under a fraction of opacity. */
internal fun withAlpha(alpha: Float, color: Int): Int = (alphaInt(alpha) shl 24) or (color and 0xFFFFFF)

/**
 * The paints and scratch objects every part of the renderer draws with. One of each; nothing
 * here is created while drawing. While a plane is drawn, [alphaScale] carries the plane's
 * alpha and every call multiplies its own alpha by it.
 */
internal class Paints {
    /** Sprites, normal blending unless [additive] is active. */
    val bitmap = Paint().apply {
        isFilterBitmap = true
        isDither = true
    }

    /** Lines and outlines. */
    val stroke = Paint().apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
    }

    /** Filled shapes. */
    val fill = Paint().apply { isAntiAlias = true }

    /** Full-screen rectangles: overlays and fades. */
    val flat = Paint()

    /** Text. */
    val text = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    /** Alpha of the plane being drawn, 0..1. */
    var alphaScale = 1f

    /** Softness of the plane being drawn: 0 in focus, 1 a level below the camera. */
    var soft = 0f

    /** True for a plane below the camera: it draws soft sprites only, no strokes or filled shapes. */
    var softOnly = false

    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val rect = RectF()
    private val matrix = Matrix()

    /** Source-over blending, the default. */
    fun normal() {
        bitmap.xfermode = null
    }

    /** Additive blending for the sprites that follow; call [normal] afterwards. */
    fun additive() {
        bitmap.xfermode = add
    }

    /** How much larger the soft circles of the plane being drawn are: 1.6 on a plane below. */
    fun softScale(): Float = 1f + 0.6f * soft

    /** Draws `bitmap` centred on (x, y), stretched to `w` × `h`. */
    fun blit(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, w: Float, h: Float, alpha: Float) {
        this.bitmap.alpha = alphaInt(alpha * alphaScale)
        rect.set(x - w * 0.5f, y - h * 0.5f, x + w * 0.5f, y + h * 0.5f)
        canvas.drawBitmap(bitmap, null, rect, this.bitmap)
    }

    /**
     * Draws `bitmap` stretched to `w` × `h` and turned by `degrees`, so that its point
     * (`px`, `py`) in bitmap pixels lands on (`x`, `y`).
     */
    fun blitRotated(
        canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, w: Float, h: Float,
        degrees: Float, px: Float, py: Float, alpha: Float,
    ) {
        this.bitmap.alpha = alphaInt(alpha * alphaScale)
        matrix.setScale(w / bitmap.width, h / bitmap.height)
        matrix.postTranslate(-px, -py)
        matrix.postRotate(degrees)
        matrix.postTranslate(x, y)
        canvas.drawBitmap(bitmap, matrix, this.bitmap)
    }

    /** The colour of the next strokes, at a fraction of opacity; nothing on a plane below. */
    fun strokeColor(alpha: Float, color: Int) {
        stroke.color = if (softOnly) 0 else withAlpha(alpha * alphaScale, color)
    }

    /** The colour of the next filled shapes, at a fraction of opacity; nothing on a plane below. */
    fun fillColor(alpha: Float, color: Int) {
        fill.color = if (softOnly) 0 else withAlpha(alpha * alphaScale, color)
    }

    /** The opacity of the next text. */
    fun textAlpha(alpha: Float) {
        text.alpha = alphaInt(alpha * alphaScale)
    }

    /**
     * Fills a rectangle with a paint whose shader is built for the square -1..1 around the
     * origin (the gradients of the water, the vignette): the rectangle is mapped onto it.
     */
    fun unitFill(canvas: Canvas, paint: Paint, x0: Float, y0: Float, x1: Float, y1: Float, alpha: Int) {
        paint.alpha = alpha
        canvas.save()
        canvas.translate((x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
        canvas.scale((x1 - x0) * 0.5f, (y1 - y0) * 0.5f)
        canvas.drawRect(-1f, -1f, 1f, 1f, paint)
        canvas.restore()
    }

    /** Fills a rectangle with a plain colour that already carries its alpha. */
    fun fillRect(canvas: Canvas, color: Int, x0: Float, y0: Float, x1: Float, y1: Float) {
        flat.color = color
        canvas.drawRect(x0, y0, x1, y1, flat)
    }
}
