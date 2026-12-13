// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.playlist

import android.content.Context
import com.music.audify.data.LocalMediaRepository
import com.music.audify.data.model.Song
import com.music.audify.data.stats.ListeningStats
import com.music.audify.data.stats.LocalLibraryStore
import com.music.audify.data.spotify.LocalPlaylistStore
import com.music.audify.data.YtMusicRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** The local-store identity of a Smart Playlist's generated snapshots. */
const val SMART_PLAYLIST_LOCAL_PREFIX = "local:playlist:smart_"

/**
 * Builds a fresh result from the current library and listening aggregates.
 *
 * Rules are the durable data; generated tracks are deliberately not persisted.
 * This keeps a smart playlist current when the library or listening history
 * changes and prevents its generated queue from becoming a second source of
 * truth. The caller supplies the current browsable library snapshot; liked,
 * recent-history and listening signals are joined here.
 */
object SmartPlaylistRepository {
    internal val radioCacheMutex = Mutex()
    internal var radioCacheKey: String = ""
    internal var radioCacheAtMs: Long = 0L
    internal var radioCacheSongs: List<Song> = emptyList()
    internal const val RADIO_CACHE_TTL_MS = 6 * 60 * 60 * 1_000L

    /**
     * Every track the rules may draw from: device music, downloads, saved
     * favourites, listening history and the listening aggregates.
     *
     * Read in one place so the Home shelf, the Smart Playlists screen and the
     * detail page always judge the same library.
     */
    suspend fun loadCandidates(context: Context): List<Song> {
        val local = runCatching { LocalMediaRepository.getLocalMusic(context) }.getOrDefault(emptyList())
        val downloaded = runCatching { LocalMediaRepository.getDownloadedSongs(context) }.getOrDefault(emptyList())
        val listened = runCatching { ListeningStats.trackSnapshot().map { it.song } }.getOrDefault(emptyList())
        return (local + downloaded + LocalLibraryStore.history.value + LocalLibraryStore.favorites.value + listened)
            .filter { it.videoId.isNotBlank() }
            .distinctBy { it.videoId }
    }

    /** The local-store id of one definition's generated snapshot. */
    fun snapshotPlaylistId(definition: SmartPlaylistDefinition): String = "smart_${definition.id}"

    /**
     * Re-evaluate one saved definition and publish it as its local-store
     * snapshot, so opening its page from Home never shows a stale or missing
     * track list.
     */
    suspend fun refreshSnapshot(context: Context, definition: SmartPlaylistDefinition): List<Song> =
        refreshSnapshot(definition, loadCandidates(context)) { songs ->
            LocalPlaylistStore.saveOrReplacePlaylist(
                snapshotPlaylistId(definition),
                definition.title,
                songs,
            )
        }

    /**
     * Re-evaluate [definition] from [candidates] and hand the fresh tracks to
     * [publish]. Split from the context overload so the same evaluation can run
     * against a library the caller already loaded.
     */
    suspend fun refreshSnapshot(
        definition: SmartPlaylistDefinition,
        candidates: List<Song>,
        publish: suspend (List<Song>) -> Unit,
    ): List<Song> {
        val songs = evaluate(definition, candidates)
        publish(songs)
        return songs
    }

    /**
     * The songs one Smart Playlist page opens with.
     *
     * Rules, not a saved list, are what the page means, so [refresh] runs first
     * and the snapshot is read after it. Home may have synced that snapshot
     * before the library was readable, or before the rules changed; the opened
     * page must never show that stale copy. Null when [definitionId] names no
     * saved definition, so the caller can fall back to its own lookup.
     */
    suspend fun openPageSongs(
        definitionId: String,
        definitions: List<SmartPlaylistDefinition>,
        readSnapshot: (String) -> List<Song>?,
        refresh: suspend (SmartPlaylistDefinition) -> Unit,
    ): List<Song>? {
        val definition = definitions.firstOrNull { it.id == definitionId } ?: return null
        refresh(definition)
        return readSnapshot(snapshotPlaylistId(definition))
    }

    /** Re-evaluate one saved definition when its page is opened or previewed. */
    suspend fun evaluate(
        definition: SmartPlaylistDefinition,
        library: List<Song>,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1_000L,
    ): List<Song> {
        val snapshots = ListeningStats.trackSnapshot()
        return evaluateWithSnapshot(definition, library, snapshots, nowEpochSeconds)
    }

    /** Re-evaluate every saved definition from one consistent listening snapshot. */
    suspend fun evaluateAll(
        library: List<Song>,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1_000L,
    ): Map<String, List<Song>> {
        val definitions = SmartPlaylistStore.definitions.value
        if (definitions.isEmpty()) return emptyMap()
        val snapshots = ListeningStats.trackSnapshot()
        return definitions.associate { definition ->
            definition.id to evaluateWithSnapshot(definition, library, snapshots, nowEpochSeconds)
        }
    }

    /**
     * Suggest tracks related to a playlist using one listening snapshot per batch.
     * Unrelated tracks are never presented as recommendations.
     */
    suspend fun recommend(
        definition: SmartPlaylistDefinition,
        currentSongs: List<Song>,
        library: List<Song>,
        limit: Int = 12,
    ): List<Song> {
        val listening = ListeningStats.trackSnapshot().associate { snapshot ->
            snapshot.videoId to SmartPlaylistListening(
                plays = snapshot.plays,
                listenedMs = snapshot.listenedMs,
                lastPlayedAtEpochMs = snapshot.lastPlayedAtEpochMs,
            )
        }
        return rankSmartPlaylistRecommendations(
            currentSongs = currentSongs,
            definitionArtists = definition.artists,
            library = library,
            listening = listening,
            excludedSongIds = definition.includedSongIds.toSet(),
            limit = limit,
        )
    }

    /** Build recommendations for every playlist from a single stats snapshot. */
    suspend fun recommendAll(
        definitions: List<SmartPlaylistDefinition>,
        currentSongsByPlaylist: Map<String, List<Song>>,
        library: List<Song>,
        limit: Int = 12,
    ): Map<String, List<Song>> {
        if (definitions.isEmpty() || library.isEmpty() || limit <= 0) return emptyMap()
        val listening = ListeningStats.trackSnapshot().associate { snapshot ->
            snapshot.videoId to SmartPlaylistListening(
                plays = snapshot.plays,
                listenedMs = snapshot.listenedMs,
                lastPlayedAtEpochMs = snapshot.lastPlayedAtEpochMs,
            )
        }
        return definitions.associate { definition ->
            definition.id to rankSmartPlaylistRecommendations(
                currentSongs = currentSongsByPlaylist[definition.id].orEmpty(),
                definitionArtists = definition.artists,
                library = library,
                listening = listening,
                excludedSongIds = definition.includedSongIds.toSet(),
                limit = limit,
            )
        }
    }

    private suspend fun evaluateWithSnapshot(
        definition: SmartPlaylistDefinition,
        library: List<Song>,
        snapshots: List<com.music.audify.data.stats.ListeningTrackSnapshot>,
        nowEpochSeconds: Long,
    ): List<Song> {
        val likedIds = LocalLibraryStore.favorites.value.mapTo(mutableSetOf()) { it.videoId }
        val recentHistoryIds = LocalLibraryStore.history.value.mapTo(mutableSetOf()) { it.videoId }
        // Listening aggregates retain enough metadata to surface streamed
        // tracks even when they are not part of a device-local folder.
        val candidates = mergeSmartPlaylistCandidates(
            library = library,
            history = LocalLibraryStore.history.value,
            favorites = LocalLibraryStore.favorites.value,
            listeningTracks = snapshots.map { it.song },
        )
        val listening = snapshots.associate { snapshot ->
            snapshot.videoId to SmartPlaylistListening(
                plays = snapshot.plays,
                listenedMs = snapshot.listenedMs,
                lastPlayedAtEpochMs = snapshot.lastPlayedAtEpochMs,
            )
        }
        if (definition.personalized) {
            if (definition.paused) return emptyList()
            val topListened = snapshots
                .sortedByDescending { personalizedTasteScore(it, likedIds, nowEpochSeconds * 1_000L) }
                .take(3)
                .map { it.song }
            val seeds = (topListened + LocalLibraryStore.favorites.value.take(4))
                .distinctBy { it.videoId }
                .take(4)
            val radio = personalizedRadio(seeds)
            val aiRecommendations = AiPlaylistRecommender.recommend(seeds, snapshots)
            val generated = rankPersonalizedPlaylist(
                candidates = mergeSmartPlaylistCandidates(candidates, emptyList(), emptyList(), radio + aiRecommendations),
                seeds = seeds,
                listening = listening,
                likedIds = likedIds,
                radioRecommendations = radio,
                aiRecommendations = aiRecommendations,
                maxTracks = definition.maxTracks,
            )
            return mergeSmartPlaylistAdditions(
                generated = generated,
                library = candidates + radio + aiRecommendations,
                includedSongIds = definition.includedSongIds,
                maxTracks = definition.maxTracks,
            )
        }
        val generated = SmartPlaylistEngine.evaluate(
            definition = definition,
            library = candidates,
            likedVideoIds = likedIds,
            recentHistoryVideoIds = recentHistoryIds,
            nowEpochSeconds = nowEpochSeconds,
            listening = listening,
        )
        if (definition.paused) return emptyList()
        return mergeSmartPlaylistAdditions(
            generated = generated,
            library = candidates,
            includedSongIds = definition.includedSongIds,
            maxTracks = definition.maxTracks,
        )
    }
}

/** Fetch only a few taste anchors; cache the radio batch to avoid repeated network work on recomposition. */
private suspend fun personalizedRadio(seeds: List<Song>): List<Song> {
    if (seeds.isEmpty()) return emptyList()
    return SmartPlaylistRepository.radioCacheMutex.withLock {
        val now = System.currentTimeMillis()
        val cacheKey = seeds.take(3).joinToString("|") { it.videoId }
        if (SmartPlaylistRepository.radioCacheKey == cacheKey &&
            now - SmartPlaylistRepository.radioCacheAtMs < SmartPlaylistRepository.RADIO_CACHE_TTL_MS
        ) return@withLock SmartPlaylistRepository.radioCacheSongs
        val batches = coroutineScope {
            seeds.take(3).map { seed ->
                async {
                    withTimeoutOrNull(8_000L) {
                        YtMusicRepository.radio(seed.videoId).getOrNull().orEmpty()
                    }.orEmpty()
                }
            }.awaitAll()
        }
        val found = LinkedHashMap<String, Song>()
        val seedIds = seeds.mapTo(mutableSetOf()) { it.videoId }
        batches.flatten().forEach { song ->
            if (song.videoId.isNotBlank() && song.videoId !in seedIds) found.putIfAbsent(song.videoId, song)
        }
        SmartPlaylistRepository.radioCacheKey = cacheKey
        SmartPlaylistRepository.radioCacheAtMs = now
        SmartPlaylistRepository.radioCacheSongs = found.values.toList()
        SmartPlaylistRepository.radioCacheSongs
    }
}

/** Taste ranking balances artist affinity, listening strength and liked tracks. */
internal fun rankPersonalizedPlaylist(
    candidates: List<Song>,
    seeds: List<Song>,
    listening: Map<String, SmartPlaylistListening>,
    likedIds: Set<String>,
    radioRecommendations: List<Song> = emptyList(),
    aiRecommendations: List<Song> = emptyList(),
    maxTracks: Int,
): List<Song> {
    if (maxTracks <= 0) return emptyList()
    val artistWeights = linkedMapOf<String, Int>()
    seeds.forEachIndexed { index, seed ->
        val weight = (seeds.size - index).coerceAtLeast(1)
        (listOf(seed.artist) + seed.artists.map { it.name }).forEach { artist ->
            artist.trim().lowercase(Locale.ROOT).takeIf(String::isNotBlank)?.let { name ->
                artistWeights[name] = (artistWeights[name] ?: 0) + weight
            }
        }
    }
    val seedIds = seeds.mapTo(mutableSetOf()) { it.videoId }
    val radioOrder = radioRecommendations.mapIndexed { index, song -> song.videoId to index }.toMap()
    val aiOrder = aiRecommendations.mapIndexed { index, song -> song.videoId to index }.toMap()
    val familiar = seeds.distinctBy { it.videoId }.take((maxTracks * 0.2).toInt().coerceAtLeast(1))
    val nowEpochMs = System.currentTimeMillis()
    val discovery = candidates.asSequence()
        .filter { it.videoId.isNotBlank() && it.videoId !in seedIds }
        .distinctBy { it.videoId }
        .map { song ->
            val artists = (listOf(song.artist) + song.artists.map { it.name })
                .map { it.trim().lowercase(Locale.ROOT) }.toSet()
            val affinity = artists.sumOf { artistWeights[it] ?: 0 }
            val stats = listening[song.videoId]
            val tasteScore = stats?.let {
                personalizedTasteScore(
                    plays = it.plays,
                    listenedMs = it.listenedMs,
                    lastPlayedAtEpochMs = it.lastPlayedAtEpochMs,
                    liked = song.videoId in likedIds,
                    nowEpochMs = nowEpochMs,
                )
            } ?: 0.0
            val score = affinity * 100 + (tasteScore * 10).toInt() +
                (radioOrder[song.videoId]?.let { (radioRecommendations.size - it).coerceAtLeast(1) * 25 } ?: 0) +
                (aiOrder[song.videoId]?.let { (aiRecommendations.size - it).coerceAtLeast(1) * 45 } ?: 0) +
                if (song.videoId in likedIds) 35 else 0
            song to score
        }
        .filter { it.second > 0 }
        .toList()
    // Greedy diversity: keep taste relevance, but avoid filling a mix with
    // near-identical artist runs when discovery has credible alternatives.
    val remaining = discovery.toMutableList()
    val artistCounts = mutableMapOf<String, Int>()
    val selected = mutableListOf<Song>()
    val discoveryLimit = (maxTracks - familiar.size).coerceAtLeast(0)
    while (remaining.isNotEmpty() && selected.size < discoveryLimit) {
        val bestIndex = remaining.indices.minWithOrNull(
            compareBy<Int> { index ->
                val (song, score) = remaining[index]
                val artists = (listOf(song.artist) + song.artists.map { it.name })
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter(String::isNotBlank)
                    .distinct()
                -(score - artists.sumOf { (artistCounts[it] ?: 0) * 70 })
            }.thenBy { remaining[it].first.title.lowercase(Locale.ROOT) }
                .thenBy { remaining[it].first.videoId },
        ) ?: break
        val song = remaining.removeAt(bestIndex).first
        selected += song
        (listOf(song.artist) + song.artists.map { it.name })
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter(String::isNotBlank)
            .distinct()
            .forEach { artist -> artistCounts[artist] = (artistCounts[artist] ?: 0) + 1 }
    }
    return (familiar + selected).distinctBy { it.videoId }.take(maxTracks)
}

/** Echo's logarithmic listening-time model, adapted to the signals Audify actually records. */
internal fun personalizedTasteScore(
    plays: Int,
    listenedMs: Long,
    lastPlayedAtEpochMs: Long?,
    liked: Boolean,
    nowEpochMs: Long,
): Double {
    val playMinutes = listenedMs.coerceAtLeast(0L) / 60_000.0
    val normalizedPlayTime = kotlin.math.ln(1.0 + playMinutes)
    val recencyBonus = if (lastPlayedAtEpochMs != null && nowEpochMs - lastPlayedAtEpochMs < 7L * 86_400_000L) 1.5 else 0.0
    val likedBonus = if (liked) 5.0 else 0.0
    val repeatBonus = kotlin.math.ln(1.0 + plays.coerceAtLeast(0)) * 0.6
    return normalizedPlayTime * 2.0 + repeatBonus + recencyBonus + likedBonus
}

internal fun personalizedTasteScore(
    snapshot: com.music.audify.data.stats.ListeningTrackSnapshot,
    likedIds: Set<String>,
    nowEpochMs: Long,
): Double = personalizedTasteScore(
    plays = snapshot.plays,
    listenedMs = snapshot.listenedMs,
    lastPlayedAtEpochMs = snapshot.lastPlayedAtEpochMs,
    liked = snapshot.videoId in likedIds,
    nowEpochMs = nowEpochMs,
)

/**
 * Merge deliberate user additions with rule matches. User additions are placed
 * first so they remain present even when the generated result reaches its cap.
 */
internal fun mergeSmartPlaylistAdditions(
    generated: List<Song>,
    library: List<Song>,
    includedSongIds: List<String>,
    maxTracks: Int,
): List<Song> {
    val byId = library.associateBy { it.videoId }
    val included = includedSongIds.mapNotNull(byId::get)
    return (included + generated).distinctBy { it.videoId }.take(maxTracks.coerceAtLeast(0))
}


/**
 * Rank only genuine artist-affinity candidates. An empty anchor set produces no
 * recommendations rather than an arbitrary list of popular library tracks.
 */
internal fun rankSmartPlaylistRecommendations(
    currentSongs: List<Song>,
    definitionArtists: List<String>,
    library: List<Song>,
    listening: Map<String, SmartPlaylistListening>,
    excludedSongIds: Set<String> = emptySet(),
    limit: Int = 12,
): List<Song> {
    if (library.isEmpty() || limit <= 0) return emptyList()
    fun normalizedArtists(song: Song): Set<String> =
        (listOf(song.artist) + song.artists.map { it.name })
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter(String::isNotBlank)
            .toSet()

    val anchorArtists = (currentSongs.flatMap(::normalizedArtists) + definitionArtists)
        .map { it.trim().lowercase(Locale.ROOT) }
        .filter(String::isNotBlank)
        .toSet()
    if (anchorArtists.isEmpty()) return emptyList()

    val excluded = currentSongs.mapTo(excludedSongIds.toMutableSet()) { it.videoId }
    return library.asSequence()
        .filter { it.videoId.isNotBlank() && it.videoId !in excluded }
        .distinctBy { it.videoId }
        .mapNotNull { song ->
            val affinity = normalizedArtists(song).count(anchorArtists::contains)
            if (affinity == 0) null else song to affinity
        }
        .sortedWith(
            compareByDescending<Pair<Song, Int>> { it.second }
                .thenByDescending { listening[it.first.videoId]?.plays ?: 0 }
                .thenByDescending { listening[it.first.videoId]?.lastPlayedAtEpochMs ?: 0L }
                .thenBy { it.first.title.lowercase(Locale.ROOT) }
                .thenBy { it.first.videoId },
        )
        .take(limit.coerceAtMost(50))
        .map { it.first }
        .toList()
}

/** Merge all device-owned sources once, preserving the first (richest) song record. */
internal fun mergeSmartPlaylistCandidates(
    library: List<Song>,
    history: List<Song>,
    favorites: List<Song>,
    listeningTracks: List<Song>,
): List<Song> = (library + history + favorites + listeningTracks)
    .asSequence()
    .filter { it.videoId.isNotBlank() }
    .distinctBy { it.videoId }
    .toList()
