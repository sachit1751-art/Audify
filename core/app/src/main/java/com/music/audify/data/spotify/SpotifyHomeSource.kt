package com.music.audify.data.spotify

import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.HomeHeader
import com.music.audify.data.model.HomeChip
import com.music.audify.data.model.ShelfItem
import com.music.audify.data.canvas.SpotifyToken
import com.music.audify.data.DebugLog as Log
import com.music.audify.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.util.concurrent.ConcurrentHashMap
import java.security.MessageDigest

/** Spotify's own Home catalogue, rendered through Audify's existing shelf UI. */
internal object SpotifyHomeSource {
    private const val SECTION_ITEMS_LIMIT = 30
    private const val SHORTCUT_LIMIT = 12
    private const val LIBRARY_ROWS = 10
    private const val TRACKS_PER_ROW = 12
    private const val MATCH_CONCURRENCY = 4
    private val matches = ConcurrentHashMap<String, com.music.audify.data.model.Song>()
    private val matchLocks = ConcurrentHashMap<String, Mutex>()
    @Volatile private var cachedFacet: String? = null
    @Volatile private var cachedIdentity: String? = null
    @Volatile private var cachedResult: Result? = null

    /**
     * Reads Spotify's Home feed for either a signed-in listener or a visitor.
     *
     * The feed is intentionally collections-first. Spotify supplies playlist,
     * album, artist and category cards, not YouTube video ids. Those cards open
     * Spotify catalogue pages; track rows on those pages are matched against
     * YouTube Music before playback. Unsupported card types are omitted rather
     * than made into dead links.
     */
    data class Result(val header: HomeHeader, val shelves: List<HomeShelf>)

    /** Last successful feed, kept so returning to Home does not flash blank. */
    fun cached(facet: String = ""): Result? {
        val identity = spotifyHomeCacheIdentity(AppSettings.spotifySpdcToken.value)
        return cachedResult?.takeIf { cachedFacet == facet && cachedIdentity == identity }
    }

    suspend fun load(facet: String = ""): Result = withContext(Dispatchers.IO) {
        // A Home response belongs to the Spotify session that requested it.
        // Capture the identity once so a login/logout during the request cannot
        // label one account's response as another account's cached feed.
        val sessionToken = AppSettings.spotifySpdcToken.value
        val identity = spotifyHomeCacheIdentity(sessionToken)

        // Use the persisted/bundled operation hashes immediately. Fetching the
        // web player's bundles can mean downloading several megabytes of JS;
        // it must not delay the Home GraphQL request. Refresh in parallel so
        // the updated hashes are ready for the next Spotify operation.
        SpotifyOps.refreshInBackground()

        val signedIn = sessionToken.isNotBlank()
        val diagnostics = java.util.concurrent.CopyOnWriteArrayList<String>()
        run {
            val personalized = runCatching {
                val variables = buildJsonObject {
                    put("timeZone", java.util.TimeZone.getDefault().id)
                    put("sp_t", SpotifyToken.spToken().orEmpty())
                    put("facet", facet)
                    put("sectionItemsLimit", SECTION_ITEMS_LIMIT)
                    put("homeEndUserIntegration", "INTEGRATION_WEB_PLAYER")
                    put("includeEpisodeContentRatingsV2", true)
                    put("includeHomeChapterVideoCards", false)
                }
                SpotifyHomeFeedParser.parse(SpotifyGraphQL.query("home", variables))
            }
            personalized.onFailure {
                val reason = "Spotify Home request failed: ${it.message}"
                diagnostics += reason
                Log.w("SpotifyHome", reason, it)
            }
            personalized.getOrNull()?.let { feed ->
                val header = HomeHeader(
                    greeting = feed.greeting.takeIf { it.isNotBlank() },
                    shortcuts = toHomeItems(feed.shortcuts.take(SHORTCUT_LIMIT)),
                    chips = feed.chips.map { it.toHomeChip() },
                    chip = facet,
                )
                // Spotify's "Made for you" feed is editorially composed as
                // one recommendation per vertical shelf. Some web-player
                // responses batch several cards into the same section; split
                // those back into individual rows to preserve the native Home
                // rhythm. Other sections (artists, albums, stations, etc.)
                // remain horizontal multi-card shelves.
                val shelves = mutableListOf<HomeShelf>()
                feed.shelves.forEach { section -> shelves += toHomeShelves(section) }
                if (signedIn) {
                    val accountShelf = runCatching { accountPlaylistShelf(shelves) }
                        .onFailure {
                            diagnostics += "Spotify account playlists could not be added: ${it.message}"
                            Log.w("SpotifyHome", diagnostics.last(), it)
                        }
                        .getOrNull()
                    accountShelf?.let(shelves::add)
                }
                if (shelves.isNotEmpty() || header.shortcuts.isNotEmpty()) {
                    return@withContext Result(header, shelves).also { remember(facet, identity, it) }
                }
            }
        }

        // Do not let an anonymous browse response masquerade as a signed-in
        // listener's recommendations. Their own library is the only fallback
        // before reporting the personalised request failure.
        if (signedIn) {
            val library = runCatching { libraryRows(diagnostics) }.getOrElse {
            diagnostics += "Spotify library fallback failed: ${it.message}"
            Log.w("SpotifyHome", diagnostics.last(), it)
            emptyList()
            }
            if (library.isNotEmpty()) {
                return@withContext Result(HomeHeader(), library).also { remember(facet, identity, it) }
            }
            throw IllegalStateException(
                (diagnostics + "Spotify could not load this account's personalised Home or library. Reconnect Spotify and retry.")
                    .distinct().joinToString("\n"),
            )
        }

        // Anonymous visitors get the public catalogue, never a fabricated
        // signed-in feed.
        val publicShelves = publicShelves(diagnostics)
        if (publicShelves.isNotEmpty()) {
            return@withContext Result(HomeHeader(), publicShelves).also { remember(facet, identity, it) }
        }
        throw IllegalStateException(
            (diagnostics + "Spotify's public catalogue could not be loaded. Check your connection and retry.")
                .distinct().joinToString("\n"),
        )
    }

    private fun remember(facet: String, identity: String, result: Result) {
        cachedFacet = facet
        cachedIdentity = identity
        cachedResult = result
    }

    /** A full-width shelf of the listener's own saved and created playlists. */
    private suspend fun accountPlaylistShelf(existing: List<HomeShelf>): HomeShelf? {
        val alreadyShown = existing.asSequence()
            .flatMap { it.items.asSequence() }
            .mapNotNull { it.browseId?.removePrefix(SPOTIFY_PAGE_PREFIX)?.takeIf { id -> id != it.browseId } }
            .toSet()
        // Existing Home sections may already contain some of the first rows.
        // Read a bounded extra window so filtering duplicates still leaves a
        // full shelf in the common case, without paging the entire library.
        val playlistLimit = (30 + alreadyShown.size).coerceAtMost(100)
        val playlists = SpotifyLibrary.playlists(limit = playlistLimit)
            .filterNot { it.id in alreadyShown }
            .take(30)
        val items = playlists.map { playlist ->
            ShelfItem(
                title = playlist.name,
                subtitle = playlist.owner.orEmpty(),
                thumbnailUrl = playlist.imageUrl,
                videoId = null,
                browseId = SPOTIFY_PAGE_PREFIX + playlist.id,
            )
        }
        return items.takeIf { it.isNotEmpty() }?.let { HomeShelf("Your Spotify playlists", it) }
    }

    private suspend fun libraryRows(diagnostics: MutableList<String>): List<HomeShelf> = coroutineScope {
        val playlists = runCatching { SpotifyLibrary.playlists(limit = LIBRARY_ROWS) }.getOrElse { error ->
            throw IllegalStateException("Spotify's library could not be read: ${error.message}", error)
        }
        // One shared gate across all shelves. More account playlists should
        // increase the choices on Home, not multiply simultaneous match calls.
        val gate = Semaphore(MATCH_CONCURRENCY)
        playlists.map { playlist ->
            async {
                val tracks = runCatching { SpotifyLibrary.preview(playlist.id, TRACKS_PER_ROW) }
                    .getOrElse {
                        diagnostics += "Couldn't read the first tracks from '${playlist.name}': ${it.message}"
                        Log.w("SpotifyHome", diagnostics.last(), it)
                        emptyList()
                    }
                val items = tracks.distinctBy { it.id }.map { track ->
                    async(Dispatchers.IO) {
                        val song = gate.withPermit { matchTrackCached(track) { error ->
                            diagnostics += "YouTube Music matching failed for '${track.title}': ${error.message}"
                        } }
                        song?.let {
                            ShelfItem(
                                title = it.title.ifBlank { track.title },
                                subtitle = it.artist.ifBlank { track.artist },
                                thumbnailUrl = it.thumbnailUrl ?: track.imageUrl,
                                videoId = it.videoId,
                                browseId = null,
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
                if (items.isEmpty()) null else HomeShelf(playlist.name, items)
            }
        }.awaitAll().filterNotNull()
    }

    /** One shared positive match cache for Home and all Spotify detail pages. */
    internal suspend fun matchTrackCached(
        track: SpotifyTrack,
        onFailure: ((Throwable) -> Unit)? = null,
    ): com.music.audify.data.model.Song? = matchTrackCachedResult(track, onFailure).getOrNull()

    /** Keeps a temporary search failure distinct from a genuine no-match result. */
    internal suspend fun matchTrackCachedResult(
        track: SpotifyTrack,
        onFailure: ((Throwable) -> Unit)? = null,
    ): kotlin.Result<com.music.audify.data.model.Song?> {
        matches[track.id]?.let { return kotlin.Result.success(it) }
        return matchLocks.getOrPut(track.id) { Mutex() }.withLock {
            matches[track.id]?.let { return@withLock kotlin.Result.success(it) }
            val matchResult = try {
                kotlin.Result.success(SpotifyImporter.matchTrack(track))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                kotlin.Result.failure(failure)
            }
            matchResult
                .onFailure {
                    Log.w("SpotifyHome", "YouTube Music matching failed for '${track.title}': ${it.message}", it)
                    onFailure?.invoke(it)
                }
            val match = matchResult.getOrNull()
            if (matchResult.isFailure) return@withLock kotlin.Result.failure(matchResult.exceptionOrNull()!!)
            match ?: return@withLock kotlin.Result.success(null)
            // Spotify's album artwork is the catalogue's canonical cover and
            // is normally larger than the thumbnail returned by a search hit.
            val resolved = match.copy(thumbnailUrl = track.imageUrl ?: match.thumbnailUrl)
            matches[track.id] = resolved
            kotlin.Result.success(resolved)
        }
    }

    private suspend fun publicShelves(diagnostics: MutableList<String>): List<HomeShelf> = withContext(Dispatchers.IO) {
        coroutineScope {
            val browse = async {
                runCatching {
                    val variables = buildJsonObject {
                        // Keep the signed-out browse catalogue substantial too;
                        // Spotify's public Home must not collapse to a tiny demo
                        // page just because there is no connected account.
                        putJsonObject("pagePagination") { put("offset", 0); put("limit", 30) }
                        putJsonObject("sectionPagination") { put("offset", 0); put("limit", 200) }
                        put("browseEndUserIntegration", "INTEGRATION_WEB_PLAYER")
                    }
                    SpotifyBrowseCards.parse(SpotifyGraphQL.query("browseAll", variables))
                        .mapNotNull(::toShelfItem)
                }.getOrElse {
                    diagnostics += "Spotify genre and mood catalogue failed: ${it.message}"
                    Log.w("SpotifyHome", diagnostics.last(), it)
                    emptyList()
                }
            }
            val fresh = async {
                runCatching {
                    val variables = buildJsonObject {
                        put("offset", 0)
                        put("limit", 30)
                        put("onlyUnPlayedItems", false)
                    }
                    SpotifyBrowseCards.parseWhatsNew(SpotifyGraphQL.query("queryWhatsNewFeed", variables))
                        .mapNotNull(::toShelfItem)
                }.getOrElse {
                    diagnostics += "Spotify new releases failed: ${it.message}"
                    Log.w("SpotifyHome", diagnostics.last(), it)
                    emptyList()
                }
            }
            buildList {
                browse.await().takeIf { it.isNotEmpty() }?.let {
                    add(HomeShelf(title = "Browse genres & moods", items = it))
                }
                fresh.await().takeIf { it.isNotEmpty() }?.let {
                    add(HomeShelf(title = "New releases", items = it))
                }
            }
        }
    }

    private fun SpotifyChip.toHomeChip(): HomeChip = HomeChip(
        id = id,
        label = label,
        subChips = subChips.map { it.toHomeChip() },
    )

    private suspend fun toHomeShelves(section: SpotifyHomeSection): List<HomeShelf> {
        val cards = toHomeItems(section.cards)
        if (cards.isEmpty()) return emptyList()
        val title = section.title.ifBlank { "Spotify picks" }
        if (title.equals("Made for you", ignoreCase = true)) {
            return cards.map { item ->
                HomeShelf(title = title, subtitle = section.subtitle, items = listOf(item))
            }
        }
        return listOf(HomeShelf(title = title, subtitle = section.subtitle, items = cards))
    }

    /** Resolve track cards before drawing them, so Spotify Quick Picks is a real playable shelf. */
    private suspend fun toHomeItems(cards: List<SpotifyCard>): List<ShelfItem> = coroutineScope {
        val gate = Semaphore(MATCH_CONCURRENCY)
        cards.map { card ->
            async(Dispatchers.IO) {
                if (card.kind != SpotifyCard.Kind.TRACK) return@async toShelfItem(card)
                val track = SpotifyTrack(
                    id = card.id,
                    title = card.title,
                    artist = card.subtitle,
                    album = null,
                    durationMs = 0,
                    imageUrl = card.imageUrl,
                )
                gate.withPermit { matchTrackCached(track) }?.let { song ->
                    ShelfItem(
                        title = song.title.ifBlank { card.title },
                        subtitle = song.artist.ifBlank { card.subtitle },
                        thumbnailUrl = card.imageUrl ?: song.thumbnailUrl,
                        videoId = song.videoId,
                        browseId = null,
                    )
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun toShelfItem(card: SpotifyCard): ShelfItem? {
        val browseId = when (card.kind) {
            SpotifyCard.Kind.PLAYLIST -> SPOTIFY_PAGE_PREFIX +
                if (card.id == "tracks") SpotifyLibrary.LIKED_ID else card.id
            SpotifyCard.Kind.ALBUM -> SPOTIFY_ALBUM_PREFIX + card.id
            SpotifyCard.Kind.ARTIST -> SPOTIFY_ARTIST_PREFIX + card.id
            SpotifyCard.Kind.CATEGORY -> SPOTIFY_CATEGORY_PREFIX + card.id
            else -> return null
        }
        return ShelfItem(
            title = card.title,
            subtitle = card.subtitle,
            thumbnailUrl = card.imageUrl,
            videoId = null,
            browseId = browseId,
        )
    }
}

/** Spotify collection cards use their own route prefixes, not YouTube browse ids. */
internal fun SpotifyCard.item(): ShelfItem? {
    if (title.isBlank()) return null
    val browseId = when (kind) {
        SpotifyCard.Kind.PLAYLIST -> SPOTIFY_PAGE_PREFIX + id
        SpotifyCard.Kind.ALBUM -> SPOTIFY_ALBUM_PREFIX + id
        SpotifyCard.Kind.ARTIST -> SPOTIFY_ARTIST_PREFIX + id
        SpotifyCard.Kind.CATEGORY -> SPOTIFY_CATEGORY_PREFIX + id
        else -> null
    } ?: return null
    return ShelfItem(title, subtitle, imageUrl, videoId = null, browseId = browseId)
}

/** A non-reversible in-memory key; never retain the Spotify session cookie itself. */
internal fun spotifyHomeCacheIdentity(sessionToken: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(sessionToken.toByteArray(Charsets.UTF_8))
        .joinToString(separator = "") { byte -> "%02x".format(byte) }
