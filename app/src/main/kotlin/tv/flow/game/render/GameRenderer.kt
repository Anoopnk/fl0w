package tv.flow.game.render

import android.content.Context
import android.graphics.Typeface
import tv.flow.game.R
import android.graphics.Canvas
import android.graphics.Color
import tv.flow.game.sim.Game
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState
import kotlin.math.max
import kotlin.math.min

/** A frame slower than this, sixty times in a row, thins out the plankton. */
private const val SLOW_FRAME_NANOS = 24_000_000L

/**
 * Draws the game: the water, light and plankton, the planes in perspective, the effects, and
 * the screens. It reads the game and never changes it, and it allocates nothing while drawing.
 */
class GameRenderer(context: Context) {
    private val paints = Paints()
    private val sprites = Sprites()
    private val background = Background(sprites, paints)
    private val fx = Fx(sprites, paints)
    private val creatures = CreatureRenderer(sprites, paints)
    private val food = FoodRenderer(sprites, paints)
    private val light: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) ?: Typeface.DEFAULT
    private val guides = FoodGuides(sprites, paints, light, context.resources.getStringArray(R.array.credits_lines))
    private val screens = Screens(context, sprites, paints)
    private var viewport = Viewport(1920, 1080)
    private val planes = PlaneDraw(paints, viewport, food, guides, creatures, fx)

    private var released = false
    private var lastState: GameState? = null
    private var lastStateTime = 0f

    /** Drives the idle motion; it never jumps. */
    private var ambient = 0f

    private var lastFrameNanos = 0L
    private var slowFrames = 0

    /** Feeds gameplay events to the effects. Called before `draw` for the same step. */
    fun onEvents(events: List<GameEvent>) {
        if (released) return
        for (event in events) fx.onEvent(event)
    }

    fun draw(canvas: Canvas, game: Game, widthPx: Int, heightPx: Int) {
        if (released) return
        if (viewport.widthPx != widthPx || viewport.heightPx != heightPx) {
            viewport = Viewport(widthPx, heightPx)
            planes.view = viewport
        }
        val view = viewport
        val state = game.state
        val stateTime = game.stateTime
        val camera = game.camera

        // Time since the previous frame; the state's clock restarts when the state changes.
        val delta = if (lastState == null || lastState != state) 0f else max(0f, min(0.25f, stateTime - lastStateTime))
        lastState = state
        lastStateTime = stateTime
        ambient += delta

        // Only the controls screen has no world to simulate
        val simulated = state != GameState.CONTROLS
        fx.update(if (simulated) delta else 0f, game.player)

        canvas.save()
        canvas.translate(widthPx * 0.5f, heightPx * 0.5f)
        canvas.scale(view.scale, view.scale)
        canvas.translate(-DESIGN_WIDTH * 0.5f, -DESIGN_HEIGHT * 0.5f)

        val x0 = view.designLeft
        val y0 = view.designTop
        val x1 = view.designRight
        val y1 = view.designBottom

        background.drawWater(canvas, game.planes, game.cameraDepth, x0, y0, x1, y1)
        val levelIndex = game.playerPlane.levelIndex
        if (levelIndex in 0..3) {
            // the light is faint on dark water
            val water = game.playerPlane.waterTop
            val brightest = max(Color.red(water), max(Color.green(water), Color.blue(water)))
            val light = min(1f, brightest / 200f)
            background.drawShafts(canvas, ambient, (1f - levelIndex / 4f) * 0.6f * light, x0, y0, x1, y1)
        }
        background.drawPlanktonBack(canvas, ambient, camera.x, camera.y, x0, y0, x1, y1)
        if (state == GameState.LOGO) screens.drawWordmark(canvas)

        val shakeX = fx.shakeX()
        val shakeY = fx.shakeY()
        if (shakeX != 0f || shakeY != 0f) canvas.translate(shakeX, shakeY)
        // The controls screen is text on water alone; the creature first appears on the logo.
        if (state != GameState.CONTROLS) {
            planes.drawAll(canvas, game, ambient, delta, simulated, background.quality == 0)
        }
        if (shakeX != 0f || shakeY != 0f) canvas.translate(-shakeX, -shakeY)

        background.drawPlanktonFront(canvas, ambient, camera.x, camera.y, x0, y0, x1, y1)
        background.drawVignette(canvas, x0, y0, x1, y1)
        if (state == GameState.PLAY) {
            val scale = planes.scale(game.playerPlane.depth - game.cameraDepth)
            guides.drawEdgeArrows(canvas, game.playerPlane, scale, camera.x, camera.y, ambient, x0, y0, x1, y1)
        }
        fx.drawOverlays(canvas, x0, y0, x1, y1)
        fx.drawStreaks(canvas)

        when (state) {
            GameState.CONTROLS -> screens.drawControls(canvas, ambient)
            GameState.POOL -> screens.drawPoolHint(canvas, stateTime)
            else -> Unit
        }
        // A screen that has just begun comes out of black over its first half second
        if (state == GameState.CONTROLS || state == GameState.LOGO || state == GameState.POOL) {
            val black = 1f - stateTime / 0.5f
            if (black > 0f) paints.fillRect(canvas, withAlpha(black, 0x000000), x0, y0, x1, y1)
        }

        canvas.restore()

        // Performance reserve: after sixty slow frames in a row, thin out the plankton and the cilia
        val now = System.nanoTime()
        if (lastFrameNanos != 0L && now - lastFrameNanos > SLOW_FRAME_NANOS) {
            slowFrames++
            if (slowFrames >= 60) background.quality = 1
        } else {
            slowFrames = 0
        }
        lastFrameNanos = now
    }

    /** Releases the bitmaps. The renderer draws nothing afterwards. */
    fun release() {
        if (released) return
        released = true
        sprites.release()
    }
}
