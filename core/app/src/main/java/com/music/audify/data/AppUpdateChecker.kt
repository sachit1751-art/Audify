// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data

import androidx.core.net.toUri

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.music.audify.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Call
import java.io.File
import java.security.MessageDigest

/**
 * Audify ships as a sideloaded APK off GitHub Releases rather than through
 * a store, so there's nothing to push an update notice on its own — this
 * polls the repo's "latest release" once per launch and compares its tag
 * against the running build.
 *
 * The update itself is also handled here: the release's `.apk` asset is
 * downloaded into the app's cache and handed to the system package installer,
 * so the whole round trip stays inside the app instead of bouncing out to a
 * browser.
 */
object AppUpdateChecker {

    data class UpdateInfo(
        val version: String,
        val releaseUrl: String,
        val apkUrl: String?,
        /** The release's own Markdown body, shown as this update's "what's new". */
        val notes: String?,
        /** Old installations cannot be updated in place because the release certificate changed. */
        val requiresManualMigration: Boolean,
        val sha256: String? = null,
    )

    internal data class ReleaseApkAsset(val url: String, val sha256: String?)

    data class LatestReleaseInfo(
        val version: String,
        val releaseUrl: String,
        val apkUrl: String?,
        val notes: String?,
        val updateAvailable: Boolean,
        val isPrerelease: Boolean = false,
        val sha256: String? = null,
    )

    private const val CACHE_SUBDIR = "updates"

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/sachit1751-art/Audify/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    private val _available = MutableStateFlow<UpdateInfo?>(null)
    val available = _available.asStateFlow()

    private val _latestRelease = MutableStateFlow<LatestReleaseInfo?>(null)
    val latestRelease = _latestRelease.asStateFlow()

    private val _checking = MutableStateFlow(false)
    val checking = _checking.asStateFlow()

    /** Where this update's APK download currently stands, for the dialog's progress row. */
    sealed interface DownloadState {
        data object Idle : DownloadState
        data class Downloading(val fraction: Float) : DownloadState
        data class Ready(val file: File) : DownloadState
        data class Failed(val message: String) : DownloadState
    }

    private val _download = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val download = _download.asStateFlow()

    /** Set from the UI thread when the user cancels; polled between network reads. */
    @Volatile
    private var downloadCancelled = false

    @Volatile
    private var activeDownloadCall: Call? = null

    suspend fun check(includePrerelease: Boolean = false): Boolean? = withContext(Dispatchers.IO) {
        _checking.value = true
        try {
            runCatching {
            val endpoint = if (includePrerelease) {
                "https://api.github.com/repos/sachit1751-art/Audify/releases?per_page=20"
            } else LATEST_RELEASE_URL
            val request = Request.Builder().url(endpoint).build()
            val body = Http.client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "Update check failed: HTTP ${response.code}" }
                response.body.string()
            }
            val parsed = json.parseToJsonElement(body)
            val release = if (includePrerelease) {
                val releases = parsed as? JsonArray ?: error("Invalid releases response")
                selectRelease(releases, includePrereleases = true)
                    ?: selectRelease(releases, includePrereleases = false)
                    ?: error("No published GitHub releases found")
            } else {
                parsed as? JsonObject ?: error("Invalid update response")
            }
            val tag = release["tag_name"]?.jsonPrimitive?.contentOrNull
                ?: error("Release tag missing")
            val url = release["html_url"]?.jsonPrimitive?.contentOrNull
                ?: error("Release URL missing")
            val apk = apkAsset(release)
            val apkUrl = apk?.url
            val notes = release["body"]?.jsonPrimitive?.contentOrNull
            val isPrerelease = release["prerelease"]?.jsonPrimitive?.contentOrNull == "true"
            val latest = tag.removePrefix("v")
            val updateAvailable = isNewer(latest, BuildConfig.VERSION_NAME)
            val latestInfo = LatestReleaseInfo(
                version = latest,
                releaseUrl = url,
                apkUrl = apkUrl,
                notes = notes,
                updateAvailable = updateAvailable,
                isPrerelease = isPrerelease,
                sha256 = apk?.sha256,
            )
            val result = if (updateAvailable) {
                _available.value = UpdateInfo(
                    version = latest,
                    releaseUrl = url,
                    apkUrl = apkUrl,
                    notes = notes,
                    requiresManualMigration = requiresManualMigration(BuildConfig.VERSION_NAME, latest),
                    sha256 = apk?.sha256,
                )
                true
            } else {
                _available.value = null
                false
            }
            _latestRelease.value = latestInfo
            result
            }.getOrNull()
        } finally {
            _checking.value = false
        }
    }

    /**
     * Wipes any APK left over from a previous run. Called once at cold start
     * so a downloaded update is only ever "Install Now" for the session that
     * downloaded it — the next launch starts clean rather than trying to work
     * out whether a leftover file is still good.
     */
    suspend fun clearCache(context: Context) = withContext(Dispatchers.IO) {
        File(context.cacheDir, CACHE_SUBDIR).listFiles()?.forEach { it.delete() }
    }

    /** Remove abandoned installer downloads without touching a ready or active update. */
    suspend fun cleanupExpiredCache(context: Context, maxAgeMs: Long, nowMs: Long = System.currentTimeMillis()): Int =
        withContext(Dispatchers.IO) {
            if (maxAgeMs <= 0L || _download.value is DownloadState.Downloading ||
                _download.value is DownloadState.Ready
            ) return@withContext 0
            val files = File(context.applicationContext.cacheDir, CACHE_SUBDIR)
                .listFiles()?.filter { it.isFile } ?: return@withContext 0
            files.count { file ->
                val touched = file.lastModified()
                touched > 0L && touched <= nowMs && nowMs - touched >= maxAgeMs &&
                    runCatching { file.delete() }.getOrDefault(false)
            }
        }

    /**
     * One release carries the phone app and the TV app, each as a universal
     * APK plus per-ABI splits:
     *
     *     Audify-v1.8.apk     Audify-v1.8_arm64-v8a.apk     ...
     *     AudifyTV-v1.8.apk   AudifyTV-v1.8_arm64-v8a.apk   ...
     *
     * so this app's APKs are the ones named with its own
     * [BuildConfig.UPDATE_APK_PREFIX] — "Audify-" never matches a TV file,
     * since the prefix ends at the hyphen. The universal build (no `_ABI`
     * suffix) is used only as a fallback. The matching ABI split is preferred
     * to avoid downloading a much larger universal APK. A release with neither leaves
     * [UpdateInfo.apkUrl] null and the UI falls back to opening the releases
     * page.
     */
    internal fun apkAsset(
        release: JsonObject,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    ): ReleaseApkAsset? = runCatching {
        val assets = release["assets"]?.jsonArray.orEmpty().mapNotNull { it as? JsonObject }
            .mapNotNull { asset ->
                val name = asset["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val url = asset["browser_download_url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val uploaded = asset["state"]?.jsonPrimitive?.contentOrNull?.let { it == "uploaded" } ?: true
                val phoneApk = name.startsWith(BuildConfig.UPDATE_APK_PREFIX, ignoreCase = true) &&
                    !name.startsWith("AudifyTV-", ignoreCase = true) &&
                    !name.startsWith("AudifyWear-", ignoreCase = true) &&
                    name.endsWith(".apk", ignoreCase = true)
                if (!uploaded || !phoneApk) return@mapNotNull null
                val digest = asset["digest"]?.jsonPrimitive?.contentOrNull
                    ?.removePrefix("sha256:")?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
                Triple(name, url, digest)
            }
        val chosen = supportedAbis.firstNotNullOfOrNull { abi ->
            assets.firstOrNull { (name, _, _) ->
                name.contains("_$abi.", ignoreCase = true) ||
                    name.contains("-$abi-", ignoreCase = true)
            }
        } ?: assets.firstOrNull { (name, _, _) ->
            name.contains("universal", ignoreCase = true) ||
                (name.endsWith(".apk", true) && !Regex("[_-](arm64-v8a|armeabi-v7a|x86_64|x86)([_-]|\\.)", RegexOption.IGNORE_CASE).containsMatchIn(name))
        }
        chosen?.let { ReleaseApkAsset(it.second, it.third) }
    }.getOrNull()

    internal fun apkAssetUrl(
        release: JsonObject,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    ): String? = apkAsset(release, supportedAbis)?.url

    /** Select the newest published release in the requested channel, never a draft. */
    internal fun selectRelease(releases: JsonArray, includePrereleases: Boolean): JsonObject? =
        releases.mapNotNull { it as? JsonObject }
            .filter { release ->
                val draft = release["draft"]?.jsonPrimitive?.contentOrNull == "true"
                val prerelease = release["prerelease"]?.jsonPrimitive?.contentOrNull == "true"
                !draft && prerelease == includePrereleases
            }
            .maxByOrNull { it["published_at"]?.jsonPrimitive?.contentOrNull.orEmpty() }

    /** Refuse to install bytes that do not match GitHub's published SHA-256 digest. */
    internal fun validateSha256(file: File, expected: String) {
        require(expected.matches(Regex("[0-9a-fA-F]{64}"))) { "Invalid SHA-256 digest" }
        val actual = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
        require(actual.equals(expected, ignoreCase = true)) { "Downloaded APK failed SHA-256 verification" }
    }

    /**
     * Streams the current update's APK into the app cache, reporting progress
     * through [download]. A finished file survives a cancelled dialog: until
     * the state is reset, "Install Now" comes straight back without a second
     * download.
     */
    suspend fun downloadApk(context: Context): Unit = withContext(Dispatchers.IO) {
        val info = _available.value ?: return@withContext
        val url = info.apkUrl ?: return@withContext
        downloadCancelled = false
        _download.value = DownloadState.Downloading(0f)

        runCatching {
            val dir = File(context.cacheDir, CACHE_SUBDIR).apply { mkdirs() }
            // Drop anything left over from an earlier attempt.
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "audify-${info.version}.apk")

            val completed = downloadToFile(
                url = url,
                target = target,
                client = Http.client,
                isCancelled = { downloadCancelled },
                onProgress = { fraction -> _download.value = DownloadState.Downloading(fraction) },
                onCallCreated = { activeDownloadCall = it },
            )
            if (!completed) {
                target.delete()
                _download.value = DownloadState.Idle
                return@withContext
            }
            info.sha256?.let { validateSha256(target, it) }
            _download.value = DownloadState.Ready(target)
        }.onFailure { error ->
            File(context.cacheDir, CACHE_SUBDIR).listFiles()
                ?.filter { it.name == "audify-${info.version}.apk" }
                ?.forEach { it.delete() }
            _download.value = if (downloadCancelled) {
                DownloadState.Idle
            } else {
                DownloadState.Failed(error.message ?: "Download failed")
            }
        }
    }

    /** Stops an in-flight download; the next read loop sees this and bails. */
    fun cancelDownload() {
        downloadCancelled = true
        activeDownloadCall?.cancel()
    }

    /** Back to square one after a failure, so the dialog offers Download again. */
    fun resetDownload() {
        _download.value = DownloadState.Idle
    }

    /** Performs the HTTP/file portion independently of Android Context and UI state. */
    internal fun downloadToFile(
        url: String,
        target: File,
        client: OkHttpClient = Http.client,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit = {},
        onCallCreated: (Call?) -> Unit = {},
    ): Boolean {
        val request = Request.Builder().url(url).build()
        val call = client.newCall(request)
        onCallCreated(call)
        try {
            call.execute().use { response ->
                check(response.isSuccessful) { "Download failed: HTTP ${response.code}" }
                val body = response.body
                val total = body.contentLength().takeIf { it > 0 }

                body.byteStream().use { input ->
                    var cancelled = false
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var readTotal = 0L
                        while (true) {
                            if (isCancelled()) {
                                cancelled = true
                                break
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            readTotal += read
                            total?.let { onProgress((readTotal.toFloat() / it).coerceIn(0f, 1f)) }
                        }
                    }
                    if (cancelled) {
                        target.delete()
                        return false
                    }
                }
            }
        } finally {
            onCallCreated(null)
        }
        return true
    }

    /** v1.8.7 and older use the retired certificate and must be reinstalled manually. */
    internal fun requiresManualMigration(current: String, latest: String): Boolean =
        !isNewer(current, "1.8.7") && !isNewer("1.8.9", latest)

    /**
     * Hands a downloaded APK to the system installer.
     *
     * Sideloaded apps need the user's blessing per app ("install unknown apps");
     * without it the installer intent silently does nothing on most ROMs, so
     * the user is sent to that one switch first and taps Install again after.
     * Some TV builds have no such settings screen; there the installer is
     * launched anyway and shows its own "not allowed" prompt with a way in.
     */
    fun installApk(context: Context, file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val opened = runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                        .setData("package:${context.packageName}".toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess
            if (opened) return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                .putExtra(Intent.EXTRA_RETURN_RESULT, true)
                .addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_ACTIVITY_NEW_TASK,
                ),
        )
    }

    /** A version split into its numeric dotted parts and whether it carries a "-suffix" (e.g. "-beta2"). */
    private data class ParsedVersion(val parts: List<Int>, val suffix: String?)

    private fun parseVersion(raw: String): ParsedVersion {
        val dash = raw.indexOf('-')
        val base = if (dash >= 0) raw.substring(0, dash) else raw
        return ParsedVersion(base.split(".").map { it.toIntOrNull() ?: 0 }, raw.substringAfter('-', "").takeIf { dash >= 0 })
    }

    /**
     * Numeric, dot-separated comparison — "1.10" outranks "1.9" — with one
     * extra rule: a "-betaN" build (see the debug build type's
     * `versionNameSuffix` in app/build.gradle.kts) is treated as older than a
     * plain release of the same numbers, since the beta by definition predates
     * the tag it was testing toward. Without this, a beta and the release it
     * matches compare equal and testers never get nudged onto the real build.
     */
    internal fun isNewer(latest: String, current: String): Boolean {
        val l = parseVersion(latest)
        val c = parseVersion(current)
        for (i in 0 until maxOf(l.parts.size, c.parts.size)) {
            val a = l.parts.getOrElse(i) { 0 }
            val b = c.parts.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        if (l.suffix == null && c.suffix != null) return true
        if (l.suffix != null && c.suffix == null) return false
        if (l.suffix == null && c.suffix == null) return false
        val latestSuffix = l.suffix.orEmpty()
        val currentSuffix = c.suffix.orEmpty()
        val token = Regex("([a-zA-Z]+|[0-9]+)")
        val left = token.findAll(latestSuffix).map { it.value }.toList()
        val right = token.findAll(currentSuffix).map { it.value }.toList()
        for (i in 0 until maxOf(left.size, right.size)) {
            val a = left.getOrNull(i) ?: return false
            val b = right.getOrNull(i) ?: return true
            val an = a.toIntOrNull(); val bn = b.toIntOrNull()
            val compared = if (an != null && bn != null) an.compareTo(bn)
                else if (an != null) 1 else if (bn != null) -1 else a.compareTo(b, ignoreCase = true)
            if (compared != 0) return compared > 0
        }
        return false
    }
}
