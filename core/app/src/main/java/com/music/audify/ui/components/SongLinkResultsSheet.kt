package com.music.audify.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.audify.playback.SongLinkMatch
import com.music.audify.playback.SongPlatformLink

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongLinkResultsSheet(
    match: SongLinkMatch,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Open on another service", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (!match.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = match.artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(match.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (match.artist.isNotBlank()) {
                        Text(match.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val matchedCount = match.links.count { it.isMatched }
                    Text(
                        "$matchedCount matched · ${match.links.size - matchedCount} search options",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LazyColumn(modifier = Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(match.links, key = { it.platform }) { link ->
                    PlatformLinkRow(link = link, context = context)
                }
            }
        }
    }
}

@Composable
private fun PlatformLinkRow(link: SongPlatformLink, context: Context) {
    val label = platformLabel(link.platform)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link.url)))
                }.onFailure {
                    Toast.makeText(context, "Couldn't open $label", Toast.LENGTH_SHORT).show()
                }
            }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                if (link.isMatched) "Matched track · Open" else "Search this track",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Copy link",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.clickable {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("$label track", link.url))
                Toast.makeText(context, "$label link copied", Toast.LENGTH_SHORT).show()
            }.padding(8.dp),
        )
    }
}

private fun platformLabel(platform: String): String = when (platform.lowercase()) {
    "youtubemusic" -> "YouTube Music"
    "youtube" -> "YouTube"
    "spotify" -> "Spotify"
    "applemusic", "itunes" -> "Apple Music"
    "tidal" -> "Tidal"
    "deezer" -> "Deezer"
    "soundcloud" -> "SoundCloud"
    "amazonmusic", "amazonstore" -> "Amazon Music"
    "anghami" -> "Anghami"
    "napster" -> "Napster"
    "yandex" -> "Yandex Music"
    "audiomack" -> "Audiomack"
    "audius" -> "Audius"
    "boomplay" -> "Boomplay"
    "pandora" -> "Pandora"
    else -> platform.replaceFirstChar { it.uppercase() }
}
