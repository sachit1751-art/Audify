package com.music.audify.data

import android.content.Context
import org.json.JSONObject
import java.security.MessageDigest
import java.util.LinkedHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

internal fun localMediaMetadataCacheIdentity(uri: String, modifiedMillis: Long?, sizeBytes: Long?): String? {
    if (uri.isBlank() || modifiedMillis == null || modifiedMillis <= 0 || sizeBytes == null || sizeBytes < 0) {
        return null
    }
    val identity = "$uri\u0000$modifiedMillis\u0000$sizeBytes"
    return MessageDigest.getInstance("SHA-256")
        .digest(identity.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

internal fun localMediaPathBatches(paths: List<String>, batchSize: Int = 300): List<List<String>> {
    require(batchSize > 0)
    return paths.chunked(batchSize)
}

/** Metadata extracted from an audio container, independent of its current URI. */
internal data class LocalMediaMetadata(
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long?,
    val trackNumber: Int?,
)

/**
 * Small persistent LRU keyed by URI + provider modification time (milliseconds) + byte size.
 * A changed/replaced file therefore cannot inherit stale tags from its previous
 * contents. The cache is deliberately bounded so a very large library cannot
 * turn preferences into an unbounded metadata database.
 */
internal class LocalMediaMetadataCache internal constructor(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val entries = LinkedHashMap<String, LocalMediaMetadata>(MAX_ENTRIES, 0.75f, true)
    private val persistedKeys = LinkedHashSet<String>()
    private var dirty = false

    init {
        synchronized(entries) {
            preferences.getString(INDEX_KEY, "").orEmpty().lineSequence()
                .filter(String::isNotBlank)
                .take(MAX_ENTRIES)
                .forEach { key ->
                    persistedKeys += key
                    preferences.getString(ENTRY_PREFIX + key, null)?.let { encoded ->
                        runCatching {
                            val json = JSONObject(encoded)
                            entries[key] = LocalMediaMetadata(
                                title = json.optString("title").takeIf(String::isNotEmpty),
                                artist = json.optString("artist").takeIf(String::isNotEmpty),
                                album = json.optString("album").takeIf(String::isNotEmpty),
                                durationMs = json.optLong("duration", -1L).takeIf { it > 0 },
                                trackNumber = json.optInt("track", -1).takeIf { it > 0 },
                            )
                        }
                    }
                }
        }
    }

    fun get(uri: String, modifiedMillis: Long?, sizeBytes: Long?): LocalMediaMetadata? {
        val key = localMediaMetadataCacheIdentity(uri, modifiedMillis, sizeBytes) ?: return null
        return synchronized(entries) { entries[key] }
    }

    fun put(uri: String, modifiedMillis: Long?, sizeBytes: Long?, metadata: LocalMediaMetadata) {
        val key = localMediaMetadataCacheIdentity(uri, modifiedMillis, sizeBytes) ?: return
        synchronized(entries) {
            entries[key] = metadata
            while (entries.size > MAX_ENTRIES) {
                val eldest = entries.entries.iterator().next().key
                entries.remove(eldest)
            }
            dirty = true
        }
    }

    /** Persist the whole bounded LRU once at the end of a scan, not once per file. */
    fun flush() {
        synchronized(entries) {
            if (!dirty) return
            val editor = preferences.edit()
            persistedKeys.filterNot(entries::containsKey).forEach { key -> editor.remove(ENTRY_PREFIX + key) }
            entries.forEach { (key, metadata) ->
                val json = JSONObject()
                    .put("title", metadata.title)
                    .put("artist", metadata.artist)
                    .put("album", metadata.album)
                    .put("duration", metadata.durationMs ?: -1L)
                    .put("track", metadata.trackNumber ?: -1)
                editor.putString(ENTRY_PREFIX + key, json.toString())
            }
            editor.putString(INDEX_KEY, entries.keys.joinToString("\n"))
            editor.apply()
            persistedKeys.clear()
            persistedKeys.addAll(entries.keys)
            dirty = false
        }
    }

    companion object {
        private const val PREFERENCES = "local_media_metadata_v1"
        private const val INDEX_KEY = "index"
        private const val ENTRY_PREFIX = "entry_"
        private const val MAX_ENTRIES = 10_000

        @Volatile private var instance: LocalMediaMetadataCache? = null

        fun get(context: Context): LocalMediaMetadataCache = instance ?: synchronized(this) {
            instance ?: LocalMediaMetadataCache(context).also { instance = it }
        }
    }
}

/** Low-overhead counters exposed to instrumentation tests and benchmark harnesses. */
internal object LocalMediaDiscoveryMetrics {
    private val providerQueries = AtomicLong()
    private val metadataExtractions = AtomicLong()
    private val cacheHits = AtomicLong()
    private val activeExtractions = AtomicInteger()
    private val maxConcurrentExtractions = AtomicInteger()
    private val peakObservedHeapBytes = AtomicLong()
    @Volatile private var lastScanDurationMs = 0L

    data class Snapshot(
        val scanDurationMs: Long,
        val providerQueries: Long,
        val metadataExtractions: Long,
        val cacheHits: Long,
        val maxConcurrentExtractions: Int,
        val peakObservedHeapBytes: Long,
    ) {
        val cacheHitRate: Double
            get() = if (cacheHits + metadataExtractions == 0L) 0.0 else cacheHits.toDouble() / (cacheHits + metadataExtractions)
    }

    fun beginScan() {
        providerQueries.set(0)
        metadataExtractions.set(0)
        cacheHits.set(0)
        maxConcurrentExtractions.set(0)
        peakObservedHeapBytes.set(usedHeapBytes())
        lastScanDurationMs = 0L
    }

    fun finishScan(startNanos: Long) {
        lastScanDurationMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
        sampleHeap()
    }

    fun recordProviderQuery() { providerQueries.incrementAndGet() }
    fun recordMetadataExtraction() { metadataExtractions.incrementAndGet() }
    fun recordCacheHit() { cacheHits.incrementAndGet() }

    fun extractionStarted(): Int {
        val active = activeExtractions.incrementAndGet()
        maxConcurrentExtractions.updateAndGet { previous -> maxOf(previous, active) }
        sampleHeap()
        return active
    }

    fun extractionFinished() { activeExtractions.decrementAndGet(); sampleHeap() }

    fun snapshot(): Snapshot = Snapshot(
        scanDurationMs = lastScanDurationMs,
        providerQueries = providerQueries.get(),
        metadataExtractions = metadataExtractions.get(),
        cacheHits = cacheHits.get(),
        maxConcurrentExtractions = maxConcurrentExtractions.get(),
        peakObservedHeapBytes = peakObservedHeapBytes.get(),
    )

    private fun sampleHeap() {
        val used = usedHeapBytes()
        peakObservedHeapBytes.updateAndGet { previous -> maxOf(previous, used) }
    }

    private fun usedHeapBytes(): Long {
        val runtime = Runtime.getRuntime()
        return runtime.totalMemory() - runtime.freeMemory()
    }
}
