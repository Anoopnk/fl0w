package tv.flow.game.audio

import android.media.AudioAttributes
import android.media.AudioTrack
import android.os.Process
import tv.flow.game.synth.SynthEngine

/**
 * The one background thread of the audio engine. It owns the synth and the track: it takes the
 * commands of the queue, renders block after block and writes them while sound is wanted, and
 * sleeps otherwise. Nothing that fails here can reach the game: every failure is reported once
 * through [warn] and leaves the thread running in silence.
 */
internal class StreamThread(
    private val queue: AudioQueue,
    attributes: AudioAttributes,
    private val warn: (Throwable) -> Unit,
) {
    private val thread = Thread({ loop() }, NAME)
    private val output = TrackOutput(attributes, warn)

    /** False ends the loop; the thread cannot be restarted. */
    @Volatile
    var running: Boolean = true
        private set

    /** True while the track should be fed: focus and the game's lifecycle say sound may play. */
    @Volatile
    var streaming: Boolean = false

    // Below: state of the loop, touched by the thread only.
    private var muted: Boolean = false
    private var track: AudioTrack? = null
    private var playing: Boolean = false

    /** Set when the track could not be opened or stopped working; the thread stays silent then. */
    private var broken: Boolean = false

    /** Blocks still to write after sound stopped being wanted, so that a fade-out is heard. */
    private var fade: Int = 0
    private var shortWrites: Int = 0

    fun start() {
        thread.start()
    }

    fun stop() {
        streaming = false
        running = false
    }

    /** Waits for the thread to end, for at most `millis`. */
    fun joinQuietly(millis: Long) {
        try {
            thread.join(millis)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun loop() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        } catch (e: RuntimeException) {
            // The default priority will do.
        }
        val synth = SynthEngine(StreamFormat.SAMPLE_RATE)
        val pcm = ShortArray(StreamFormat.BLOCK_FRAMES * StreamFormat.CHANNELS)
        try {
            while (running) {
                val audible = streaming && !muted && !broken
                applyQueue(synth, audible)
                if (audible) fade = StreamFormat.FADE_BLOCKS
                if (track == null && !audible) fade = 0
                if (!audible && fade == 0) {
                    if (playing) {
                        track?.let { output.pause(it) }
                        playing = false
                    }
                    sleepIdle()
                    continue
                }
                val t = track ?: output.open().also { track = it }
                if (t == null) {
                    giveUp()
                    continue
                }
                val frames = synth.render(pcm, StreamFormat.BLOCK_FRAMES)
                val shorts = frames * StreamFormat.CHANNELS
                val written = if (frames > 0) output.write(t, pcm, shorts) else 0
                if (written < 0) {
                    output.release(t)
                    giveUp()
                    continue
                }
                shortWrites = if (written < shorts) shortWrites + 1 else 0
                if (!playing && !output.play(t)) {
                    output.release(t)
                    giveUp()
                    continue
                }
                playing = true
                if (shortWrites > StreamFormat.FADE_BLOCKS) {
                    // The track stopped taking data; start it again from the next block.
                    output.pause(t)
                    playing = false
                    shortWrites = 0
                }
                if (!audible) fade--
            }
        } catch (e: Throwable) {
            warn(e)
        } finally {
            track?.let { output.release(it) }
            synth.release()
        }
    }

    /** Applies every queued command; effects that nobody would hear are dropped. */
    private fun applyQueue(synth: SynthEngine, live: Boolean) {
        while (queue.take()) {
            when (queue.kind) {
                AudioQueue.SCENE -> synth.setScene(queue.depth, queue.maxDepth, queue.state)
                AudioQueue.MUTED -> {
                    muted = queue.flag
                    synth.setMuted(muted)
                }
                AudioQueue.PAUSED -> synth.setPaused(queue.flag)
                AudioQueue.EFFECT -> {
                    val event = queue.event
                    if (live && event != null) synth.onEvent(event)
                }
            }
        }
    }

    /** After the track was let go: nothing more is written until the engine is started anew. */
    private fun giveUp() {
        track = null
        playing = false
        broken = true
        fade = 0
    }

    private fun sleepIdle() {
        try {
            Thread.sleep(IDLE_MS)
        } catch (e: InterruptedException) {
            // Woken early: the loop looks at the flags again.
        }
    }

    private companion object {
        const val NAME = "fl0w-audio"
        const val IDLE_MS = 20L
    }
}
