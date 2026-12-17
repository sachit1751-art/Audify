// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import com.music.audify.data.playlist.AiPlaylistRecommender
import com.music.audify.data.playlist.AiPlaylistSettings
import com.music.audify.data.playlist.AiProvider
import com.music.audify.data.playlist.AiRequestStatus
import com.music.audify.data.playlist.modelPresets
import com.music.audify.sharedui.resources.*
import com.music.audify.ui.components.GlassAlertDialog
import com.music.audify.ui.components.PillTextField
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
    var showProviderPicker by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(revision) {
        apiKey = AiPlaylistSettings.apiKey.value
        model = AiPlaylistSettings.model.value
        endpoint = AiPlaylistSettings.endpoint.value
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("AI Hub", style = MaterialTheme.typography.headlineMedium)
                Text("Personalized Smart Playlists", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            SettingsGroup(header = "Recommendation engine") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("AI discovery", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (enabled) "Enabled · ${provider.label}" else "Disabled · local discovery only",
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

            SettingsGroup(header = "AI provider") {
                Box(Modifier.fillMaxWidth()) {
                    SettingsRow(
                        iconPainter = provider.logoResource()?.let { painterResource(it) },
                        iconPainterTile = true,
                        icon = if (provider == AiProvider.CUSTOM) Icons.Rounded.Code else null,
                        title = "Provider",
                        subtitle = "Select the service used for playlist suggestions",
                        value = provider.label,
                        onClick = { showProviderPicker = true },
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    AiHubFieldLabel("API key", Icons.Rounded.Key)
                    PillTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it.take(1_024) },
                        placeholder = "Paste ${provider.label} API key",
                        isPassword = true,
                        container = MaterialTheme.colorScheme.surface,
                    )

                    if (provider.modelPresets().isNotEmpty()) {
                        Box(Modifier.fillMaxWidth()) {
                            SettingsRow(
                                iconPainter = provider.logoResource()?.let { painterResource(it) },
                                iconPainterTile = true,
                                icon = if (provider == AiProvider.CUSTOM) Icons.Rounded.Code else null,
                                title = "Model",
                                subtitle = "Choose a ready-to-use option",
                                value = provider.modelPresets().firstOrNull { it.id == model }?.label ?: "Custom model",
                                onClick = { showModelPicker = true },
                            )
                        }
                    }

                    AiHubFieldLabel(
                        if (provider.modelPresets().isEmpty()) "Model ID" else "Custom model ID",
                        Icons.Rounded.Memory,
                    )
                    PillTextField(
                        value = model,
                        onValueChange = { model = it.take(160) },
                        placeholder = provider.defaultModel.ifBlank { "Enter model ID" },
                        container = MaterialTheme.colorScheme.surface,
                    )

                    if (provider == AiProvider.CUSTOM) {
                        AiHubFieldLabel("Endpoint URL", Icons.Rounded.Link)
                        PillTextField(
                            value = endpoint,
                            onValueChange = { endpoint = it.take(300) },
                            placeholder = "https://your-provider.example/v1/chat/completions",
                            container = MaterialTheme.colorScheme.surface,
                        )
                    }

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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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

    if (showProviderPicker) {
        GlassAlertDialog(onDismiss = { showProviderPicker = false }) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Text("Choose AI provider", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface)
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiProvider.entries.forEach { option ->
                        val description = when (option) {
                            AiProvider.OPENROUTER -> "One API key for models from multiple labs"
                            AiProvider.OPENAI -> "OpenAI models and API billing"
                            AiProvider.ANTHROPIC -> "Claude models and API billing"
                            AiProvider.GEMINI -> "Google Gemini API"
                            AiProvider.GROQ -> "Fast hosted open models"
                            AiProvider.DEEPSEEK -> "DeepSeek API models"
                            AiProvider.MISTRAL -> "Mistral API models"
                            AiProvider.TOGETHER -> "Hosted open and commercial models"
                            AiProvider.FIREWORKS -> "Hosted inference models"
                            AiProvider.CUSTOM -> "Your own HTTPS OpenAI-compatible endpoint"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (option == provider) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                .clickable {
                                    AiPlaylistSettings.selectProvider(option)
                                    apiKey = AiPlaylistSettings.keyFor(option)
                                    model = AiPlaylistSettings.modelFor(option)
                                    endpoint = AiPlaylistSettings.endpointFor(option)
                                    showProviderPicker = false
                                }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AiProviderMark(option, Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(option.label, style = MaterialTheme.typography.titleSmall)
                                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (option == provider) Text("Selected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                    TextButton(onClick = { showProviderPicker = false }, modifier = Modifier.align(Alignment.End)) { Text("Close") }
                }
        }
    }

    if (showModelPicker) {
        GlassAlertDialog(onDismiss = { showModelPicker = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
                Text("Choose ${provider.label} model", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface)
                Column(Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    provider.modelPresets().forEach { preset ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (model == preset.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                .clickable { model = preset.id; showModelPicker = false }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AiProviderMark(provider, Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(preset.label, style = MaterialTheme.typography.titleSmall)
                                Text(preset.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (model == preset.id) Text("Selected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                TextButton(onClick = { showModelPicker = false }, modifier = Modifier.align(Alignment.End)) { Text("Close") }
            }
        }
    }
}

@Composable
private fun AiHubFieldLabel(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AiProviderMark(provider: AiProvider, modifier: Modifier = Modifier) {
    val logo = provider.logoResource()
    Box(
        modifier = modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (logo == null) {
            Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        } else {
            Image(painterResource(logo), contentDescription = "${provider.label} logo", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}

private fun AiProvider.logoResource(): DrawableResource? = when (this) {
    AiProvider.OPENROUTER -> Res.drawable.ai_provider_openrouter
    AiProvider.OPENAI -> Res.drawable.ai_provider_openai
    AiProvider.ANTHROPIC -> Res.drawable.ai_provider_anthropic
    AiProvider.GEMINI -> Res.drawable.ai_provider_gemini
    AiProvider.GROQ -> Res.drawable.ai_provider_groq
    AiProvider.DEEPSEEK -> Res.drawable.ai_provider_deepseek
    AiProvider.MISTRAL -> Res.drawable.ai_provider_mistral
    AiProvider.TOGETHER -> Res.drawable.ai_provider_together
    AiProvider.FIREWORKS -> Res.drawable.ai_provider_fireworks
    AiProvider.CUSTOM -> null
}
