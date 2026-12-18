package tv.flow.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/**
 * Opens and drives the `AudioTrack`. Every method swallows what the platform may throw and
 * reports it once through [warn]; the callers only see null, false or a negative count.
 */
internal class TrackOutput(
    private val attributes: AudioAttributes,
    private val warn: (Throwable) -> Unit,
) {
    /** A new streaming track, or null when the device cannot give one. */
    fun open(): AudioTrack? {
        return try {
            val minimum = AudioTrack.getMinBufferSize(
                StreamFormat.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minimum <= 0) {
                warn(IllegalStateException("no output buffer size ($minimum)"))
                null
            } else {
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(StreamFormat.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(StreamFormat.bufferBytes(minimum))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track
                } else {
                    track.release()
                    warn(IllegalStateException("audio track could not be initialised"))
                    null
                }
            }
        } catch (e: Exception) {
            warn(e)
            null
        }
    }

    /** Blocking write of `shorts` samples; the number written, or a negative error code. */
    fun write(track: AudioTrack, pcm: ShortArray, shorts: Int): Int {
        return try {
            track.write(pcm, 0, shorts, AudioTrack.WRITE_BLOCKING)
        } catch (e: Exception) {
            warn(e)
            AudioTrack.ERROR
        }
    }

    /** Starts playback; false if the platform refused. */
    fun play(track: AudioTrack): Boolean {
        return try {
            track.play()
            true
        } catch (e: Exception) {
            warn(e)
            false
        }
    }

    /** Pauses and discards what has not played yet. */
    fun pause(track: AudioTrack) {
        try {
            track.pause()
            track.flush()
        } catch (e: Exception) {
            warn(e)
        }
    }

    fun release(track: AudioTrack) {
        try {
            track.release()
        } catch (e: Exception) {
            warn(e)
        }
    }
}
