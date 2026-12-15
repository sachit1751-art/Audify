package com.music.audify.ui.player

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

/** One-time support request, styled with Audify's shared dialog surface. */
@Composable
internal fun SingSupportDialog(onStarOpened: () -> Unit) {
    val context = LocalContext.current
    AudifyAlertDialog(
        onDismissRequest = {},
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Support Audify", fontWeight = FontWeight.SemiBold)
                Text("If you use Audify, consider supporting its development.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                        RoundedCornerShape(18.dp),
                    ).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(42.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.FavoriteBorder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Star the GitHub project", style = MaterialTheme.typography.titleSmall)
                        Text("It helps people discover the app and follow its development.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("Sing runs on your device. Your music is not uploaded for vocal separation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(onClick = {
                val opened = runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AUDIFY_GITHUB_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
                if (opened) onStarOpened()
            }) { Text("Star Audify on GitHub") }
        },
        properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false),
    )
}
