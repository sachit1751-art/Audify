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
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.TimeUnit

internal sealed interface ProviderReply {
    data class Success(val text: String) : ProviderReply
    data class Failure(val status: AiRequestStatus, val message: String, val retryable: Boolean = false) : ProviderReply
}

/** Multi-provider AI discovery. Local taste ranking remains available without any provider. */
object AiPlaylistRecommender {
    private val recommendationMutex = Mutex()
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(22, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun testConnection(): Boolean = withContext(Dispatchers.IO) {
        val provider = AiPlaylistSettings.provider.value
        val key = AiPlaylistSettings.apiKey.value.trim()
        val model = AiPlaylistSettings.model.value.trim()
        val endpoint = AiPlaylistSettings.endpoint.value.trim()
        if (key.isBlank()) {
            AiPlaylistSettings.updateStatus(AiRequestStatus.MISSING_KEY, "Add an API key for ${provider.label} first.")
            return@withContext false
        }
        if (model.isBlank()) {
            AiPlaylistSettings.updateStatus(AiRequestStatus.MODEL_NOT_FOUND, "Enter a model ID supported by ${provider.label}.")
            return@withContext false
        }
        if (provider == AiProvider.CUSTOM && !endpoint.startsWith("https://")) {
            AiPlaylistSettings.updateStatus(AiRequestStatus.PROVIDER_ERROR, "Custom provider URL must use HTTPS.")
            return@withContext false
        }
        when (val reply = callProvider(provider, key, model, endpoint, "Reply with exactly: AUDIFY_OK", "You are a connection test. Do not provide any other text.")) {
            is ProviderReply.Success -> {
                AiPlaylistSettings.updateStatus(AiRequestStatus.CONNECTED, "Connected to ${provider.label} · $model")
                true
            }
            is ProviderReply.Failure -> {
                AiPlaylistSettings.updateStatus(reply.status, reply.message)
                false
            }
        }
    }

    suspend fun recommend(
        seeds: List<Song>,
        listening: List<ListeningTrackSnapshot>,
    ): List<Song> = recommendationMutex.withLock {
        withContext(Dispatchers.IO) {
        val provider = AiPlaylistSettings.provider.value
        val apiKey = AiPlaylistSettings.apiKey.value.trim()
        val model = AiPlaylistSettings.model.value.trim()
        val endpoint = AiPlaylistSettings.endpoint.value.trim()
        if (!AiPlaylistSettings.enabled.value) {
            AiPlaylistSettings.updateStatus(AiRequestStatus.DISABLED, "AI discovery is off. Local personalization is still active.")
            return@withContext emptyList()
        }
        if (apiKey.isBlank()) {
            AiPlaylistSettings.updateStatus(
                AiRequestStatus.MISSING_KEY,
                "AI provider setup is not available in this version. Local playlist recommendations are still active.",
            )
            return@withContext emptyList()
        }
        if (model.isBlank()) {
            AiPlaylistSettings.updateStatus(AiRequestStatus.MODEL_NOT_FOUND, "Enter a model ID supported by ${provider.label}.")
            return@withContext emptyList()
        }
        if (seeds.isEmpty()) {
            AiPlaylistSettings.updateStatus(AiRequestStatus.NO_MATCHES, "Play or like a few tracks before asking AI to learn your taste.")
            return@withContext emptyList()
        }
        val dayBucket = System.currentTimeMillis() / AiPlaylistSettings.CACHE_TTL_MS
        val anchors = seeds.take(4).map { it.videoId }.sorted().joinToString("|")
        val tasteFingerprint = listening.asSequence()
            .sortedByDescending { it.lastPlayedAtEpochMs ?: 0L }
            .take(8)
            .joinToString("|") { "${it.videoId}:${it.plays}:${it.listenedMs / 60_000L}" }
        val signature = listOf(provider.id, endpoint, model, dayBucket, anchors, tasteFingerprint)
            .joinToString("|").take(1_400)
        AiPlaylistSettings.cached(signature)?.let { cached ->
            if (!cached.failure) AiPlaylistSettings.updateStatus(AiRequestStatus.CONNECTED, "Using ${cached.songs.size} cached AI picks from ${provider.label}.")
            return@withContext cached.songs
        }

        // Keep the context deliberately small and bounded. The model gets taste
        // signals, not a raw listening log, identifiers, or the entire library.
        val taste = listening.asSequence()
            .sortedWith(
                compareByDescending<ListeningTrackSnapshot> { it.plays }
                    .thenByDescending { it.listenedMs }
                    .thenByDescending { it.lastPlayedAtEpochMs ?: 0L },
            )
            .take(8)
            .map { snapshot ->
                "${snapshot.song.title.take(64)} — ${snapshot.song.artist.take(64)}; plays=${snapshot.plays.coerceAtLeast(0).coerceAtMost(999)}; minutes=${(snapshot.listenedMs.coerceAtLeast(0) / 60_000L).coerceAtMost(99_999)}"
            }
            .toList()
        val seedLines = seeds.take(4).map { "${it.title.take(64)} — ${it.artist.take(64)}" }
        val systemPrompt = "You are Audify's music discovery engine. Recommend only real, officially released songs. Never invent titles or artists. Output compact JSON only."
        val prompt = buildString {
            appendLine("Suggest at most 10 tracks for this listener. Return a balanced mix of familiar taste matches and adjacent discoveries.")
            appendLine("Avoid these seed tracks and avoid repeating the same artist excessively.")
            appendLine("Schema: {\"songs\":[{\"title\":\"song title\",\"artist\":\"primary artist\"}]}")
            appendLine("Top listening signals:")
            taste.forEach(::appendLine)
            appendLine("Strong taste anchors:")
            seedLines.forEach(::appendLine)
        }.take(MAX_PROMPT_CHARS)

        val reply = callProvider(provider, apiKey, model, endpoint, prompt, systemPrompt)
        val raw = when (reply) {
            is ProviderReply.Success -> reply.text
            is ProviderReply.Failure -> {
                AiPlaylistSettings.cacheFailure(signature, reply.status, reply.message)
                AiPlaylistSettings.updateStatus(reply.status, reply.message)
                return@withContext emptyList()
            }
        }
        val requested = parseSongRequests(raw)
        if (requested.isEmpty()) {
            val message = "${provider.label} responded, but its answer was not a usable song list. Check the model or try another one."
            AiPlaylistSettings.cacheFailure(signature, AiRequestStatus.INVALID_RESPONSE, message)
            AiPlaylistSettings.updateStatus(AiRequestStatus.INVALID_RESPONSE, message)
            return@withContext emptyList()
        }

        // Provider output is untrusted text. Search the catalogue and only keep
        // title + artist matches; never insert model-invented IDs or URLs.
        val semaphore = Semaphore(3)
        val resolved = coroutineScope {
            requested.map { (title, artist) ->
                async {
                    semaphore.withPermit {
                        withTimeoutOrNull(7_000L) {
                            runCatching { YtMusicRepository.search("$title $artist", SearchFilter.SONGS).getOrNull().orEmpty() }
                                .getOrNull()
                                .orEmpty()
                                .filterIsInstance<SearchResult.Track>()
                                .map { it.song }
                                .firstOrNull { result ->
                                    val titleMatch = normalize(result.title) == normalize(title) ||
                                        normalize(result.title).contains(normalize(title)) || normalize(title).contains(normalize(result.title))
                                    val artistMatch = normalize(result.artist).contains(normalize(artist)) ||
                                        normalize(artist).contains(normalize(result.artist))
                                    titleMatch && artistMatch
                                }
                        }
                    }
                }
            }.awaitAll().filterNotNull()
        }.distinctBy { it.videoId }

        if (resolved.isNotEmpty()) {
            AiPlaylistSettings.cache(signature, resolved)
            AiPlaylistSettings.updateStatus(AiRequestStatus.CONNECTED, "Found ${resolved.size} verified tracks from ${provider.label}.")
        } else {
            val message = "${provider.label} returned suggestions, but YouTube Music could not verify matching tracks. Try refreshing later."
            AiPlaylistSettings.cacheFailure(signature, AiRequestStatus.NO_MATCHES, message)
            AiPlaylistSettings.updateStatus(AiRequestStatus.NO_MATCHES, message)
        }
        resolved
        }
    }

    private suspend fun callProvider(
        provider: AiProvider,
        apiKey: String,
        model: String,
        endpoint: String,
        prompt: String,
        systemPrompt: String,
    ): ProviderReply {
        val request = runCatching { buildRequest(provider, apiKey, model, endpoint, prompt, systemPrompt) }
            .getOrElse {
                return ProviderReply.Failure(AiRequestStatus.PROVIDER_ERROR, it.message ?: "Invalid provider configuration")
            }
        repeat(2) { attempt ->
            val result = runCatching {
                client.newCall(request).execute().use { response ->
                    val payload = response.body.byteStream().use { stream ->
                        val bytes = ByteArray(MAX_RESPONSE_CHARS)
                        var offset = 0
                        while (offset < bytes.size) {
                            val count = stream.read(bytes, offset, bytes.size - offset)
                            if (count <= 0) break
                            offset += count
                        }
                        String(bytes, 0, offset, Charsets.UTF_8)
                    }
                    if (!response.isSuccessful) {
                        mapHttpFailure(response.code, payload, provider, model)
                    } else {
                        val text = extractText(provider.protocol, payload)
                        if (text.isNullOrBlank()) ProviderReply.Failure(
                            AiRequestStatus.INVALID_RESPONSE,
                            "${provider.label} returned an empty or unsupported response. Check the selected model.",
                        ) else ProviderReply.Success(text)
                    }
                }
            }.getOrElse { error ->
                ProviderReply.Failure(
                    AiRequestStatus.NETWORK_ERROR,
                    when (error) {
                        is SocketTimeoutException -> "${provider.label} timed out. Check your connection or try a faster model."
                        else -> "Could not reach ${provider.label}. Check the network and provider endpoint."
                    },
                    retryable = true,
                )
            }
            if (result !is ProviderReply.Failure || !result.retryable || attempt == 1) return result
            delay(450L)
        }
        return ProviderReply.Failure(AiRequestStatus.PROVIDER_ERROR, "Provider request failed.")
    }

    private fun buildRequest(
        provider: AiProvider,
        apiKey: String,
        model: String,
        endpoint: String,
        prompt: String,
        systemPrompt: String,
    ): Request {
        val json = "application/json; charset=utf-8".toMediaType()
        val builder = Request.Builder()
        val body = when (provider.protocol) {
            AiProtocol.OPENAI_COMPATIBLE -> {
                val url = (endpoint.ifBlank { provider.endpoint }).toHttpUrl()
                builder.url(url)
                    .header("Authorization", "Bearer $apiKey")
                if (provider == AiProvider.OPENROUTER) {
                    builder.header("HTTP-Referer", "https://audify.app")
                        .header("X-Title", "Audify Music Player")
                }
                JSONObject().apply {
                    put("model", model)
                    put("temperature", 0.55)
                    put("max_tokens", MAX_OUTPUT_TOKENS)
                    put("messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(JSONObject().put("role", "user").put("content", prompt)))
                }
            }
            AiProtocol.ANTHROPIC -> {
                builder.url(endpoint.ifBlank { provider.endpoint })
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                JSONObject().apply {
                    put("model", model)
                    put("max_tokens", MAX_OUTPUT_TOKENS)
                    put("system", systemPrompt)
                    put("messages", JSONArray().put(JSONObject()
                        .put("role", "user")
                        .put("content", prompt)))
                }
            }
            AiProtocol.GEMINI -> {
                val base = endpoint.ifBlank { provider.endpoint }.trimEnd('/')
                val url = "$base/${model}:generateContent".toHttpUrl().newBuilder()
                    .build()
                builder.url(url).header("x-goog-api-key", apiKey)
                JSONObject().apply {
                    put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                    put("contents", JSONArray().put(JSONObject().put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                    put("generationConfig", JSONObject()
                        .put("temperature", 0.55)
                        .put("maxOutputTokens", MAX_OUTPUT_TOKENS)
                        .put("responseMimeType", "application/json"))
                }
            }
        }
        return builder.header("Accept", "application/json")
            .post(body.toString().toRequestBody(json))
            .build()
    }

    internal fun mapHttpFailure(code: Int, payload: String, provider: AiProvider, model: String): ProviderReply.Failure {
        val errorText = extractErrorMessage(payload).orEmpty().take(180)
        val lower = (errorText + " " + payload.take(1_200)).lowercase(Locale.ROOT)
        val (status, message) = when {
            code == 401 || code == 403 || lower.contains("invalid_api_key") || lower.contains("incorrect api key") ->
                AiRequestStatus.INVALID_KEY to "${provider.label} rejected this API key or its permissions. Check the key and project access."
            code == 402 || lower.contains("insufficient_quota") || lower.contains("credit balance") || lower.contains("billing") ->
                AiRequestStatus.INSUFFICIENT_CREDITS to "${provider.label} reports insufficient credits or billing quota. Add credits or choose another provider."
            code == 429 -> AiRequestStatus.RATE_LIMITED to "${provider.label} rate limit reached. Wait before retrying or use a provider with available quota."
            code == 413 || lower.contains("context_length") || lower.contains("maximum context") || lower.contains("too many tokens") ->
                AiRequestStatus.CONTEXT_TOO_LARGE to "The selected model rejected the request size. Choose a larger-context model or reduce the model's input requirements."
            code == 404 || lower.contains("model_not_found") || lower.contains("model not found") || lower.contains("model does not exist") ->
                AiRequestStatus.MODEL_NOT_FOUND to "Model '$model' is unavailable for ${provider.label}. Check its exact model ID and access."
            code >= 500 -> AiRequestStatus.PROVIDER_ERROR to "${provider.label} is temporarily unavailable (HTTP $code). Try again later."
            else -> AiRequestStatus.PROVIDER_ERROR to "${provider.label} rejected the request (HTTP $code). ${errorText.ifBlank { "Check provider settings and model compatibility." }}"
        }
        return ProviderReply.Failure(status, "$message Local recommendations remain available.", retryable = code >= 500)
    }

    private fun extractErrorMessage(payload: String): String? = runCatching {
        val root = JSONObject(payload)
        val error = root.opt("error")
        when (error) {
            is JSONObject -> error.optString("message").orEmpty().ifBlank { error.optString("status").orEmpty() }
            is String -> error
            else -> root.optString("message").orEmpty()
        }
    }.getOrDefault("")

    private fun extractText(protocol: AiProtocol, payload: String): String? = runCatching {
        val root = JSONObject(payload)
        when (protocol) {
            AiProtocol.OPENAI_COMPATIBLE -> {
                val message = root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                contentText(message?.opt("content"))
                    ?: message?.optString("refusal")?.takeIf(String::isNotBlank)
            }
            AiProtocol.ANTHROPIC -> contentText(root.optJSONArray("content"))
            AiProtocol.GEMINI -> {
                val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
                contentText(candidate?.optJSONObject("content")?.optJSONArray("parts"))
            }
        }
    }.getOrNull()

    private fun contentText(value: Any?): String? = when (value) {
        is String -> value
        is JSONArray -> buildString {
            for (i in 0 until value.length()) {
                when (val item = value.opt(i)) {
                    is JSONObject -> item.optString("text").takeIf(String::isNotBlank)?.let(::appendLine)
                    is String -> appendLine(item)
                }
            }
        }.trim().takeIf(String::isNotBlank)
        else -> null
    }

    internal fun parseSongRequests(raw: String): List<Pair<String, String>> {
        val clean = raw.replace("```json", "", ignoreCase = true).replace("```", "").trim()
        // Parse only complete per-song objects. This tolerates providers that
        // wrap their JSON in Markdown or a short explanatory sentence, while
        // avoiding JSONObject's platform-specific null-string behaviour.
        val objectPattern = Regex("\\{[^{}]*\\}")
        val titlePattern = Regex("\\\"title\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"")
        val artistPattern = Regex("\\\"(?:artist|artists)\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"")
        return objectPattern.findAll(clean).mapNotNull { match ->
            val title = titlePattern.find(match.value)?.groupValues?.getOrNull(1)?.let(::unescapeJsonString).orEmpty().trim().take(100)
            val artist = artistPattern.find(match.value)?.groupValues?.getOrNull(1)?.let(::unescapeJsonString).orEmpty().trim().take(100)
            (title to artist).takeIf { title.isNotBlank() && artist.isNotBlank() }
        }.distinctBy { (title, artist) -> normalize(title) + normalize(artist) }
            .take(MAX_RECOMMENDATIONS)
            .toList()
    }

    private fun unescapeJsonString(value: String): String = value
        .replace("\\/", "/")
        .replace("\\\"", "\"")
        .replace("\\n", " ")
        .replace("\\r", " ")
        .replace("\\t", " ")
        .replace("\\\\", "\\")

    private fun normalize(value: String): String = value.lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]"), "")

    private const val MAX_PROMPT_CHARS = 3_500
    private const val MAX_RESPONSE_CHARS = 48_000
    private const val MAX_OUTPUT_TOKENS = 800
    private const val MAX_RECOMMENDATIONS = 10
}
