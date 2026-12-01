package com.music.audify.ui.components

import androidx.compose.ui.unit.dp

/** Shared layout scale for phone-first Compose surfaces. Values describe roles, not screens. */
object AudifySpacing {
    val pageGutter = 16.dp
    val compact = 4.dp
    val tight = 8.dp
    val row = 12.dp
    val section = 24.dp
    val screen = 28.dp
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
