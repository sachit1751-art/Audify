@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.music.audify.playback.audio

import android.util.Log
import com.music.audify.BuildConfig
import com.music.audify.ui.AudioVisualizerFrame
import com.music.audify.playback.EqualizerProcessor
import com.music.audify.playback.LoudnessProcessor
import com.music.audify.playback.SpatialAudioProcessor
import com.music.audify.playback.TransitionFilterProcessor
import com.music.audify.playback.sing.VocalStemProcessor

/**
 * Composite DSP chain executing Audify's custom audio processors in their canonical sequence:
 *
 * AudioBlock(Float32) -> VocalStemProcessor -> SpatialAudioProcessor -> EqualizerProcessor
 *   -> TransitionFilterProcessor -> LoudnessProcessor -> AudioBlock(Float32)
 *
 * Operates purely on in-place Float32 audio blocks without intermediate fixed-point quantization,
 * preserving full dynamic range and headroom.
 *
 * Loudness normalization is the last stage, and per sink on purpose: each
 * player levels the track *it* is playing, so the two sides of a crossfade are
 * each levelled for their own song — see [LoudnessProcessor]. Last because its
 * limiter has to see the signal every other stage has finished shaping.
 * That limiter is also the equaliser's: [EqualizerProcessor] only takes back
 * half of a boost, and while it is shaping the signal the limiter stays on.
 *
 * ## Staying out of the way
 *
 * Every stage here self-bypasses when its own setting is off, returning before
 * it reads a single sample rather than multiplying through by unity. With all
 * optional stages idle the block leaves this class byte-identical to how it arrived,
 * which is what lets [PcmBoundary]'s power-of-two scaling round-trip 16- and
 * 24-bit integers unchanged — see `PrecisionAudioSink.publishOutputExactness`.
 */
class DspChain(
    val spatial: SpatialAudioProcessor = SpatialAudioProcessor(),
    val equalizer: EqualizerProcessor = EqualizerProcessor(),
    val transition: TransitionFilterProcessor = TransitionFilterProcessor(),
    val loudness: LoudnessProcessor = LoudnessProcessor(),
    val vocalReduction: VocalStemProcessor? = null,
    private val onAudioLevels: ((AudioVisualizerFrame) -> Unit)? = null,
    private val isAudible: () -> Boolean = { true },
    private val isVisualizerVisible: () -> Boolean = { true },
) : FloatAudioProcessor {

    private var currentSampleRate: Int = 0
    private var processCounter: Long = 0L
    private val spectrumWorker = onAudioLevels?.let(::AudioSpectrumWorker)
    private var visualizerWasVisible = false

    override fun configure(sampleRate: Int, channelCount: Int) {
        this.currentSampleRate = sampleRate
        spectrumWorker?.start(sampleRate)
        spatial.configure(sampleRate, channelCount)
        equalizer.configure(sampleRate, channelCount)
        transition.configure(sampleRate, channelCount)
        loudness.configure(sampleRate, channelCount)
        vocalReduction?.configure(sampleRate, channelCount)
    }

    /** A new track has begun gaplessly on this sink; see [LoudnessProcessor.onStreamBoundary]. */
    fun onStreamBoundary() {
        loudness.onStreamBoundary()
        clearSpectrum()
    }

    override fun process(block: AudioBlock) {
        if (block.frameCount == 0) return

        if (BuildConfig.DEBUG) {
            processCounter++
            if (processCounter == 1L || processCounter % 500L == 0L) {
                try {
                    val count = processCounter
                    val frames = block.frameCount
                    val sr = currentSampleRate
                    val spatialOn = spatial.enabled
                    val eqOn = equalizer.isEnabled
                    val karaokeOn = vocalReduction?.enabled == true
                    val transitionOn = transition.isFiltering
                    Log.d(
                        TAG,
                        "process() #$count frames=$frames sr=$sr " +
                        "spatial=$spatialOn karaoke=$karaokeOn eq=$eqOn transition=$transitionOn",
                    )
                } catch (_: Throwable) {
                }
            }
        }

        // Sing must see the decoder's untouched PCM, exactly as Prism does.
        // SpatialAudioProcessor adds delayed cross-feed and changes the stereo
        // phase; running it first makes the alignment ring compare processed
        // playback against stems decoded from the original source. Subtracting
        // those mismatched signals produces the audible doubled/echo effect.
        vocalReduction?.process(block)
        spatial.process(block)
        equalizer.process(block)
        transition.process(block)
        // The equaliser leaves its overs in place for the stages after it to
        // see; the loudness stage's limiter is what catches whatever survives.
        loudness.holdLimiter = equalizer.isShaping
        loudness.process(block)
        // Visual analysis is a non-blocking PCM tap. The FFT runs on its own
        // worker, never on Media3's time-critical audio-renderer thread. It is
        // fully idle when the app has no visible now-playing marker.
        val shouldVisualize = isAudible() && isVisualizerVisible()
        if (shouldVisualize) {
            if (!visualizerWasVisible) spectrumWorker?.reset()
            spectrumWorker?.offer(block)
        } else if (visualizerWasVisible) {
            clearSpectrum()
        }
        visualizerWasVisible = shouldVisualize
    }

    @Suppress("DEPRECATION")
    override fun flush() {
        spatial.flush()
        equalizer.flush()
        transition.flush()
        loudness.flush()
        vocalReduction?.flush()
        clearSpectrum()
    }

    override fun reset() {
        processCounter = 0L
        spatial.reset()
        equalizer.reset()
        transition.reset()
        loudness.reset()
        vocalReduction?.reset()
        spectrumWorker?.close()
        visualizerWasVisible = false
        if (isAudible()) onAudioLevels?.invoke(AudioVisualizerFrame())
    }

    private fun clearSpectrum() {
        spectrumWorker?.reset()
        if (isAudible()) onAudioLevels?.invoke(AudioVisualizerFrame())
    }

    companion object {
        private const val TAG = "DspChain"
    }
}
