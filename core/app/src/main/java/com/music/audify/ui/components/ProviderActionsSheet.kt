package com.music.audify.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.painterResource
import com.music.audify.sharedui.resources.Res
import com.music.audify.sharedui.resources.jiosaavn_logo
import com.music.audify.sharedui.resources.youtube_music_logo
import com.music.audify.sharedui.resources.monochrome_logo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import androidx.compose.ui.graphics.vector.ImageVector
import com.music.audify.data.model.Song
import com.music.audify.data.sources.MusicSource
import com.music.audify.data.sources.SourceConfig
import com.music.audify.data.sources.SourceKind
import com.music.audify.data.sources.SourceRegistry
import com.music.audify.data.sources.SourceResolver
import com.music.audify.data.sources.TrackMatcher
import com.music.audify.playback.swapToVersion
import com.music.audify.playback.toMediaItem
import com.music.audify.ui.icons.SfIcons
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class ProviderSheetMode { CHANGE, SEARCH }

private data class ProviderEntry(val config: SourceConfig, val source: MusicSource)

/** Provider controls are deliberately modal bottom sheets, separate from the compact player menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProviderActionsSheet(
    song: Song,
    controller: MediaController?,
    mode: ProviderSheetMode,
    onDismiss: () -> Unit,
) {
    val sourceConfigs by SourceRegistry.configs.collectAsStateWithLifecycle()
    // Manual provider actions show every configured source, including disabled ones.
    val providers = remember(sourceConfigs) {
        sourceConfigs.mapNotNull { config ->
            SourceRegistry.instance(config.id)?.let { ProviderEntry(config, it) }
        }
    }
    val currentSourceId = if (song.localUri != null) null else {
        SourceRegistry.parseTrackKey(song.videoId)?.first
            ?: SourceRegistry.configs.value.firstOrNull { it.kind.name == "YOUTUBE" }?.id
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var selectedSourceId by remember(providers, currentSourceId) {
        mutableStateOf(providers.firstOrNull { it.config.id != currentSourceId }?.config?.id ?: providers.firstOrNull()?.config?.id)
    }
    var query by remember(song.videoId) { mutableStateOf("${song.title} ${song.artist}".trim()) }
    var submittedQuery by remember(song.videoId) { mutableStateOf("${song.title} ${song.artist}".trim()) }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val selectedSource = providers.firstOrNull { it.config.id == selectedSourceId }?.source

    fun startChange(source: MusicSource) {
        if (busy || controller == null) return
        val requestedMediaId = song.videoId
        selectedSourceId = source.configId
        busy = true
        status = "Looking for the same recording on ${source.displayName}…"
        scope.launch {
            val (match, failure) = withContext(Dispatchers.IO) {
                val target = TrackMatcher.targetOf(song)
                val candidates = linkedMapOf<String, Song>()
                var lastFailure: String? = null
                for (q in TrackMatcher.queries(target)) {
                    val answer = runCatching {
                        source.search(q, limit = 20, request = SourceResolver.requestForNow())
                    }
                    answer.onFailure { lastFailure = it.message?.takeIf(String::isNotBlank) }
                    answer.getOrNull().orEmpty().forEach { candidates.putIfAbsent(it.videoId, it) }
                }
                TrackMatcher.best(candidates.values.toList(), target) to lastFailure
            }
            if (controller.currentMediaItem?.mediaId != requestedMediaId) {
                status = "The playing track changed while the provider was being searched. No switch was made."
                busy = false
            } else if (match == null) {
                status = if (failure != null) {
                    "${source.displayName} couldn't complete the search: $failure"
                } else {
                    "No confident match for this recording on ${source.displayName}. Your current track was left untouched."
                }
                busy = false
            } else {
                controller.swapToVersion(match, forceSource = true)
                status = "Switch requested: ${source.displayName}."
                busy = false
            }
        }
    }

    LaunchedEffect(query) {
        delay(320)
        submittedQuery = query.trim()
    }

    LaunchedEffect(mode, selectedSourceId, submittedQuery) {
        if (mode != ProviderSheetMode.SEARCH) return@LaunchedEffect
        val source = selectedSource
        val text = submittedQuery.trim()
        if (source == null || text.isBlank()) {
            results = emptyList()
            status = null
            busy = false
            return@LaunchedEffect
        }
        busy = true
        results = emptyList()
        status = null
        val answer = withContext(Dispatchers.IO) {
            runCatching { source.search(text, limit = 25, request = SourceResolver.requestForNow()) }
        }
        results = answer.getOrDefault(emptyList())
        status = when {
            answer.isFailure -> "${source.displayName} search failed: ${answer.exceptionOrNull()?.message ?: "Please try again."}"
            results.isEmpty() -> "No results from ${source.displayName}. Try a shorter title or artist name."
            else -> null
        }
        busy = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (mode == ProviderSheetMode.CHANGE) "Change provider" else "Search on provider",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "${song.title} · ${song.artist}",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (mode == ProviderSheetMode.CHANGE)
                    "Choose any configured source. Disabled providers are used for this switch only; playback position is preserved."
                else "Choose a source, search its catalogue, then select the exact track to switch playback to it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (providers.isEmpty()) {
                Text("No providers are configured in Sources.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (mode == ProviderSheetMode.CHANGE) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(280.dp)) {
                    items(providers, key = { it.config.id }) { entry ->
                        val source = entry.source
                        val current = entry.config.id == currentSourceId
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                .clickable(enabled = !busy && !current) { startChange(source) }
                                .padding(vertical = 12.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProviderKindIcon(entry.config.kind, Modifier.size(28.dp))
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.config.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    when {
                                        current -> "Current source"
                                        !entry.config.enabled -> "Disabled · one-time use only"
                                        else -> "Find the same recording here"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (busy && selectedSourceId == source.configId) CircularProgressIndicator()
                        }
                    }
                }
            } else {
                // Keep provider selection and the query field outside the
                // results scroller. The old shared LazyColumn item caused
                // both controls to compete for vertical space while the
                // keyboard and result list were changing size.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    providers.forEach { entry ->
                        val selected = selectedSourceId == entry.config.id
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .clickable(enabled = !busy) {
                                    selectedSourceId = entry.config.id
                                    results = emptyList()
                                    status = null
                                },
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProviderKindIcon(entry.config.kind, Modifier.size(20.dp))
                                Spacer(Modifier.size(7.dp))
                                Text(
                                    entry.config.displayName,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.size(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("Search this provider", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submittedQuery = query.trim() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = ""; submittedQuery = ""; results = emptyList(); status = null }) {
                            Icon(SfIcons.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(250.dp),
                ) {
                    items(results, key = { it.videoId }) { result ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                .clickable(enabled = !busy && controller != null) {
                                if (controller?.currentMediaItem?.mediaId != song.videoId) {
                                    status = "The playing track changed. Reopen provider search for the new track."
                                } else {
                                    val selected = providers.firstOrNull { it.config.id == selectedSourceId }
                                    val exactResult = if (
                                        selected != null && selected.config.kind != SourceKind.YOUTUBE &&
                                        SourceRegistry.parseTrackKey(result.videoId) == null
                                    ) {
                                        result.copy(videoId = SourceRegistry.trackKey(selected.config.id, result.videoId))
                                    } else result
                                    val index = controller.currentMediaItemIndex
                                    if (index !in 0 until controller.mediaItemCount) {
                                        status = "The player queue is no longer available."
                                    } else {
                                        // This is an explicit catalogue pick, not an automatic
                                        // quality upgrade. Replace the current queue entry with
                                        // the exact provider URI and start it at zero; the service's
                                        // background substitution path must not reinterpret it.
                                        controller.replaceMediaItem(index, exactResult.toMediaItem(forceSource = true))
                                        controller.seekTo(index, 0L)
                                        controller.prepare()
                                        controller.play()
                                        onDismiss()
                                    }
                                }
                            }.padding(vertical = 10.dp, horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = result.thumbnailUrl,
                                contentDescription = null,
                                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)),
                            )
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(result.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(result.artist.takeIf { it.isNotBlank() }, result.durationText?.takeIf { it.isNotBlank() }).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator()
                Text("Searching provider…", style = MaterialTheme.typography.bodySmall)
            }
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ProviderKindIcon(kind: SourceKind, modifier: Modifier = Modifier) {
    val logo = when (kind) {
        SourceKind.YOUTUBE -> Res.drawable.youtube_music_logo
        SourceKind.JIOSAAVN -> Res.drawable.jiosaavn_logo
        SourceKind.MONOCHROME -> Res.drawable.monochrome_logo
        else -> null
    }
    if (logo != null) {
        Image(
            painter = painterResource(logo),
            contentDescription = kind.label,
            modifier = modifier.clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        val icon: ImageVector = SfIcons.Extension
        Icon(icon, contentDescription = kind.label, modifier = modifier, tint = MaterialTheme.colorScheme.onSurface)
    }
}
