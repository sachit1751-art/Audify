package com.music.audify.data

import com.music.audify.data.model.ArtistPage
import com.music.audify.data.model.ArtistRef
import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.LibraryPage
import com.music.audify.data.model.MoodGenre
import com.music.audify.data.model.MoodGenreSection
import com.music.audify.data.model.PlaybackSourceType
import com.music.audify.data.model.QueueTier
import com.music.audify.data.model.ShelfItem
import com.music.audify.data.model.ShelfLayout
import com.music.audify.data.model.Song
import com.music.audify.data.model.SubscriptionState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** Versioned, deliberately explicit codecs keep cached models independent of reflection. */
internal object CatalogCacheCodec {
    fun shelves(value: List<HomeShelf>) = buildJsonObject {
        put("items", buildJsonArray { value.forEach { add(encodeShelf(it)) } })
    }

    fun readShelves(value: JsonObject): List<HomeShelf> = value.array("items").mapNotNull(::decodeShelf)

    fun moods(value: List<MoodGenreSection>) = buildJsonObject {
        put("items", buildJsonArray {
            value.forEach { section -> add(buildJsonObject {
                put("title", section.title)
                put("items", buildJsonArray { section.items.forEach { mood -> add(buildJsonObject {
                    put("title", mood.title); put("browseId", mood.browseId); put("params", mood.params)
                    put("thumbnailUrl", mood.thumbnailUrl); put("stripeColor", mood.stripeColor)
                }) } })
            }) }
        })
    }

    fun readMoods(value: JsonObject): List<MoodGenreSection> = value.array("items").mapNotNull { element ->
        runCatching {
            val section = element.jsonObject
            MoodGenreSection(
                title = section.string("title") ?: return@runCatching null,
                items = section.array("items").mapNotNull { raw -> runCatching {
                    val item = raw.jsonObject
                    MoodGenre(
                        title = item.string("title") ?: return@runCatching null,
                        browseId = item.string("browseId") ?: return@runCatching null,
                        params = item.string("params"),
                        thumbnailUrl = item.string("thumbnailUrl"),
                        stripeColor = item.long("stripeColor"),
                    )
                }.getOrNull() },
            )
        }.getOrNull()
    }

    fun library(value: LibraryPage) = buildJsonObject {
        put("likedSongs", songs(value.likedSongs))
        put("librarySongs", songs(value.librarySongs))
        put("shelves", shelves(value.shelves))
    }

    fun readLibrary(value: JsonObject) = LibraryPage(
        likedSongs = readSongs(value.obj("likedSongs")),
        librarySongs = readSongs(value.obj("librarySongs")),
        shelves = readShelves(value.obj("shelves")),
        // Continuation tokens are deliberately never persisted.
        likedContinuation = null,
    )

    fun songList(value: List<Song>) = songs(value)
    fun readSongList(value: JsonObject): List<Song> = readSongs(value)

    fun artist(value: ArtistPage) = buildJsonObject {
        put("songs", songs(value.songs)); put("sections", shelves(value.sections))
        put("moreSongsBrowseId", value.moreSongsBrowseId); put("thumbnailUrl", value.thumbnailUrl)
        put("name", value.name); put("description", value.description)
        put("subscriberCountText", value.subscriberCountText); put("monthlyListenerCount", value.monthlyListenerCount)
        value.subscription?.let { put("subscription", buildJsonObject {
            put("channelId", it.channelId); put("subscribed", it.subscribed)
        }) }
    }

    fun readArtist(value: JsonObject): ArtistPage = ArtistPage(
        songs = readSongs(value.obj("songs")),
        moreSongsBrowseId = value.string("moreSongsBrowseId"),
        sections = readShelves(value.obj("sections")),
        thumbnailUrl = value.string("thumbnailUrl"), name = value.string("name"),
        description = value.string("description"),
        subscriberCountText = value.string("subscriberCountText"),
        monthlyListenerCount = value.string("monthlyListenerCount"),
        subscription = value.objOrNull("subscription")?.let {
            val channelId = it.string("channelId") ?: return@let null
            val subscribed = it.boolean("subscribed") ?: return@let null
            SubscriptionState(channelId, subscribed)
        },
    )

    fun strings(value: List<String>) = buildJsonObject {
        put("items", JsonArray(value.map(::JsonPrimitive)))
    }
    fun readStrings(value: JsonObject): List<String> = value.array("items").mapNotNull { it.jsonPrimitive.contentOrNull }

    private fun songs(value: List<Song>) = buildJsonObject {
        put("items", buildJsonArray { value.forEach { add(encodeSong(it)) } })
    }
    private fun readSongs(value: JsonObject): List<Song> = value.array("items").mapNotNull(::decodeSong)

    private fun encodeShelf(value: HomeShelf) = buildJsonObject {
        put("title", value.title); put("subtitle", value.subtitle); put("moreBrowseId", value.moreBrowseId)
        put("moreParams", value.moreParams); put("layout", value.layout.name)
        put("discoveryCategory", value.discoveryCategory)
        put("items", buildJsonArray { value.items.forEach { item -> add(buildJsonObject {
            put("title", item.title); put("subtitle", item.subtitle); put("thumbnailUrl", item.thumbnailUrl)
            put("videoId", item.videoId); put("browseId", item.browseId)
            put("isVideo", item.isVideo); put("isExplicit", item.isExplicit)
        }) } })
    }

    private fun decodeShelf(raw: JsonElement): HomeShelf? = runCatching {
        val value = raw.jsonObject
        HomeShelf(
            title = value.string("title") ?: return null,
            subtitle = value.string("subtitle").orEmpty(),
            moreBrowseId = value.string("moreBrowseId"), moreParams = value.string("moreParams"),
            layout = value.string("layout")?.let { runCatching { ShelfLayout.valueOf(it) }.getOrNull() } ?: ShelfLayout.CARDS,
            discoveryCategory = value.string("discoveryCategory"),
            items = value.array("items").mapNotNull { itemRaw -> runCatching {
                val item = itemRaw.jsonObject
                ShelfItem(
                    title = item.string("title") ?: return@runCatching null,
                    subtitle = item.string("subtitle").orEmpty(), thumbnailUrl = item.string("thumbnailUrl"),
                    videoId = item.string("videoId"), browseId = item.string("browseId"),
                    isVideo = item.boolean("isVideo") ?: false, isExplicit = item.boolean("isExplicit"),
                )
            }.getOrNull() },
        )
    }.getOrNull()

    private fun encodeSong(value: Song) = buildJsonObject {
        put("videoId", value.videoId); put("title", value.title); put("artist", value.artist)
        put("thumbnailUrl", value.thumbnailUrl); put("durationText", value.durationText)
        put("artistId", value.artistId); put("albumId", value.albumId); put("albumName", value.albumName)
        put("isVideo", value.isVideo); put("isVideoOrigin", value.isVideoOrigin); put("setVideoId", value.setVideoId)
        put("queueTier", value.queueTier.name); put("radioName", value.radioName)
        put("isExplicit", value.isExplicit); put("playbackSource", value.playbackSource)
        put("playbackSourceType", value.playbackSourceType?.name); put("playbackSourceId", value.playbackSourceId)
        put("feedbackToken", value.feedbackToken)
        put("artists", buildJsonArray { value.artists.forEach { artist -> add(buildJsonObject {
            put("name", artist.name); put("browseId", artist.browseId)
        }) } })
    }

    private fun decodeSong(raw: JsonElement): Song? = runCatching {
        val value = raw.jsonObject
        Song(
            videoId = value.string("videoId") ?: return null,
            title = value.string("title").orEmpty(), artist = value.string("artist").orEmpty(),
            thumbnailUrl = value.string("thumbnailUrl"), durationText = value.string("durationText"),
            artistId = value.string("artistId"), albumId = value.string("albumId"), albumName = value.string("albumName"),
            isVideo = value.boolean("isVideo") ?: false, isVideoOrigin = value.boolean("isVideoOrigin") ?: false,
            setVideoId = value.string("setVideoId"),
            queueTier = value.string("queueTier")?.let { runCatching { QueueTier.valueOf(it) }.getOrNull() } ?: QueueTier.CONTEXT,
            radioName = value.string("radioName"), isExplicit = value.boolean("isExplicit"),
            playbackSource = value.string("playbackSource"),
            playbackSourceType = value.string("playbackSourceType")?.let { runCatching { PlaybackSourceType.valueOf(it) }.getOrNull() },
            playbackSourceId = value.string("playbackSourceId"), feedbackToken = value.string("feedbackToken"),
            artists = value.array("artists").mapNotNull { artistRaw -> runCatching {
                val artist = artistRaw.jsonObject
                ArtistRef(artist.string("name") ?: return@runCatching null, artist.string("browseId"))
            }.getOrNull() },
        )
    }.getOrNull()

    private fun JsonObject.array(key: String): List<JsonElement> = (this[key] as? JsonArray)?.toList().orEmpty()
    private fun JsonObject.obj(key: String): JsonObject = (this[key] as? JsonObject) ?: JsonObject(emptyMap())
    private fun JsonObject.objOrNull(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.string(key: String): String? = this[key]?.let { if (it == JsonNull) null else it.jsonPrimitive.contentOrNull }
    private fun JsonObject.boolean(key: String): Boolean? = this[key]?.jsonPrimitive?.booleanOrNull
    private fun JsonObject.long(key: String): Long? = this[key]?.jsonPrimitive?.longOrNull
}
