package tv.flow.game.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamFormatTest {
    @Test
    fun aBlockIs1024StereoFramesOf16Bit() {
        assertEquals(44100, StreamFormat.SAMPLE_RATE)
        assertEquals(2, StreamFormat.CHANNELS)
        assertEquals(4, StreamFormat.FRAME_BYTES)
        assertEquals(1024, StreamFormat.BLOCK_FRAMES)
        assertEquals(4096, StreamFormat.BLOCK_BYTES)
        assertEquals(8, StreamFormat.bytes(2))
    }

    @Test
    fun theBufferIsAtLeastFourBlocksAndInWholeFrames() {
        // A failed query (0 or a negative code) still gives a usable buffer.
        assertEquals(16384, StreamFormat.bufferBytes(0))
        assertEquals(16384, StreamFormat.bufferBytes(-2))
        // The platform minimum wins when it is larger.
        assertEquals(20000, StreamFormat.bufferBytes(20000))
        // ... and is rounded up to whole frames.
        assertEquals(20004, StreamFormat.bufferBytes(20001))
        assertEquals(16388, StreamFormat.bufferBytes(16386))
    }

    @Test
    fun blocksRoundUp() {
        assertEquals(0, StreamFormat.blocks(0))
        assertEquals(1, StreamFormat.blocks(1))
        assertEquals(1, StreamFormat.blocks(1024))
        assertEquals(2, StreamFormat.blocks(1025))
        assertEquals(44, StreamFormat.blocks(44100))
    }

    @Test
    fun timeConversions() {
        assertEquals(1000, StreamFormat.millis(44100))
        assertEquals(23, StreamFormat.millis(1024))
        assertEquals(44100, StreamFormat.frames(1000))
        assertEquals(1014, StreamFormat.frames(23))
    }

    @Test
    fun theFadeOutLastsAQuarterSecond() {
        // 11 blocks of 23 ms: a quarter of a second, inside which the synth has faded out.
        assertEquals(11, StreamFormat.FADE_BLOCKS)
        assertEquals(11264, StreamFormat.FADE_BLOCKS * StreamFormat.BLOCK_FRAMES)
    }
}
