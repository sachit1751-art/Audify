package com.music.audify.playback.sing

import android.content.Context
import android.net.Uri
import android.os.Process
import android.util.Log
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.music.audify.playback.AudioCache
import kotlinx.coroutines.CancellationException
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
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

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

    private var work: Job? = null
    private var releaseJob: Job? = null
    private var environment: OrtEnvironment? = null
    private var vocalsSession: OrtSession? = null
    private var accompanimentSession: OrtSession? = null
    private var requestedId: String? = null

    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
        onNow = enabled
        if (enabled) {
            releaseJob?.cancel()
            releaseJob = null
        } else {
            work?.cancel()
            work = null
            requestedId = null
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
        if (!onNow || mediaId.isBlank() || isMusicVideo || uri == null) return
        if (store.complete(mediaId)) {
            sharedMessage.value = null
            sharedProgress.value = sharedProgress.value + (mediaId to 1f)
            return
        }
        if (requestedId == mediaId && work?.isActive == true) return
        requestedId = mediaId
        work?.cancel()
        work = scope.launch {
            try {
                sharedMessage.value = null
                separate(mediaId, uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.w(TAG, "Vocal separation failed for $mediaId", error)
                sharedMessage.value = error.message ?: "This track could not be prepared for vocal separation"
                sharedProgress.value = sharedProgress.value - mediaId
            }
        }
    }

    private suspend fun separate(mediaId: String, sourceUri: Uri) = withContext(Dispatchers.IO) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        val sourceFile = if (sourceUri.scheme == "file" || sourceUri.scheme == "content") null else {
            // Application startup initializes the shared cache asynchronously. Sing can be
            // requested before that background initialization wins the race, so make the
            // cache ready here on this IO dispatcher before asking it to fill the rendition.
            AudioCache.init(app)
            val cached = AudioCache.cacheWholeForSing(sourceUri)
            if (!cached) throw IOException("The selected audio source could not be cached completely for separation")
            File(app.cacheDir, "sing-source-${safe(mediaId)}.media").also { file ->
                if (!AudioCache.copyCachedUriToFile(sourceUri, file)) throw IOException("The cached audio copy was incomplete")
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
            val accompaniment = accompanimentSession ?: env.createSession(File(modelDir, "accompaniment.fp16.onnx").path, options).also { accompanimentSession = it }
            val decoder = PcmDecoder(app, uri)
            val output = File(store.pcm(mediaId).parentFile, "${safe(mediaId)}.pcm.part")
            val totalFrames = decoder.totalFrames.coerceAtLeast(1L)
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
                if (!output.renameTo(store.pcm(mediaId))) throw IOException("Could not commit the separated vocal stem")
                store.writeMeta(mediaId, StemStore.Meta(dec.sampleRate, writtenFrames, complete = true, method = Separation.FULL.name))
            }
            store.quick?.delete(mediaId)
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
        val part = File(target.dir, "${safe(mediaId)}.pcm.part")
        target.delete(mediaId)
        try {
            decoder.use { dec ->
                val toModel = Resampler(2, dec.sampleRate, Spleeter.RATE)
                val fromModel = Resampler(2, Spleeter.RATE, dec.sampleRate)
                val quick = Spleeter(null, null, null)
                var frames = 0L
                BufferedOutputStream(FileOutputStream(part), 32 * 1024).use { output ->
                    fun write(samples: FloatArray) {
                        if (samples.isEmpty()) return
                        val bytes = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                        samples.forEach { sample ->
                            bytes.putShort((sample * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                        }
                        output.write(bytes.array())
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
                if (!part.renameTo(target.pcm(mediaId))) throw IOException("Could not save the quick vocal stem")
                target.writeMeta(mediaId, StemStore.Meta(dec.sampleRate, frames, complete = true, method = Separation.QUICK.name))
            }
        } catch (error: Throwable) {
            part.delete()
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
        work?.cancel()
        scope.cancel()
        closeNetworks()
    }

    companion object {
        private const val TAG = "AudifySing"
        private val sharedProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
        private val sharedMessage = MutableStateFlow<String?>(null)
        val progress: StateFlow<Map<String, Float>> = sharedProgress.asStateFlow()
        val message: StateFlow<String?> = sharedMessage.asStateFlow()
    }
}
