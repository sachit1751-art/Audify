package com.music.audify.playback.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import com.music.audify.ui.AudioVisualizerFrame

class AudioSpectrumAnalyzerTest {
    @Test
    fun `silence produces a quiet spectrum`() {
        val analyzer = AudioSpectrumAnalyzer()
        val block = AudioBlock(channelCount = 1, capacityFrames = 2048)
        block.reset(2048)

        val levels = analyzer.process(block, 44_100)

        requireNotNull(levels)
        assertEquals("silence must not animate the bars", AudioVisualizerFrame(), levels)
    }

    @Test
    fun `low frequency tone energizes bass band more than treble`() {
        val analyzer = AudioSpectrumAnalyzer()
        val block = AudioBlock(channelCount = 1, capacityFrames = 2048)
        val toneHz = 80.0
        for (frame in 0 until 2048) {
            block.samples[frame] = (0.5 * sin(2.0 * PI * toneHz * frame / 44_100)).toFloat()
        }
        block.reset(2048)

        val levels = requireNotNull(analyzer.process(block, 44_100))
        fun band(index: Int): Float {
            val packed = if (index < 4) levels.lowBands else levels.highBands
            val slot = if (index < 4) index else index - 4
            return ((packed ushr (slot * 16)) and 0xffffL).toFloat() / 65_535f
        }

        assertTrue("bass band should respond to an 80 Hz tone", band(0) > 0.1f)
        assertTrue("bass energy should exceed high-frequency energy", band(0) > band(5))
    }

    @Test
    fun `half-window hop publishes a second spectrum without waiting for a full new window`() {
        val analyzer = AudioSpectrumAnalyzer()
        val block = AudioBlock(channelCount = 1, capacityFrames = 2048)
        for (frame in 0 until 2048) {
            block.samples[frame] = (0.5 * sin(2.0 * PI * 80.0 * frame / 44_100)).toFloat()
        }
        block.reset(2048)

        assertTrue("first complete FFT window should publish", analyzer.process(block, 44_100) != null)

        // A 50% overlap needs only another 512 decimated samples (1024 PCM frames).
        for (frame in 0 until 1024) {
            block.samples[frame] = (0.5 * sin(2.0 * PI * 80.0 * (2048 + frame) / 44_100)).toFloat()
        }
        block.reset(1024)

        assertTrue("overlapping hop should publish after half a window", analyzer.process(block, 44_100) != null)
    }
}
