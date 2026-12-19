package com.music.audify.playback

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local log of tracks resolved from links opened/shared into Audify. */
object SharedWithMeStore {
    data class Entry(val title: String, val artist: String, val sourceUrl: String, val openedAt: Long)

    private const val PREFS = "shared_with_me"
    private const val KEY_ENTRIES = "entries"

    @Synchronized
    fun add(context: Context, title: String, artist: String, sourceUrl: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = read(prefs.getString(KEY_ENTRIES, "[]"))
        val entry = Entry(title, artist, sourceUrl, System.currentTimeMillis())
        val updated = (listOf(entry) + old.filterNot { it.sourceUrl == sourceUrl }).take(100)
        val array = JSONArray()
        updated.forEach { item ->
            array.put(JSONObject().put("title", item.title).put("artist", item.artist)
                .put("url", item.sourceUrl).put("openedAt", item.openedAt))
        }
        prefs.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    fun getAll(context: Context): List<Entry> = read(
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, "[]"),
    )

    private fun read(raw: String?): List<Entry> = runCatching {
        val array = JSONArray(raw ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            Entry(item.optString("title"), item.optString("artist"), item.optString("url"), item.optLong("openedAt"))
        }
    }.getOrDefault(emptyList())
}
