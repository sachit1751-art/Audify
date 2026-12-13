// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.data.model.ShelfItem
import com.music.audify.data.model.Song
import com.music.audify.data.playlist.SmartPlaylistDefinition
import com.music.audify.data.playlist.AiPlaylistSettings
import com.music.audify.data.playlist.SmartPlaylistEngine
import com.music.audify.data.playlist.SmartPlaylistPreset
import com.music.audify.data.playlist.SmartPlaylistRepository
import com.music.audify.data.playlist.SmartPlaylistSort
import com.music.audify.data.playlist.SmartPlaylistStore
import com.music.audify.data.playlist.label
import com.music.audify.data.playlist.matchesPreset
import com.music.audify.data.playlist.ruleLabels
import com.music.audify.data.playlist.rulesSummary
import com.music.audify.data.settings.AppSettings
import com.music.audify.data.stats.LocalLibraryStore
import com.music.audify.ui.components.AudifyAlertDialog as AlertDialog
import com.music.audify.ui.components.PillTextField
import com.music.audify.ui.components.settingsRowsSkeleton
import com.music.audify.ui.icons.SfIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.UUID

/** Stable browse identity shared by the Library shelf and Smart Playlist detail route. */
const val SMART_PLAYLIST_BROWSE_PREFIX = "audify-smart:"

/** Current generated entries projected into the ordinary Library Playlists shelf. */
@Composable
fun rememberSmartPlaylistShelfItems(): List<ShelfItem> {
    val context = LocalContext.current
    val definitions by SmartPlaylistStore.definitions.collectAsStateWithLifecycle()
    val history by LocalLibraryStore.history.collectAsStateWithLifecycle()
    val favorites by LocalLibraryStore.favorites.collectAsStateWithLifecycle()
    val listeningRevision by com.music.audify.data.stats.ListeningStats.smartPlaylistRevision.collectAsStateWithLifecycle()
    val aiSettingsRevision by AiPlaylistSettings.revision.collectAsStateWithLifecycle()
    var candidates by remember { mutableStateOf<List<Song>>(emptyList()) }
    var results by remember { mutableStateOf<Map<String, List<Song>>>(emptyMap()) }

    LaunchedEffect(context, history, favorites) {
        candidates = withContext(Dispatchers.IO) { SmartPlaylistRepository.loadCandidates(context) }
    }
    LaunchedEffect(definitions, candidates, listeningRevision, aiSettingsRevision) {
        results = withContext(Dispatchers.IO) {
            val evaluated = SmartPlaylistRepository.evaluateAll(candidates)
            com.music.audify.data.spotify.LocalPlaylistStore.syncSmartPlaylists(
                definitions.map { definition ->
                    com.music.audify.data.spotify.LocalPlaylist(
                        id = "smart_${definition.id}",
                        title = definition.title,
                        songs = evaluated[definition.id].orEmpty(),
                    )
                },
            )
            if (AppSettings.syncSmartPlaylistsToYouTubeMusic.value) AppSettings.enqueueSmartPlaylistSync()
            evaluated
        }
    }
    return remember(definitions, results) {
        definitions.map { definition ->
            val songs = results[definition.id].orEmpty()
            ShelfItem(
                title = definition.title,
                subtitle = "${songs.size} tracks \u00B7 Smart Playlist${if (definition.paused) " \u00B7 Paused" else ""}",
                thumbnailUrl = songs.firstOrNull()?.thumbnailUrl,
                videoId = null,
                browseId = SMART_PLAYLIST_BROWSE_PREFIX + definition.id,
            )
        }
    }
}

/**
 * The Smart Playlist manager: every saved rule set, with edit, pause and
 * delete on each row. Rows reuse the Settings group and row, so the page
 * follows the same theme colours and spacing as the rest of the app.
 */
@Composable
fun SmartPlaylistsScreen(
    contentPadding: PaddingValues,
    onOpenPlaylist: (String) -> Unit = {},
    initialPlaylistId: String? = null,
    initialShowEditor: Boolean = false,
) {
    val context = LocalContext.current
    val definitions by SmartPlaylistStore.definitions.collectAsStateWithLifecycle()
    val history by LocalLibraryStore.history.collectAsStateWithLifecycle()
    val favorites by LocalLibraryStore.favorites.collectAsStateWithLifecycle()
    val listeningRevision by com.music.audify.data.stats.ListeningStats.smartPlaylistRevision.collectAsStateWithLifecycle()
    val aiEnabled by AiPlaylistSettings.enabled.collectAsStateWithLifecycle()
    val aiSettingsRevision by AiPlaylistSettings.revision.collectAsStateWithLifecycle()
    var aiApiKey by rememberSaveable { mutableStateOf(AiPlaylistSettings.apiKey.value) }
    var aiModel by rememberSaveable { mutableStateOf(AiPlaylistSettings.model.value) }
    var loadingLibrary by remember { mutableStateOf(true) }
    var candidates by remember { mutableStateOf<List<Song>>(emptyList()) }
    var results by remember { mutableStateOf<Map<String, List<Song>>>(emptyMap()) }
    var refreshVersion by rememberSaveable { mutableIntStateOf(0) }
    var showEditor by rememberSaveable { mutableStateOf(initialShowEditor) }
    var editing by remember { mutableStateOf<SmartPlaylistDefinition?>(null) }
    var deleting by remember { mutableStateOf<SmartPlaylistDefinition?>(null) }

    LaunchedEffect(context, refreshVersion, history, favorites) {
        loadingLibrary = true
        candidates = withContext(Dispatchers.IO) { SmartPlaylistRepository.loadCandidates(context) }
        loadingLibrary = false
    }
    LaunchedEffect(definitions, candidates, refreshVersion, loadingLibrary, listeningRevision, aiSettingsRevision) {
        if (loadingLibrary) return@LaunchedEffect
        val evaluated = withContext(Dispatchers.IO) {
            val currentResults = SmartPlaylistRepository.evaluateAll(candidates)
            com.music.audify.data.spotify.LocalPlaylistStore.syncSmartPlaylists(
                definitions.map { definition ->
                    com.music.audify.data.spotify.LocalPlaylist(
                        id = "smart_${definition.id}",
                        title = definition.title,
                        songs = currentResults[definition.id].orEmpty(),
                    )
                },
            )
            if (AppSettings.syncSmartPlaylistsToYouTubeMusic.value) AppSettings.enqueueSmartPlaylistSync()
            currentResults
        }
        results = evaluated
    }
    LaunchedEffect(initialPlaylistId) {
        initialPlaylistId?.let(onOpenPlaylist)
    }
    LaunchedEffect(aiSettingsRevision) {
        aiApiKey = AiPlaylistSettings.apiKey.value
        aiModel = AiPlaylistSettings.model.value
    }

    val openEditor: (SmartPlaylistDefinition?) -> Unit = { target ->
        editing = target
        showEditor = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
    ) {
        item(key = "title") {
            SettingsPageTitle("Smart Playlists")
        }
        item(key = "intro") {
            Text(
                "Your music, organised automatically. Rules stay on this device and update as your library changes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
            )
        }
        item(key = "ai-hub") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("AI Hub", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Use an AI music curator to discover tracks beyond your existing library. Audify still builds a local taste mix when AI is off.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AI playlist recommendations", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (aiEnabled && AiPlaylistSettings.apiKey.value.isNotBlank()) "Enabled · OpenRouter"
                            else "Optional · requires your own OpenRouter API key",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = aiEnabled,
                        onCheckedChange = { enabled -> AiPlaylistSettings.save(enabled, aiApiKey, aiModel) },
                    )
                }
                PillTextField(
                    value = aiApiKey,
                    onValueChange = { aiApiKey = it.take(512) },
                    placeholder = "OpenRouter API key",
                    isPassword = true,
                )
                PillTextField(
                    value = aiModel,
                    onValueChange = { aiModel = it.take(120) },
                    placeholder = "Model (e.g. openai/gpt-4o-mini)",
                )
                Text(
                    "Your key is stored encrypted on this device. When enabled, your listening signals are sent to OpenRouter to generate recommendations.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            AiPlaylistSettings.save(aiEnabled, aiApiKey, aiModel)
                            refreshVersion++
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Save AI settings") }
                    TextButton(
                        onClick = {
                            AiPlaylistSettings.invalidateCache()
                            refreshVersion++
                        },
                        enabled = aiEnabled && aiApiKey.isNotBlank() && !loadingLibrary,
                    ) { Text("Refresh AI picks") }
                }
            }
        }
        item(key = "actions") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { openEditor(null) },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Create smart playlist") }
                TextButton(onClick = { refreshVersion++ }, enabled = !loadingLibrary) {
                    Text(if (loadingLibrary) "Loading…" else "Refresh")
                }
            }
        }
        item(key = "counts") {
            Text(
                "${definitions.size} playlists  \u00B7  ${candidates.size} tracks in library",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 2.dp),
            )
        }
        if (loadingLibrary && definitions.isEmpty()) {
            settingsRowsSkeleton(rows = 3, keyPrefix = "skeleton:smart-playlist")
        } else if (definitions.isEmpty()) {
            item(key = "empty") {
                SettingsGroup(
                    header = "Your playlists",
                    footer = if (loadingLibrary) {
                        "Reading your library and listening history…"
                    } else if (candidates.isEmpty()) {
                        "No tracks found yet. Play music, like tracks or download music, then refresh."
                    } else {
                        "A smart playlist is a rule, not a copy. It stays current as your library grows."
                    },
                ) {
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = "No smart playlists yet",
                        subtitle = "Start from liked tracks, recent listening or music you want to rediscover.",
                        onClick = { openEditor(null) },
                    )
                }
            }
        } else {
            item(key = "list") {
                SettingsGroup(
                    header = "Your playlists",
                    footer = "Tap a playlist to play it. Use the menu to edit, pause or delete it.",
                ) {
                    definitions.forEachIndexed { index, definition ->
                        if (index > 0) RowDivider()
                        val songs = results[definition.id].orEmpty()
                        SmartPlaylistRow(
                            definition = definition,
                            trackCount = songs.size,
                            onClick = { onOpenPlaylist(definition.id) },
                            onEdit = { openEditor(definition) },
                            onTogglePaused = { SmartPlaylistStore.setPaused(definition.id, !definition.paused) },
                            onDelete = { deleting = definition },
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        SmartPlaylistEditorSheet(
            initial = editing,
            candidates = candidates,
            onDismiss = { showEditor = false },
            onSave = { definition ->
                SmartPlaylistStore.save(definition)
                showEditor = false
            },
        )
    }

    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete Smart Playlist?") },
            text = {
                Text(
                    "Delete ${target.title}? This removes only its smart-playlist rules and saved additions. Your songs and ordinary playlists are not changed.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        SmartPlaylistStore.delete(target.id)
                        deleting = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancel") }
            },
        )
    }
}

/** One saved rule set: cover, name, rules, and the edit / pause / delete menu. */
@Composable
private fun SmartPlaylistRow(
    definition: SmartPlaylistDefinition,
    trackCount: Int,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onTogglePaused: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember(definition.id) { mutableStateOf(false) }
    Box {
        SettingsRow(
            icon = if (definition.paused) SfIcons.MusicOff else SfIcons.AutoAwesome,
            iconTint = if (definition.paused) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            },
            title = definition.title,
            subtitle = if (definition.paused) {
                "$trackCount tracks \u00B7 Paused \u00B7 ${definition.rulesSummary()}"
            } else {
                "$trackCount tracks \u00B7 ${definition.rulesSummary()}"
            },
            badge = if (definition.paused) "Paused" else null,
            onClick = onClick,
            trailing = {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        SfIcons.Miscellaneous,
                        contentDescription = "Options for ${definition.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Edit rules") },
                onClick = { menuOpen = false; onEdit() },
            )
            DropdownMenuItem(
                text = { Text(if (definition.paused) "Resume" else "Pause") },
                onClick = { menuOpen = false; onTogglePaused() },
            )
            DropdownMenuItem(
                text = { Text("Delete") },
                onClick = { menuOpen = false; onDelete() },
            )
        }
    }
}

/**
 * The editor. It reuses the app's settings rows and pill text fields, so the
 * sheet wears the same colours as the rest of the app in every theme, and it
 * counts the matching tracks while the user changes the rules.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun SmartPlaylistEditorSheet(
    initial: SmartPlaylistDefinition?,
    candidates: List<Song>,
    onDismiss: () -> Unit,
    onSave: (SmartPlaylistDefinition) -> Unit,
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var likedOnly by remember(initial?.id) { mutableStateOf(initial?.likedOnly ?: false) }
    var excludeRecent by remember(initial?.id) { mutableStateOf(initial?.excludeRecentHistory ?: false) }
    var addedDays by remember(initial?.id) { mutableStateOf(initial?.addedWithinDays?.toString().orEmpty()) }
    var playedDays by remember(initial?.id) { mutableStateOf(initial?.playedWithinDays?.toString().orEmpty()) }
    var notPlayedDays by remember(initial?.id) { mutableStateOf(initial?.notPlayedWithinDays?.toString().orEmpty()) }
    var minimumPlays by remember(initial?.id) { mutableStateOf(initial?.minimumPlays?.toString().orEmpty()) }
    var maxTracks by remember(initial?.id) { mutableIntStateOf(initial?.maxTracks ?: 100) }
    var sortBy by remember(initial?.id) { mutableStateOf(initial?.sortBy ?: SmartPlaylistSort.MOST_PLAYED) }
    var sortMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var previewCount by remember(initial?.id) { mutableStateOf<Int?>(null) }
    var previewing by remember { mutableStateOf(true) }

    fun draft(definitionTitle: String = title.ifBlank { "Untitled" }): SmartPlaylistDefinition =
        SmartPlaylistDefinition(
            id = initial?.id ?: UUID.randomUUID().toString(),
            title = definitionTitle.trim(),
            artists = initial?.artists.orEmpty(),
            likedOnly = likedOnly,
            addedWithinDays = addedDays.toIntOrNull(),
            excludeRecentHistory = excludeRecent,
            playedWithinDays = playedDays.toIntOrNull(),
            notPlayedWithinDays = notPlayedDays.toIntOrNull(),
            minimumPlays = minimumPlays.toIntOrNull(),
            sortBy = sortBy,
            maxTracks = maxTracks,
            paused = initial?.paused ?: false,
            includedSongIds = initial?.includedSongIds.orEmpty(),
        )

    // Count the matches a moment after the last change, so the sheet always
    // states what the playlist will hold before it is saved.
    LaunchedEffect(
        likedOnly, excludeRecent, addedDays, playedDays, notPlayedDays,
        minimumPlays, maxTracks, sortBy, candidates,
    ) {
        val current = draft()
        if (SmartPlaylistEngine.validate(current) != null) {
            previewing = false
            previewCount = null
            return@LaunchedEffect
        }
        previewing = true
        delay(200)
        previewCount = withContext(Dispatchers.Default) {
            SmartPlaylistRepository.evaluate(current, candidates).size
        }
        previewing = false
    }

    fun applyPreset(preset: SmartPlaylistPreset) {
        val applied = preset.applyTo(draft())
        likedOnly = applied.likedOnly
        excludeRecent = applied.excludeRecentHistory
        addedDays = applied.addedWithinDays?.toString().orEmpty()
        playedDays = applied.playedWithinDays?.toString().orEmpty()
        notPlayedDays = applied.notPlayedWithinDays?.toString().orEmpty()
        minimumPlays = applied.minimumPlays?.toString().orEmpty()
        sortBy = applied.sortBy
        error = null
        if (title.isBlank()) title = preset.defaultTitle
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RectangleShape,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 18.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(SfIcons.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onBackground)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (initial == null) "Create Smart Playlist" else "Edit Smart Playlist",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        "Saved on this device \u00B7 updates as your library changes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                SettingsGroup(header = "Name", topSpacing = 4.dp) {
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                        PillTextField(
                            value = title,
                            onValueChange = { title = it; error = null },
                            placeholder = "My smart playlist",
                            container = MaterialTheme.colorScheme.surface,
                        )
                    }
                }

                SettingsGroup(
                    header = "Start with",
                    footer = "A preset sets the rules for you. You can change every rule below.",
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val current = draft()
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PresetChip(
                                preset = SmartPlaylistPreset.LIKED,
                                selected = current.matchesPreset(SmartPlaylistPreset.LIKED),
                                onClick = { applyPreset(SmartPlaylistPreset.LIKED) },
                                modifier = Modifier.weight(1f),
                            )
                            PresetChip(
                                preset = SmartPlaylistPreset.RECENT,
                                selected = current.matchesPreset(SmartPlaylistPreset.RECENT),
                                onClick = { applyPreset(SmartPlaylistPreset.RECENT) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PresetChip(
                                preset = SmartPlaylistPreset.REDISCOVER,
                                selected = current.matchesPreset(SmartPlaylistPreset.REDISCOVER),
                                onClick = { applyPreset(SmartPlaylistPreset.REDISCOVER) },
                                modifier = Modifier.weight(1f),
                            )
                            PresetChip(
                                preset = SmartPlaylistPreset.NEW,
                                selected = current.matchesPreset(SmartPlaylistPreset.NEW),
                                onClick = { applyPreset(SmartPlaylistPreset.NEW) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PresetChip(
                                preset = SmartPlaylistPreset.TOP,
                                selected = current.matchesPreset(SmartPlaylistPreset.TOP),
                                onClick = { applyPreset(SmartPlaylistPreset.TOP) },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                SettingsGroup(header = "Filters", footer = "Leave a number blank to ignore that rule.") {
                    SettingsSubRow(
                        title = "Liked tracks only",
                        checked = likedOnly,
                        onCheckedChange = { likedOnly = it; error = null },
                    )
                    RowDivider()
                    SettingsSubRow(
                        title = "Hide recently played tracks",
                        checked = excludeRecent,
                        onCheckedChange = { excludeRecent = it; error = null },
                    )
                    RowDivider()
                    NumberRuleRow("Added in the last", addedDays) { addedDays = it; error = null }
                    RowDivider()
                    NumberRuleRow("Played in the last", playedDays) { playedDays = it; error = null }
                    RowDivider()
                    NumberRuleRow("Not played in the last", notPlayedDays) { notPlayedDays = it; error = null }
                    RowDivider()
                    NumberRuleRow("Minimum plays", minimumPlays) { minimumPlays = it; error = null }
                }

                SettingsGroup(header = "Order and size") {
                    Box {
                        SettingsRow(
                            title = "Order",
                            value = sortBy.label(),
                            onClick = { sortMenu = true },
                        )
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SmartPlaylistSort.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label()) },
                                    onClick = { sortBy = option; sortMenu = false; error = null },
                                )
                            }
                        }
                    }
                    RowDivider()
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Tracks in this playlist",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "$maxTracks",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = maxTracks.toFloat(),
                            onValueChange = { maxTracks = (it / 10f).toInt() * 10 },
                            valueRange = 10f..500f,
                            steps = 48,
                        )
                        Row {
                            Text(
                                "10",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "500",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                SettingsGroup(header = "Result", topSpacing = 16.dp) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            when {
                                previewing -> "Counting matching tracks…"
                                previewCount != null -> "$previewCount tracks match these rules"
                                else -> "Add at least one rule to build this playlist"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            draft().ruleLabels().joinToString(" \u00B7 "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    error?.let {
                        RowDivider()
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (initial == null) "New playlist" else "Editing",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        when {
                            previewing -> "Counting…"
                            previewCount != null -> "$previewCount tracks"
                            else -> "No rules yet"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = {
                        val current = draft()
                        error = SmartPlaylistEngine.validate(current)
                        if (error == null) onSave(current)
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.height(50.dp),
                ) { Text(if (initial == null) "Create" else "Save") }
            }
        }
    }
}

/** A rule number with the app's pill field: blank means the rule is off. */
@Composable
private fun NumberRuleRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    SettingsRow(
        title = label,
        subtitle = "Days",
        trailing = {
            Box(Modifier.width(76.dp)) {
                PillTextField(
                    value = value,
                    onValueChange = { entered -> onValueChange(entered.filter(Char::isDigit).take(4)) },
                    placeholder = "Any",
                    container = MaterialTheme.colorScheme.surface,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
    )
}

/** A preset in the sheet: filled with the theme accent while it is in force. */
@Composable
private fun PresetChip(
    preset: SmartPlaylistPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            preset.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            preset.hint,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
