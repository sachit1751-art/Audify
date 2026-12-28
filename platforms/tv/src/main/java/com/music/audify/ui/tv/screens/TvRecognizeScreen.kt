// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.ui.tv.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioRecord
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import coil3.compose.AsyncImage
import com.music.audify.recognition.models.Music
import com.music.audify.recognition.repository.RecognitionHistoryEntry
import com.music.audify.recognition.repository.RecognitionHistoryStore
import com.music.audify.recognition.repository.ShazamIdentifyRepository
import com.music.audify.ui.screens.RECORD_SECONDS
import com.music.audify.ui.screens.RECOGNITION_CHECKPOINTS
import com.music.audify.ui.screens.captureRecognitionAudio
import com.music.audify.ui.tv.components.TvButton
import com.music.audify.ui.tv.theme.LocalTvReduceMotion
import com.music.audify.ui.tv.theme.TvGlass
import com.music.audify.ui.tv.theme.TvType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

private enum class TvRecognitionState { Ready, Listening, Result, NoMatch, Error, Permission }

@Composable
fun TvRecognizeScreen(mediaController: MediaController?) {
    val reduceMotion = LocalTvReduceMotion.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val historyStore = remember(context) { RecognitionHistoryStore(context) }
    var state by rememberSaveable { mutableStateOf(TvRecognitionState.Ready) }
    var result by remember { mutableStateOf<Music?>(null) }
    var history by remember { mutableStateOf(historyStore.all()) }
    var seconds by remember { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    var hasPermission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val activeRecorder = remember { AtomicReference<AudioRecord?>(null) }
    val activeCancelled = remember { AtomicReference<AtomicBoolean?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            attempt++
            activeCancelled.getAndSet(null)?.set(true)
            runCatching { activeRecorder.getAndSet(null)?.stop() }
        }
    }

    fun identify() {
        mediaController?.pause()
        state = TvRecognitionState.Listening
        result = null
        seconds = 0
        attempt++
        val thisAttempt = attempt
        val cancelled = AtomicBoolean(false)
        activeCancelled.set(cancelled)
        scope.launch {
            runCatching {
                coroutineScope {
                    val recognitionScope = this
                    val response = CompletableDeferred<Result<Music?>>()
                    val requests = mutableListOf<Job>()
                    val completed = AtomicInteger(0)
                    val finalAttempt = AtomicReference<Result<Music?>?>(null)
                    val repository = ShazamIdentifyRepository()
                    val capture = launch(Dispatchers.IO) {
                        captureRecognitionAudio(
                            context = context,
                            cancelled = cancelled,
                            onRecorder = { activeRecorder.set(it) },
                            onSecond = { value -> scope.launch { seconds = value } },
                            onCheckpoint = { duration, audio ->
                                requests += recognitionScope.launch(Dispatchers.IO) {
                                    val identified = runCatching { repository.identify(duration, audio) }
                                    if (duration == RECORD_SECONDS) finalAttempt.set(identified)
                                    val finished = completed.incrementAndGet() == RECOGNITION_CHECKPOINTS.size
                                    if (identified.getOrNull() != null) response.complete(identified)
                                    else if (finished) response.complete(finalAttempt.get() ?: identified)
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
                    if (music == null) state = TvRecognitionState.NoMatch
                    else {
                        result = music
                        history = historyStore.add(music)
                        state = TvRecognitionState.Result
                    }
                }
            }.onFailure {
                if (attempt == thisAttempt) state = if (it is SecurityException) TvRecognitionState.Permission else TvRecognitionState.Error
            }
            if (attempt == thisAttempt) {
                activeRecorder.set(null)
                activeCancelled.set(null)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (granted) identify() else state = TvRecognitionState.Permission
    }
    fun startRecognition() {
        if (hasPermission || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) identify()
        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    fun cancelRecognition() {
        attempt++
        activeCancelled.getAndSet(null)?.set(true)
        runCatching { activeRecorder.getAndSet(null)?.stop() }
        state = TvRecognitionState.Ready
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(start = 52.dp, end = 52.dp, top = 94.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { Text("Song recognition", style = TvType.Title, color = TvGlass.TextPrimary, fontWeight = FontWeight.SemiBold); Text("Identify music playing around your TV", style = TvType.Body, color = TvGlass.TextSecondary) }
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(54.dp)) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                AnimatedContent(
                    targetState = state,
                    transitionSpec = {
                        if (reduceMotion) fadeIn(tween(0)).togetherWith(fadeOut(tween(0)))
                        else fadeIn(tween(180)).togetherWith(fadeOut(tween(120)))
                    },
                    label = "tv-recognition-state",
                ) { current ->
                    when (current) {
                        TvRecognitionState.Ready -> RecognitionOrb(listening = false, onClick = ::startRecognition)
                        TvRecognitionState.Listening -> RecognitionOrb(listening = true, onClick = ::cancelRecognition)
                        TvRecognitionState.Result -> result?.let { music ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = TvGlass.TextPrimary, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.height(12.dp))
                                AsyncImage(model = music.cover, contentDescription = null, modifier = Modifier.size(174.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)))
                                Spacer(Modifier.height(16.dp))
                                Text(music.title, style = TvType.Title, color = TvGlass.TextPrimary, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                                Text(music.artists, style = TvType.Body, color = TvGlass.TextSecondary, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(16.dp))
                                TvButton(text = "Identify another", icon = Icons.Rounded.Mic, isPrimary = true, onClick = ::startRecognition)
                            }
                        }
                        TvRecognitionState.NoMatch -> RecognitionMessage(Icons.Rounded.MusicOff, "No match found", "Try again with music playing clearly nearby.", "Try again", ::startRecognition)
                        TvRecognitionState.Error -> RecognitionMessage(Icons.Rounded.WifiOff, "Couldn't reach Shazam", "Check the TV's internet connection and retry.", "Retry", ::startRecognition)
                        TvRecognitionState.Permission -> RecognitionMessage(Icons.Rounded.MicOff, "Microphone access needed", "Allow microphone access in Android settings, then try again.", "Try again", ::startRecognition)
                    }
                }
                if (state == TvRecognitionState.Listening) {
                    Spacer(Modifier.height(10.dp))
                    Text("${seconds.coerceAtMost(RECORD_SECONDS)} / ${RECORD_SECONDS}s · Select to cancel", style = TvType.Caption, color = TvGlass.TextSecondary)
                } else if (state == TvRecognitionState.Ready) {
                    Spacer(Modifier.height(12.dp))
                    Text("Audio is captured only after you start recognition.", style = TvType.Caption, color = TvGlass.TextSecondary, textAlign = TextAlign.Center)
                }
            }
            Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { Text("Recent recognitions", style = TvType.Title, color = TvGlass.TextPrimary, fontWeight = FontWeight.SemiBold); Text("Saved on this TV", style = TvType.Caption, color = TvGlass.TextSecondary) }
                if (history.isEmpty()) {
                    Text("Songs you identify will appear here.", style = TvType.Body, color = TvGlass.TextSecondary)
                } else {
                    history.take(5).forEach { entry -> RecognitionHistoryRow(entry) }
                }
            }
        }
    }
}

@Composable
private fun RecognitionOrb(listening: Boolean, onClick: () -> Unit) {
    val reduceMotion = LocalTvReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (listening && !reduceMotion) 1.08f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else 240),
        label = "tv-mic-scale",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(150.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(CircleShape).background(TvGlass.FillStrong),
            contentAlignment = Alignment.Center,
        ) {
            TvButton(text = if (listening) "Cancel" else "Identify", icon = Icons.Rounded.Mic, isPrimary = true, onClick = onClick)
        }
        Spacer(Modifier.height(20.dp))
        Text(if (listening) "Listening…" else "What's that song?", style = TvType.Headline, color = TvGlass.TextPrimary, fontWeight = FontWeight.SemiBold)
        Text(if (listening) "Keep the TV near the music source." else "Press Select to identify music around you.", style = TvType.Body, color = TvGlass.TextSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RecognitionMessage(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String, action: String, onAction: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = TvGlass.TextSecondary, modifier = Modifier.size(42.dp))
        Text(title, style = TvType.Title, color = TvGlass.TextPrimary, fontWeight = FontWeight.SemiBold)
        Text(message, style = TvType.Body, color = TvGlass.TextSecondary, textAlign = TextAlign.Center)
        TvButton(text = action, isPrimary = true, onClick = onAction)
    }
}

@Composable
private fun RecognitionHistoryRow(entry: RecognitionHistoryEntry) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AsyncImage(model = entry.music.cover, contentDescription = null, modifier = Modifier.size(54.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.music.title, style = TvType.Body, color = TvGlass.TextPrimary, maxLines = 1)
            Text(entry.music.artists, style = TvType.Caption, color = TvGlass.TextSecondary, maxLines = 1)
            Text(SimpleDateFormat("MMM d · h:mm a", LocalLocale.current.platformLocale).format(Date(entry.timestamp)), style = TvType.Caption, color = TvGlass.TextTertiary)
        }
    }
}
