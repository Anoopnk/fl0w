package tv.flow.game.render

import kotlin.math.max

/** Width of the design frame in design pixels. */
const val DESIGN_WIDTH = 1920f

/** Height of the design frame in design pixels. */
const val DESIGN_HEIGHT = 1080f

/**
 * Maps world units to pixels of a 1920×1080 design frame scaled to cover the view.
 *
 * The frame is scaled uniformly until it covers the whole view, so the parts that stick out
 * left and right (or top and bottom) are cropped. The renderer draws in design pixels; the
 * visible area is [designLeft]..[designRight] by [designTop]..[designBottom] and contains
 * the design frame.
 */
class Viewport(val widthPx: Int, val heightPx: Int) {
    /** Pixels per design pixel. */
    val scale: Float = max(widthPx / DESIGN_WIDTH, heightPx / DESIGN_HEIGHT)

    /** The view's size in design pixels. */
    val designWidth: Float = widthPx / scale
    val designHeight: Float = heightPx / scale

    /** Edges of the visible area in design pixels; the design frame starts at (0, 0). */
    val designLeft: Float = (DESIGN_WIDTH - designWidth) * 0.5f
    val designTop: Float = (DESIGN_HEIGHT - designHeight) * 0.5f
    val designRight: Float = designLeft + designWidth
    val designBottom: Float = designTop + designHeight

    /** World → screen. */
    fun screenX(worldX: Float, cameraX: Float, zoom: Float): Float =
        widthPx * 0.5f + (worldX - cameraX) * zoom * scale

    fun screenY(worldY: Float, cameraY: Float, zoom: Float): Float =
        heightPx * 0.5f + (worldY - cameraY) * zoom * scale

    /** World → design pixels, for a plane seen straight on (scale 1). */
    fun designX(worldX: Float, cameraX: Float, zoom: Float): Float =
        DESIGN_WIDTH * 0.5f + (worldX - cameraX) * zoom

    fun designY(worldY: Float, cameraY: Float, zoom: Float): Float =
        DESIGN_HEIGHT * 0.5f + (worldY - cameraY) * zoom
}
