package com.music.audify.playback.audio

import com.music.audify.ui.AudioVisualizerFrame
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.LockSupport

/**
 * Moves visualizer work off Media3's audio-renderer thread.
 *
 * The audio thread is the sole producer and only performs mono down-mixing,
 * decimation and bounded copies into a preallocated SPSC ring. A daemon worker
 * is the sole consumer and owns the FFT instance. If it ever falls behind, new
 * visualizer samples are overwritten from the oldest end rather than blocking
 * playback or allowing a backlog of stale data. The 4,096-sample queue bounds
 * retained history to about 186 ms at 44.1 kHz after 2x decimation.
 */
internal class AudioSpectrumWorker(
    private val onLevels: (AudioVisualizerFrame) -> Unit,
) {
    private val queue = FloatArray(QUEUE_CAPACITY)

    // SPSC cursors. Volatile publication makes the producer's sample writes
    // visible before writeSequence advances, without a mutex in audio callbacks.
    @Volatile
    private var writeSequence = 0L

    private val readSequence = AtomicLong(0L)

    @Volatile
    private var resetGeneration = 0

    @Volatile
    private var inputSampleRate = 0

    @Volatile
    private var workerThread: Thread? = null

    @Volatile
    private var running = false

    private val startLock = Any()

    // Producer-thread-owned decimation phase; preserved across PCM blocks.
    private var decimationPhase = 0

    /** Called during sink configuration, before the first audio block arrives. */
    fun start(sampleRate: Int) {
        inputSampleRate = sampleRate / DECIMATION
        readSequence.set(writeSequence)
        resetGeneration++
        synchronized(startLock) {
            val previous = workerThread
            if (previous?.isAlive == true && running) return
            if (previous?.isAlive == true) previous.join()
            running = true
            val worker = Thread(::consume, THREAD_NAME).apply {
                isDaemon = true
                // Keep the analyser below the playback and UI threads. If the
                // device is busy, the bounded queue sheds visual data instead.
                priority = Thread.NORM_PRIORITY - 1
            }
            workerThread = worker
            worker.start()
        }
    }

    /**
     * Non-blocking audio-thread handoff. This method never runs the FFT, waits
     * for the consumer, allocates an object, or calls into Compose.
     */
    fun offer(block: AudioBlock) {
        val thread = workerThread ?: return
        if (!thread.isAlive || block.frameCount == 0) return

        val channels = block.channelCount
        val samples = block.samples
        var write = writeSequence
        var droppedOldSamples = false
        for (frame in 0 until block.frameCount) {
            decimationPhase++
            if (decimationPhase < DECIMATION) continue
            decimationPhase = 0

            // Keep the queue at the live edge: when full, atomically advance
            // the consumer cursor so this fresh sample can replace stale data.
            var read = readSequence.get()
            while (write - read >= QUEUE_CAPACITY) {
                val earliestRetained = write - QUEUE_CAPACITY + 1
                if (readSequence.compareAndSet(read, earliestRetained)) {
                    droppedOldSamples = true
                    break
                }
                read = readSequence.get()
            }

            val offset = frame * channels
            var mono = 0f
            for (channel in 0 until channels) mono += samples[offset + channel]
            queue[(write.toInt() and QUEUE_MASK)] = mono / channels
            write++
        }

        if (write != writeSequence) {
            writeSequence = write
            if (droppedOldSamples) resetGeneration++
            LockSupport.unpark(thread)
        }
    }

    /** Drop queued samples and reset the FFT at the next worker boundary. */
    fun reset() {
        decimationPhase = 0
        readSequence.set(writeSequence)
        resetGeneration++
        workerThread?.let(LockSupport::unpark)
    }

    /** Stop and release the worker when its owning audio sink is reset/disposed. */
    fun close() {
        reset()
        running = false
        workerThread?.let(LockSupport::unpark)
    }

    private fun consume() {
        val analyzer = AudioSpectrumAnalyzer()
        var generation = resetGeneration
        var read = readSequence.get()

        try {
            while (running) {
            val latestGeneration = resetGeneration
            if (latestGeneration != generation) {
                analyzer.reset()
                read = readSequence.get()
                generation = latestGeneration
                continue
            }

            val published = writeSequence
            read = readSequence.get()
            if (read >= published) {
                // park() has an unpark permit, so a producer arriving between
                // this check and park() cannot lose the wake-up.
                LockSupport.park(this)
                continue
            }

            val sampleRate = inputSampleRate
            var processed = 0
            while (read < published && processed < MAX_SAMPLES_PER_TURN) {
                if (!running || resetGeneration != generation) break
                val sample = queue[read.toInt() and QUEUE_MASK]
                // Producer may have moved the cursor forward to discard stale
                // samples while this worker was asleep or processing a frame.
                if (!readSequence.compareAndSet(read, read + 1)) {
                    read = readSequence.get()
                    continue
                }
                read++
                processed++
                val frame = analyzer.processMonoSample(sample, sampleRate)
                if (frame != null && running && resetGeneration == generation) onLevels(frame)
            }
            }
        } finally {
            if (workerThread === Thread.currentThread()) workerThread = null
        }
    }

    private companion object {
        const val THREAD_NAME = "Audify-AudioSpectrum"
        const val DECIMATION = 2
        const val QUEUE_CAPACITY = 4_096
        const val QUEUE_MASK = QUEUE_CAPACITY - 1
        const val MAX_SAMPLES_PER_TURN = 512
    }
}
