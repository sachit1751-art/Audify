// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.playlist

import com.music.audify.data.YtMusicRepository
import com.music.audify.data.model.SearchFilter
import com.music.audify.data.model.SearchResult
import com.music.audify.data.model.Song
import com.music.audify.data.stats.ListeningTrackSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Optional AI discovery. Local taste ranking remains fully functional without a key or network. */
object AiPlaylistRecommender {
    private const val ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun recommend(
        seeds: List<Song>,
        listening: List<ListeningTrackSnapshot>,
    ): List<Song> = withContext(Dispatchers.IO) {
        val apiKey = AiPlaylistSettings.apiKey.value.trim()
        if (!AiPlaylistSettings.enabled.value || apiKey.isBlank() || seeds.isEmpty()) return@withContext emptyList()
        val model = AiPlaylistSettings.model.value
        // One automatic AI refresh per taste-anchor set per day; manual refresh clears this cache.
        val dayBucket = System.currentTimeMillis() / AiPlaylistSettings.CACHE_TTL_MS
        val anchors = seeds.take(4).map { it.videoId }.sorted().joinToString("|")
        val signature = (model + "|day:" + dayBucket + "|anchors:" + anchors).take(900)
        AiPlaylistSettings.cached(signature)?.let { return@withContext it }

        val taste = listening.sortedWith(
            compareByDescending<ListeningTrackSnapshot> { it.plays }
                .thenByDescending { it.listenedMs }
                .thenByDescending { it.lastPlayedAtEpochMs ?: 0L },
        ).take(24).map { snapshot ->
            "${snapshot.song.title} — ${snapshot.song.artist} (plays ${snapshot.plays}, minutes ${snapshot.listenedMs / 60_000L})"
        }
        val seedLines = seeds.take(8).map { "${it.title} — ${it.artist}" }
        val prompt = buildString {
            appendLine("Act as a music recommendation engine. Recommend 12 real, released songs for this listener.")
            appendLine("Infer genre, mood, era, energy and artist affinities from these listening signals.")
            appendLine("Return a balanced mix: some close matches and meaningful discovery; do not repeat any seed track.")
            appendLine("Do not invent songs. Return only JSON: {\"songs\":[{\"title\":\"...\",\"artist\":\"...\"}]}.")
            appendLine("Listening history, ordered by engagement:")
            taste.forEach(::appendLine)
            appendLine("Favourite / strongest seed tracks:")
            seedLines.forEach(::appendLine)
        }
        val requestBody = JSONObject().apply {
            put("model", model)
            put("temperature", 0.65)
            put("max_tokens", 1000)
            put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        }.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(ENDPOINT)
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://audify.app")
            .header("X-Title", "Audify Music Player")
            .post(requestBody)
            .build()

        val raw = runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val payload = response.body.string()
                JSONObject(payload).optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content")
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: run {
            AiPlaylistSettings.cacheFailure(signature)
            return@withContext emptyList()
        }

        val clean = raw.replace("```json", "", ignoreCase = true).replace("```", "").trim()
        val items = runCatching {
            val json = JSONObject(clean)
            json.optJSONArray("songs") ?: json.optJSONArray("recommendations") ?: JSONArray()
        }.getOrElse {
            runCatching { JSONArray(clean) }.getOrDefault(JSONArray())
        }
        val requested = buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val title = item.optString("title").trim()
                val artist = item.optString("artist").trim()
                if (title.isNotBlank() && artist.isNotBlank()) add(title to artist)
            }
        }.distinctBy { (title, artist) -> (title + artist).lowercase() }.take(18)
        if (requested.isEmpty()) {
            AiPlaylistSettings.cacheFailure(signature)
            return@withContext emptyList()
        }

        val semaphore = Semaphore(4)
        val resolved = coroutineScope {
            requested.map { (title, artist) ->
                async {
                    semaphore.withPermit {
                        withTimeoutOrNull(8_000L) {
                            YtMusicRepository.search("$title $artist", SearchFilter.SONGS)
                                .getOrNull()
                                .orEmpty()
                                .filterIsInstance<SearchResult.Track>()
                                .map { it.song }
                                .firstOrNull { result ->
                                    val titleMatch = normalize(result.title).contains(normalize(title)) || normalize(title).contains(normalize(result.title))
                                    val artistMatch = normalize(result.artist).contains(normalize(artist)) || normalize(artist).contains(normalize(result.artist))
                                    titleMatch && artistMatch
                                }
                        }
                    }
                }
            }.awaitAll().filterNotNull()
        }.distinctBy { it.videoId }

        if (resolved.isNotEmpty()) AiPlaylistSettings.cache(signature, resolved)
        else AiPlaylistSettings.cacheFailure(signature)
        resolved
    }

    private fun normalize(value: String): String = value.lowercase()
        .replace(Regex("[^\\p{L}\\p{N}]"), "")
}
