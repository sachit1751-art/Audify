package com.music.audify.playback.smart

import android.content.Context
import android.os.StatFs
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import android.content.Intent
import androidx.core.content.ContextCompat
import com.music.audify.data.model.Song
import com.music.audify.data.settings.AppSettings
import com.music.audify.download.AutomixModelService
import com.music.audify.download.DownloadSession
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** Automix ONNX models are downloaded only when the user enables Automix. */
object AutomixModels {
    /** Id baris di manager unduhan (DownloadSession). */
    const val SESSION_ID = "audify.automix.models"

    private val lock = Any()

    /** Naik tiap start/cancel; unduhan lama yang dibatalkan berhenti sendiri saat ketahuan berbeda. */
    private val generation = AtomicLong(0L)

    private val _downloading = MutableStateFlow(false)

    /** True selama unduhan berjalan. Saklar Automix tampil ON selama ini true. */
    val downloading: StateFlow<Boolean> = _downloading.asStateFlow()

    private val _progress = MutableStateFlow(0)
    val progress: StateFlow<Int> = _progress.asStateFlow()

    @Volatile
    private var lastFailure = "Download failed. Check your connection and try again."

    private val sessionSong = Song(
        videoId = SESSION_ID,
        title = "Automix models",
        artist = "Automix",
        thumbnailUrl = null,
    )

    /**
     * Enables Automix immediately when verified models are already present.
     * Otherwise queues an explicit on-demand download.
     * Safe to call repeatedly: an active download is never duplicated.
     */
    fun start(context: Context) {
        val app = context.applicationContext
        if (isReady(app)) {
            AppSettings.setSmartFadeEnabled(true)
            return
        }
        synchronized(lock) {
            if (_downloading.value) return
            generation.incrementAndGet()
            _progress.value = 0
            _downloading.value = true
        }
        DownloadSession.queued(sessionSong)
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, AutomixModelService::class.java))
        }.onFailure {
            synchronized(lock) {
                generation.incrementAndGet()
                _downloading.value = false
            }
            DownloadSession.failed(SESSION_ID, "Download can't start right now")
        }
    }

    /** Membatalkan unduhan: saklar kembali OFF dan barisnya hilang dari manager. */
    fun cancel() {
        synchronized(lock) {
            generation.incrementAndGet()
            _downloading.value = false
            _progress.value = 0
        }
        DownloadSession.forget(SESSION_ID)
    }

    /** Dipanggil [AutomixModelService]; memblokir sampai selesai, gagal, atau dibatalkan. */
    internal suspend fun runPending(context: Context) {
        withContext(Dispatchers.IO) {
            val gen = synchronized(lock) {
                if (!_downloading.value) return@withContext
                generation.get()
            }
            DownloadSession.running(SESSION_ID, 0f)
            val ok = download(
                context = context,
                onProgress = { percent ->
                    if (generation.get() == gen) {
                        _progress.value = percent
                        DownloadSession.running(SESSION_ID, percent / 100f)
                    }
                },
                isCancelled = { generation.get() != gen || !isActive },
            )
            val stillWanted = synchronized(lock) {
                if (generation.get() != gen) {
                    false
                } else {
                    _downloading.value = false
                    true
                }
            }
            // Dibatalkan atau digantikan unduhan baru: yang membatalkan sudah melapor.
            if (!stillWanted) return@withContext
            if (ok) {
                _progress.value = 100
                AppSettings.setSmartFadeEnabled(true)
                DownloadSession.done(SESSION_ID)
            } else {
                DownloadSession.failed(SESSION_ID, lastFailure)
            }
        }
    }
    // Pin model hosting to an immutable commit. The APK does not contain model weights.
    private const val BASE_URL =
        "https://raw.githubusercontent.com/sachit1751-art/Audify/cdcf1de6/platforms/web/app/public/models/"

    private data class ModelSpec(val bytes: Long, val sha256: String)

    private val models = mapOf(
        BeatTracker.MODEL_ASSET to ModelSpec(
            23_138_816L,
            "7801f9c1adfd5ff193f37ececa3320bf1fda1ddee2bf7de341cea4c25ffd0acd",
        ),
        VocalTracker.MODEL_ASSET to ModelSpec(
            9_054_206L,
            "a2be987b55a29bc149d3a6ae99b08175d81f85ee292a8ea21f96c3a473bc94cb",
        ),
    )

    private val names get() = models.keys.toList()

    /** Only complete, checksum-verified private app files count as installed models. */
    fun isReady(context: Context): Boolean = names.all { present(context, it) }

    private fun present(context: Context, name: String): Boolean {
        File(context.filesDir, "beat_this_int8.onnx").delete()
        val file = File(context.filesDir, name)
        val spec = models[name] ?: return false
        if (!file.isFile || file.length() != spec.bytes) return false
        return runCatching { sha256(file) == spec.sha256 }.getOrDefault(false)
    }

    /** Called by the analyzer on its worker thread immediately before ONNX loads a model. */
    internal fun verifiedPath(context: Context, name: String): String {
        check(present(context, name)) { "Automix model $name is missing or failed verification. Download it again in Settings." }
        return File(context.filesDir, name).absolutePath
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Mengunduh model yang belum ada. Memblokir, jadi panggil dari thread latar.
     * [onProgress] 0..100 untuk semua model; [isCancelled] dicek terus selama mengunduh.
     */
    fun download(
        context: Context,
        onProgress: (Int) -> Unit,
        isCancelled: () -> Boolean,
    ): Boolean {
        lastFailure = "Download failed. Check your connection and try again."
        cleanupInterruptedDownloads(context)
        val missing = names.filterNot { present(context, it) }
        if (missing.isEmpty()) return true
        missing.forEachIndexed { index, name ->
            val spec = models.getValue(name)
            val ok = fetch(context, name, spec, isCancelled) { fraction ->
                onProgress((((index + fraction) / missing.size) * 100).toInt())
            }
            if (!ok) return false
        }
        onProgress(100)
        return true
    }

    private fun cleanupInterruptedDownloads(context: Context) {
        File(context.filesDir, "beat_this_int8.onnx").delete()
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".part") && names.any { file.name.startsWith("$it.") }) {
                file.delete()
            }
        }
    }

    /** Ditulis ke file sementara dan di-rename setelah lengkap, supaya tidak ada model terpotong. */
    private fun fetch(
        context: Context,
        name: String,
        spec: ModelSpec,
        isCancelled: () -> Boolean,
        onFraction: (Float) -> Unit,
    ): Boolean {
        val target = File(context.filesDir, name)
        val temp = File(context.filesDir, "$name.${System.nanoTime()}.part")
        val available = runCatching { StatFs(context.filesDir.absolutePath).availableBytes }.getOrDefault(0L)
        if (available < spec.bytes + 2L * 1024L * 1024L) {
            lastFailure = "Not enough free storage to download Automix models. Free some space and retry."
            return false
        }
        repeat(MAX_ATTEMPTS) { attempt ->
            if (isCancelled()) return false
            var connection: HttpURLConnection? = null
            try {
                temp.delete()
                connection = URL(BASE_URL + name).openConnection() as HttpURLConnection
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("Accept-Encoding", "identity")
                val status = connection.responseCode
                if (status != HttpURLConnection.HTTP_OK) {
                    lastFailure = "Model download failed (HTTP $status). Check your connection and retry."
                    if (status !in RETRYABLE_HTTP) return false
                } else {
                    val total = connection.contentLengthLong
                    if (total > 0L && total != spec.bytes) {
                        lastFailure = "The model file has an unexpected size. Please retry later."
                        return false
                    }
                    connection.inputStream.use { input ->
                        temp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var done = 0L
                            while (true) {
                                if (isCancelled()) return false
                                val read = input.read(buffer)
                                if (read < 0) break
                                done += read
                                if (done > spec.bytes) {
                                    lastFailure = "The downloaded model is larger than expected. Please retry."
                                    return false
                                }
                                output.write(buffer, 0, read)
                                onFraction((done.toFloat() / spec.bytes).coerceIn(0f, 1f))
                            }
                        }
                    }
                    if (temp.length() != spec.bytes || sha256(temp) != spec.sha256) {
                        lastFailure = "Model verification failed. The incomplete download was discarded; retry."
                        return@repeat
                    }
                    if (target.exists() && !target.delete()) {
                        lastFailure = "Could not replace the invalid cached model. Check device storage and retry."
                        return false
                    }
                    if (!temp.renameTo(target)) {
                        lastFailure = "Could not save the model. Check available storage and retry."
                        return@repeat
                    }
                    return true
                }
            } catch (e: Exception) {
                lastFailure = if (e is java.io.IOException) {
                    "Network interrupted. Check your connection and retry."
                } else {
                    "Model download failed. Please retry."
                }
            } finally {
                connection?.disconnect()
                if (temp.exists()) temp.delete()
            }
            if (attempt < MAX_ATTEMPTS - 1) {
                try {
                    Thread.sleep(RETRY_DELAYS_MS[attempt])
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return false
                }
            }
        }
        return false
    }

    private const val MAX_ATTEMPTS = 3
    private val RETRYABLE_HTTP = setOf(408, 429, 500, 502, 503, 504)
    private val RETRY_DELAYS_MS = longArrayOf(750L, 1_750L)
}
