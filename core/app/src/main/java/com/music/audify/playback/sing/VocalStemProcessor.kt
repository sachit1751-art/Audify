package com.music.audify.playback.sing

import android.os.Process
import android.util.Log
import androidx.media3.common.util.UnstableApi
import com.music.audify.playback.audio.AudioBlock
import com.music.audify.playback.audio.FloatAudioProcessor
import kotlin.math.exp
import kotlin.math.sqrt
import java.util.concurrent.atomic.AtomicReference

/**
 * Sing's processor: takes the song's separated vocals ([StemStore]) out of the music as it plays, as much as Sing's
 * level says (output = music âˆ’ (1 âˆ’ level) Ã— vocals). Where they don't reach yet, the quick way's stand-ins (done in
 * seconds, 1.8.x) are taken out instead, so Sing takes effect at once and gets better as the separation goes.
 *
 * Subtracting only works when the vocals line up with the music to the sample, and two decodes of a file can differ
 * by a few milliseconds at the start. So the processor never assumes: a background thread keeps the last seconds of
 * what's playing and finds where they match the vocals best (cross-correlation over Â±150 ms); only once they clearly
 * match does the subtraction glide in, and it glides out again if they stop matching. Which song and where in it
 * comes from the owning playback deck (on every seek and media-item transition), so each crossfade deck stays aligned
 * to its own track.
 */
@UnstableApi
class VocalStemProcessor(
    private val sing: Source,
    private val allocRing: (Int) -> FloatArray = ::FloatArray,
    /** Allocates the vocals' read buffers (tests make it run out of memory). */
    private val allocStem: (Int) -> FloatArray = ::FloatArray,
    private val onAlignment: ((String, Long, Float) -> Unit)? = null,
) : FloatAudioProcessor {
    /** What the processor needs from Sing: whether it's on, how much voice to leave, and the vocals. */
    interface Source {
        val onNow: Boolean
        val levelNow: Float
        val store: StemStore
        /** The quick way's stand-ins, used wherever [store]'s vocals don't reach yet (1.8.x). */
        val quickStore: StemStore? get() = store.quick
    }

    /** One store's vocals for the playing song, opened again every quarter second while they're missing or short. */
    private inner class Stems(private val store: () -> StemStore?) {
        var reader: StemStore.Reader? = null
        var readerFor: String? = null
        var mismatchFor: String? = null
        var retryIn = 0
        var short = false
        var buf = FloatArray(0)

        /** Called on the audio thread after a completed stem replaces a partial or missing one. */
        fun invalidate() {
            reader?.close()
            reader = null
            readerFor = null
            retryIn = 0
            short = false
        }

        /** [frames] of [id]'s vocals from song frame [at] into [buf]; how many are real (0 with none). */
        fun read(id: String, at: Long, frames: Int): Int {
            if (readerFor == id && (reader == null || short)) retryIn -= frames
            if (readerFor != id || retryIn <= 0) {
                reader?.close()
                val candidate = store()?.reader(id)
                reader = candidate?.takeIf { it.meta.rate == rate }
                if (candidate != null && reader == null) {
                    val mismatch = "$id:${candidate.meta.rate}:$rate"
                    if (mismatchFor != mismatch) {
                        Log.e(TAG, "Stem sample-rate mismatch id=$id stemRate=${candidate.meta.rate} playbackRate=$rate")
                        mismatchFor = mismatch
                    }
                    candidate.close()
                } else mismatchFor = null
                readerFor = id
                retryIn = rate / 4
            }
            if (buf.size < frames * 2) {
                buf = try { allocStem(frames * 2) } catch (_: OutOfMemoryError) {
                    Log.w(TAG, "out of memory allocating Sing stem buffer for $id")
                    return 0
                }
            }
            val r = reader
            val real = r?.read(at, frames, buf) ?: run { java.util.Arrays.fill(buf, 0, frames * 2, 0f); 0 }
            short = real < frames
            return real
        }

        fun close() { reader?.close(); reader = null; readerFor = null; mismatchFor = null }
    }

    private val full = Stems { sing.store }
    private val quick = Stems { sing.quickStore }
    /** How much of the song's own vocals (rather than the quick way's) is subtracted, gliding between the two. */
    private var blend = 1f

    private var rate = 48_000
    private var channels = 2
    private var songId: String? = null
    private var trackDurationUs = -1L
    private var periodFrames = -1L
    /** The song frame the next input sample is (in the song's own frames). */
    private var position = 0L
    /** Decoder PTS can carry a large container/stream offset; normalize it to the current media-item position. */
    private var presentationTimeOriginUs: Long? = null
    private var inEnergy = 0.0
    private var outEnergy = 0.0
    private var energyFrames = 0L

    private var fade = 0f
    private var gain = 0f

    // What's been playing (mono), for the alignment thread. Allocated lazily only while Sing is on (I75).
    private val ringLock = Any()
    private var ring = FloatArray(0)
    private var ringEnd = 0L
    private var ringSong: String? = null
    private var ringFilled = 0
    /** Song for which allocating Sing's ring buffer hit OutOfMemoryError: Sing stays off for it rather than crashing. */
    private var oomForSong: String? = null

    @Volatile private var lag = 0L
    @Volatile private var matchedFor: String? = null
    /** Sign of the matched stem relative to playback; some decoder paths invert polarity. */
    @Volatile private var polarity = 1f
    /** A seek, a new song or a change of key: the alignment is checked again at once rather than in [RECHECK_MS]. */
    @Volatile private var recheck = false
    private val stemRefresh = AtomicReference<String?>(null)

    /** The offset the vocals are read at, and the song it was found for (null until they line up). */
    val alignment: Pair<String?, Long> get() = matchedFor to lag
    internal val alignmentPolarity: Float get() = polarity

    @Volatile private var alignerParked = false
    private val aligner = Thread({ alignLoop() }, "PrismSingAlign").apply { isDaemon = true; start() }

    val enabled: Boolean get() = sing.onNow

    /** Requests a safe reader/alignment refresh; the audio thread performs the actual close. */
    fun refreshStem(id: String) {
        if (id.isNotBlank()) stemRefresh.set(id)
    }

    override fun configure(sampleRate: Int, channelCount: Int) {
        rate = sampleRate
        channels = channelCount
        Log.i(TAG, "Configured Sing processor sampleRate=$sampleRate channels=$channelCount enabled=${sing.onNow}")
        periodFrames = if (trackDurationUs > 0) trackDurationUs * rate / 1_000_000 else -1L
        synchronized(ringLock) {
            if (ring.isNotEmpty() && (!sing.onNow || ring.size != rate * RING_SECONDS)) {
                ring = FloatArray(0)
                ringSong = null
            }
            ringFilled = 0
        }
        oomForSong = null
    }

    /** Updated by the owning player deck whenever its media item changes. */
    fun setTrack(id: String?, durationUs: Long = -1L) {
        Log.i(TAG, "Track set id=$id durationUs=$durationUs playbackRate=$rate enabled=${sing.onNow}")
        trackDurationUs = durationUs.takeIf { it > 0L } ?: -1L
        if (songId != id) {
            songId = id?.takeIf(String::isNotBlank)
            periodFrames = if (trackDurationUs > 0 && rate > 0) trackDurationUs * rate / 1_000_000 else -1L
            position = 0L
            presentationTimeOriginUs = null
            fade = 0f
            gain = 0f
            matchedFor = null
            lag = 0L
            polarity = 1f
            synchronized(ringLock) { ringFilled = 0; ringSong = null }
            recheck = true
            if (songId != oomForSong) oomForSong = null
        } else if (trackDurationUs > 0 && rate > 0) {
            periodFrames = trackDurationUs * rate / 1_000_000
        }
    }

    /** Presentation time of the next PCM block, in the current media item's timebase. */
    fun setPositionUs(positionUs: Long) {
        if (positionUs >= 0L && rate > 0) {
            val frame = positionUs * rate / 1_000_000
            if (kotlin.math.abs(frame - position) > rate / 20) {
                position = frame
                presentationTimeOriginUs = null
                fade = 0f
                // A previous correlation belongs to the old playback window.
                // Do not keep subtracting with its offset while the new window
                // is still being collected and matched.
                matchedFor = null
                lag = 0L
                polarity = 1f
                recheck = true
                synchronized(ringLock) { ringFilled = 0 }
            }
        }
    }

    /**
     * Map the sink's absolute decoder PTS onto this media item's frame timeline.
     * Some remote/container streams begin with a large timestamp offset. Treating
     * that raw PTS as a song position made Sing seek billions of frames past its
     * stem, so every read returned silence. The player transition/seek supplies
     * the anchor; the first PCM PTS establishes only the offset from that anchor.
     */
    fun setPresentationPositionUs(presentationTimeUs: Long) {
        if (presentationTimeUs < 0L || rate <= 0) return
        val origin = presentationTimeOriginUs ?: run {
            val currentUs = position * 1_000_000L / rate
            (presentationTimeUs - currentUs).also { presentationTimeOriginUs = it }
        }
        val mediaPositionUs = (presentationTimeUs - origin).coerceAtLeast(0L)
        val frame = mediaPositionUs * rate / 1_000_000L
        if (kotlin.math.abs(frame - position) > rate / 20) {
            position = frame
            fade = 0f
            matchedFor = null
            lag = 0L
            polarity = 1f
            recheck = true
            synchronized(ringLock) { ringFilled = 0 }
        }
    }

    override fun flush() {
        fade = 0f
        gain = 0f
        matchedFor = null
        lag = 0L
        polarity = 1f
        synchronized(ringLock) { ringFilled = 0 }
        recheck = true
        if (!sing.onNow) releaseSingBuffers()
    }

    override fun reset() {
        releaseSingBuffers()
        songId = null
        periodFrames = -1L
        position = 0L
        presentationTimeOriginUs = null
        oomForSong = null
    }

    fun close() {
        aligner.interrupt()
        releaseSingBuffers()
    }

    /** Allocates the alignment ring buffer lazily when Sing is enabled; returns false on OutOfMemoryError. */
    private fun ensureRing(id: String): Boolean = synchronized(ringLock) {
        val want = rate * RING_SECONDS
        if (want <= 0) return@synchronized false
        if (ring.size == want) return@synchronized true
        try {
            ring = allocRing(want)
            ringFilled = 0
            ringSong = null
            true
        } catch (_: OutOfMemoryError) {
            Log.w(TAG, "out of memory allocating Sing ring buffer ($want samples) for $id; Sing off for this song")
            ring = FloatArray(0)
            ringFilled = 0
            ringSong = null
            false
        }
    }

    private fun releaseRing() = synchronized(ringLock) {
        if (ring.isNotEmpty()) {
            ring = FloatArray(0)
            ringFilled = 0
            ringSong = null
        }
    }

    private fun releaseSingBuffers() {
        releaseRing()
        if (monoBuf.isNotEmpty()) monoBuf = FloatArray(0)
        full.close(); quick.close()
        if (full.buf.isNotEmpty()) full.buf = FloatArray(0)
        if (quick.buf.isNotEmpty()) quick.buf = FloatArray(0)
    }

    override fun process(block: AudioBlock) {
        val frames = block.frameCount
        if (frames <= 0 || channels <= 0 || block.channelCount != channels) return
        val id = songId
        if (id != null && stemRefresh.compareAndSet(id, null)) {
            full.invalidate()
            quick.invalidate()
            matchedFor = null
            lag = 0L
            polarity = 1f
            fade = 0f
            recheck = true
            synchronized(ringLock) { ringFilled = 0; ringSong = null }
            Log.i(TAG, "Refreshing completed Sing stem for $id")
        }
        // Sing is off (or disabled for this song after OOM) and nothing is being taken out (or gliding out):
        // the audio goes straight through, untouched, and Sing holds 0 bytes while off (I75).
        val wantSing = sing.onNow && (id == null || oomForSong != id)
        if (!wantSing && gain < 1e-5f && fade < 1e-4f) {
            gain = 0f; fade = 0f
            if (!sing.onNow) oomForSong = null
            releaseSingBuffers()
            position += frames
            return
        }
        if (!sing.onNow) releaseRing()
        var on = sing.onNow && id != null && oomForSong != id
        if (on && !ensureRing(id!!)) {
            oomForSong = id
            on = false
            releaseSingBuffers()
            if (gain < 1e-5f && fade < 1e-4f) {
                gain = 0f; fade = 0f
                position += frames
                return
            }
        }
        if (on && alignerParked) java.util.concurrent.locks.LockSupport.unpark(aligner)
        // The vocals may not exist yet when the song starts (Sing was just switched on), or be started afresh in a new
        // file: while they're missing or short of where the song is, they're looked for again every quarter second.
        // Two sets (1.8.x): the song's own (the full or light way) and the quick way's stand-ins, done first in seconds;
        // both come from the same decode, so they line up alike, frame for frame.
        val shift = lag
        val realFull = if (on) full.read(id!!, position + shift, frames) else 0
        val realQuick = if (on) quick.read(id!!, position + shift, frames) else 0
        val haveAny = on && (full.reader != null || quick.reader != null)
        // Never assume independently decoded PCM starts at the same frame.
        // The background aligner must establish the offset before subtraction;
        // otherwise even a small decoder priming delay produces audible combing.
        val matched = on && matchedFor == id
        // Subtract only where the vocals are written and known to line up. Mid-song, vocals not written yet (the
        // separation is behind) fade it out; in the song's last moments, what's there is used (the rest reads as 0).
        val nearEnd = periodFrames > 0 && position + frames + rate / 10 >= periodFrames
        fun reaches(real: Int) = real == frames || (nearEnd && real > 0)
        val ownHere = reaches(realFull)
        val quickHere = reaches(realQuick)
        val vf = full.buf
        val vq = quick.buf
        val fullFits = ownHere && vf.size >= frames * 2
        val quickFits = quickHere && vq.size >= frames * 2
        val target = if (matched && (fullFits || quickFits)) 1f else 0f
        // The song's own vocals wherever they reach, the quick way's elsewhere: the change glides over ~30 ms, at the
        // same place in the song (nothing is repeated or skipped; only what's subtracted changes).
        val blendTarget = if (fullFits) 1f else 0f
        // A buffer that couldn't grow for this block (out of memory) holds too few frames: nothing is taken out of it.
        // A completed full model deliberately deletes the temporary quick stem.
        // Requiring BOTH buffers here made the processor silently stop removing
        // vocals as soon as the full model finished — the success-toast /
        // unchanged-audio failure. Either valid stem is sufficient; blend only
        // while both are present.
        val stemsFit = fullFits || quickFits
        val level = sing.levelNow
        val glide = 1f - exp(-1f / (0.03f * rate))
        val record = haveAny
        val samples = block.samples
        // One buffer kept and reused (a new array for every buffer of audio was garbage for the collector to chase).
        val mono: FloatArray? = if (record) {
            if (monoBuf.size < frames) {
                try { FloatArray(frames).also { monoBuf = it } } catch (_: OutOfMemoryError) {
                    Log.w(TAG, "out of memory allocating Sing mono buffer for $id")
                    null
                }
            } else monoBuf
        } else null
        for (f in 0 until frames) {
            fade += (target - fade) * glide
            gain += ((1f - level) * fade - gain) * glide
            blend += (blendTarget - blend) * glide
            var sum = 0f
            for (ch in 0 until channels) {
                val sampleIndex = f * channels + ch
                val x = samples[sampleIndex]
                sum += x
                val v = when {
                    !haveAny || !stemsFit || gain < 1e-5f -> 0f
                    channels == 1 -> when {
                        fullFits && quickFits -> (blend * (vf[f * 2] + vf[f * 2 + 1]) + (1 - blend) * (vq[f * 2] + vq[f * 2 + 1])) * 0.5f
                        fullFits -> (vf[f * 2] + vf[f * 2 + 1]) * 0.5f
                        else -> (vq[f * 2] + vq[f * 2 + 1]) * 0.5f
                    }
                    ch < 2 -> when {
                        fullFits && quickFits -> blend * vf[f * 2 + ch] + (1 - blend) * vq[f * 2 + ch]
                        fullFits -> vf[f * 2 + ch]
                        else -> vq[f * 2 + ch]
                    }
                    else -> 0f
                }
                val y = x - gain * v * polarity
                samples[sampleIndex] = y
                inEnergy += x * x; outEnergy += y * y
            }
            if (mono != null) mono[f] = sum / channels
        }
        energyFrames += frames
        if (energyFrames >= rate * 10L) {
            if (sing.onNow) Log.i(
                TAG,
                "Sing status id=$id rate=$rate fullRate=${full.reader?.meta?.rate} quickRate=${quick.reader?.meta?.rate} " +
                    "position=$position periodFrames=$periodFrames realFull=$realFull realQuick=$realQuick " +
                    "fullFits=$fullFits quickFits=$quickFits matched=$matched gain=${"%.2f".format(gain)} " +
                    "level=${"%.2f".format(sing.levelNow)} reduction=${"%.1f".format(10 * kotlin.math.log10(outEnergy / inEnergy.coerceAtLeast(1e-12)))}dB",
            )
            inEnergy = 0.0; outEnergy = 0.0; energyFrames = 0
        }
        if (mono != null) remember(id!!, mono, frames, position)
        position += frames
    }

    private var monoBuf = FloatArray(0)

    /** Keeps the first [count] of [mono] (song frames from [start]) for the alignment thread; a jump or another song starts afresh. */
    private fun remember(id: String, mono: FloatArray, count: Int, start: Long) = synchronized(ringLock) {
        if (ring.isEmpty() || start < 0) return@synchronized
        if (ringSong != id || ringEnd != start) ringFilled = 0
        ringSong = id
        for (i in 0 until count) ring[((start + i) % ring.size).toInt()] = mono[i]
        ringEnd = start + count
        ringFilled = minOf(ring.size, ringFilled + count)
    }

    // ------------------------------------------------------------------ Alignment

    private fun alignLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        var lastCheck = 0L
        var lastDiagnostic = 0L
        var misses = 0
        while (true) {
            // Till the vocals line up, looked at more often: the first seconds of Sing are the ones that count.
            try { Thread.sleep(if (matchedFor == null) 250 else 400) } catch (_: InterruptedException) { return }
            // Nothing to line up with Sing off: asleep till it's on, rather than up four times a second all day (with
            // music paused, this was the busiest thread in Prism).
            if (!sing.onNow) {
                releaseRing()
                alignerParked = true
                while (!sing.onNow) {
                    java.util.concurrent.locks.LockSupport.parkNanos(PARK_NS)
                    if (Thread.currentThread().isInterrupted) return
                }
                alignerParked = false
                continue
            }
            val (id, music, end) = synchronized(ringLock) {
                if (ring.isEmpty() || ringSong == null || ringFilled < rate * ALIGN_SECONDS) return@synchronized Triple(null, null, 0L)
                val n = rate * ALIGN_SECONDS
                val copy = try { FloatArray(n) } catch (_: OutOfMemoryError) {
                    Log.w(TAG, "out of memory copying Sing alignment window for $ringSong")
                    return@synchronized Triple(null, null, 0L)
                }
                for (i in 0 until n) copy[i] = ring[((ringEnd - n + i) % ring.size).toInt()]
                Triple(ringSong, copy, ringEnd)
            }
            if (id == null || music == null) continue
            val locked = matchedFor == id
            // The playback URI and the separation URI are identical. Their
            // decoded PCM frame zero is the alignment anchor; do not reject a
            // valid vocal stem because its correlation with the full mix is low.
            val now = System.currentTimeMillis()
            if (locked && !recheck && now - lastCheck < RECHECK_MS) continue
            lastCheck = now
            recheck = false
            val result = runCatching { match(id, music, end - music.size) }.getOrNull() ?: continue
            if (now - lastDiagnostic >= 5_000L) {
                lastDiagnostic = now
                val fullMeta = sing.store.meta(id)
                val quickMeta = sing.quickStore?.meta(id)
                Log.i(
                    TAG,
                    "Alignment candidate id=$id score=${"%.4f".format(result.second)} offset=${result.first} " +
                        "windowStart=${end - music.size} ringEnd=$end fullFrames=${fullMeta?.totalFrames} " +
                        "quickFrames=${quickMeta?.totalFrames} fullComplete=${fullMeta?.complete} quickComplete=${quickMeta?.complete}",
                )
            }
            if (kotlin.math.abs(result.second) >= MIN_MATCH) {
                misses = 0
                if (!locked || lag != result.first) Log.i(TAG, "lined up $id: offset ${result.first} frames, match ${"%.2f".format(result.second)}")
                lag = result.first
                polarity = if (result.second < 0f) -1f else 1f
                matchedFor = id
                onAlignment?.invoke(id, lag, polarity)
            } else if (result.second >= 0f && locked && ++misses >= 2) {
                Log.i(TAG, "$id no longer lines up (match ${"%.2f".format(result.second)}): vocals left in")
                matchedFor = null
            }
        }
    }

    /**
     * Where [music] (mono, starting at song frame [start]) best matches the vocals: the offset to read the vocals at,
     * and how strongly they match there (normalized cross-correlation; -1 when the vocals are too quiet to say).
     */
    private fun match(id: String, music: FloatArray, start: Long): Pair<Long, Float>? =
        // The song's own vocals where they reach this far, else the quick way's (they line up alike).
        match(sing.store, id, music, start) ?: sing.quickStore?.let { match(it, id, music, start) }

    private fun match(store: StemStore, id: String, music: FloatArray, start: Long): Pair<Long, Float>? {
        val r = store.reader(id) ?: return null
        r.use { reader ->
            val maxLag = rate * MAX_LAG_MS / 1000
            val span = music.size + 2 * maxLag
            val stereo = FloatArray(span * 2)
            if (reader.read(start - maxLag, span, stereo) < span - maxLag) return null
            val vocals = FloatArray(span) { (stereo[it * 2] + stereo[it * 2 + 1]) * 0.5f }
            var ve = 0.0; for (v in vocals) ve += v * v
            var me = 0.0; for (m in music) me += m * m
            if (ve / span < 1e-6 || me / music.size < 1e-6) return 0L to -1f
            // This is a *linear* cross-correlation, not a circular one. Padding
            // only to `span` wrapped the tail of the 2-second playback window
            // around the FFT and contaminated every candidate lag. The padded
            // transform must hold N + M - 1 samples for the full convolution.
            var size = 1
            val linearCorrelationSize = music.size + vocals.size - 1
            while (size < linearCorrelationSize) size = size shl 1
            val fft = Fft(size)
            val ar = DoubleArray(size); val ai = DoubleArray(size)
            val br = DoubleArray(size); val bi = DoubleArray(size)
            for (i in music.indices) ar[i] = music[i].toDouble()
            for (i in vocals.indices) br[i] = vocals[i].toDouble()
            fft.transform(ar, ai); fft.transform(br, bi)
            // conj(A)Â·B: c[L] = Î£ a[n]Â·b[n+L]
            for (k in 0 until size) {
                val re = ar[k] * br[k] + ai[k] * bi[k]
                val im = ar[k] * bi[k] - ai[k] * br[k]
                ar[k] = re; ai[k] = im
            }
            fft.transform(ar, ai, inverse = true)
            var best = 0
            var bestAbs = Double.NEGATIVE_INFINITY
            var bestValue = 0.0
            for (l in 0..2 * maxLag) {
                val candidate = kotlin.math.abs(ar[l])
                if (candidate > bestAbs) { bestAbs = candidate; bestValue = ar[l]; best = l }
            }
            // The vocals' energy over the stretch that lined up.
            var ve2 = 0.0; for (i in best until best + music.size) ve2 += vocals[i] * vocals[i]
            val rho = (bestValue / sqrt(me * ve2.coerceAtLeast(1e-12))).toFloat()
            return (best - maxLag).toLong() to rho
        }
    }

    companion object {
        private const val TAG = "PrismSing"
        private const val RING_SECONDS = 4
        /** How much of what's playing is matched against the vocals (2 s, 1.8.x: 3 s held the first effect back). */
        private const val ALIGN_SECONDS = 2
        private const val MAX_LAG_MS = 150
        /** Same tested match floor as Prism's playback processor. */
        private const val MIN_MATCH = 0.2f
        private const val RECHECK_MS = 20_000L
        /** With Sing off the aligner sleeps this long at a time; switching Sing on wakes it at once. */
        private const val PARK_NS = 30_000_000_000L
    }
}
