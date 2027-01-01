package com.music.audify.data.discord

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Build
import com.music.audify.BuildConfig
import com.discord.socialsdk.DiscordSocialSdkInit
import java.lang.ref.WeakReference
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.music.audify.data.model.Song
import com.music.audify.download.DownloadSession

/** Optional Discord runtime state, surfaced in the Discord integration settings. */
internal sealed interface DiscordComponentState {
    data object NotDownloaded : DiscordComponentState
    data object Downloading : DiscordComponentState
    data object Ready : DiscordComponentState
    data class Failed(val reason: String) : DiscordComponentState
}

/** Thin main-thread bridge to Discord Social SDK 1.10's Android RPC transport. */
internal object DiscordSocialPresence {
    const val SESSION_ID = "audify.discord.runtime"
    private const val APPLICATION_ID = 1571895598062506015L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val nativeLoadLock = Any()
    private val nativeReadyActions = mutableListOf<() -> Unit>()
    private val _componentState = MutableStateFlow<DiscordComponentState>(DiscordComponentState.NotDownloaded)
    val componentState: StateFlow<DiscordComponentState> = _componentState.asStateFlow()
    @Volatile private var nativeLibraryLoaded = false
    private var nativeLibraryLoading = false
    @Volatile private var currentActivity = WeakReference<Activity>(null)
    private var initialized = false
    private var callbacksScheduled = false
    private var presenceActive = false
    private var callbackGraceDeadline = 0L
    private var requestGeneration = 0L
    private val sessionSong = Song(
        videoId = SESSION_ID,
        title = "Discord Rich Presence component",
        artist = "Discord integration",
        thumbnailUrl = null,
    )

    private val callbackPump = object : Runnable {
        override fun run() {
            if (!initialized) {
                callbacksScheduled = false
                return
            }
            runCatching { nativeRunCallbacks() }
            if (presenceActive || SystemClock.uptimeMillis() < callbackGraceDeadline) {
                mainHandler.postDelayed(this, CALLBACK_INTERVAL_MS)
            } else {
                callbacksScheduled = false
            }
        }
    }

    /** The SDK's Android RPC binder obtains its Activity from this registration. */
    fun attachActivity(activity: Activity) {
        // Do not load the 30 MB native SDK while Android is creating the first
        // frame. Remember the Activity cheaply and register it only when the
        // listener actually enables/publishes Discord Rich Presence.
        currentActivity = WeakReference(activity)
        if (nativeLibraryLoaded) {
            mainHandler.post { registerCurrentActivity() }
        }
    }

    /** Let the settings screen download/verify the optional runtime without waiting for playback. */
    fun prepare(context: Context) {
        (context as? Activity)?.let(::attachActivity)
        DownloadSession.queued(sessionSong)
        mainHandler.post {
            runWhenNativeReady {
                registerCurrentActivity()
            }
        }
    }

    fun update(
        details: String?,
        state: String?,
        imageUrl: String?,
        imageTooltip: String?,
        detailsUrl: String,
        startMs: Long,
        endMs: Long,
        showArtwork: Boolean,
        showElapsedTime: Boolean,
        activityType: Int,
        useDetails: Boolean,
        button1Label: String?,
        button1Url: String?,
        button2Label: String?,
        button2Url: String?,
    ) {
        mainHandler.post {
            val generation = ++requestGeneration
            if (com.music.audify.BuildConfig.DEBUG) {
                android.util.Log.d(TAG, "Presence update queued (generation=$generation)")
            }
            runWhenNativeReady {
                // An update can be queued while the native SDK is loading. If
                // playback stopped or the track changed before loading finished,
                // never publish that stale queued payload.
                if (generation != requestGeneration) {
                    if (com.music.audify.BuildConfig.DEBUG) {
                        android.util.Log.d(TAG, "Dropped stale presence update (generation=$generation)")
                    }
                    return@runWhenNativeReady
                }
                if (!initialized) {
                    registerCurrentActivity()
                    initialized = runCatching { nativeInitialize(APPLICATION_ID) }
                        .onFailure { android.util.Log.w(TAG, "Discord SDK initialization failed", it) }
                        .getOrDefault(false)
                }
                if (!initialized) return@runWhenNativeReady
                presenceActive = true
                ensureCallbackPump()
                if (com.music.audify.BuildConfig.DEBUG) {
                    android.util.Log.d(TAG, "Dispatching current presence to native RPC")
                }
                runCatching {
                    nativeUpdate(
                        details, state, imageUrl, imageTooltip, detailsUrl,
                        startMs, endMs, showArtwork, showElapsedTime, activityType, useDetails,
                        button1Label, button1Url, button2Label, button2Url,
                    )
                }.onFailure { android.util.Log.w(TAG, "Discord presence update failed", it) }
            }
        }
    }

    fun clear() {
        mainHandler.post {
            // Invalidate any update waiting for the native library to load.
            requestGeneration++
            if (com.music.audify.BuildConfig.DEBUG) {
                android.util.Log.d(TAG, "Presence clear requested")
            }
            if (!nativeLibraryLoaded || !initialized) return@post
            presenceActive = false
            callbackGraceDeadline = SystemClock.uptimeMillis() + CLEAR_CALLBACK_GRACE_MS
            runCatching { nativeClear() }
            ensureCallbackPump()
        }
    }

    private fun ensureCallbackPump() {
        if (callbacksScheduled) return
        callbacksScheduled = true
        mainHandler.post(callbackPump)
    }

    private fun registerCurrentActivity() {
        currentActivity.get()?.let { activity ->
            runCatching { DiscordSocialSdkInit.setEngineActivity(activity) }
                .onFailure { android.util.Log.w(TAG, "Discord Activity registration failed", it) }
        }
    }

    /** Load Discord's large native SDK off the UI thread, on first real use only. */
    private fun runWhenNativeReady(action: () -> Unit) {
        synchronized(nativeLoadLock) {
            if (nativeLibraryLoaded) {
                _componentState.value = DiscordComponentState.Ready
                DownloadSession.done(SESSION_ID)
                action()
                return
            }
            nativeReadyActions += action
            if (nativeLibraryLoading) return
            nativeLibraryLoading = true
        }
        thread(name = "discord-native-load", priority = Thread.MIN_PRIORITY) {
            _componentState.value = DiscordComponentState.Downloading
            DownloadSession.running(SESSION_ID, 0f)
            val result = runCatching { downloadAndLoadNativeLibraries() }
            result.onFailure { android.util.Log.w(TAG, "Discord component download/load failed", it) }
            val loaded = result.isSuccess
            _componentState.value = result.fold(
                onSuccess = { DiscordComponentState.Ready },
                onFailure = { DiscordComponentState.Failed(it.message ?: "Download failed") },
            )
            result.fold(
                onSuccess = { DownloadSession.done(SESSION_ID) },
                onFailure = { DownloadSession.failed(SESSION_ID, it.message ?: "Discord component download failed") },
            )
            mainHandler.post {
                val actions = synchronized(nativeLoadLock) {
                    nativeLibraryLoading = false
                    nativeLibraryLoaded = loaded
                    nativeReadyActions.toList().also { nativeReadyActions.clear() }
                }
                if (loaded) actions.forEach { it() }
            }
        }
    }

    /** Fetch the ABI-matched Discord runtime only when Rich Presence is first used. */
    private fun downloadAndLoadNativeLibraries() {
        val abi = Build.SUPPORTED_ABIS.firstOrNull { it in SUPPORTED_ABIS }
            ?: error("Discord Rich Presence is not available for this device architecture")
        val version = BuildConfig.VERSION_NAME
        // App releases stay as drafts for review, so their assets are not
        // anonymously downloadable. The Android workflow publishes this small
        // runtime bundle under its own public tag.
        val base = "https://github.com/$RELEASE_REPOSITORY/releases/download/android-runtime-v$version"
        val asset = "AudifyDiscord-$version-$abi.zip"
        val context = currentActivity.get()?.applicationContext
            ?: throw IllegalStateException("Open Audify before enabling Discord Rich Presence")
        val directory = File(context.filesDir, "optional/discord/$version/$abi")
        directory.mkdirs()
        val archive = File(directory, asset)
        val checksumText = downloadText("$base/$asset.sha256")
        val expectedHash = checksumText.trim().split(Regex("\\s+")).first().lowercase()
        require(expectedHash.matches(Regex("[0-9a-f]{64}"))) { "Invalid Discord component checksum" }
        if (!archive.isFile || sha256(archive) != expectedHash) {
            val temporary = File(directory, "$asset.part")
            try {
                downloadFile("$base/$asset", temporary)
                require(sha256(temporary) == expectedHash) { "Discord component failed its integrity check" }
                if (archive.exists()) archive.delete()
                check(temporary.renameTo(archive)) { "Could not save Discord component" }
            } finally { temporary.delete() }
        }
        val sdk = File(directory, "libdiscord_partner_sdk.so")
        val bridge = File(directory, "libaudify_discord.so")
        if (!sdk.isFile || !bridge.isFile) {
            ZipInputStream(archive.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && entry.name in setOf("libdiscord_partner_sdk.so", "libaudify_discord.so")) {
                        File(directory, entry.name).outputStream().use { output -> zip.copyTo(output) }
                    }
                    zip.closeEntry()
                }
            }
        }
        require(sdk.isFile && bridge.isFile) { "Discord component archive is incomplete" }
        System.load(sdk.absolutePath)
        System.load(bridge.absolutePath)
    }

    private fun downloadText(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
        }
        return try {
            require(connection.responseCode == HttpURLConnection.HTTP_OK) { "Discord component download failed (${connection.responseCode})" }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
    }

    private fun downloadFile(url: String, destination: File) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
        }
        try {
            require(connection.responseCode == HttpURLConnection.HTTP_OK) { "Discord component download failed (${connection.responseCode})" }
            connection.inputStream.use { input -> destination.outputStream().use { output -> input.copyTo(output) } }
        } finally { connection.disconnect() }
    }

    private fun sha256(file: File): String = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
        .joinToString("") { "%02x".format(it) }
    private external fun nativeInitialize(applicationId: Long): Boolean
    private external fun nativeUpdate(
        details: String?,
        state: String?,
        imageUrl: String?,
        imageTooltip: String?,
        detailsUrl: String,
        startMs: Long,
        endMs: Long,
        showArtwork: Boolean,
        showElapsedTime: Boolean,
        activityType: Int,
        useDetails: Boolean,
        button1Label: String?,
        button1Url: String?,
        button2Label: String?,
        button2Url: String?,
    )
    private external fun nativeClear()
    private external fun nativeRunCallbacks()

    // RPC callbacks are not frame-rendering work. 10 Hz keeps acknowledgements
    // responsive without waking the UI thread 20 times per second all playback.
    private const val CALLBACK_INTERVAL_MS = 100L
    private const val CLEAR_CALLBACK_GRACE_MS = 2_000L
    private const val TAG = "AudifyDiscord"
    private const val RELEASE_REPOSITORY = "sachit1751-art/Audify"
    private val SUPPORTED_ABIS = setOf("arm64-v8a", "armeabi-v7a", "x86_64")
}
