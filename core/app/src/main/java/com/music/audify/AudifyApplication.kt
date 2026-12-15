// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.ui.motion.MotionTokens

import android.app.ActivityManager
import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import com.music.audify.auth.AuthStore
import com.music.audify.auth.SignedIn
import com.music.audify.data.DebugLog
import com.music.audify.data.Http
import com.music.audify.data.lyrics.LyricsTranslation
import com.music.audify.data.lyrics.LyricsDiskCache
import androidx.appcompat.app.AppCompatDelegate
import com.music.audify.ui.player.AndroidPlayerHost
import com.music.audify.ui.player.PlayerPlatform
import com.music.audify.data.canvas.CanvasCache
import com.music.audify.data.smb.SmbCoverFetcher
import com.music.audify.data.webdav.WebDavCoilAuth
import com.music.audify.data.canvas.SpotifyToken
import com.music.audify.data.spotify.SpotifyLibrary
import com.music.audify.playback.AudioCache
import com.music.audify.playback.LastPlayed
import com.music.audify.playback.BoundedContextPersistence
import com.music.audify.playback.OriginalVersion
import com.music.audify.data.innertube.Innertube
import com.music.audify.data.innertube.AndroidStreamHooks
import com.music.audify.data.listentogether.ListenTogether
import com.music.audify.data.scrobbling.LastFM
import com.music.audify.data.settings.AppSettings
import com.music.audify.data.settings.SearchHistory
import com.music.audify.data.sources.SourceRegistry
import com.music.audify.data.stats.ArtistFacts
import com.music.audify.data.stats.ListeningStats
import com.music.audify.download.Downloads
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

internal const val IMAGE_MEMORY_CACHE_HEAP_FRACTION = 0.25
internal const val LOW_RAM_IMAGE_MEMORY_CACHE_HEAP_FRACTION = 0.15

internal fun imageMemoryCacheHeapFraction(isLowRamDevice: Boolean): Double =
    if (isLowRamDevice) LOW_RAM_IMAGE_MEMORY_CACHE_HEAP_FRACTION else IMAGE_MEMORY_CACHE_HEAP_FRACTION

class AudifyApplication : Application(), SingletonImageLoader.Factory {

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        // Resolve the persisted app theme before Android creates the launch
        // window, so the platform splash uses Audify's theme rather than only
        // the device's light/dark setting.
        runCatching {
            val mode = getSharedPreferences("audify_settings", MODE_PRIVATE)
                .getString("theme_mode", "DARK")
            AppCompatDelegate.setDefaultNightMode(
                when (mode) {
                    "LIGHT" -> AppCompatDelegate.MODE_NIGHT_NO
                    "SYSTEM" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    else -> AppCompatDelegate.MODE_NIGHT_YES
                },
            )
        }.onFailure { android.util.Log.w("Audify", "Could not resolve startup theme", it) }
        // A removed or duplicated launcher alias must not leave the user with
        // no icon (or several); normalise the effective package-manager state.
        runCatching { AppIcon.repairLauncherOnAppUpdate(this) }
            .onFailure { android.util.Log.w("Audify", "Launcher icon state repair failed", it) }
        // The player is drawn by the shared UI module; this is what it reads
        // underneath — settings, the Canvas decoder, outputs, the party.
        AndroidStreamHooks.installEarly()
        PlayerPlatform.install(AndroidPlayerHost(this))
        com.music.audify.ui.AppUi.install(com.music.audify.ui.AndroidAppUiHost)
        // The shared data layer (lyrics, the YouTube Music client) logs to
        // logcat on debug builds only, as the app's own DebugLog always has.
        if (BuildConfig.DEBUG) {
            DebugLog.sink = DebugLog.Sink { level, tag, message, error ->
                when (level) {
                    'D' -> android.util.Log.d(tag, message, error)
                    'I' -> android.util.Log.i(tag, message, error)
                    'W' -> android.util.Log.w(tag, message, error)
                    else -> android.util.Log.e(tag, message, error)
                }
            }
        }
        // The Spotify library and import live in the shared module; the tokens are the WebView's.
        SpotifyLibrary.auth = object : SpotifyLibrary.Auth {
            override suspend fun tokens(): SpotifyLibrary.Tokens? =
                SpotifyToken.accessToken()?.let { SpotifyLibrary.Tokens(it, SpotifyToken.clientToken()) }

            override suspend fun anonymousTokens(): SpotifyLibrary.Tokens? =
                SpotifyToken.anonymousToken()?.let { SpotifyLibrary.Tokens(it, SpotifyToken.clientToken()) }

            override suspend fun invalidate() = SpotifyToken.invalidate()
        }
        SpotifyLibrary.operationHash = com.music.audify.data.spotify.SpotifyOps::hash
        // The per-app language picker, which YouTube Music's `hl` follows.
        // Full tag (zh-Hant / zh-Hans preserved); Innertube maps to hl/gl.
        Innertube.appLanguage = { AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag() }
        migrateScriptOnlyAppLocale()
        LyricsTranslation.cacheDir = cacheDir
        // Successful lyric lookups are shared by the player and service. Give
        // the existing bounded disk cache its app-private location before either
        // side can request lyrics; cache I/O itself runs on Dispatchers.IO.
        LyricsDiskCache.dir = java.io.File(cacheDir, "lyrics")
        // PlaybackService shares this process, so seeding the cookie here means
        // stream resolution is authenticated from the first play onwards.
        authStore = AuthStore(this)
        // One process-wide network observer for feed recovery and connection UI.
        // It is independent of the media session and is safe on the app's min API 26.
        com.music.audify.data.NetworkConnectivity.initialize(this)
        // Open the persistent audio-cache index during cold startup, off the
        // main thread. Cached songs must be discoverable before playback starts.
        com.music.audify.playback.AudioCache.initAsync(this)
        // Cheap context registration only; device callbacks remain lazy.
        com.music.audify.playback.audio.LosslessOutput.provideContext(this)
        // Opened off the main thread, alongside everything below: none of these
        // reads a setting or the session, and between them they are the slowest
        // opens at startup — SourceRegistry's encrypted store most of all.
        // Started only once [AuthStore] exists, because both encrypted stores
        // share one keystore master key and a first launch must not have two
        // threads racing to create it. Home does not depend on either store;
        // playback uses the default resolver until these are ready.
        thread(name = "startup-init", priority = Thread.MIN_PRIORITY) {
            // Keep optional source bootstrap below the UI scheduler. These
            // stores are not required to draw Home, and encrypted preference
            // reads can otherwise compete with first-frame work on slower CPUs.
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            // They are independent initializers: a corrupt/unavailable source
            // store must not prevent InnerTubeX from being configured (or vice
            // versa). Log each failure rather than silently killing this worker.
            runCatching { SourceRegistry.init(this) }
                .onFailure { android.util.Log.e("Audify", "Source registry initialization failed", it) }
            runCatching { AndroidStreamHooks.initInnerTubeX(this) }
                .onFailure { android.util.Log.e("Audify", "InnerTubeX initialization failed", it) }
        }
        // Migration-safe: an old single cookie becomes the first encrypted
        // session, while newer installs restore the profile the listener chose.
        val restoredSession = authStore.activeSession
        if (restoredSession != null && authStore.activeAccountId == null) {
            authStore.select(restoredSession.accountId, restoredSession.activeProfileId)
        }
        authStore.cookie = restoredSession?.cookie
        Innertube.cookie = restoredSession?.cookie
        // MainViewModel and PlaybackService share this value. Seed it from the
        // session already restored above instead of reopening/parsing encrypted
        // preferences during the first Activity composition.
        SignedIn.initialize(restoredSession?.cookie?.let(AuthStore::hasApiSid) == true)
        // Which account that cookie actually acts as. Read here rather than on
        // demand so the answer is usually in hand before the first request needs
        // it: a play registered under the wrong account is indistinguishable, to
        // the listener, from one that was never registered at all. Fire and
        // forget — every caller works without it, just less precisely.
        if (restoredSession != null) {
            // After the cookie, never before: setting the cookie clears any
            // channel the last session was acting as, so restoring the choice
            // first would restore it into the value about to be wiped.
            restoredSession.profiles.firstOrNull { it.profileId == restoredSession.activeProfileId }
                ?.let { Innertube.selectChannel(it.pageId, it.dataSyncId, it.authUser) }
            CoroutineScope(Dispatchers.IO).launch { Innertube.ensureSessionScope() }
        }
        AppSettings.init(this, authStore)
        com.music.audify.data.storage.CacheCleanupScheduler.schedule(this)
        // Room's compatibility mirror uses the actual qualified play counts
        // from the listening-statistics store. Open it before Room starts.
        ListeningStats.init(this)
        // Keep release checks alive across app closes and device reboots. The
        // worker downloads and verifies APKs only; installation remains manual.
        com.music.audify.data.AppUpdateScheduler.sync(this)
        com.music.audify.data.podcast.PodcastRepository.initialize(this)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val local = com.music.audify.data.local.LocalFirstRepository
                local.initialize(this@AudifyApplication)
                // Recover only a pending guest-to-account migration. Never
                // snapshot every local playlist on ordinary launches/account
                // switches: that could copy one account's local data to another.
                val session = authStore.activeSession
                val profileId = authStore.activeProfileId ?: session?.activeProfileId
                if (authStore.pendingGuestLibraryMigration && session != null && profileId != null &&
                    session.profiles.any { it.profileId == profileId }
                ) {
                    local.enqueueLibrarySnapshot(session, profileId)
                    authStore.pendingGuestLibraryMigration = false
                }
            }.onFailure {
                android.util.Log.e("Audify", "Local Room initialization or account sync enqueue failed", it)
            }
        }
        // Restores a party this device is still a member of, so a process death
        // mid-session is something the rest of the party never sees. The socket
        // and the clock offset are not restored — both are re-established on
        // the next connect, which is the only way to be sure they are current.
        ListenTogether.init(this)
        SearchHistory.init(this)
        LastPlayed.init(this)
        BoundedContextPersistence.init(this)
        com.music.audify.playback.PartyPersonalQueueStash.init(this)
        // Which tracks the listener has reverted to YouTube's own upload. Read
        // by [Song.toMediaItem], so it has to be open before the restart
        // snapshot below is turned back into queue items.
        OriginalVersion.init(this)
        // What's already saved to Downloads, so the song menu can say so
        // without a media-store query per row.
        Downloads.init(this)
        // The downloaded-playlist switch is backed by WorkManager. Register
        // its periodic worker and foreground catch-up hook after both settings
        // and the Downloads collection index have been restored.
        com.music.audify.download.PlaylistSync.init(this)
        // After AppSettings, whose switch decides whether half of it runs.
        ArtistFacts.init(this)
        // AudioCache is opened after Home's first frame (or on a service-only
        // playback start), so its disk-index scan cannot compete with launch.
        // The offscreen WebView that mints a Spotify access token from the
        // listener's own session cookie needs a Context, and nothing in the
        // suspend call chain that reaches it (a track's canvas lookup) has
        // one to hand — see SpotifyToken's doc for why.
        SpotifyToken.init(this)
        com.music.audify.data.spotify.SpotifyOps.init(this)
        // Keep the install-version marker used by onboarding migration. Do not
        // clear Coil's memory/disk caches on ordinary updates: doing so here
        // performs disk I/O during Application startup and forces every cover
        // to be fetched and decoded again after each version bump.
        AppSettings.consumeVersionUpdate(BuildConfig.VERSION_CODE)
        // Initialize LastFM with saved settings if available
        initLastfm()
        // The public "apps open right now" count; see Presence.
        com.music.audify.data.presence.AndroidPresence.install(this)
        // Source configuration and InnerTubeX are independent of drawing Home.
        // Their initialisation started above and must not hold Activity startup.
        // Canvas cache index replay is non-critical for first paint. Keep it on
        // a background-priority thread so it cannot crowd the UI scheduler.
        thread(name = "canvas-cache-init", priority = Thread.MIN_PRIORITY) {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            runCatching { CanvasCache.init(this) }
                .onFailure { android.util.Log.w("Audify", "Canvas cache initialization failed", it) }
        }
    }

    /**
     * Coil-specific request client derived from the shared playback transport.
     * It keeps Coil's identifying User-Agent while reusing Http's dispatcher
     * and connection pool rather than opening another pool for artwork.
     *
     * Wikimedia (which serves signature art) answers generic clients with
     * HTTP 403 under its User-Agent policy, so every image request carries an
     * identifying agent. Anything else falls through to Coil's own fetchers.
     */
    private val coilHttpClient: OkHttpClient by lazy {
        Http.client.newBuilder()
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header(
                            "User-Agent",
                            "Audify/${BuildConfig.VERSION_NAME} (Android; +https://github.com/sachit1751-art/Audify)",
                        )
                        .build(),
                )
            }
            .build()
    }

    /**
     * Artwork loading, which was previously left entirely on Coil's defaults.
     *
     * The defaults aren't unreasonable, but the disk cache is sized at 2% of
     * free space — which on a full phone is the 10MB floor, a few screens of
     * covers, and covers are exactly the thing worth still having tomorrow.
     * Naming a directory alongside it keeps that cache somewhere identifiable
     * rather than in the process's temp dir.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            // Covers on the WebDAV server need the credential or every one
            // of them 401s — which reads as "this track has no artwork".
            // Coil's own transport never sees Http.client's interceptor, so
            // the header is attached per request instead. See WebDavCoilAuth.
            .components {
                add(WebDavCoilAuth())
                // Covers filed on the SMB share; anything else falls
                // through to Coil's own fetchers. See SmbCoverFetcher.
                add(SmbCoverFetcher.Factory())
                // Artist signatures are usually SVG, which Coil can't
                // decode without this. See ArtistSignatureRepository.
                add(SvgDecoder.Factory())
                // Wikimedia 403s Coil's default client; see [coilHttpClient].
                add(OkHttpNetworkFetcherFactory(callFactory = { coilHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(
                        context,
                        imageMemoryCacheHeapFraction(
                            context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true,
                        ),
                    )
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            // Covers arriving with a hard cut read as the list flickering as
            // it scrolls; a short fade reads as them developing.
            .crossfade(MotionTokens.ARTWORK_CROSSFADE_MS)
            .build()

    private fun initLastfm() {
        val sessionKey = AppSettings.lastfmSessionKey.value
        if (sessionKey.isBlank()) return
        val endpoint = AppSettings.lastfmEndpoint.value.ifBlank { LastFM.DEFAULT_API_ENDPOINT }
        val apiKey = AppSettings.lastfmApiKey.value.trim()
        val secret = AppSettings.lastfmSecret.value.trim()
        if (apiKey.isBlank() || secret.isBlank()) return
        LastFM.configure(
            endpoint = endpoint,
            apiKey = apiKey,
            secret = secret,
            sessionKey = sessionKey,
        )
    }

    companion object {
        lateinit var authStore: AuthStore
            private set

        /**
         * One-time move from region-less script tags to regional ones.
         *
         * Early builds of the Simplified/Traditional picker stored `zh-Hant` /
         * `zh-Hans`. Android Views resolve those (script qualifiers), but the
         * shared Compose resources only match language + region — so Settings
         * read Traditional while the player read Simplified. Regional tags
         * match on both systems. Bare `zh` is left alone: it historically
         * meant Simplified.
         */
        private fun migrateScriptOnlyAppLocale() {
            val current = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
            val replacement = when (current) {
                "zh-Hant" -> "zh-TW"
                "zh-Hans" -> "zh-CN"
                else -> return
            }
            AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(replacement),
            )
        }
    }
}
