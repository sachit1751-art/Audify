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

/** Explicit opt-in AI configuration and its short-lived recommendation cache. */
object AiPlaylistSettings {
    private const val PREFS = "audify_ai_playlist_secure"
    private const val PLAIN_PREFS = "audify_ai_playlist_plain"
    private const val KEY_ENABLED = "recommendations_enabled"
    private const val KEY_API_KEY = "openrouter_api_key"
    private const val KEY_MODEL = "openrouter_model"
    private const val KEY_CACHE_SIGNATURE = "recommendation_signature"
    private const val KEY_CACHE_TIME = "recommendation_time"
    private const val KEY_CACHE_SONGS = "recommendation_songs"
    private const val KEY_CACHE_FAILURE = "recommendation_failure"
    const val DEFAULT_MODEL = "openai/gpt-4o-mini"
    const val CACHE_TTL_MS = 24L * 60L * 60L * 1_000L
    const val FAILURE_CACHE_TTL_MS = 15L * 60L * 1_000L

    private lateinit var prefs: SharedPreferences
    private val _enabled = MutableStateFlow(false)
    val enabled = _enabled.asStateFlow()
    private val _apiKey = MutableStateFlow("")
    val apiKey = _apiKey.asStateFlow()
    private val _model = MutableStateFlow(DEFAULT_MODEL)
    val model = _model.asStateFlow()
    private val _revision = MutableStateFlow(0L)
    val revision = _revision.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        prefs = EncryptedPrefs.open(context.applicationContext, PREFS, PLAIN_PREFS)
        _enabled.value = prefs.getBoolean(KEY_ENABLED, false)
        _apiKey.value = prefs.getString(KEY_API_KEY, "").orEmpty()
        _model.value = prefs.getString(KEY_MODEL, DEFAULT_MODEL).orEmpty().ifBlank { DEFAULT_MODEL }
    }

    @Synchronized
    fun save(enabled: Boolean, apiKey: String, model: String) {
        check(::prefs.isInitialized) { "AI playlist settings are not initialized" }
        val cleanModel = model.trim().ifBlank { DEFAULT_MODEL }.take(120)
        val cleanKey = apiKey.trim().take(512)
        val credentialsChanged = cleanKey != _apiKey.value || cleanModel != _model.value
        prefs.edit {
            putBoolean(KEY_ENABLED, enabled)
            putString(KEY_API_KEY, cleanKey)
            putString(KEY_MODEL, cleanModel)
            if (!enabled || cleanKey.isBlank() || credentialsChanged) {
                remove(KEY_CACHE_SIGNATURE)
                remove(KEY_CACHE_TIME)
                remove(KEY_CACHE_SONGS)
                remove(KEY_CACHE_FAILURE)
            }
        }
        _enabled.value = enabled
        _apiKey.value = cleanKey
        _model.value = cleanModel
        _revision.value++
    }

    @Synchronized
    fun cached(signature: String, nowMs: Long = System.currentTimeMillis()): List<Song>? {
        if (!::prefs.isInitialized || !prefs.getBoolean(KEY_ENABLED, false)) return null
        if (prefs.getString(KEY_CACHE_SIGNATURE, null) != signature) return null
        val generatedAt = prefs.getLong(KEY_CACHE_TIME, 0L)
        val isFailure = prefs.getBoolean(KEY_CACHE_FAILURE, false)
        val ttl = if (isFailure) FAILURE_CACHE_TTL_MS else CACHE_TTL_MS
        if (generatedAt <= 0L || nowMs - generatedAt !in 0..ttl) return null
        return decodeSongs(prefs.getString(KEY_CACHE_SONGS, null))
    }

    @Synchronized
    fun cache(signature: String, songs: List<Song>, nowMs: Long = System.currentTimeMillis()) {
        if (!::prefs.isInitialized) return
        val encoded = JSONArray().apply {
            songs.distinctBy { it.videoId }.take(40).forEach { song ->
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
        }
    }

    @Synchronized
    fun cacheFailure(signature: String, nowMs: Long = System.currentTimeMillis()) {
        if (!::prefs.isInitialized) return
        prefs.edit {
            putString(KEY_CACHE_SIGNATURE, signature)
            putLong(KEY_CACHE_TIME, nowMs)
            putString(KEY_CACHE_SONGS, "[]")
            putBoolean(KEY_CACHE_FAILURE, true)
        }
    }

    @Synchronized
    fun invalidateCache() {
        if (!::prefs.isInitialized) return
        prefs.edit {
            remove(KEY_CACHE_SIGNATURE)
            remove(KEY_CACHE_TIME)
            remove(KEY_CACHE_SONGS)
            remove(KEY_CACHE_FAILURE)
        }
        _revision.value++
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
}
