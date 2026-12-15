package com.music.audify.data.lyrics

import com.music.audify.data.innertube.Innertube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/** YouTube's audience replay curve. Each value is the normalized replay intensity of one segment. */
data class BestPartHeatmap(
    val segmentMs: Long,
    val intensity: List<Float>,
    /** Timestamp of the first represented segment. Older cached curves default to zero. */
    val startMs: Long = 0L,
) {
    val durationMs: Long get() = startMs + segmentMs * intensity.size

    fun encode(): String = intensity.joinToString(",") { "%.3f".format(java.util.Locale.ROOT, it) }

    companion object {
        fun decode(segmentMs: Long, encoded: String, startMs: Long = 0L): BestPartHeatmap? =
            encoded.split(',').mapNotNull { it.toFloatOrNull() }
                .takeIf { segmentMs > 0 && startMs >= 0L && it.size >= 10 }
                ?.let { BestPartHeatmap(segmentMs, it, startMs) }
    }
}

/** Prism's Most-replayed / chorus algorithm, adapted to Audify's lyric and Innertube models. */
object BestPart {
    const val SKIP_HEAD_MS = 5_000L
    const val SKIP_TAIL_MS = 30_000L
    const val MIN_SONG_MS = 60_000L
    private const val MIN_RISE = 0.08f
    private const val MIN_LIFT = 0.03f
    private const val TREND_HALF_MS = 45_000.0

    /** Extracts YouTube's MARKER_TYPE_HEATMAP from an Innertube `next` response. */
    fun parse(response: JsonObject): BestPartHeatmap? {
        val entity = response.findObjects("macroMarkersListEntity")
            .firstOrNull { it.stringAt("markersList", "markerType") == "MARKER_TYPE_HEATMAP" }
            ?: return null
        val markers = (entity.valueAt("markersList", "markers") as? JsonArray)
            ?.mapNotNull { marker ->
                val obj = marker as? JsonObject ?: return@mapNotNull null
                val start = obj.stringAt("startMillis")?.toLongOrNull() ?: return@mapNotNull null
                val length = obj.stringAt("durationMillis")?.toLongOrNull() ?: return@mapNotNull null
                val value = obj.stringAt("intensityScoreNormalized")?.toFloatOrNull() ?: return@mapNotNull null
                if (start < 0L || length <= 0L || !value.isFinite()) return@mapNotNull null
                Triple(start, length, value.coerceIn(0f, 1f))
            }?.sortedBy { it.first } ?: return null
        if (markers.size < 10) return null
        val segmentMs = markers.map { it.second }.sorted()[markers.size / 2]
        if (segmentMs <= 0L) return null
        // Do not compress missing markers: doing so shifts every later timestamp.
        // Rebuild the original timeline and interpolate only the absent segments.
        val firstStart = markers.first().first
        val lastIndex = ((markers.last().first - firstStart).toDouble() / segmentMs).roundToInt()
        if (lastIndex !in 9..20_000) return null
        val known = HashMap<Int, Float>(markers.size)
        markers.forEach { (start, _, value) ->
            val index = ((start - firstStart).toDouble() / segmentMs).roundToInt()
            if (index !in 0..lastIndex) return null
            known[index] = value
        }
        if (known.size < 10) return null
        val indices = known.keys.sorted()
        val values = List(lastIndex + 1) { index ->
            known[index] ?: run {
                val before = indices.lastOrNull { it < index } ?: indices.first()
                val after = indices.firstOrNull { it > index } ?: indices.last()
                if (before == after) known.getValue(before) else {
                    val fraction = (index - before).toFloat() / (after - before)
                    known.getValue(before) + (known.getValue(after) - known.getValue(before)) * fraction
                }
            }
        }
        return BestPartHeatmap(segmentMs, values, firstStart)
    }

    /** Returns the start of a sustained replay peak, or null when no meaningful peak exists. */
    fun peakMs(heatmap: BestPartHeatmap, durationMs: Long = 0L): Long? {
        val duration = durationMs.takeIf { it > 0L } ?: heatmap.durationMs
        if (duration < MIN_SONG_MS || heatmap.segmentMs <= 0L || heatmap.intensity.size < 10) return null
        val segment = heatmap.segmentMs
        val values = heatmap.intensity
        val count = values.size
        val half = (4_500.0 / segment).roundToInt().coerceAtLeast(1)
        val smooth = FloatArray(count) { index ->
            var sum = 0f
            var n = 0
            for (j in (index - half).coerceAtLeast(0)..(index + half).coerceAtMost(count - 1)) {
                sum += values[j]
                n++
            }
            sum / n
        }
        val wide = (TREND_HALF_MS / segment).roundToInt().coerceAtLeast(3)
        val trend = FloatArray(count) { index ->
            val from = (index - wide).coerceAtLeast(1)
            val window = (from..(index + wide).coerceAtMost(count - 1)).map { smooth[it] }.sorted()
            window[window.size / 2]
        }
        fun rise(index: Int) = smooth[index] / trend[index].coerceAtLeast(0.05f) - 1f
        val head = maxOf(SKIP_HEAD_MS, 2L * segment)
        val candidates = (0 until count).filter {
            val timestamp = heatmap.startMs + it * segment
            timestamp >= head && timestamp <= duration - SKIP_TAIL_MS
        }
        if (candidates.isEmpty()) return null
        val peak = candidates.maxBy { rise(it) }
        if (rise(peak) < MIN_RISE || smooth[peak] - trend[peak] < MIN_LIFT) return null
        val floor = rise(peak) * 0.5f
        var start = peak
        while (start - 1 in candidates && rise(start - 1) >= floor) start--
        var jump = start
        for (index in start..peak) {
            if (values[index] / trend[index].coerceAtLeast(0.05f) - 1f >= floor) {
                jump = index
                break
            }
        }
        return heatmap.startMs + jump * segment
    }

    /** First occurrence of the most repeated timed lyric line (chorus fallback). */
    fun chorusMs(lines: List<LyricLine>, durationMs: Long): Long? {
        if (durationMs in 1 until MIN_SONG_MS) return null
        val timed = lines.filter { it.timeMs >= 0 && !it.isGap && it.text.isNotBlank() }
        if (timed.size < 4) return null
        val keys = timed.map { normalize(it.text) }
        val counts = keys.filter { it.length >= 4 }.groupingBy { it }.eachCount()
        val most = counts.values.maxOrNull() ?: return null
        if (most < 2) return null
        val limit = if (durationMs > 0L) durationMs - SKIP_TAIL_MS else Long.MAX_VALUE
        val first = keys.indices.firstOrNull { i ->
            counts[keys[i]] == most && timed[i].timeMs in SKIP_HEAD_MS..limit
        } ?: return null
        var start = first
        while (start - 1 >= 0 && (counts[keys[start - 1]] ?: 0) >= 2 &&
            (counts[keys[start - 1]] ?: 0) >= most - 1 &&
            timed[start - 1].timeMs >= SKIP_HEAD_MS && first - start < 4
        ) start--
        return timed[start].timeMs
    }

    /** Snap to a nearby lyric line, otherwise a reliable bar grid, otherwise one second earlier. */
    fun snap(
        targetMs: Long,
        lineStarts: List<Long>,
        bpm: Double? = null,
        firstBeatMs: Long? = null,
        beatConfidence: Double = 0.0,
    ): Long {
        // Only snap to a line genuinely adjacent to the detected section.
        // The old -4 s window could select the opening lyric when the replay
        // peak was near the start of a short track, turning Find Best Part into
        // an apparent restart at 0:00.
        lineStarts.filter { it in (targetMs - 1_500L)..(targetMs + 750L) && it >= SKIP_HEAD_MS }
            .minByOrNull { abs(it - targetMs) + if (it > targetMs) 1_500L else 0L }
            ?.let { return (it - 250L).coerceAtLeast(0L) }
        if (bpm != null && bpm in 50.0..220.0 && beatConfidence >= 0.6 && firstBeatMs != null && firstBeatMs >= 0L) {
            val barMs = 240_000.0 / bpm
            val bars = ((targetMs - firstBeatMs) / barMs).toLong()
            if (bars >= 0L) return (firstBeatMs + (bars * barMs).toLong()).coerceAtLeast(0L)
        }
        return (targetMs - 1_000L).coerceAtLeast(0L)
    }

    private fun normalize(text: String) = text.lowercase().filter(Char::isLetterOrDigit)

    private fun JsonObject.valueAt(vararg path: String): JsonElement? =
        path.asList().fold(this as JsonElement?) { current, key -> (current as? JsonObject)?.get(key) }

    private fun JsonObject.stringAt(vararg path: String): String? =
        (valueAt(*path) as? JsonPrimitive)?.contentOrNull

    private fun JsonElement.findObjects(name: String): Sequence<JsonObject> = sequence {
        when (this@findObjects) {
            is JsonObject -> for ((key, value) in this@findObjects) {
                if (key == name && value is JsonObject) yield(value)
                yieldAll(value.findObjects(name))
            }
            is JsonArray -> for (value in this@findObjects) yieldAll(value.findObjects(name))
            else -> Unit
        }
    }
}

/** Fetches the exact video's audience replay curve; absence is a normal fallback, not an error. */
object BestPartHeatmapSource {
    private data class Cached(val heatmap: BestPartHeatmap?, val fetchedAtMs: Long)
    private val cache = ConcurrentHashMap<String, Cached>()
    suspend fun fetch(videoId: String, forceRefresh: Boolean = false): BestPartHeatmap? = withContext(Dispatchers.IO) {
        if (!Regex("[A-Za-z0-9_-]{11}").matches(videoId)) return@withContext null
        val now = System.currentTimeMillis()
        val cached = cache[videoId]
        val ttl = if (cached?.heatmap != null) POSITIVE_TTL_MS else NEGATIVE_TTL_MS
        if (!forceRefresh && cached != null && now - cached.fetchedAtMs < ttl) return@withContext cached.heatmap
        // The app's HTTP layer is already concurrency-safe; this bounded in-memory cache
        // prevents repeat taps from requesting the same replay curve during one session.
        // Prism uses youtube.com's WEB client here. YouTube Music's `next`
        // response (Innertube.next) does not include MARKER_TYPE_HEATMAP.
        val response = runCatching { Innertube.bestPartHeatmap(videoId) }.getOrNull()
            ?: return@withContext null // A network/API failure must not become a cached negative result.
        val result = BestPart.parse(response)
        cache[videoId] = Cached(result, now)
        result
    }

    private const val POSITIVE_TTL_MS = 30L * 24 * 60 * 60 * 1_000
    private const val NEGATIVE_TTL_MS = 7L * 24 * 60 * 60 * 1_000
}

