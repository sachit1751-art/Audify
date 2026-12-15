package com.music.audify.playback.sing

import com.music.audify.playback.audio.AudioBlock
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random
import kotlin.math.PI
import kotlin.math.sin

class VocalStemProcessorTest {
    private class Source(override val store: StemStore) : VocalStemProcessor.Source {
        @Volatile var enabled = false
        override val onNow: Boolean get() = enabled
        override val levelNow = 0f
    }

    @Test fun disabledProcessorPassesPcmThroughExactly() {
        val root = kotlin.io.path.createTempDirectory("sing-pass").toFile()
        val source = Source(StemStore(root))
        val processor = VocalStemProcessor(source)
        try {
            processor.configure(48_000, 2)
            processor.setTrack("track", 5_000_000L)
            val block = AudioBlock(2, 256)
            block.reset(256)
            for (i in 0 until block.sampleCount) block.samples[i] = (i % 17 - 8) / 10f
            val original = block.samples.copyOf(block.sampleCount)
            processor.process(block)
            assertArrayEquals(original, block.samples.copyOf(block.sampleCount), 0f)
        } finally {
            processor.close()
            root.deleteRecursively()
        }
    }

    @Test fun alignedQuickStemIsSubtractedFromPlaybackPcm() {
        val root = kotlin.io.path.createTempDirectory("sing-stem").toFile()
        val store = StemStore(root)
        val source = Source(store).apply { enabled = true }
        val processor = VocalStemProcessor(source)
        val id = "track"
        val rate = 44_100
        val frames = rate * 8
        val quick = requireNotNull(store.quick)
        quick.pcm(id).outputStream().buffered().use { output ->
            for (frame in 0 until frames) {
                val sample = (sin(2.0 * PI * 440.0 * frame / rate) * 0.25 * 32767).toInt().toShort()
                output.write(sample.toInt() and 0xff)
                output.write((sample.toInt() shr 8) and 0xff)
                output.write(sample.toInt() and 0xff)
                output.write((sample.toInt() shr 8) and 0xff)
            }
        }
        quick.writeMeta(id, StemStore.Meta(rate, frames.toLong(), complete = true, method = Separation.QUICK.name))
        try {
            processor.configure(rate, 2)
            processor.setTrack(id, 8_000_000L)
            // Start from a mid-song seek, not frame zero. The playback owner
            // must seed the processor with the player's current media position.
            processor.setPositionUs(2_000_000L)
            var frame = rate * 2
            repeat(190) {
                val block = AudioBlock(2, 1024)
                block.reset(1024)
                for (i in 0 until 1024) {
                    val sample = (sin(2.0 * PI * 440.0 * (frame + i) / rate) * 0.25).toFloat()
                    block.samples[i * 2] = sample
                    block.samples[i * 2 + 1] = sample
                }
                processor.setPositionUs(frame * 1_000_000L / rate)
                processor.process(block)
                frame += 1024
            }
            val deadline = System.currentTimeMillis() + 5_000L
            while (processor.alignment.first != id && System.currentTimeMillis() < deadline) {
                Thread.sleep(100)
            }
            assertTrue("quick stem should align to the playing track: ${processor.alignment}", processor.alignment.first == id)
            var lastRms = 1f
            repeat(4) {
                val block = AudioBlock(2, 1024)
                block.reset(1024)
                for (i in 0 until 1024) {
                    val sample = (sin(2.0 * PI * 440.0 * (frame + i) / rate) * 0.25).toFloat()
                    block.samples[i * 2] = sample
                    block.samples[i * 2 + 1] = sample
                }
                processor.setPositionUs(frame * 1_000_000L / rate)
                processor.process(block)
                frame += 1024
                lastRms = kotlin.math.sqrt(block.samples.take(block.sampleCount).map { it * it }.average()).toFloat()
            }
            assertTrue("aligned vocals should be attenuated; RMS=$lastRms", lastRms < 0.25f * 0.5f)
        } finally {
            processor.close()
            root.deleteRecursively()
        }
    }

    @Test fun alignedFullModelStemIsSubtractedWhenTemporaryQuickStemIsGone() {
        val root = kotlin.io.path.createTempDirectory("sing-full-stem").toFile()
        val store = StemStore(root)
        val source = Source(store).apply { enabled = true }
        val processor = VocalStemProcessor(source)
        val id = "track"
        val rate = 44_100
        val frames = rate * 8
        store.pcm(id).outputStream().buffered().use { output ->
            for (frame in 0 until frames) {
                val sample = (sin(2.0 * PI * 440.0 * frame / rate) * 0.25 * 32767).toInt().toShort()
                output.write(sample.toInt() and 0xff)
                output.write((sample.toInt() shr 8) and 0xff)
                output.write(sample.toInt() and 0xff)
                output.write((sample.toInt() shr 8) and 0xff)
            }
        }
        store.writeMeta(id, StemStore.Meta(rate, frames.toLong(), complete = true, method = Separation.FULL.name))
        store.quick?.delete(id)
        try {
            processor.configure(rate, 2)
            processor.setTrack(id, 8_000_000L)
            processor.setPositionUs(2_000_000L)
            var frame = rate * 2
            repeat(190) {
                val block = AudioBlock(2, 1024)
                block.reset(1024)
                for (i in 0 until 1024) {
                    val sample = (sin(2.0 * PI * 440.0 * (frame + i) / rate) * 0.25).toFloat()
                    block.samples[i * 2] = sample
                    block.samples[i * 2 + 1] = sample
                }
                processor.setPositionUs(frame * 1_000_000L / rate)
                processor.process(block)
                frame += 1024
            }
            val deadline = System.currentTimeMillis() + 5_000L
            while (processor.alignment.first != id && System.currentTimeMillis() < deadline) Thread.sleep(100)
            assertTrue("full model stem should align: ${processor.alignment}", processor.alignment.first == id)
            var lastRms = 1f
            repeat(4) {
                val block = AudioBlock(2, 1024)
                block.reset(1024)
                for (i in 0 until 1024) {
                    val sample = (sin(2.0 * PI * 440.0 * (frame + i) / rate) * 0.25).toFloat()
                    block.samples[i * 2] = sample
                    block.samples[i * 2 + 1] = sample
                }
                processor.setPositionUs(frame * 1_000_000L / rate)
                processor.process(block)
                frame += 1024
                lastRms = kotlin.math.sqrt(block.samples.take(block.sampleCount).map { it * it }.average()).toFloat()
            }
            assertTrue("full-model vocals should be attenuated without a quick stem; RMS=$lastRms", lastRms < 0.25f * 0.5f)
        } finally {
            processor.close()
            root.deleteRecursively()
        }
    }

    @Test fun completedFullStemRefreshesTheCurrentTrackWithoutAQueueChange() {
        val root = kotlin.io.path.createTempDirectory("sing-live-upgrade").toFile()
        val store = StemStore(root)
        val source = Source(store).apply { enabled = true }
        val processor = VocalStemProcessor(source)
        val id = "track"
        val rate = 8_000
        val frames = rate * 8
        val quick = requireNotNull(store.quick)
        fun writeStem(target: StemStore) {
            target.pcm(id).outputStream().buffered().use { output ->
                for (frame in 0 until frames) {
                    val sample = (sin(2.0 * PI * 440.0 * frame / rate) * 0.25 * 32767).toInt().toShort()
                    output.write(sample.toInt() and 0xff)
                    output.write((sample.toInt() shr 8) and 0xff)
                    output.write(sample.toInt() and 0xff)
                    output.write((sample.toInt() shr 8) and 0xff)
                }
            }
            target.writeMeta(id, StemStore.Meta(rate, frames.toLong(), complete = true))
        }
        writeStem(quick)
        try {
            processor.configure(rate, 2)
            processor.setTrack(id, 8_000_000L)
            var frame = 0
            repeat(40) {
                val block = AudioBlock(2, 256)
                block.reset(256)
                for (i in 0 until 256) {
                    val sample = (sin(2.0 * PI * 440.0 * (frame + i) / rate) * 0.25).toFloat()
                    block.samples[i * 2] = sample
                    block.samples[i * 2 + 1] = sample
                }
                processor.process(block)
                frame += 256
            }

            // The full model finishes while this exact media item is still
            // playing. The old quick reader is removed, as SingEngine does.
            writeStem(store)
            quick.delete(id)
            processor.refreshStem(id)

            repeat(80) {
                val block = AudioBlock(2, 256)
                block.reset(256)
                for (i in 0 until 256) {
                    val sample = (sin(2.0 * PI * 440.0 * (frame + i) / rate) * 0.25).toFloat()
                    block.samples[i * 2] = sample
                    block.samples[i * 2 + 1] = sample
                }
                processor.process(block)
                frame += 256
            }
            val deadline = System.currentTimeMillis() + 5_000L
            while (processor.alignment.first != id && System.currentTimeMillis() < deadline) Thread.sleep(50)
            assertTrue("the current track must realign to the completed full stem", processor.alignment.first == id)

            val block = AudioBlock(2, 2_048)
            block.reset(2_048)
            for (i in 0 until 2_048) {
                val sample = (sin(2.0 * PI * 440.0 * (frame + i) / rate) * 0.25).toFloat()
                block.samples[i * 2] = sample
                block.samples[i * 2 + 1] = sample
            }
            processor.process(block)
            val rms = kotlin.math.sqrt(block.samples.take(block.sampleCount).map { it * it }.average()).toFloat()
            assertTrue("completed full stem should be applied without changing songs; RMS=$rms", rms < 0.125f)
        } finally {
            processor.close()
            root.deleteRecursively()
        }
    }

    @Test fun nonPeriodicPolarityInvertedStemIsAlignedAndSubtracted() {
        val root = kotlin.io.path.createTempDirectory("sing-linear-correlation").toFile()
        val store = StemStore(root)
        val source = Source(store).apply { enabled = true }
        val processor = VocalStemProcessor(source)
        val id = "noise-track"
        val rate = 8_000
        val frames = rate * 6
        val offset = rate / 20 // 50 ms decoder priming difference.
        val random = Random(42)
        val music = FloatArray(frames) { random.nextFloat() * 0.4f - 0.2f }
        val quick = requireNotNull(store.quick)
        quick.pcm(id).outputStream().buffered().use { output ->
            for (frame in 0 until frames) {
                val aligned = if (frame >= offset) -music[frame - offset] else 0f
                val sample = (aligned * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                output.write(sample.toInt() and 0xff)
                output.write((sample.toInt() ushr 8) and 0xff)
                output.write(sample.toInt() and 0xff)
                output.write((sample.toInt() ushr 8) and 0xff)
            }
        }
        quick.writeMeta(id, StemStore.Meta(rate, frames.toLong(), complete = true, method = Separation.QUICK.name))
        try {
            processor.configure(rate, 2)
            processor.setTrack(id, frames * 1_000_000L / rate)
            var frame = 0
            while (frame < rate * 3) {
                val count = minOf(256, rate * 3 - frame)
                val block = AudioBlock(2, count)
                block.reset(count)
                for (i in 0 until count) {
                    block.samples[i * 2] = music[frame + i]
                    block.samples[i * 2 + 1] = music[frame + i]
                }
                processor.process(block)
                frame += count
            }
            val deadline = System.currentTimeMillis() + 5_000L
            while (processor.alignment.first != id && System.currentTimeMillis() < deadline) Thread.sleep(50)
            assertTrue("non-periodic stem must align: ${processor.alignment}", processor.alignment.first == id)
            assertTrue("50 ms priming offset must be recovered: ${processor.alignment.second}", processor.alignment.second == offset.toLong())
            assertTrue("inverted stem polarity must be corrected", processor.alignmentPolarity == -1f)

            val block = AudioBlock(2, 16_000)
            block.reset(16_000)
            for (i in 0 until 16_000) {
                block.samples[i * 2] = music[frame + i]
                block.samples[i * 2 + 1] = music[frame + i]
            }
            processor.process(block)
            val rms = kotlin.math.sqrt(block.samples.take(block.sampleCount).map { it * it }.average()).toFloat()
            assertTrue("polarity-corrected stem must actually be subtracted; RMS=$rms", rms < 0.02f)
        } finally {
            processor.close()
            root.deleteRecursively()
        }
    }

}
