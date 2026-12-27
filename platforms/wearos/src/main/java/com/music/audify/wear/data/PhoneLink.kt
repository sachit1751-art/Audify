// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.wear.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import com.music.audify.ui.theme.AudifyBrand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong
import com.music.audify.wear.playback.Speaker
import com.music.audify.wear.WearProtocol as P
import com.music.audify.wear.PodcastPlayRequest

/**
 * The watch's whole view of the phone.
 *
 * Listens only while the app is on screen ([start]/[stop] follow the activity),
 * so a watch app in the background costs nothing: there is no listener service
 * here to be woken by every track change the phone makes.
 *
 * Taps are answered on the watch at once and the phone's word is taken when it
 * arrives. A field the user just changed is held at its new value for a moment,
 * so a state the phone published a few milliseconds *before* the tap reached it
 * can't flick the glyph back.
 */
class PhoneLink(context: Context, private val scope: CoroutineScope) :
    DataClient.OnDataChangedListener,
    CapabilityClient.OnCapabilityChangedListener {

    private val dataClient = Wearable.getDataClient(context)
    private val messageClient = Wearable.getMessageClient(context)
    private val capabilityClient = Wearable.getCapabilityClient(context)

    private val _link = MutableStateFlow(Link.Connecting)
    val link: StateFlow<Link> = _link.asStateFlow()

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    private val _themeColors = MutableStateFlow(WearThemeColors())
    val themeColors: StateFlow<WearThemeColors> = _themeColors.asStateFlow()

    /** Whether the phone has said anything at all yet, so "nothing playing" can be told from "not heard". */
    private val _heard = MutableStateFlow(false)
    val heard: StateFlow<Boolean> = _heard.asStateFlow()

    private val _artwork = MutableStateFlow<ImageBitmap?>(null)
    val artwork: StateFlow<ImageBitmap?> = _artwork.asStateFlow()

    private val _volume = MutableStateFlow<Volume?>(null)
    val volume: StateFlow<Volume?> = _volume.asStateFlow()

    private val _queue = MutableStateFlow<Queue?>(null)
    private val queueSnapshotGeneration = AtomicLong(0L)
    val queue: StateFlow<Queue?> = _queue.asStateFlow()

    private val _podcasts = MutableStateFlow<List<PodcastShowRow>?>(null)
    val podcasts: StateFlow<List<PodcastShowRow>?> = _podcasts.asStateFlow()

    /** The phone's outputs, as its own player lists them. Null until asked. */
    private val _outputs = MutableStateFlow<List<PhoneOutput>?>(null)
    val outputs: StateFlow<List<PhoneOutput>?> = _outputs.asStateFlow()

    /**
     * Whether this watch is the phone's speaker. The phone still owns the
     * queue and the state — everything on screen is still the phone's — and
     * [Speaker] only plays what it is told.
     */
    private val _watchSpeaker = MutableStateFlow(false)
    val watchSpeaker: StateFlow<Boolean> = _watchSpeaker.asStateFlow()

    @Volatile private var phoneNode: String? = null
    private var artId: String? = null
    private var artJob: Job? = null
    private var started = false
    private var podcastSnapshotAt = 0L

    private class Hold<T>(val value: T, val until: Long)

    private var holdPlaying: Hold<Boolean>? = null
    private var holdLiked: Hold<Boolean>? = null
    private var holdShuffle: Hold<Boolean>? = null
    private var holdRepeat: Hold<Int>? = null
    private var holdVolumeUntil = 0L

    private var pendingSteps = 0
    private var volumeJob: Job? = null

    fun start() {
        if (started) return
        started = true
        dataClient.addListener(this)
        capabilityClient.addListener(this, P.CAPABILITY_PHONE)
        scope.launch {
            readCached()
            connect()
        }
    }

    fun stop() {
        if (!started) return
        started = false
        dataClient.removeListener(this)
        capabilityClient.removeListener(this, P.CAPABILITY_PHONE)
    }

    fun retry() {
        _link.value = Link.Connecting
        scope.launch { connect() }
    }

    // ---- Commands, each answered on the watch first ----

    fun togglePlay() {
        val now = System.currentTimeMillis()
        _nowPlaying.update { np ->
            np ?: return@update null
            val playing = !np.playing
            holdPlaying = Hold(playing, now + HOLD_MS)
            if (playing) {
                np.copy(playing = true)
            } else {
                // Freeze the ring where it is rather than let it run on to the
                // phone's answer.
                np.copy(playing = false, advancing = false, positionMs = np.positionAt(now), positionAt = now)
            }
        }
        send(P.CMD_TOGGLE)
    }

    fun next() = send(P.CMD_NEXT)

    fun previous() = send(P.CMD_PREVIOUS)

    fun toggleLike() {
        if (_nowPlaying.value?.canLike != true) return
        _nowPlaying.update { np ->
            np ?: return@update null
            holdLiked = Hold(!np.liked, System.currentTimeMillis() + HOLD_MS)
            np.copy(liked = !np.liked)
        }
        send(P.CMD_LIKE)
    }

    fun toggleShuffle() {
        _nowPlaying.update { np ->
            np ?: return@update null
            holdShuffle = Hold(!np.shuffle, System.currentTimeMillis() + HOLD_MS)
            np.copy(shuffle = !np.shuffle)
        }
        send(P.CMD_SHUFFLE)
    }

    fun cycleRepeat() {
        _nowPlaying.update { np ->
            np ?: return@update null
            // Same cycle as the phone: off -> all -> one -> off.
            val next = when (np.repeatMode) {
                REPEAT_OFF -> REPEAT_ALL
                REPEAT_ALL -> REPEAT_ONE
                else -> REPEAT_OFF
            }
            holdRepeat = Hold(next, System.currentTimeMillis() + HOLD_MS)
            np.copy(repeatMode = next)
        }
        send(P.CMD_REPEAT)
    }

    /** Hold-to-seek's answer. The ring jumps there now; the phone confirms. */
    fun seekTo(positionMs: Long) {
        val now = System.currentTimeMillis()
        _nowPlaying.update { it?.copy(positionMs = positionMs, positionAt = now) }
        send(P.CMD_SEEK, positionMs.toString())
    }

    fun skipTo(index: Int) = send(P.CMD_SKIP_TO, index.toString())

    fun skipToEntry(queueEntryId: String) {
        if (queueEntryId.isNotBlank()) send(P.CMD_SKIP_TO_ENTRY, queueEntryId)
    }

    fun requestQueue() = send(P.CMD_QUEUE)

    fun requestPodcasts() = send(P.CMD_PODCASTS)

    fun playPodcast(episode: PodcastEpisodeRow) {
        send(P.CMD_PODCAST_PLAY, PodcastPlayRequest(episode.feedId, episode.episodeId).encode())
    }

    /**
     * The crown. Moves the readout at once and sends the steps in small
     * batches, so a fast spin is a handful of messages rather than dozens.
     * The phone turns whichever is the speaker — itself, or this watch.
     */
    fun adjustVolume(steps: Int) {
        if (steps == 0) return
        holdVolumeUntil = System.currentTimeMillis() + VOLUME_HOLD_MS
        _volume.update { v -> v?.copy(level = (v.level + steps).coerceIn(0, v.max)) }
        pendingSteps += steps
        if (volumeJob?.isActive == true) return
        volumeJob = scope.launch {
            delay(VOLUME_BATCH_MS)
            val batch = pendingSteps
            pendingSteps = 0
            if (batch != 0) sendNow(P.CMD_VOLUME, batch.toString())
        }
    }

    // ---- Output: the phone's devices, or this watch ----

    fun requestOutputs() = send(P.CMD_OUTPUTS)

    /** Play through one of the phone's outputs — the phone takes the music back if the watch had it. */
    fun playOnPhone(output: PhoneOutput) {
        _watchSpeaker.value = false
        _outputs.update { list -> list?.map { it.copy(active = it.id == output.id) } }
        send(P.CMD_SELECT_OUTPUT, output.id.toString())
    }

    /** Make this watch the phone's speaker. */
    fun playOnWatch(context: Context) {
        if (_watchSpeaker.value) return
        _watchSpeaker.value = true
        _outputs.update { list -> list?.map { it.copy(active = false) } }
        // Up before the phone's first load arrives, and while the app is on
        // screen, so it is allowed to become a foreground service.
        Speaker.prepare(context)
        send(P.CMD_SPEAKER_WATCH)
    }

    // ---- Data Layer ----

    override fun onDataChanged(events: DataEventBuffer) {
        // Copied out before returning: the buffer is released after this call.
        val changes = try {
            events.mapNotNull { event ->
                val item = event.dataItem
                when (event.type) {
                    DataEvent.TYPE_CHANGED -> Triple(item.uri.path, item.uri.host, DataMapItem.fromDataItem(item).dataMap)
                    DataEvent.TYPE_DELETED -> Triple(item.uri.path, item.uri.host, null)
                    else -> null
                }
            }
        } finally {
            events.release()
        }
        changes.forEach { (path, host, map) ->
            // Fresh state is proof of a live phone, and says which node it is.
            if (host != null && phoneNode == null) phoneNode = host
            _link.value = Link.Connected
            when (path) {
                P.PATH_NOW_PLAYING -> if (map == null) {
                    _nowPlaying.value = null
                    holdPlaying = null
                    holdLiked = null
                    holdShuffle = null
                    holdRepeat = null
                    artId = null
                    artJob?.cancel()
                    _artwork.value = null
                    queueSnapshotGeneration.incrementAndGet()
                    _queue.value = null
                } else applyNowPlaying(map)
                P.PATH_QUEUE -> if (map == null) {
                    queueSnapshotGeneration.incrementAndGet()
                    _queue.value = null
                } else applyQueue(map)
                P.PATH_OUTPUTS -> map?.let(::applyOutputs)
                P.PATH_PODCASTS -> map?.let(::applyPodcasts)
            }
        }
    }

    override fun onCapabilityChanged(info: CapabilityInfo) {
        val node = info.nodes.firstOrNull { it.isNearby } ?: info.nodes.firstOrNull()
        phoneNode = node?.id
        if (node == null) {
            _link.value = Link.NoPhone
        } else if (_link.value != Link.Connected) {
            scope.launch { connect() }
        }
    }

    private fun applyOutputs(map: DataMap) {
        _watchSpeaker.value = map.getBoolean(P.KEY_WATCH_SPEAKER)
        _outputs.value = map.getDataMapArrayList(P.KEY_OUTPUTS).orEmpty().map {
            PhoneOutput(
                id = it.getInt(P.KEY_OUTPUT_ID),
                name = it.getString(P.KEY_OUTPUT_NAME).orEmpty(),
                kind = it.getString(P.KEY_OUTPUT_KIND).orEmpty(),
                active = it.getBoolean(P.KEY_OUTPUT_ACTIVE),
            )
        }
    }

    private fun applyPodcasts(map: DataMap) {
        val snapshotAt = map.getLong(P.KEY_POSITION_AT)
        if (!shouldApplyPodcastSnapshot(snapshotAt, podcastSnapshotAt)) return
        podcastSnapshotAt = snapshotAt
        _podcasts.value = map.getDataMapArrayList(P.KEY_PODCAST_SHOWS).orEmpty().map { show ->
            val feedId = show.getString(P.KEY_PODCAST_FEED_ID).orEmpty()
            PodcastShowRow(
                id = feedId,
                title = show.getString(P.KEY_PODCAST_SHOW_TITLE).orEmpty(),
                description = show.getString(P.KEY_PODCAST_DESCRIPTION).orEmpty(),
                category = show.getString(P.KEY_PODCAST_CATEGORY) ?: "Subscriptions",
                episodes = show.getDataMapArrayList(P.KEY_PODCAST_EPISODES).orEmpty().map { episode ->
                    PodcastEpisodeRow(
                        feedId = feedId,
                        episodeId = episode.getString(P.KEY_PODCAST_EPISODE_ID).orEmpty(),
                        title = episode.getString(P.KEY_PODCAST_EPISODE_TITLE).orEmpty(),
                        published = episode.getString(P.KEY_PODCAST_PUBLISHED).orEmpty(),
                        durationMs = episode.getLong(P.KEY_PODCAST_DURATION_MS),
                        positionMs = episode.getLong(P.KEY_PODCAST_POSITION_MS),
                        completed = episode.getBoolean(P.KEY_PODCAST_COMPLETED),
                    )
                },
            )
        }.filter { it.id.isNotBlank() && it.title.isNotBlank() }
    }

    private suspend fun readCached() {
        readCachedPath(P.PATH_NOW_PLAYING, ::applyNowPlaying)
        // The Data Layer retains the last catalogue snapshot while the phone is
        // offline. Read it before connect() so the Podcasts action remains useful
        // on a disconnected watch instead of spinning forever on a null state.
        readCachedPath(P.PATH_PODCASTS, ::applyPodcasts)
    }

    private suspend fun readCachedPath(path: String, apply: (DataMap) -> Unit) {
        val uri = Uri.Builder().scheme(PutDataRequest.WEAR_URI_SCHEME).path(path).build()
        val items = runCatching { dataClient.getDataItems(uri).await() }.getOrNull() ?: return
        try {
            items.map { DataMapItem.fromDataItem(it).dataMap }
                .maxByOrNull { it.getLong(P.KEY_POSITION_AT) }
                ?.let(apply)
        } finally {
            items.release()
        }
    }

    private suspend fun connect() {
        val node = findPhone()
        phoneNode = node
        if (node == null) {
            _link.value = Link.NoPhone
            return
        }
        if (sendNow(P.CMD_SYNC)) _link.value = Link.Connected
    }

    private suspend fun findPhone(): String? = withTimeoutOrNull(FIND_TIMEOUT_MS) {
        runCatching {
            val info = capabilityClient.getCapability(P.CAPABILITY_PHONE, CapabilityClient.FILTER_REACHABLE).await()
            (info.nodes.firstOrNull { it.isNearby } ?: info.nodes.firstOrNull())?.id
        }.getOrNull()
    }

    private fun send(command: String, arg: String = "") {
        scope.launch { sendNow(command, arg) }
    }

    private suspend fun sendNow(command: String, arg: String = ""): Boolean {
        repeat(2) { attempt ->
            val node = phoneNode ?: findPhone()?.also { phoneNode = it }
            if (node == null) {
                _link.value = Link.NoPhone
                return false
            }
            val sent = runCatching {
                messageClient.sendMessage(node, "${P.PATH_COMMAND}/$command", arg.toByteArray()).await()
            }.onFailure { Log.w(TAG, "send $command (attempt $attempt): ${it.message}") }.isSuccess
            if (sent) return true
            // The node may have changed (phone rebooted, re-paired): look again once.
            phoneNode = null
        }
        _link.value = Link.NoPhone
        return false
    }

    private fun applyNowPlaying(map: DataMap) {
        _heard.value = true
        _watchSpeaker.value = map.getBoolean(P.KEY_WATCH_SPEAKER)
        _themeColors.value = WearThemeColors(
            primary = Color(map.getInt(P.KEY_THEME_PRIMARY, AudifyBrand.primary.toArgb())),
            secondary = Color(map.getInt(P.KEY_THEME_SECONDARY, 0xFFA1A1AA.toInt())),
        )
        val now = System.currentTimeMillis()
        val incoming = NowPlaying.from(map)
        _nowPlaying.value = incoming?.let { merge(it, now) }
        if (incoming == null) {
            // A no-track snapshot invalidates the previous queue, not just its title/art.
            queueSnapshotGeneration.incrementAndGet()
            _queue.value = null
        }

        if (now >= holdVolumeUntil && map.containsKey(P.KEY_VOLUME)) {
            _volume.value = Volume(map.getInt(P.KEY_VOLUME), map.getInt(P.KEY_VOLUME_MAX))
        }

        val id = map.getString(P.KEY_ART_ID)
        if (id == artId) return
        artId = id
        artJob?.cancel()
        val asset = map.getAsset(P.KEY_ART)
        if (asset == null) {
            _artwork.value = null
            return
        }
        artJob = scope.launch {
            val bitmap = decode(asset)
            if (artId == id) _artwork.value = bitmap
        }
    }

    private fun merge(incoming: NowPlaying, now: Long): NowPlaying {
        fun <T> Hold<T>?.resolve(actual: T, clear: () -> Unit): T = when {
            this == null -> actual
            now > until || value == actual -> { clear(); actual }
            else -> value
        }
        return incoming.copy(
            playing = holdPlaying.resolve(incoming.playing) { holdPlaying = null },
            liked = holdLiked.resolve(incoming.liked) { holdLiked = null },
            shuffle = holdShuffle.resolve(incoming.shuffle) { holdShuffle = null },
            repeatMode = holdRepeat.resolve(incoming.repeatMode) { holdRepeat = null },
        )
    }

    private fun applyQueue(map: DataMap) {
        val generation = queueSnapshotGeneration.incrementAndGet()
        val items = map.getDataMapArrayList(P.KEY_ITEMS).orEmpty()
        val current = map.getInt(P.KEY_CURRENT_INDEX)
        val mediaId = map.getString(P.KEY_QUEUE_MEDIA_ID).orEmpty()
        val currentEntryId = map.getString(P.KEY_CURRENT_ENTRY_ID)
        val rows = items.map {
            QueueRow(
                index = it.getInt(P.KEY_INDEX),
                title = it.getString(P.KEY_TITLE).orEmpty(),
                artist = it.getString(P.KEY_ARTIST).orEmpty(),
                art = null,
                queueEntryId = it.getString(P.KEY_QUEUE_ENTRY_ID),
                queueEntryIdUnique = it.getBoolean(P.KEY_QUEUE_ENTRY_ID_UNIQUE),
            )
        }
        _queue.value = Queue(rows, current, mediaId, currentEntryId)
        // Thumbnails after the text, in one go, so the list is readable at once
        // and recomposes once more rather than once per row.
        scope.launch {
            val art = items.map { item ->
                async { item.getAsset(P.KEY_ART)?.let { decode(it) } }
            }.awaitAll()
            if (queueSnapshotGeneration.get() != generation) return@launch
            _queue.update { q ->
                if (
                    q == null || q.mediaId != mediaId || q.currentEntryId != currentEntryId ||
                    queueSnapshotGeneration.get() != generation
                ) q else q.copy(rows = q.rows.mapIndexed { i, row -> row.copy(art = art.getOrNull(i)) })
            }
        }
    }

    private suspend fun decode(asset: Asset): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            dataClient.getFdForAsset(asset).await().inputStream.use { stream ->
                BitmapFactory.decodeStream(stream)?.also { it.prepareToDraw() }?.asImageBitmap()
            }
        }.getOrNull()
    }

    companion object {
        private const val TAG = "AudifyWear"
        private const val HOLD_MS = 2_500L
        private const val VOLUME_HOLD_MS = 1_500L
        private const val VOLUME_BATCH_MS = 90L
        private const val FIND_TIMEOUT_MS = 6_000L

        const val REPEAT_OFF = 0
        const val REPEAT_ONE = 1
        const val REPEAT_ALL = 2
    }
}
