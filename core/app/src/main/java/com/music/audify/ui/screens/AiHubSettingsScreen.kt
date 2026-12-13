// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.data.playlist.AiPlaylistRecommender
import com.music.audify.data.playlist.AiPlaylistSettings
import com.music.audify.data.playlist.AiProvider
import com.music.audify.data.playlist.AiRequestStatus
import com.music.audify.ui.components.PillTextField
import com.music.audify.ui.player.MeshGradientBackground
import com.music.audify.ui.player.MESH_CYCLE_MILLIS
import com.music.audify.ui.player.WelcomeMeshPalettes
import com.music.audify.ui.player.cyclingMeshPalette
import kotlinx.coroutines.launch

@Composable
fun AiHubSettingsScreen(contentPadding: PaddingValues) {
    val enabled by AiPlaylistSettings.enabled.collectAsStateWithLifecycle()
    val provider by AiPlaylistSettings.provider.collectAsStateWithLifecycle()
    val revision by AiPlaylistSettings.revision.collectAsStateWithLifecycle()
    val status by AiPlaylistSettings.requestStatus.collectAsStateWithLifecycle()
    val message by AiPlaylistSettings.requestMessage.collectAsStateWithLifecycle()
    // API credentials stay out of Activity saved state and are reloaded from encrypted preferences.
    var apiKey by remember { mutableStateOf(AiPlaylistSettings.apiKey.value) }
    var model by rememberSaveable { mutableStateOf(AiPlaylistSettings.model.value) }
    var endpoint by rememberSaveable { mutableStateOf(AiPlaylistSettings.endpoint.value) }
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val palette = cyclingMeshPalette(WelcomeMeshPalettes)

    LaunchedEffect(revision) {
        apiKey = AiPlaylistSettings.apiKey.value
        model = AiPlaylistSettings.model.value
        endpoint = AiPlaylistSettings.endpoint.value
    }

    Box(Modifier.fillMaxSize()) {
        MeshGradientBackground(
            palette = palette,
            modifier = Modifier.fillMaxSize(),
            trackKey = "ai-hub",
            continuous = true,
            driftMillis = 6_000,
            colorFadeMillis = MESH_CYCLE_MILLIS,
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.10f),
                    0.52f to Color.Black.copy(alpha = 0.18f),
                    1f to Color.Black.copy(alpha = 0.58f),
                ),
            ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 32.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text("AI Hub", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    "Configure an AI provider for Smart Playlists. Audify sends a compact taste summary, not your listening history or library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }

            SettingsGroup(
                header = "Smart playlists",
                footer = "AI is optional. Recommendations remain available locally when AI is disabled or a provider cannot be reached.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("AI recommendations", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (enabled) "On · ${provider.label}" else "Off · using local recommendations",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { AiPlaylistSettings.save(it, provider, apiKey, model, endpoint) },
                    )
                }
            }

            SettingsGroup(
                header = "Provider configuration",
                footer = "API keys are stored in encrypted device preferences. Choose a provider, enter its key and model, then save.",
            ) {
                Box(Modifier.fillMaxWidth()) {
                    SettingsRow(
                        title = "Provider",
                        subtitle = "Select the service used for playlist suggestions",
                        value = provider.label,
                        onClick = { providerMenuExpanded = true },
                    )
                    DropdownMenu(
                        expanded = providerMenuExpanded,
                        onDismissRequest = { providerMenuExpanded = false },
                    ) {
                        AiProvider.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                trailingIcon = {
                                    if (option == provider) {
                                        Text("Selected", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                    }
                                },
                                onClick = {
                                    AiPlaylistSettings.selectProvider(option)
                                    apiKey = AiPlaylistSettings.keyFor(option)
                                    model = AiPlaylistSettings.modelFor(option)
                                    endpoint = AiPlaylistSettings.endpointFor(option)
                                    providerMenuExpanded = false
                                },
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    AiHubFieldLabel("API key")
                    PillTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it.take(1_024) },
                        placeholder = "Paste ${provider.label} API key",
                        isPassword = true,
                        container = MaterialTheme.colorScheme.surface,
                    )

                    AiHubFieldLabel("Model ID")
                    PillTextField(
                        value = model,
                        onValueChange = { model = it.take(160) },
                        placeholder = provider.defaultModel.ifBlank { "Enter model ID" },
                        container = MaterialTheme.colorScheme.surface,
                    )

                    if (provider == AiProvider.CUSTOM) {
                        AiHubFieldLabel("Endpoint URL")
                        PillTextField(
                            value = endpoint,
                            onValueChange = { endpoint = it.take(300) },
                            placeholder = "https://your-provider.example/v1/chat/completions",
                            container = MaterialTheme.colorScheme.surface,
                        )
                    }

                    Text(
                        "OpenRouter · OpenAI · Anthropic · Gemini · Groq · DeepSeek · Mistral · Together AI · Fireworks AI · Custom",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }

                if (message.isNotBlank()) {
                    val isError = status !in setOf(AiRequestStatus.IDLE, AiRequestStatus.CONNECTED, AiRequestStatus.DISABLED)
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
                                try {
                                    AiPlaylistRecommender.testConnection()
                                } finally {
                                    testing = false
                                }
                            }
                        },
                    ) { Text(if (testing) "Testing…" else "Test connection") }
                }
            }
        }
    }
}

@Composable
private fun AiHubFieldLabel(label: String) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
