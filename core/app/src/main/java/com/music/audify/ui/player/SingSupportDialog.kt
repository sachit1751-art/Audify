package com.music.audify.ui.player

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private const val AUDIFY_GITHUB_URL = "https://github.com/sachit1751-art/Audify"
private const val SUPPORT_PREFS = "sing_support_prompt"
private val SupportAccent = Color(0xFFE93453)

internal fun hasShownSingSupportPrompt(context: android.content.Context): Boolean =
    context.applicationContext.getSharedPreferences(SUPPORT_PREFS, android.content.Context.MODE_PRIVATE)
        .getBoolean("shown", false)

internal fun markSingSupportPromptShown(context: android.content.Context) {
    context.applicationContext.getSharedPreferences(SUPPORT_PREFS, android.content.Context.MODE_PRIVATE)
        .edit().putBoolean("shown", true).apply()
}

/** Brief beta notice and GitHub support prompt shown before enabling Sing. */
@Composable
internal fun SingSupportDialog(onStarOpened: () -> Unit) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(4.dp),
            color = Color(0xE61A1A1A),
            tonalElevation = 0.dp,
            shadowElevation = 18.dp,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "⭐",
                        fontSize = 32.sp,
                        textAlign = TextAlign.Center,
                        color = Color.White,
                    )
                    Text(
                        text = "Sing is still in beta",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = Color.White,
                    )
                    Text(
                        text = "We're working on it, so you may run into issues.",
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        color = Color.White,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.18f)),
                )
                Text(
                    text = "Star Audify on GitHub to continue",
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Transparent)
                        .clickable {
                            val opened = runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(AUDIFY_GITHUB_URL))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }.isSuccess
                            if (opened) onStarOpened()
                        }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    color = SupportAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
