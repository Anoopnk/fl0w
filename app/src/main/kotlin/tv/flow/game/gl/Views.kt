package tv.flow.game.gl

/** The design frame: a 1920 by 1080 pixel picture, scaled to cover the panel. */
internal const val DESIGN_WIDTH = 1920f
internal const val DESIGN_HEIGHT = 1080f

/**
 * Where a plane is to be drawn. World units → design pixels:
 *   x = designWidth / 2 + (worldX − cameraX) * scale + offsetX, the same for y.
 *
 * The engine fills one instance before each plane and a painter only reads it. Design pixels are
 * laid onto the bound target with [Gl.density]: the target can be smaller than the design frame,
 * and a plane that is drawn out of focus is drawn into a target of half that again.
 * The origin is the top left corner; y grows downwards, as it does in the world.
 */
class PlaneView(
    var scale: Float,
    var offsetX: Float,
    var offsetY: Float,
    /** 0..1. How much of the plane shows; the painter applies it to all it draws. */
    var alpha: Float,
    var cameraX: Float,
    var cameraY: Float,
    val designWidth: Float,
    val designHeight: Float,
)

/** The frame as a whole, in design pixels; the origin is the top left corner. */
class FrameView(val designWidth: Float, val designHeight: Float)
