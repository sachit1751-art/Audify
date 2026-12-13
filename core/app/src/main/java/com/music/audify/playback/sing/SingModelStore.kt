package com.music.audify.playback.sing

import android.content.Context
import com.music.audify.data.Http
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** On-demand, SHA-256-verified Spleeter weights. ONNX Runtime is already bundled by AUDIFY for Automix. */
class SingModelStore(context: Context) {
    enum class Model(val file: String, val sha256: String, val bytes: Long, val directory: String) {
        SING_MODEL("sing-spleeter-2stems-fp16.zip", "58d3320c8161d28d70e28b0cb10d05ff5c15a5c806a3581fb720a52c41cfccb1", 36_366_462, "sing-spleeter"),
    }

    sealed interface State {
        data object Missing : State
        data class Downloading(val fraction: Float) : State
        data object Ready : State
        data class Failed(val reason: String) : State
    }

    private val root = File(context.applicationContext.filesDir, "sing-models")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val locks = Model.entries.associateWith { Mutex() }
    private val mutableStates = MutableStateFlow(Model.entries.associateWith { if (ready(it)) State.Ready else State.Missing })
    val states: StateFlow<Map<Model, State>> = mutableStates

    fun storageBytes(): Long = root.walkTopDown().filter(File::isFile).sumOf(File::length)

    fun dir(model: Model) = File(root, model.directory)
    fun ready(model: Model): Boolean {
        val folder = dir(model)
        return File(folder, ".ready").isFile &&
            File(folder, "vocals.fp16.onnx").length() > 0L &&
            File(folder, "accompaniment.fp16.onnx").length() > 0L
    }
    suspend fun download(model: Model): Boolean = scope.async {
        locks.getValue(model).withLock {
            if (ready(model)) return@withLock true
            mutableStates.update { it + (model to State.Downloading(0f)) }
            runCatching { fetch(model) }.onFailure {
                mutableStates.update { states -> states + (model to State.Failed(it.message ?: "Download failed")) }
            }
            val ok = ready(model)
            if (ok) mutableStates.update { it + (model to State.Ready) }
            ok
        }
    }.await()

    suspend fun downloadRequired(): Boolean {
        return download(Model.SING_MODEL)
    }

    fun delete(model: Model) {
        dir(model).deleteRecursively()
        mutableStates.update { it + (model to State.Missing) }
    }

    private suspend fun fetch(model: Model) = withContext(Dispatchers.IO) {
        root.mkdirs()
        val part = File(root, model.file + ".part")
        val request = Request.Builder().url("$BASE/${model.file}").build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Model download returned HTTP ${response.code}")
            val body = response.body ?: throw IOException("Model download had no body")
            val total = body.contentLength().takeIf { it > 0 } ?: model.bytes
            val digest = MessageDigest.getInstance("SHA-256")
            part.outputStream().buffered().use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        done += count
                        mutableStates.update { it + (model to State.Downloading((done.toFloat() / total).coerceIn(0f, 1f))) }
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != model.sha256) {
                part.delete()
                throw IOException("Downloaded model failed SHA-256 verification")
            }
        }
        install(model, part)
    }

    private fun install(model: Model, zip: File) {
        val destination = dir(model)
        destination.deleteRecursively()
        destination.mkdirs()
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                val name = File(entry.name).name
                if (entry.isDirectory || name.isBlank()) continue
                File(destination, name).outputStream().buffered().use(input::copyTo)
            }
        }
        if (File(destination, "vocals.fp16.onnx").length() <= 0L ||
            File(destination, "accompaniment.fp16.onnx").length() <= 0L
        ) {
            destination.deleteRecursively()
            throw IOException("The downloaded Spleeter model archive is incomplete")
        }
        destination.listFiles()?.filter { it.name.endsWith(".so") }?.forEach { it.setWritable(false, false) }
        zip.delete()
        File(destination, ".ready").writeText(model.sha256)
    }

    companion object {
        private const val BASE = "https://github.com/Yigder/Prism/releases/download/models-v1"

        @Volatile private var shared: SingModelStore? = null
        fun get(context: Context): SingModelStore = shared ?: synchronized(this) {
            shared ?: SingModelStore(context.applicationContext).also { shared = it }
        }
    }
}
