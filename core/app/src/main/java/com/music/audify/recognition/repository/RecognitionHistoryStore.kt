// Original work: Audire contributors; see THIRD_PARTY_NOTICES.md.
// Adapted from Audire (https://github.com/alexmercerind/audire), GPL-3.0-only.
package com.music.audify.recognition.repository

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.music.audify.recognition.models.Music

data class RecognitionHistoryEntry(
    val id: String,
    val timestamp: Long,
    val music: Music,
)

/** A dedicated store; it never reads or writes Audify's playback history. */
class RecognitionHistoryStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun all(): List<RecognitionHistoryEntry> = runCatching {
        val json = preferences.getString(KEY_ENTRIES, null) ?: return emptyList()
        gson.fromJson<List<RecognitionHistoryEntry>>(json, ENTRIES_TYPE).orEmpty()
    }.getOrDefault(emptyList())

    fun clear() { preferences.edit { remove(KEY_ENTRIES) } }

    fun add(music: Music): List<RecognitionHistoryEntry> {
        val now = System.currentTimeMillis()
        val entry = RecognitionHistoryEntry(
            id = "${now}_${music.title.hashCode()}_${music.artists.hashCode()}",
            timestamp = now,
            music = music,
        )
        val updated = (listOf(entry) + all()).distinctBy { it.id }.take(MAX_ENTRIES)
        preferences.edit { putString(KEY_ENTRIES, gson.toJson(updated)) }
        return updated
    }

    companion object {
        private const val PREFERENCES = "audire_recognition_history"
        private const val KEY_ENTRIES = "entries"
        private const val MAX_ENTRIES = 100
        private val ENTRIES_TYPE = object : TypeToken<List<RecognitionHistoryEntry>>() {}.type
    }
}
