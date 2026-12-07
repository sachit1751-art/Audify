package com.music.audify.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.music.audify.recognition.models.Music
import com.music.audify.recognition.repository.RecognitionHistoryEntry
import com.music.audify.recognition.repository.RecognitionHistoryStore
import com.music.audify.recognition.repository.ShazamIdentifyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

private enum class RecognitionUiState { Ready, Listening, Result, NoMatch, NetworkError, Permission }

@Composable
internal fun RecognizeScreen(
    contentPadding: PaddingValues = PaddingValues(),
    onRecognitionStarted: () -> Unit,
    onPlaySong: (String, String) -> Unit,
    onPrepareSong: (String, String) -> Unit,
    onOpenArtist: (String) -> Unit,
    backToReadyToken: Int,
    onResultVisibilityChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val historyStore = remember(context) { RecognitionHistoryStore(context) }
    var state by rememberSaveable { mutableStateOf(RecognitionUiState.Ready) }
    var result by remember { mutableStateOf<Music?>(null) }
    var seconds by remember { mutableIntStateOf(0) }
    var audioLevel by remember { mutableFloatStateOf(0f) }
    var attempt by remember { mutableIntStateOf(0) }
    var hasPermission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val activeRecorder = remember { AtomicReference<AudioRecord?>(null) }
    val activeCaptureCancelled = remember { AtomicReference<AtomicBoolean?>(null) }

    LaunchedEffect(state) {
        onResultVisibilityChanged(state == RecognitionUiState.Result)
    }
    LaunchedEffect(backToReadyToken) {
        if (backToReadyToken > 0 && state == RecognitionUiState.Result) {
            result = null
            state = RecognitionUiState.Ready
        }
    }
    DisposableEffect(Unit) {
        onDispose { onResultVisibilityChanged(false) }
    }

    fun identify() {
        // Pause Audify's own player before opening the microphone so its
        // output cannot be mistaken for music in the room.
        onRecognitionStarted()
        state = RecognitionUiState.Listening
        result = null
        seconds = 0
        audioLevel = 0f
        attempt++
        val thisAttempt = attempt
        val cancelled = AtomicBoolean(false)
        activeCaptureCancelled.set(cancelled)
        scope.launch {
            runCatching {
                coroutineScope {
                    val recognitionScope = this
                    val response = CompletableDeferred<Result<Music?>>()
                    val requests = mutableListOf<Job>()
                    val completedRequests = AtomicInteger(0)
                    val finalAttempt = AtomicReference<Result<Music?>?>(null)
                    val repository = ShazamIdentifyRepository()
                    val capture = launch(Dispatchers.IO) {
                        captureRecognitionAudio(
                            context = context,
                            cancelled = cancelled,
                            onRecorder = { activeRecorder.set(it) },
                            onSecond = { value -> scope.launch { seconds = value } },
                            onAudioLevel = { value -> scope.launch { audioLevel = value } },
                            onCheckpoint = { duration, audio ->
                                requests += recognitionScope.launch(Dispatchers.IO) {
                                    val attemptResult = runCatching { repository.identify(duration, audio) }
                                    if (duration == RECORD_SECONDS) finalAttempt.set(attemptResult)
                                    val allAttemptsFinished = completedRequests.incrementAndGet() == RECOGNITION_CHECKPOINTS.size
                                    if (attemptResult.getOrNull() != null) {
                                        response.complete(attemptResult)
                                    } else if (allAttemptsFinished) {
                                        response.complete(finalAttempt.get() ?: attemptResult)
                                    }
                                }
                            },
                        )
                    }
                    val identified = response.await()
                    cancelled.set(true)
                    runCatching { activeRecorder.getAndSet(null)?.stop() }
                    capture.cancelAndJoin()
                    requests.forEach { it.cancel() }
                    identified.getOrThrow()
                }
            }.onSuccess { music ->
                if (attempt == thisAttempt) {
                    if (music == null) state = RecognitionUiState.NoMatch
                    else {
                        result = music
                        historyStore.add(music)
                        onPrepareSong(music.title, music.artists)
                        state = RecognitionUiState.Result
                    }
                }
            }.onFailure {
                if (attempt == thisAttempt) state = if (it is SecurityException) RecognitionUiState.Permission else RecognitionUiState.NetworkError
            }
            if (attempt == thisAttempt) {
                activeRecorder.set(null)
                activeCaptureCancelled.set(null)
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (granted) identify() else state = RecognitionUiState.Permission
    }

    Column(Modifier.fillMaxSize().padding(contentPadding)) {
        AnimatedContent(
            targetState = state,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                if (targetState == RecognitionUiState.Result) {
                    (fadeIn(tween(360)) + slideInVertically(tween(420)) { it / 7 }) togetherWith
                        fadeOut(tween(180))
                } else {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(140))
                }
            },
            label = "recognition-state",
        ) { current ->
            when (current) {
                RecognitionUiState.Ready -> RecognitionReady(onRecognize = {
                    if (hasPermission || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) identify()
                    else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                })
                RecognitionUiState.Listening -> RecognitionListening(seconds, audioLevel, onCancel = {
                    attempt++
                    activeCaptureCancelled.getAndSet(null)?.set(true)
                    runCatching { activeRecorder.getAndSet(null)?.stop() }
                    state = RecognitionUiState.Ready
                })
                RecognitionUiState.Result -> result?.let { music ->
                    RecognitionResult(
                        music,
                        onPlay = { onPlaySong(music.title, music.artists) },
                        onArtistClick = { onOpenArtist(music.artists) },
                    )
                } ?: RecognitionReady(onRecognize = { state = RecognitionUiState.Ready })
                RecognitionUiState.Permission -> RecognitionMessage(
                    icon = { Icon(Icons.Rounded.MicOff, null, Modifier.size(34.dp)) },
                    title = "Microphone access needed",
                    message = "Audify only uses the microphone while you identify a song. Allow access to continue.",
                    action = "Allow microphone",
                    onAction = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    secondary = "Not now",
                    onSecondary = { state = RecognitionUiState.Ready },
                )
                RecognitionUiState.NoMatch -> RecognitionMessage(
                    icon = { Icon(Icons.Rounded.MusicOff, null, Modifier.size(34.dp)) },
                    title = "Couldn't identify this song",
                    message = "Try again with the music playing clearly nearby.",
                    action = "Try again",
                    onAction = { if (hasPermission) identify() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                )
                RecognitionUiState.NetworkError -> RecognitionMessage(
                    icon = { Icon(Icons.Rounded.WifiOff, null, Modifier.size(34.dp)) },
                    title = "Connection problem",
                    message = "Check your internet connection and try again.",
                    action = "Retry",
                    onAction = { if (hasPermission) identify() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                )
            }
        }
    }
}

@Composable
private fun RecognitionWaveform(isListening: Boolean, audioLevel: Float = 0f) {
    val level by animateFloatAsState(
        targetValue = ((audioLevel - 0.012f) / 0.22f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
        label = "recognition-input-level",
    )
    val tint = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.width(176.dp).height(56.dp)) {
        // A compact six-stroke sound signature: deliberately uneven widths,
        // a lopsided height profile, and tiny baseline offsets avoid the
        // stock equalizer look. Only microphone level animates the shape.
        val widths = floatArrayOf(3.5f, 4.5f, 5.5f, 5f, 4f, 3.5f).map { it.dp.toPx() }
        val profile = floatArrayOf(0.25f, 0.49f, 0.84f, 0.68f, 0.40f, 0.22f)
        val sensitivity = floatArrayOf(0.72f, 0.91f, 1.08f, 0.98f, 0.79f, 0.64f)
        val baseline = floatArrayOf(2f, -1f, 0f, 1.5f, -1.5f, 2.5f).map { it.dp.toPx() }
        val gap = 8.5f.dp.toPx()
        val totalWidth = widths.sum() + gap * (widths.size - 1)
        val startX = (size.width - totalWidth) / 2f
        val centerY = size.height / 2f
        val maxHalfHeight = size.height * 0.44f
        var left = startX
        widths.forEachIndexed { index, barWidth ->
            val inputResponse = (0.12f + level * sensitivity[index]).coerceIn(0.12f, 1.12f)
            val scale = if (isListening) inputResponse else 0.78f
            val halfHeight = maxHalfHeight * profile[index] * scale
            val barCenterY = centerY + baseline[index]
            val alpha = if (isListening) 0.84f + level * 0.16f else 0.70f
            drawRoundRect(
                color = tint.copy(alpha = alpha),
                topLeft = Offset(left, barCenterY - halfHeight),
                size = Size(barWidth, halfHeight * 2f),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
            left += barWidth + gap
        }
    }
}

@Composable
private fun RecognitionReady(onRecognize: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        RecognitionWaveform(isListening = false)
        Spacer(Modifier.height(38.dp))
        Text("What's that song?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Identify music playing around you.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(34.dp))
        Box(Modifier.size(80.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClick = onRecognize), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Mic, contentDescription = "Tap to recognize", modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.height(18.dp))
        Text("Tap to recognize", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        Text("Audio is only captured when you start recognition.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RecognitionListening(seconds: Int, audioLevel: Float, onCancel: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        RecognitionWaveform(isListening = true, audioLevel = audioLevel)
        Spacer(Modifier.height(34.dp))
        Text("Listening…", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text("Keep your device near the music.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Text("${seconds.coerceAtMost(RECORD_SECONDS).toString().padStart(2, '0')} / ${RECORD_SECONDS}s", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(26.dp))
        Box(Modifier.size(80.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClick = onCancel), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Mic, contentDescription = "Cancel listening", modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onCancel) { Text("Cancel") }
        Spacer(Modifier.height(18.dp))
        Text("Audio is only captured when you start recognition.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}@Composable
private fun RecognitionResult(music: Music, onPlay: () -> Unit, onArtistClick: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(10.dp))
        Text("Song identified", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(24.dp))
        AsyncImage(
            model = music.cover,
            contentDescription = "Play ${music.title}",
            modifier = Modifier.fillMaxWidth(0.72f).aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp)).clickable(onClick = onPlay),
        )
        Spacer(Modifier.height(22.dp))
        Text(music.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(
            music.artists,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onArtistClick),
            maxLines = 3,
            softWrap = true,
            overflow = TextOverflow.Ellipsis,
        )
        music.album?.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(28.dp))
        Button(onClick = onPlay, modifier = Modifier.fillMaxWidth().height(52.dp), shape = CircleShape) {
            Icon(Icons.Rounded.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text("Play in Audify")
        }
    }
}

@Composable
private fun RecognitionMessage(
    icon: @Composable () -> Unit,
    title: String,
    message: String,
    action: String,
    onAction: () -> Unit,
    secondary: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(112.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.height(28.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        Button(onClick = onAction, modifier = Modifier.fillMaxWidth().height(52.dp), shape = CircleShape) { Text(action) }
        if (secondary != null && onSecondary != null) TextButton(onClick = onSecondary) { Text(secondary) }
    }
}

@Composable
internal fun RecognitionHistoryScreen(
    contentPadding: PaddingValues = PaddingValues(),
    onPlaySong: (String, String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { RecognitionHistoryStore(context) }
    var entries by remember { mutableStateOf(store.all()) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(contentPadding)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recognition History", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (entries.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("Clear") }
        }
        if (entries.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.GraphicEq, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(20.dp))
                Text("No recognitions yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Songs you identify will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val grouped = entries.groupBy { historyDayLabel(it.timestamp) }
                grouped.forEach { (day, dayEntries) ->
                    item(key = "header-$day") { Text(day, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp)) }
                    items(dayEntries, key = { it.id }) { entry ->
                        RecognitionHistoryRow(
                            entry = entry,
                            onPlay = { onPlaySong(entry.music.title, entry.music.artists) },
                            onArtistClick = { onOpenArtist(entry.music.artists) },
                        )
                    }
                }
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear recognition history?") },
        text = { Text("This only clears songs identified by Recognize. Your playback history and playlists are not affected.") },
        confirmButton = { TextButton(onClick = { store.clear(); entries = emptyList(); confirmClear = false }) { Text("Clear history") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
    )
}

@Composable
private fun RecognitionHistoryRow(entry: RecognitionHistoryEntry, onPlay: () -> Unit, onArtistClick: () -> Unit) {
    val locale = LocalLocale.current.platformLocale
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(
            model = entry.music.cover,
            contentDescription = "Play ${entry.music.title}",
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(9.dp)).clickable(onClick = onPlay),
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.music.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                entry.music.artists,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onArtistClick),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(SimpleDateFormat("h:mm a", locale).format(Date(entry.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(Icons.Rounded.GraphicEq, null, Modifier.padding(top = 5.dp).size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun historyDayLabel(timestamp: Long): String {
    val today = Calendar.getInstance()
    val date = Calendar.getInstance().apply { timeInMillis = timestamp }
    return when {
        today.get(Calendar.YEAR) == date.get(Calendar.YEAR) && today.get(Calendar.DAY_OF_YEAR) == date.get(Calendar.DAY_OF_YEAR) -> "Today"
        today.apply { add(Calendar.DAY_OF_YEAR, -1) }.get(Calendar.YEAR) == date.get(Calendar.YEAR) && today.get(Calendar.DAY_OF_YEAR) == date.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
        else -> SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date(timestamp))
    }
}

// Audire's Shazam recognition flow caps a single fingerprint at 12 seconds.
// Longer captures can produce a valid JNI signature that Shazam does not match.
private const val RECORD_SECONDS = 12
// Start asking Shazam as soon as its minimum supported 2-second fingerprint
// is available. Keep collecting in the background and submit progressively
// longer fingerprints only while earlier requests have not found a match.
private val RECOGNITION_CHECKPOINTS = intArrayOf(2, 3, 5, 8, RECORD_SECONDS)
private const val SAMPLE_RATE = 16_000

@SuppressLint("MissingPermission") // Permission is checked immediately before constructing AudioRecord.
private suspend fun captureRecognitionAudio(
    context: Context,
    cancelled: AtomicBoolean,
    onRecorder: (AudioRecord?) -> Unit,
    onSecond: (Int) -> Unit,
    onAudioLevel: (Float) -> Unit,
    onCheckpoint: suspend (durationSeconds: Int, audio: ByteArray) -> Unit,
) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
        throw SecurityException("Microphone permission is required to identify a song.")
    }
    val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    check(minBuffer > 0) { "Microphone recording is unavailable on this device." }
    val recorder = AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuffer * 8, SAMPLE_RATE * 2))
    check(recorder.state == AudioRecord.STATE_INITIALIZED) { "Could not initialize the microphone." }
    val bytesPerSecond = SAMPLE_RATE * 2
    val output = ByteArray(bytesPerSecond * RECORD_SECONDS)
    val chunk = ByteArray(4096)
    var offset = 0
    var reportedSecond = 0
    var checkpointIndex = 0
    try {
        onRecorder(recorder)
        if (cancelled.get()) throw CancellationException("Recognition cancelled")
        recorder.startRecording()
        while (offset < output.size && !cancelled.get()) {
            val read = recorder.read(chunk, 0, minOf(chunk.size, output.size - offset))
            if (cancelled.get()) throw CancellationException("Recognition cancelled")
            check(read > 0) { "Microphone capture was interrupted." }
            chunk.copyInto(output, offset, 0, read)
            var energy = 0.0
            var sampleCount = 0
            var sampleIndex = 0
            while (sampleIndex + 1 < read) {
                val sample = ((chunk[sampleIndex + 1].toInt() shl 8) or (chunk[sampleIndex].toInt() and 0xff)).toShort().toInt()
                energy += sample.toDouble() * sample.toDouble()
                sampleCount++
                sampleIndex += 2
            }
            val rms = if (sampleCount == 0) 0.0 else kotlin.math.sqrt(energy / sampleCount)
            onAudioLevel((rms / 12_000.0).toFloat().coerceIn(0f, 1f))
            offset += read
            val currentSecond = (offset / (SAMPLE_RATE * 2)).coerceAtMost(RECORD_SECONDS)
            if (currentSecond > reportedSecond) { reportedSecond = currentSecond; onSecond(currentSecond) }
            while (checkpointIndex < RECOGNITION_CHECKPOINTS.size &&
                currentSecond >= RECOGNITION_CHECKPOINTS[checkpointIndex]
            ) {
                val duration = RECOGNITION_CHECKPOINTS[checkpointIndex++]
                onCheckpoint(duration, output.copyOf(duration * bytesPerSecond))
            }
        }
        if (cancelled.get()) throw CancellationException("Recognition cancelled")
    } finally {
        runCatching { recorder.stop() }
        onRecorder(null)
        recorder.release()
    }
}
