package com.music.audify.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.data.model.Song
import com.music.audify.data.settings.AppSettings
import com.music.audify.ui.components.IosSlider
import com.music.audify.ui.components.IosSwitch
import com.music.audify.playback.sing.SingEngine
import com.music.audify.playback.sing.SingModelStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SingControlSheet(song: Song, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { SingModelStore.get(context) }
    val modelStates by store.states.collectAsStateWithLifecycle()
    val separationProgress by SingEngine.progress.collectAsStateWithLifecycle()
    val separationMessages by SingEngine.message.collectAsStateWithLifecycle()
    val enabled by AppSettings.karaokeMode.collectAsStateWithLifecycle()
    val strength by AppSettings.karaokeStrength.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val modelState = modelStates[SingModelStore.Model.SING_MODEL] ?: SingModelStore.State.Missing
    val trackProgress = separationProgress[song.videoId]
    val trackError = separationMessages[song.videoId]
    var showSupport by remember { mutableStateOf(false) }
    var supportPromptSeen by remember(context) { mutableStateOf(hasShownSingSupportPrompt(context)) }
    var pendingDownload by remember { mutableStateOf(false) }
    val startDownload: () -> Unit = {
        scope.launch {
            // Installing the model is setup, not consent to alter playback.
            // Sing remains off until the user explicitly enables its switch.
            store.download(SingModelStore.Model.SING_MODEL)
        }
    }
    val requestSing = { download: Boolean ->
        if (supportPromptSeen) {
            if (download) startDownload() else AppSettings.setKaraokeMode(true)
        } else {
            pendingDownload = download
            showSupport = true
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sing (Beta)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                if (modelState == SingModelStore.State.Ready) {
                    IosSwitch(checked = enabled, onCheckedChange = { checked ->
                        if (checked) requestSing(false) else AppSettings.setKaraokeMode(false)
                    })
                }
            }

            Text(
                "It is still in beta, not fully accurate.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (modelState) {
                SingModelStore.State.Missing -> {
                    Text("Download the optional 36 MB model to make Sing available.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { requestSing(true) }, modifier = Modifier.fillMaxWidth()) { Text("Download model") }
                }
                is SingModelStore.State.Downloading -> {
                    Text("Downloading and verifying AI model · ${(modelState.fraction * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(progress = { modelState.fraction }, modifier = Modifier.fillMaxWidth())
                }
                is SingModelStore.State.Failed -> {
                    Text("Model download failed: ${modelState.reason}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { requestSing(true) }, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                }
                SingModelStore.State.Ready -> {
                    Text("AI model ready on this device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            if (enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Track preparation", style = MaterialTheme.typography.titleSmall)
                    when {
                        song.isVideo -> Text("Switch to the audio version to use Sing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        trackError != null -> Text(
                            "Sing couldn't prepare this track: $trackError",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        trackProgress == null -> Text("Preparing the current track…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        trackProgress >= 1f -> Text("Vocals separated · ready", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        else -> {
                            Text("Separating vocals · ${(trackProgress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LinearProgressIndicator(progress = { trackProgress }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Lead vocal", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text("${((1f - strength) * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    IosSlider(
                        value = 1f - strength,
                        onValueChange = { AppSettings.setKaraokeStrength(1f - it) },
                        valueRange = 0f..1f,
                    )
                    Text("Set how much of the original lead vocal remains in the mix.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }

    if (showSupport) {
        SingSupportDialog(
            onStarOpened = {
                markSingSupportPromptShown(context)
                supportPromptSeen = true
                showSupport = false
                if (pendingDownload) {
                    scope.launch {
                        // Let the browser become the foreground app before the
                        // optional model download starts in the background.
                        delay(2_500L)
                        startDownload()
                    }
                } else {
                    AppSettings.setKaraokeMode(true)
                }
            },
        )
    }

}
