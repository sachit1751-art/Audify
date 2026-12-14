package com.music.audify.ui.player

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import com.music.audify.ui.components.AudifyAlertDialog

private const val AUDIFY_GITHUB_URL = "https://github.com/sachit1751-art/Audify"
private const val SUPPORT_PREFS = "sing_support_prompt"

internal fun hasShownSingSupportPrompt(context: android.content.Context): Boolean =
    context.applicationContext.getSharedPreferences(SUPPORT_PREFS, android.content.Context.MODE_PRIVATE)
        .getBoolean("shown", false)

internal fun markSingSupportPromptShown(context: android.content.Context) {
    context.applicationContext.getSharedPreferences(SUPPORT_PREFS, android.content.Context.MODE_PRIVATE)
        .edit().putBoolean("shown", true).apply()
}

/** A one-time, transparent support request. GitHub stars cannot be verified without account access. */
@Composable
internal fun SingSupportDialog(
    onStarOpened: () -> Unit,
) {
    val context = LocalContext.current
    AudifyAlertDialog(
        onDismissRequest = {},
        title = { Text("Support Audify") },
        text = { Text("Star the Audify project on GitHub to continue to Sing (Beta).") },
        confirmButton = {
            TextButton(onClick = {
                val opened = runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AUDIFY_GITHUB_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
                if (opened) onStarOpened()
            }) { Text("Star Audify on GitHub") }
        },
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false),
    )
}

