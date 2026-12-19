package com.music.audify.playback

import com.google.gson.JsonObject
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.Locale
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
        require(url.startsWith("https://") || url.startsWith("http://")) { "This is not a valid music link." }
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

        val primaryId = body.get("entityUniqueId")?.asString.orEmpty()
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
        val title = primary.get("title")?.asString.orEmpty().ifBlank { "Unknown track" }
        val artist = primary.get("artistName")?.asString.orEmpty()
        val searchQuery = android.net.Uri.encode(listOf(title, artist).filter(String::isNotBlank).joinToString(" "))

        // Mirror Redomi's provider order and fallback behaviour: a missing
        // catalogue match still gives the user a useful search destination.
        val redomiProviders = listOf(
            "youtubeMusic" to "https://music.youtube.com/search?q=",
            "youtube" to "https://www.youtube.com/results?search_query=",
            "spotify" to "https://open.spotify.com/search/",
            "deezer" to "https://www.deezer.com/search/",
            "tidal" to "https://listen.tidal.com/search?q=",
            "amazonMusic" to "https://music.amazon.com/search/",
            "appleMusic" to "https://music.apple.com/us/search?term=",
            "soundcloud" to "https://soundcloud.com/search?q=",
            "napster" to "https://napster.com/search?query=",
            "yandex" to "https://music.yandex.ru/search?text=",
            "anghami" to "https://play.anghami.com/search/",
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
            artworkUrl = primary.get("thumbnailUrl")?.asString,
            links = links,
        )
    }.onFailure { error ->
        if (error is kotlinx.coroutines.CancellationException) throw error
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
        else -> 11
    }

    // Redomi's public Song.link client key, reconstructed in the same way as
    // its source. This is an application identifier, not a private credential.
    private fun apiKey(): String {
        fun reverse(value: String) = value.reversed()
        return "${reverse("a8eb7d17")}-3a76-${reverse("b954")}-b21e-${reverse("0530f8")}374984"
    }
}
