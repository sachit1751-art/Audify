package com.music.audify.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest

/**
 * Small, bounded, account-isolated cache for catalogue metadata. Payloads are
 * JSON supplied by the caller; this class never stores credentials or cookies.
 * Files are private to the app and replaced by same-directory atomic renames.
 */
class AccountScopedCatalogCache(
    private val directory: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    data class Entry(val payload: JsonObject, val savedAtMillis: Long, val isFresh: Boolean)

    constructor(context: Context) : this(File(context.noBackupFilesDir, DIRECTORY_NAME))

    fun read(
        account: String,
        namespace: String,
        maxAgeMillis: Long,
        maxStaleMillis: Long = DEFAULT_MAX_STALE_MS,
    ): Entry? = synchronized(FILE_LOCK) {
        if (account.isBlank() || namespace.isBlank() || maxAgeMillis < 0L || maxStaleMillis < maxAgeMillis) return null
        val file = fileFor(account, namespace)
        if (!file.isFile) return null
        if (file.length() !in 1..MAX_ENTRY_BYTES.toLong()) return corrupt(file)
        val root = runCatching { Json.parseToJsonElement(file.readText()).jsonObject }.getOrNull()
            ?: return corrupt(file)
        val accountHash = digest(account)
        if (root["version"]?.jsonPrimitive?.content != FORMAT_VERSION.toString() ||
            root["account"]?.jsonPrimitive?.content != accountHash ||
            root["namespace"]?.jsonPrimitive?.content != digest(namespace)
        ) return corrupt(file)
        val savedAt = root["savedAt"]?.jsonPrimitive?.longOrNull ?: return corrupt(file)
        val payload = root["payload"] as? JsonObject ?: return corrupt(file)
        val age = (clock() - savedAt).coerceAtLeast(0L)
        if (age > maxStaleMillis) return corrupt(file)
        Entry(payload, savedAt, age <= maxAgeMillis)
    }

    fun write(account: String, namespace: String, payload: JsonObject): Boolean {
        synchronized(FILE_LOCK) {
        if (account.isBlank() || namespace.isBlank()) return false
        return runCatching {
            val file = fileFor(account, namespace)
            if (!directory.exists() && !directory.mkdirs()) return false
            val envelope = buildJsonObject {
                put("version", FORMAT_VERSION)
                put("account", digest(account))
                put("namespace", digest(namespace))
                put("savedAt", clock())
                put("payload", payload)
            }.toString()
            if (envelope.toByteArray(Charsets.UTF_8).size > MAX_ENTRY_BYTES) return false
            val temporary = File(directory, file.name + ".tmp")
            temporary.writeText(envelope)
            val moved = runCatching {
                Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
                true
            }.getOrElse {
                runCatching {
                    Files.move(temporary.toPath(), file.toPath(), REPLACE_EXISTING)
                    true
                }.getOrDefault(false)
            }
            if (!moved) {
                temporary.delete()
                return false
            }
            true
        }.getOrDefault(false)
        }
    }

    fun invalidate(account: String, namespace: String): Boolean =
        synchronized(FILE_LOCK) { runCatching { fileFor(account, namespace).delete() }.getOrDefault(false) }

    fun invalidateAccount(account: String): Int {
        synchronized(FILE_LOCK) {
        if (account.isBlank() || !directory.isDirectory) return 0
        val prefix = digest(account) + "_"
        return directory.listFiles().orEmpty().count { file ->
            file.name.startsWith(prefix) && file.isFile && file.delete()
        }
        }
    }

    fun prune(maxEntries: Int = MAX_ENTRIES): Int {
        synchronized(FILE_LOCK) {
        if (!directory.isDirectory) return 0
        val files = directory.listFiles().orEmpty().filter { it.isFile && !it.name.endsWith(".tmp") }
        val ordered = files.sortedByDescending { it.lastModified() }
        var removed = 0
        ordered.drop(maxEntries.coerceAtLeast(0)).forEach { if (it.delete()) removed++ }
        files.filter { it.name.endsWith(".tmp") }.forEach { if (it.delete()) removed++ }
        return removed
        }
    }

    private fun corrupt(file: File): Entry? {
        runCatching { file.delete() }
        return null
    }

    private fun fileFor(account: String, namespace: String) =
        File(directory, "${digest(account)}_${digest(namespace)}.json")

    private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    companion object {
        private val FILE_LOCK = Any()
        private const val DIRECTORY_NAME = "catalogue-cache-v1"
        private const val FORMAT_VERSION = 1
        private const val MAX_ENTRY_BYTES = 3 * 1024 * 1024
        private const val MAX_ENTRIES = 120
        private const val DEFAULT_MAX_STALE_MS = 30L * 24 * 60 * 60 * 1_000
    }
}
