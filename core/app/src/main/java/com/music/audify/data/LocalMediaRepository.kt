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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.cancellation.CancellationException
import java.io.File
import java.util.Locale

object LocalMediaRepository {

    private const val TAG = "Audify"
    private const val MIN_LOCAL_MUSIC_DURATION_MS = 30_000L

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
        val songs = mutableListOf<Song>()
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
            )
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
                            val modified = it.getLong(3).takeIf { value -> value > 0 }?.div(1_000)
                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                val segment = "/${name.lowercase(Locale.ROOT)}/"
                                if (filterNonMusic && nonMusicPathSegments.contains(segment)) continue
                                walk(childId, depth + 1)
                            } else if (isAudioFileName(name) || mime.startsWith("audio/")) {
                                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, childId).toString()
                                songs.add(buildScannedSong(context, uri, name, ScannedTags(null, null, modified, modified)))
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
        val appDownloads = Downloads.getDownloadedSongs(context)
        // Download records can retain a file:// URI while Android exposes the
        // same physical file as content://media/.... Resolve indexed file URIs
        // to their MediaStore row before comparing them with the device library;
        // otherwise the Downloads and Local Music scans can publish two rows for
        // one file when the provider does not expose DATA on the library query.
        val canonicalDownloads = appDownloads.map { song ->
            val uri = song.localUri?.toUri()
            if (uri == null) song else {
                val canonicalUri = if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    DocumentsContract.isDocumentUri(context, uri)
                ) {
                    runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull() ?: uri
                } else uri
                val mediaStoreSong = if (canonicalUri.scheme == "file") {
                    runCatching { mediaStoreRow(context, canonicalUri) }.getOrNull()
                } else null
                song.copy(
                    localUri = mediaStoreSong?.localUri ?: canonicalUri.toString(),
                    localPath = song.localPath
                        ?: mediaStoreSong?.localPath
                        ?: uri.takeIf { it.scheme == "file" }?.path,
                )
            }
        }
        val knownUris = (appDownloads + canonicalDownloads).mapNotNull { it.localUri }.toSet()
        val extraSongs = mutableListOf<Song>()

        /** uri to what the media scanner read off that file. */
        val scanned = mutableMapOf<String, ScannedTags>()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Files copied in by hand are not in MediaStore until scanned.
                indexManualDownloads(context)
                val projection = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.ALBUM_ID,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                )
                val (selection, selectionArgs) = DownloadStore.mediaStoreFolderSelection()

                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    null,
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                    val dateModifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                    val albumArtBaseUri = "content://media/external/audio/albumart".toUri()

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: continue
                        val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                        val albumId = cursor.getLong(albumIdCol)
                        val tags = ScannedTags(
                            albumName = cursor.getString(albumCol).cleanTag(),
                            artworkUrl = if (albumId > 0) {
                                ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                            } else {
                                null
                            },
                            dateAddedSeconds = cursor.getLong(dateAddedCol),
                            dateModifiedSeconds = cursor.getLong(dateModifiedCol),
                        )
                        scanned[contentUri] = tags
                        if (contentUri !in knownUris && isAudioFileName(name)) {
                            extraSongs.add(buildSongFromUri(context, contentUri, name, tags))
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
        }.onFailure { Log.w(TAG, "Failed scanning Music/${DownloadStore.FOLDER} directory: ${it.message}") }

        // The folder the person chose for downloads is not a MediaStore path, so
        // whatever they put in it by hand is read through the document tree.
        val treeSongs = runCatching { scanDownloadFolder(context, knownUris) }
            .onFailure { Log.w(TAG, "Failed scanning chosen download folder: ${it.message}") }
            .getOrDefault(emptyList())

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
    private fun scanDownloadFolder(
        context: Context,
        knownUris: Set<String>,
    ): List<Song> {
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
        val songs = mutableListOf<Song>()

        fun walk(documentId: String, depth: Int) {
            if (depth > 12) return
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
            context.contentResolver.query(children, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val childId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1).orEmpty()
                    val mime = cursor.getString(2).orEmpty()
                    val modified = cursor.getLong(3).takeIf { it > 0 }?.div(1_000)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(childId, depth + 1)
                    } else if (isAudioFileName(name) || mime.startsWith("audio/")) {
                        if (childId in knownDocIds) continue
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, childId).toString()
                        songs.add(buildScannedSong(context, uri, name, ScannedTags(null, null, modified, modified)))
                    }
                }
            }
        }

        walk(DocumentsContract.getTreeDocumentId(tree), 0)
        return songs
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
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Audio"
        buildSongFromUri(context, uri.toString(), name)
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
        resolver.query(target, AUDIO_PROJECTION, selection, args, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val videoIdByUri = Downloads.saved.value.entries.associate { (id, saved) -> saved to id }
            AudioColumns(cursor).song(cursor, videoIdByUri)
        }
    }.getOrNull()

    /**
     * Prefer MediaStore's canonical row whenever a SAF/file URI refers to an
     * indexed device file. This collapses provider-specific URI aliases onto
     * the same localUri + localPath used by the main device scan. Files not
     * indexed by MediaStore remain readable through their original URI.
     */
    private fun buildScannedSong(
        context: Context,
        uri: String,
        fileName: String,
        scanned: ScannedTags,
    ): Song {
        val canonical = runCatching { mediaStoreRow(context, uri.toUri()) }.getOrNull()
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
        var title = fileName.substringBeforeLast(".")
        var artist = "Unknown Artist"
        var albumName: String? = null
        var durationText: String? = null
        var trackNumber: Int? = null

        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uriStr.toUri())
                val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                val metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                val metaAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                val metaDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                val metaTrack = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)

                if (!metaTitle.isNullOrBlank()) title = metaTitle
                if (!metaArtist.isNullOrBlank()) artist = metaArtist
                albumName = metaAlbum.cleanTag()
                if (metaDur != null && metaDur > 0) durationText = formatDuration(metaDur)
                trackNumber = trackNumberFromTag(metaTrack)
            } finally {
                retriever.release()
            }
        }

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
