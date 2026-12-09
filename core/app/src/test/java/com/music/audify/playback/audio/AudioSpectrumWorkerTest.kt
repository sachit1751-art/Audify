package com.music.audify.playback.audio

import com.music.audify.ui.AudioVisualizerFrame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.sin

class AudioSpectrumWorkerTest {
    @Test
    fun `worker publishes real bass energy without running FFT in offer`() {
        val published = CountDownLatch(1)
        val observed = AtomicReference<AudioVisualizerFrame?>(null)
        val callbackThread = AtomicReference<String?>(null)
        val worker = AudioSpectrumWorker { frame ->
            observed.set(frame)
            callbackThread.set(Thread.currentThread().name)
            published.countDown()
        }

        try {
            worker.start(44_100)
            val block = AudioBlock(channelCount = 1, capacityFrames = 1024)
            for (frame in 0 until 1024) {
                block.samples[frame] = (0.5 * sin(2.0 * PI * 80.0 * frame / 44_100)).toFloat()
            }
            block.setFrameCount(1024)

            worker.offer(block)

            assertTrue("worker should publish a spectrum from the queued PCM", published.await(2, TimeUnit.SECONDS))
            assertTrue(
                "FFT callback must run on the dedicated worker, not the caller/audio thread",
                callbackThread.get() == "Audify-AudioSpectrum",
            )
            val frame = requireNotNull(observed.get())
            val bass = (frame.lowBands and 0xffffL).toFloat() / 65_535f
            val treble = ((frame.highBands ushr 32) and 0xffffL).toFloat() / 65_535f
            assertTrue("80 Hz energy should appear in the bass band", bass > 0.1f)
            assertTrue("80 Hz energy should exceed the high-frequency band", bass > treble)
        } finally {
            worker.close()
        }
    }
}
