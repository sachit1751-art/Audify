package com.music.audify.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.music.audify.playback.sing.SingEngine
import com.music.audify.playback.sing.SingModelStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SingControlSheet(song: Song, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { SingModelStore.get(context) }
    val modelStates by store.states.collectAsStateWithLifecycle()
    val separationProgress by SingEngine.progress.collectAsStateWithLifecycle()
    val separationMessage by SingEngine.message.collectAsStateWithLifecycle()
    val enabled by AppSettings.karaokeMode.collectAsStateWithLifecycle()
    val strength by AppSettings.karaokeStrength.collectAsStateWithLifecycle()
    val pitch by AppSettings.singPitchSemitones.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val modelState = modelStates[SingModelStore.Model.SING_MODEL] ?: SingModelStore.State.Missing
    val trackProgress = separationProgress[song.videoId]
    var confirmDownload by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Sing", style = MaterialTheme.typography.headlineSmall)
                    Text("AI vocal separation", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (modelState == SingModelStore.State.Ready) {
                    Switch(checked = enabled, onCheckedChange = AppSettings::setKaraokeMode)
                }
            }

            when (modelState) {
                SingModelStore.State.Missing -> {
                    Text("Download the optional 36 MB on-device model once to enable full AI vocal separation.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { confirmDownload = true }, modifier = Modifier.fillMaxWidth()) { Text("Download AI model") }
                }
                is SingModelStore.State.Downloading -> {
                    Text("Downloading and verifying AI model · ${(modelState.fraction * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(progress = { modelState.fraction }, modifier = Modifier.fillMaxWidth())
                }
                is SingModelStore.State.Failed -> {
                    Text("Model download failed: ${modelState.reason}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { confirmDownload = true }, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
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
                        trackProgress == null && separationMessage != null -> Text(
                            "Sing couldn't prepare this track: $separationMessage",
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
                    Slider(
                        value = 1f - strength,
                        onValueChange = { AppSettings.setKaraokeStrength(1f - it) },
                        valueRange = 0f..1f,
                    )
                    Text("Set how much of the original lead vocal remains in the mix.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Key", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text(if (pitch == 0) "Original" else "%+d semitones".format(pitch), style = MaterialTheme.typography.labelLarge)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { AppSettings.setSingPitchSemitones(pitch - 1) }, enabled = pitch > -6) { Text("−") }
                        Spacer(Modifier.width(18.dp))
                        Text(if (pitch == 0) "0" else "%+d".format(pitch), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(18.dp))
                        TextButton(onClick = { AppSettings.setSingPitchSemitones(pitch + 1) }, enabled = pitch < 6) { Text("+") }
                    }
                    Text("Shifts playback pitch without changing its tempo. Range: −6 to +6 semitones.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }

    if (confirmDownload) {
        AlertDialog(
            onDismissRequest = { confirmDownload = false },
            title = { Text("Download AI vocal separation?") },
            text = { Text("Download and verify approximately 36 MB of model files? They stay on this device and are used to prepare tracks locally.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDownload = false
                    downloading = true
                    scope.launch {
                        val ready = store.download(SingModelStore.Model.SING_MODEL)
                        downloading = false
                        if (ready) AppSettings.setKaraokeMode(true)
                    }
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { confirmDownload = false }) { Text("Not now") } },
        )
    }
}
