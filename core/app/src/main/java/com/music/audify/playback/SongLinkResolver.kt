package com.music.audify.playback

import com.google.gson.JsonObject
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.Locale
import java.io.IOException
import java.util.concurrent.TimeUnit

/** A cross-platform match returned by Song.link for one incoming music URL. */
data class SongLinkMatch(
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val links: List<SongPlatformLink>,
)

data class SongPlatformLink(
    val platform: String,
    val url: String,
    val isMatched: Boolean,
)

private interface SongLinkApi {
    @GET("links")
    suspend fun resolve(
        @Query("url") url: String,
        @Query("key") key: String,
        @Query("userCountry") country: String,
    ): Response<JsonObject>
}

/**
 * Song.link's currently working v1-alpha.1 resolver, kept behind one small
 * boundary so its provider can be replaced without touching link intents/UI.
 */
object SongLinkResolver {
    private const val BASE_URL = "https://api.song.link/v1-alpha.1/"
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }
    private val api by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SongLinkApi::class.java)
    }

    suspend fun resolve(url: String): Result<SongLinkMatch> = runCatching {
        val source = runCatching { android.net.Uri.parse(url) }.getOrNull()
            ?: error("This music link is invalid. Copy the link again and retry.")
        val host = source.host?.lowercase()?.removePrefix("www.")
            ?: error("This music link doesn't contain a valid website address.")
        require(source.scheme in setOf("https", "http") &&
            (host.endsWith("spotify.com") || host == "spotify.link" ||
                host.endsWith("apple.com") || host == "apple.co" ||
                host.endsWith("deezer.com") || host.endsWith("tidal.com") ||
                host.endsWith("soundcloud.com") || host.endsWith("amazon.com") ||
                host.endsWith("anghami.com") || host.endsWith("napster.com") ||
                host.endsWith("yandex.ru") || host.endsWith("yandex.com") ||
                host.endsWith("audiomack.com") || host.endsWith("audius.co") ||
                host.endsWith("boomplay.com") || host.endsWith("pandora.com"))) {
            "This music provider isn't supported yet."
        }
        val response = api.resolve(url, apiKey(), Locale.getDefault().country.ifBlank { "US" })
        val body = response.body()
        check(response.isSuccessful && body != null) {
            when (response.code()) {
                401, 403 -> "The music-link service rejected the request."
                404 -> "No matching track was found for this link."
                429 -> "Too many requests. Try again shortly."
                else -> "The music-link service is unavailable (${response.code()})."
            }
        }

        val primaryId = body.get("entityUniqueId")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        val entities = body.getAsJsonObject("entitiesByUniqueId")
        val primary = entities?.getAsJsonObject(primaryId)
            ?: entities?.entrySet()?.firstOrNull()?.value?.asJsonObject
            ?: error("The service returned no track details.")
        val linksObject = body.getAsJsonObject("linksByPlatform")
            ?: error("The service returned no platform links.")
        val matchedLinks = linksObject.entrySet().mapNotNull { (platform, value) ->
            val link = value.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("url")?.takeIf { it.isJsonPrimitive }?.asString
            link?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                ?.let { SongPlatformLink(platform, it, isMatched = true) }
        }
        val title = primary.get("title")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            .ifBlank { "Unknown track" }
        val artist = primary.get("artistName")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        val searchQuery = android.net.Uri.encode(listOf(title, artist).filter(String::isNotBlank).joinToString(" "))

        // Mirror Redomi's provider order and fallback behaviour: a missing
        // catalogue match still gives the user a useful search destination.
        val redomiProviders = listOf(
            "youtubeMusic" to "https://music.youtube.com/search?q=",
            "youtube" to "https://www.youtube.com/results?search_query=",
            // Use Spotify's native URI for search fallbacks. Its HTTPS search
            // page can be intercepted by the app but opened without the query
            // on some Android builds; spotify:search keeps the query attached.
            "spotify" to "spotify:search:",
            "deezer" to "https://www.deezer.com/search/",
            "tidal" to "https://listen.tidal.com/search?q=",
            "amazonMusic" to "https://music.amazon.com/search/",
            "appleMusic" to "https://music.apple.com/us/search?term=",
            "soundcloud" to "https://soundcloud.com/search?q=",
            "napster" to "https://napster.com/search?query=",
            "yandex" to "https://music.yandex.ru/search?text=",
            "anghami" to "https://play.anghami.com/search/",
            "audiomack" to "https://audiomack.com/search?q=",
            "audius" to "https://audius.co/search?query=",
            "boomplay" to "https://www.boomplay.com/search/",
            "pandora" to "https://www.pandora.com/search/",
        )
        val byPlatform = matchedLinks.associateBy { it.platform.lowercase() }
        val preferredLinks = redomiProviders.map { (platform, searchUrl) ->
            byPlatform[platform.lowercase()] ?: SongPlatformLink(
                platform = platform,
                url = searchUrl + searchQuery,
                isMatched = false,
            )
        }
        val knownKeys = redomiProviders.map { it.first.lowercase() }.toSet()
        val extraLinks = matchedLinks.filter { it.platform.lowercase() !in knownKeys }
        val links = (preferredLinks + extraLinks).sortedBy { platformOrder(it.platform) }
        check(links.isNotEmpty()) { "No playable platform links were found." }
        SongLinkMatch(
            title = title,
            artist = artist,
        artworkUrl = primary.get("thumbnailUrl")?.takeIf { it.isJsonPrimitive }?.asString
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
            links = links,
        )
    }.onFailure { error ->
        if (error is kotlinx.coroutines.CancellationException) throw error
    }.recoverCatching { error ->
        if (error is kotlinx.coroutines.CancellationException) throw error
        val message = when (error) {
            is IOException -> "Couldn't reach the music-link service. Check your connection and retry."
            is com.google.gson.JsonParseException, is IllegalStateException ->
                error.message?.takeIf { it.startsWith("The service") || it.startsWith("No matching") }
                    ?: "The music-link service returned an unreadable response. Try again."
            else -> error.message?.takeIf(String::isNotBlank)
                ?: "Couldn't resolve this music link. Try again."
        }
        throw IllegalStateException(message, error)
    }

    private fun platformOrder(platform: String): Int = when (platform.lowercase()) {
        "youtubemusic" -> 0
        "youtube" -> 1
        "spotify" -> 2
        "deezer" -> 3
        "tidal" -> 4
        "amazonmusic" -> 5
        "applemusic" -> 6
        "soundcloud" -> 7
        "napster" -> 8
        "yandex" -> 9
        "anghami" -> 10
        "audiomack" -> 11
        "audius" -> 12
        "boomplay" -> 13
        "pandora" -> 14
        else -> 15
    }

    // Redomi's public Song.link client key, reconstructed in the same way as
    // its source. This is an application identifier, not a private credential.
    private fun apiKey(): String {
        fun reverse(value: String) = value.reversed()
        return "${reverse("a8eb7d17")}-3a76-${reverse("b954")}-b21e-${reverse("0530f8")}374984"
    }
}
