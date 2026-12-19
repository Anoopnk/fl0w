package tv.flow.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import tv.flow.game.audio.AudioEngine
import tv.flow.game.gl.GameHost
import tv.flow.game.gl.GameThread
import tv.flow.game.input.Button
import tv.flow.game.input.InputMapper
import tv.flow.game.render.GameRenderer
import tv.flow.game.save.Preferences
import tv.flow.game.sim.CreatureKind
import tv.flow.game.sim.Game
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState
import tv.flow.game.sim.InputState
import tv.flow.game.sim.Tuning

/**
 * The game drawn with Canvas: the view of a device without OpenGL ES 3.0, and the one the
 * activity falls back to when the GPU view cannot be made. It owns the [Game], the
 * [InputState], the renderer and the audio engine and runs the fixed-step loop in [onDraw];
 * everything stays on the UI thread.
 */
class GameView(context: Context, attrs: AttributeSet? = null) : View(context, attrs), GameHost {

    /** The game, exposed read-only for instrumentation tests. */
    override val game: Game = Game(System.currentTimeMillis())

    private val renderer = GameRenderer(context)
    private val audio = AudioEngine(context)
    private val input = InputState()
    private val mapper = InputMapper()
    private val gameInput = GameInput(mapper, context)
    private val prefs = Preferences(context)
    private val gameThread = GameThread { runnable -> post(runnable) }

    /** Set by the activity: called once the player asked to leave the game. */
    var onExit: (() -> Unit)? = null

    private var resumed = false
    private var lastFrameNanos = 0L
    private var pendingNanos = 0L
    private var depth: Int
    private var campaign: CreatureKind
    private var state: GameState

    init {
        id = R.id.game_view
        isFocusable = true
        isFocusableInTouchMode = true
        setBackgroundColor(Color.BLACK)
        game.applySave(prefs.load())
        depth = game.depth
        campaign = game.campaign
        state = game.state
        audio.setScene(depth, levelsOf(campaign), state)
    }

    /** Advances the game by the time elapsed since the previous frame, in fixed steps. */
    private fun advance() {
        val now = System.nanoTime()
        val elapsed = if (lastFrameNanos == 0L) 0L else (now - lastFrameNanos).coerceIn(0L, MAX_FRAME_NANOS)
        lastFrameNanos = now
        pendingNanos += elapsed

        var steps = 0
        while (pendingNanos >= STEP_NANOS && steps < MAX_STEPS) {
            mapper.update(input)
            game.update(Tuning.STEP, input)
            pendingNanos -= STEP_NANOS
            steps++
        }
        // More than six steps behind: drop the backlog instead of catching up.
        if (steps == MAX_STEPS) pendingNanos = 0L
    }

    /** Hands the events of the last steps to the effects and the sound, saves and keeps the scene current. */
    private fun deliver() {
        val events = game.drainEvents()
        if (events.isNotEmpty()) {
            renderer.onEvents(events)
            for (event in events) {
                audio.onEvent(event)
                if (event is GameEvent.GameStart) save()
            }
        }

        val newDepth = game.depth
        val newCampaign = game.campaign
        val newState = game.state
        if (newDepth != depth || newCampaign != campaign || newState != state) {
            // The new creature is unlocked, or creditsSeen set, only when COMPLETE ends: save then, not on the event.
            if (state == GameState.COMPLETE) save()
            depth = newDepth
            campaign = newCampaign
            state = newState
            audio.setScene(depth, levelsOf(campaign), state)
        }

        if (game.exitRequested) {
            onExit?.invoke()
            game.acknowledgeExit()
        }
    }

    /** Levels of a campaign: 6 for the credits, 0 outside a campaign. */
    private fun levelsOf(campaign: CreatureKind): Int = when {
        game.depth < 0 -> 0
        campaign == CreatureKind.CREDIT_SNAKE -> 6
        else -> 15
    }

    private fun save() {
        prefs.save(game.toSave())
    }

    /** A Back press that reached the activity without a key event. */
    override fun onBackPressed() {
        mapper.press(Button.BACK)
        mapper.release(Button.BACK)
    }

    override fun <T> onGameThread(block: (Game) -> T): T = gameThread.call(game, block)

    /** The activity pauses: stepping stops, the input is dropped, the sound pauses, the game is saved. */
    override fun onPause() {
        resumed = false
        mapper.clear()
        audio.pause()
        save()
    }

    /** The activity resumes: the creature retires to the pause plane, the sound resumes, drawing restarts. */
    override fun onResume() {
        if (game.state == GameState.PLAY) game.pause()
        resumed = true
        lastFrameNanos = 0L
        pendingNanos = 0L
        audio.resume()
        audio.start()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (resumed) {
            advance()
            deliver()
        }
        renderer.draw(canvas, game, width, height)
        if (resumed) postInvalidateOnAnimation()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return gameInput.key(keyCode, down = true, repeat = event.repeatCount) ||
            super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        return gameInput.key(keyCode, down = false, repeat = 0) || super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        return gameInput.motion(event) || super.onGenericMotionEvent(event)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        // Keys that were held do not report their release after a change of focus.
        if (!hasWindowFocus) mapper.clear()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        lastFrameNanos = 0L
        pendingNanos = 0L
        if (visibility != VISIBLE) mapper.clear()
        if (visibility == VISIBLE) invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        gameInput.attach()
        requestFocus()
    }

    override fun onDetachedFromWindow() {
        gameInput.detach()
        audio.release()
        renderer.release()
        super.onDetachedFromWindow()
    }

    private companion object {
        /** [Tuning.STEP] in nanoseconds. */
        const val STEP_NANOS = 1_000_000_000L / 60

        /** A frame is clamped to this much time (0.1 s), which allows at most [MAX_STEPS] steps. */
        const val MAX_FRAME_NANOS = 100_000_000L
        const val MAX_STEPS = 6
    }
}
