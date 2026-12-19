package tv.flow.game.gl

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import tv.flow.game.R
import tv.flow.game.audio.AudioEngine
import tv.flow.game.save.Preferences
import tv.flow.game.sim.CreatureKind
import tv.flow.game.sim.Game
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState
import tv.flow.game.sim.Tuning

/**
 * What the activity and the tests need from a game view, the Canvas one and the GPU one alike.
 * The game belongs to the view's own thread: the UI thread of [tv.flow.game.GameView], the GL
 * thread of [GameSurface].
 */
interface GameHost {
    /** The game. Only its own thread touches it; anything else goes through [onGameThread]. */
    val game: Game

    /** The activity pauses: stepping stops, the input is dropped, the sound pauses, the game is saved. */
    fun onPause()

    /** The activity resumes. */
    fun onResume()

    /** A Back press that reached the activity without a key event. */
    fun onBackPressed()

    /** Runs `block` with the game on the thread that owns it and returns its result, waiting for it; for the tests. */
    fun <T> onGameThread(block: (Game) -> T): T
}

/**
 * The game on the GPU: a [GlView] with the [OverlayView] over it. It owns the [Game], the
 * input, the audio engine and saving as the Canvas view does, but the game belongs to the GL
 * thread, which steps it before each frame ([GlRenderer]). The UI thread forwards the controls
 * to it ([InputBridge]), draws the text and tells it to pause and to resume.
 */
class GameSurface(context: Context) : FrameLayout(context), GameHost {
    override val game: Game = Game(System.currentTimeMillis())

    internal val textOverlay = OverlayView(context)
    private val renderer = GlRenderer(this)
    private val glView = GlView(context, renderer)
    private val audio = AudioEngine(context)
    private val prefs = Preferences(context)
    private val controls = InputBridge(context)
    private val gameThread = GameThread { runnable -> glView.queueEvent(runnable) }

    /** Set by the activity: called on the UI thread once the player asked to leave the game. */
    var onExit: (() -> Unit)? = null

    /**
     * Set by the activity: called once, on the UI thread, when the GPU view could not be made.
     * The activity then shows the Canvas view instead.
     */
    var onFallback: (() -> Unit)? = null

    /** True while the game is stepped: cleared by a pause on the UI thread, set by a resume on the GL thread. */
    @Volatile internal var stepping = false
        private set

    /** True once the GPU view failed: it draws nothing more and the Canvas view takes over. */
    @Volatile internal var failed = false
        private set

    /**
     * In a debug build the picture keeps its full internal size whatever a frame costs, so that
     * screenshots from a software renderer show it as a television would.
     */
    internal val fixedSize = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    // Everything from here on belongs to the GL thread.
    private var lastFrameNanos = 0L
    private var pendingNanos = 0L
    private var depth = 0
    private var campaign = CreatureKind.SNAKE
    private var state = GameState.CONTROLS

    /** Set on the UI thread when the view's visibility changed; the next frame then counts as no time. */
    @Volatile private var clockDirty = false

    private val resumeFrame = Runnable { resumeOnGlThread() }
    private val saveFrame = Runnable { prefs.save(game.toSave()) }

    init {
        id = R.id.game_view
        isFocusable = true
        isFocusableInTouchMode = true
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        setBackgroundColor(Color.BLACK)
        game.applySave(prefs.load())
        depth = game.depth
        campaign = game.campaign
        state = game.state
        audio.setScene(depth, levelsOf(campaign), state)
        val fill = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        addView(glView, fill)
        addView(textOverlay, FrameLayout.LayoutParams(fill))
    }

    /**
     * GL thread, before each frame: steps the game by the time since the previous frame and hands
     * out what happened.
     */
    internal fun step(): Float {
        if (!stepping) {
            lastFrameNanos = 0L
            return 0f
        }
        val now = System.nanoTime()
        val sinceLast = (now - lastFrameNanos).coerceIn(0L, MAX_FRAME_NANOS)
        val elapsed = if (lastFrameNanos == 0L || clockDirty) 0L else sinceLast
        clockDirty = false
        lastFrameNanos = now
        pendingNanos += elapsed

        var steps = 0
        while (pendingNanos >= STEP_NANOS && steps < MAX_STEPS) {
            controls.take()
            game.update(Tuning.STEP, controls.input)
            pendingNanos -= STEP_NANOS
            steps++
        }
        // More than six steps behind: drop the backlog instead of catching up.
        if (steps == MAX_STEPS) pendingNanos = 0L
        deliver()
        return steps * Tuning.STEP
    }

    /**
     * GL thread: hands the events of the last steps to the effects and the sound, saves, and
     * keeps the scene current.
     */
    private fun deliver() {
        val events = game.drainEvents()
        if (events.isNotEmpty()) {
            renderer.onEvents(events)
            for (i in events.indices) {
                val event = events[i]
                audio.onEvent(event)
                if (event is GameEvent.GameStart) save()
            }
        }

        val newDepth = game.depth
        val newCampaign = game.campaign
        val newState = game.state
        if (newDepth != depth || newCampaign != campaign || newState != state) {
            // The new creature is unlocked, or creditsSeen set, only when COMPLETE ends:
            // save then, not on the event.
            if (state == GameState.COMPLETE) save()
            depth = newDepth
            campaign = newCampaign
            state = newState
            audio.setScene(depth, levelsOf(campaign), state)
        }

        if (game.exitRequested) {
            post { onExit?.invoke() }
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

    /** GL thread, once, when the GPU view cannot go on: the Canvas view takes over. */
    internal fun glFailed(error: RuntimeException) {
        if (failed) return
        failed = true
        stepping = false
        Log.e(TAG, "the GPU view failed; the Canvas view takes over", error)
        post { onFallback?.invoke() }
    }

    /** The activity pauses: stepping stops, the input is dropped, the sound pauses, the game is saved. */
    override fun onPause() {
        stepping = false
        controls.clear()
        audio.pause()
        glView.queueEvent(saveFrame)
        glView.onPause()
    }

    /** The activity resumes: the sound comes back, and the game goes on from where it was. */
    override fun onResume() {
        glView.onResume()
        glView.queueEvent(resumeFrame)
        audio.resume()
        audio.start()
    }

    /** GL thread: the creature retires to the safe pause plane while the app was away. */
    private fun resumeOnGlThread() {
        if (game.state == GameState.PLAY) game.pause()
        lastFrameNanos = 0L
        pendingNanos = 0L
        stepping = true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        controls.key(keyCode, down = true, repeat = event.repeatCount) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        controls.key(keyCode, down = false, repeat = 0) || super.onKeyUp(keyCode, event)

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        controls.motion(event) || super.onGenericMotionEvent(event)

    override fun onBackPressed() = controls.back()

    override fun <T> onGameThread(block: (Game) -> T): T = gameThread.call(game, block)

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        // Keys that were held do not report their release after a change of focus.
        if (!hasWindowFocus) controls.clear()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        clockDirty = true
        if (visibility != VISIBLE) controls.clear()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        controls.attach()
        requestFocus()
    }

    override fun onDetachedFromWindow() {
        controls.detach()
        audio.release()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val TAG = "fl0w-gl"

        /** [Tuning.STEP] in nanoseconds. */
        const val STEP_NANOS = 1_000_000_000L / 60

        /** A frame is clamped to this much time (0.1 s), which allows at most [MAX_STEPS] steps. */
        const val MAX_FRAME_NANOS = 100_000_000L
        const val MAX_STEPS = 6
    }
}
