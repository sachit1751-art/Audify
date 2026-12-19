package com.music.audify.playback.sing

import android.content.Context
import android.net.Uri
import android.os.Process
import android.util.Log
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.music.audify.playback.AudioCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

/** On-device Spleeter separation and the live stem source consumed by [VocalStemProcessor]. */
class SingEngine(context: Context) : VocalStemProcessor.Source, AutoCloseable {
    override val store = StemStore(context.applicationContext.filesDir)
    private val models = SingModelStore.get(context.applicationContext)
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    val modelStates get() = models.states

    @Volatile override var onNow: Boolean = false
        private set
    @Volatile override var levelNow: Float = 0f
        private set

    /** Notifies the playback processors when a complete stem replaces the quick pass. */
    @Volatile var onStemReady: ((String) -> Unit)? = null

    // Playback has two decks. During a crossfade both decks call prepare(), so
    // one global Job/requestedId cancels the outgoing track as soon as the
    // incoming deck asks for its stem (and vice versa). Keep one job per media
    // id, but serialize ONNX work to avoid loading/running two model pipelines
    // concurrently on a mobile device.
    private val workById = ConcurrentHashMap<String, Job>()
    private val separationMutex = Mutex()
    private val workLock = Any()
    private var releaseJob: Job? = null
    private var environment: OrtEnvironment? = null
    private var vocalsSession: OrtSession? = null
    private var accompanimentSession: OrtSession? = null

    fun setEnabled(enabled: Boolean) {
        Log.i(TAG, "Sing enabled=$enabled modelReady=${models.ready(SingModelStore.Model.SING_MODEL)}")
        _enabled.value = enabled
        onNow = enabled
        if (enabled) {
            releaseJob?.cancel()
            releaseJob = null
        } else {
            synchronized(workLock) {
                workById.values.forEach(Job::cancel)
                workById.clear()
            }
            releaseJob?.cancel()
            releaseJob = scope.launch {
                delay(3 * 60_000L)
                if (!onNow) closeNetworks()
            }
        }
    }

    fun setLevel(value: Float) {
        levelNow = value.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    }

    /** Prepare the exact URI selected by playback, never a guessed alternate recording. */
    fun prepare(mediaId: String, uri: Uri?, isMusicVideo: Boolean = false) {
        Log.i(TAG, "Prepare requested id=$mediaId enabled=$onNow video=$isMusicVideo uri=${uri?.scheme} complete=${store.complete(mediaId)}")
        if (!onNow || mediaId.isBlank() || isMusicVideo || uri == null) return
        if (store.complete(mediaId)) {
            sharedMessage.value = sharedMessage.value - mediaId
            sharedProgress.value = sharedProgress.value + (mediaId to 1f)
            onStemReady?.invoke(mediaId)
            return
        }
        if (workById[mediaId]?.isCompleted == false) return
        lateinit var job: Job
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                separationMutex.withLock {
                    // A queued deck may have been stopped while another track
                    // was being separated. Do not start stale work after Sing
                    // is disabled; a later prepare() can request it again.
                    if (!onNow) return@withLock
                    if (store.complete(mediaId)) {
                        sharedMessage.value = sharedMessage.value - mediaId
                        sharedProgress.value = sharedProgress.value + (mediaId to 1f)
                        onStemReady?.invoke(mediaId)
                        return@withLock
                    }
                    sharedMessage.value = sharedMessage.value - mediaId
                    separate(mediaId, uri)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.w(TAG, "Vocal separation failed for $mediaId", error)
                sharedMessage.value = sharedMessage.value + (mediaId to (error.message ?: "This track could not be prepared for vocal separation"))
                sharedProgress.value = sharedProgress.value - mediaId
            } finally {
                synchronized(workLock) {
                    if (workById[mediaId] === job) workById.remove(mediaId)
                }
            }
        }
        synchronized(workLock) {
            if (workById[mediaId]?.isCompleted == false) return
            workById[mediaId] = job
        }
        job.start()
    }

    private suspend fun separate(mediaId: String, sourceUri: Uri) = withContext(Dispatchers.IO) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        val sourceFile = if (sourceUri.scheme == "file" || sourceUri.scheme == "content") null else {
            // The player is already reading this rendition, so its shared Media3
            // cache entry may be writer-locked. Stage the exact playback URI through
            // the same upstream resolver, outside SimpleCache, to avoid competing
            // with playback and to support streams without Content-Length/ranges.
            File(app.cacheDir, "sing-source-${safe(mediaId)}.media").also { file ->
                AudioCache.copyPlaybackSourceForSing(sourceUri, file)
            }
        }
        val uri = sourceFile?.let { Uri.fromFile(it) } ?: sourceUri
        try {
            // The quick pass needs no model and runs first, so vocal reduction
            // begins while the larger Spleeter network is downloaded/loaded.
            if (store.quick?.complete(mediaId) != true) writeQuickStem(mediaId, uri)
            if (!models.downloadRequired()) throw IOException("AI vocal separation models could not be downloaded")
            val env = environment ?: OrtLoader.environment().also { environment = it }
            val options = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                addConfigEntry("session.intra_op.allow_spinning", "0")
                setCPUArenaAllocator(false)
                setMemoryPatternOptimization(false)
            }
            val modelDir = models.dir(SingModelStore.Model.SING_MODEL)
            val vocals = vocalsSession ?: env.createSession(File(modelDir, "vocals.fp16.onnx").path, options).also { vocalsSession = it }
            // The vocals network is sufficient for Spleeter's LIGHT mask. If
            // loading the accompaniment network fails (often the larger memory
            // spike on constrained devices), keep the working vocals network
            // and continue in LIGHT mode instead of reporting a total failure.
            val accompaniment = accompanimentSession ?: runCatching {
                env.createSession(File(modelDir, "accompaniment.fp16.onnx").path, options)
                    .also { accompanimentSession = it }
            }.onFailure { Log.w(TAG, "Accompaniment model unavailable; using the vocals-only mask", it) }
                .getOrNull()
            val decoder = PcmDecoder(app, uri)
            Log.i(TAG, "Separating id=$mediaId decoder=${decoder.name} sampleRate=${decoder.sampleRate}")
            val output = File(store.pcm(mediaId).parentFile, "${safe(mediaId)}.pcm.part")
            val expectedFrames = decoder.totalFrames
            val totalFrames = expectedFrames.coerceAtLeast(1L)
            sharedProgress.value = sharedProgress.value + (mediaId to 0f)
            store.delete(mediaId)
            decoder.use { dec ->
                val toModel = Resampler(2, dec.sampleRate, Spleeter.RATE)
                val fromModel = Resampler(2, Spleeter.RATE, dec.sampleRate)
                val spleeter = Spleeter(env, vocals, accompaniment)
                var writtenFrames = 0L
                BufferedOutputStream(FileOutputStream(output), 64 * 1024).use { stream ->
                    fun write(samples: FloatArray) {
                        if (samples.isEmpty()) return
                        val bytes = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                        samples.forEach { sample ->
                            if (!sample.isFinite()) throw IOException("The vocal model produced invalid audio samples")
                            val value = (sample * 32767f).toInt().coerceIn(-32768, 32767)
                            bytes.putShort(value.toShort())
                        }
                        stream.write(bytes.array())
                        writtenFrames += samples.size / 2
                        sharedProgress.value = sharedProgress.value + (mediaId to (writtenFrames.toFloat() / totalFrames).coerceIn(0f, 0.99f))
                    }
                    while (true) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val pcm = dec.read() ?: break
                        write(fromModel.push(spleeter.feed(toModel.push(pcm))))
                    }
                    write(fromModel.push(spleeter.feed(toModel.finish())))
                    write(fromModel.push(spleeter.finish()))
                    write(fromModel.finish())
                }
                if (writtenFrames <= 0L || output.length() != writtenFrames * StemStore.BYTES_PER_FRAME) {
                    throw IOException("The separated vocal stem is empty or incomplete")
                }
                if (expectedFrames > 0L) {
                    val tolerance = maxOf(dec.sampleRate * 3L, expectedFrames / 50L)
                    if (kotlin.math.abs(writtenFrames - expectedFrames) > tolerance) {
                        throw IOException("The separated vocal stem length does not match the decoded song")
                    }
                }
                if (!output.renameTo(store.pcm(mediaId))) throw IOException("Could not commit the separated vocal stem")
                store.writeMeta(mediaId, StemStore.Meta(dec.sampleRate, writtenFrames, complete = true, method = spleeter.ran.name))
                if (!store.complete(mediaId)) throw IOException("The separated vocal stem failed its completion check")
            }
            store.quick?.delete(mediaId)
            Log.i(TAG, "Separation committed id=$mediaId method=${store.meta(mediaId)?.method} rate=${store.meta(mediaId)?.rate} frames=${store.meta(mediaId)?.totalFrames} bytes=${store.pcm(mediaId).length()}")
            onStemReady?.invoke(mediaId)
            sharedProgress.value = sharedProgress.value + (mediaId to 1f)
            store.trim(256L * 1024L * 1024L, setOf(mediaId))
        } catch (error: Throwable) {
            File(store.pcm(mediaId).parentFile, "${safe(mediaId)}.pcm.part").delete()
            store.delete(mediaId)
            throw error
        } finally {
            sourceFile?.delete()
        }
    }

    private suspend fun writeQuickStem(mediaId: String, uri: Uri) = withContext(Dispatchers.IO) {
        val target = store.quick ?: return@withContext
        val decoder = PcmDecoder(app, uri)
        val outputFile = target.pcm(mediaId)
        target.delete(mediaId)
        try {
            decoder.use { dec ->
                val toModel = Resampler(2, dec.sampleRate, Spleeter.RATE)
                val fromModel = Resampler(2, Spleeter.RATE, dec.sampleRate)
                val quick = Spleeter(null, null, null)
                var frames = 0L
                // Publish an incomplete stem before decoding. StemStore.Reader
                // intentionally supports a growing PCM file, so the live audio
                // processor can start removing vocals from the first available
                // chunks instead of waiting for the entire song to finish.
                target.writeMeta(
                    mediaId,
                    StemStore.Meta(dec.sampleRate, dec.totalFrames.coerceAtLeast(1L), complete = false, method = Separation.QUICK.name),
                )
                BufferedOutputStream(FileOutputStream(outputFile, false), 32 * 1024).use { output ->
                    fun write(samples: FloatArray) {
                        if (samples.isEmpty()) return
                        val bytes = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                        samples.forEach { sample ->
                            if (!sample.isFinite()) throw IOException("The quick vocal pass produced invalid audio samples")
                            bytes.putShort((sample * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                        }
                        output.write(bytes.array())
                        // Make each decoded block visible to the playback reader.
                        output.flush()
                        frames += samples.size / 2
                    }
                    while (true) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val pcm = dec.read() ?: break
                        write(fromModel.push(quick.feed(toModel.push(pcm))))
                    }
                    write(fromModel.push(quick.feed(toModel.finish())))
                    write(fromModel.push(quick.finish()))
                    write(fromModel.finish())
                }
                if (frames <= 0L || outputFile.length() != frames * StemStore.BYTES_PER_FRAME) {
                    throw IOException("The quick vocal stem is empty or incomplete")
                }
                target.writeMeta(mediaId, StemStore.Meta(dec.sampleRate, frames, complete = true, method = Separation.QUICK.name))
                if (!target.complete(mediaId)) throw IOException("The quick vocal stem failed its completion check")
            }
        } catch (error: Throwable) {
            target.delete(mediaId)
            throw error
        }
    }

    private fun closeNetworks() {
        runCatching { vocalsSession?.close() }
        runCatching { accompanimentSession?.close() }
        vocalsSession = null
        accompanimentSession = null
    }

    private fun safe(id: String) = id.replace(Regex("[^A-Za-z0-9_-]"), "_")

    override fun close() {
        synchronized(workLock) {
            workById.values.forEach(Job::cancel)
            workById.clear()
        }
        scope.cancel()
        closeNetworks()
    }

    companion object {
        private const val TAG = "AudifySing"
        private val sharedProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
        private val sharedMessage = MutableStateFlow<Map<String, String>>(emptyMap())
        val progress: StateFlow<Map<String, Float>> = sharedProgress.asStateFlow()
        val message: StateFlow<Map<String, String>> = sharedMessage.asStateFlow()
    }
}
