// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.playlist

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.music.audify.auth.EncryptedPrefs
import com.music.audify.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Providers with a supported chat-completions/messages/generateContent protocol. */
enum class AiProvider(
    val id: String,
    val label: String,
    val endpoint: String,
    val defaultModel: String,
    val protocol: AiProtocol = AiProtocol.OPENAI_COMPATIBLE,
) {
    OPENROUTER("openrouter", "OpenRouter", "https://openrouter.ai/api/v1/chat/completions", "openai/gpt-6-luna"),
    OPENAI("openai", "OpenAI", "https://api.openai.com/v1/chat/completions", "gpt-6-luna"),
    ANTHROPIC("anthropic", "Anthropic", "https://api.anthropic.com/v1/messages", "claude-haiku-5-5", AiProtocol.ANTHROPIC),
    GEMINI("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/models", "gemini-3.8-flash", AiProtocol.GEMINI),
    GROQ("groq", "Groq", "https://api.groq.com/openai/v1/chat/completions", "openai/gpt-oss-120b"),
    DEEPSEEK("deepseek", "DeepSeek", "https://api.deepseek.com/chat/completions", "deepseek-flash"),
    MISTRAL("mistral", "Mistral", "https://api.mistral.ai/v1/chat/completions", "mistral-medium-3-5"),
    TOGETHER("together", "Together AI", "https://api.together.xyz/v1/chat/completions", "moonshotai/Kimi-K3"),
    FIREWORKS("fireworks", "Fireworks AI", "https://api.fireworks.ai/inference/v1/chat/completions", "accounts/fireworks/models/glm-5p3-flash"),
    CUSTOM("custom", "Custom OpenAI-compatible", "", ""),
    ;

    companion object {
        fun fromId(id: String?): AiProvider = entries.firstOrNull { it.id == id } ?: OPENROUTER
    }
}

enum class AiProtocol { OPENAI_COMPATIBLE, ANTHROPIC, GEMINI }

data class AiModelPreset(val label: String, val id: String, val description: String)

/** Small, human-readable starting points; the model ID remains editable for advanced users. */
fun AiProvider.modelPresets(): List<AiModelPreset> = when (this) {
    AiProvider.OPENROUTER -> listOf(
        AiModelPreset("Fast · GPT-6 Luna", "openai/gpt-6-luna", "Quick recommendations with lower cost"),
        AiModelPreset("Balanced · Gemini 3.8 Flash", "google/gemini-3.8-flash", "Good speed and quality"),
        AiModelPreset("Creative · Claude Haiku 5.5", "anthropic/claude-haiku-5-5", "Strong lightweight writing"),
    )
    AiProvider.OPENAI -> listOf(
        AiModelPreset("Fast · GPT-6 Luna", "gpt-6-luna", "Quick recommendations with lower cost"),
        AiModelPreset("Balanced · GPT-6.2 Sol", "gpt-6.2-sol", "Higher quality for varied discovery"),
        AiModelPreset("Advanced · GPT-6.3 Astra", "gpt-6.3-astra", "Most capable; may cost more"),
    )
    AiProvider.ANTHROPIC -> listOf(
        AiModelPreset("Fast · Claude Haiku 5.5", "claude-haiku-5-5", "Quick, lightweight recommendations"),
        AiModelPreset("Balanced · Claude Sonnet 5.5", "claude-sonnet-5-5", "Stronger reasoning and variety"),
        AiModelPreset("Advanced · Claude Opus 5.5", "claude-opus-5-5", "Highest capability; may cost more"),
    )
    AiProvider.GEMINI -> listOf(
        AiModelPreset("Fast · Gemini 3.5 Flash Lite", "gemini-3.5-flash-lite", "Fast and efficient"),
        AiModelPreset("Balanced · Gemini 3.8 Flash", "gemini-3.8-flash", "Good speed and quality"),
        AiModelPreset("Advanced · Gemini 4 Argon", "gemini-4-argon", "Higher capability"),
    )
    AiProvider.GROQ -> listOf(
        AiModelPreset("Fast · GPT-OSS 20B", "openai/gpt-oss-20b", "Fast open model"),
        AiModelPreset("Balanced · GPT-OSS 120B", "openai/gpt-oss-120b", "More capable open model"),
    )
    AiProvider.DEEPSEEK -> listOf(
        AiModelPreset("Fast · DeepSeek Flash", "deepseek-flash", "Fast general-purpose model"),
        AiModelPreset("Advanced · DeepSeek V4 Pro", "deepseek-v4-pro", "Higher capability"),
    )
    AiProvider.MISTRAL -> listOf(
        AiModelPreset("Balanced · Mistral Medium 3.5", "mistral-medium-3-5", "General-purpose recommendations"),
        AiModelPreset("Latest alias · Mistral Medium", "mistral-medium-latest", "Follows Mistral's current Medium model"),
    )
    AiProvider.TOGETHER -> listOf(
        AiModelPreset("Balanced · Kimi K3", "moonshotai/Kimi-K3", "General-purpose recommendations"),
        AiModelPreset("Open model · GPT-OSS 120B", "openai/gpt-oss-120b", "Open-weight model"),
    )
    AiProvider.FIREWORKS -> listOf(
        AiModelPreset("Fast · GLM 5.3 Flash", "accounts/fireworks/models/glm-5p3-flash", "Fast general-purpose model"),
        AiModelPreset("Balanced · Kimi K2.5", "accounts/fireworks/models/kimi-k2p5", "More capable general-purpose model"),
    )
    AiProvider.CUSTOM -> emptyList()
}

enum class AiRequestStatus {
    IDLE, CONNECTED, DISABLED, MISSING_KEY, INVALID_KEY, INSUFFICIENT_CREDITS,
    RATE_LIMITED, MODEL_NOT_FOUND, CONTEXT_TOO_LARGE, PROVIDER_ERROR,
    NETWORK_ERROR, INVALID_RESPONSE, NO_MATCHES,
}

data class AiCachedResult(val songs: List<Song>, val failure: Boolean)

/** Explicit opt-in AI configuration, provider-specific encrypted keys and bounded response cache. */
object AiPlaylistSettings {
    private const val PREFS = "audify_ai_playlist_secure"
    private const val PLAIN_PREFS = "audify_ai_playlist_plain"
    private const val KEY_ENABLED = "recommendations_enabled"
    private const val KEY_PROVIDER = "provider"
    private const val LEGACY_KEY_API_KEY = "openrouter_api_key"
    private const val LEGACY_KEY_MODEL = "openrouter_model"
    private const val KEY_CACHE_SIGNATURE = "recommendation_signature"
    private const val KEY_CACHE_TIME = "recommendation_time"
    private const val KEY_CACHE_SONGS = "recommendation_songs"
    private const val KEY_CACHE_FAILURE = "recommendation_failure"
    private const val KEY_CACHE_STATUS = "recommendation_failure_status"
    private const val KEY_CACHE_MESSAGE = "recommendation_failure_message"
    const val CACHE_TTL_MS = 24L * 60L * 60L * 1_000L
    const val FAILURE_CACHE_TTL_MS = 5L * 60L * 1_000L

    private lateinit var prefs: SharedPreferences
    private val _enabled = MutableStateFlow(false)
    val enabled = _enabled.asStateFlow()
    private val _provider = MutableStateFlow(AiProvider.OPENROUTER)
    val provider = _provider.asStateFlow()
    private val _apiKey = MutableStateFlow("")
    val apiKey = _apiKey.asStateFlow()
    private val _model = MutableStateFlow(AiProvider.OPENROUTER.defaultModel)
    val model = _model.asStateFlow()
    private val _endpoint = MutableStateFlow("")
    val endpoint = _endpoint.asStateFlow()
    private val _revision = MutableStateFlow(0L)
    val revision = _revision.asStateFlow()
    private val _requestStatus = MutableStateFlow(AiRequestStatus.IDLE)
    val requestStatus = _requestStatus.asStateFlow()
    private val _requestMessage = MutableStateFlow("")
    val requestMessage = _requestMessage.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        prefs = EncryptedPrefs.open(context.applicationContext, PREFS, PLAIN_PREFS)
        // Preserve the existing OpenRouter setup from v1.9.8 when upgrading to
        // the multi-provider key store.
        if (prefs.getString(keyName(AiProvider.OPENROUTER), null) == null) {
            val oldKey = prefs.getString(LEGACY_KEY_API_KEY, null)
            if (!oldKey.isNullOrBlank()) prefs.edit { putString(keyName(AiProvider.OPENROUTER), oldKey) }
        }
        if (prefs.getString(modelName(AiProvider.OPENROUTER), null) == null) {
            val oldModel = prefs.getString(LEGACY_KEY_MODEL, null)
            if (!oldModel.isNullOrBlank()) prefs.edit { putString(modelName(AiProvider.OPENROUTER), oldModel) }
        }
        _enabled.value = prefs.getBoolean(KEY_ENABLED, false)
        _provider.value = AiProvider.fromId(prefs.getString(KEY_PROVIDER, AiProvider.OPENROUTER.id))
        loadSelectedProvider()
    }

    @Synchronized
    fun keyFor(provider: AiProvider): String = if (::prefs.isInitialized) {
        prefs.getString(keyName(provider), "").orEmpty()
    } else ""

    @Synchronized
    fun modelFor(provider: AiProvider): String = if (::prefs.isInitialized) {
        prefs.getString(modelName(provider), provider.defaultModel).orEmpty().ifBlank { provider.defaultModel }
    } else provider.defaultModel

    @Synchronized
    fun endpointFor(provider: AiProvider): String = if (::prefs.isInitialized && provider == AiProvider.CUSTOM) {
        prefs.getString(KEY_CUSTOM_ENDPOINT, "").orEmpty()
    } else provider.endpoint

    @Synchronized
    fun selectProvider(provider: AiProvider) {
        check(::prefs.isInitialized) { "AI playlist settings are not initialized" }
        prefs.edit { putString(KEY_PROVIDER, provider.id) }
        _provider.value = provider
        loadSelectedProvider()
        invalidateCache()
        _revision.value++
    }

    @Synchronized
    fun save(
        enabled: Boolean,
        provider: AiProvider,
        apiKey: String,
        model: String,
        endpoint: String = provider.endpoint,
    ) {
        check(::prefs.isInitialized) { "AI playlist settings are not initialized" }
        val cleanKey = apiKey.trim().removePrefix("Bearer ").trim().take(1_024)
        val cleanModel = model.trim().ifBlank { provider.defaultModel }.take(160)
        val cleanEndpoint = endpoint.trim().take(300).trimEnd('/')
        require(provider != AiProvider.CUSTOM || cleanEndpoint.startsWith("https://")) {
            "Custom endpoint must be an HTTPS URL"
        }
        prefs.edit {
            putBoolean(KEY_ENABLED, enabled)
            putString(KEY_PROVIDER, provider.id)
            putString(keyName(provider), cleanKey)
            putString(modelName(provider), cleanModel)
            if (provider == AiProvider.CUSTOM) putString(KEY_CUSTOM_ENDPOINT, cleanEndpoint)
            if (!enabled || cleanKey.isBlank() || provider != _provider.value ||
                cleanKey != _apiKey.value || cleanModel != _model.value || cleanEndpoint != _endpoint.value
            ) clearCache(this)
        }
        _enabled.value = enabled
        _provider.value = provider
        _apiKey.value = cleanKey
        _model.value = cleanModel
        _endpoint.value = if (provider == AiProvider.CUSTOM) cleanEndpoint else provider.endpoint
        _requestStatus.value = if (enabled && cleanKey.isNotBlank()) AiRequestStatus.IDLE else AiRequestStatus.DISABLED
        _requestMessage.value = ""
        _revision.value++
    }

    @Synchronized
    fun cached(signature: String, nowMs: Long = System.currentTimeMillis()): AiCachedResult? {
        if (!::prefs.isInitialized || !prefs.getBoolean(KEY_ENABLED, false)) return null
        if (prefs.getString(KEY_CACHE_SIGNATURE, null) != signature) return null
        val generatedAt = prefs.getLong(KEY_CACHE_TIME, 0L)
        val failed = prefs.getBoolean(KEY_CACHE_FAILURE, false)
        val ttl = if (failed) FAILURE_CACHE_TTL_MS else CACHE_TTL_MS
        if (generatedAt <= 0L || nowMs - generatedAt !in 0..ttl) return null
        val songs = decodeSongs(prefs.getString(KEY_CACHE_SONGS, null))
        if (failed) {
            val status = runCatching {
                AiRequestStatus.valueOf(prefs.getString(KEY_CACHE_STATUS, AiRequestStatus.PROVIDER_ERROR.name).orEmpty())
            }.getOrDefault(AiRequestStatus.PROVIDER_ERROR)
            updateStatus(status, prefs.getString(KEY_CACHE_MESSAGE, "AI provider request failed").orEmpty())
        }
        return AiCachedResult(songs, failed)
    }

    @Synchronized
    fun cache(signature: String, songs: List<Song>, nowMs: Long = System.currentTimeMillis()) {
        if (!::prefs.isInitialized) return
        val encoded = JSONArray().apply {
            songs.distinctBy { it.videoId }.take(24).forEach { song ->
                put(JSONObject().apply {
                    put("id", song.videoId)
                    put("title", song.title)
                    put("artist", song.artist)
                    put("thumbnail", song.thumbnailUrl ?: "")
                })
            }
        }.toString()
        prefs.edit {
            putString(KEY_CACHE_SIGNATURE, signature)
            putLong(KEY_CACHE_TIME, nowMs)
            putString(KEY_CACHE_SONGS, encoded)
            remove(KEY_CACHE_FAILURE)
            remove(KEY_CACHE_STATUS)
            remove(KEY_CACHE_MESSAGE)
        }
    }

    @Synchronized
    fun cacheFailure(signature: String, status: AiRequestStatus, message: String, nowMs: Long = System.currentTimeMillis()) {
        if (!::prefs.isInitialized) return
        prefs.edit {
            putString(KEY_CACHE_SIGNATURE, signature)
            putLong(KEY_CACHE_TIME, nowMs)
            putString(KEY_CACHE_SONGS, "[]")
            putBoolean(KEY_CACHE_FAILURE, true)
            putString(KEY_CACHE_STATUS, status.name)
            putString(KEY_CACHE_MESSAGE, message.take(240))
        }
    }

    @Synchronized
    fun invalidateCache() {
        if (!::prefs.isInitialized) return
        prefs.edit { clearCache(this) }
        _revision.value++
    }

    fun updateStatus(status: AiRequestStatus, message: String) {
        _requestStatus.value = status
        _requestMessage.value = message.take(240)
    }

    private fun loadSelectedProvider() {
        val selected = _provider.value
        _apiKey.value = prefs.getString(keyName(selected), "").orEmpty()
        _model.value = prefs.getString(modelName(selected), selected.defaultModel).orEmpty().ifBlank { selected.defaultModel }
        _endpoint.value = if (selected == AiProvider.CUSTOM) prefs.getString(KEY_CUSTOM_ENDPOINT, "").orEmpty() else selected.endpoint
    }

    private fun keyName(provider: AiProvider) = "api_key_${provider.id}"
    private fun modelName(provider: AiProvider) = "model_${provider.id}"

    private fun clearCache(editor: SharedPreferences.Editor) {
        editor.remove(KEY_CACHE_SIGNATURE)
        editor.remove(KEY_CACHE_TIME)
        editor.remove(KEY_CACHE_SONGS)
        editor.remove(KEY_CACHE_FAILURE)
        editor.remove(KEY_CACHE_STATUS)
        editor.remove(KEY_CACHE_MESSAGE)
    }

    private fun decodeSongs(raw: String?): List<Song> = runCatching {
        val array = JSONArray(raw ?: "[]")
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                val title = item.optString("title")
                if (id.isNotBlank() && title.isNotBlank()) {
                    add(Song(id, title, item.optString("artist"), item.optString("thumbnail").ifBlank { null }))
                }
            }
        }
    }.getOrDefault(emptyList())

    private const val KEY_CUSTOM_ENDPOINT = "custom_endpoint"
}
