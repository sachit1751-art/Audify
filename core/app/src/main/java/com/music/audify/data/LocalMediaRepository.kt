package com.music.audify.data

import androidx.core.net.toUri
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import androidx.annotation.RequiresApi
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.music.audify.data.DebugLog as Log
import androidx.core.content.ContextCompat
import com.music.audify.data.model.Song
import com.music.audify.data.settings.AppSettings
import com.music.audify.download.DownloadStore
import com.music.audify.download.Downloads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.cancellation.CancellationException
import java.io.File
import java.util.Locale

object LocalMediaRepository {

    private const val TAG = "Audify"
    private const val MIN_LOCAL_MUSIC_DURATION_MS = 30_000L
    private const val MEDIA_STORE_BATCH_SIZE = 300
    private const val METADATA_CONCURRENCY = 4
    private const val METADATA_JOB_BATCH_SIZE = 32
    private const val EXTERNAL_STORAGE_DOCUMENTS_AUTHORITY = "com.android.externalstorage.documents"
    private val metadataExtractionSemaphore = Semaphore(METADATA_CONCURRENCY)

    // `mp4` only ever reaches this list as an audio row — MediaStore files a
    // video .mp4 under Video, not Audio — so it is the audio-only MP4s Dolby
    // and Apple music downloads come as (AC-4, E-AC-3, ALAC). `dsf`/`dff` are
    // DSD, which DsdExtractor plays.
    private val localMusicExtensions = setOf(
        "mp3", "m4a", "mp4", "flac", "ogg", "opus", "aac", "webm", "dsf", "dff",
    )

    private val nonMusicPathSegments = listOf(
        "/alarms/",
        "/notifications/",
        "/ringtones/",
        "/podcasts/",
        "/audiobooks/",
        "/recordings/",
        "/voice recorder/",
        "/sound_recorder/",
        "/call_rec/",
        "/whatsapp voice notes/",
    )

    /** Check if storage/audio permission is granted to query device local music. */
    fun hasStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /** True when a Local Music folder is chosen and its persisted read grant is still held. */
    fun hasFolderAccess(context: Context): Boolean {
        val tree = AppSettings.localMusicFolderUri.value
        if (tree.isBlank()) return false
        return runCatching {
            context.contentResolver.persistedUriPermissions.any {
                it.isReadPermission && it.uri.toString() == tree
            }
        }.getOrDefault(false)
    }

    /**
     * Whether Local Music can be read at all: the audio permission, or just the
     * one folder the person picked. The folder alone is the privacy-friendly
     * path — nothing outside it (recordings, call recordings) is ever visible.
     */
    fun canReadLocalMusic(context: Context): Boolean =
        hasStoragePermission(context) || hasFolderAccess(context)

    /** Outcomes from a local-media scan; empty success is distinct from unreadable data. */
    sealed interface LocalMusicScanResult {
        data class Complete(val songs: List<Song>) : LocalMusicScanResult
        data class Partial(val songs: List<Song>, val issue: LocalMusicScanIssue) : LocalMusicScanResult
        data class Failed(val issue: LocalMusicScanIssue) : LocalMusicScanResult
    }

    enum class LocalMusicScanIssue {
        QUERY_UNAVAILABLE,
        QUERY_FAILED,
        NESTING_LIMIT,
        EXTRA_PROVIDER_FAILED,
        ACCESS_UNAVAILABLE,
    }

    private fun scanResult(songs: List<Song>, issue: LocalMusicScanIssue?): LocalMusicScanResult = when {
        issue == null -> LocalMusicScanResult.Complete(songs)
        songs.isEmpty() -> LocalMusicScanResult.Failed(issue)
        else -> LocalMusicScanResult.Partial(songs, issue)
    }

    /**
     * Lists the audio files under the chosen folder through the Storage Access
     * Framework. A provider error or depth cap is surfaced as Partial/Failed,
     * never silently presented as a complete empty folder.
     */
    private suspend fun scanChosenFolder(context: Context): LocalMusicScanResult {
        val scanContext = currentCoroutineContext()
        val tree = try {
            AppSettings.localMusicFolderUri.value.toUri()
        } catch (failure: Exception) {
            Log.w(TAG, "Could not open chosen music folder: ${failure.javaClass.simpleName}")
            return LocalMusicScanResult.Failed(LocalMusicScanIssue.QUERY_FAILED)
        }
        val filterNonMusic = AppSettings.filterNonMusicAudio.value
        val candidates = mutableListOf<ScannedCandidate>()
        var issue: LocalMusicScanIssue? = null
        fun markIssue(value: LocalMusicScanIssue) { if (issue == null) issue = value }

        fun walk(documentId: String, depth: Int) {
            if (depth > 12) {
                markIssue(LocalMusicScanIssue.NESTING_LIMIT)
                return
            }
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_SIZE,
            )
            LocalMediaDiscoveryMetrics.recordProviderQuery()
            val cursor = try {
                context.contentResolver.query(children, projection, null, null, null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w(TAG, "Chosen music folder query failed: ${failure.javaClass.simpleName}")
                markIssue(LocalMusicScanIssue.QUERY_FAILED)
                return
            }
            if (cursor == null) {
                markIssue(LocalMusicScanIssue.QUERY_UNAVAILABLE)
                return
            }
            try {
                cursor.use {
                    while (it.moveToNext()) {
                        scanContext.ensureActive()
                        try {
                            val childId = it.getString(0) ?: continue
                            val name = it.getString(1).orEmpty()
                            val mime = it.getString(2).orEmpty()
                            val modifiedMillis = it.getLong(3).takeIf { value -> value > 0 }
                            val modified = modifiedMillis?.div(1_000)
                            val size = if (it.isNull(4)) null else it.getLong(4).takeIf { value -> value >= 0 }
                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                val segment = "/${name.lowercase(Locale.ROOT)}/"
                                if (filterNonMusic && nonMusicPathSegments.contains(segment)) continue
                                walk(childId, depth + 1)
                            } else if (isAudioFileName(name) || mime.startsWith("audio/")) {
                                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, childId).toString()
                                candidates.add(
                                    ScannedCandidate(
                                        uri = uri,
                                        fileName = name,
                                        tags = ScannedTags(null, null, modified, modified, size, modifiedMillis),
                                        path = documentIdToPath(childId, tree.authority),
                                    ),
                                )
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            Log.w(TAG, "Could not read a chosen-folder item: ${failure.javaClass.simpleName}")
                            markIssue(LocalMusicScanIssue.QUERY_FAILED)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w(TAG, "Chosen music folder traversal failed: ${failure.javaClass.simpleName}")
                markIssue(LocalMusicScanIssue.QUERY_FAILED)
            }
        }

        try {
            walk(DocumentsContract.getTreeDocumentId(tree), 0)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w(TAG, "Chosen music folder root failed: ${failure.javaClass.simpleName}")
            markIssue(LocalMusicScanIssue.QUERY_FAILED)
        }
        val songs = resolveScannedCandidates(context, candidates)
        return scanResult(deduplicateSongs(songs).sortedBy { it.title.lowercase(Locale.ROOT) }, issue)
    }

    /**
     * Retrieves all songs in the `Music/Audify` directory, combining app downloads
     * with any local audio files present in that folder.
     *
     * The download record is the better source for a title and a credit — it
     * holds what the catalogue row said, not what a scanner guessed off a
     * filename — but it only started carrying the album at all recently, and
     * an album page's rows never name their own release. So whatever the media
     * scanner read off each file is collected alongside and used to fill the
     * gaps, which is what keeps the Albums tab from being empty for everything
     * downloaded before that field existed.
     */
    suspend fun getDownloadedSongs(context: Context): List<Song> = withContext(Dispatchers.IO) {
        val scanStartedNanos = System.nanoTime()
        LocalMediaDiscoveryMetrics.beginScan()
        try {
        val appDownloads = Downloads.getDownloadedSongs(context)
        val mediaStoreDownloadsByPath = queryMediaStoreRowsByPaths(
            context,
            appDownloads.mapNotNull { song ->
                val uri = song.localUri?.toUri() ?: return@mapNotNull null
                when {
                    uri.scheme == "file" -> uri.path
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && DocumentsContract.isDocumentUri(context, uri) ->
                        runCatching { documentIdToPath(DocumentsContract.getDocumentId(uri), uri.authority) }.getOrNull()
                    else -> null
                }
            },
        )
        // Download records can retain file:// or SAF document URIs while Android
        // exposes the same physical file as content://media/.... Resolve known
        // shared-storage paths in batches before comparing with the device
        // library, so the Downloads and Local Music scans do not publish aliases.
        val canonicalDownloads = appDownloads.map { song ->
            val uri = song.localUri?.toUri()
            if (uri == null) song else {
                val physicalPath = when {
                    uri.scheme == "file" -> uri.path
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && DocumentsContract.isDocumentUri(context, uri) ->
                        runCatching { documentIdToPath(DocumentsContract.getDocumentId(uri), uri.authority) }.getOrNull()
                    else -> null
                }
                val mediaStoreSong = physicalPath?.normalizedPath()?.let(mediaStoreDownloadsByPath::get)
                song.copy(
                    localUri = mediaStoreSong?.localUri ?: uri.toString(),
                    localPath = song.localPath
                        ?: mediaStoreSong?.localPath
                        ?: physicalPath,
                )
            }
        }
        val knownUris = (appDownloads + canonicalDownloads).mapNotNull { it.localUri }.toSet()
        val extraSongs = mutableListOf<Song>()

        /** uri to what the media scanner read off that file. */
        val scanned = mutableMapOf<String, ScannedTags>()
        val extraCandidates = mutableListOf<ScannedCandidate>()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Files copied in by hand are not in MediaStore until scanned.
                indexManualDownloads(context)
                val projection = AUDIO_PROJECTION
                val (selection, selectionArgs) = DownloadStore.mediaStoreFolderSelection()

                LocalMediaDiscoveryMetrics.recordProviderQuery()
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    null,
                )?.use { cursor ->
                    val columns = AudioColumns(cursor)
                    val videoIdByUri = Downloads.saved.value.entries.associate { (id, saved) -> saved to id }

                    while (cursor.moveToNext()) {
                        val name = cursor.getString(columns.displayName).orEmpty()
                        val song = columns.song(cursor, videoIdByUri)
                        val contentUri = song.localUri ?: continue
                        val tags = ScannedTags(
                            albumName = song.albumName,
                            artworkUrl = song.thumbnailUrl,
                            dateAddedSeconds = song.localDateAddedSeconds,
                            dateModifiedSeconds = song.localDateModifiedSeconds,
                            sizeBytes = if (cursor.isNull(columns.size)) null else cursor.getLong(columns.size),
                        )
                        scanned[contentUri] = tags
                        if (contentUri !in knownUris && isAudioFileName(name)) {
                            val needsContainerMetadata =
                                cursor.getString(columns.title).cleanTag() == null ||
                                    cursor.getString(columns.artist).cleanTag() == null ||
                                    cursor.getString(columns.album).cleanTag() == null ||
                                    cursor.getLong(columns.duration) <= 0L
                            if (needsContainerMetadata) {
                                extraCandidates.add(
                                    ScannedCandidate(
                                        uri = contentUri,
                                        fileName = name,
                                        tags = tags,
                                        path = song.localPath,
                                        forceMetadataExtraction = true,
                                    ),
                                )
                            } else {
                                extraSongs.add(song)
                            }
                        }
                    }
                }
            } else {
                val folder = File(
                    android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_MUSIC,
                    ),
                    DownloadStore.FOLDER,
                )
                if (folder.exists() && folder.isDirectory) {
                    folder.listFiles()?.forEach { file ->
                        currentCoroutineContext().ensureActive()
                        if (file.isFile && isAudioFileName(file.name)) {
                            val uriStr = Uri.fromFile(file).toString()
                            if (uriStr !in knownUris) {
                                val modified = file.lastModified().takeIf { it > 0 }?.div(1_000)
                                extraSongs.add(
                                    buildSongFromUri(
                                        context,
                                        uriStr,
                                        file.name,
                                        ScannedTags(null, null, modified, modified),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w(TAG, "Failed scanning Music/${DownloadStore.FOLDER} directory: ${failure.message}")
        }
        extraSongs.addAll(resolveScannedCandidates(context, extraCandidates, resolveMediaStoreRows = false))

        // The folder the person chose for downloads is not a MediaStore path, so
        // whatever they put in it by hand is read through the document tree.
        val treeSongs = try {
            scanDownloadFolder(context, knownUris)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w(TAG, "Failed scanning chosen download folder: ${failure.message}")
            emptyList()
        }

        val filled = canonicalDownloads.map { song ->
            val uri = song.localUri ?: return@map song
            val tags = scanned[uri] ?: return@map song
            song.copy(
                albumName = song.albumName ?: tags.albumName,
                localDateAddedSeconds = tags.dateAddedSeconds,
                localDateModifiedSeconds = tags.dateModifiedSeconds,
            )
        }

        deduplicateSongs(filled + extraSongs + treeSongs)
        } finally {
            flushMetadataCache(context)
            LocalMediaDiscoveryMetrics.finishScan(scanStartedNanos)
        }
    }

    /**
     * The parts of a scanner row worth reading back — everything else about a
     * download is better known from the record that made it.
     */
    private class ScannedTags(
        val albumName: String?,
        val artworkUrl: String?,
        val dateAddedSeconds: Long?,
        val dateModifiedSeconds: Long?,
        val sizeBytes: Long? = null,
        val modifiedMillis: Long? = dateModifiedSeconds?.times(1_000),
    )

    private data class ScannedCandidate(
        val uri: String,
        val fileName: String,
        val tags: ScannedTags,
        val path: String?,
        val forceMetadataExtraction: Boolean = false,
    )

    /**
     * Asks the media scanner about audio files sitting in Music/Audify that
     * MediaStore does not list yet, and waits briefly for it, so the listing
     * that follows includes them.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    @Suppress("DEPRECATION")
    private suspend fun indexManualDownloads(context: Context) {
        val folder = File(
            android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_MUSIC,
            ),
            DownloadStore.FOLDER,
        )
        val files = folder.listFiles()?.filter { it.isFile && isAudioFileName(it.name) }.orEmpty()
        if (files.isEmpty()) return
        val indexed = HashSet<String>()
        val (selection, selectionArgs) = DownloadStore.mediaStoreFolderSelection()
        LocalMediaDiscoveryMetrics.recordProviderQuery()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media.DISPLAY_NAME),
            selection,
            selectionArgs,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                indexed += cursor.getString(0).orEmpty().lowercase(Locale.ROOT)
            }
        }
        val missing = files
            .filter { it.name.lowercase(Locale.ROOT) !in indexed }
            .map { it.absolutePath }
        if (missing.isEmpty()) return
        withTimeoutOrNull(5_000L) {
            suspendCancellableCoroutine<Unit> { cont ->
                val left = AtomicInteger(missing.size)
                MediaScannerConnection.scanFile(context, missing.toTypedArray(), null) { _, _ ->
                    if (left.decrementAndGet() <= 0) runCatching { cont.resume(Unit) }
                }
            }
        }
    }

    /**
     * Audio files inside the folder chosen for downloads, read through the
     * Storage Access Framework. Files the app wrote itself (already in
     * [knownUris], matched by document id) are left out so nothing shows twice.
     * Matching by filename is deliberately avoided: two different folders can
     * legitimately contain different tracks with the same filename.
     */
    private suspend fun scanDownloadFolder(
        context: Context,
        knownUris: Set<String>,
    ): List<Song> {
        val scanContext = currentCoroutineContext()
        // The selected folder remains part of the user's local library even
        // when new downloads are switched back to app-private storage.
        val raw = AppSettings.downloadFolderUri.value
        if (raw.isBlank()) return emptyList()
        val tree = raw.toUri()
        val granted = runCatching {
            context.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }
        }.getOrDefault(false)
        if (!granted) return emptyList()

        val knownDocIds = knownUris
            .filter { it.startsWith("content://") && it.contains("/document/") }
            .mapNotNull { runCatching { DocumentsContract.getDocumentId(it.toUri()) }.getOrNull() }
            .toSet()
        val candidates = mutableListOf<ScannedCandidate>()

        fun walk(documentId: String, depth: Int) {
            if (depth > 12) return
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_SIZE,
            )
            LocalMediaDiscoveryMetrics.recordProviderQuery()
            context.contentResolver.query(children, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    scanContext.ensureActive()
                    val childId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1).orEmpty()
                    val mime = cursor.getString(2).orEmpty()
                    val modifiedMillis = cursor.getLong(3).takeIf { it > 0 }
                    val modified = modifiedMillis?.div(1_000)
                    val size = if (cursor.isNull(4)) null else cursor.getLong(4).takeIf { it >= 0 }
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(childId, depth + 1)
                    } else if (isAudioFileName(name) || mime.startsWith("audio/")) {
                        if (childId in knownDocIds) continue
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, childId).toString()
                        candidates.add(
                            ScannedCandidate(
                                uri = uri,
                                fileName = name,
                                tags = ScannedTags(null, null, modified, modified, size, modifiedMillis),
                                path = documentIdToPath(childId, tree.authority),
                            ),
                        )
                    }
                }
            }
        }

        walk(DocumentsContract.getTreeDocumentId(tree), 0)
        return resolveScannedCandidates(context, candidates)
    }

    /** Resolve SAF files against MediaStore in bounded batches, then extract only misses. */
    private suspend fun resolveScannedCandidates(
        context: Context,
        candidates: List<ScannedCandidate>,
        resolveMediaStoreRows: Boolean = true,
    ): List<Song> {
        if (candidates.isEmpty()) return emptyList()
        // SAF-only access must stay scoped to the persisted tree grant. In that
        // mode querying MediaStore would either fail or broaden the permission
        // boundary, so retain the provider URI and read its own tags instead.
        val canonicalRows = if (resolveMediaStoreRows && hasStoragePermission(context)) {
            queryMediaStoreRowsByPaths(context, candidates.mapNotNull { it.path })
        } else {
            emptyMap()
        }
        return coroutineScope {
            candidates.chunked(METADATA_JOB_BATCH_SIZE).flatMap { batch ->
                batch.map { candidate ->
                    async(Dispatchers.IO) {
                        metadataExtractionSemaphore.withPermit {
                            currentCoroutineContext().ensureActive()
                            val canonical = if (candidate.forceMetadataExtraction) null
                            else candidate.path?.normalizedPath()?.let(canonicalRows::get)
                            buildScannedSong(context, candidate.uri, candidate.fileName, candidate.tags, canonical).copy(
                                localPath = canonical?.localPath ?: candidate.path,
                            ).also {
                                currentCoroutineContext().ensureActive()
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    /**
     * One MediaStore query per 300 known paths. Unknown SAF/provider URIs are
     * deliberately left for the per-file metadata fallback, not per-file SQL.
     */
    private suspend fun queryMediaStoreRowsByPaths(context: Context, paths: List<String>): Map<String, Song> {
        if (!hasStoragePermission(context) || paths.isEmpty()) return emptyMap()
        // Keep the provider's original path spelling in SQL arguments (paths
        // on removable media can be case-sensitive); normalize only the map key.
        val uniquePaths = paths.filter(String::isNotBlank).distinctBy { it.normalizedPath() }
        val videoIdByUri = Downloads.saved.value.entries.associate { (id, saved) -> saved to id }
        val rows = HashMap<String, Song>(uniquePaths.size)
        localMediaPathBatches(uniquePaths, MEDIA_STORE_BATCH_SIZE).forEach { batch ->
            currentCoroutineContext().ensureActive()
            runCatching {
                LocalMediaDiscoveryMetrics.recordProviderQuery()
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    AUDIO_PROJECTION,
                    "${MediaStore.Audio.Media.DATA} IN (${List(batch.size) { "?" }.joinToString(",")})",
                    batch.toTypedArray(),
                    null,
                )?.use { cursor ->
                    val columns = AudioColumns(cursor)
                    while (cursor.moveToNext()) {
                        val song = columns.song(cursor, videoIdByUri)
                        song.localPath?.normalizedPath()?.let { rows[it] = song }
                    }
                }
            }.onFailure { failure ->
                if (failure is CancellationException) throw failure
                Log.w(TAG, "Batched MediaStore resolution failed: ${failure.javaClass.simpleName}")
            }
        }
        return rows
    }

    /** Convert standard DocumentsProvider IDs to the corresponding shared-storage path. */
    private fun documentIdToPath(documentId: String, authority: String?): String? {
        if (authority != EXTERNAL_STORAGE_DOCUMENTS_AUTHORITY) return null
        if (documentId.startsWith("raw:")) {
            return documentId.removePrefix("raw:").takeIf(String::isNotBlank)
        }
        val separator = documentId.indexOf(':')
        if (separator <= 0) return null
        val volume = documentId.substring(0, separator)
        val relative = documentId.substring(separator + 1).trimStart('/')
        if (relative.isBlank()) return null
        val root = if (volume.equals("primary", ignoreCase = true)) "/storage/emulated/0" else "/storage/$volume"
        return "$root/$relative"
    }

    /** What MediaStore writes into a column it has nothing for. */
    private fun String?.cleanTag(): String? =
        takeUnless { it.isNullOrBlank() || it == "<unknown>" }

    /**
     * A way for a build to look beyond MediaStore — the Android TV app reads USB
     * drives MediaStore does not index. Handed what MediaStore found (nothing,
     * without the storage permission) and returns the list to use. Null on the
     * phone, where MediaStore is the whole story.
     */
    @Volatile
    var extraLocalMusic: (suspend (Context, List<Song>) -> List<Song>)? = null

    /**
     * Queries MediaStore for all audio files available on the device. The detailed
     * API distinguishes an empty library from a provider failure or a partial scan.
     */
    suspend fun getLocalMusicScan(context: Context): LocalMusicScanResult = withContext(Dispatchers.IO) {
        val scanStartedNanos = System.nanoTime()
        LocalMediaDiscoveryMetrics.beginScan()
        try {
        val base = if (!hasStoragePermission(context)) {
            if (hasFolderAccess(context)) scanChosenFolder(context)
            else LocalMusicScanResult.Failed(LocalMusicScanIssue.ACCESS_UNAVAILABLE)
        } else {
            scanMediaStore(context)
        }
        val extension = extraLocalMusic ?: return@withContext base
        val baseSongs = when (base) {
            is LocalMusicScanResult.Complete -> base.songs
            is LocalMusicScanResult.Partial -> base.songs
            is LocalMusicScanResult.Failed -> emptyList()
        }
        val expanded = try {
            extension.invoke(context, baseSongs)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w(TAG, "Additional local-media provider failed: ${failure.javaClass.simpleName}")
            return@withContext when (base) {
                is LocalMusicScanResult.Complete -> scanResult(baseSongs, LocalMusicScanIssue.EXTRA_PROVIDER_FAILED)
                is LocalMusicScanResult.Partial -> LocalMusicScanResult.Partial(baseSongs, LocalMusicScanIssue.EXTRA_PROVIDER_FAILED)
                is LocalMusicScanResult.Failed -> LocalMusicScanResult.Failed(LocalMusicScanIssue.EXTRA_PROVIDER_FAILED)
            }
        }
        when (base) {
            is LocalMusicScanResult.Complete -> LocalMusicScanResult.Complete(deduplicateSongs(expanded))
            is LocalMusicScanResult.Partial -> LocalMusicScanResult.Partial(deduplicateSongs(expanded), base.issue)
            is LocalMusicScanResult.Failed -> if (expanded.isEmpty()) base else LocalMusicScanResult.Partial(deduplicateSongs(expanded), base.issue)
        }
        } finally {
            flushMetadataCache(context)
            LocalMediaDiscoveryMetrics.finishScan(scanStartedNanos)
        }
    }

    /**
     * Compatibility API for existing playback, playlist and TV callers. It keeps
     * the historical list contract; the Library search uses [getLocalMusicScan]
     * so it can display partial and failed states honestly.
     */
    suspend fun getLocalMusic(context: Context): List<Song> = when (val scan = getLocalMusicScan(context)) {
        is LocalMusicScanResult.Complete -> scan.songs
        is LocalMusicScanResult.Partial -> scan.songs
        is LocalMusicScanResult.Failed -> emptyList()
    }

    private suspend fun scanMediaStore(context: Context): LocalMusicScanResult {
        val scanContext = currentCoroutineContext()
        val songs = mutableListOf<Song>()
        val videoIdByUri = Downloads.saved.value.entries.associate { (id, uri) -> uri to id }
        val filterNonMusic = AppSettings.filterNonMusicAudio.value
        val musicSelection = if (filterNonMusic) {
            buildString {
                append("${MediaStore.Audio.Media.IS_MUSIC} != 0")
                append(
                    " AND (${MediaStore.Audio.Media.DURATION} >= ?" +
                        " OR ${MediaStore.Audio.Media.DURATION} <= 0" +
                        " OR ${MediaStore.Audio.Media.DURATION} IS NULL)",
                )
                append(" AND ${MediaStore.Audio.Media.IS_ALARM} = 0")
                append(" AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0")
                append(" AND ${MediaStore.Audio.Media.IS_RINGTONE} = 0")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    append(" AND ${MediaStore.Audio.Media.IS_PODCAST} = 0")
                }
            }
        } else {
            "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        }
        // Audify's own downloads must remain visible in Local Music even when
        // a device's media scanner fails to classify a valid audio file as music.
        // RELATIVE_PATH is available from Android 10; DATA is the legacy path.
        val downloadPathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.MediaColumns.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }
        val selection = "($musicSelection) OR ($downloadPathColumn LIKE ?)"
        val selectionArgs = buildList {
            if (filterNonMusic) add(MIN_LOCAL_MUSIC_DURATION_MS.toString())
            add("%Music/${DownloadStore.FOLDER}/%")
        }.toTypedArray()
        val cursor = try {
            LocalMediaDiscoveryMetrics.recordProviderQuery()
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                AUDIO_PROJECTION,
                selection,
                selectionArgs,
                "${MediaStore.Audio.Media.TITLE} ASC",
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w(TAG, "Device local-media query failed: ${failure.javaClass.simpleName}")
            return LocalMusicScanResult.Failed(LocalMusicScanIssue.QUERY_FAILED)
        } ?: return LocalMusicScanResult.Failed(LocalMusicScanIssue.QUERY_UNAVAILABLE)

        var issue: LocalMusicScanIssue? = null
        try {
            cursor.use {
                val columns = AudioColumns(it)
                val treeUri = AppSettings.localMusicFolderUri.value
                val chosen = if (treeUri.isBlank()) null else selectedFolder(treeUri)
                while (it.moveToNext()) {
                    scanContext.ensureActive()
                    try {
                        val displayName = it.getString(columns.displayName).orEmpty()
                        val durationMs = it.getLong(columns.duration)
                        val path = it.getString(columns.data)
                        if (filterNonMusic && !isEligibleLocalMusic(durationMs, displayName, path)) continue
                        if (treeUri.isNotBlank() && !isInFolder(path, chosen)) continue
                        songs.add(columns.song(it, videoIdByUri))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Log.w(TAG, "Could not read a MediaStore audio row: ${failure.javaClass.simpleName}")
                        if (issue == null) issue = LocalMusicScanIssue.QUERY_FAILED
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w(TAG, "Device local-media cursor failed: ${failure.javaClass.simpleName}")
            if (issue == null) issue = LocalMusicScanIssue.QUERY_FAILED
        }
        return scanResult(deduplicateSongs(songs), issue)
    }

    /**
     * A single physical file can arrive through MediaStore, a persisted folder
     * tree, or Audify's download index. URI-only deduplication misses MediaStore
     * aliases for the same path; retain the first (usually richer) row whenever
     * either its normalized path or URI has already been seen. Different files
     * with identical tags remain separate tracks.
     */
    internal fun deduplicateSongs(songs: List<Song>): List<Song> {
        val seen = HashSet<String>(songs.size * 2)
        return songs.filter { song ->
            val identities = buildList {
                song.localPath?.takeIf(String::isNotBlank)?.let { path ->
                    add("path:${path.replace('\\', '/').trimEnd('/').lowercase(Locale.ROOT)}")
                }
                song.localUri?.takeIf(String::isNotBlank)?.let { uri ->
                    val normalizedUri = runCatching {
                        val separator = uri.indexOf("://")
                        if (separator > 0) {
                            uri.substring(0, separator).lowercase(Locale.ROOT) + uri.substring(separator)
                        } else uri
                    }.getOrDefault(uri)
                    add("uri:$normalizedUri")
                }
                // Download records can point at the same catalogue track while
                // retaining different local file URIs (for example, a second
                // download of the same source). Keep the catalogue identity as
                // an additional alias, not a fallback, so URI/path aliases and
                // source IDs are both collapsed. Local files with identical
                // title/artist tags but different IDs remain distinct.
                song.videoId.takeIf(String::isNotBlank)?.let { add("track:$it") }
                if (isEmpty()) add("row:${song.hashCode()}")
            }
            if (identities.any(seen::contains)) {
                // A duplicate can bridge two identities (for example a SAF
                // URI and a MediaStore URI for one path). Remember every alias
                // even when the row itself is dropped, otherwise a later row
                // carrying only the second URI can leak back into the result.
                seen.addAll(identities)
                false
            } else {
                seen.addAll(identities)
                true
            }
        }
    }

    private val AUDIO_PROJECTION = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.DATA,
        MediaStore.Audio.Media.DATE_ADDED,
        MediaStore.Audio.Media.DATE_MODIFIED,
        MediaStore.Audio.Media.TRACK,
        MediaStore.Audio.Media.SIZE,
    )

    /**
     * Where [AUDIO_PROJECTION]'s columns landed in one cursor, looked up once
     * rather than per row — and the one reading of a row into a [Song], so a
     * file opened from a file manager comes out exactly as the same file does
     * in Local Music. That sameness is what lets a like or a playlist entry
     * made from either be found from the other.
     */
    private class AudioColumns(cursor: Cursor) {
        val id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val displayName = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val albumId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val data = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
        val dateAdded = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
        val dateModified = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
        val track = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
        val size = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

        fun song(cursor: Cursor, videoIdByUri: Map<String, String>): Song {
            val rowId = cursor.getLong(id)
            val name = cursor.getString(displayName).orEmpty()
            val artId = cursor.getLong(albumId)
            val durationMs = cursor.getLong(duration)
            val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, rowId).toString()
            val songTitle = cursor.getString(title).cleanTag()?.removeAudioExtension()
                ?: name.substringBeforeLast('.').takeIf { it.isNotBlank() }
                ?: "Track $rowId"
            val trackNumber = if (track >= 0 && !cursor.isNull(track)) {
                trackNumberFromMediaStore(cursor.getInt(track))
            } else {
                null
            }
            return Song(
                videoId = videoIdByUri[contentUri] ?: contentUri,
                title = songTitle,
                artist = cursor.getString(artist).cleanTag() ?: "Unknown Artist",
                thumbnailUrl = if (artId > 0) ContentUris.withAppendedId(ALBUM_ART_URI, artId).toString() else null,
                durationText = durationMs.takeIf { it > 0 }?.let { formatDuration(it) },
                albumName = cursor.getString(album).cleanTag(),
                localUri = contentUri,
                localPath = cursor.getString(data),
                localDateAddedSeconds = cursor.getLong(dateAdded),
                localDateModifiedSeconds = cursor.getLong(dateModified),
                trackNumber = trackNumber,
            )
        }
    }

    // Lazy so loading this object doesn't touch the framework: unit tests of
    // the pure helpers here run against a stub Uri.parse that returns null.
    private val ALBUM_ART_URI: Uri by lazy { "content://media/external/audio/albumart".toUri() }

    /**
     * Which of [songs] still have a file behind them, in their order — for an
     * offline playlist, whose record outlives a file deleted from under it.
     *
     * One MediaStore query for every row it indexes, by id, rather than a
     * listing of the whole device; a `file://` row is asked of the disk. Rows
     * this can't check — another provider's, or every row while the storage
     * permission is missing — are kept: hiding a track because it couldn't be
     * looked at would empty a playlist over a permission prompt.
     */
    suspend fun present(context: Context, songs: List<Song>): List<Song> = withContext(Dispatchers.IO) {
        val mediaIds = songs.mapNotNull { it.localUri?.mediaStoreAudioId() }
        val existing = HashSet<Long>()
        val queryCompleted = mediaIds.isNotEmpty() && runCatching {
            mediaIds.distinct().chunked(500).all { chunk ->
                val cursor = context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Audio.Media._ID),
                    "${MediaStore.Audio.Media._ID} IN (${chunk.joinToString(",")})",
                    null,
                    null,
                ) ?: return@all false
                cursor.use {
                    while (it.moveToNext()) existing += it.getLong(0)
                }
                true
            }
        }.getOrDefault(false)
        // MediaStore only answers for files this app may see. Without the
        // permission its silence is not an answer, except for this app's own
        // downloads, which it always sees.
        val trustMissing = canTrustMissingMediaStoreRows(
            queryCompleted = queryCompleted,
            hasStoragePermission = hasStoragePermission(context),
        )
        songs.filter { song ->
            val uri = song.localUri ?: return@filter false
            val id = uri.mediaStoreAudioId()
            when {
                id != null -> id in existing || !trustMissing
                uri.startsWith("file://") -> uri.toUri().path?.let { File(it).exists() } != false
                else -> true
            }
        }
    }

    /** A missing MediaStore row is evidence only after every lookup completed successfully. */
    internal fun canTrustMissingMediaStoreRows(
        queryCompleted: Boolean,
        hasStoragePermission: Boolean,
    ): Boolean = queryCompleted && hasStoragePermission

    /** The row id of a `content://media/…/audio/media/<id>` uri, else null. */
    private fun String.mediaStoreAudioId(): Long? {
        if (!startsWith("content://media/")) return null
        val uri = this.toUri()
        val segments = uri.pathSegments
        if (segments.size < 2 || segments[segments.size - 2] != "media" || "audio" !in segments) return null
        return segments.last().toLongOrNull()
    }

    /**
     * A file another app handed over to be played — "Open with" from a file
     * manager, a tap on an attachment.
     *
     * Read as Local Music would read it whenever MediaStore indexes it, so a
     * heart or a playlist entry made from here is the same entry the Local
     * Music folder shows; otherwise off the file's own tags, under the name
     * the sending app gave it.
     */
    suspend fun songFromUri(context: Context, uri: Uri): Song = withContext(Dispatchers.IO) {
        mediaStoreRow(context, uri)?.let { return@withContext it }
        val name = runCatching {
            LocalMediaDiscoveryMetrics.recordProviderQuery()
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Audio"
        buildSongFromUri(context, uri.toString(), name).also {
            flushMetadataCache(context)
        }
    }

    /** The MediaStore row behind [uri], when there is one this app may read. */
    private fun mediaStoreRow(context: Context, uri: Uri): Song? = runCatching {
        val resolver = context.contentResolver
        val (target, selection, args) = when {
            uri.scheme == "file" -> {
                val path = uri.path ?: return@runCatching null
                Triple(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "${MediaStore.Audio.Media.DATA} = ?", arrayOf(path))
            }
            uri.authority == MediaStore.AUTHORITY -> Triple(uri, null, null)
            // A documents-provider uri (most file managers) names the same
            // file MediaStore does under another id; API 29 can translate.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && DocumentsContract.isDocumentUri(context, uri) ->
                Triple(MediaStore.getMediaUri(context, uri) ?: return@runCatching null, null, null)
            else -> return@runCatching null
        }
        LocalMediaDiscoveryMetrics.recordProviderQuery()
        resolver.query(target, AUDIO_PROJECTION, selection, args, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val videoIdByUri = Downloads.saved.value.entries.associate { (id, saved) -> saved to id }
            AudioColumns(cursor).song(cursor, videoIdByUri)
        }
    }.getOrNull()

    /**
     * Use a row already resolved by the bounded batch query. Never issue an
     * individual MediaStore query here: unresolved SAF/provider URIs are read
     * through their granted URI and keep their own identity.
     */
    private fun buildScannedSong(
        context: Context,
        uri: String,
        fileName: String,
        scanned: ScannedTags,
        canonical: Song? = null,
    ): Song {
        if (canonical != null) return canonical.copy(
            albumName = canonical.albumName ?: scanned.albumName,
            thumbnailUrl = canonical.thumbnailUrl ?: scanned.artworkUrl,
            localDateAddedSeconds = canonical.localDateAddedSeconds ?: scanned.dateAddedSeconds,
            localDateModifiedSeconds = canonical.localDateModifiedSeconds ?: scanned.dateModifiedSeconds,
        )
        return buildSongFromUri(context, uri, fileName, scanned)
    }

    /** Human-readable path for the folder setting without exposing provider internals. */
    fun selectedFolderLabel(treeUri: String): String? = selectedFolder(treeUri)?.label

    private fun isInFolder(path: String?, folder: SelectedFolder?): Boolean {
        if (folder == null) return false
        val candidate = path?.normalizedPath() ?: return false
        return candidate == folder.absolutePath || candidate.startsWith("${folder.absolutePath}/")
    }

    private data class SelectedFolder(val absolutePath: String, val label: String)

    private fun selectedFolder(treeUri: String): SelectedFolder? = runCatching {
        val documentId = DocumentsContract.getTreeDocumentId(treeUri.toUri())
        if (documentId.startsWith("raw:")) {
            val path = documentId.removePrefix("raw:").normalizedPath()
            return@runCatching SelectedFolder(path, path.substringAfterLast('/'))
        }
        val volume = documentId.substringBefore(':')
        val relative = documentId.substringAfter(':', "").trim('/')
        val volumeRoot = if (volume.equals("primary", ignoreCase = true)) {
            "/storage/emulated/0"
        } else {
            "/storage/$volume"
        }
        SelectedFolder(
            absolutePath = listOf(volumeRoot, relative).filter { it.isNotBlank() }.joinToString("/").normalizedPath(),
            label = relative.ifBlank { volume },
        )
    }.getOrNull()

    private fun String.normalizedPath(): String =
        replace('\\', '/').trimEnd('/').lowercase(Locale.ROOT)

    /**
     * MediaStore's `IS_MUSIC` flag is advisory and often includes notification
     * sounds, voice notes and recorder output. Keep this second gate independent
     * of scanner metadata so the same bad rows stay out across Android vendors.
     */
    internal fun isEligibleLocalMusic(durationMs: Long, displayName: String, path: String?): Boolean {
        if (durationMs in 1 until MIN_LOCAL_MUSIC_DURATION_MS) return false

        val fileName = path?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: displayName
        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (extension !in localMusicExtensions) return false

        val normalizedPath = path
            ?.replace('\\', '/')
            ?.lowercase(Locale.ROOT)
            ?: return true
        return nonMusicPathSegments.none(normalizedPath::contains)
    }

    private fun String.removeAudioExtension(): String {
        val extension = substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (extension in localMusicExtensions || extension == "wav") {
            substringBeforeLast('.').ifBlank { this }
        } else {
            this
        }
    }

    internal fun isAudioFileName(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.endsWith(".mp3") || lower.endsWith(".m4a") ||
            lower.endsWith(".flac") || lower.endsWith(".wav") ||
            lower.endsWith(".ogg") || lower.endsWith(".opus") ||
            lower.endsWith(".aac") || lower.endsWith(".webm") ||
            lower.endsWith(".dsf") || lower.endsWith(".dff") ||
            lower.endsWith(".3gp")
    }

    /**
     * A song built from a file in the downloads folder the app has no record of
     * — one copied in by hand, or left behind by an install whose record is
     * gone. The file's own tags are the only thing there is to go on; [scanned]
     * fills in what the retriever couldn't read, since the media scanner and
     * `MediaMetadataRetriever` do not agree on every container.
     */
    private fun buildSongFromUri(
        context: Context,
        uriStr: String,
        fileName: String,
        scanned: ScannedTags? = null,
    ): Song {
        val file = runCatching { uriStr.toUri() }.getOrNull()
            ?.takeIf { it.scheme == "file" }
            ?.path
            ?.let(::File)
        val modifiedMillis = scanned?.modifiedMillis
            ?: file?.lastModified()?.takeIf { it > 0 }
        val sizeBytes = scanned?.sizeBytes ?: file?.length()
        val cache = runCatching { LocalMediaMetadataCache.get(context) }.getOrNull()
        val cached = cache?.get(uriStr, modifiedMillis, sizeBytes)
        val metadata = if (cached != null) {
            LocalMediaDiscoveryMetrics.recordCacheHit()
            cached
        } else {
            LocalMediaDiscoveryMetrics.recordMetadataExtraction()
            LocalMediaDiscoveryMetrics.extractionStarted()
            try {
                val extraction = runCatching {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uriStr.toUri())
                        LocalMediaMetadata(
                            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf(String::isNotBlank),
                            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf(String::isNotBlank),
                            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).cleanTag(),
                            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                ?.toLongOrNull()?.takeIf { it > 0 },
                            trackNumber = trackNumberFromTag(
                                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER),
                            ),
                        )
                    } finally {
                        retriever.release()
                    }
                }
                val extracted = extraction.getOrDefault(LocalMediaMetadata(null, null, null, null, null))
                if (extraction.isSuccess) {
                    cache?.put(uriStr, modifiedMillis, sizeBytes, extracted)
                }
                extracted
            } finally {
                LocalMediaDiscoveryMetrics.extractionFinished()
            }
        }
        val title = metadata.title?.takeIf(String::isNotBlank) ?: fileName.substringBeforeLast(".")
        val artist = metadata.artist?.takeIf(String::isNotBlank) ?: "Unknown Artist"
        val albumName = metadata.album
        val durationText = metadata.durationMs?.let(::formatDuration)
        val trackNumber = metadata.trackNumber

        return Song(
            videoId = uriStr,
            title = title,
            artist = artist,
            thumbnailUrl = scanned?.artworkUrl ?: LocalArtFetcher.trackArtUrl(uriStr),
            durationText = durationText,
            albumName = albumName ?: scanned?.albumName,
            localUri = uriStr,
            localDateAddedSeconds = scanned?.dateAddedSeconds,
            localDateModifiedSeconds = scanned?.dateModifiedSeconds,
            trackNumber = trackNumber,
        )
    }

    /** Cache persistence is best-effort; a preference failure must not fail discovery. */
    private fun flushMetadataCache(context: Context) {
        runCatching { LocalMediaMetadataCache.get(context).flush() }
            .onFailure { failure -> Log.w(TAG, "Local metadata cache could not be persisted: ${failure.javaClass.simpleName}") }
    }

    /**
     * MediaStore packs the disc into the same int (`disc * 1000 + track`), so
     * 1003 is disc 1 track 3 rather than track 1003. Unpacks it; null when the
     * scanner wrote nothing usable.
     */
    internal fun trackNumberFromMediaStore(raw: Int?): Int? {
        if (raw == null || raw <= 0) return null
        val track = if (raw >= 1000) raw % 1000 else raw
        return track.takeIf { it in 1..999 }
    }

    /**
     * `CD_TRACK_NUMBER` arrives as `"3"` or `"3/12"`. Takes the head; null when
     * it isn't a number.
     */
    internal fun trackNumberFromTag(raw: String?): Int? {
        val head = raw?.substringBefore('/')?.trim() ?: return null
        return head.toIntOrNull()?.takeIf { it in 1..999 }
    }

    private fun formatDuration(ms: Long): String {
        val totalSecs = ms / 1000
        val minutes = totalSecs / 60
        val secs = totalSecs % 60
        return String.format(Locale.ROOT, "%d:%02d", minutes, secs)
    }
}
