package com.music.audify.ui.player

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.data.NerdStats
import com.music.audify.data.model.Song
import java.util.Locale

/** Compact, measured codec tag beside the track title, styled after Mochy's format badge. */
@Composable
internal fun PlayerFormatBadge(song: Song, color: Color) {
    val rawStats by NerdStats.current.collectAsStateWithLifecycle()
    val stats = rawStats?.takeIf { it.mediaId == song.videoId } ?: return
    val codec = NerdStats.codecLabel(stats.mimeType) ?: return
    val rate = stats.sampleRateHz?.takeIf { it > 0 }?.let { hz ->
        val khz = hz / 1_000f
        if (hz % 1_000 == 0) "${hz / 1_000} kHz" else String.format(Locale.ROOT, "%.1f kHz", khz)
    }
    val label = listOfNotNull(codec, rate).joinToString(" · ")
    val height = 18.dp
    Text(
        text = label,
        maxLines = 1,
        softWrap = false,
        style = MaterialTheme.typography.labelSmall.copy(
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        ),
        modifier = Modifier
            .height(height)
            .border(height * 0.0625f, color, RoundedCornerShape(height * 0.31f))
            .padding(horizontal = height * 0.29f),
    )
}
