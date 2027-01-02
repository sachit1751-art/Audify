// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Typography
import com.music.audify.wear.R
import com.music.audify.ui.theme.AudifyBrand

/**
 * SF Pro Display, as on the phone — subset to Latin for the watch (the phone's
 * files are 2.3 MB a weight; these are ~50 KB). Anything outside the subset, a
 * Hindi or Japanese title, falls back to the system face glyph by glyph.
 */
val SFPro = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_medium, FontWeight.W500),
    Font(R.font.sf_pro_display_semibold, FontWeight.W600),
    Font(R.font.sf_pro_display_bold, FontWeight.W700),
)

/** Theme-derived accent used by watch controls and selected states. */
val AccentRed: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.primary

/** Secondary text on the mesh and on black: the phone's onSurfaceVariant. */
val Secondary: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onSurfaceVariant

/** Grouped cells on black, iOS's secondarySystemBackground in dark. */
val Cell: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.surfaceContainer

object WearType {
    val title = TextStyle(fontFamily = SFPro, fontWeight = FontWeight.W600, fontSize = 16.sp, letterSpacing = (-0.2).sp)
    val subtitle = TextStyle(fontFamily = SFPro, fontWeight = FontWeight.W400, fontSize = 12.sp, letterSpacing = (-0.1).sp)
    val header = TextStyle(fontFamily = SFPro, fontWeight = FontWeight.W700, fontSize = 16.sp, letterSpacing = (-0.3).sp)
    val row = TextStyle(fontFamily = SFPro, fontWeight = FontWeight.W500, fontSize = 16.sp, letterSpacing = (-0.15).sp)
    val rowSub = TextStyle(fontFamily = SFPro, fontWeight = FontWeight.W400, fontSize = 12.sp)
    val button = TextStyle(fontFamily = SFPro, fontWeight = FontWeight.W600, fontSize = 16.sp)
    val caption = TextStyle(fontFamily = SFPro, fontWeight = FontWeight.W500, fontSize = 12.sp, letterSpacing = 0.2.sp)
}

@Composable
fun AudifyWearTheme(
    primary: Color = AudifyBrand.primary,
    secondary: Color = Color(0xFFA1A1AA),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ColorScheme(
            primary = primary,
            onPrimary = primary.contentColor(),
            background = Color.Black,
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = secondary,
            surfaceContainer = lerp(Color(0xFF1C1C1E), primary, 0.10f),
        ),
        typography = Typography(defaultFontFamily = SFPro),
        content = content,
    )
}

/** Chooses the neutral foreground with the stronger contrast on a theme accent. */
private fun Color.contentColor(): Color {
    val lightness = luminance()
    val blackContrast = (lightness + 0.05f) / 0.05f
    val whiteContrast = 1.05f / (lightness + 0.05f)
    return if (blackContrast >= whiteContrast) Color.Black else Color.White
}
