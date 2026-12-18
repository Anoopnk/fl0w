package tv.flow.game.audio

import kotlin.math.max

/** The shape of the stream: sample rate, block and buffer sizes. */
internal object StreamFormat {
    const val SAMPLE_RATE = 44100
    const val CHANNELS = 2

    /** Frames rendered in one pass; 1024 frames are 23 ms. */
    const val BLOCK_FRAMES = 1024
    const val FRAME_BYTES = CHANNELS * 2
    const val BLOCK_BYTES = BLOCK_FRAMES * FRAME_BYTES

    /** Blocks rendered after a pause was asked for, so that the synth's fade-out is heard, not cut. */
    const val FADE_BLOCKS = 11
    const val QUEUE_CAPACITY = 32

    /** Bytes of one frame. */
    fun bytes(frames: Int): Int = frames * FRAME_BYTES

    /** Track buffer: the platform's minimum, or four blocks, whichever is larger, in whole frames. */
    fun bufferBytes(minimumBytes: Int): Int {
        val wanted = max(minimumBytes, 4 * BLOCK_BYTES)
        val frames = (wanted + FRAME_BYTES - 1) / FRAME_BYTES
        return frames * FRAME_BYTES
    }

    /** Whole blocks that cover `frames`. */
    fun blocks(frames: Int): Int = (frames + BLOCK_FRAMES - 1) / BLOCK_FRAMES

    fun millis(frames: Int): Int = frames * 1000 / SAMPLE_RATE

    fun frames(millis: Int): Int = millis * SAMPLE_RATE / 1000
}
