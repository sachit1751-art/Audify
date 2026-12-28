@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.music.audify.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.music.audify.R
import com.music.audify.auth.SignedIn
import com.music.audify.auth.GoogleAccountSession
import com.music.audify.auth.YouTubeProfile
import com.music.audify.auth.profileId
import com.music.audify.auth.sessionId
import com.music.audify.auth.adjacentProfile
import com.music.audify.data.AppUpdateChecker
import com.music.audify.data.NetworkConnectivity
import com.music.audify.data.AccountScopedCatalogCache
import com.music.audify.data.CatalogCacheCodec
import com.music.audify.data.LocalMediaRepository
import com.music.audify.data.LikeState
import com.music.audify.data.YtMusicRepository
import com.music.audify.data.TopPicks
import com.music.audify.data.AppleArtistPhotos
import com.music.audify.data.model.ArtistRef
import com.music.audify.data.model.MOST_PLAYED_BROWSE_ID
import com.music.audify.data.model.TopPick
import com.music.audify.data.stats.ListeningStats
import com.music.audify.data.stats.ReplayPeriod
import com.music.audify.data.stats.varyHomeFeed
import android.util.Log
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import com.music.audify.data.model.SPOTIFY_MISSING_PREFIX
import com.music.audify.data.model.SPOTIFY_PENDING_PREFIX
import com.music.audify.data.spotify.SPOTIFY_PAGE_PREFIX
import com.music.audify.data.spotify.SPOTIFY_ALBUM_PREFIX
import com.music.audify.data.spotify.SPOTIFY_ARTIST_PREFIX
import com.music.audify.data.spotify.SPOTIFY_CATEGORY_PREFIX
import com.music.audify.data.spotify.SpotifyImporter
import com.music.audify.data.spotify.SpotifyLibrary
import com.music.audify.data.spotify.SpotifyTrack
import com.music.audify.data.spotify.SpotifyHomeSource
import com.music.audify.data.spotify.SpotifyPages
import com.music.audify.data.lyrics.EmbeddedLyrics
import com.music.audify.data.lyrics.LyricLine
import com.music.audify.data.lyrics.LyricsRepository
import com.music.audify.data.lyrics.LyricsSource
import com.music.audify.data.settings.AppSettings
import com.music.audify.ui.navigation.AppNavigator
import com.music.audify.data.innertube.Innertube
import com.music.audify.data.innertube.PlaybackTracker
import com.music.audify.data.innertube.StreamResolver
import com.music.audify.auth.CapturedSession
import com.music.audify.auth.WebSessionMode
import com.music.audify.data.model.Account
import com.music.audify.data.model.AccountChannel
import com.music.audify.data.model.BrowseType
import com.music.audify.data.model.DetailPage
import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.HomeHeader
import com.music.audify.data.model.withoutRepeatsOf
import com.music.audify.data.model.LibraryPage
import com.music.audify.data.model.LibraryState
import com.music.audify.data.model.LikeStatus
import com.music.audify.data.model.MoodGenre
import com.music.audify.data.model.MoodGenreSection
import com.music.audify.data.model.PlaylistPrivacy
import com.music.audify.data.model.SearchFilter
import com.music.audify.data.model.SearchResult
import com.music.audify.data.model.ShelfItem
import com.music.audify.data.model.Song
import com.music.audify.data.model.isVisibleWithExplicitFilter
import com.music.audify.data.model.SongMenu
import com.music.audify.data.model.SubscriptionState
import com.music.audify.data.model.UiState
import com.music.audify.data.model.UserPlaylist
import com.music.audify.data.model.SearchHistoryEntity
import com.music.audify.data.model.EntityType
import com.music.audify.data.settings.SearchHistory
import com.music.audify.download.Downloads
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.music.audify.data.sources.AddonSource
import com.music.audify.data.sources.SourceKind
import com.music.audify.data.sources.SourceRegistry
import com.music.audify.data.sources.SourceResolver
import com.music.audify.data.sources.TrackMatcher
import com.music.audify.playback.AudioCache
import com.music.audify.playback.BoundedContextRequests
import com.music.audify.playback.DirectSourceGate
import com.music.audify.playback.contextEntryKey
import com.music.audify.playback.StreamChoice
import com.music.audify.ui.screens.CACHE_FOLDER_BROWSE_ID
import com.music.audify.data.LocalGroup
import com.music.audify.data.LocalGroups
import com.music.audify.data.OfflinePlaylists
import com.music.audify.data.matchesSearch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** What the Search tab searches: YouTube Music, or the Local Music folder on this device. */
enum class SearchSource { YOUTUBE, LIBRARY, ADDONS }

private const val HOME_MAX_EMPTY_CONTINUATION_PAGES = 3
private const val HOME_CACHE_TTL_MS = 6 * 60 * 60 * 1_000L
private const val EXPLORE_CACHE_TTL_MS = 24 * 60 * 60 * 1_000L
private const val LIBRARY_CACHE_TTL_MS = 30 * 60 * 1_000L
private const val HISTORY_CACHE_TTL_MS = 15 * 60 * 1_000L
private const val ARTIST_CACHE_TTL_MS = 7 * 24 * 60 * 60 * 1_000L
private const val SUGGESTION_CACHE_TTL_MS = 24 * 60 * 60 * 1_000L
private const val HOME_RECENTS_CACHE_TTL_MS = 6 * 60 * 60 * 1_000L
internal const val NETWORK_RECOVERY_MAX_ATTEMPTS = 5

internal fun shouldQueueGuestLibraryMigration(wasSignedIn: Boolean): Boolean = !wasSignedIn

@OptIn(FlowPreview::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val catalogCache = AccountScopedCatalogCache(app)

    /** Account + selected YouTube profile: never share personalized rows across listeners. */
    private fun catalogCacheAccount(): String = listenerKey()
        ?: _activeAccountId.value?.let { "$it:default-profile" }
        ?: "guest"

    private fun persistCatalogCache(namespace: String, payload: kotlinx.serialization.json.JsonObject) {
        persistCatalogCache(catalogCacheAccount(), namespace, payload)
    }

    private fun persistCatalogCache(account: String, namespace: String, payload: kotlinx.serialization.json.JsonObject) {
        viewModelScope.launch(Dispatchers.IO) {
            catalogCache.write(account, namespace, payload)
            catalogCache.prune()
        }
    }

    private suspend fun readCatalogCache(namespace: String, maxAgeMillis: Long) =
        readCatalogCache(catalogCacheAccount(), namespace, maxAgeMillis)

    private suspend fun readCatalogCache(account: String, namespace: String, maxAgeMillis: Long) =
        withContext(Dispatchers.IO) { catalogCache.read(account, namespace, maxAgeMillis) }

    // Application has already opened and restored the encrypted session store.
    // Reuse that instance rather than constructing another wrapper on the main
    // thread while the first screen is being composed.
    private val authStore = com.music.audify.AudifyApplication.authStore

    // Process-wide, so the playback service offers Like on the same tracks.
    private val _signedIn = SignedIn.state(app)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    private val _home = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val home: StateFlow<UiState<List<HomeShelf>>> = _home.asStateFlow()
    private val _homeHeader = MutableStateFlow(HomeHeader())
    val homeHeader: StateFlow<HomeHeader> = _homeHeader.asStateFlow()

    /**
     * Token for the next page of Home shelves; null once there's nothing
     * more. Declared here rather than by [loadMoreHome] because [init] calls
     * [loadHome] synchronously up to its first suspension point — a property
     * declared after [init] would still be null when that runs.
     */
    private var homeContinuation: String? = null

    /** Spotify sends Home shelves in one response; expose them to the lazy feed in bounded batches. */
    private var spotifyHomePendingShelves: List<HomeShelf> = emptyList()

    /** Titles already on screen, so a later page can't repeat a shelf. */
    private val homeSeenTitles = mutableSetOf<String>()

    /** Track ids already rendered anywhere in this Home browsing session. */
    private val homeSeenVideoIds = mutableSetOf<String>()

    /** Previous Home session's tracks, moved behind fresh candidates when possible. */
    private val homePreviousSessionVideoIds = mutableSetOf<String>()

    /** Continuation tokens already requested, preventing server-side token loops. */
    private val homeSeenContinuationTokens = mutableSetOf<String>()

    private val homePagingGeneration = AtomicLong(0L)
    // This only needs to vary the ordering between Home sessions. Reading and
    // writing a seed file here ran disk I/O synchronously while the ViewModel
    // was being constructed on the main thread; a process-local random seed is
    // sufficient and keeps the first frame independent of storage latency.
    private val homeVariationSeed: Long = kotlin.random.Random.nextLong()

    /** Stable ordering for this ViewModel lifetime; only an explicit refresh varies the feed. */
    private var homeSessionSeed: Long = homeVariationSeed

    private val _homeLoadingMore = MutableStateFlow(false)

    /**
     * Requests still filling out the first Play page. The core feed and each
     * supplement browse run in parallel and publish as they land, so the list
     * goes Success while several shelves are still on the wire — counted here
     * so the feed can say more is coming instead of just ending mid-load.
     */
    private val _homePendingShelves = MutableStateFlow(0)

    /** True whenever shelves are still due at the end of the feed, from either source. */
    val homeLoadingMore: StateFlow<Boolean> =
        combine(_homeLoadingMore, _homePendingShelves) { paging, pending -> paging || pending > 0 }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _homeRecentlyPlayedLoading = MutableStateFlow(false)
    val homeRecentlyPlayedLoading: StateFlow<Boolean> = _homeRecentlyPlayedLoading.asStateFlow()
    private val homeLoadGeneration = AtomicLong(0L)
    private var networkRecoveryJob: Job? = null
    private var homeCacheHydrationJob: Job? = null
    private var homeRecentsJob: Job? = null
    private var homeRecentsRecoveryPending = false

    /**
     * Home's "Top Picks for You" row: null until built, empty if there was
     * nothing to build it from. Declared ahead of [init] for the same reason
     * as [homeContinuation] — [loadHome] reaches it synchronously.
     */
    private val _topPicks = MutableStateFlow<List<TopPick>?>(null)
    val topPicks: StateFlow<List<TopPick>?> = _topPicks.asStateFlow()
    private val _topPicksLoading = MutableStateFlow(false)
    val topPicksLoading: StateFlow<Boolean> = _topPicksLoading.asStateFlow()
    private var topPicksJob: Job? = null

    private val _explore = MutableStateFlow<UiState<List<MoodGenreSection>>>(UiState.Loading)
    val explore: StateFlow<UiState<List<MoodGenreSection>>> = _explore.asStateFlow()

    private val _exploreCharts = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val exploreCharts: StateFlow<UiState<List<HomeShelf>>> = _exploreCharts.asStateFlow()

    private val _selectedMoodGenre = MutableStateFlow<MoodGenre?>(null)
    val selectedMoodGenre: StateFlow<MoodGenre?> = _selectedMoodGenre.asStateFlow()

    private val _moodGenreShelves = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val moodGenreShelves: StateFlow<UiState<List<HomeShelf>>> = _moodGenreShelves.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<UiState<List<SearchResult>>?>(null)
    val results: StateFlow<UiState<List<SearchResult>>?> = _results.asStateFlow()

    /** The mixed YouTube Music result page is the fast, useful default. */
    private val _filter = MutableStateFlow(SearchFilter.ALL)
    val filter: StateFlow<SearchFilter> = _filter.asStateFlow()
    /** Distinguishes a query-derived facet from a facet the user selected. */
    private var searchFilterSelection = SearchFilterSelection()

    private val _searchLoadingMore = MutableStateFlow(false)
    val searchLoadingMore: StateFlow<Boolean> = _searchLoadingMore.asStateFlow()

    /** Increments once per first-page request so the UI can reset its list. */
    private val _searchScrollReset = MutableStateFlow(0)
    val searchScrollReset: StateFlow<Int> = _searchScrollReset.asStateFlow()

    /** True while a committed search is in flight — gates suggestion/media callbacks. */
    private var searchSubmitted = false

    /**
     * What the search page offers while a query is being typed, led by the
     * query itself.
     *
     * Non-empty *is* the signal that the field is mid-edit, so the screen
     * needs no second flag: these rows are shown in place of the results
     * whenever there are any, and cleared the moment a search is actually run
     * — see [submitSearch], [searchFor].
     *
     * Element 0 is always the raw text as typed. It's put there by the
     * keystroke itself rather than taken from the response, so the row the
     * thumb is already heading for is correct before the network answers, and
     * stays correct if it never does — YouTube's list never contains the
     * half-typed text, only completions of it.
     */
    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    /**
     * Live media results shown alongside typeahead suggestions. Populated by a
     * lightweight search that runs in parallel with text completions; the UI
     * renders these as playable track cards and browse items below the text
     * suggestion rows. Cleared when the user commits to a search or empties
     * the field.
     */
    private val _typeaheadResults = MutableStateFlow<List<SearchResult>>(emptyList())
    val typeaheadResults: StateFlow<List<SearchResult>> = _typeaheadResults.asStateFlow()

    /** Where the Search tab looks — see [setSearchSource]. */
    private val _searchSource = MutableStateFlow(SearchSource.YOUTUBE)
    val searchSource: StateFlow<SearchSource> = _searchSource.asStateFlow()

    /**
     * The Addons source's answer for the submitted query: every enabled addon
     * searched at once and their rows interleaved. Null until something has
     * been submitted. These songs carry source track keys, so a tap plays the
     * addon's own stream with no YouTube lookup in between.
     */
    private val _addonResults = MutableStateFlow<UiState<List<Song>>?>(null)
    val addonResults: StateFlow<UiState<List<Song>>?> = _addonResults.asStateFlow()
    private var addonSearchJob: Job? = null

    /** The words typed into the Addons search before, newest first. */
    val addonSearchHistory: StateFlow<List<String>> = SearchHistory.addonRecent

    fun removeAddonSearch(query: String) = SearchHistory.removeAddonQuery(query)

    fun clearAddonSearchHistory() = SearchHistory.clearAddonQueries()

    /** Every track in the Local Music folder, read when the Library source is picked. */
    private val _librarySongs = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)

    /**
     * The Library source's answer for the current query: the Local Music
     * folder narrowed by the same match its own filter box uses, so the two
     * places never disagree about what is on the device. Null while the field
     * is empty — there is nothing asked yet.
     */
    val libraryResults: StateFlow<UiState<List<Song>>?> = combine(_librarySongs, _query) { state, query ->
        val term = query.trim()
        when {
            term.isEmpty() -> null
            state is UiState.Success -> UiState.Success(
                LocalMediaRepository.deduplicateSongs(state.data).filter { it.matchesSearch(term) },
                warning = state.warning,
            )
            else -> state
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // The search pipeline's own state. Declared here, above [init], because
    // that is where the collector is started from and a property declared
    // below it would still be null when it runs. See [startSearchPipeline].

    /**
     * Buffered so an emission is never lost to a collector that happens to be
     * mid-search, and [BufferOverflow.DROP_OLDEST] because when two arrive
     * together the later one is the one meant.
     */
    private val searchRequests = MutableSharedFlow<SearchRequest>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * The same arrangement as [searchRequests], for the typeahead — where the
     * drop policy earns its keep rather than just being safe: this one really
     * does take a keystroke each, and a fast typist's backlog should collapse
     * to the prefix they ended on instead of being worked through a letter at
     * a time.
     */
    private val suggestRequests = MutableSharedFlow<SuggestRequest>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val newestRequestId = AtomicLong(0L)
    private val newestSuggestRequestId = AtomicLong(0L)
    private val newestLibraryRequestId = AtomicLong(0L)
    private var libraryLoadJob: Job? = null

    /**
     * Results of recent searches, so a query searched before is answered
     * without asking again. That covers the two ways a query is repeated most:
     * a filter tab, which re-runs the same text against a different tab and
     * then usually goes back, and a term tapped out of the recent searches.
     *
     * Its other half is [prefixMatch], which is what the typeahead makes worth
     * keeping: picking "coldplay yellow" off a list is normally preceded by
     * having searched "coldplay", and those results are close enough to leave
     * up for the moment the narrower one takes rather than blanking the page
     * to a spinner.
     */
    private data class SearchCacheEntry(
        val rows: List<SearchResult>,
        val continuation: String?,
    )

    private data class SearchSession(
        val key: String,
        val requestId: Long,
        val filter: SearchFilter,
        val continuation: String?,
    )

    private val searchCache = LruCache<String, SearchCacheEntry>(SEARCH_CACHE_ENTRIES)
    private var searchSession: SearchSession? = null

    /** Synced lyrics for whatever is playing; null while unknown or absent. */
    private val _lyrics = MutableStateFlow<List<LyricLine>?>(null)
    val lyrics: StateFlow<List<LyricLine>?> = _lyrics.asStateFlow()

    /** Which of the four databases [lyrics] came from, for the panel's credit. */
    private val _lyricsSource = MutableStateFlow<LyricsSource?>(null)
    val lyricsSource: StateFlow<LyricsSource?> = _lyricsSource.asStateFlow()

    /**
     * Whether the lookup for the current track has finished. [lyrics] alone
     * can't tell "still looking" apart from "looked, found nothing" — both
     * are null — and the player needs that distinction to show "Lyrics not
     * available" only once it actually means that.
     */
    private val _lyricsChecked = MutableStateFlow(false)
    val lyricsChecked: StateFlow<Boolean> = _lyricsChecked.asStateFlow()

    private var lyricsJob: Job? = null
    private val manualLyricsJobs = mutableMapOf<LyricsSource, Job>()

    private val _lyricsProviderStates = MutableStateFlow(
        LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED },
    )
    val lyricsProviderStates: StateFlow<Map<LyricsSource, LyricsProviderState>> =
        _lyricsProviderStates.asStateFlow()

    /** Completed hits are retained for the playing track so choosing one is instant. */
    private val lyricsProviderResults = ConcurrentHashMap<LyricsSource, LyricsRepository.Result>()

    private data class LyricsRequest(
        val videoId: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val album: String?,
    )

    private var currentLyricsRequest: LyricsRequest? = null
    private var lyricsGeneration = 0L
    private var selectedLyricsSource: LyricsSource? = null

    /**
     * What the loaded lyrics are for. Both the track *and* the settings that
     * chose them, so switching a source on or off re-runs the lookup rather
     * than leaving the last answer sitting on a player that would now find a
     * different one.
     */
    private var lyricsFor: List<Any>? = null

    /**
     * Called as the playing track changes; cheap no-op when already loaded.
     *
     * [localUri] is the file this track plays from when it is on the device,
     * and it is tried before the network: a downloaded track had its lyrics
     * fetched once already and written into its own file (see `LyricsTag`), so
     * asking the same servers again is a round trip to arrive at a string that
     * is on disk — and one that fails outright with the connection off, which
     * is what made a downloaded song show nothing offline.
     */
    fun loadLyrics(
        videoId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        localUri: String? = null,
    ) {
        val sources = if (AppSettings.syncedLyrics.value) {
            AppSettings.lyricsSources.value
        } else {
            emptySet()
        }
        val key = lyricsLookupKey(
            videoId, sources, AppSettings.lyricsSourceOrder.value, AppSettings.prioritizeSyllableSync.value,
        )
        if (lyricsFor == key) return
        // The duration lands a beat after the track, and a database match needs
        // it. Turned away here rather than inside the job below: claiming the
        // lookup first and giving it up asynchronously means the very re-trigger
        // that carries the duration can arrive while the claim still stands, be
        // dropped as a duplicate, and leave the track marked as being looked up
        // by nobody — which is what left a paused track loading for ever, since
        // pausing is when the duration is most likely to arrive a frame late.
        if (localUri == null && durationMs <= 0L) return
        lyricsFor = key
        lyricsGeneration += 1
        val generation = lyricsGeneration
        currentLyricsRequest = LyricsRequest(videoId, title, artist, durationMs, album)
        selectedLyricsSource = null
        manualLyricsJobs.values.forEach(Job::cancel)
        manualLyricsJobs.clear()
        lyricsProviderResults.clear()
        _lyricsProviderStates.value =
            LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED }
        _lyrics.value = null
        _lyricsSource.value = null
        lyricsJob?.cancel()
        if (sources.isEmpty()) {
            // Switched off, or every source unticked. Nothing to look up, and
            // nothing to say about it — the player drops the lyric strip
            // rather than reporting a track with no lyrics.
            _lyricsChecked.value = true
            return
        }
        _lyricsChecked.value = false
        lyricsJob = viewModelScope.launch {
            // The file first, and without the duration gate below: a length is
            // only needed to *match* a track against a stranger's database, and
            // nothing is being matched here — these lyrics were written into
            // this exact file, for this exact recording.
            if (localUri != null) {
                EmbeddedLyrics.forUri(getApplication(), localUri)?.let { embedded ->
                    _lyrics.value = embedded
                    // No source to name: what the file records is the lyrics,
                    // not which of the eight services they came from months ago.
                    _lyricsSource.value = null
                    _lyricsChecked.value = true
                    return@launch
                }
            }
            // Data Saver still permits lyrics already embedded in an offline
            // file, but does not contact lyric providers over metered data.
            if (AppSettings.dataSaverActive) {
                _lyricsChecked.value = true
                return@launch
            }
            if (durationMs <= 0L) {
                // Duration arrives a beat after the track does; wait for it.
                lyricsFor = null
                return@launch
            }
            val found = LyricsRepository.lyrics(
                videoId, title, artist, durationMs, album, sources,
                AppSettings.lyricsSourceOrder.value, AppSettings.prioritizeSyllableSync.value,
                onSourceStarted = { source -> providerStarted(generation, source) },
                onSourceResult = { source, result ->
                    providerFinished(generation, source, result)
                },
                onSourceCancelled = { source -> providerCancelled(generation, source) },
            )
            val selected = selectedLyricsSource?.let(lyricsProviderResults::get) ?: found
            _lyrics.value = selected?.lines
            _lyricsSource.value = selected?.source
            _lyricsChecked.value = true
        }
    }

    /**
     * Selects a provider from the player drawer. Completed hits are applied
     * from memory; misses are inert; only an untouched provider goes online.
     */
    fun selectLyricsProvider(source: LyricsSource) {
        val request = currentLyricsRequest ?: return
        when (_lyricsProviderStates.value[source]) {
            LyricsProviderState.FOUND -> {
                selectedLyricsSource = source
                lyricsProviderResults[source]?.let(::showLyricsResult)
            }
            LyricsProviderState.FETCHING -> {
                // Apply it as soon as the already-running automatic attempt completes.
                selectedLyricsSource = source
            }
            LyricsProviderState.NOT_FETCHED, null -> {
                selectedLyricsSource = source
                fetchLyricsProvider(request, lyricsGeneration, source)
            }
            LyricsProviderState.NOT_FOUND -> Unit
        }
    }

    private fun fetchLyricsProvider(
        request: LyricsRequest,
        generation: Long,
        source: LyricsSource,
    ) {
        if (manualLyricsJobs[source]?.isActive == true) return
        manualLyricsJobs[source] = viewModelScope.launch {
            LyricsRepository.lyrics(
                videoId = request.videoId,
                title = request.title,
                artist = request.artist,
                durationMs = request.durationMs,
                album = request.album,
                sources = setOf(source),
                order = listOf(source),
                prioritizeSyllableSync = false,
                onSourceStarted = { provider -> providerStarted(generation, provider) },
                onSourceResult = { provider, result ->
                    providerFinished(generation, provider, result)
                },
                onSourceCancelled = { provider -> providerCancelled(generation, provider) },
            )
        }
    }

    private fun providerStarted(generation: Long, source: LyricsSource) {
        if (generation != lyricsGeneration) return
        _lyricsProviderStates.update { it + (source to LyricsProviderState.FETCHING) }
    }

    private fun providerFinished(
        generation: Long,
        source: LyricsSource,
        result: LyricsRepository.Result?,
    ) {
        if (generation != lyricsGeneration) return
        if (result == null) {
            _lyricsProviderStates.update { it + (source to LyricsProviderState.NOT_FOUND) }
            return
        }
        lyricsProviderResults[source] = result
        _lyricsProviderStates.update { it + (source to LyricsProviderState.FOUND) }
        if (selectedLyricsSource == source) showLyricsResult(result)
    }

    private fun providerCancelled(generation: Long, source: LyricsSource) {
        if (generation != lyricsGeneration) return
        _lyricsProviderStates.update { states ->
            if (states[source] == LyricsProviderState.FETCHING) {
                states + (source to LyricsProviderState.NOT_FETCHED)
            } else {
                states
            }
        }
        // A tap may have selected a provider while the priority race was still
        // using it. If that race then cancels the loser, honour the tap with a
        // dedicated request instead of leaving the row stuck at "Fetching".
        if (selectedLyricsSource == source) {
            currentLyricsRequest?.let { fetchLyricsProvider(it, generation, source) }
        }
    }

    private fun showLyricsResult(result: LyricsRepository.Result) {
        _lyrics.value = result.lines
        _lyricsSource.value = result.source
        _lyricsChecked.value = true
    }

    private val _account = MutableStateFlow<Account?>(null)
    /**
     * Akun yang tampil di seluruh aplikasi: data Google, dengan nama/foto buatan
     * pengguna di atasnya bila ada (lihat [AppSettings.profileOverride]).
     */
    val account: StateFlow<Account?> = combine(_account, AppSettings.profileOverride) { raw, override ->
        applyProfileOverride(raw, override)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        applyProfileOverride(_account.value, AppSettings.profileOverride.value),
    )

    private fun applyProfileOverride(raw: Account?, override: AppSettings.ProfileOverride): Account? {
        raw ?: return null
        if (override.name.isBlank() && override.photoPath.isBlank()) return raw
        if (override.owner != AppSettings.profileOwnerOf(raw.email)) return raw
        val photo = override.photoPath
            .takeIf { it.isNotEmpty() && File(it).exists() }
            ?.let { "file://$it" }
        return raw.copy(
            name = override.name.ifBlank { raw.name },
            thumbnailUrl = photo ?: raw.thumbnailUrl,
        )
    }

    /**
     * The channels this login can act as. Empty until the picker asks for
     * them — it is one more request per sign-in and nothing else on the
     * settings page needs the answer.
     */
    private val _channels = MutableStateFlow<List<AccountChannel>>(emptyList())
    val channels: StateFlow<List<AccountChannel>> = _channels.asStateFlow()

    private val _channelsLoading = MutableStateFlow(false)
    val channelsLoading: StateFlow<Boolean> = _channelsLoading.asStateFlow()

    /**
     * The chosen channel's [AccountChannel.key], or null while the app is
     * acting as whichever channel YouTube Music serves by default.
     */
    private val _selectedChannelKey = MutableStateFlow(
        authStore.activeSession?.activeProfileId ?: authStore.channelPageId ?: authStore.channelDataSyncId,
    )
    val selectedChannelKey: StateFlow<String?> = _selectedChannelKey.asStateFlow()

    private val _selectedChannelName = MutableStateFlow(
        authStore.activeSession?.profiles?.firstOrNull { it.profileId == authStore.activeProfileId }?.name
            ?: authStore.channelName,
    )
    val selectedChannelName: StateFlow<String?> = _selectedChannelName.asStateFlow()

    /** Source of truth for Google sessions and their YouTube identities. */
    private val _googleAccounts = MutableStateFlow(authStore.sessions)
    val googleAccounts: StateFlow<List<GoogleAccountSession>> = _googleAccounts.asStateFlow()
    private val _activeAccountId = MutableStateFlow(authStore.activeSession?.accountId)
    val activeAccountId: StateFlow<String?> = _activeAccountId.asStateFlow()
    private val _activeProfileId = MutableStateFlow(authStore.activeProfileId)
    val activeProfileId: StateFlow<String?> = _activeProfileId.asStateFlow()

    private val _history = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)
    val history: StateFlow<UiState<List<Song>>> = _history.asStateFlow()
    private var historyLoadJob: Job? = null

    private val _library = MutableStateFlow<UiState<LibraryPage>>(UiState.Loading)
    val library: StateFlow<UiState<LibraryPage>> = _library.asStateFlow()

    /** In-memory cache is partitioned by account and profile; it is never shared. */
    private data class ListenerSnapshot(
        val account: Account?, val library: UiState<LibraryPage>,
        val history: UiState<List<Song>>, val playlists: List<UserPlaylist>,
        val owned: Map<String, Boolean>,
    )
    private val listenerCache = mutableMapOf<String, ListenerSnapshot>()

    /**
     * Album / artist / playlist pages, as a stack — opening an artist from an
     * album page and pressing back returns to the album, not to search.
     */
    private val _detailStack = MutableStateFlow<List<DetailPage>>(emptyList())
    val detailStack: StateFlow<List<DetailPage>> = _detailStack.asStateFlow()

    /**
     * The app's back stack: the routes pushed over the tabs, interleaved with
     * [detailStack]. Held here so it survives a configuration change along
     * with the release pages it is ordered against.
     */
    val navigator = AppNavigator(
        detailDepth = { _detailStack.value.size },
        popDetail = ::closeDetail,
        clearDetails = ::clearDetail,
    )

    /** UI-side continuation fetches that can be handed to the playback service. */
    private val fillInJobs = mutableMapOf<String, Job>()

    private val _releaseLibrary = MutableStateFlow<Map<String, LibraryState>>(emptyMap())

    /**
     * Library state of releases that are only a card on some page — the artist
     * page's top release — keyed by browse id. They have no page of their own on
     * the stack to carry it, so it is read off the release and kept here.
     */
    val releaseLibrary: StateFlow<Map<String, LibraryState>> = _releaseLibrary.asStateFlow()

    /** Reads whether the release [browseId] is saved, once; a no-op if already known. */
    fun loadReleaseLibrary(browseId: String) {
        if (browseId in _releaseLibrary.value) return
        viewModelScope.launch {
            YtMusicRepository.releaseLibraryState(browseId).getOrNull()?.let { state ->
                _releaseLibrary.value += (browseId to state)
            }
        }
    }

    /** Saves the release [browseId] to the library or takes it out, as [toggleLibrary] does for a page. */
    fun toggleReleaseLibrary(browseId: String) {
        if (!requireSignIn()) return
        viewModelScope.launch {
            val current = _releaseLibrary.value[browseId]
                ?: YtMusicRepository.releaseLibraryState(browseId).getOrNull()
                ?: return@launch
            val target = !current.saved
            _releaseLibrary.value += (browseId to current.copy(saved = target))
            if (YtMusicRepository.setSaved(current.playlistId, target).isSuccess) {
                libraryStale = true
            } else {
                _releaseLibrary.value += (browseId to current)
            }
        }
    }


    /** Set once per launch if GitHub has a release newer than this build. */
    val updateAvailable: StateFlow<AppUpdateChecker.UpdateInfo?> = AppUpdateChecker.available

    // ---- Ratings, library and playlists -------------------------------------

    /**
     * Ratings this session has set, which win over whatever the library feed
     * last said.
     *
     * Kept apart from the library rather than folded into it because the two
     * answer different questions: Liked Music is what YouTube knew when the
     * page was fetched, and this is what the user has done since. Layering
     * them ([likeStatuses]) means a tap shows immediately without the library
     * having to be re-fetched, and a later refresh can't undo it.
     */
    /** Every rating known for this account: the library's, then this session's. */
    val likeStatuses: StateFlow<Map<String, LikeStatus>> =
        combine(_library, LikeState.overrides) { library, overrides ->
            val liked = (library as? UiState.Success)?.data?.likedSongs
                ?.associate { it.videoId to LikeStatus.LIKE }
                .orEmpty()
            liked + overrides
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun likeStatusOf(videoId: String): LikeStatus =
        likeStatuses.value[videoId] ?: LikeStatus.INDIFFERENT

    /**
     * Sets (or clears) the thumbs rating on [videoId].
     *
     * Written to the screen first and rolled back if YouTube refuses. A rating
     * is a one-tap, low-stakes action taken while a song is playing; waiting
     * on a round trip before the heart fills reads as the tap not having
     * registered, and people tap again.
     */
    fun setLike(videoId: String, status: LikeStatus, songForAutoDownload: Song? = null) {
        if (!requireSignIn()) return
        val previous = likeStatusOf(videoId)
        if (previous == status) return
        LikeState.set(videoId, status)
        viewModelScope.launch {
            YtMusicRepository.rate(videoId, status).fold(
                onSuccess = {
                    // Liked Music is now out of date either way.
                    libraryStale = true
                    if (status == LikeStatus.LIKE && AppSettings.autoDownloadLikedSongs.value) {
                        songForAutoDownload
                            ?.takeIf { it.localUri == null && it.videoId == videoId }
                            ?.let { Downloads.enqueue(getApplication(), it, "Liked Songs") }
                    }
                    if (status != LikeStatus.LIKE) dropFromLikedLists(videoId)
                    // Clearing the heart means forgetting the song, not
                    // demoting it — see [forgetFromLibrary].
                    val unliked = previous == LikeStatus.LIKE &&
                        status == LikeStatus.INDIFFERENT
                    if (unliked) forgetFromLibrary(videoId)
                },
                onFailure = {
                    LikeState.set(videoId, previous)
                },
            )
        }
    }

    /**
     * Takes an un-liked track out of the library as well, and reports whether
     * it did.
     *
     * Liking and saving are two independent flags on YouTube's side, and
     * clearing only the first leaves the song saved — still feeding the
     * Library tab's Artists shelf, still in the library feeds, with nowhere
     * left in this app to reach it and finish the job. Clearing the heart
     * reads as "forget this song", so it clears both.
     *
     * The token is fetched here rather than taken from [songMenu] because the
     * heart in the player never opens a menu, so there is often nothing
     * cached to take. One extra request, on an action nobody performs in bulk.
     * A song that was never saved has no removal token and this is a no-op.
     */
    private suspend fun forgetFromLibrary(videoId: String): Boolean {
        val menu = YtMusicRepository.songMenu(videoId).getOrNull() ?: return false
        val token = menu.removeFromLibraryToken?.takeIf { menu.inLibrary } ?: return false
        if (YtMusicRepository.setLibraryStatus(token).isFailure) return false
        // The menu may be the one on screen; don't leave it offering a
        // removal that has already happened.
        _songMenu.value = _songMenu.value?.copy(inLibrary = false)
        return true
    }

    /**
     * Takes an un-liked track out of the lists that exist *because* it was
     * liked — the Library tab's Liked Music section, and the Liked Music page
     * itself if it happens to be open.
     *
     * Marking the library stale isn't enough on its own: that only acts when
     * the tab is next opened, and un-liking is nearly always done from inside
     * one of these two lists, looking straight at the row. Leaving it there
     * reads as the tap not having worked — the menu says "Like" again while
     * the song sits in Liked Music.
     *
     * Only ever removes. A track liked from somewhere else doesn't get spliced
     * into a list that YouTube orders for itself; the next fetch places it.
     */
    private fun dropFromLikedLists(videoId: String) {
        val library = (_library.value as? UiState.Success)?.data
        if (library != null && library.likedSongs.any { it.videoId == videoId }) {
            _library.value = UiState.Success(
                library.copy(likedSongs = library.likedSongs.filterNot { it.videoId == videoId }),
            )
        }
        _detailStack.value = _detailStack.value.map { page ->
            val songs = (page.songs as? UiState.Success)?.data
            if (page.browseId != YtMusicRepository.LIKED_MUSIC || songs == null) {
                page
            } else {
                page.copy(songs = UiState.Success(songs.filterNot { it.videoId == videoId }))
            }
        }
    }

    /** The heart: liked becomes neutral, anything else becomes liked. */
    fun toggleLike(videoId: String, songForAutoDownload: Song? = null) = setLike(
        videoId,
        if (likeStatusOf(videoId) == LikeStatus.LIKE) LikeStatus.INDIFFERENT else LikeStatus.LIKE,
        songForAutoDownload,
    )

    /** As [toggleLike], for the thumb-down. */
    fun toggleDislike(videoId: String): LikeStatus? {
        if (!requireSignIn()) return null
        val previous = likeStatusOf(videoId)
        setLike(
            videoId,
            if (previous == LikeStatus.DISLIKE) {
                LikeStatus.INDIFFERENT
            } else {
                LikeStatus.DISLIKE
            },
        )
        return previous
    }

    /**
     * Saves the album or playlist [browseId] to the library, or takes it out.
     *
     * Written to the screen first and rolled back if YouTube refuses, for the
     * same reason [setLike] is: it is one tap on a page the user is looking at,
     * and a control that waits on a round trip before it changes reads as a tap
     * that missed.
     *
     * A page with no [DetailPage.library] is one YouTube never offered to save
     * — a local page, an auto-playlist, a generated mix — and the UI has no
     * control on it to have been tapped, so this is a no-op rather than a guess.
     */
    fun toggleLibrary(browseId: String) {
        if (!requireSignIn()) return
        val current = _detailStack.value.firstOrNull { it.browseId == browseId }?.library ?: return
        val target = !current.saved
        setSavedOnPage(browseId, target)
        viewModelScope.launch {
            if (YtMusicRepository.setSaved(current.playlistId, target).isSuccess) {
                // The Library tab's Albums/Playlists shelf is now out of date.
                libraryStale = true
            } else {
                setSavedOnPage(browseId, current.saved)
            }
        }
    }

    /**
     * Subscribes to the artist page [browseId]'s channel, or unsubscribes.
     *
     * The release equivalent is [toggleLibrary], and this behaves the same way:
     * optimistic, rolled back on refusal, and a no-op on a page whose header
     * never offered a subscribe button — a signed-out response among them.
     */
    fun toggleSubscription(browseId: String) {
        if (!requireSignIn()) return
        val current = _detailStack.value
            .firstOrNull { it.browseId == browseId }?.subscription ?: return
        val target = !current.subscribed
        setSubscribedOnPage(browseId, target)
        viewModelScope.launch {
            if (YtMusicRepository.setSubscribed(current.channelId, target).isSuccess) {
                // The Library tab's Subscriptions shelf is now out of date.
                libraryStale = true
            } else {
                setSubscribedOnPage(browseId, current.subscribed)
            }
        }
    }

    /** As [setSavedOnPage], for the artist header's subscribe button. */
    private fun setSubscribedOnPage(browseId: String, subscribed: Boolean) {
        _detailStack.value = _detailStack.value.map { page ->
            val subscription = page.subscription
            if (page.browseId != browseId || subscription == null) {
                page
            } else {
                page.copy(subscription = subscription.copy(subscribed = subscribed))
            }
        }
    }

    /**
     * Restates whether a page is saved. By id rather than by index: the user may
     * have pushed or popped pages while the write was in flight.
     */
    private fun setSavedOnPage(browseId: String, saved: Boolean) {
        _detailStack.value = _detailStack.value.map { page ->
            val library = page.library
            if (page.browseId != browseId || library == null) {
                page
            } else {
                page.copy(library = library.copy(saved = saved))
            }
        }
    }

    /**
     * The open track menu's account state, or null while it is still being
     * fetched. Only one menu can be open at a time, so one slot is enough.
     */
    private val _songMenu = MutableStateFlow<SongMenu?>(null)
    val songMenu: StateFlow<SongMenu?> = _songMenu.asStateFlow()

    private var songMenuJob: Job? = null

    /** In-flight liked-library continuation sync — see [syncLikedMusic]. */
    private var likedSyncJob: Job? = null

    /**
     * Prime the shared rating map independently of opening the Library tab.
     * Search, player, queue and menus all read the same LikeState; waiting for
     * the user to visit Library made an already-liked track briefly look
     * unliked when it was first found elsewhere in the app.
     */
    private fun warmLikedMusicState() {
        val identity = listenerKey()
        viewModelScope.launch {
            // A recent Library snapshot gives an immediate answer on warm starts.
            val cached = readCatalogCache("library", LIBRARY_CACHE_TTL_MS)
                ?.let { CatalogCacheCodec.readLibrary(it.payload) }
            if (identity != listenerKey()) return@launch
            cached?.likedSongs
                ?.mapTo(HashSet()) { it.videoId }
                ?.let(LikeState::seedLiked)

            // Refresh the first Liked Music page even if Library has never opened.
            val firstPage = YtMusicRepository.browseSongs(YtMusicRepository.LIKED_MUSIC).getOrNull()
                ?: return@launch
            if (identity != listenerKey()) return@launch
            LikeState.seedLiked(firstPage.songs.mapTo(HashSet()) { it.videoId })
            firstPage.continuation?.let { syncLikedMusic(identity, it) }
        }
    }

    /**
     * Loads the account state behind an opening track menu — the library
     * tokens, and any rating the response happens to state.
     *
     * The rating is only ever taken when it *adds* something: a LIKE or a
     * DISLIKE the library couldn't have told us, such as a disliked track or
     * one liked past the tenth page of Liked Music. An INDIFFERENT is
     * discarded.
     *
     * That asymmetry is not fussiness. This lookup reads a watch queue, and a
     * watch queue routinely renders a liked track with no rating on it at all;
     * believing that silence downgraded songs sitting in Liked Music to
     * "not liked" a beat after their menu opened — the label changing under
     * the user, with no request sent and nothing removed.
     */
    fun loadSongMenu(videoId: String?) {
        songMenuJob?.cancel()
        _songMenu.value = null
        if (videoId == null || !_signedIn.value) return
        songMenuJob = viewModelScope.launch {
            val menu = YtMusicRepository.songMenu(videoId).getOrNull() ?: return@launch
            _songMenu.value = menu
            LikeState.rememberStated(videoId, menu.likeStatus)
        }
    }

    /** The account's own playlists, for the picker and the library tab. */
    private val _playlists = MutableStateFlow<List<UserPlaylist>>(emptyList())
    val playlists: StateFlow<List<UserPlaylist>> = _playlists.asStateFlow()

    private val _playlistsLoading = MutableStateFlow(false)
    val playlistsLoading: StateFlow<Boolean> = _playlistsLoading.asStateFlow()

    /** Re-fetched rather than cached for the session: playlists are edited here. */
    fun loadPlaylists() {
        if (!_signedIn.value || _playlistsLoading.value || !NetworkConnectivity.status.value.isOnline) return
        val identity = listenerKey()
        _playlistsLoading.value = true
        viewModelScope.launch {
            YtMusicRepository.userPlaylists().onSuccess { list ->
                if (identity == listenerKey()) {
                    val cover = com.music.audify.data.PlaylistCovers.lookup(getApplication<Application>())
                    _playlists.value = list.map { p ->
                        cover(p.playlistId)?.let { p.copy(thumbnailUrl = it) } ?: p
                    }
                }
            }
            if (identity == listenerKey()) _playlistsLoading.value = false
        }
    }

    /**
     * The library feed's Playlists shelf, rewritten by [edit].
     *
     * Every playlist edit has to do this by hand, because the library tab reads
     * `_library` and nothing else — [playlists] is the picker's list, not the
     * tab's — so a rename that only updated that list left the card on screen
     * still bearing the old name.
     *
     * Re-fetching instead is what this replaces, and it did not work: YouTube's
     * `FEmusic_liked_playlists` is eventually consistent, and a fetch fired the
     * moment an edit returns reliably answers with the state from *before* it.
     * So the edit was applied, the feed denied it, and the denial is what
     * reached the screen — the bug this exists to fix. The re-fetch still
     * happens, via [libraryStale], once the tab is next opened and the feed has
     * caught up.
     *
     * A shelf that isn't there yet is created by [edit] returning rows for it
     * (a first playlist has no shelf to add to), and one left empty is dropped —
     * see [LibraryScreen], which draws the create tile with or without a shelf.
     */
    private fun editPlaylistShelf(edit: (List<ShelfItem>) -> List<ShelfItem>) {
        val page = (_library.value as? UiState.Success)?.data ?: return
        val existing = page.shelves.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }
        val items = edit(existing?.items.orEmpty())
        if (items == existing?.items) return
        val shelves = when {
            existing == null && items.isEmpty() -> return
            // No shelf yet: this is the account's first playlist, so the feed
            // has never had one to send. Leads the page, as the feed orders it.
            existing == null ->
                listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, items)) + page.shelves
            // Emptied by deleting the last playlist. Dropped rather than left as
            // a heading over nothing; the create tile is drawn either way.
            items.isEmpty() -> page.shelves.filterNot { it === existing }
            else -> page.shelves.map { if (it === existing) existing.copy(items = items) else it }
        }
        _library.value = UiState.Success(page.copy(shelves = shelves))
    }

    /**
     * Restates a playlist's name everywhere it is currently drawn: its card in
     * the library, the picker's list, and its own open page — header and top
     * bar both, which read [DetailPage.title].
     */
    private fun setPlaylistTitle(playlist: UserPlaylist, title: String) {
        _playlists.value = _playlists.value.map {
            if (it.playlistId == playlist.playlistId) it.copy(title = title) else it
        }
        editPlaylistShelf { items ->
            items.map { if (it.browseId == playlist.browseId) it.copy(title = title) else it }
        }
        _detailStack.value = _detailStack.value.map {
            if (it.browseId == playlist.browseId) it.copy(title = title) else it
        }
    }

    /**
     * Adds [song] to every playlist in [playlists] — the picker's ticked rows —
     * and reports how each went, once, when they all have.
     *
     * Not optimistic, unlike a rating: the picker closes on the tap and there is
     * nothing left of it to update, and a playlist that shows a track it turned
     * out not to have taken is worse than one that shows it a moment late. The
     * playlist's own page is the exception — see [addOne].
     *
     * YouTube itself has no objection to a duplicate row, so whether the track
     * is already there is checked here, against the playlist's open page or a
     * fresh fetch of it, and a real duplicate is never sent.
     *
     * One at a time rather than all at once: each check reads the playlist it
     * is about, and a burst of parallel edits is exactly what YouTube answers
     * with a rate limit. The duplicate check is per playlist, so a track
     * already in one of them is skipped there and still added to the rest.
     */
    fun addToPlaylists(
        playlists: List<UserPlaylist>,
        song: Song,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit = { _, _, _ -> },
    ) {
        if (playlists.isEmpty()) return
        // Playlists kept on this device need no account; only the rest do.
        val (local, remote) = playlists.partition {
            it.playlistId.startsWith("sp_local_") || it.playlistId.startsWith("smart_")
        }
        if (remote.isNotEmpty() && !requireSignIn()) return
        viewModelScope.launch {
            val outcomes = local.map { addToLocalPlaylist(it, song) } + remote.map { addOne(it, song) }
            onResult(
                outcomes.count { it == AddOutcome.ADDED },
                outcomes.count { it == AddOutcome.ALREADY_THERE },
                outcomes.count { it == AddOutcome.FAILED },
            )
        }
    }

    /**
     * Adds a selected batch to each destination. Device playlists retain local
     * tracks, while YouTube Music receives only valid video IDs in bounded,
     * sequential batches. Existing entries are not duplicated.
     */
    fun addSongsToPlaylists(
        playlists: List<UserPlaylist>,
        songs: List<Song>,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit = { _, _, _ -> },
    ) {
        val incoming = songs.distinctBy { it.localUri ?: it.videoId }
        val destinations = playlists.distinctBy { it.playlistId }
        if (destinations.isEmpty() || incoming.isEmpty()) return
        val (local, remote) = destinations.partition {
            it.playlistId.startsWith("sp_local_") || it.playlistId.startsWith("smart_")
        }
        if (remote.isNotEmpty() && !requireSignIn()) return
        viewModelScope.launch {
            var added = 0
            var alreadyThere = 0
            var failed = 0

            local.forEach { playlist ->
                try {
                    if (playlist.playlistId.startsWith("smart_")) {
                        val smartSongs = incoming.filter { song ->
                            song.videoId.isNotBlank() &&
                                !song.videoId.startsWith(SPOTIFY_PENDING_PREFIX) &&
                                !song.videoId.startsWith(SPOTIFY_MISSING_PREFIX) &&
                                !song.videoId.startsWith("content://") &&
                                !song.videoId.startsWith("file://")
                        }
                        val id = playlist.playlistId.removePrefix("smart_")
                        val definition = com.music.audify.data.playlist.SmartPlaylistStore.definitions.value
                            .firstOrNull { it.id == id }
                        if (definition == null) {
                            failed += incoming.size
                        } else {
                            val ids = smartSongs.map { it.videoId }.distinct()
                            val known = definition.includedSongIds.toSet()
                            val alreadySelected = smartSongs.size - ids.size
                            val existingCount = ids.count(known::contains)
                            val candidates = ids.filterNot(known::contains)
                            val fresh = candidates.take(
                                (com.music.audify.data.playlist.SmartPlaylistEngine.MAX_TRACKS - known.size).coerceAtLeast(0),
                            )
                            com.music.audify.data.playlist.SmartPlaylistStore.save(
                                definition.copy(includedSongIds = (fresh + definition.includedSongIds).distinct()),
                            )
                            added += fresh.size
                            alreadyThere += alreadySelected + existingCount
                            failed += (incoming.size - smartSongs.size) + (candidates.size - fresh.size)
                        }
                    } else if (com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(playlist.playlistId) == null) {
                        failed += incoming.size
                    } else {
                        val localAdded = com.music.audify.data.spotify.LocalPlaylistStore.addSongs(playlist.playlistId, incoming)
                        added += localAdded
                        alreadyThere += (incoming.size - localAdded).coerceAtLeast(0)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed += incoming.size
                }
            }
            remote.forEach { playlist ->
                try {
                    val playableCandidates = incoming.filter { song ->
                        song.videoId.isNotBlank() &&
                            !song.videoId.startsWith(SPOTIFY_PENDING_PREFIX) &&
                            !song.videoId.startsWith(SPOTIFY_MISSING_PREFIX) &&
                            !song.videoId.startsWith("content://") &&
                            !song.videoId.startsWith("file://")
                    }
                    failed += incoming.size - playableCandidates.size
                    val batch = playableCandidates.distinctBy { it.videoId }
                    // Two selected rows can reference the same video. Submit it
                    // once per destination rather than duplicating the entry.
                    alreadyThere += playableCandidates.size - batch.size
                    if (batch.isEmpty()) return@forEach

                    // The open page may contain only its first continuation.
                    // Read the complete destination before filtering.
                    val known = YtMusicRepository.allSongs(playlist.browseId).getOrElse {
                        failed += batch.size
                        return@forEach
                    }
                    val existingIds = known.mapTo(HashSet()) { it.videoId }
                    val fresh = batch.filterNot { it.videoId in existingIds }
                    alreadyThere += batch.size - fresh.size
                    if (fresh.isEmpty()) return@forEach

                    var playlistAdded = 0
                    // Keep provider edit requests bounded. A failed chunk does
                    // not discard successes from the other chunks.
                    fresh.chunked(50).forEach { chunk ->
                        YtMusicRepository.addToPlaylist(playlist.playlistId, chunk.map { it.videoId }).fold(
                            onSuccess = { entryIds ->
                                added += chunk.size
                                playlistAdded += chunk.size
                                libraryStale = true
                                chunk.asReversed().forEach { song ->
                                    appendToOpenPlaylist(playlist.browseId, song, entryIds[song.videoId])
                                }
                            },
                            onFailure = { failed += chunk.size },
                        )
                    }
                    // YouTube appends by default; the app's add action places
                    // new entries at the top across its local and remote lists.
                    if (playlistAdded > 0) movePlaylistEntriesToTop(playlist, fresh)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed += incoming.size
                }
            }
            onResult(added, alreadyThere, failed)
        }
    }

    /** Loads every continuation page for Select all on an online playlist. */
    fun loadAllPlaylistSongs(
        browseId: String,
        onSuccess: (List<Song>) -> Unit,
        onFailure: (Throwable) -> Unit,
    ) {
        viewModelScope.launch {
            YtMusicRepository.allSongs(browseId).fold(onSuccess, onFailure)
        }
    }

    private enum class AddOutcome { ADDED, ALREADY_THERE, FAILED }

    private suspend fun addToLocalPlaylist(playlist: UserPlaylist, song: Song): AddOutcome {
        if (playlist.playlistId.startsWith("smart_")) {
            val id = playlist.playlistId.removePrefix("smart_")
            val definition = com.music.audify.data.playlist.SmartPlaylistStore.definitions.value
                .firstOrNull { it.id == id } ?: return AddOutcome.FAILED
            if (song.videoId in definition.includedSongIds) return AddOutcome.ALREADY_THERE
            com.music.audify.data.playlist.SmartPlaylistStore.save(
                definition.copy(
                    includedSongIds = (listOf(song.videoId) + definition.includedSongIds)
                        .distinct().take(com.music.audify.data.playlist.SmartPlaylistEngine.MAX_TRACKS),
                ),
            )
            return AddOutcome.ADDED
        }
        return if (com.music.audify.data.spotify.LocalPlaylistStore.addSong(playlist.playlistId, song)) {
            AddOutcome.ADDED
        } else {
            AddOutcome.ALREADY_THERE
        }
    }

    private suspend fun addOne(playlist: UserPlaylist, song: Song): AddOutcome {
        val openSongs = (_detailStack.value.firstOrNull { it.browseId == playlist.browseId }
            ?.songs as? UiState.Success)?.data
        val known = openSongs
            ?: YtMusicRepository.allSongs(playlist.browseId).getOrNull()
        if (known?.any { it.videoId == song.videoId } == true) return AddOutcome.ALREADY_THERE
        return YtMusicRepository.addToPlaylist(playlist.playlistId, listOf(song.videoId)).fold(
            onSuccess = { added ->
                libraryStale = true
                movePlaylistEntriesToTop(playlist, listOf(song))
                // The playlist's page may be open behind the picker — it is
                // reachable from a row's own menu on it — so the track goes
                // into it for the same reason [addSuggestedSong] does.
                appendToOpenPlaylist(playlist.browseId, song, added[song.videoId])
                AddOutcome.ADDED
            },
            onFailure = { AddOutcome.FAILED },
        )
    }

    private suspend fun movePlaylistEntriesToTop(playlist: UserPlaylist, songs: List<Song>) {
        runCatching {
            val entries = YtMusicRepository.playlistEntries(playlist.browseId).getOrThrow()
            val addedIds = songs.mapTo(HashSet()) { it.videoId }
            val reordered = entries.filter { it.videoId in addedIds } + entries.filterNot { it.videoId in addedIds }
            if (reordered.size == entries.size && reordered != entries) {
                YtMusicRepository.reorderPlaylist(
                    playlist.playlistId,
                    entries.mapNotNull { it.setVideoId },
                    reordered.mapNotNull { it.setVideoId },
                ).getOrThrow()
            }
        }
    }

    /**
     * Creates a playlist, seeded with [song] when the flow started from a
     * track's menu — one request, so it can't half-succeed into an empty
     * playlist the user has to add to again.
     */
    fun createPlaylist(
        title: String,
        privacy: PlaylistPrivacy,
        song: Song? = null,
        cover: android.net.Uri? = null,
        onCreated: ((UserPlaylist) -> Unit)? = null,
        onFailed: ((Throwable) -> Unit)? = null,
    ) = createPlaylist(
        title = title,
        privacy = privacy,
        songs = listOfNotNull(song),
        cover = cover,
        onCreated = onCreated,
        onFailed = onFailed,
    )

    /** Creates a playlist with every selected track in its initial contents. */
    fun createPlaylist(
        title: String,
        privacy: PlaylistPrivacy,
        songs: List<Song>,
        cover: android.net.Uri? = null,
        onCreated: ((UserPlaylist) -> Unit)? = null,
        onFailed: ((Throwable) -> Unit)? = null,
    ) {
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        val seedSongs = songs.distinctBy { it.localUri ?: it.videoId }
        val videoIds = seedSongs.map { it.videoId }
            .filter { id ->
                id.isNotBlank() &&
                    !id.startsWith(SPOTIFY_PENDING_PREFIX) &&
                    !id.startsWith(SPOTIFY_MISSING_PREFIX) &&
                    !id.startsWith("content://") &&
                    !id.startsWith("file://")
            }
            .distinct()
        viewModelScope.launch {
            when (val result = createPlaylistWithLocalFallback(
                // A YouTube playlist can only be seeded with YouTube video IDs.
                // Keep mixed/local-only selections intact in a device playlist
                // rather than sending content URIs or Spotify placeholders to
                // YouTube as if they were video IDs.
                signedIn = authStore.isSignedIn && (seedSongs.isEmpty() || videoIds.size == seedSongs.size),
                createRemote = {
                    YtMusicRepository.createPlaylist(
                        title = name,
                        privacy = privacy,
                        videoIds = videoIds,
                    )
                },
                saveLocal = {
                    val local = com.music.audify.data.spotify.LocalPlaylistStore.savePlaylist(
                        name,
                        seedSongs,
                    )
                    val savedCover = cover?.let { selected ->
                        runCatching {
                            com.music.audify.data.PlaylistCovers.save(
                                getApplication<Application>(),
                                local.id,
                                selected,
                            )
                        }.onFailure { error ->
                            android.util.Log.w("Audify", "Could not save local playlist cover", error)
                        }.getOrNull()
                    }
                    savedCover?.let { savedCoverUri ->
                        com.music.audify.data.spotify.LocalPlaylistStore.setCover(local.id, savedCoverUri)
                    }
                    local.browseId
                },
            )) {
                is PlaylistCreationResult.RemoteCreated -> {
                    val playlistId = result.playlistId
                    // Nothing to look up for a playlist this account has just
                    // made: it is the owner by construction, so its card is
                    // editable the moment it appears rather than one request
                    // after someone holds it.
                    setPlaylistOwned("VL$playlistId", true)
                    libraryStale = true
                    val coverUrl = cover?.let {
                        com.music.audify.data.PlaylistCovers.save(getApplication<Application>(), playlistId, it)
                    }
                    val created = UserPlaylist(
                        playlistId = playlistId,
                        title = name,
                        // Only what this request itself establishes. Both
                        // surfaces that draw it leave a blank one out, so an
                        // unseeded playlist gets a card of just its name rather
                        // than a guess at what the feed will call it.
                        subtitle = if (seedSongs.isEmpty()) "" else getApplication<Application>().resources
                            .getQuantityString(R.plurals.song_count_plural, seedSongs.size, seedSongs.size),
                        thumbnailUrl = coverUrl ?: seedSongs.firstNotNullOfOrNull { it.thumbnailUrl },
                    )
                    // Drawn from what was just sent rather than waited for: the
                    // library feed does not have this playlist yet, and the
                    // fetch that used to run here answered without it — see
                    // [editPlaylistShelf]. Leads the shelf because it is the
                    // newest, which is the order the feed itself comes in.
                    _playlists.value = listOf(created) +
                        _playlists.value.filterNot { it.playlistId == created.playlistId }
                    editPlaylistShelf { items ->
                        listOf(
                            ShelfItem(
                                title = created.title,
                                subtitle = created.subtitle,
                                thumbnailUrl = created.thumbnailUrl,
                                videoId = null,
                                browseId = created.browseId,
                            ),
                        ) + items.filterNot { it.browseId == created.browseId }
                    }
                    onCreated?.invoke(created)
                }
                is PlaylistCreationResult.SavedLocally -> {
                    val local = com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(result.browseId)
                    if (local == null) {
                        onFailed?.invoke(IllegalStateException("The saved playlist could not be read back"))
                    } else {
                        val count = local.songs.size
                        val created = UserPlaylist(
                            playlistId = local.id,
                            title = local.title,
                            subtitle = if (count == 0) "" else getApplication<Application>().resources
                                .getQuantityString(R.plurals.song_count_plural, count, count),
                            thumbnailUrl = local.coverUrl ?: local.songs.firstNotNullOfOrNull { it.thumbnailUrl },
                        )
                        onCreated?.invoke(created)
                    }
                }
                is PlaylistCreationResult.Failed -> onFailed?.invoke(result.cause)
            }
        }
    }

    fun createPlaylistWithVideoIds(
        title: String,
        privacy: PlaylistPrivacy,
        videoIds: List<String>,
        songs: List<Song> = emptyList(),
        /** [savedLocally] is true when the playlist went to this device, not YouTube Music. */
        onResult: ((browseId: String?, title: String, savedLocally: Boolean) -> Unit)? = null,
        onFailure: ((Throwable) -> Unit)? = null,
    ) {
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        viewModelScope.launch {
            try {
                val safeVideoIds = videoIds.filter(String::isNotBlank)
                require(safeVideoIds.isNotEmpty() && songs.isNotEmpty()) {
                    "There are no confirmed playable tracks to save"
                }
                val result = if (authStore.isSignedIn) {
                    createPlaylistWithCompensatingRollback(
                        videoIds = safeVideoIds,
                        createRemote = { batch ->
                            YtMusicRepository.createPlaylist(title = name, privacy = privacy, videoIds = batch)
                        },
                        addRemote = YtMusicRepository::addToPlaylist,
                        deleteRemote = YtMusicRepository::deletePlaylist,
                        saveLocal = {
                            com.music.audify.data.spotify.LocalPlaylistStore.savePlaylist(name, songs).browseId
                        },
                    )
                } else {
                    val local = com.music.audify.data.spotify.LocalPlaylistStore.savePlaylist(name, songs)
                    PlaylistCreationResult.SavedLocally(local.browseId)
                }

                when (result) {
                    is PlaylistCreationResult.RemoteCreated -> {
                        val created = UserPlaylist(
                            playlistId = result.playlistId,
                            title = name,
                            subtitle = "${safeVideoIds.size} songs",
                            thumbnailUrl = null,
                        )
                        setPlaylistOwned(created.browseId, true)
                        libraryStale = true
                        _playlists.value = listOf(created) +
                            _playlists.value.filterNot { it.playlistId == created.playlistId }
                        editPlaylistShelf { items ->
                            listOf(
                                ShelfItem(
                                    title = created.title,
                                    subtitle = created.subtitle,
                                    thumbnailUrl = created.thumbnailUrl,
                                    videoId = null,
                                    browseId = created.browseId,
                                ),
                            ) + items.filterNot { it.browseId == created.browseId }
                        }
                        onResult?.invoke(created.browseId, created.title, false)
                    }
                    is PlaylistCreationResult.SavedLocally -> {
                        val local = com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(result.browseId)
                        if (local == null) error("The imported local playlist could not be read back")
                        onResult?.invoke(local.browseId, local.title, true)
                    }
                    is PlaylistCreationResult.Failed -> throw result.cause
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                onFailure?.invoke(failure)
            }
        }
    }

    /**
     * Drops [song] from the playlist page it is being read on, and takes the
     * row out from under the reader rather than waiting for a re-fetch.
     */
    fun removeFromPlaylist(browseId: String, song: Song) {
        removeFromPlaylist(browseId, listOf(song))
    }

    /** Removes a batch of exact playlist entries, preserving duplicate-track identity. */
    fun removeFromPlaylist(browseId: String, songs: List<Song>) {
        val entries = songs.mapNotNull { song ->
            song.setVideoId?.let { it to song.videoId }
        }.distinct()
        if (entries.isEmpty()) return
        if (!requireSignIn()) return
        val playlistId = browseId.removePrefix("VL")
        viewModelScope.launch {
            YtMusicRepository.removeFromPlaylist(
                playlistId,
                entries,
            ).fold(
                onSuccess = {
                    libraryStale = true
                    val removedSetVideoIds = entries.mapTo(HashSet()) { it.first }
                    _detailStack.value = _detailStack.value.map { page ->
                        val songs = (page.songs as? UiState.Success)?.data
                        if (page.browseId != browseId || songs == null) {
                            page
                        } else {
                            page.copy(
                                songs = UiState.Success(
                                    songs.filterNot { it.setVideoId in removedSetVideoIds },
                                ),
                            )
                        }
                    }
                },
                onFailure = {},
            )
        }
    }

    /**
     * Adds one of [DetailPage.suggestedSongs] to the playlist it was suggested
     * for: out of that section, and into the track list above it.
     *
     * Both halves, because either alone is a worse answer than doing nothing.
     * Only removing it — which is what this used to do — reads as the track
     * having been discarded rather than added: it leaves the Suggested list and
     * turns up nowhere, and the playlist it was added to looks unchanged until
     * the page is closed and reopened. Only adding it would leave YouTube still
     * suggesting a track that is now in the playlist.
     *
     * The row goes in complete, per-entry id included, because
     * [YtMusicRepository.addToPlaylist] reports the one it was just filed
     * under — so "Remove from this playlist" works on it immediately rather
     * than after a re-fetch. A response that named no id still adds the row;
     * it just can't offer to take it back out yet.
     */
    fun addSuggestedSong(browseId: String, song: Song) {
        if (!requireSignIn()) return
        val playlistId = browseId.removePrefix("VL")
        viewModelScope.launch {
            YtMusicRepository.addToPlaylist(playlistId, listOf(song.videoId)).fold(
                onSuccess = { added ->
                    libraryStale = true
                    movePlaylistEntriesToTop(
                        UserPlaylist(
                            playlistId = playlistId,
                            title = _detailStack.value.firstOrNull { it.browseId == browseId }?.title.orEmpty(),
                            subtitle = "",
                            thumbnailUrl = null,
                        ),
                        listOf(song),
                    )
                    _detailStack.value = _detailStack.value.map { page ->
                        if (page.browseId != browseId) {
                            page
                        } else {
                            page.copy(
                                suggestedSongs = page.suggestedSongs
                                    .filterNot { it.videoId == song.videoId },
                            )
                        }
                    }
                    appendToOpenPlaylist(browseId, song, added[song.videoId])
                },
                onFailure = {},
            )
        }
    }

    /**
     * Puts [song] at the end of the playlist page at [browseId], if that page
     * is open — where YouTube itself puts it, so the order survives the next
     * fetch.
     *
     * An empty playlist counts as open: it renders as an empty-state message, and the
     * first track added to one has to replace that message rather than be
     * dropped for want of a list to join. Only that message, though — any other
     * error is a page that failed to load, whose real contents are unknown, and
     * answering it with a one-track listing would be a playlist invented out of
     * a network failure. A page still loading is left alone too: the fetch in
     * flight is newer than this and will land with the addition already in it.
     */
    private fun appendToOpenPlaylist(browseId: String, song: Song, setVideoId: String?) {
        val added = song.copy(setVideoId = setVideoId)
        _detailStack.value = _detailStack.value.map { page ->
            if (page.browseId != browseId) return@map page
            val songs = when (val state = page.songs) {
                is UiState.Success -> state.data
                is UiState.Error -> if (state.message == text(R.string.no_tracks_here)) emptyList() else return@map page
                UiState.Loading -> return@map page
            }
            // Already there — a track added twice is two real entries on
            // YouTube's side, but a duplicate row from a double tap is not
            // something the user asked for.
            if (songs.any { it.videoId == song.videoId }) return@map page
            page.copy(
                songs = UiState.Success(
                    listOf(added.copy(
                        thumbnailUrl = added.thumbnailUrl ?: page.thumbnailUrl,
                    )) + songs,
                ),
            )
        }
    }

    /**
     * Renames a playlist, and says so everywhere it is named — see
     * [setPlaylistTitle]. Renaming is nearly always done from the playlist's
     * own page or its card, so there is always something on screen still
     * showing the old name.
     */
    fun renamePlaylist(playlist: UserPlaylist, title: String) {
        if (!requireSignIn()) return
        val name = title.trim()
        if (name.isBlank() || name == playlist.title) return
        viewModelScope.launch {
            YtMusicRepository.renamePlaylist(playlist.playlistId, name).fold(
                onSuccess = {
                    setPlaylistTitle(playlist, name)
                    libraryStale = true
                },
                onFailure = {},
            )
        }
    }

    /**
     * Mengganti cover playlist dengan gambar dari galeri, atau menghapusnya
     * ([cover] null). Dinyatakan di semua tempat playlist digambar: picker,
     * kartu Library, dan halamannya sendiri.
     */
    fun setPlaylistCover(playlist: UserPlaylist, cover: android.net.Uri?) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val url = if (cover != null) {
                com.music.audify.data.PlaylistCovers.save(app, playlist.playlistId, cover)
                    ?: return@launch
            } else {
                com.music.audify.data.PlaylistCovers.remove(app, playlist.playlistId)
                null
            }
            _playlists.value = _playlists.value.map {
                if (it.playlistId == playlist.playlistId) it.copy(thumbnailUrl = url) else it
            }
            editPlaylistShelf { items ->
                items.map { if (it.browseId == playlist.browseId) it.copy(thumbnailUrl = url) else it }
            }
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == playlist.browseId) it.copy(thumbnailUrl = url) else it
            }
            // Tanpa cover kustom, thumbnail aslinya baru kembali dari feed.
            if (cover == null) libraryStale = true
        }
    }

    /**
     * The playlist's entries as they stand on YouTube, for the reorder page —
     * see [YtMusicRepository.playlistEntries] for why not the open page's list.
     */
    fun loadPlaylistEntries(playlist: UserPlaylist, onResult: (Result<List<Song>>) -> Unit) {
        if (!requireSignIn()) return onResult(Result.failure(IllegalStateException("signed out")))
        viewModelScope.launch {
            onResult(YtMusicRepository.playlistEntries(playlist.browseId))
        }
    }

    /**
     * Saves a new running order for [playlist], sent as the fewest moves that
     * get from [original] to [reordered], and puts the open page — if this
     * playlist's is — into that order straight away rather than after a
     * re-fetch the feed may answer with the old order.
     */
    fun reorderPlaylist(
        playlist: UserPlaylist,
        original: List<Song>,
        reordered: List<Song>,
        onResult: (Boolean) -> Unit = {},
    ) {
        if (!requireSignIn()) return onResult(false)
        viewModelScope.launch {
            YtMusicRepository.reorderPlaylist(
                playlist.playlistId,
                current = original.mapNotNull { it.setVideoId },
                target = reordered.mapNotNull { it.setVideoId },
            ).fold(
                onSuccess = {
                    libraryStale = true
                    _detailStack.value = _detailStack.value.map { page ->
                        if (page.browseId != playlist.browseId || page.songs !is UiState.Success) {
                            page
                        } else {
                            page.copy(songs = UiState.Success(reordered.withArtwork(page.thumbnailUrl)))
                        }
                    }
                    onResult(true)
                },
                onFailure = { onResult(false) },
            )
        }
    }

    fun deletePlaylist(playlist: UserPlaylist) {
        if (!requireSignIn()) return
        viewModelScope.launch {
            YtMusicRepository.deletePlaylist(playlist.playlistId).fold(
                onSuccess = {
                    _playlists.value = _playlists.value
                        .filterNot { it.playlistId == playlist.playlistId }
                    // The card in the library tab, which is the surface the
                    // deletion was almost certainly ordered from — and which the
                    // re-fetch that used to stand in for this left in place; see
                    // [editPlaylistShelf].
                    editPlaylistShelf { items ->
                        items.filterNot { it.browseId == playlist.browseId }
                    }
                    // Its page may be the one open; a deleted playlist has
                    // nothing left to show.
                    _detailStack.value = _detailStack.value
                        .filterNot { it.browseId == playlist.browseId }
                    navigator.onDetailStackShrunk(_detailStack.value.size)
                    libraryStale = true
                },
                onFailure = {},
            )
        }
    }

    /**
     * Whether [browseId] is a playlist this account can be asked to edit.
     *
     * Only ever yes for a playlist [playlistOwned] has confirmed the account
     * made. "In this account's library" is not the same thing and cannot stand
     * in for it: `FEmusic_liked_playlists` lists a playlist saved from someone
     * else in exactly the shape it lists one this account created, so a lookup
     * in [playlists] alone called a stranger's playlist editable and the menus
     * offered Rename and Delete on it — neither of which YouTube would have
     * honoured.
     *
     * Strict rather than permissive-until-proven, so that every surface gives
     * the same answer for the same playlist. The permissive version was right on
     * a playlist's own page — where the page load supplies the answer — and
     * wrong on a card until that page had been opened once, which is a menu that
     * changes its mind about what a playlist is depending on where it is held.
     */
    fun editablePlaylist(browseId: String?): UserPlaylist? {
        if (browseId == null || _playlistOwned.value[browseId] != true) return null
        return _playlists.value.firstOrNull { it.browseId == browseId }
    }

    /**
     * Which playlists in this account's library the account actually made, by
     * browse id — see
     * [com.music.audify.data.innertube.InnertubeParser.parsePlaylistOwned].
     * An id absent from the map is one nothing has asked about yet, which is not
     * the same as a no.
     *
     * Observable, because the answer routinely arrives after whatever wanted it
     * is already on screen: a card's menu opens with nothing fetched, and the
     * rows that depend on this appear as [resolvePlaylistOwnership] answers.
     */
    private val _playlistOwned = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val playlistOwned: StateFlow<Map<String, Boolean>> = _playlistOwned.asStateFlow()

    /**
     * Finds out who made the playlist at [browseId], if it isn't already known.
     *
     * Only the playlist's own page states this, so a surface that has no page —
     * a card in the library, a search result — has to ask for one. Which is why
     * this is on demand rather than swept up front: the alternative is a request
     * per playlist every time the library loads, for a question most of them
     * will never be asked.
     *
     * Silent about anything that isn't a playlist in this account's library.
     * Nothing else can be renamed or deleted whatever the answer, so asking
     * would be a request spent to rule out what was never on offer.
     */
    fun resolvePlaylistOwnership(browseId: String?) {
        if (!_signedIn.value || browseId == null) return
        // Audify Smart Playlists are rule-backed local collections, never
        // YouTube playlists. Do not issue ownership lookups for local ids.
        if (browseId.startsWith("local:") || browseId.startsWith("audify-smart:")) return
        if (browseId in _playlistOwned.value || browseId in ownershipInFlight) return
        if (_playlists.value.none { it.browseId == browseId }) return
        ownershipInFlight += browseId
        viewModelScope.launch {
            YtMusicRepository.playlistOwned(browseId).onSuccess { owned ->
                if (owned != null) setPlaylistOwned(browseId, owned)
            }
            // Released either way. A failed lookup that stayed marked would
            // never be retried, leaving Rename off the user's own playlist for
            // the rest of the session over one dropped request.
            ownershipInFlight -= browseId
        }
    }

    /** Guards against a second lookup while the first is still out. */
    private val ownershipInFlight = mutableSetOf<String>()

    private fun setPlaylistOwned(browseId: String, owned: Boolean) {
        _playlistOwned.value = _playlistOwned.value + (browseId to owned)
    }


    /**
     * Guards every account write. All of them are signed-in-only, and the UI
     * hides them for guests — this is the backstop for a session that expired
     * between the menu opening and the tap.
     */
    private fun requireSignIn(): Boolean = _signedIn.value

    /**
     * Whether the library needs re-fetching. Set by every write above and
     * acted on when the tab is next opened, for the same reason [homeStale]
     * exists: rearranging a page under whoever is reading it is worse than
     * showing it a moment out of date.
     */
    private var libraryStale = false
    private var libraryRequested = false

    /** Call when the library tab becomes visible. */
    fun onLibraryShown() {
        if (!libraryRequested) loadLibrary()
        loadPlaylists()
        if (!libraryStale) return
        libraryStale = false
        if (_library.value is UiState.Success) refresh(Feed.LIBRARY)
    }

    init {
        startSearchPipeline()
        startSuggestPipeline()
        startTypeaheadMediaPipeline()
        loadHome()
        if (_signedIn.value) warmLikedMusicState()
        viewModelScope.launch {
            var wasOnline = NetworkConnectivity.status.value.isOnline
            NetworkConnectivity.status.collect { status ->
                val restored = shouldRecoverOnNetworkTransition(wasOnline, status.isOnline)
                wasOnline = status.isOnline
                if (!status.isOnline) {
                    // Artwork enrichment is expendable; stop its fan-out when
                    // the route disappears. The last persisted artwork remains.
                    moodArtworkJob?.cancel()
                    addonSearchJob?.cancel()
                    homeRecentsRecoveryPending = true
                    homeRecentsJob?.cancel()
                    networkRecoveryJob?.cancel()
                } else if (restored) {
                    if (_signedIn.value) loadPlaylists()
                    if (_signedIn.value && !AppSettings.hideHomeRecents.value && homeRecentsRecoveryPending) {
                        homeRecentsRecoveryPending = false
                        loadHomeRecents(listenerKey(), homeLoadGeneration.get())
                    }
                    startNetworkRecovery()
                }
            }
        }
        if (_signedIn.value) {
            // Account identity is used by the Home profile surface, but the
            // account endpoint is not needed to render the first feed. Wait
            // until Home has useful content (or an error) before spending a
            // request slot and response-parsing time on the profile.
            viewModelScope.launch {
                withTimeoutOrNull(5_000L) { _home.first { it !is UiState.Loading } }
                loadAccount()
            }
        }
        viewModelScope.launch {
            // drop(1): the current value is just the count so far, not a play.
            PlaybackTracker.registeredPlays.drop(1).collect { homeStale = true }
        }
        viewModelScope.launch {
            BoundedContextRequests.snapshot.collect { snapshot ->
                snapshot?.let(::applyBoundedContextSnapshot)
            }
        }
        viewModelScope.launch {
            AppSettings.hideExplicitContent.drop(1).collect { hide ->
                // Re-fetch every active feed when the filter changes. The
                // request path below also filters newly-arriving results.
                loadHome()
                if (searchSubmitted && _query.value.isNotBlank()) runSearch()
                if (_signedIn.value) {
                    loadHistory()
                    if (libraryRequested) loadLibrary(force = true)
                }
            }
        }
        viewModelScope.launch {
            AppSettings.filterNonMusicAudio.drop(1).collect {
                if (_detailStack.value.any { page -> page.browseId == "local:all" }) {
                    reloadLocalDetail("local:all")
                }
            }
        }
        viewModelScope.launch {
            // Emptied from Settings while the folder sits open underneath.
            AudioCache.contentsChanged.drop(1).collect {
                if (_detailStack.value.any { page -> page.browseId == CACHE_FOLDER_BROWSE_ID }) {
                    reloadLocalDetail(CACHE_FOLDER_BROWSE_ID)
                }
            }
        }
        viewModelScope.launch {
            AppSettings.webdavUrl.drop(1).collect {
                reloadRemoteDetail(com.music.audify.data.webdav.WebDavConfig.BROWSE_ID)
            }
        }
        viewModelScope.launch {
            // A hidden row is never fetched; turning it back on fetches it then.
            AppSettings.hideHomeRecents.drop(1).collect { hidden ->
                if (!hidden) loadHomeRecents(listenerKey(), homeLoadGeneration.get())
            }
        }
        viewModelScope.launch {
            combine(
                AppSettings.smbHost,
                AppSettings.smbShare,
                AppSettings.smbBasePath,
                AppSettings.smbUsername,
                AppSettings.smbPassword,
            ) { fields -> fields.toList() }
                .drop(1)
                .debounce(300)
                .collect { reloadRemoteDetail(com.music.audify.data.smb.SmbConfig.BROWSE_ID) }
        }
        viewModelScope.launch {
            // A leftover APK only means "Install Now" for the session that
            // downloaded it — see AppUpdateChecker.clearCache.
            AppUpdateChecker.clearCache(getApplication())
            // Beta builds are opt-in. When enabled, fetch the newest published
            // pre-release and cache its APK in the background; installation
            // remains an explicit action in the updater UI.
            if (AppSettings.betaUpdatesEnabled.value && AppSettings.downloadsAllowedNow) {
                if (AppUpdateChecker.check(includePrerelease = true) == true) {
                    AppUpdateChecker.downloadApk(getApplication())
                }
            }
        }
    }

    /**
     * Revisit only remote sections that actually failed while disconnected.
     * Successful pages stay untouched, local folders and playback are excluded,
     * and each existing loader retains its own request de-duplication rules.
     */
    private fun startNetworkRecovery() {
        networkRecoveryJob?.cancel()
        networkRecoveryJob = viewModelScope.launch {
            // A single immediate recovery, then bounded exponential backoff.
            // A new disconnect cancels the delay loop; a new reconnect starts
            // a fresh sequence. No retry loop can live for the whole session.
            repeat(NETWORK_RECOVERY_MAX_ATTEMPTS) { attempt ->
                if (!NetworkConnectivity.status.value.isOnline) return@launch
                recoverFailedOnlineSections(retrySearch = true)
                if (!hasFailedOnlineSections()) return@launch
                if (attempt < NETWORK_RECOVERY_MAX_ATTEMPTS - 1) kotlinx.coroutines.delay(networkRetryDelayMs(attempt))
            }
        }
    }

    private fun hasFailedOnlineSections(): Boolean =
        _home.value.isRetryableError() ||
            _explore.value.isRetryableError() ||
            _exploreCharts.value.isRetryableError() ||
            (_signedIn.value && (_library.value.isRetryableError() || _history.value.isRetryableError())) ||
            (searchSubmitted && _results.value.isRetryableError()) ||
            (_detailStack.value.lastOrNull()?.let(::isRetryableRemoteDetail) == true)

    private suspend fun recoverFailedOnlineSections(retrySearch: Boolean) {
        // Home also owns the source metadata used to keep hidden-playlist cards
        // current. Refresh it on reconnection only when such cards exist.
        if (_home.value.isRetryableError() || AppSettings.hiddenHomePlaylists.value.isNotEmpty()) {
            refresh(Feed.HOME)?.join()
        }
        if (_explore.value.isRetryableError() || _exploreCharts.value.isRetryableError()) refresh(Feed.EXPLORE)?.join()
        else (_explore.value as? UiState.Success)?.data?.let(::loadMoodGenreArtwork)
        if (_signedIn.value && _library.value.isRetryableError()) refresh(Feed.LIBRARY)?.join()
        if (_signedIn.value && _history.value.isRetryableError()) {
            loadHistory()
            historyLoadJob?.join()
        }
        if (retrySearch && searchSubmitted && _results.value.isRetryableError() && _query.value.isNotBlank()) {
            runSearch()
            withTimeoutOrNull(25_000L) {
                _results.first { state -> state is UiState.Success || (state as? UiState.Error)?.retryable == false }
            }
        }
        if (searchSubmitted && _searchSource.value == SearchSource.ADDONS &&
            _addonResults.value is UiState.Loading && _query.value.isNotBlank()
        ) runAddonSearch(_query.value)

        // Retry only the currently open remote detail page if it has no usable
        // content. Local, downloaded, Spotify and WebDAV pages are not forced online.
        val page = _detailStack.value.lastOrNull() ?: return
        if (isRetryableRemoteDetail(page)) {
            openDetail(
                browseId = page.browseId,
                title = page.title,
                subtitle = page.subtitle,
                thumbnailUrl = page.thumbnailUrl,
                type = page.type,
                mix = page.mix,
                replaceExisting = true,
            )
        }
    }

    private fun isRetryableRemoteDetail(page: DetailPage): Boolean =
        page.songs.isRetryableError() &&
            !page.browseId.startsWith("local:") &&
            !page.browseId.startsWith(SPOTIFY_PAGE_PREFIX) &&
            !page.browseId.startsWith(SPOTIFY_ALBUM_PREFIX) &&
            !page.browseId.startsWith(SPOTIFY_ARTIST_PREFIX) &&
            !page.browseId.startsWith(SPOTIFY_CATEGORY_PREFIX) &&
            page.browseId != com.music.audify.data.webdav.WebDavConfig.BROWSE_ID &&
            page.browseId != com.music.audify.data.smb.SmbConfig.BROWSE_ID

    private fun UiState<*>?.isRetryableError(): Boolean =
        (this as? UiState.Error)?.retryable == true

    /**
     * Whether a play has been registered since the home feed was last fetched.
     *
     * The feed leads with listening history, so it's out of date the moment a
     * track starts — but re-fetching there would rearrange the page under
     * whoever is reading it, and the tab is usually in the background anyway.
     * It's re-fetched when the tab is next opened instead.
     */
    private var homeStale = false

    /** Call when the home tab becomes visible. */
    fun onHomeShown() {
        if (!homeStale) return
        homeStale = false
        // A first load already in flight will pick the new play up by itself.
        if (_home.value is UiState.Success) refreshHomeRecents()
    }

    /**
     * Re-fetches only the Recents shelf, swapping it in place. The rest of
     * Home stays exactly as it was, so a shelf someone was eyeing doesn't
     * vanish because a track started playing.
     */
    private fun refreshHomeRecents() {
        if (!_signedIn.value) return
        val identity = listenerKey()
        val generation = homeLoadGeneration.get()
        viewModelScope.launch {
            YtMusicRepository.homeRecentlyPlayed().onSuccess { shelf ->
                // A full load that started meanwhile fetches Recents itself.
                if (!isCurrentHomeLoad(identity, generation)) return@onSuccess
                shelf?.let { publishHomeShelves(listOf(it), prepend = true) }
            }
        }
    }

    private fun loadAccount() {
        val identity = listenerKey()
        viewModelScope.launch {
            val account = YtMusicRepository.account().getOrNull()
            if (identity != listenerKey()) return@launch
            _account.value = account
            // A channel picked in the in-app browser arrives as ids and nothing
            // else — the page's `ytcfg` never says what the channel is called.
            // The account menu, asked *as* that channel, answers with its name,
            // which is what the settings row needs to show.
            if (account != null && _selectedChannelKey.value != null) {
                _selectedChannelName.value = account.name
                val accountId = _activeAccountId.value
                val profileId = _activeProfileId.value
                val session = accountId?.let { id -> authStore.sessions.firstOrNull { it.accountId == id } }
                val updated = session?.let { saved -> saved.copy(
                    name = account.name, email = account.email,
                    profiles = saved.profiles.map { profile ->
                        if (profile.profileId == profileId) profile.copy(
                            name = account.name, handle = account.email, avatar = account.thumbnailUrl,
                        ) else profile
                    },
                ) }
                if (updated != null) {
                    authStore.upsertSession(updated, activate = false)
                    _googleAccounts.value = authStore.sessions
                }
            }
        }
    }

    /**
     * A feed that can be pulled down to refresh. Tracked per feed rather than
     * as one flag: a pull on Library while Home is still refreshing in the
     * background shouldn't leave the wrong tab showing a loader.
     */
    enum class Feed { HOME, EXPLORE, LIBRARY }

    private val _refreshing = MutableStateFlow(emptySet<Feed>())
    val refreshing: StateFlow<Set<Feed>> = _refreshing.asStateFlow()

    /**
     * Re-fetches [feed] in place. Unlike the `load*` entry points this leaves
     * the current content on screen rather than dropping back to the loading
     * state — a refresh that swapped the page for a spinner would be a worse
     * experience than the stale content it replaces.
     */
    fun refresh(feed: Feed): Job? {
        if (feed in _refreshing.value) return null
        if (feed == Feed.LIBRARY && !_signedIn.value) return null
        val identity = listenerKey()
        _refreshing.value = _refreshing.value + feed
        return viewModelScope.launch {
            try {
                when (feed) {
                    Feed.HOME -> refreshHome(identity)
                    Feed.EXPLORE -> fetchExplore()
                    Feed.LIBRARY -> fetchLibrary(identity)
                }
            } finally {
                _refreshing.value = _refreshing.value - feed
            }
        }
    }

    fun loadExplore() {
        exploreRequested = true
        _explore.value = UiState.Loading
        // Charts yang sudah diambil lebih awal (lihat prefetchExploreCharts) dipakai apa adanya.
        val chartsReady = _exploreCharts.value is UiState.Success
        if (!chartsReady) _exploreCharts.value = UiState.Loading
        viewModelScope.launch { fetchExplore(fetchCharts = !chartsReady) }
    }

    private var exploreChartsJob: kotlinx.coroutines.Job? = null

    /** Satu pengambilan charts pada satu waktu, baik dari prefetch maupun dari tab. */
    private fun startExploreCharts() {
        if (exploreChartsJob?.isActive == true) return
        exploreChartsJob = viewModelScope.launch { fetchExploreCharts() }
    }

    /**
     * Dipanggil sesaat setelah peluncuran: hanya charts New, tanpa grid mood dan
     * puluhan request artwork-nya, supaya tidak bersaing dengan Home.
     */
    fun prefetchExploreCharts() {
        if (exploreRequested || AppSettings.dataSaverActive) return
        startExploreCharts()
    }

    private var exploreRequested = false

    /** Call when the Explore tab becomes visible; loads it the first time. */
    fun onExploreShown() {
        if (!exploreRequested) loadExplore()
    }

    /** Explore's charts shelves. A failed refresh keeps what is already on the page. */
    private suspend fun fetchExploreCharts() {
        if (_exploreCharts.value !is UiState.Success) {
            val cached = readCatalogCache("explore-charts", EXPLORE_CACHE_TTL_MS)
            val shelves = cached?.let { CatalogCacheCodec.readShelves(it.payload) }.orEmpty()
            if (shelves.isNotEmpty()) _exploreCharts.value = UiState.Success(shelves)
        }
        if (!NetworkConnectivity.status.value.isOnline) {
            if (_exploreCharts.value !is UiState.Success) {
                _exploreCharts.value = UiState.Error(text(R.string.no_internet_connection), retryable = true)
            }
            return
        }
        YtMusicRepository.exploreCharts()
            .onSuccess { shelves ->
                val usable = shelves.filter { it.items.isNotEmpty() }
                _exploreCharts.value = if (usable.isEmpty()) {
                    UiState.Error(text(R.string.nothing_to_explore), retryable = false)
                } else {
                    persistCatalogCache("explore-charts", CatalogCacheCodec.shelves(usable))
                    UiState.Success(usable)
                }
            }
            .onFailure {
                if (_exploreCharts.value !is UiState.Success) {
                    _exploreCharts.value = it.toUiError()
                    scheduleNetworkRetry(it)
                }
            }
    }

    private suspend fun fetchExplore(fetchCharts: Boolean = true) {
        if (fetchCharts) startExploreCharts()
        loadMoodArtworkFromDisk()
        if (_explore.value !is UiState.Success) {
            val cached = readCatalogCache("explore", EXPLORE_CACHE_TTL_MS)
            val sections = cached?.let { CatalogCacheCodec.readMoods(it.payload) }.orEmpty()
            if (sections.isNotEmpty()) _explore.value = UiState.Success(withCachedArtwork(sections))
        }
        if (!NetworkConnectivity.status.value.isOnline) {
            if (_explore.value !is UiState.Success) {
                _explore.value = UiState.Error(text(R.string.no_internet_connection), retryable = true)
            }
            return
        }
        val state = YtMusicRepository.moodAndGenres().fold(
            onSuccess = { sections ->
                if (sections.isEmpty()) {
                    UiState.Error(text(R.string.nothing_to_explore), retryable = false)
                } else {
                    // Artwork yang sudah pernah dimuat langsung dipakai, jadi
                    // refresh tidak mengosongkan grid lalu mengulang puluhan request.
                    persistCatalogCache("explore", CatalogCacheCodec.moods(sections))
                    UiState.Success(withCachedArtwork(sections))
                }
            },
            onFailure = {
                if (_explore.value is UiState.Success) _explore.value
                else it.toUiError()
            },
        )
        _explore.value = state
        if (state is UiState.Error && state.retryable) scheduleNetworkRetry(IllegalStateException(state.message))
        (state as? UiState.Success)?.data?.let(::loadMoodGenreArtwork)
    }

    /**
     * Category buttons do not carry thumbnails themselves. Resolve a small
     * number at a time from the shelves they open, so the grid gains real art
     * without saturating the browse client or delaying the category list.
     */
    private val moodArtworkCache = HashMap<String, String>()
    private var moodArtworkJob: kotlinx.coroutines.Job? = null
    private var moodArtworkLoaded = false

    private fun moodArtworkFile() = File(getApplication<Application>().filesDir, MOOD_ARTWORK_FILE)

    /**
     * Membaca peta artwork dari disk sekali per proses, supaya buka Explore
     * setelah app dimatikan langsung menampilkan gambar tanpa puluhan request.
     * Berkas yang lebih tua dari seminggu diabaikan dan dibangun ulang.
     */
    private suspend fun loadMoodArtworkFromDisk() {
        if (moodArtworkLoaded) return
        moodArtworkLoaded = true
        val stored = withContext(Dispatchers.IO) {
            runCatching {
                val file = moodArtworkFile()
                if (!file.exists() || System.currentTimeMillis() - file.lastModified() > MOOD_ARTWORK_MAX_AGE_MS) {
                    emptyMap()
                } else {
                    file.readLines().mapNotNull { line ->
                        val cut = line.indexOf('\t')
                        if (cut <= 0) null else line.substring(0, cut) to line.substring(cut + 1)
                    }.toMap()
                }
            }.getOrDefault(emptyMap())
        }
        stored.forEach { (key, url) -> moodArtworkCache.putIfAbsent(key, url) }
    }

    private fun saveMoodArtworkToDisk() {
        val snapshot = HashMap(moodArtworkCache)
        if (snapshot.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = moodArtworkFile()
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(snapshot.entries.joinToString("\n") { "${it.key}\t${it.value}" })
                if (!tmp.renameTo(file)) tmp.delete()
            }
        }
    }

    private fun moodKey(item: MoodGenre) = "${item.browseId}|${item.params}"

    private fun withCachedArtwork(sections: List<MoodGenreSection>): List<MoodGenreSection> =
        if (moodArtworkCache.isEmpty()) {
            sections
        } else {
            sections.map { section ->
                section.copy(items = section.items.map { item ->
                    moodArtworkCache[moodKey(item)]?.let { item.copy(thumbnailUrl = it) } ?: item
                })
            }
        }

    private fun loadMoodGenreArtwork(sections: List<MoodGenreSection>) {
        // Refresh baru menggantikan pemuatan lama, bukan menumpuk di atasnya.
        moodArtworkJob?.cancel()
        val missing = sections.flatMap(MoodGenreSection::items).filter { moodKey(it) !in moodArtworkCache }
        if (missing.isEmpty()) return
        moodArtworkJob = viewModelScope.launch {
            // Biarkan tab selesai masuk / loader refresh selesai dulu.
            kotlinx.coroutines.delay(500)
            val limiter = Semaphore(2)
            val pending = HashMap<String, String>()
            // Satu pembaruan state untuk banyak hasil, bukan satu per hasil:
            // tiap pembaruan membangun ulang seluruh grid dan recompose.
            fun flush() {
                if (pending.isEmpty()) return
                val batch = HashMap(pending)
                pending.clear()
                val current = (_explore.value as? UiState.Success)?.data ?: return
                _explore.value = UiState.Success(current.map { section ->
                    section.copy(items = section.items.map { currentItem ->
                        batch[moodKey(currentItem)]?.let { currentItem.copy(thumbnailUrl = it) } ?: currentItem
                    })
                })
            }
            coroutineScope {
                missing.forEach { item ->
                    launch {
                        val artwork = limiter.withPermit {
                            YtMusicRepository.moodGenreArtwork(item.browseId, item.params).getOrNull()
                        } ?: return@launch
                        moodArtworkCache[moodKey(item)] = artwork
                        pending[moodKey(item)] = artwork
                        if (pending.size >= 8) flush()
                    }
                }
            }
            flush()
            saveMoodArtworkToDisk()
        }
    }

    fun openMoodGenre(item: MoodGenre) {
        _selectedMoodGenre.value = item
        _moodGenreShelves.value = UiState.Loading
        viewModelScope.launch {
            _moodGenreShelves.value = YtMusicRepository.moodGenreShelves(item.browseId, item.params).fold(
                onSuccess = { shelves ->
                    if (shelves.isEmpty()) UiState.Error(text(R.string.nothing_to_explore), retryable = false)
                    else UiState.Success(shelves)
                },
                onFailure = { it.toUiError() },
            )
        }
    }

    fun closeMoodGenre(): Boolean {
        if (_selectedMoodGenre.value == null) return false
        _selectedMoodGenre.value = null
        return true
    }

    /** Tapping a tab should leave any pushed page behind. */
    fun clearDetail() {
        fillInJobs.values.forEach { it.cancel() }
        fillInJobs.clear()
        if (_detailStack.value.isNotEmpty()) _detailStack.value = emptyList()
        navigator.onDetailStackShrunk(0)
    }

    fun loadHome() {
        val identity = listenerKey()
        val generation = homeLoadGeneration.incrementAndGet()
        homePagingGeneration.incrementAndGet()
        // Re-entering Home, retrying a request, or rebuilding the feed must not
        // reshuffle shelves that were already shown. Keep the same seed and do
        // not push previously visible tracks to the back on an automatic load.
        homeSessionSeed = homeVariationSeed
        homePreviousSessionVideoIds.clear()
        homeSeenVideoIds.clear()
        homeSeenContinuationTokens.clear()
        val spotifyHome = AppSettings.homeProvider.value == com.music.audify.data.settings.HomeProvider.SPOTIFY
        spotifyHomePendingShelves = emptyList()
        if (spotifyHome) {
            val cached = SpotifyHomeSource.cached()
            if (cached != null) {
                _homeHeader.value = cached.header
                publishSpotifyHomeShelves(cached.shelves)
            } else {
                _home.value = UiState.Loading
            }
        } else {
            _home.value = UiState.Loading
        }
        if (!spotifyHome) _homeHeader.value = HomeHeader()
        homeCacheHydrationJob?.cancel()
        homeCacheHydrationJob = if (spotifyHome) null else viewModelScope.launch(Dispatchers.IO) {
            val cached = catalogCache.read(catalogCacheAccount(), "home", HOME_CACHE_TTL_MS)
            val hydrated = cached?.let { entry ->
                withContext(Dispatchers.Default) {
                    val shelves = filterExplicitHomeShelves(CatalogCacheCodec.readShelves(entry.payload))
                    Triple(
                        shelves,
                        shelves.map { it.title.lowercase(Locale.ROOT) },
                        shelves.asSequence().flatMap { it.items.asSequence() }
                            .mapNotNull { it.videoId }.toSet(),
                    )
                }
            }
            withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                if (identity == listenerKey() && generation == homeLoadGeneration.get() &&
                    _home.value is UiState.Loading && cached != null
                ) {
                    val (shelves, titles, videoIds) = hydrated ?: return@withContext
                    if (shelves.isNotEmpty()) {
                        homeSeenTitles.clear()
                        homeSeenTitles.addAll(titles)
                        homeSeenVideoIds.clear()
                        homeSeenVideoIds.addAll(videoIds)
                        _home.value = UiState.Success(shelves)
                    }
                }
            }
        }
        homeContinuation = null
        homeSeenTitles.clear()
        if (!NetworkConnectivity.status.value.isOnline) {
            // Let disk hydration publish first. Starting remote Home requests
            // while disconnected can win the race and replace a usable cache
            // with an error before the cache reader gets to the main thread.
            viewModelScope.launch {
                homeCacheHydrationJob?.join()
                if (identity != listenerKey() || generation != homeLoadGeneration.get()) return@launch
                if (_home.value is UiState.Loading) {
                    _home.value = UiState.Error(text(R.string.no_internet_connection), retryable = true)
                }
                _homePendingShelves.value = 0
                _homeLoadingMore.value = false
                _homeRecentlyPlayedLoading.value = false
                if (_signedIn.value && !AppSettings.hideHomeRecents.value) {
                    loadHomeRecents(identity, generation)
                }
            }
            return
        }
        _homeLoadingMore.value = false
        _homeRecentlyPlayedLoading.value = _signedIn.value && !AppSettings.hideHomeRecents.value
        if (spotifyHome) {
            _homeRecentlyPlayedLoading.value = false
            _homePendingShelves.value = 1
            viewModelScope.launch {
                try {
                    val result = SpotifyHomeSource.load()
                    if (isCurrentHomeLoad(identity, generation)) {
                        _homeHeader.value = result.header
                        homeContinuation = null
                        homeSeenTitles.clear()
                        homeSeenVideoIds.clear()
                        val visible = filterExplicitHomeShelves(result.shelves)
                        if (visible.isEmpty() && result.header.shortcuts.isEmpty()) {
                            _home.value = UiState.Error("Spotify returned no Home shelves. Refresh or switch the catalogue to YouTube Music.")
                        } else {
                            // Spotify has already curated and ordered these
                            // shelves. Do not run YouTube's track dedupe or
                            // recommendation shuffling over its collection cards.
                            publishSpotifyHomeShelves(visible)
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    if (isCurrentHomeLoad(identity, generation)) {
                        // Keep the last good Spotify feed on screen when a
                        // background refresh fails; a transient 429 or expired
                        // session must not turn a populated Home into a blank page.
                        if (_home.value !is UiState.Success) {
                            _home.value = UiState.Error(error.message ?: "Spotify Home could not be loaded.")
                        } else {
                            Log.w("SpotifyHome", "Keeping cached Home after refresh failure: ${error.message}", error)
                        }
                    }
                } finally {
                    homeShelfRequestSettled(identity, generation)
                }
            }
            return
        }
        // The core feed plus one browse per supplement. Recently played is left
        // out: it has its own skeleton at the head of the page rather than the
        // one at the tail.
        _homePendingShelves.value = 1 + YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.size
        viewModelScope.launch {
            val coreFeed = launch {
                try {
                    // Cache hydration is opportunistic, never a prerequisite
                    // for the network feed. If storage is slow, the primary
                    // request must still start immediately; the hydration job
                    // already checks that Home is Loading before publishing.
                    if (!isCurrentHomeLoad(identity, generation)) return@launch
                    val primary = YtMusicRepository.home().getOrNull()
                    if (!isCurrentHomeLoad(identity, generation)) return@launch
                    if (primary == null || (primary.shelves.isEmpty() && primary.continuation == null)) {
                        YtMusicRepository.homeFallback("${YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX}0")
                            .onSuccess { feed ->
                                if (!isCurrentHomeLoad(identity, generation)) return@onSuccess
                                homeContinuation = feed.continuation
                                if (feed.shelves.isNotEmpty()) publishHomeShelves(feed.shelves, prioritize = true)
                                else _home.value = UiState.Success(emptyList())
                            }
                            .onFailure { failure ->
                                if (isCurrentHomeLoad(identity, generation) && _home.value !is UiState.Success) {
                                    _home.value = failure.toUiError()
                                    scheduleNetworkRetry(failure)
                                }
                            }
                    } else {
                        homeContinuation = initialHomeContinuation(
                            primary.continuation,
                            YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX,
                        )
                        if (primary.shelves.isNotEmpty()) publishHomeShelves(primary.shelves, prioritize = true)
                        else _home.value = UiState.Success(emptyList())
                    }
                } finally {
                    homeShelfRequestSettled(identity, generation)
                }
            }
            launch {
                coreFeed.join()
                // The core Home feed is the first useful remote content on a
                // cold launch. Do not let optional shelves compete with it for
                // network, JSON parsing, and scheduler time. Recents also waits
                // for this first publication: otherwise a fast history request
                // could turn Loading into Success with only one shelf, remove
                // the feed skeleton, and then make the complete feed appear in
                // a second layout pass. Its reserved slot is retained below.
                if (_signedIn.value && !AppSettings.hideHomeRecents.value) {
                    loadHomeRecents(identity, generation)
                }
                // Start the same parallel supplement batch only after the
                // primary feed has been published; retain stable shelf order.
                val supplements = YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.map { browseId ->
                    async { runCatching { YtMusicRepository.homeSupplement(browseId).getOrNull() }.getOrNull() }
                }
                supplements.forEach { request ->
                    try {
                        val shelves = request.await()
                        if (shelves != null && isCurrentHomeLoad(identity, generation)) publishHomeShelves(shelves)
                    } finally {
                        homeShelfRequestSettled(identity, generation)
                    }
                }
            }
        }
    }

    /** Publish only the first Spotify shelf batch; the Home list requests the rest near its end. */
    private fun publishSpotifyHomeShelves(shelves: List<HomeShelf>) {
        val visible = filterExplicitHomeShelves(shelves)
        val firstPage = firstSpotifyHomeShelfPage(visible)
        spotifyHomePendingShelves = visible.drop(firstPage.size)
        _home.value = UiState.Success(firstPage)
    }

    /**
     * Puts the Top Picks row on screen. A row lasts one hour of the clock —
     * 3:00 to 4:00, not sixty minutes from whenever it was first built — and
     * the first open in a new hour builds the next one. Until that's ready the
     * last row stays up, so Home never waits on it; within the hour an open
     * makes no requests for it at all. [rebuild] builds one regardless.
     */
    private fun loadTopPicks(identity: String?, rebuild: Boolean) {
        topPicksJob?.cancel()
        val file = File(getApplication<Application>().filesDir, TOP_PICKS_FILE)
        val slot = topPicksSlot()
        topPicksJob = viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()?.let(TopPicks::decode)
            }?.takeIf { it.listener == identity && it.picks.isNotEmpty() }
            stored?.let { AppleArtistPhotos.seed(it.photos) }
            if (stored != null) {
                _topPicks.value = stored.picks
                topPicksSlotShown = stored.day
            } else if (!rebuild) {
                _topPicks.value = null
            }
            if (!rebuild && stored?.day == slot) {
                _topPicksLoading.value = false
                return@launch
            }
            _topPicksLoading.value = _topPicks.value == null
            val picks = buildTopPicks()?.takeIf { it.isNotEmpty() }
            if (identity != listenerKey()) return@launch
            _topPicksLoading.value = false
            if (picks == null) {
                if (_topPicks.value == null) _topPicks.value = emptyList()
                return@launch
            }
            _topPicks.value = picks
            topPicksSlotShown = slot
            withContext(Dispatchers.IO) {
                runCatching {
                    file.writeText(TopPicks.encode(TopPicks.Stored(identity, slot, picks, AppleArtistPhotos.snapshot())))
                }
            }
        }
    }

    /** Fetches the account's Recents row and puts it at the head of Home. Signed-in only. */
    private fun loadHomeRecents(identity: String?, generation: Long) {
        if (!_signedIn.value) return
        _homeRecentlyPlayedLoading.value = true
        homeRecentsJob?.cancel()
        homeRecentsJob = viewModelScope.launch {
            val accountKey = catalogCacheAccount()
            val cached = readCatalogCache(accountKey, "home-recently-played", HOME_RECENTS_CACHE_TTL_MS)
                ?.let { CatalogCacheCodec.readShelves(it.payload).firstOrNull() }
            if (cached != null && isCurrentHomeLoad(identity, generation)) {
                publishHomeShelves(listOf(cached), prepend = true)
                _homeRecentlyPlayedLoading.value = false
            }
            if (!NetworkConnectivity.status.value.isOnline) {
                _homeRecentlyPlayedLoading.value = false
                return@launch
            }
            YtMusicRepository.homeRecentlyPlayed()
                .onSuccess { shelf ->
                    if (isCurrentHomeLoad(identity, generation)) {
                        _homeRecentlyPlayedLoading.value = false
                        shelf?.let {
                            persistCatalogCache(accountKey, "home-recently-played", CatalogCacheCodec.shelves(listOf(it)))
                            publishHomeShelves(listOf(it), prepend = true)
                        }
                    }
                }
                .onFailure {
                    if (isCurrentHomeLoad(identity, generation)) _homeRecentlyPlayedLoading.value = false
                }
        }
    }

    /** The hour the row on screen was built in, e.g. `2026-10-21T15`. */
    private var topPicksSlotShown: String? = null

    /**
     * Called when the app comes back to the foreground: if the clock has
     * crossed into a new hour since the row on screen was built, build the
     * next one. A no-op otherwise, and while one is building.
     */
    fun refreshTopPicksIfStale() {
        if (AppSettings.hideHomeTopPicks.value) return
        if (topPicksJob?.isActive == true) return
        if (topPicksSlotShown == null || topPicksSlotShown == topPicksSlot()) return
        loadTopPicks(listenerKey(), rebuild = false)
    }

    /** Which hour of the clock [now] falls in: the date and the hour, 00 to 23. */
    private fun topPicksSlot(now: LocalDateTime = LocalDateTime.now()): String =
        "${now.toLocalDate()}T%02d".format(now.hour)

    private suspend fun buildTopPicks(): List<TopPick>? {
        // Home's first page may already hold the account's mixes; give it a
        // moment to land so the builder reads them off it instead of asking.
        val shelves = withTimeoutOrNull(8_000L) { _home.first { it !is UiState.Loading } }
            .let { (it as? UiState.Success)?.data.orEmpty() }
        return try {
            TopPicks.build(shelves, localTaste())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Audify", "topPicks failed: ${e.message}")
            null
        }
    }

    /** This app's own Replay chart for the month — Top Picks' second opinion, and all it has signed out. */
    private suspend fun localTaste(): TopPicks.LocalTaste {
        val month = runCatching { ListeningStats.summary(ReplayPeriod.THIS_MONTH) }.getOrNull()
            ?: return TopPicks.LocalTaste()
        return TopPicks.LocalTaste(
            artists = month.artists.take(10).map { ArtistRef(name = it.title, browseId = it.browseId) },
            songs = month.songs.take(5).map { it.song },
            genres = month.genres.take(3).map { it.title },
            topSongs = runCatching { ListeningStats.summary(ReplayPeriod.ALL_TIME) }
                .getOrNull()?.songs.orEmpty().take(30).map { it.song },
        )
    }

    /**
     * One of the parallel first-page requests has finished. Ignored once a newer
     * load has taken over, which has already reset the count for its own fan-out.
     */
    private fun homeShelfRequestSettled(identity: String?, generation: Long) {
        if (!isCurrentHomeLoad(identity, generation)) return
        _homePendingShelves.value = (_homePendingShelves.value - 1).coerceAtLeast(0)
    }

    private fun isCurrentHomeLoad(identity: String?, generation: Long) =
        identity == listenerKey() && generation == homeLoadGeneration.get()

    private suspend fun publishHomeShelves(
        shelves: List<HomeShelf>,
        prepend: Boolean = false,
        prioritize: Boolean = false,
    ) {
        // Filtering, seeded shuffling, artist diversification and freshness
        // ordering are CPU work. Keep them off the Main dispatcher used by
        // viewModelScope so incoming shelves do not compete with frame work.
        val sessionSeed = homeSessionSeed
        val previousSessionIds = homePreviousSessionVideoIds.toSet()
        val freshnessOrderedShelves = withContext(Dispatchers.Default) {
            val visibleShelves = filterExplicitHomeShelves(shelves)
            val variedShelves = diversifyHomeShelves(varyHomeFeed(visibleShelves, sessionSeed)).map { shelf ->
                diversifyHomeShelf(shelf, sessionSeed xor shelf.title.hashCode().toLong())
            }
            val (history, discovery) = variedShelves.partition { shelf ->
                shelf.title.equals("Recents", ignoreCase = true) ||
                    shelf.title.equals("Recently played", ignoreCase = true)
            }
            history + prioritizeFreshHomeTracks(discovery, previousSessionIds)
        }
        val existing = (_home.value as? UiState.Success)?.data.orEmpty()

        if (prioritize) {
            // The personalised core feed wins over supplementary browse
            // requests even when one of those faster requests arrived first.
            // Keep any dedicated history shelf at the head of the page.
            val existingHistory = existing.filter {
                it.title.equals("Recents", ignoreCase = true) ||
                    it.title.equals("Recently played", ignoreCase = true)
            }
            val historyTitles = existingHistory.map { it.title.lowercase(Locale.ROOT) }.toSet()
            val core = freshnessOrderedShelves.filterNot { it.title.lowercase(Locale.ROOT) in historyTitles }
            val replacing = core.map { it.title.lowercase(Locale.ROOT) }.toSet()
            val supplements = existing.filterNot {
                it.title.equals("Recents", ignoreCase = true) ||
                    it.title.equals("Recently played", ignoreCase = true) ||
                    it.title.lowercase(Locale.ROOT) in replacing
            }
            homeSeenVideoIds.clear()
            val unique = deduplicateHomeTracks(
                mergeDuplicateHomeCredits(existingHistory + core + supplements),
                homeSeenVideoIds,
            )
            homeSeenTitles.clear()
            homeSeenTitles.addAll(unique.map { it.title.lowercase(Locale.ROOT) })
            _home.value = UiState.Success(unique)
            persistCatalogCache("home", CatalogCacheCodec.shelves(unique))
            return
        }

        if (prepend) {
            // YouTube's core home can also contain a stale "Recently played"
            // shelf. The dedicated history endpoint wins and replaces it.
            val replacing = freshnessOrderedShelves.map { it.title.lowercase(Locale.ROOT) }.toSet()
            val combined = freshnessOrderedShelves + existing.filterNot {
                it.title.lowercase(Locale.ROOT) in replacing
            }
            homeSeenVideoIds.clear()
            val unique = deduplicateHomeTracks(mergeDuplicateHomeCredits(combined), homeSeenVideoIds)
            homeSeenTitles.clear()
            homeSeenTitles.addAll(unique.map { it.title.lowercase(Locale.ROOT) })
            _home.value = UiState.Success(unique)
            persistCatalogCache("home", CatalogCacheCodec.shelves(unique))
            return
        }

        val merged = mergeDuplicateHomeCredits(existing + freshnessOrderedShelves)
        val enrichedExisting = merged.take(existing.size)
        val enrichedIncoming = merged.drop(existing.size)
        val candidates = enrichedIncoming.withoutRepeatsOf(enrichedExisting)
            .filterNot { it.title.lowercase(Locale.ROOT) in homeSeenTitles }
        val added = deduplicateHomeTracks(candidates, homeSeenVideoIds)
            .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
        if (added.isNotEmpty() || enrichedExisting != existing) {
            _home.value = UiState.Success(enrichedExisting + added)
            persistCatalogCache("home", CatalogCacheCodec.shelves(enrichedExisting + added))
        }
    }

    /** Add a generated smart playlist to Home as a normal, openable playlist card. */
    fun addSmartPlaylistToHome(title: String, browseId: String, thumbnailUrl: String?) {
        val current = (_home.value as? UiState.Success)?.data ?: return
        val item = ShelfItem(
            title = title,
            subtitle = "Smart playlist",
            thumbnailUrl = thumbnailUrl,
            videoId = null,
            browseId = browseId,
        )
        val shelfTitle = "Smart Playlists"
        val existing = current.firstOrNull { it.title == shelfTitle }
        if (existing?.items?.any {
                it.browseId == browseId && it.title == title && it.thumbnailUrl == thumbnailUrl
            } == true
        ) return
        val updated = if (existing == null) {
            current + HomeShelf(shelfTitle, listOf(item))
        } else {
            current.map { shelf ->
                if (shelf.title == shelfTitle) shelf.copy(items = listOf(item) + shelf.items.filterNot { it.browseId == browseId })
                else shelf
            }
        }
        _home.value = UiState.Success(updated)
    }

    /** Refreshes the core feed without blanking the current Play page first. */
    private suspend fun refreshHome(identity: String?) = coroutineScope {
        val loadGeneration = homeLoadGeneration.get()
        val pagingGeneration = homePagingGeneration.incrementAndGet()
        if (AppSettings.homeProvider.value == com.music.audify.data.settings.HomeProvider.SPOTIFY) {
            val result = SpotifyHomeSource.load()
            if (identity == listenerKey() && loadGeneration == homeLoadGeneration.get() &&
                pagingGeneration == homePagingGeneration.get()
            ) {
                _homeLoadingMore.value = false
                homeContinuation = null
                homeSeenTitles.clear()
                homeSeenVideoIds.clear()
                _homeHeader.value = result.header
                val visible = filterExplicitHomeShelves(result.shelves)
                if (visible.isEmpty() && result.header.shortcuts.isEmpty()) {
                    spotifyHomePendingShelves = emptyList()
                    _home.value = UiState.Error(
                        "Spotify returned no Home shelves. Refresh or switch the catalogue to YouTube Music.",
                    )
                } else {
                    publishSpotifyHomeShelves(visible)
                }
            }
            return@coroutineScope
        }
        spotifyHomePendingShelves = emptyList()
        val refreshSeed = kotlin.random.Random.nextLong() xor homeVariationSeed
        homePreviousSessionVideoIds.clear()
        homePreviousSessionVideoIds.addAll(homeSeenVideoIds)
        homeSessionSeed = refreshSeed
        _homeLoadingMore.value = false
        // Top Picks keeps to its hour; a pull refreshes the feed, not the
        // picks, unless the hour has already turned over.
        val primary = YtMusicRepository.home().getOrNull()
        val useFallback = primary == null || (primary.shelves.isEmpty() && primary.continuation == null)
        val feed = if (useFallback) {
            YtMusicRepository.homeFallback("${YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX}0").getOrNull()
        } else {
            primary
        }
        // The personalised feed is the refresh's critical path. Start optional
        // history and browse requests only after it has returned, matching the
        // cold-load priority and avoiding a burst of competing requests.
        val supplements = if (feed != null) {
            YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.map { browseId ->
                async { YtMusicRepository.homeSupplement(browseId).getOrNull().orEmpty() }
            }
        } else emptyList()
        val recent = if (feed != null && _signedIn.value && !AppSettings.hideHomeRecents.value) {
            async { YtMusicRepository.homeRecentlyPlayed() }
        } else {
            null
        }
        val recentShelf = recent?.await()?.getOrNull()
        val refreshedSupplementShelves = supplements.flatMap { request ->
            runCatching { request.await() }.getOrDefault(emptyList())
        }
        if (identity != listenerKey() || loadGeneration != homeLoadGeneration.get() ||
            pagingGeneration != homePagingGeneration.get() || feed == null
        ) return@coroutineScope

        homeContinuation = if (useFallback) feed.continuation else {
            initialHomeContinuation(feed.continuation, YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX)
        }
        homeSeenTitles.clear()
        homeSeenVideoIds.clear()
        homeSeenContinuationTokens.clear()
        val previousSessionIds = homePreviousSessionVideoIds.toSet()
        val (shelves, seenVideoIds, seenTitles) = withContext(Dispatchers.Default) {
            val refreshedShelves = mergeDuplicateHomeCredits(feed.shelves + refreshedSupplementShelves)
            val varied = diversifyHomeShelves(varyHomeFeed(refreshedShelves, refreshSeed)).map { shelf ->
                diversifyHomeShelf(shelf, refreshSeed xor shelf.title.hashCode().toLong())
            }
            val (history, discovery) = varied.partition { shelf ->
                shelf.title.equals("Recents", ignoreCase = true) ||
                    shelf.title.equals("Recently played", ignoreCase = true)
            }
            val freshnessOrdered = history + prioritizeFreshHomeTracks(discovery, previousSessionIds)
            val localSeenVideoIds = mutableSetOf<String>()
            val localSeenTitles = mutableSetOf<String>()
            val unique = deduplicateHomeTracks(mergeDuplicateHomeCredits(freshnessOrdered), localSeenVideoIds)
                .filter { localSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
            Triple(filterExplicitHomeShelves(unique), localSeenVideoIds, localSeenTitles)
        }
        homeSeenVideoIds.addAll(seenVideoIds)
        homeSeenTitles.addAll(seenTitles)
        _home.value = UiState.Success(shelves)

        // Recents is prepended after the feed settles so its slot stays stable.
        val leadingShelves = listOfNotNull(recentShelf)
        if (leadingShelves.isNotEmpty()) publishHomeShelves(leadingShelves, prepend = true)
    }

    /**
     * Called as the Home list nears its end. A no-op while a page is already
     * in flight, once the feed is exhausted, or before the first page has
     * loaded — [homeContinuation] covers all three by construction.
     */
    fun loadMoreHome() {
        if (AppSettings.homeProvider.value == com.music.audify.data.settings.HomeProvider.SPOTIFY) {
            loadMoreSpotifyHomeShelves()
            return
        }
        val token = homeContinuation ?: return
        if (_homeLoadingMore.value) return
        val identity = listenerKey()
        val pagingGeneration = homePagingGeneration.get()
        _homeLoadingMore.value = true
        viewModelScope.launch {
            try {
                var nextToken: String? = token
                var emptyPages = 0
                while (nextToken != null && emptyPages < HOME_MAX_EMPTY_CONTINUATION_PAGES) {
                    if (identity != listenerKey() || pagingGeneration != homePagingGeneration.get()) break
                    if (!homeSeenContinuationTokens.add(nextToken)) {
                        homeContinuation = if (nextToken.startsWith(YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX)) {
                            null
                        } else {
                            "${YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX}0"
                        }
                        nextToken = homeContinuation
                        if (nextToken != null) {
                            emptyPages++
                            continue
                        } else break
                    }

                    val pageToken = nextToken
                    val isFallback = pageToken.startsWith(YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX)
                    val result = if (isFallback) YtMusicRepository.homeFallback(pageToken)
                    else YtMusicRepository.moreHome(pageToken)
                    val feed = result.getOrNull()
                    if (feed == null) {
                        if (identity == listenerKey() && pagingGeneration == homePagingGeneration.get()) {
                            homeContinuation = if (isFallback) null
                            else "${YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX}0"
                            nextToken = homeContinuation
                        }
                        if (nextToken != null) {
                            emptyPages++
                            continue
                        } else break
                    }
                    if (identity != listenerKey() || pagingGeneration != homePagingGeneration.get()) break

                    val existing = (_home.value as? UiState.Success)?.data.orEmpty()
                    val varied = diversifyHomeShelves(varyHomeFeed(
                        feed.shelves,
                        homeSessionSeed xor pageToken.hashCode().toLong(),
                    )).map { shelf ->
                        diversifyHomeShelf(
                            shelf,
                            homeSessionSeed xor pageToken.hashCode().toLong() xor shelf.title.hashCode().toLong(),
                        )
                    }.let { prioritizeFreshHomeTracks(it, homePreviousSessionVideoIds) }
                    val merged = mergeDuplicateHomeCredits(existing + varied)
                    val enrichedExisting = merged.take(existing.size)
                    val enrichedIncoming = merged.drop(existing.size)
                    val candidates = enrichedIncoming.withoutRepeatsOf(enrichedExisting)
                        .filterNot { it.title.lowercase(Locale.ROOT) in homeSeenTitles }
                    val added = deduplicateHomeTracks(candidates, homeSeenVideoIds)
                        .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
                    val followingToken = feed.continuation?.takeIf {
                        it != pageToken && it !in homeSeenContinuationTokens
                    } ?: if (!isFallback) "${YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX}0" else null
                    homeContinuation = followingToken
                    if (added.isNotEmpty() || enrichedExisting != existing) {
                        _home.value = UiState.Success(enrichedExisting + added)
                    }
                    if (added.isNotEmpty()) break

                    // A continuation page can contain only already displayed
                    // shelves or tracks. Walk a bounded number of pages so a
                    // duplicate-only response cannot kill the feed.
                    emptyPages++
                    nextToken = followingToken
                }
                if (identity == listenerKey() && pagingGeneration == homePagingGeneration.get() &&
                    emptyPages == HOME_MAX_EMPTY_CONTINUATION_PAGES && nextToken != null &&
                    (_home.value as? UiState.Success)?.data.orEmpty().isNotEmpty()
                ) {
                    homeContinuation = continueHomeAfterEmptyPages(
                        nextToken,
                        YtMusicRepository.HOME_FALLBACK_TOKEN_PREFIX,
                    )
                }
            } finally {
                if (identity == listenerKey() && pagingGeneration == homePagingGeneration.get()) {
                    _homeLoadingMore.value = false
                }
            }
        }
    }

    /** Append one small batch from Spotify's already-received Home response. */
    private fun loadMoreSpotifyHomeShelves() {
        if (spotifyHomePendingShelves.isEmpty() || _homeLoadingMore.value) return
        val identity = listenerKey()
        val pagingGeneration = homePagingGeneration.get()
        _homeLoadingMore.value = true
        viewModelScope.launch {
            try {
                val nextPage = nextSpotifyHomeShelfPage(spotifyHomePendingShelves)
                if (nextPage.isEmpty()) return@launch
                if (identity != listenerKey() || pagingGeneration != homePagingGeneration.get()) return@launch
                val current = (_home.value as? UiState.Success)?.data ?: return@launch
                spotifyHomePendingShelves = spotifyHomePendingShelves.drop(nextPage.size)
                _home.value = UiState.Success(current + nextPage)
            } finally {
                if (identity == listenerKey() && pagingGeneration == homePagingGeneration.get()) {
                    _homeLoadingMore.value = false
                }
            }
        }
    }

    fun loadLibrary(force: Boolean = false) {
        if (!_signedIn.value) return
        if (libraryRequested && !force) return
        libraryRequested = true
        val identity = listenerKey()
        // Keep the last successful page visible while refreshing. A cold
        // launch still gets the loading state, but returning to Library never
        // blanks the whole screen for one slow collection request.
        if (_library.value !is UiState.Success) _library.value = UiState.Loading
        viewModelScope.launch { fetchLibrary(identity) }
    }

    private suspend fun fetchLibrary(identity: String?) {
        if (_library.value !is UiState.Success) {
            val cached = readCatalogCache("library", LIBRARY_CACHE_TTL_MS)
            val page = cached?.let { CatalogCacheCodec.readLibrary(it.payload) }
            if (identity == listenerKey() && page != null && !page.isEmpty) {
                _library.value = withPlaylistCovers(UiState.Success(
                    page.copy(shelves = filterExplicitHomeShelves(page.shelves)),
                ))
            }
        }
        // Offline is a valid browsing mode, not a failed refresh. The persisted
        // catalogue above is allowed to be stale (within the cache's retention
        // window); never replace it with a network error on a cold launch.
        if (!NetworkConnectivity.status.value.isOnline) {
            if (_library.value !is UiState.Success) {
                _library.value = UiState.Error(text(R.string.no_internet_connection), retryable = true)
            }
            return
        }
        val next = YtMusicRepository.library(onPartial = { partial ->
            if (identity == listenerKey() && !partial.isEmpty) {
                persistCatalogCache("library", CatalogCacheCodec.library(partial))
                _library.value = withPlaylistCovers(
                    UiState.Success(
                        partial.copy(shelves = filterExplicitHomeShelves(partial.shelves)),
                    ),
                )
            }
        }).fold(
            onSuccess = { page ->
                // Liked Music is published with just its first page on the tab;
                // the rest of the collection is synced into LikeState here, in
                // this ViewModel's scope, so it is cancelled with the screen and
                // a liked track past the first page still reads as liked.
                page.likedContinuation?.let { token -> syncLikedMusic(identity, token) }
                if (page.isEmpty) UiState.Error(text(R.string.library_empty), retryable = false)
                else UiState.Success(page.copy(
                    shelves = filterExplicitHomeShelves(page.shelves),
                    likedContinuation = null,
                ))
            },
            onFailure = {
                if (_library.value is UiState.Success) _library.value
                else it.toUiError()
            },
        )
        if (identity == listenerKey()) {
            if (next is UiState.Success) persistCatalogCache("library", CatalogCacheCodec.library(next.data))
            _library.value = withPlaylistCovers(next)
            if (next is UiState.Error && next.retryable) scheduleNetworkRetry(IllegalStateException(next.message))
        }
    }

    /** Memasang cover galeri di kartu playlist pada shelf Playlists. */
    private fun withPlaylistCovers(state: UiState<LibraryPage>): UiState<LibraryPage> {
        val page = (state as? UiState.Success)?.data ?: return state
        val cover = com.music.audify.data.PlaylistCovers.lookup(getApplication<Application>())
        return UiState.Success(
            page.copy(
                shelves = page.shelves.map { shelf ->
                    if (shelf.title != YtMusicRepository.PLAYLISTS_SHELF) {
                        shelf
                    } else {
                        shelf.copy(
                            items = shelf.items.map { item ->
                                val c = item.browseId?.let(cover)
                                if (c != null) item.copy(thumbnailUrl = c) else item
                            },
                        )
                    }
                },
            ),
        )
    }

    /**
     * Follows Liked Music's continuation chain to exhaustion, seeding each
     * page's ids into [LikeState] so every liked track reads as liked.
     *
     * Scoped to [viewModelScope] — a re-fetch of the library cancels and
     * replaces it, and it dies with the screen. It only ever seeds ids, never
     * retaining the full songs for pages already behind the tab.
     *
     * [identity] is the listener this token belongs to, checked before every
     * page: [LikeState] is a single shared map, not scoped per account, so a
     * sync still in flight when the listener switches must stop rather than
     * go on seeding the old account's likes into the new one's session.
     */
    private fun syncLikedMusic(identity: String?, token: String) {
        likedSyncJob?.cancel()
        likedSyncJob = viewModelScope.launch {
            YtMusicRepository.syncLikedMusic(token) { next ->
                if (identity != listenerKey()) null else YtMusicRepository.moreSongs(next).getOrNull()
            }
        }
    }

    /**
     * The account's listening history.
     *
     * Loaded on each visit rather than cached: it is a page whose whole subject
     * is what happened most recently, and one that opened showing the state it
     * was in last time would be answering a different question. Guests get the
     * signed-out message straight away, since there is no account to have a
     * history on.
     */
    fun loadHistory() {
        val localHistory = com.music.audify.data.stats.LocalLibraryStore.history.value
        if (!_signedIn.value) {
            _history.value = if (localHistory.isNotEmpty()) UiState.Success(localHistory)
            else UiState.Error(text(R.string.history_empty), retryable = false)
            return
        }
        if (historyLoadJob?.isActive == true) return
        val identity = listenerKey()
        val cacheIdentity = catalogCacheAccount()
        if (_history.value !is UiState.Success) _history.value = UiState.Loading
        historyLoadJob = viewModelScope.launch {
            if (_history.value !is UiState.Success) {
                val cached = readCatalogCache(cacheIdentity, "history", HISTORY_CACHE_TTL_MS)
                val cachedSongs = cached?.let { CatalogCacheCodec.readSongList(it.payload) }.orEmpty()
                if (identity == listenerKey() && cachedSongs.isNotEmpty()) {
                    _history.value = UiState.Success(filterExplicitSongs((localHistory + cachedSongs).distinctBy { it.videoId }))
                }
            }
            val next = YtMusicRepository.history().fold(
                onSuccess = { songs ->
                    if (identity == listenerKey()) {
                        persistCatalogCache(cacheIdentity, "history", CatalogCacheCodec.songList(songs))
                    }
                    val combined = (localHistory + songs).distinctBy { it.videoId }
                    val visible = filterExplicitSongs(combined)
                    if (visible.isEmpty()) UiState.Error(text(R.string.history_empty), retryable = false)
                    else UiState.Success(visible)
                },
                onFailure = { failure ->
                    if (localHistory.isNotEmpty()) UiState.Success(filterExplicitSongs(localHistory))
                    else if (_history.value is UiState.Success) _history.value
                    else failure.toUiError()
                },
            )
            if (identity == listenerKey()) {
                _history.value = next
                if (next is UiState.Error && next.retryable) scheduleNetworkRetry(IllegalStateException(next.message))
            }
        }
    }

    /** Removes a track from the account's listening history via its feedback token. Optimistically removes it from the in-memory list on success; leaves the list untouched on failure. */
    fun removeFromHistory(token: String, onSuccess: () -> Unit = {}, onFailure: (Throwable) -> Unit = {}) {
        val identity = listenerKey()
        val cacheIdentity = catalogCacheAccount()
        viewModelScope.launch {
            YtMusicRepository.removeFromHistory(token).onSuccess {
                // Invalidate only the profile whose remote mutation succeeded.
                // A profile switch during the request must not mutate the new
                // listener's in-memory list or cache namespace.
                withContext(Dispatchers.IO) { catalogCache.invalidate(cacheIdentity, "history") }
                if (identity == listenerKey()) {
                    // Optimistically remove the matching entry without a loading flash.
                    val current = _history.value
                    if (current is UiState.Success) {
                        _history.value = current.copy(data = current.data.filterNot { it.feedbackToken == token })
                    }
                    YtMusicRepository.invalidateHistoryCache()
                }
                onSuccess()
            }.onFailure {
                // Keep the existing history list untouched — do NOT replace it with an error
                Log.w("Audify", "removeFromHistory failed: ${it.message}")
                onFailure(it)
            }
        }
    }

    /** Recent searches, kept on device as rich entity records. */
    val searchHistory: StateFlow<List<SearchHistoryEntity>> = SearchHistory.recent

    /**
     * Records a full entity payload in the history — used when the user taps
     * a suggestion, result row, or typeahead card so the recents list shows
     * real artwork and metadata instead of raw text.
     */
    fun recordEntity(entity: SearchHistoryEntity) = SearchHistory.record(entity)

    /**
     * Records a track entity from a search hit.
     * Checks _typeaheadResults first (live media while typing), then _results
     * (committed search). Falls back to recording the raw query if no song data
     * is available.
     */
    fun recordSearch() {
        val q = _query.value.trim()
        if (q.isEmpty()) return
        // Prefer typeahead results — they are live and always available while typing.
        val fromTypeahead = _typeaheadResults.value.firstOrNull {
            it is SearchResult.TopTrack || it is SearchResult.Track
        }
        if (fromTypeahead is SearchResult.Track) {
            recordEntity(SearchHistoryEntity(
                id = fromTypeahead.song.videoId,
                title = fromTypeahead.song.title,
                subtitle = listOfNotNull(fromTypeahead.song.artist).joinToString(" · "),
                artworkUrl = fromTypeahead.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
            return
        }
        if (fromTypeahead is SearchResult.TopTrack) {
            recordEntity(SearchHistoryEntity(
                id = fromTypeahead.song.videoId,
                title = fromTypeahead.song.title,
                subtitle = listOfNotNull(fromTypeahead.song.artist).joinToString(" · "),
                artworkUrl = fromTypeahead.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
            return
        }
        // Fall back to committed search results.
        val topResult = (_results.value as? UiState.Success)?.data?.firstOrNull {
            it is SearchResult.TopTrack || it is SearchResult.Track
        }
        if (topResult is SearchResult.Track) {
            recordEntity(SearchHistoryEntity(
                id = topResult.song.videoId,
                title = topResult.song.title,
                subtitle = listOfNotNull(topResult.song.artist).joinToString(" · "),
                artworkUrl = topResult.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
        } else if (topResult is SearchResult.TopTrack) {
            recordEntity(SearchHistoryEntity(
                id = topResult.song.videoId,
                title = topResult.song.title,
                subtitle = listOfNotNull(topResult.song.artist).joinToString(" · "),
                artworkUrl = topResult.song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
        } else {
            // Fallback: record as a raw-text entity for backwards compatibility
            recordEntity(SearchHistoryEntity(
                id = "q:$q",
                title = q,
                subtitle = "",
                artworkUrl = null,
                entityType = EntityType.TRACK,
            ))
        }
    }

    /**
     * Runs a term the user picked out of a list rather than typed — a recent
     * search, or one of [suggestions] — and floats it to the top of the
     * history. Picking is as deliberate as submitting, so it searches on the
     * spot.
     *
     * Recording happens downstream via [recordSearch] when the user actually
     * interacts with a result (taps a song, album, or artist card), which
     * ensures the saved entity carries real artwork and metadata instead of
     * a blank placeholder.
     */
    fun searchFor(term: String) {
        newestSuggestRequestId.incrementAndGet()
        resetInferredSearchFilter()
        _query.value = term
        applyInferredSearchFilter(term)
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        // Picking a suggestion or history item is deliberate, but it must NOT
        // pollute the user's YTMusic server-side search history — only an
        // explicit keyboard submission should do that.  Use the anonymous
        // endpoint so YouTube does not log this query against the account.
        runSearch(anonymous = true)
    }

    fun removeSearch(id: String) = SearchHistory.remove(id)

    fun clearSearchHistory() = SearchHistory.clear()

    fun onQueryChange(newValue: String) {
        val requestId = newestSuggestRequestId.incrementAndGet()
        if (newValue != _query.value) resetInferredSearchFilter()
        _query.value = newValue
        if (newValue.isBlank()) {
            searchSubmitted = false
            _suggestions.value = emptyList()
            _typeaheadResults.value = emptyList()
            _results.value = null
            addonSearchJob?.cancel()
            _addonResults.value = null
            // The list is about to switch from search results to recent
            // searches (or the empty state) — without this it can keep
            // whatever scroll offset the results list was left at, landing
            // the new, much shorter list somewhere other than the top.
            _searchScrollReset.value += 1
            return
        }
        // Reset the submission gate so typeahead pipelines fire again.
        searchSubmitted = false
        // The Library source answers from the device on every keystroke (see
        // [libraryResults]); YouTube's completions have nothing to add to it.
        if (_searchSource.value != SearchSource.YOUTUBE) return
        // A previous query's media hits are not valid for the text now in the
        // field. Clear them immediately rather than showing stale tracks for
        // the duration of the next typeahead request's debounce/network trip.
        _typeaheadResults.value = emptyList()
        // Keep an exact-query action available if either remote typeahead endpoint fails.
        _suggestions.value = listOf(newValue)
        // While typing, surface text completions — the pipeline already feeds
        // them through [suggestRequests] and publishes results via typeahead.
        suggestRequests.tryEmit(SuggestRequest(newValue, requestId, catalogCacheAccount()))
    }

    /**
     * Commits the current query text: clears suggestions/typeahead, runs the
     * full search, and records the term in history for future recall.
     */
    fun submitSearch() {
        val q = _query.value.trim()
        if (q.isEmpty() || _searchSource.value == SearchSource.LIBRARY) return
        applyInferredSearchFilter(q)
        newestSuggestRequestId.incrementAndGet()
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        if (_searchSource.value == SearchSource.ADDONS) {
            runAddonSearch(q)
            return
        }
        runSearch(anonymous = false)
    }

    /**
     * Asks every enabled addon for [q] in parallel. A slow or failing addon
     * only costs its own rows; the list is the rest of them, round-robin so
     * no single catalogue buries the others.
     */
    private fun runAddonSearch(q: String) {
        SearchHistory.recordAddonQuery(q)
        addonSearchJob?.cancel()
        _searchScrollReset.value += 1
        // Every enabled addon, including ones the connection's quality setting
        // skips for playback: their rows are still worth seeing, and the
        // search page dims them and says why on a tap — see `isBlocked` there.
        val addons = SourceRegistry.active().filterIsInstance<AddonSource>()
        if (addons.isEmpty()) {
            _addonResults.value = UiState.Error(text(R.string.search_addons_none), retryable = false)
            return
        }
        _addonResults.value = UiState.Loading
        addonSearchJob = viewModelScope.launch {
            val perAddon = coroutineScope {
                addons.map { addon ->
                    async {
                        withTimeoutOrNull(ADDON_SEARCH_TIMEOUT_MS) {
                            runCatching { addon.search(q, limit = ADDON_SEARCH_LIMIT) }.getOrDefault(emptyList())
                        } ?: emptyList()
                    }
                }.map { it.await() }
            }
            val merged = buildList {
                val longest = perAddon.maxOfOrNull { it.size } ?: 0
                for (i in 0 until longest) perAddon.forEach { rows -> rows.getOrNull(i)?.let(::add) }
            }
            _addonResults.value = UiState.Success(merged)
        }
    }

    /**
     * Points the Search tab at YouTube Music or at the Local Music folder.
     *
     * The query carries over: whatever is in the field is answered again by
     * the source just picked, so flipping is a way to compare the two rather
     * than a reset.
     */
    fun setSearchSource(source: SearchSource) {
        if (_searchSource.value == source) return
        newestSuggestRequestId.incrementAndGet()
        if (source != SearchSource.LIBRARY) {
            newestLibraryRequestId.incrementAndGet()
            libraryLoadJob?.cancel()
            libraryLoadJob = null
        }
        _searchSource.value = source
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        _searchScrollReset.value += 1
        when (source) {
            SearchSource.LIBRARY -> loadLibrarySongs()
            SearchSource.YOUTUBE -> submitSearch()
            SearchSource.ADDONS -> if (_query.value.isNotBlank()) submitSearch()
        }
    }

    /**
     * Reads the Local Music folder for the Library source. Re-read on every
     * switch to it, so files added since — or a permission granted since —
     * are in the next answer; the last list stays up meanwhile.
     */
    fun loadLibrarySongs() {
        val requestId = newestLibraryRequestId.incrementAndGet()
        libraryLoadJob?.cancel()
        libraryLoadJob = viewModelScope.launch {
            val context = getApplication<Application>()
            val downloaded = runCatching { LocalMediaRepository.getDownloadedSongs(context) }
                .onFailure { Log.w("Audify", "Downloaded music scan failed: ${it.javaClass.simpleName}") }
                .getOrDefault(emptyList())
            val state = if (!LocalMediaRepository.canReadLocalMusic(context)) {
                if (downloaded.isNotEmpty()) UiState.Success(downloaded)
                else UiState.Error(text(R.string.storage_required_read), retryable = false)
            } else {
                val scan = try {
                    LocalMediaRepository.getLocalMusicScan(context)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.w("Audify", "Local library scan failed: ${failure.javaClass.simpleName}")
                    LocalMediaRepository.LocalMusicScanResult.Failed(
                        LocalMediaRepository.LocalMusicScanIssue.QUERY_FAILED,
                    )
                }
                val combinedScan = when (scan) {
                    is LocalMediaRepository.LocalMusicScanResult.Complete ->
                        LocalMediaRepository.LocalMusicScanResult.Complete(
                            LocalMediaRepository.deduplicateSongs(scan.songs + downloaded),
                        )
                    is LocalMediaRepository.LocalMusicScanResult.Partial ->
                        LocalMediaRepository.LocalMusicScanResult.Partial(
                            LocalMediaRepository.deduplicateSongs(scan.songs + downloaded),
                            scan.issue,
                        )
                    is LocalMediaRepository.LocalMusicScanResult.Failed ->
                        if (downloaded.isNotEmpty()) LocalMediaRepository.LocalMusicScanResult.Complete(downloaded)
                        else scan
                }
                localLibraryUiState(
                    scan = combinedScan,
                    noAudioMessage = text(R.string.no_local_audio_found),
                    partialMessage = text(R.string.local_library_scan_partial),
                    failedMessage = text(R.string.local_library_scan_failed),
                    accessMessage = text(R.string.storage_required_read),
                )
            }
            if (!shouldPublishLibrarySearch(requestId, newestLibraryRequestId.get(), _searchSource.value)) {
                return@launch
            }
            _librarySongs.value = state
        }
    }

    fun onFilterChange(value: SearchFilter) {
        searchFilterSelection = searchFilterSelection.select(value)
        if (_filter.value == value) return
        _filter.value = value
        searchSubmitted = true
        runSearch()
    }

    private fun resetInferredSearchFilter() {
        searchFilterSelection = searchFilterSelection.onQueryChanged()
        _filter.value = searchFilterSelection.filter
    }

    private fun applyInferredSearchFilter(query: String) {
        searchFilterSelection = searchFilterSelection.infer(query, _searchSource.value)
        _filter.value = searchFilterSelection.filter
    }

    /** Cari query saat ini tanpa mencatat riwayat; dipakai popup Add Songs saat mengetik. */
    fun searchQuiet() {
        if (_query.value.isBlank() || _searchSource.value != SearchSource.YOUTUBE) return
        newestSuggestRequestId.incrementAndGet()
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        runSearch()
    }

    /**
     * A search asked for, as a request the pipeline below decides what to do
     * with.
     *
     * [requestId] is what makes a late answer harmless: a response is only
     * written to the screen if its id is still the newest one asked for.
     */
    private data class SearchRequest(
        val query: String,
        val filter: SearchFilter,
        val requestId: Long,
        val anonymous: Boolean = true,
    )

    private data class SuggestRequest(val query: String, val requestId: Long, val accountKey: String)

    private fun cacheKey(query: String, filter: SearchFilter) = "${filter.name}:$query"

    /**
     * The results of the longest earlier query this one starts with — near
     * enough to leave up while the narrower search runs.
     */
    private fun prefixMatch(query: String, filter: SearchFilter): List<SearchResult>? {
        val prefix = "${filter.name}:"
        return searchCache.snapshot()
            .filterKeys { it.startsWith(prefix) && query.startsWith(it.removePrefix(prefix), true) }
            .maxByOrNull { it.key.length }
            ?.value
            ?.rows
    }

    private fun runSearch(anonymous: Boolean = true) {
        val query = _query.value
        if (query.isBlank()) {
            // Nothing in flight can still be waiting to overwrite this: the
            // id it would be checked against has already moved past it.
            newestRequestId.incrementAndGet()
            searchSession = null
            _searchLoadingMore.value = false
            _results.value = null
            return
        }
        val id = newestRequestId.incrementAndGet()
        _searchScrollReset.value += 1
        searchSession = null
        _searchLoadingMore.value = false
        searchRequests.tryEmit(SearchRequest(query, _filter.value, id, anonymous))
    }

    /**
     * The search pipeline, started once and left running for the lifetime of
     * the view model.
     *
     * The point of it being one long-lived collector is that a new search no
     * longer cancels the request before it out of a fresh coroutine.
     * Cancelling a call mid-flight tears down its socket, and on a pooled HTTP
     * client that is felt by whatever picks that connection up next — which is
     * how one search could end in "Software caused connection abort" for a
     * request that was never itself in any trouble.
     *
     * There is no debounce here any more, and nothing to absorb: a search is
     * only ever asked for by a deliberate act — the search button, a
     * suggestion or history row, a filter tab — so the request that arrives is
     * already the one the user meant, and making them wait out a timer for it
     * would be a delay with nothing behind it. Typing asks
     * [startSuggestPipeline] for completions instead and leaves the results
     * alone.
     */
    private fun startSearchPipeline() = viewModelScope.launch {
        // Do not cancel an in-flight provider search when a newer deliberate
        // submission arrives. A cancelled OkHttp call can poison a pooled
        // connection for the request that reuses it. Two requests may run at
        // once; queued obsolete requests are discarded as soon as they acquire
        // a slot, and only the newest response may publish.
        val limiter = Semaphore(2)
        searchRequests
            .collect { request ->
                launch {
                    limiter.withPermit {
                        if (!shouldStartSearchRequest(request.requestId, newestRequestId.get())) {
                            return@withPermit
                        }
                        val key = cacheKey(request.query, request.filter)
                        // Something to look at immediately: the exact answer if
                        // this query has been run before, otherwise the closest
                        // earlier one. Only fall back to a spinner with neither.
                        val exact = searchCache.get(key)
                        val cached = exact?.rows ?: prefixMatch(request.query, request.filter)
                        _results.value = cached?.let { UiState.Success(filterExplicitSearchRows(it)) }
                            ?: UiState.Loading
                        // An explicit submit still has to reach the server even
                        // when an anonymous lookup cached the same query: that
                        // call is what records it in the account's history.
                        if (exact != null && request.anonymous) {
                            searchSession = SearchSession(key, request.requestId, request.filter, exact.continuation)
                            return@withPermit
                        }

                        // Search is YouTube's alone. Modules are a substitution
                        // layer, not a catalogue to browse; provider result types
                        // and navigation remain owned by YouTube.
                        val result = YtMusicRepository.searchPage(request.query, request.filter, request.anonymous)
                        // A superseded request may finish, but it must never
                        // replace the state for a newer query or filter.
                        if (!shouldStartSearchRequest(request.requestId, newestRequestId.get())) {
                            return@withPermit
                        }
                        val nextState = result.fold(
                            onSuccess = { page -> published(page, key, request.requestId) },
                            onFailure = { failure -> failure.toUiError() },
                        )
                        _results.value = nextState
                        if (nextState is UiState.Error && nextState.retryable) {
                            scheduleNetworkRetry(IllegalStateException(nextState.message))
                        }
                    }
                }
            }
    }

    /**
     * Continues the visible search only when the list reaches its end. This is
     * deliberately separate from the first-page request: waiting for every
     * continuation was the reason a search sat on a spinner for seconds.
     */
    fun loadMoreSearchResults() {
        val session = searchSession ?: return
        val token = session.continuation ?: return
        if (_searchLoadingMore.value) return
        _searchLoadingMore.value = true
        viewModelScope.launch {
            val next = YtMusicRepository.searchContinuation(token, session.filter)
            val stillCurrent = searchSession == session && session.requestId == newestRequestId.get()
            if (stillCurrent) {
                next.onSuccess { page ->
                    val current = (_results.value as? UiState.Success)?.data.orEmpty()
                    val merged = (current + filterExplicitSearchRows(page.rows)).distinctBy(::searchResultKey)
                    searchCache.put(session.key, SearchCacheEntry(merged, page.continuation))
                    searchSession = session.copy(continuation = page.continuation)
                    _results.value = UiState.Success(merged)
                }
                _searchLoadingMore.value = false
            }
        }
    }

    /**
     * The typeahead pipeline, alongside [startSearchPipeline] and for the same
     * structural reason — one long-lived collector rather than a coroutine per
     * keystroke, so a lookup the user has typed past doesn't take a pooled
     * socket down with it.
     *
     * This one *does* debounce, and that isn't the timer that was taken off the
     * search. It's two orders of magnitude shorter, and it's paid for by the
     * request behind it being a few hundred bytes rather than a full page of
     * results — a burst of keystrokes shouldn't each cost a round trip, but the
     * gap has to be short enough that the list is up before the next letter is
     * typed. Nothing is waiting on it either way: the row the user typed is
     * already on screen from the keystroke itself.
     *
     * A failure is left on the floor. There is no worthwhile way to report
     * "couldn't suggest anything" in a list of suggestions, and the typed text
     * is standing there as a working first row regardless.
     */
    private fun isCurrentSuggestRequest(request: SuggestRequest): Boolean =
        request.accountKey == catalogCacheAccount() &&
        shouldPublishYouTubeTypeahead(
            currentQuery = _query.value,
            requestedQuery = request.query,
            submitted = searchSubmitted,
            source = _searchSource.value,
            requestId = request.requestId,
            currentRequestId = newestSuggestRequestId.get(),
        )

    @OptIn(FlowPreview::class)
    private fun startSuggestPipeline() = viewModelScope.launch {
        combine(suggestRequests, NetworkConnectivity.status) { request, status ->
            request to status.isOnline
        }.distinctUntilChanged()
            .debounce(SUGGEST_DEBOUNCE_MS)
            .collectLatest { (request, online) ->
                if (!isCurrentSuggestRequest(request)) return@collectLatest
                val suggestionKey = "search-suggestions:${request.query.trim().lowercase(Locale.ROOT)}"
                val cached = readCatalogCache(request.accountKey, suggestionKey, SUGGESTION_CACHE_TTL_MS)
                    ?.let { CatalogCacheCodec.readStrings(it.payload) }.orEmpty()
                if (cached.isNotEmpty() && isCurrentSuggestRequest(request)) {
                    _suggestions.value = listOf(request.query) + cached.filterNot { it.equals(request.query, true) }
                }
                if (!online) return@collectLatest
                val fetched = YtMusicRepository.searchSuggestions(request.query).getOrNull()
                    ?: return@collectLatest
                // The text alone is insufficient: a query can be typed, changed,
                // and typed again while an earlier request is still in flight.
                if (!isCurrentSuggestRequest(request)) return@collectLatest
                val suggestions = fetched.filterNot { it.equals(request.query, ignoreCase = true) }
                _suggestions.value = listOf(request.query) + suggestions
                persistCatalogCache(request.accountKey, suggestionKey, CatalogCacheCodec.strings(suggestions))
            }
    }

    /**
     * Parallel pipeline that fetches live media results (tracks, artists,
     * albums) for the current query text. Runs alongside [startSuggestPipeline]
     * with its own debounce so a fast typist doesn't saturate the network.
     */
    @OptIn(FlowPreview::class)
    private fun startTypeaheadMediaPipeline() = viewModelScope.launch {
        combine(suggestRequests, NetworkConnectivity.status) { request, status ->
            request to status.isOnline
        }.distinctUntilChanged()
            .debounce(TYPEAHEAD_MEDIA_DEBOUNCE_MS)
            .collectLatest { (request, online) ->
                if (!online) return@collectLatest
                if (request.query.isBlank()) {
                    if (request.requestId == newestSuggestRequestId.get()) _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                if (!isCurrentSuggestRequest(request)) return@collectLatest
                val result = YtMusicRepository.searchTypeahead(request.query).getOrNull()
                if (!isCurrentSuggestRequest(request)) return@collectLatest
                _typeaheadResults.value = filterExplicitSearchRows(result?.rows.orEmpty()).take(TYPEAHEAD_MAX_RESULTS)
            }
    }

    /** Caches and publishes the initial result page without waiting for later pages. */
    private fun published(
        page: YtMusicRepository.SearchPage,
        key: String,
        requestId: Long,
    ): UiState<List<SearchResult>> {
        val rows = filterExplicitSearchRows(page.rows)
        if (rows.isEmpty()) return UiState.Error(text(R.string.no_results), retryable = false)
        searchCache.put(key, SearchCacheEntry(page.rows, page.continuation))
        searchSession = SearchSession(key, requestId, _filter.value, page.continuation)
        prefetchTopResult(rows)
        return UiState.Success(rows)
    }

    /** Unknown explicit state stays visible; only a positive catalogue mark is hidden. */
    private fun filterExplicitSongs(songs: List<Song>): List<Song> =
        if (AppSettings.hideExplicitContent.value) {
            songs.filter { isVisibleWithExplicitFilter(it.isExplicit, hideExplicitContent = true) }
        } else songs

    private fun filterExplicitSearchRows(rows: List<SearchResult>): List<SearchResult> =
        if (!AppSettings.hideExplicitContent.value) rows else rows.filterNot { row ->
            when (row) {
                is SearchResult.TopTrack -> !isVisibleWithExplicitFilter(row.song.isExplicit, hideExplicitContent = true)
                is SearchResult.Track -> !isVisibleWithExplicitFilter(row.song.isExplicit, hideExplicitContent = true)
                is SearchResult.Browse -> !isVisibleWithExplicitFilter(row.item.isExplicit, hideExplicitContent = true)
            }
        }

    private fun filterExplicitHomeShelves(shelves: List<HomeShelf>): List<HomeShelf> =
        if (!AppSettings.hideExplicitContent.value) shelves else shelves.mapNotNull { shelf ->
            val items = shelf.items.filter { isVisibleWithExplicitFilter(it.isExplicit, hideExplicitContent = true) }
            shelf.copy(items = items).takeIf { items.isNotEmpty() }
        }

    private fun searchResultKey(row: SearchResult): String = when (row) {
        is SearchResult.TopTrack -> "v:${row.song.videoId}"
        is SearchResult.Track -> "v:${row.song.videoId}"
        is SearchResult.Browse -> "b:${row.item.browseId}"
    }

    /**
     * The enabled non-YouTube sources, asked at the same time and returned
     * split at YouTube's own place in the order.
     *
     * The split is what makes the Sources screen's ordering visible where it
     * matters most. A library server ranked above YouTube puts its own copies
     * at the top of the results — which is the whole point of ranking it there —
     * and one ranked below appears under them instead.
     *
     * Only the Songs filter fans out: albums, artists and playlists are
     * browse-shaped, and [MusicSource] deliberately answers for tracks only.
     *
     * Asked of the playback list rather than every enabled source, so a result
     * offered here is one this connection's ceiling would actually let play —
     * a row that can only be tapped into a YouTube stream is a lie about where
     * the track is coming from.
     */
    private suspend fun sourceResults(
        query: String,
        filter: SearchFilter,
    ): Pair<List<SearchResult>, List<SearchResult>> = coroutineScope {
        if (filter != SearchFilter.SONGS) return@coroutineScope emptyList<SearchResult>() to emptyList()
        val active = SourceRegistry.activeForPlayback()
        val youtubeRank = active.indexOfFirst { it.kind == SourceKind.YOUTUBE }
            .let { if (it < 0) active.size else it }

        val answers = active
            .filter { it.kind != SourceKind.YOUTUBE }
            .map { source ->
                source to async {
                    // Per-source, so one slow or unreachable server delays the
                    // results by at most this much rather than for as long as
                    // its socket takes to give up.
                    runCatching {
                        withTimeout(SOURCE_SEARCH_TIMEOUT_MS) { source.search(query, SOURCE_SEARCH_LIMIT) }
                    }.getOrDefault(emptyList())
                }
            }

        val above = mutableListOf<SearchResult>()
        val below = mutableListOf<SearchResult>()
        answers.forEach { (source, job) ->
            val rows = job.await().map { SearchResult.Track(it) }
            val rank = active.indexOfFirst { it.configId == source.configId }
            if (rank in 0 until youtubeRank) above += rows else below += rows
        }
        above to below
    }

    /**
     * Warms the stream URL for the top song result the instant results land,
     * not when it's tapped. [AudioCache] gives a head start to whatever's
     * already queued; a fresh search has nothing queued yet, and the top
     * result is overwhelmingly what gets tapped — see [play][MainActivity.play].
     * The exact search result is warmed because video tracks now play their
     * own audio by default; catalogue matching is only requested manually.
     */
    private fun prefetchTopResult(rows: List<SearchResult>) {
        if (AppSettings.dataSaverActive) return
        val song = rows.firstNotNullOfOrNull {
            when (it) {
                is SearchResult.TopTrack -> it.song
                is SearchResult.Track -> it.song
                is SearchResult.Browse -> null
            }
        } ?: return
        // Direct Source Stream fetches nothing before it is played. Warming
        // here would also pin JioSaavn's quick answer ahead of the addon.
        if (DirectSourceGate.isActive()) return
        viewModelScope.launch {
            runCatching {
                val audio = song
                // A source-backed row resolves through its own source already
                // and never takes the YouTube path — warming either half of
                // this for one would be work nothing asks for.
                if (SourceRegistry.parseTrackKey(audio.videoId) != null) return@runCatching
                // JioSaavn first, on the same reasoning as the queue's
                // read-ahead: it is the copy that will actually be played if it
                // has the track, so warming YouTube's URL instead warms the one
                // that loses. Pinned through [StreamChoice] so playback opens
                // this very stream rather than racing for it again — see
                // [SourceResolver.prefetchSubstitute], which requires it.
                val warmed = SourceResolver.prefetchSubstitute(
                    TrackMatcher.Target(
                        title = audio.title,
                        artist = audio.artist,
                        durationSec = TrackMatcher.secondsOf(audio.durationText),
                        album = audio.albumName,
                        isExplicit = audio.isExplicit,
                        isVideo = audio.isVideo,
                    ),
                )
                if (warmed != null) {
                    StreamChoice.remember(audio.videoId, warmed, substituted = true)
                    return@runCatching
                }
                // Disabled, or hasn't got it: the tap path falls back to
                // YouTube, so that is what is worth having ready.
                StreamResolver.resolve(audio.videoId)
            }
        }
    }

    companion object {
        /** Today's Top Picks row, kept so the next launch paints it before any request. */
        private const val TOP_PICKS_FILE = "top_picks_v6_8.json"

        /** Peta artwork kategori Explore, kunci "browseId|params" lalu URL dipisah tab. */
        private const val MOOD_ARTWORK_FILE = "explore_mood_art_v1.txt"
        private const val MOOD_ARTWORK_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

        /** Per-addon budget for the Addons search tab; a slow addon is left out, not waited on. */
        private const val ADDON_SEARCH_TIMEOUT_MS = 12_000L
        private const val ADDON_SEARCH_LIMIT = 20

        /** How many Spotify tracks are looked up on YouTube Music at once. */
        private const val SPOTIFY_MATCH_PARALLELISM = 6

        /**
         * How long a keystroke waits before the typeahead is asked about it.
         *
         * Not the search's timer — searches aren't on a timer any more. This
         * one only stops a fast typist spending a round trip per letter, so it
         * wants to be as short as it can be while still collapsing a burst:
         * long enough that "cold" isn't four lookups, short enough that the
         * list is up by the time the thumb has left the key.
         */
        const val SUGGEST_DEBOUNCE_MS = 180L

        /**
         * Debounce for the parallel media-search pipeline. Slightly longer than
         * text suggestions so it doesn't fire on every single keystroke — a
         * full search is heavier than a suggestion request, and the UI only
         * needs a few results to fill the dropdown.
         */
        const val TYPEAHEAD_MEDIA_DEBOUNCE_MS = 350L

        /**
         * Maximum number of live media results shown in the typeahead dropdown.
         * Enough to give variety without making the list unscrollable.
         */
        const val TYPEAHEAD_MAX_RESULTS = 15

        const val SEARCH_CACHE_ENTRIES = 100

        /**
         * How long any one source gets to answer a search.
         *
         * Short on purpose: these run alongside the YouTube search, and their
         * only job is to be *there* when it lands. A home server reached over
         * a VPN that takes eight seconds has effectively not answered, and
         * holding the whole result list for it would make search feel worse
         * for the sake of results the user can still get by searching again.
         */
        const val SOURCE_SEARCH_TIMEOUT_MS = 4000L

        /** Enough to be worth scrolling, short enough not to bury YouTube's own rows. */
        const val SOURCE_SEARCH_LIMIT = 12

        /**
         * What a page with an empty listing says.
         *
         * Named because it is a state one can be got *out* of, not just a
         * message: an own playlist with nothing in it lands here, and adding the
         * first track to it has to be able to tell "this page is empty" apart
         * from "this page failed to load" — see [appendToOpenPlaylist].
         */

        /**
         * What a downloaded playlist's page says once the files under it are
         * gone.
         *
         * A record here outlives the folder it names — the user is expected to
         * manage Downloads with a file manager — so this is a state its page has
         * to be able to reach, not an error. Named because three places say it:
         * the page, its refresh, and the long-press menu that queues it without
         * opening it.
         */

        fun browseTypeOf(browseId: String, fallback: BrowseType = BrowseType.OTHER): BrowseType = when {
            browseId.startsWith(SPOTIFY_ALBUM_PREFIX) -> BrowseType.ALBUM
            browseId.startsWith(SPOTIFY_ARTIST_PREFIX) -> BrowseType.ARTIST
            browseId.startsWith(SPOTIFY_PAGE_PREFIX) -> BrowseType.PLAYLIST
            // Imported Spotify playlists are stored locally under this namespace.
            // Treat them as real playlists so their detail page uses the same
            // bounded, playlist-owned playback path as YouTube Music playlists.
            browseId.startsWith("local:playlist:") -> BrowseType.PLAYLIST
            // Built for playlists, but an album downloaded whole opens through
            // the same prefix, and its page should read as the album it is.
            browseId.startsWith(Downloads.PLAYLIST_PREFIX) ->
                Downloads.recordIdOf(browseId)
                    ?.let { Downloads.collections.value[it] }
                    ?.takeIf { !it.playlist }
                    ?.let { BrowseType.ALBUM }
                    ?: BrowseType.PLAYLIST
            browseId.startsWith(LocalGroups.PREFIX) -> LocalGroups.typeOf(browseId) ?: fallback
            browseId.startsWith(OfflinePlaylists.PREFIX) -> BrowseType.PLAYLIST
            browseId.startsWith("UC") -> BrowseType.ARTIST
            browseId.startsWith("MPREb") || browseId.startsWith("VLOLAK") || browseId.startsWith("OLAK") -> BrowseType.ALBUM
            browseId.startsWith("VL") || browseId.startsWith("PL") -> BrowseType.PLAYLIST
            else -> fallback
        }
    }

    /**
     * A remote file library behind a `local:` page: how to list it and what
     * an empty listing says. One entry per library keeps the detail loader,
     * the refresher and the queue collector from each repeating the switch —
     * a third library adds one line here and nothing anywhere else.
     */
    private data class RemoteLibrary(
        val emptyRes: Int,
        val songs: suspend () -> List<Song>,
    )

    private fun remoteLibrary(browseId: String): RemoteLibrary? = when (browseId) {
        com.music.audify.data.webdav.WebDavConfig.BROWSE_ID ->
            RemoteLibrary(
                R.string.webdav_empty,
                com.music.audify.data.webdav.WebDavRepository::getSongs,
            )
        com.music.audify.data.smb.SmbConfig.BROWSE_ID ->
            RemoteLibrary(
                R.string.smb_empty,
                com.music.audify.data.smb.SmbRepository::getSongs,
            )
        else -> null
    }

    private suspend fun remoteSongsState(remote: RemoteLibrary): UiState<List<Song>> =
        com.music.audify.data.remote.RemoteListing.state(
            listing = runCatching { remote.songs() },
            emptyMessage = text(remote.emptyRes),
            failureMessage = text(R.string.remote_library_load_failed),
        )

    /**
     * Re-reads an open remote-library page after its server settings change.
     * A no-op when the page isn't open — the next visit lists fresh anyway.
     */
    private fun reloadRemoteDetail(browseId: String) {
        if (_detailStack.value.any { page -> page.browseId == browseId }) {
            reloadLocalDetail(browseId)
        }
    }

    fun openDetail(
        browseId: String,
        title: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        type: BrowseType = BrowseType.OTHER,
        mix: String? = null,
        isExplicit: Boolean? = null,
        replaceExisting: Boolean = false,
    ) {
        if (AppSettings.hideExplicitContent.value && isExplicit == true) return
        // A fast double tap used to push two identical loading pages and launch
        // two identical browse requests. Besides wasting the connection, both
        // completions then raced to update every matching browse id in the
        // stack. The page is pushed synchronously, so this closes that window
        // without suppressing a deliberate revisit after the first page loads.
        if (!replaceExisting && _detailStack.value.lastOrNull()?.let {
                it.browseId == browseId && it.songs is UiState.Loading
            } == true
        ) return
        if (browseId.startsWith(SPOTIFY_PAGE_PREFIX)) {
            openSpotifyPage(browseId, title, subtitle, thumbnailUrl, replaceExisting)
            return
        }
        if (browseId.startsWith(SPOTIFY_ALBUM_PREFIX) ||
            browseId.startsWith(SPOTIFY_ARTIST_PREFIX) ||
            browseId.startsWith(SPOTIFY_CATEGORY_PREFIX)
        ) {
            openSpotifyCataloguePage(browseId, title, subtitle, thumbnailUrl, replaceExisting)
            return
        }
        val resolved = browseTypeOf(browseId, type)
        val currentPage = _detailStack.value.lastOrNull()
        if (replaceExisting) {
            if (currentPage?.browseId != browseId) return
            _detailStack.value = _detailStack.value.dropLast(1) + currentPage.copy(songs = UiState.Loading)
        } else {
            _detailStack.value += DetailPage(
                browseId = browseId,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl,
                songs = UiState.Loading,
                type = resolved,
                mix = mix,
            )
        }
        val detailAccountKey = catalogCacheAccount()
        viewModelScope.launch {
            var sections = emptyList<HomeShelf>()
            // Callers that open an artist from a track — the player, the
            // long-press menu — only have that track's cover art and its full
            // credit ("A, B & C") to hand, so the page swaps in the artist's
            // own picture and name once they arrive.
            var artwork: String? = null
            var name: String? = null
            /**
             * The credit line, when the page had to supply its own.
             *
             * Only a link tapped outside the app arrives with neither — see
             * [com.music.audify.playback.MusicLink]. Every other caller was
             * looking at a card that already said this.
             */
            var credit: String? = null
            /** Set when the track list carries on past its first response. */
            var more: String? = null
            /** Tracks YouTube offers to round the playlist out — see [DetailPage.suggestedSongs]. */
            var suggested: List<Song> = emptyList()
            /** Whether this release is already saved — see [DetailPage.library]. */
            var library: LibraryState? = null
            /** YouTube's own "About" blurb — see [DetailPage.description]. */
            var description: String? = null
            /** Artist header stats — see [DetailPage.subscriberCountText]. */
            var subscriberCountText: String? = null
            var monthlyListenerCount: String? = null
            /** Whether this artist is subscribed to — see [DetailPage.subscription]. */
            var subscription: SubscriptionState? = null
            // A Smart Playlist page is generated from rules, not stored as a
            // fixed list. Re-evaluate it on open so a tap from Home shows the
            // current songs even when the Home shelf synced before the library
            // was readable, or the rules changed since that sync.
            var smartPageSongs: List<Song>? = null
            if (browseId.startsWith(com.music.audify.data.playlist.SMART_PLAYLIST_LOCAL_PREFIX)) {
                val definitionId = browseId.removePrefix(
                    com.music.audify.data.playlist.SMART_PLAYLIST_LOCAL_PREFIX,
                )
                smartPageSongs = runCatching {
                    com.music.audify.data.playlist.SmartPlaylistRepository.openPageSongs(
                        definitionId = definitionId,
                        definitions = com.music.audify.data.playlist.SmartPlaylistStore.definitions.value,
                        readSnapshot = { id ->
                            com.music.audify.data.spotify.LocalPlaylistStore
                                .getPlaylist("local:playlist:smart_$id")
                                ?.songs
                        },
                        refresh = { definition ->
                            com.music.audify.data.playlist.SmartPlaylistRepository.refreshSnapshot(
                                getApplication(),
                                definition,
                            )
                        },
                    )
                }.getOrNull()
            }
            val localPlaylist = com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(browseId)
            val remote = remoteLibrary(browseId)
            // A release downloaded whole and opened by its YouTube id — the
            // Playlists shelf, a search hit — used to wait on the network for
            // tracks already on the device, and showed an error with no
            // connection at all. Its downloaded copy goes up first; the
            // online listing replaces it if and when that arrives.
            val onDevice = if (localPlaylist == null && remote == null && !browseId.startsWith("local:")) {
                downloadedCopyOf(browseId)
            } else {
                emptyList()
            }
            if (onDevice.isNotEmpty()) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId && it.songs is UiState.Loading) it.copy(songs = UiState.Success(onDevice)) else it
                }
            }
            if (localPlaylist != null) {
                name = localPlaylist.title
                credit = getApplication<Application>().getString(R.string.local_playlist_subtitle, localPlaylist.songs.size)
                artwork = localPlaylist.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            }
            // Named by the store rather than by whatever opened it, which
            // may be a "Playing from" label from before a rename.
            OfflinePlaylists.get(browseId)?.let { name = it.title }
            // A Smart Playlist page shows what its rules just produced, so the
            // page cannot read the snapshot Home synced earlier by mistake.
            val local = smartPageSongs?.let { songs ->
                if (songs.isEmpty()) {
                    UiState.Error(text(R.string.no_tracks_here), retryable = false)
                } else {
                    UiState.Success(songs)
                }
            } ?: localPageState(browseId)
            // Reopened by id alone — the player's "Playing from" — a page off
            // the device arrives with only its title, and offline nothing from
            // YouTube or Apple ever lends it a cover. It takes the cover and
            // credit its own card had instead.
            if (local is UiState.Success) {
                val record = Downloads.recordIdOf(browseId)?.let { Downloads.collections.value[it] }
                val group = LocalGroups.groupOf(browseId, local.data)
                if (thumbnailUrl == null) artwork = record?.thumbnailUrl ?: group?.thumbnailUrl
                if (subtitle.isBlank()) credit = (record?.subtitle ?: group?.subtitle)?.ifBlank { null }
            }
            val state = when {
                local != null -> local
                resolved == BrowseType.ARTIST -> {
                    val artistCacheKey = "artist:$browseId"
                    val cachedArtist = readCatalogCache(detailAccountKey, artistCacheKey, ARTIST_CACHE_TTL_MS)
                        ?.let { runCatching { CatalogCacheCodec.readArtist(it.payload) }.getOrNull() }
                    if (detailAccountKey != catalogCacheAccount()) return@launch
                    cachedArtist?.let { cached ->
                        sections = cached.sections
                        artwork = cached.thumbnailUrl
                        name = cached.name
                        description = cached.description
                        subscriberCountText = cached.subscriberCountText
                        monthlyListenerCount = cached.monthlyListenerCount
                        subscription = cached.subscription
                        _detailStack.value = _detailStack.value.map { page ->
                            if (page.browseId == browseId) page.copy(
                                songs = UiState.Success(cached.songs.withArtwork(thumbnailUrl ?: cached.thumbnailUrl)),
                                sections = cached.sections,
                                thumbnailUrl = cached.thumbnailUrl ?: page.thumbnailUrl,
                                title = cached.name ?: page.title,
                                description = cached.description,
                                subscriberCountText = cached.subscriberCountText,
                                monthlyListenerCount = cached.monthlyListenerCount,
                                subscription = cached.subscription,
                            ) else page
                        }
                    }
                    YtMusicRepository.artistPage(browseId).fold(
                        onSuccess = { page ->
                            persistCatalogCache(detailAccountKey, artistCacheKey, CatalogCacheCodec.artist(page))
                            sections = page.sections
                            artwork = page.thumbnailUrl
                            name = page.name
                            description = page.description
                            subscriberCountText = page.subscriberCountText
                            monthlyListenerCount = page.monthlyListenerCount
                            subscription = page.subscription
                            if (page.songs.isEmpty()) {
                                UiState.Error(text(R.string.no_tracks_here), retryable = false)
                            } else {
                                UiState.Success(page.songs.withArtwork(thumbnailUrl ?: artwork))
                            }
                        },
                        onFailure = {
                            if (cachedArtist != null) UiState.Success(cachedArtist.songs.withArtwork(thumbnailUrl ?: cachedArtist.thumbnailUrl))
                            else it.toUiError()
                        },
                    )
                }
                else -> {
                    YtMusicRepository.browseSongs(browseId).fold(
                        onSuccess = { page ->
                            // Free here — the page that returned these rows is
                            // the one thing that states who made the playlist,
                            // so its own menu never has to go and ask. Recorded
                            // even when the listing came back empty.
                            page.owned?.let { setPlaylistOwned(browseId, it) }
                            // Only for the caller that had nothing: a card's own
                            // title is what the user just tapped, and must not
                            // be swapped for the header's wording underneath them.
                            page.header?.let { header ->
                                if (title.isBlank()) name = header.title
                                // Album cards often only carry the artist, while
                                // the page header also carries the release year.
                                // Prefer that richer line so the year appears
                                // directly below the artist on the album page.
                                if (resolved == BrowseType.ALBUM && header.subtitle.isNotBlank()) {
                                    credit = header.subtitle
                                } else if (subtitle.isBlank()) {
                                    credit = header.subtitle
                                }
                                if (thumbnailUrl == null) artwork = header.thumbnailUrl
                            }
                            description = page.description
                            if (page.songs.isEmpty()) {
                                UiState.Error(text(R.string.no_tracks_here), retryable = false)
                            } else {
                                more = page.continuation
                                suggested = page.suggested.withArtwork(thumbnailUrl ?: artwork)
                                library = page.library
                                UiState.Success(page.songs.withArtwork(thumbnailUrl ?: artwork))
                            }
                        },
                        onFailure = {
                            it.toUiError()
                        },
                    )
                }
            }
            if (detailAccountKey != catalogCacheAccount()) return@launch
            // Update by id — the user may have pushed another page meanwhile.
            // A page showing its downloaded copy takes only a real listing: a
            // failed or empty fetch leaves the downloaded tracks up.
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId &&
                    (it.songs is UiState.Loading ||
                        (resolved == BrowseType.ARTIST && state is UiState.Success) ||
                        (onDevice.isNotEmpty() && state is UiState.Success))
                ) {
                    it.copy(
                        songs = state,
                        sections = sections,
                        thumbnailUrl = com.music.audify.data.PlaylistCovers.get(getApplication<Application>(), browseId)
                            ?: artwork ?: it.thumbnailUrl,
                        title = name ?: it.title,
                        subtitle = credit ?: it.subtitle,
                        suggestedSongs = suggested,
                        continuation = more,
                        library = library,
                        description = description,
                        subscriberCountText = subscriberCountText,
                        monthlyListenerCount = monthlyListenerCount,
                        subscription = subscription,
                    )
                } else {
                    it
                }
            }
            if (state is UiState.Error && state.retryable) scheduleNetworkRetry(IllegalStateException(state.message))
            // Continuations are fetched on demand by the detail list as the
            // reader approaches its final few loaded rows. The first page is
            // enough to render the opening viewport; do not eagerly download
            // every remaining page in the background.
        }
    }

    /**
     * A Spotify album, artist or category opened as a native catalogue page.
     * Its metadata and shelves are Spotify's; its playable track rows are
     * resolved through the existing YouTube Music matcher.
     */
    private suspend fun matchSpotifyTrackCached(track: SpotifyTrack): Result<Song?> =
        SpotifyHomeSource.matchTrackCachedResult(track)

    private fun openSpotifyCataloguePage(
        browseId: String,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
        replaceExisting: Boolean = false,
    ) {
        val type = when {
            browseId.startsWith(SPOTIFY_ALBUM_PREFIX) -> BrowseType.ALBUM
            browseId.startsWith(SPOTIFY_ARTIST_PREFIX) -> BrowseType.ARTIST
            else -> BrowseType.OTHER
        }
        val currentPage = _detailStack.value.lastOrNull()
        if (replaceExisting) {
            if (currentPage?.browseId != browseId) return
            _detailStack.value = _detailStack.value.dropLast(1) + currentPage.copy(songs = UiState.Loading)
        } else {
            _detailStack.value += DetailPage(
                browseId = browseId,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl,
                songs = UiState.Loading,
                type = type,
            )
        }

        viewModelScope.launch {
            fun isOpen() = _detailStack.value.any { it.browseId == browseId }
            fun update(transform: (DetailPage) -> DetailPage) {
                _detailStack.value = _detailStack.value.map { page ->
                    if (page.browseId == browseId) transform(page) else page
                }
            }
            val page = runCatching {
                when {
                    browseId.startsWith(SPOTIFY_ALBUM_PREFIX) ->
                        SpotifyPages.album(browseId.removePrefix(SPOTIFY_ALBUM_PREFIX))
                    browseId.startsWith(SPOTIFY_ARTIST_PREFIX) ->
                        SpotifyPages.artist(browseId.removePrefix(SPOTIFY_ARTIST_PREFIX))
                    else -> SpotifyPages.category(browseId.removePrefix(SPOTIFY_CATEGORY_PREFIX))
                }
            }.getOrElse { error ->
                update { it.copy(songs = UiState.Error(error.message ?: text(R.string.failed))) }
                return@launch
            }

            update {
                it.copy(
                    title = page.title.ifBlank { it.title },
                    subtitle = page.subtitle.ifBlank { it.subtitle },
                    thumbnailUrl = page.imageUrl ?: it.thumbnailUrl,
                    sections = page.shelves,
                )
            }

            if (page.tracks.isEmpty()) {
                update {
                    it.copy(songs = if (page.shelves.isEmpty()) {
                        UiState.Error(text(R.string.no_tracks_here), retryable = false)
                    } else {
                        UiState.Success(emptyList())
                    })
                }
                return@launch
            }

            val tracks = page.tracks
            update { it.copy(songs = UiState.Success(tracks.map { track -> track.asPendingSong() })) }
            val gate = Semaphore(SPOTIFY_MATCH_PARALLELISM)
            coroutineScope {
                tracks.forEachIndexed { index, track ->
                    launch {
                        gate.withPermit {
                            if (!isOpen()) return@withPermit
                            val matchResult = matchSpotifyTrackCached(track)
                            val match = matchResult.getOrNull()
                            val resolved = when {
                                match != null -> match.copy(thumbnailUrl = match.thumbnailUrl ?: track.imageUrl)
                                matchResult.isFailure -> {
                                    Log.w(
                                        "SpotifyPage",
                                        "Keeping '${track.title}' pending after a YouTube Music search failure",
                                        matchResult.exceptionOrNull(),
                                    )
                                    track.asPendingSong()
                                }
                                else -> track.asPendingSong().copy(videoId = SPOTIFY_MISSING_PREFIX + track.id)
                            }
                            update { current ->
                                val rows = (current.songs as? UiState.Success<List<Song>>)?.data ?: return@update current
                                if (index !in rows.indices) current else current.copy(
                                    songs = UiState.Success(rows.toMutableList().also { it[index] = resolved }),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * A Spotify playlist opened as an ordinary playlist page.
     *
     * Spotify's rows go up as soon as they are read, each marked as still
     * waiting on its YouTube Music version (see [isMatchPending]); the matches
     * then arrive in order and swap the rows in place, so the page is usable
     * before the last song has been found.
     */
    private fun openSpotifyPage(
        browseId: String,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
        replaceExisting: Boolean = false,
    ) {
        val currentPage = _detailStack.value.lastOrNull()
        if (replaceExisting) {
            if (currentPage?.browseId != browseId) return
            _detailStack.value = _detailStack.value.dropLast(1) + currentPage.copy(songs = UiState.Loading)
        } else {
            _detailStack.value += DetailPage(
                browseId = browseId,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl,
                songs = UiState.Loading,
                type = BrowseType.PLAYLIST,
            )
        }
        viewModelScope.launch {
            val playlistId = browseId.removePrefix(SPOTIFY_PAGE_PREFIX)
            fun open() = _detailStack.value.any { it.browseId == browseId }
            fun setSongs(songs: UiState<List<Song>>) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) it.copy(songs = songs) else it
                }
            }
            // The list only had a thumbnail; the full-size cover replaces it
            // once this page has asked for it.
            launch {
                val cover = runCatching { SpotifyLibrary.cover(playlistId) }.getOrNull() ?: return@launch
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) it.copy(thumbnailUrl = cover) else it
                }
            }
            val tracks = runCatching {
                SpotifyLibrary.tracks(playlistId) { soFar ->
                    setSongs(UiState.Success(soFar.map { it.asPendingSong() }))
                }
            }.getOrElse {
                setSongs(UiState.Error(it.message ?: text(R.string.failed)))
                return@launch
            }
            if (tracks.isEmpty()) {
                setSongs(UiState.Error(text(R.string.spotify_empty_tracks), retryable = false))
                return@launch
            }
            val gate = Semaphore(SPOTIFY_MATCH_PARALLELISM)
            coroutineScope {
                tracks.forEachIndexed { index, track ->
                    launch {
                        gate.withPermit {
                            if (!open()) return@withPermit
                            val matchResult = matchSpotifyTrackCached(track)
                            val match = matchResult.getOrNull()
                            val found = when {
                                match != null -> match.copy(thumbnailUrl = match.thumbnailUrl ?: track.imageUrl)
                                matchResult.isFailure -> {
                                    Log.w(
                                        "SpotifyPage",
                                        "Keeping '${track.title}' pending after a YouTube Music search failure",
                                        matchResult.exceptionOrNull(),
                                    )
                                    track.asPendingSong()
                                }
                                else -> track.asPendingSong().copy(videoId = SPOTIFY_MISSING_PREFIX + track.id)
                            }
                            _detailStack.value = _detailStack.value.map { page ->
                                val list = (page.songs as? UiState.Success<List<Song>>)?.data
                                if (page.browseId == browseId && list != null && index < list.size) {
                                    page.copy(songs = UiState.Success(list.toMutableList().also { it[index] = found }))
                                } else page
                            }
                        }
                    }
                }
            }
        }
    }

    private fun SpotifyTrack.asPendingSong() = Song(
        videoId = SPOTIFY_PENDING_PREFIX + id,
        title = title,
        artist = artist,
        thumbnailUrl = imageUrl,
        durationText = durationMs.takeIf { it > 0 }?.let { ms ->
            "%d:%02d".format(ms / 60000, ms / 1000 % 60)
        },
        albumName = album,
    )

    /**
     * Pushes one album, playlist or artist out of a device folder as a page of
     * its own, with the rows the folder already had in hand — so it opens on
     * its tracks rather than on a skeleton while the folder is read again.
     * [reloadLocalDetail] keeps it current from there, like any `local:` page.
     */
    fun openLocalGroup(group: LocalGroup) {
        if (_detailStack.value.lastOrNull()?.browseId == group.browseId) return
        _detailStack.value += DetailPage(
            browseId = group.browseId,
            title = group.title,
            subtitle = group.subtitle,
            thumbnailUrl = group.thumbnailUrl,
            songs = if (group.songs.isEmpty()) UiState.Error(text(R.string.no_tracks_here), retryable = false) else UiState.Success(group.songs),
            type = group.type,
        )
    }

    /**
     * Membuka halaman Most Played dengan lagu yang sudah ada di kartu, jadi
     * langsung terisi dan mosaic kartu bisa terbang ke sleeve-nya.
     */
    fun openMostPlayed(pick: TopPick, label: String) {
        if (_detailStack.value.lastOrNull()?.browseId == MOST_PLAYED_BROWSE_ID) return
        val songs = pick.songs.map { it.toSong() }
        _detailStack.value += DetailPage(
            browseId = MOST_PLAYED_BROWSE_ID,
            title = pick.title.ifBlank { label },
            subtitle = pick.subtitle,
            thumbnailUrl = pick.images.firstOrNull(),
            songs = if (songs.isEmpty()) UiState.Error(text(R.string.no_tracks_here), retryable = false) else UiState.Success(songs),
            covers = pick.images,
        )
    }

    /**
     * Membuka halaman sebuah Made for You Mix. New Music Mix memakai playlist
     * YouTube-nya; mix lain membuka halaman `local:` yang langsung terisi
     * (Favorites, Replay) atau memuat lagunya dulu (Chill, Friends, Get Up!).
     * Sleeve-nya blob cairan yang sama dengan kartu, jadi cover bisa terbang.
     */
    fun openMix(pick: TopPick, label: String) {
        val id = pick.mixPageId
        if (_detailStack.value.lastOrNull()?.browseId == id) return
        val title = pick.title.ifBlank { label }
        if (!id.startsWith("local:")) {
            openDetail(browseId = id, title = title, subtitle = pick.subtitle, thumbnailUrl = null, mix = title)
            return
        }
        val ready = pick.songs.map { it.toSong() }
        _detailStack.value += DetailPage(
            browseId = id,
            title = title,
            subtitle = pick.subtitle,
            thumbnailUrl = null,
            songs = if (ready.isNotEmpty()) UiState.Success(ready) else UiState.Loading,
            mix = title,
        )
        if (ready.isNotEmpty()) return
        viewModelScope.launch {
            val songs = TopPicks.queue(pick).getOrNull().orEmpty()
            _detailStack.value = _detailStack.value.map { page ->
                if (page.browseId == id) {
                    page.copy(
                        songs = if (songs.isEmpty()) UiState.Error(text(R.string.couldnt_load_tracks), retryable = false) else UiState.Success(songs),
                    )
                } else page
            }
        }
    }

    /** Renames an open page in place — a device playlist, whose title is the store's. */
    fun retitleDetail(browseId: String, title: String) {
        if (title.isBlank()) return
        _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) it.copy(title = title) else it }
    }

    /**
     * Sets or clears (null) the gallery cover of a playlist kept on this device,
     * and restates it on its open page. The cover is stored under the browse id,
     * which is also what [openDetail] looks it up by.
     */
    fun setLocalPlaylistCover(browseId: String, cover: android.net.Uri?) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val url = if (cover != null) {
                com.music.audify.data.PlaylistCovers.save(app, browseId, cover) ?: return@launch
            } else {
                com.music.audify.data.PlaylistCovers.remove(app, browseId)
                null
            }
            com.music.audify.data.spotify.LocalPlaylistStore.setCover(browseId, url)
            val shown = url ?: com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(browseId)
                ?.songs?.firstNotNullOfOrNull { it.thumbnailUrl }
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId) it.copy(thumbnailUrl = shown) else it
            }
        }
    }

    fun reloadLocalDetail(browseId: String) {
        viewModelScope.launch {
            val state = localPageState(browseId) ?: return@launch
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId) {
                    it.copy(songs = state)
                } else it
            }
        }
    }

    /** Retries the visible detail page in place, preserving its navigation position and metadata. */
    fun retryDetail(browseId: String) {
        val page = _detailStack.value.lastOrNull()?.takeIf { it.browseId == browseId } ?: return
        if ((page.songs as? UiState.Error)?.retryable != true) return
        openDetail(
            browseId = page.browseId,
            title = page.title,
            subtitle = page.subtitle,
            thumbnailUrl = page.thumbnailUrl,
            type = page.type,
            mix = page.mix,
            replaceExisting = true,
        )
    }

    /**
     * The listing behind a page whose tracks come from this device or a file
     * server rather than YouTube — a device folder, a release downloaded whole,
     * a playlist in the app's own store, a remote library, or one album or
     * artist grouped out of a folder — or null for every other page.
     *
     * The one place each of those is read, so opening a page, refreshing it
     * and queueing it from a menu can't disagree about what is on it.
     */
    private suspend fun localPageState(browseId: String): UiState<List<Song>>? {
        val context = getApplication<Application>()
        fun nonEmpty(songs: List<Song>, empty: () -> String): UiState<List<Song>> =
            if (songs.isEmpty()) UiState.Error(empty(), retryable = false) else UiState.Success(songs)

        // This shelf identity is not a YouTube browseId. Resolve it only
        // against the locally generated snapshot; never fall through to
        // browseSongs/allSongs and turn a local collection into HTTP 400.
        if (browseId.startsWith("audify-smart:")) {
            val localId = "local:playlist:smart_${browseId.removePrefix("audify-smart:")}"
            val playlist = com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(localId)
                ?: return UiState.Error(text(R.string.no_tracks_here), retryable = false)
            return nonEmpty(playlist.songs) { text(R.string.no_tracks_here) }
        }

        if (OfflinePlaylists.isOfflinePlaylist(browseId)) {
            // A playlist deleted while its page was still reachable — from
            // "Playing from", say — is an empty page, not a YouTube lookup.
            val playlist = OfflinePlaylists.get(browseId)
                ?: return UiState.Error(text(R.string.no_tracks_here), retryable = false)
            return nonEmpty(LocalMediaRepository.present(context, playlist.songs)) {
                text(if (playlist.isLiked) R.string.offline_liked_empty else R.string.offline_playlist_empty)
            }
        }
        com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(browseId)?.let { playlist ->
            return nonEmpty(playlist.songs) { text(R.string.spotify_import_empty_playlist) }
        }
        remoteLibrary(browseId)?.let { return remoteSongsState(it) }
        LocalGroups.folderOf(browseId)?.let { folderId ->
            // Read off a fresh listing of the folder it came from: a grouping
            // has nothing of its own to read, and whatever the folder says
            // when it can't be listed is what this page says too.
            return when (val folder = localPageState(folderId)) {
                is UiState.Success -> nonEmpty(LocalGroups.songsOf(browseId, folder.data)) { text(R.string.no_tracks_here) }
                null -> UiState.Error(text(R.string.no_tracks_here), retryable = false)
                else -> folder
            }
        }
        return when {
            Downloads.recordIdOf(browseId) != null ->
                nonEmpty(downloadedPlaylist(browseId)) { text(R.string.downloaded_playlist_empty) }
            browseId == "local:downloads" ->
                nonEmpty(LocalMediaRepository.getDownloadedSongs(context)) { "No downloaded tracks" }
            browseId == CACHE_FOLDER_BROWSE_ID -> cachedSongsState()
            browseId == "local:all" -> if (!LocalMediaRepository.canReadLocalMusic(context)) {
                UiState.Error(text(R.string.storage_required_read), retryable = false)
            } else {
                nonEmpty(LocalMediaRepository.getLocalMusic(context)) { text(R.string.no_local_audio_found) }
            }
            else -> null
        }
    }

    /**
     * The tracks of the downloaded playlist [browseId] names that are still on
     * disk, in the order the playlist had.
     *
     * The download record already names those files, so opening this page must
     * not scan every unrelated download first. [Downloads.getCollectionSongs]
     * verifies only this collection and still collapses aliases that point to
     * the same saved file.
     *
     * Empty is the honest answer for a record whose files have all been deleted
     * from under it, and callers turn that into an empty-state message rather than
     * into a blank page.
     */
    private suspend fun downloadedPlaylist(browseId: String): List<Song> {
        val id = Downloads.recordIdOf(browseId) ?: return emptyList()
        return Downloads.getCollectionSongs(getApplication(), id)
    }

    /**
     * The downloaded copy of the release YouTube calls [browseId], if there
     * is one. A playlist is filed under whichever id it was downloaded from,
     * which may or may not carry the `VL` its page id does.
     */
    private suspend fun downloadedCopyOf(browseId: String): List<Song> {
        val bare = browseId.removePrefix("VL")
        val id = Downloads.collections.value.keys.firstOrNull { it.removePrefix("VL") == bare } ?: return emptyList()
        return Downloads.getCollectionSongs(getApplication(), id)
    }

    /**
     * The Cached songs folder: the YouTube and JioSaavn tracks the song cache
     * is holding, most recently played first. See [AudioCache.cachedSongs].
     */
    private suspend fun cachedSongsState(): UiState<List<Song>> {
        // A cold offline open can reach this folder before playback has caused
        // AudioCache.initAsync(). Open its disk index on IO before enumerating.
        withContext(Dispatchers.IO) { AudioCache.init(getApplication<Application>()) }
        val songs = AudioCache.cachedSongs().map { it.song }
        return if (songs.isEmpty()) UiState.Error(text(R.string.cached_songs_empty), retryable = false) else UiState.Success(songs)
    }

    /** Called by the detail list when its last few loaded rows approach the viewport. */
    fun loadMoreDetail(browseId: String) {
        val page = _detailStack.value.lastOrNull { it.browseId == browseId } ?: return
        if (page.type != BrowseType.PLAYLIST && page.type != BrowseType.ALBUM) return
        val token = page.continuation ?: return
        if (page.songs !is UiState.Success) return
        val playbackSnapshot = BoundedContextRequests.snapshot.value
        if (playbackSnapshot?.request?.source?.id == browseId && playbackSnapshot.serviceOwned) return
        fillIn(browseId, token, page.thumbnailUrl)
    }

    /** Fetch exactly one continuation page, then wait for the reader to approach its end again. */
    private fun fillIn(browseId: String, token: String, artworkFallback: String?) {
        if (fillInJobs[browseId]?.isActive == true) return
        fillInJobs[browseId] = viewModelScope.launch {
            fun updatePage(transform: (DetailPage) -> DetailPage) {
                _detailStack.value = _detailStack.value.map { page ->
                    if (page.browseId == browseId && page.continuation == token) transform(page) else page
                }
            }
            updatePage { it.copy(isLoadingMore = true) }
            try {
                // Let the first visible batch draw before starting more I/O.
                delay(120)
                // One transient provider failure should not permanently stop a
                // long playlist at the page boundary.
                var fetched: YtMusicRepository.SongPage? = null
                repeat(2) { attempt ->
                    if (fetched == null) {
                        fetched = YtMusicRepository.moreSongs(token).getOrNull()
                        if (fetched == null && attempt == 0) delay(450)
                    }
                }
                val nextPage = fetched ?: return@launch
                currentCoroutineContext().ensureActive()
                val stack = _detailStack.value
                if (stack.none { it.browseId == browseId }) return@launch
                _detailStack.value = stack.map { current ->
                    if (current.browseId != browseId || current.continuation != token) return@map current
                    val existing = (current.songs as? UiState.Success)?.data ?: return@map current
                    val known = existing.mapTo(HashSet()) { it.contextEntryKey() }
                    val added = nextPage.songs
                        .filter { known.add(it.contextEntryKey()) }
                        .withArtwork(artworkFallback)
                    val knownVideoIds = (existing + added).mapTo(HashSet()) { it.videoId }
                    // Suggestions may arrive on a later response than the real tracks.
                    val knownSuggested = current.suggestedSongs.mapTo(HashSet()) { it.videoId }
                    val addedSuggested = nextPage.suggested
                        .filter { it.videoId !in knownVideoIds && knownSuggested.add(it.videoId) }
                        .withArtwork(artworkFallback)
                    // Advance even when this page overlaps rows already loaded.
                    // Only a repeated token is considered exhausted; otherwise
                    // a large playlist can stop before its genuinely new rows.
                    val nextToken = nextPage.continuation?.takeIf { it != token }
                    current.copy(
                        songs = UiState.Success(existing + added),
                        suggestedSongs = current.suggestedSongs + addedSuggested,
                        continuation = nextToken,
                        isLoadingMore = false,
                    )
                }
            } finally {
                // Also clears the indicator when the page is closed or playback
                // takes ownership and cancels this UI-side request.
                _detailStack.value = _detailStack.value.map { page ->
                    if (page.browseId == browseId && page.continuation == token && page.isLoadingMore) {
                        page.copy(isLoadingMore = false)
                    } else page
                }
            }
        }.also { job ->
            job.invokeOnCompletion {
                if (fillInJobs[browseId] === job) fillInJobs.remove(browseId)
            }
        }
    }

    /**
     * Applies the service-owned canonical context to its matching open page.
     *
     * The service only materialises a small queue window, while its registry
     * keeps the complete canonical list. Mirroring that registry here avoids a
     * page that appears to stop growing as soon as playback starts.
     */
    private fun applyBoundedContextSnapshot(snapshot: BoundedContextRequests.Snapshot) {
        val browseId = snapshot.request.source.id ?: return
        val stack = _detailStack.value
        val index = stack.indexOfLast { it.browseId == browseId }
        if (index < 0) return
        val page = stack[index]
        if (page.type != BrowseType.ALBUM && page.type != BrowseType.PLAYLIST) return
        // Exactly one loader advances a continuation. When playback takes
        // ownership, cancel any pending scroll-triggered UI request. The newest
        // token remains on the page so scrolling can resume after the handoff.
        if (snapshot.serviceOwned && snapshot.continuationToken != null) {
            fillInJobs.remove(browseId)?.cancel()
        }
        val existing = (page.songs as? UiState.Success)?.data ?: return
        val known = existing.mapTo(HashSet()) { it.contextEntryKey() }
        val added = snapshot.songs
            .filter { known.add(it.contextEntryKey()) }
            .withArtwork(page.thumbnailUrl)
        // Never move the page's token backwards: a page whose own fill-in is
        // ahead of the service would otherwise hand a later tap a token for
        // songs it already has, which the registry rejects as a duplicate page.
        val continuation = if (snapshot.songs.size >= existing.size) snapshot.continuationToken else page.continuation
        if (added.isEmpty() && page.continuation == continuation) return
        _detailStack.value = stack.toMutableList().also {
            it[index] = page.copy(
                songs = UiState.Success(existing + added),
                continuation = continuation,
            )
        }
    }

    /**
     * Returns the newest page snapshot for a bounded playback handoff. The
     * page's scroll-triggered loader remains available until the service reports
     * that it has taken continuation ownership (see [applyBoundedContextSnapshot]);
     * a playback tap may yet go down another path, so the page keeps its newest
     * token and can resume paging when the reader reaches the end again.
     */
    fun takePlaybackContext(browseId: String): DetailPage? {
        val stack = _detailStack.value
        val index = stack.indexOfLast { it.browseId == browseId }
        if (index < 0) return null
        val mirrored = BoundedContextRequests.snapshot.value
            ?.takeIf { it.request.source.id == browseId }
        if (mirrored != null) {
            applyBoundedContextSnapshot(mirrored)
            return _detailStack.value.getOrNull(index)
        }
        return stack[index]
    }

    /**
     * An album's track listing doesn't repeat the cover on every row — the
     * page carries it once — so rows arrive with no artwork and stay blank
     * through to the queue and the notification. Fall back to the page's.
     */
    private fun List<Song>.withArtwork(fallback: String?): List<Song> {
        if (fallback == null) return this
        return map { if (it.thumbnailUrl == null) it.copy(thumbnailUrl = fallback) else it }
    }

    /**
     * Home and Explore cards don't say what they point at, and an artist
     * fetched as an album only yields the five songs on its landing page.
     * YouTube's browse ids are prefixed by kind, so use that.
     *
     * Public because the long-press menus ask the same question of a card
     * before offering to queue what is behind it — an artist is not a running
     * order, so it gets no queue actions.
     */
    fun browseTypeOf(browseId: String, fallback: BrowseType = BrowseType.OTHER): BrowseType =
        Companion.browseTypeOf(browseId, fallback)

    /**
     * Every track behind an album or playlist, handed to [onResult] once it is
     * all in.
     *
     * What a long-press on a card is acting on. A card has nothing but a browse
     * id — its page was never opened, so there is no track list anywhere to
     * read — and "add this album to the queue" means the whole album, so this
     * follows continuations to the end rather than taking the first page.
     *
     * Runs in [viewModelScope], not the caller's: the sheet the tap came from
     * closes immediately, and a three-hundred-track playlist must not be
     * abandoned halfway because of it.
     */
    fun collectSongs(
        browseId: String,
        artworkFallback: String? = null,
        onResult: (Result<List<Song>>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                when {
                    browseId.startsWith(SPOTIFY_PAGE_PREFIX) ||
                        browseId.startsWith(SPOTIFY_ALBUM_PREFIX) ||
                        browseId.startsWith(SPOTIFY_ARTIST_PREFIX) -> {
                        val tracks = when {
                            browseId.startsWith(SPOTIFY_PAGE_PREFIX) ->
                                SpotifyLibrary.tracks(browseId.removePrefix(SPOTIFY_PAGE_PREFIX))
                            browseId.startsWith(SPOTIFY_ALBUM_PREFIX) ->
                                SpotifyPages.album(browseId.removePrefix(SPOTIFY_ALBUM_PREFIX)).tracks
                            else -> SpotifyPages.artist(browseId.removePrefix(SPOTIFY_ARTIST_PREFIX)).tracks
                        }
                        if (tracks.isEmpty()) throw IllegalStateException("This Spotify collection has no playable tracks")
                        val gate = Semaphore(SPOTIFY_MATCH_PARALLELISM)
                        val matchResults = coroutineScope {
                            tracks.map { track ->
                                async {
                                    gate.withPermit { matchSpotifyTrackCached(track) }
                                }
                            }.awaitAll()
                        }
                        matchResults.firstOrNull { it.isFailure }?.exceptionOrNull()?.let { throw it }
                        val matched = matchResults.mapNotNull { it.getOrNull() }
                        if (matched.isEmpty()) {
                            throw IllegalStateException(
                                "Spotify tracks could not be matched to playable YouTube Music tracks. Retry the collection and select again.",
                            )
                        }
                        matched
                    }
                    else -> when (val local = localPageState(browseId)) {
                        is UiState.Success -> local.data
                        is UiState.Error -> throw IllegalStateException(local.message)
                        UiState.Loading -> throw IllegalStateException(text(R.string.no_tracks_here))
                        null -> if (browseId.startsWith("VL") || browseId.startsWith("PL")) {
                            // Playlist entries can legitimately repeat the same
                            // recording. Preserve each set-video-id so Select
                            // All can remove each selected entry independently.
                            YtMusicRepository.playlistEntries(browseId).getOrElse {
                                YtMusicRepository.allSongs(browseId).getOrThrow()
                            }
                        } else {
                            YtMusicRepository.allSongs(browseId).getOrThrow()
                        }
                    }
                }
            }
            onResult(result.map { it.withArtwork(artworkFallback) })
        }
    }

    /** Pops one page; returns false when there was nothing to pop. */
    fun closeDetail(): Boolean {
        val stack = _detailStack.value
        if (stack.isEmpty()) return false
        _detailStack.value = stack.dropLast(1)
        navigator.onDetailStackShrunk(_detailStack.value.size)
        return true
    }

    /**
     * Loads the channel list, unless it is already in hand.
     *
     * @param force refetch even if it is — after a switch, since the list
     *   itself reports which channel is active.
     */
    fun loadChannels(force: Boolean = false) {
        if (!_signedIn.value) return
        if (_channelsLoading.value) return
        if (!force && _channels.value.isNotEmpty()) return
        viewModelScope.launch {
            _channelsLoading.value = true
            YtMusicRepository.accountChannels()
                .onSuccess {
                    _channels.value = it
                    persistDetectedProfiles(it)
                }
            _channelsLoading.value = false
        }
    }

    /**
     * Acts as [channel] from here on.
     *
     * Everything already on screen belongs to the channel being left — its
     * library, its hearts, its playlists — so the switch clears them and
     * refetches rather than letting the new identity's pages arrive one at a
     * time on top of the old one's.
     */
    fun selectChannel(channel: AccountChannel) {
        val accountId = _activeAccountId.value ?: return
        val profile = YouTubeProfile(
            profileId = profileId(channel.pageId, channel.dataSyncId, channel.name),
            name = channel.name, handle = channel.subtitle, avatar = channel.thumbnailUrl,
            pageId = channel.pageId, dataSyncId = channel.dataSyncId,
            isBrandAccount = channel.pageId != null,
        )
        selectProfile(accountId, profile.profileId, profile)
    }

    /**
     * A session lifted out of the in-app browser — a fresh sign-in, or the same
     * login now pointed at a different channel.
     *
     * One path for both because they differ in exactly one thing: whether the
     * cookie is new. What follows — adopt the identity the captured page
     * reported, remember it, and refetch everything that belongs to a listener
     * — is the same work either way.
     */
    fun onWebSession(
        session: CapturedSession,
        mode: WebSessionMode,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!session.loggedIn) {
            onComplete(false)
            return
        }
        val oldAccountId = _activeAccountId.value
        val oldProfileId = _activeProfileId.value
        viewModelScope.launch {
            // Validate the exact cookie/profile pair before writing any of it.
            // The old implementation persisted first and unconditionally set
            // signedIn=true; a half-finished channel chooser therefore became
            // a durable broken "Personal" account.
            Innertube.cookie = session.cookie
            Innertube.adoptSessionScope(
                pageId = session.pageId,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                visitorData = session.visitorData,
                clientVersion = session.clientVersion,
                loggedIn = true,
            )
            Innertube.selectChannel(session.pageId, session.dataSyncId, session.authUser)

            val account = withTimeoutOrNull(20_000L) {
                var result = YtMusicRepository.account()
                if (result.isFailure) {
                    delay(750L)
                    result = YtMusicRepository.account()
                }
                result.getOrNull()
            }
            if (account == null) {
                restoreActiveSession(oldAccountId, oldProfileId)
                onComplete(false)
                return@launch
            }

            // A channel switch is another identity under the same Google
            // login, never a new Google account. For a fresh sign-in, matching
            // a non-empty email upgrades the existing entry instead of adding
            // a duplicate after cookies rotate.
            val accountId = when (mode) {
                WebSessionMode.SWITCH_CHANNEL -> oldAccountId
                WebSessionMode.SIGN_IN -> authStore.sessions.firstOrNull {
                    account.email.isNotBlank() && it.email.equals(account.email, ignoreCase = true)
                }?.accountId ?: sessionId(session.cookie, null)
            }
            if (accountId == null) {
                restoreActiveSession(oldAccountId, oldProfileId)
                onComplete(false)
                return@launch
            }
            val previous = authStore.sessions.firstOrNull { it.accountId == accountId }
            val selectedProfileId = profileId(session.pageId, session.dataSyncId, account.name)
            val profile = YouTubeProfile(
                profileId = selectedProfileId,
                name = account.name,
                handle = account.email,
                avatar = account.thumbnailUrl,
                pageId = session.pageId,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                isBrandAccount = session.pageId != null,
            )
            val hasRealIdentity = profile.pageId != null || profile.dataSyncId != null
            val profiles = previous?.profiles.orEmpty().filterNot { known ->
                known.profileId == profile.profileId ||
                    (hasRealIdentity && known.profileId.startsWith("profile:"))
            } + profile
            val stored = GoogleAccountSession(
                accountId = accountId,
                cookie = session.cookie,
                name = account.name,
                email = account.email,
                profiles = profiles,
                activeProfileId = profile.profileId,
            )

            val wasSignedIn = _signedIn.value
            if (wasSignedIn) cacheCurrentListener()
            val migrateGuestLibrary = shouldQueueGuestLibraryMigration(wasSignedIn)
            authStore.upsertSession(stored, migrateGuestLibrary = migrateGuestLibrary)
            authStore.cookie = session.cookie // legacy compatibility only
            _googleAccounts.value = authStore.sessions
            _activeAccountId.value = accountId
            _activeProfileId.value = profile.profileId
            _selectedChannelKey.value = profile.profileId
            _selectedChannelName.value = account.name
            _account.value = account
            _channels.value = emptyList()
            _signedIn.value = true

            // Every resolver verdict and personalised page belongs to the
            // identity that was active before validation succeeded.
            StreamResolver.onSessionChanged()
            if (wasSignedIn) clearListenerState()
            reloadForAccount()
            loadChannels(force = true)
            // Guest playlists live in LocalPlaylistStore until an account is
            // available. Snapshot them only after the validated account/profile
            // has been persisted, so the outbox is always scoped to this identity.
            if (migrateGuestLibrary) {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching {
                        com.music.audify.data.local.LocalFirstRepository.initialize(getApplication())
                        com.music.audify.data.local.LocalFirstRepository.enqueueLibrarySnapshot(
                            stored,
                            profile.profileId,
                        )
                        authStore.pendingGuestLibraryMigration = false
                    }.onFailure {
                        Log.e("Audify", "Guest library migration could not be queued", it)
                    }
                }
            }
            onComplete(true)
        }
    }

    /** Put request signing back exactly as it was after a rejected candidate. */
    private fun restoreActiveSession(accountId: String?, selectedProfileId: String?) {
        val account = authStore.sessions.firstOrNull { it.accountId == accountId }
        val profile = account?.profiles?.firstOrNull { it.profileId == selectedProfileId }
        Innertube.cookie = account?.cookie
        Innertube.selectChannel(profile?.pageId, profile?.dataSyncId, profile?.authUser)
    }

    /** Selects an identity without ever allowing a response to replace it. */
    fun selectProfile(accountId: String, selectedProfileId: String, supplied: YouTubeProfile? = null) {
        val source = _googleAccounts.value.firstOrNull { it.accountId == accountId } ?: return
        val profile = supplied ?: source.profiles.firstOrNull { it.profileId == selectedProfileId } ?: return
        if (accountId == _activeAccountId.value && profile.profileId == _activeProfileId.value) return
        cacheCurrentListener()
        val index = source.profiles.indexOfFirst { it.profileId == profile.profileId }
        val updatedProfiles = if (index >= 0) {
            source.profiles.toMutableList().apply { set(index, profile) }
        } else {
            source.profiles + profile
        }
        val updated = source.copy(
            profiles = updatedProfiles,
            activeProfileId = profile.profileId,
        )
        authStore.upsertSession(updated)
        authStore.select(accountId, profile.profileId)
        _googleAccounts.value = authStore.sessions
        _activeAccountId.value = accountId
        _activeProfileId.value = profile.profileId
        authStore.cookie = updated.cookie
        Innertube.cookie = updated.cookie
        Innertube.selectChannel(profile.pageId, profile.dataSyncId, profile.authUser)
        _selectedChannelKey.value = profile.profileId
        _selectedChannelName.value = profile.name
        StreamResolver.onSessionChanged()
        clearListenerState(restoreCached = true)
        reloadForAccount()
    }

    /** Returns false at an edge, allowing the avatar to play its elastic cue. */
    fun stepProfile(forward: Boolean): Boolean {
        val target = adjacentProfile(_googleAccounts.value, _activeAccountId.value, _activeProfileId.value, forward)
            ?: return false
        selectProfile(target.first, target.second)
        return true
    }

    fun removeAccount(accountId: String) {
        val fallback = authStore.removeAccount(accountId)
        _googleAccounts.value = authStore.sessions
        if (fallback == null) { signOut(); return }
        selectProfile(fallback.accountId, fallback.activeProfileId ?: fallback.profiles.firstOrNull()?.profileId ?: return)
    }

    private fun persistDetectedProfiles(channels: List<AccountChannel>) {
        val accountId = _activeAccountId.value ?: return
        val current = authStore.sessions.firstOrNull { it.accountId == accountId } ?: return
        val detected = channels.map { channel -> YouTubeProfile(
            profileId(channel.pageId, channel.dataSyncId, channel.name), channel.name, channel.subtitle,
            channel.thumbnailUrl, channel.pageId, channel.dataSyncId,
            isBrandAccount = channel.pageId != null,
        ) }
        // A profile captured before its channel existed carries a provisional,
        // name-hash id (see profileId()) rather than the pageId/dataSyncId Google
        // reports here once the channel is live. Once Google actually reports a
        // channel, that placeholder is stale — it would have been listed here
        // too if it still lacked real ids — and it's dropped rather than kept
        // alongside the identity it was standing in for. An empty response
        // (channel not created yet, or a transient miss) must never drop it.
        val stalePlaceholder = if (detected.isEmpty()) emptySet() else current.profiles
            .filter { it.profileId.startsWith("profile:") }
            .map { it.profileId }
            .toSet()
        // Keep the captured active identity if Google's endpoint temporarily
        // omits it; an empty/partial response must never erase a selection.
        val profiles = (current.profiles.filter { known ->
            known.profileId !in stalePlaceholder && detected.none { it.profileId == known.profileId }
        } + detected)
        val selected = when {
            current.activeProfileId != null && current.activeProfileId !in stalePlaceholder -> current.activeProfileId
            current.activeProfileId in stalePlaceholder -> detected.singleOrNull()?.profileId
            else -> null
        } ?: profiles.firstOrNull()?.profileId
        authStore.upsertSession(current.copy(profiles = profiles, activeProfileId = selected), activate = false)
        _googleAccounts.value = authStore.sessions
    }

    /**
     * Drops everything on screen that belongs to the identity being left.
     *
     * The hearts, the playlists and the library are all answers to "who is
     * asking", so keeping them across a switch shows the new channel the old
     * one's music until each page happens to be refetched.
     */
    private fun cacheCurrentListener() {
        val key = listenerKey() ?: return
        listenerCache[key] = ListenerSnapshot(
            _account.value, _library.value, _history.value, _playlists.value, _playlistOwned.value,
        )
    }

    private fun listenerKey(): String? = _activeAccountId.value?.let { accountId ->
        _activeProfileId.value?.let { profileId -> "$accountId:$profileId" }
    }

    private fun clearListenerState(restoreCached: Boolean = false) {
        networkRecoveryJob?.cancel()
        networkRecoveryJob = null
        homeCacheHydrationJob?.cancel()
        homeCacheHydrationJob = null
        homeRecentsJob?.cancel()
        homeRecentsJob = null
        historyLoadJob?.cancel()
        historyLoadJob = null
        // Invalidate in-flight typeahead and addon work before the new listener
        // begins loading. A late completion must never paint another profile's
        // suggestions over the newly selected account.
        newestSuggestRequestId.incrementAndGet()
        addonSearchJob?.cancel()
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        _results.value = null
        searchSession = null
        if (_detailStack.value.isNotEmpty()) {
            _detailStack.value = emptyList()
            navigator.onDetailStackShrunk(0)
        }
        _account.value = null
        likedSyncJob?.cancel()
        LikeState.clear()
        _playlistsLoading.value = false
        _playlists.value = emptyList()
        _playlistOwned.value = emptyMap()
        ownershipInFlight.clear()
        _songMenu.value = null
        _library.value = UiState.Loading
        libraryRequested = false
        _history.value = UiState.Loading
        if (restoreCached) listenerCache[listenerKey()]?.let { cached ->
            _account.value = cached.account
            _library.value = cached.library
            _history.value = cached.history
            _playlists.value = cached.playlists
            _playlistOwned.value = cached.owned
        }
    }

    /**
     * Everything that is "the signed-in listener's", refetched.
     *
     * The scope comes first, and inside one coroutine rather than beside them:
     * which channel the session acts as decides what "the library" and "the
     * history" even refer to, so loading them first and scoping second shows
     * the listener the wrong account's music and then silently disagrees with
     * itself.
     */
    private fun reloadForAccount() {
        viewModelScope.launch {
            Innertube.ensureSessionScope()
            loadHome()
            loadLibrary()
            loadAccount()
            loadPlaylists()
        }
    }

    fun signOut() {
        // In a multi-account install, sign out removes only the current Google
        // session and restores another one. A legacy single-account install
        // retains the familiar full sign-out behaviour.
        val current = _activeAccountId.value
        if (current != null && authStore.sessions.size > 1) {
            removeAccount(current)
            return
        }
        authStore.signOut()
        Innertube.cookie = null
        // The mirror image: verdicts reached with a session in hand say nothing
        // about what an anonymous walk will be told, and the clients stood down
        // for refusing the session deserve a fresh hearing without it.
        StreamResolver.onSessionChanged()
        _signedIn.value = false
        _account.value = null
        Innertube.selectChannel(null, null)
        _channels.value = emptyList()
        _selectedChannelKey.value = null
        _selectedChannelName.value = null
        _googleAccounts.value = emptyList()
        _activeAccountId.value = null
        _activeProfileId.value = null
        clearListenerState()
        loadHome()
    }

    private fun scheduleNetworkRetry(failure: Throwable) {
        if (NetworkConnectivity.status.value.isOnline && failure.toUiError().retryable &&
            networkRecoveryJob?.isActive != true
        ) startNetworkRecovery()
    }

    private fun Throwable.toUiError(): UiState.Error {
        val chain = generateSequence(this) { it.cause }.toList()
        val messageText = chain.mapNotNull { it.message }.joinToString(" ")
        val status = Regex("\\b([45]\\d{2})\\b")
            .find(messageText)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val message = when {
            status == 401 || status == 403 -> text(R.string.youtube_request_rejected)
            status == 429 -> "The service is rate limiting requests. Try again shortly."
            status != null && status >= 500 -> "The service is temporarily unavailable (HTTP $status)."
            chain.any { it is java.net.SocketTimeoutException } -> "The catalogue request timed out."
            chain.any { it is java.net.UnknownHostException } -> if (!NetworkConnectivity.status.value.isOnline) {
                text(R.string.no_internet_connection)
            } else {
                "The catalogue host could not be resolved."
            }
            chain.any { it is java.net.ConnectException } -> if (!NetworkConnectivity.status.value.isOnline) {
                text(R.string.no_internet_connection)
            } else {
                "The catalogue service could not be reached."
            }
            !NetworkConnectivity.status.value.isOnline && chain.any { it is java.io.IOException } ->
                text(R.string.no_internet_connection)
            else -> messageText.ifBlank { text(R.string.something_went_wrong) }
        }
        return UiState.Error(message, retryable = isRetryableHttpStatus(status))
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)
}

internal fun networkRetryDelayMs(attempt: Int, randomUnit: Double = kotlin.random.Random.nextDouble()): Long {
    val base = (1_000L shl attempt.coerceIn(0, 4)).coerceAtMost(16_000L)
    val jitter = 0.8 + randomUnit.coerceIn(0.0, 1.0) * 0.4
    return (base * jitter).toLong().coerceIn(750L, 20_000L)
}

internal fun shouldRecoverOnNetworkTransition(wasOnline: Boolean, isOnline: Boolean): Boolean =
    !wasOnline && isOnline

internal fun isRetryableHttpStatus(status: Int?): Boolean = when {
    status == null -> true
    status == 408 || status == 425 || status == 429 -> true
    status in 400..499 -> false
    status >= 500 -> true
    else -> true
}

/**
 * What one lyrics lookup for the playing track was made under. The order and
 * the syllable preference pick a different answer from the same providers, so
 * a change in either is a new lookup, as switching a source on or off is.
 */
internal fun lyricsLookupKey(
    videoId: String,
    sources: Set<LyricsSource>,
    order: List<LyricsSource>,
    prioritizeSyllableSync: Boolean,
): List<Any> = listOf(videoId, sources, order, prioritizeSyllableSync)
