package com.music.audify.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.data.NerdStats
import com.music.audify.data.model.Song
import com.music.audify.sharedui.resources.Res
import com.music.audify.sharedui.resources.hi_res_lossless
import com.music.audify.sharedui.resources.ic_lossless
import com.music.audify.sharedui.resources.lossless
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Shows only decoder-confirmed lossless quality for the currently displayed track. */
@Composable
internal fun PlayerFormatBadge(song: Song, modifier: Modifier = Modifier) {
    val rawStats by NerdStats.current.collectAsStateWithLifecycle()
    val stats = rawStats?.takeIf { it.mediaId == song.videoId && it.isLossless == true } ?: return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_lossless),
            contentDescription = null,
            tint = LocalPlayerTint.current.copy(alpha = 0.55f),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(if (stats.isHiRes) Res.string.hi_res_lossless else Res.string.lossless),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
            ),
            color = LocalPlayerTint.current.copy(alpha = 0.62f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}
