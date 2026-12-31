// Portions adapted from Mochy-Music's GPL-3.0 Monochrome provider.
// Original project: https://github.com/realidkroo/Mochy-Music
// Copyright (C) Mochy-Music contributors. This file is distributed under GPL-3.0-or-later.
package com.music.audify.data.sources

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import com.music.audify.auth.EncryptedPrefs
import com.music.audify.data.Http
import com.music.audify.data.TrackLog
import com.music.audify.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.builtins.serializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.net.URI
import java.util.concurrent.ConcurrentHashMap

/** Native Monochrome Conductor v2 source. It only accepts streams whose bytes identify as FLAC. */
class MonochromeSource(
    override val config: SourceConfig,
    context: Context,
) : MusicSource, SourceRegistry.ConfigBacked {

    override val configId: String get() = config.id
    override val kind: SourceKind get() = SourceKind.MONOCHROME
    override val displayName: String get() = SourceKind.MONOCHROME.label

    private val appContext = context.applicationContext
    private val prefs by lazy {
        EncryptedPrefs.open(appContext, "monochrome_source", "monochrome_source_plain")
    }
    private val json = Json { ignoreUnknownKeys = true }
    private val sessionMutex = Mutex()
    // Match the client identity used by Mochy's Monochrome integration.
    private val userAgent = "Mochy/10.3.1 (Android ${Build.VERSION.RELEASE})"
    private val rateLimitedUntil = ConcurrentHashMap<String, Long>()

    /** Runs Monochrome's own Turnstile check immediately after the user opts in. */
    suspend fun prepareSession(): Boolean = withContext(Dispatchers.IO) {
        // Keep a valid persisted session instead of clearing it whenever the
        // source is enabled again. This prevents unnecessary Turnstile prompts
        // across app updates and routine source reinitialization.
        // session() renews only when the server-issued session has expired.
        session() != null
    }

    override suspend fun health(): SourceHealth = withContext(Dispatchers.IO) {
        httpRequest("$BASE/catalog/search/tracks?q=test&limit=1")?.use { response ->
            if (response.isSuccessful) SourceHealth.Ok("Monochrome server reachable")
            else SourceHealth.Unreachable("Monochrome returned HTTP ${response.code}")
        } ?: SourceHealth.Unreachable("Monochrome server is unavailable")
    }

    override suspend fun search(
        query: String,
        limit: Int,
        waitForAll: Boolean,
        request: StreamRequest?,
    ): List<Song> = withContext(Dispatchers.IO) {
        if (isRateLimited(BASE)) return@withContext emptyList()
        val url = "$BASE/catalog/search/tracks?q=${enc(query)}&limit=${limit.coerceIn(1, 25)}"
        // Conductor expects its short-lived session to be established before
        // the first catalogue/play request. Waiting for a 401 is too late on
        // deployments that answer an unauthenticated request with 403 instead.
        var heldSession = session() ?: return@withContext emptyList()
        var response = httpRequest(url, session = heldSession)
        if (response?.code == 401 || response?.code == 403) {
            response?.close()
            heldSession = session(forceRenew = true, rejectedSession = heldSession) ?: return@withContext emptyList()
            response = httpRequest(url, session = heldSession)
        }
        if (response?.code == 429) {
            response.use { recordRateLimit(BASE, it) }
            return@withContext emptyList()
        }
        val body = response?.use { it.takeIf { r -> r.isSuccessful }?.body?.string() }
            ?: return@withContext emptyList()
        val rows = runCatching { (json.parseToJsonElement(body) as? JsonObject)?.get("tracks") as? JsonArray }
            .getOrNull() ?: return@withContext emptyList()
        rows.mapNotNull { item ->
            val track = item as? JsonObject ?: return@mapNotNull null
            if ((track["playable"] as? JsonPrimitive)?.booleanOrNull == false) return@mapNotNull null
            val id = track.string("trackId") ?: track.string("id") ?: return@mapNotNull null
            val title = track.string("title")?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val artists = (track["artistNames"] as? JsonArray)?.mapNotNull {
                (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
            }?.takeIf { it.isNotEmpty() } ?: (track["artists"] as? JsonArray).orEmpty().mapNotNull {
                (it as? JsonObject)?.let { artist -> artist.string("displayName") ?: artist.string("name") }
            }
            val durationMs = track.long("duration")?.let { if (it > 10_000) it else it * 1000 }
            Song(
                videoId = SourceRegistry.trackKey(config.id, id),
                title = title,
                artist = artists.joinToString(", ").ifBlank { "Unknown Artist" },
                thumbnailUrl = null,
                durationText = durationMs?.let { ms ->
                    val seconds = ms / 1000
                    "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
                },
                albumName = track.string("albumTitle") ?: track.string("releaseTitle"),
                sourceQuality = ModuleSource.LOSSLESS,
                sourceHiRes = track.string("audioQuality")?.let { it.contains("HI", true) || it.contains("24", true) } == true,
            )
        }
    }

    override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? = withContext(Dispatchers.IO) {
        // Monochrome is a lossless-only source. Never relabel a lossy response as FLAC.
        if (isRateLimited(BASE)) return@withContext null
        val playUrl = "$BASE/v2/play/${enc(trackId)}?q=lossless"
        // Establish the Conductor session up front. Some edge responses are
        // 403 rather than 401, so a reactive-only check never opened Turnstile.
        var heldSession = session() ?: return@withContext null
        var playResponse = httpRequest(playUrl, session = heldSession)
        if (playResponse?.code == 401 || playResponse?.code == 403) {
            playResponse?.close()
            heldSession = session(forceRenew = true, rejectedSession = heldSession) ?: return@withContext null
            playResponse = httpRequest(playUrl, session = heldSession)
        }
        if (playResponse?.code == 429) {
            playResponse.use { recordRateLimit(BASE, it) }
            return@withContext null
        }
        val playBody = playResponse?.use { r -> if (r.isSuccessful) r.body?.string() else null }
            ?: return@withContext null
        val audioUrl = runCatching {
            val root = json.parseToJsonElement(playBody) as JsonObject
            root.string("url")?.takeIf(String::isNotBlank)?.let { raw ->
                URI(BASE.trimEnd('/') + "/").resolve(raw).toString()
            }
        }.getOrNull() ?: return@withContext null

        val head = httpRequest(audioUrl, range = true)?.use { r ->
            if (r.isSuccessful) r.body?.byteStream()?.use { input ->
                val buffer = ByteArray(42)
                var count = 0
                while (count < buffer.size) {
                    val read = input.read(buffer, count, buffer.size - count)
                    if (read < 0) break
                    count += read
                }
                if (count > 0) buffer.copyOf(count) else ByteArray(0)
            } else null
        } ?: return@withContext null
        val info = flacInfo(head) ?: run {
            TrackLog.w(TAG, "Monochrome returned a non-FLAC stream; refusing it")
            return@withContext null
        }
        SourceStream(
            url = audioUrl,
            format = StreamFormat(codec = "flac", sampleRateHz = info.sampleRate, bitDepth = info.bits),
            headers = mapOf("User-Agent" to userAgent),
        )
    }

    /** Obtain and persist a short-lived Conductor session after the site's own Turnstile check. */
    private suspend fun session(
        forceRenew: Boolean = false,
        rejectedSession: String? = null,
    ): String? = sessionMutex.withLock {
        val now = System.currentTimeMillis() / 1000
        val saved = prefs.getString(KEY_SESSION, null)
        val expires = prefs.getLong(KEY_EXPIRES, 0L)
        // Another concurrent request may already have replaced the credential
        // that this request was rejected with. Reuse that newer session rather
        // than launching a second Turnstile challenge.
        if (forceRenew && !rejectedSession.isNullOrBlank() && saved != null &&
            saved != rejectedSession && expires > now + RENEW_AHEAD_SECONDS
        ) return@withLock saved
        if (forceRenew) prefs.edit { remove(KEY_SESSION); remove(KEY_EXPIRES) }
        if (saved != null && expires > now + RENEW_AHEAD_SECONDS) return saved

        val token = MonochromeCheckActivity.requestToken(appContext) ?: return null
        val payload = """{"token":${json.encodeToString(String.serializer(), token)}}"""
        val response = httpRequest(SESSION_URL, method = "POST", body = payload, jsonBody = true) ?: return null
        val result = response.use { r -> if (r.isSuccessful) r.body?.string() else null } ?: return null
        val root = runCatching { json.parseToJsonElement(result) as JsonObject }.getOrNull() ?: return null
        // Never persist an empty/blank session. Doing so would cache an invalid
        // credential until its expiry and prevent a fresh verification attempt.
        val value = root.string("session")?.takeIf(String::isNotBlank) ?: return null
        val expiry = root.long("expires")?.takeIf { it > now } ?: now + NO_SESSION_SECONDS
        prefs.edit {
            putString(KEY_SESSION, value)
            putLong(KEY_EXPIRES, expiry)
        }
        value
    }

    private fun httpRequest(
        url: String,
        method: String = "GET",
        body: String? = null,
        jsonBody: Boolean = false,
        session: String? = null,
        range: Boolean = false,
    ) = runCatching {
        val builder = Request.Builder().url(url).header("User-Agent", userAgent)
            .header("Accept", if (jsonBody) "application/json" else "*/*")
        if (!session.isNullOrBlank()) builder.url("$url${if ('?' in url) '&' else '?'}s=${enc(session)}")
        if (range) builder.header("Range", "bytes=0-41")
        if (method == "POST") builder.post((body ?: "").toRequestBody("application/json".toMediaType()))
        Http.client.newCall(builder.build()).execute()
    }.getOrNull()

    private data class FlacInfo(val bits: Int, val sampleRate: Int)

    private fun flacInfo(bytes: ByteArray): FlacInfo? {
        if (bytes.size < 4 || bytes.copyOfRange(0, 4).decodeToString() != "fLaC") return null
        if (bytes.size < 26) return null
        val b = bytes.copyOfRange(8, 26).map { it.toInt() and 0xff }
        val rate = (b[10] shl 12) or (b[11] shl 4) or (b[12] shr 4)
        val bits = (((b[12] and 1) shl 4) or (b[13] shr 4)) + 1
        return if (rate in 8_000..768_000 && bits in 8..32) FlacInfo(bits, rate) else null
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun isRateLimited(server: String): Boolean =
        (rateLimitedUntil[server] ?: return false) > System.currentTimeMillis()

    private fun recordRateLimit(server: String, response: okhttp3.Response) {
        val seconds = response.header("Retry-After")?.toLongOrNull()?.coerceIn(1L, 300L) ?: 5L
        rateLimitedUntil[server] = System.currentTimeMillis() + seconds * 1000L
        TrackLog.w(TAG, "Monochrome rate limited; retry in ${seconds}s")
    }

    private companion object {
        const val TAG = "Audify"
        const val BASE = "https://conductor.monochrome.st"
        const val SESSION_URL = "$BASE/session"
        const val KEY_SESSION = "session"
        const val KEY_EXPIRES = "session_expires"
        // Refresh close to expiry, not 30 minutes early. Short-lived provider
        // sessions otherwise look expired immediately and trigger Turnstile
        // again on ordinary searches/playback.
        const val RENEW_AHEAD_SECONDS = 2 * 60L
        const val NO_SESSION_SECONDS = 40 * 60L
    }
}
