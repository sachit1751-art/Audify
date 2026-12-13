// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.data.playlist.AiPlaylistRecommender
import com.music.audify.data.playlist.AiPlaylistSettings
import com.music.audify.data.playlist.AiProvider
import com.music.audify.data.playlist.AiRequestStatus
import com.music.audify.ui.components.IosMenuPopover
import com.music.audify.ui.components.IosMenuRow
import com.music.audify.ui.components.PillTextField
import kotlinx.coroutines.launch

@Composable
fun AiHubSettingsScreen(contentPadding: PaddingValues) {
    val enabled by AiPlaylistSettings.enabled.collectAsStateWithLifecycle()
    val provider by AiPlaylistSettings.provider.collectAsStateWithLifecycle()
    val revision by AiPlaylistSettings.revision.collectAsStateWithLifecycle()
    val status by AiPlaylistSettings.requestStatus.collectAsStateWithLifecycle()
    val message by AiPlaylistSettings.requestMessage.collectAsStateWithLifecycle()
    // Do not place API credentials in the Activity's saveable-state bundle.
    // They are reloaded from EncryptedPrefs when this page is recreated.
    var apiKey by remember { mutableStateOf(AiPlaylistSettings.apiKey.value) }
    var model by rememberSaveable { mutableStateOf(AiPlaylistSettings.model.value) }
    var endpoint by rememberSaveable { mutableStateOf(AiPlaylistSettings.endpoint.value) }
    var menuExpanded by remember { mutableStateOf(false) }
    var providerAnchor by remember { mutableStateOf<Rect?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    androidx.compose.runtime.LaunchedEffect(revision) {
        apiKey = AiPlaylistSettings.apiKey.value
        model = AiPlaylistSettings.model.value
        endpoint = AiPlaylistSettings.endpoint.value
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "Choose an AI provider for Smart Playlist suggestions. Audify shares a compact summary of your listening taste with that provider, not your full listening history or music library.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        SettingsGroup(header = "Recommendations", footer = "AI is optional. Smart Playlists continue to work locally when AI is disabled or a provider is unavailable.") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("AI playlist recommendations", style = MaterialTheme.typography.bodyLarge)
                    Text(if (enabled) "Enabled · ${provider.label}" else "Disabled", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = { AiPlaylistSettings.save(it, provider, apiKey, model, endpoint) })
            }
        }
        SettingsGroup(header = "Provider", footer = "Each provider keeps its own encrypted API key and model setting on this device.") {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.foundation.layout.Box {
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxWidth().onGloballyPositioned { providerAnchor = it.boundsInWindow() },
                    ) {
                        SettingsRow(
                            title = "AI provider",
                            value = provider.label,
                            onClick = { menuExpanded = true },
                        )
                    }
                }
                AiHubFieldFrame {
                    PillTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it.take(1_024) },
                        placeholder = "${provider.label} API key",
                        isPassword = true,
                        container = MaterialTheme.colorScheme.surface,
                    )
                }
                AiHubFieldFrame {
                    PillTextField(
                        value = model,
                        onValueChange = { model = it.take(160) },
                        placeholder = "Model ID · ${provider.defaultModel.ifBlank { "your-model-id" }}",
                        container = MaterialTheme.colorScheme.surface,
                    )
                }
                if (provider == AiProvider.CUSTOM) {
                    AiHubFieldFrame {
                        PillTextField(
                            value = endpoint,
                            onValueChange = { endpoint = it.take(300) },
                            placeholder = "Custom HTTPS chat-completions URL",
                            container = MaterialTheme.colorScheme.surface,
                        )
                    }
                }
                Text("Supported: OpenRouter, OpenAI, Anthropic, Google Gemini, Groq, DeepSeek, Mistral, Together AI, Fireworks AI and custom OpenAI-compatible endpoints.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (message.isNotBlank()) {
                    val error = status !in setOf(AiRequestStatus.IDLE, AiRequestStatus.CONNECTED, AiRequestStatus.DISABLED)
                    Text(message, style = MaterialTheme.typography.bodySmall, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { AiPlaylistSettings.save(enabled, provider, apiKey, model, endpoint) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Save settings") }
                    TextButton(
                        enabled = apiKey.isNotBlank() && !testing,
                        onClick = {
                            AiPlaylistSettings.save(enabled, provider, apiKey, model, endpoint)
                            scope.launch {
                                testing = true
                                try { AiPlaylistRecommender.testConnection() } finally { testing = false }
                            }
                        },
                    ) { Text(if (testing) "Testing…" else "Test key") }
                }
            }
        }
    }
    IosMenuPopover(
        item = true.takeIf { menuExpanded },
        anchor = providerAnchor,
        onDismiss = { menuExpanded = false },
    ) {
        AiProvider.entries.forEach { option ->
            IosMenuRow(
                label = option.label,
                icon = null,
                value = if (option == provider) "Selected" else null,
                onClick = {
                    AiPlaylistSettings.selectProvider(option)
                    apiKey = AiPlaylistSettings.keyFor(option)
                    model = AiPlaylistSettings.modelFor(option)
                    endpoint = AiPlaylistSettings.endpointFor(option)
                    menuExpanded = false
                },
            )
        }
    }
}

@Composable
private fun AiHubFieldFrame(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.62f), RoundedCornerShape(12.dp))
            .padding(1.dp),
    ) {
        content()
    }
}
