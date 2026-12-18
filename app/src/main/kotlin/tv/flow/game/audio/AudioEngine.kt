package tv.flow.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState

/**
 * Plays the synth. Calls from any thread are handed to the synth thread through a bounded queue
 * and never wait for it. Audio focus is requested on start, given up on pause and release, and
 * sound stops by itself when focus is lost. Whatever fails is logged once; the game goes on.
 */
class AudioEngine(context: Context) {
    private val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val manager: AudioManager? = (context.applicationContext ?: context)
        .getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val queue = AudioQueue(StreamFormat.QUEUE_CAPACITY)
    private val focus = FocusGate()
    private val lifecycle = Any()
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change -> onFocusChange(change) }

    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var thread: StreamThread? = null

    @Volatile
    private var warned: Boolean = false

    /** Starts output on a background thread. Safe to call again. */
    fun start() {
        synchronized(lifecycle) {
            val t = thread ?: StreamThread(queue, attributes) { e -> warn(e) }.also {
                thread = it
                it.start()
            }
            resumeLocked(t)
        }
    }

    fun pause() {
        synchronized(lifecycle) {
            focus.stopped()
            abandonFocusLocked()
            val t = thread ?: return
            t.streaming = false
            queue.offerFlag(AudioQueue.PAUSED, true)
        }
    }

    fun resume() {
        synchronized(lifecycle) {
            val t = thread ?: return
            resumeLocked(t)
        }
    }

    fun release() {
        synchronized(lifecycle) {
            focus.stopped()
            abandonFocusLocked()
            val t = thread ?: return
            thread = null
            t.stop()
            queue.clear()
            // The thread lets go of its track when it sees `stop`; wait a moment so that a
            // following `start` does not find the old track still open.
            t.joinQuietly(RELEASE_WAIT_MS)
        }
    }

    /** Queues the event; it sounds a block or two later. */
    fun onEvent(event: GameEvent) {
        if (thread != null) queue.offerEffect(event)
    }

    fun setScene(depth: Int, maxDepth: Int, state: GameState) {
        queue.offerScene(depth, maxDepth, state)
    }

    fun setMuted(muted: Boolean) {
        queue.offerFlag(AudioQueue.MUTED, muted)
    }

    /** `start` or `resume`: the game wants sound; focus is asked for when it is not held. */
    private fun resumeLocked(t: StreamThread) {
        focus.started()
        val on = if (focus.allowed) {
            true
        } else {
            val action = focus.requested(requestFocusLocked())
            action == FocusAction.PLAY || action == FocusAction.RESUME
        }
        t.streaming = on
        if (on) queue.offerFlag(AudioQueue.PAUSED, false)
    }

    /** Asks the system for focus; the request is kept for abandoning it later. */
    private fun requestFocusLocked(): FocusAnswer {
        val m = manager ?: return FocusAnswer.FAILED
        return try {
            val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
                .also { focusRequest = it }
            when (m.requestAudioFocus(request)) {
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> FocusAnswer.GRANTED
                AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> FocusAnswer.DELAYED
                else -> FocusAnswer.FAILED
            }
        } catch (e: Exception) {
            warn(e)
            FocusAnswer.FAILED
        }
    }

    private fun abandonFocusLocked() {
        val request = focusRequest ?: return
        focusRequest = null
        val m = manager ?: return
        try {
            m.abandonAudioFocusRequest(request)
        } catch (e: Exception) {
            warn(e)
        }
    }

    /** The system's message about focus; may arrive on any thread. */
    private fun onFocusChange(change: Int) {
        synchronized(lifecycle) {
            val message = when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> FocusChange.GAIN
                AudioManager.AUDIOFOCUS_LOSS -> FocusChange.LOSS
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> FocusChange.LOSS_TRANSIENT
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> FocusChange.LOSS_TRANSIENT_CAN_DUCK
                else -> FocusChange.UNKNOWN
            }
            val t = thread ?: return
            when (focus.onChange(message)) {
                FocusAction.PLAY, FocusAction.RESUME -> {
                    t.streaming = true
                    queue.offerFlag(AudioQueue.PAUSED, false)
                }
                FocusAction.STOP -> {
                    t.streaming = false
                    queue.offerFlag(AudioQueue.PAUSED, true)
                }
                FocusAction.NONE -> Unit
            }
        }
    }

    private fun warn(e: Throwable) {
        if (warned) return
        warned = true
        Log.w(TAG, "audio failed; continuing in silence", e)
    }

    private companion object {
        const val TAG = "fl0w-audio"
        const val RELEASE_WAIT_MS = 200L
    }
}
