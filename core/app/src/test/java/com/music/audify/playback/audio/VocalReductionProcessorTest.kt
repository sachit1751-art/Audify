package com.music.audify.playback.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class VocalReductionProcessorTest {
    @Test
    fun strengthIsBoundedAndNonFiniteValuesDisableReduction() {
        val processor = VocalReductionProcessor()
        processor.strength = 1.5f
        assertEquals(1f, processor.strength, 0f)
        processor.strength = Float.NaN
        assertEquals(0f, processor.strength, 0f)
        processor.strength = Float.POSITIVE_INFINITY
        assertEquals(0f, processor.strength, 0f)
    }

    @Test
    fun fullReductionRemovesCentreAndPreservesSideSignal() {
        val processor = VocalReductionProcessor().apply {
            configure(sampleRate = 48_000, channelCount = 2)
            strength = 1f
        }
        val block = AudioBlock(channelCount = 2, capacityFrames = 2).apply {
            samples[0] = 0.8f
            samples[1] = 0.8f
            samples[2] = 0.6f
            samples[3] = -0.6f
            setFrameCount(2)
        }

        processor.process(block)

        assertEquals(0f, block.samples[0], 0.0001f)
        assertEquals(0f, block.samples[1], 0.0001f)
        assertEquals(0.6f, block.samples[2], 0.0001f)
        assertEquals(-0.6f, block.samples[3], 0.0001f)
    }

    @Test
    fun monoAndDisabledProcessingAreByteIdentical() {
        val mono = AudioBlock(channelCount = 1, capacityFrames = 2).apply {
            samples[0] = 0.25f
            samples[1] = -0.5f
            setFrameCount(2)
        }
        val monoProcessor = VocalReductionProcessor().apply {
            configure(sampleRate = 44_100, channelCount = 1)
            strength = 1f
        }
        monoProcessor.process(mono)
        assertEquals(0.25f, mono.samples[0], 0f)
        assertEquals(-0.5f, mono.samples[1], 0f)

        val stereo = AudioBlock(channelCount = 2, capacityFrames = 1).apply {
            samples[0] = 0.4f
            samples[1] = 0.2f
            setFrameCount(1)
        }
        val disabled = VocalReductionProcessor().apply { configure(48_000, 2) }
        disabled.process(stereo)
        assertEquals(0.4f, stereo.samples[0], 0f)
        assertEquals(0.2f, stereo.samples[1], 0f)
    }
}
