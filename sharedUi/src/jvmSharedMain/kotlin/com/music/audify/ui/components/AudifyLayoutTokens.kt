package com.music.audify.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Eight-point spacing rhythm. Four-point values are reserved for micro-alignment. */
object AudifySpacing {
    val pageGutter = 16.dp
    val micro = 4.dp
    val tight = 8.dp
    val compact = 16.dp
    val row = 16.dp
    val section = 24.dp
    val screen = 32.dp
}

/** Four semantic type sizes shared by every Android surface. */
object AudifyTypeScale {
    val caption = 12
    val body = 16
    val title = 24
    val display = 32
}

/** Minimum interaction geometry and the visual sizes placed inside it. */
object AudifyDimensions {
    val minimumTouchTarget = 48.dp
    val compactIcon = 20.dp
    val standardIcon = 24.dp
    val smallArtwork = 52.dp
    val standardControlHeight = 48.dp
}

/** Shared corner roles; individual artwork masks may intentionally differ. */
object AudifyCorners {
    val control = 12.dp
    val card = 16.dp
    val dialog = 24.dp
    val sheet = 28.dp
}

/** Shared elevation and edge treatment for interactive glass cards. */
object AudifyCardDefaults {
    @Composable
    fun elevation() = CardDefaults.cardElevation(
        defaultElevation = 2.dp,
        pressedElevation = 4.dp,
        focusedElevation = 3.dp,
        hoveredElevation = 3.dp,
    )

    @Composable
    fun border() = BorderStroke(
        width = 1.dp,
        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
            ),
        ),
    )
}
