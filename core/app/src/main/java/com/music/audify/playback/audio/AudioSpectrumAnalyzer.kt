package com.music.audify.playback.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt
import com.music.audify.ui.AudioVisualizerFrame

/**
 * Small allocation-free FFT analyser owned by AudioSpectrumWorker.
 *
 * Samples are copied from Audify's decoded Float32 PCM stream. The
 * output is seven smoothed, logarithmically spaced frequency-band levels in
 * the range 0..1. It is deliberately a visualization tap: it never changes
 * the audio block or participates in playback decisions.
 */
internal class AudioSpectrumAnalyzer {
    // Keep the unwindowed rolling input separate: the FFT mutates its work
    // arrays in place, while a 50% overlap reuses the newest half-window.
    private val input = FloatArray(FFT_SIZE)
    private val real = FloatArray(FFT_SIZE)
    private val imaginary = FloatArray(FFT_SIZE)
    private val window = FloatArray(FFT_SIZE) { index ->
        (0.5 - 0.5 * cos(2.0 * PI * index / (FFT_SIZE - 1))).toFloat()
    }
    private val levels = FloatArray(BAND_COUNT)
    private var collected = 0
    private var frameDivider = 0

    /** Returns seven 16-bit band levels in two packed words when a window is ready. */
    fun process(block: AudioBlock, sampleRate: Int): AudioVisualizerFrame? {
        if (sampleRate <= 0 || block.frameCount == 0) return null
        val channels = block.channelCount
        val samples = block.samples
        var updated = false
        for (frame in 0 until block.frameCount) {
            // Convenience block path used by tests; production feeds the
            // analyser from AudioSpectrumWorker's pre-decimated sample queue.
            frameDivider++
            if (frameDivider < DECIMATION) continue
            frameDivider = 0
            val offset = frame * channels
            var mono = 0f
            for (channel in 0 until channels) mono += samples[offset + channel]
            if (processMonoSample(mono / channels, sampleRate / DECIMATION) != null) updated = true
        }
        return if (updated) packLevels() else null
    }

    /** Called by the spectrum worker; never called from the playback renderer. */
    fun processMonoSample(sample: Float, sampleRate: Int): AudioVisualizerFrame? {
        if (sampleRate <= 0) return null
        input[collected++] = sample
        if (collected < FFT_SIZE) return null

        analyse(sampleRate)
        // 50% overlap keeps the display responsive while the larger window
        // resolves bass notes more reliably (about 43 updates/s at 44.1 kHz).
        System.arraycopy(input, HOP_SIZE, input, 0, FFT_SIZE - HOP_SIZE)
        collected = FFT_SIZE - HOP_SIZE
        return packLevels()
    }

    private fun packLevels(): AudioVisualizerFrame {
        var low = 0L
        var high = 0L
        for (band in 0 until 4) {
            val quantized = (levels[band] * 65_535f).roundToInt().coerceIn(0, 65_535)
            low = low or (quantized.toLong() shl (band * 16))
        }
        for (band in 4 until BAND_COUNT) {
            val quantized = (levels[band] * 65_535f).roundToInt().coerceIn(0, 65_535)
            high = high or (quantized.toLong() shl ((band - 4) * 16))
        }
        return AudioVisualizerFrame(low, high)
    }

    private fun analyse(sampleRate: Int) {
        for (i in 0 until FFT_SIZE) {
            real[i] = input[i] * window[i]
            imaginary[i] = 0f
        }

        // In-place radix-2 Cooley-Tukey FFT.
        var j = 0
        for (i in 1 until FFT_SIZE) {
            var bit = FFT_SIZE shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val r = real[i]; real[i] = real[j]; real[j] = r
                val im = imaginary[i]; imaginary[i] = imaginary[j]; imaginary[j] = im
            }
        }

        var size = 2
        while (size <= FFT_SIZE) {
            val half = size / 2
            val angle = (-2.0 * PI / size)
            val stepReal = cos(angle).toFloat()
            val stepImaginary = kotlin.math.sin(angle).toFloat()
            for (start in 0 until FFT_SIZE step size) {
                var twiddleReal = 1f
                var twiddleImaginary = 0f
                for (k in 0 until half) {
                    val even = start + k
                    val odd = even + half
                    val oddReal = real[odd] * twiddleReal - imaginary[odd] * twiddleImaginary
                    val oddImaginary = real[odd] * twiddleImaginary + imaginary[odd] * twiddleReal
                    real[odd] = real[even] - oddReal
                    imaginary[odd] = imaginary[even] - oddImaginary
                    real[even] += oddReal
                    imaginary[even] += oddImaginary
                    val nextReal = twiddleReal * stepReal - twiddleImaginary * stepImaginary
                    twiddleImaginary = twiddleReal * stepImaginary + twiddleImaginary * stepReal
                    twiddleReal = nextReal
                }
            }
            size = size shl 1
        }

        val nyquist = sampleRate / 2f
        for (band in 0 until BAND_COUNT) {
            val lowHz = BAND_EDGES_HZ[band].coerceAtMost(nyquist)
            val highHz = BAND_EDGES_HZ[band + 1].coerceAtMost(nyquist)
            val firstBin = (lowHz * FFT_SIZE / sampleRate).toInt().coerceAtLeast(1)
            val lastBin = (highHz * FFT_SIZE / sampleRate).toInt().coerceAtMost(FFT_SIZE / 2)
            var energy = 0f
            var count = 0
            for (bin in firstBin..lastBin) {
                // Accumulate power directly. Taking a square root for every
                // FFT bin and then squaring it again does no useful work; one
                // square root after the band average produces the same RMS
                // quantity with substantially fewer transcendental ops.
                val realPart = real[bin]
                val imaginaryPart = imaginary[bin]
                energy += realPart * realPart + imaginaryPart * imaginaryPart
                count++
            }
            val rms = if (count == 0) 0f else sqrt(energy / count) * FFT_NORMALIZATION
            // Log compression keeps quieter musical detail visible without
            // allowing a mastered loud track to pin every bar at full height.
            val target = (ln(1f + rms * 90f) / LOG_NORMALIZER).coerceIn(0f, 1f)
            val smoothing = if (target > levels[band]) ATTACK else RELEASE
            levels[band] += (target - levels[band]) * smoothing
        }
    }

    fun reset() {
        collected = 0
        frameDivider = 0
        levels.fill(0f)
        input.fill(0f)
        real.fill(0f)
        imaginary.fill(0f)
    }

    private companion object {
        const val FFT_SIZE = 1_024
        const val HOP_SIZE = FFT_SIZE / 2
        const val DECIMATION = 2
        const val BAND_COUNT = 7
        const val FFT_NORMALIZATION = 4f / FFT_SIZE
        const val ATTACK = 0.62f
        const val RELEASE = 0.24f
        val LOG_NORMALIZER = ln(91f)
        val BAND_EDGES_HZ = floatArrayOf(35f, 120f, 250f, 500f, 1_000f, 2_500f, 6_000f, 16_000f)
    }
}
