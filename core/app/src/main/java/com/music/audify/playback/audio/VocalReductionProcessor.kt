package com.music.audify.playback.audio

/**
 * Conservative centre-channel reduction for stereo PCM. This is not stem
 * separation: centred instruments are reduced with vocals, and non-stereo or
 * non-PCM routes are bypassed by the sink before this processor is reached.
 */
class VocalReductionProcessor : FloatAudioProcessor {
    @Volatile
    var strength: Float = 0f
        set(value) {
            field = value.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
        }

    private var channelCount = 0

    override fun configure(sampleRate: Int, channelCount: Int) {
        this.channelCount = channelCount
    }

    override fun process(block: AudioBlock) {
        val amount = strength
        if (amount <= 0f || channelCount != 2 || block.channelCount != 2 || block.frameCount <= 0) return
        val centreGain = 1f - amount
        val samples = block.samples
        var index = 0
        val end = block.sampleCount
        while (index < end) {
            val left = samples[index]
            val right = samples[index + 1]
            val mid = (left + right) * 0.5f
            val side = (left - right) * 0.5f
            samples[index] = side + mid * centreGain
            samples[index + 1] = -side + mid * centreGain
            index += 2
        }
    }

    override fun flush() = Unit
    override fun reset() {
        channelCount = 0
    }
}
