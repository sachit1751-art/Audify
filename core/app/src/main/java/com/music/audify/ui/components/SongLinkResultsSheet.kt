package com.music.audify.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.audify.R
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
    val matchedCount = match.links.count { it.isMatched }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Surface(
                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp).size(width = 34.dp, height = 4.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
            ) {}
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Listen anywhere", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Choose a service for this track",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!match.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = match.artworkUrl,
                        contentDescription = "Track artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(76.dp).clip(RoundedCornerShape(15.dp)),
                    )
                } else {
                    Surface(
                        modifier = Modifier.size(76.dp),
                        shape = RoundedCornerShape(15.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_provider_generic),
                            contentDescription = null,
                            modifier = Modifier.padding(20.dp),
                            tint = androidx.compose.ui.graphics.Color.Unspecified,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        match.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (match.artist.isNotBlank()) {
                        Text(
                            match.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        if (matchedCount > 0) "Audio file · $matchedCount exact matches" else "Audio file · provider search options",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Available services", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("${match.links.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 390.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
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
            .clip(RoundedCornerShape(17.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { openProviderLink(context, link) }
            .padding(start = 12.dp, end = 7.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val icon = providerIcon(link.platform)
        if (icon != null) {
            Image(
                painter = painterResource(icon),
                contentDescription = "$label icon",
                modifier = Modifier.size(38.dp),
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
            )
        } else {
            Text(
                text = providerInitials(label),
                modifier = Modifier.size(38.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                if (link.isMatched) "Exact track match" else "Search this track",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("$label link", link.url))
            Toast.makeText(context, "$label link copied", Toast.LENGTH_SHORT).show()
        }) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label link", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("Open", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
    }
}

private fun openProviderLink(context: Context, link: SongPlatformLink) {
    val uri = runCatching { Uri.parse(link.url) }.getOrNull()
    if (uri == null || uri.scheme !in setOf("https", "http", "spotify")) {
        Toast.makeText(context, "This ${platformLabel(link.platform)} link is invalid", Toast.LENGTH_SHORT).show()
        return
    }
    val isSpotify = link.platform.equals("spotify", ignoreCase = true)
    try {
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (isSpotify) intent.setPackage("com.spotify.music")
        context.startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        if (isSpotify && uri.scheme.equals("spotify", ignoreCase = true)) {
            val query = uri.schemeSpecificPart.substringAfter("search:", "")
            val webSearch = Uri.parse("https://open.spotify.com/search/").buildUpon()
                .appendPath(Uri.decode(query)).build()
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, webSearch).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure {
                Toast.makeText(context, "Spotify isn't available on this device", Toast.LENGTH_SHORT).show()
            }
        } else if (isSpotify) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure {
                Toast.makeText(context, "Spotify isn't installed and its link couldn't be opened", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "${platformLabel(link.platform)} isn't installed or can't open this link", Toast.LENGTH_SHORT).show()
        }
    } catch (_: SecurityException) {
        Toast.makeText(context, "Android blocked this ${platformLabel(link.platform)} link", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Couldn't open ${platformLabel(link.platform)}", Toast.LENGTH_SHORT).show()
    }
}

private fun providerIcon(platform: String): Int? = when (platform.lowercase()) {
    "youtubemusic" -> R.drawable.ic_provider_youtube_music
    "youtube" -> R.drawable.ic_provider_youtube
    "spotify" -> R.drawable.ic_provider_spotify
    "applemusic", "itunes" -> R.drawable.ic_provider_apple_music
    "tidal" -> R.drawable.ic_provider_tidal
    "deezer" -> R.drawable.ic_provider_deezer
    "soundcloud" -> R.drawable.ic_provider_soundcloud
    "amazonmusic", "amazonstore" -> R.drawable.ic_provider_amazon_music
    "anghami" -> R.drawable.ic_provider_anghami
    "napster" -> R.drawable.ic_provider_napster
    "yandex" -> R.drawable.ic_provider_yandex
    else -> null
}

private fun providerInitials(label: String): String =
    label.split(' ').filter(String::isNotBlank).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")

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
