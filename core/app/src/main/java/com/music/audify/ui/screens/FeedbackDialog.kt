package com.music.audify.ui.screens

import com.music.audify.ui.components.AudifyCardDefaults

import androidx.core.net.toUri
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.BuildConfig
import com.music.audify.data.feedback.FeedbackRepository
import com.music.audify.playback.AudioOutputStatus
import com.music.audify.ui.components.IosSwitch
import com.music.audify.ui.components.AudifyAlertDialog as AlertDialog
import kotlinx.coroutines.launch

private val BugCategories = listOf(
    "Playback glitch", "Audio Output / DAC", "UI / Display", "Crash or Freeze",
    "Network / Connectivity", "Login / Account", "Search", "Downloads / Storage",
    "Lyrics / Synchronisation", "Android Auto", "Android TV", "Wear OS",
    "Notifications / Widgets", "Other",
)
private val FeatureCategories = listOf("Playback", "Playlists", "Discovery", "Library", "Downloads", "Lyrics", "Appearance", "Accessibility", "Performance", "Android Auto", "Android TV", "Wear OS", "Other")

@Composable
internal fun FeedbackDialog(
    kind: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val isBug = kind == "bug"
    val categories = if (isBug) BugCategories else FeatureCategories
    var category by rememberSaveable(kind) { mutableStateOf(categories.first()) }
    var summary by rememberSaveable(kind) { mutableStateOf("") }
    var description by rememberSaveable(kind) { mutableStateOf("") }
    var includeDiagnostics by rememberSaveable(kind) { mutableStateOf(isBug) }
    var showDiagnosticPreview by rememberSaveable(kind) { mutableStateOf(false) }
    var showPrivacyInfo by rememberSaveable(kind) { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var receipt by remember { mutableStateOf<FeedbackRepository.Receipt?>(null) }
    var trackedIssues by remember { mutableStateOf(FeedbackRepository.trackedIssues(context)) }
    var reportDetails by remember { mutableStateOf<Map<Int, FeedbackRepository.IssueDetail>>(emptyMap()) }
    var expandedReport by remember { mutableStateOf<Int?>(null) }
    var loadingReports by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var reportsError by remember { mutableStateOf<String?>(null) }

    suspend fun loadReport(number: Int) {
        loadingReports = loadingReports + number
        runCatching { FeedbackRepository.fetchIssue(number) }
            .onSuccess { detail ->
                reportDetails = reportDetails + (number to detail)
                reportsError = null
            }
            .onFailure { reportsError = it.message ?: "Could not load this report." }
        loadingReports = loadingReports - number
    }

    // Status is read as soon as the sheet opens: a report the listener was told
    // they could follow should never sit there looking unchecked.
    LaunchedEffect(trackedIssues.map { it.number }) {
        trackedIssues.filterNot { it.number in reportDetails }.forEach { loadReport(it.number) }
    }

    fun diagnosticLines(): Map<String, String> = mapOf(
        "app_version" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        "device" to "${Build.MANUFACTURER} ${Build.MODEL}; ${outputStatus.sink} · ${outputStatus.deviceName}; ${AudioOutputStatus.encodingLabel(outputStatus)}",
        "audio_output" to outputStatus.sink,
        "audio_device" to outputStatus.deviceName,
        "audio_sample_rate" to ((outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())?.let { "$it Hz" } ?: "Not reported"),
        "audio_encoding" to AudioOutputStatus.encodingLabel(outputStatus),
        "audio_transport" to outputStatus.transportType.name,
    )

    val exportDiagnostics = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) runCatching {
            val details = diagnosticLines()
            val text = buildString {
                appendLine("Audify diagnostic bundle")
                appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                details.forEach { (key, value) -> appendLine("${key.replace('_', ' ')}: $value") }
                appendLine()
                appendLine("This bundle contains device and audio-route metadata only.")
                appendLine("Android does not let ordinary apps read unrestricted system logcat; no raw system logs or personal listening history are included.")
            }
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
                ?: error("Could not write diagnostic bundle")
        }.onFailure { error = it.message ?: "Could not export diagnostics" }
    }

    Dialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss, enabled = !submitting) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text("Send feedback", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showPrivacyInfo = true }) {
                        Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "About diagnostics")
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (trackedIssues.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "YOUR REPORTS (${trackedIssues.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (loadingReports.isNotEmpty()) {
                                    Text(
                                        "Checking…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Text(
                                        "Refresh all",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable {
                                            scope.launch { trackedIssues.forEach { loadReport(it.number) } }
                                        },
                                    )
                                }
                            }
                            Text(
                                "Tap a report to see its status and replies.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            trackedIssues.forEach { tracked ->
                                ReportEntryCard(
                                    tracked = tracked,
                                    detail = reportDetails[tracked.number],
                                    loading = tracked.number in loadingReports,
                                    expanded = expandedReport == tracked.number,
                                    onToggle = {
                                        expandedReport = if (expandedReport == tracked.number) null else tracked.number
                                        if (reportDetails[tracked.number] == null) {
                                            scope.launch { loadReport(tracked.number) }
                                        }
                                    },
                                    onOpenOnGitHub = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, tracked.url.toUri()))
                                    },
                                )
                            }
                            reportsError?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Text(
                        if (isBug) "Describe the issue or unexpected audio behavior. Optional device and audio details help us investigate." else "Describe the feature and the problem it would solve. Include enough detail for us to evaluate it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("CATEGORY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.forEach { option ->
                                val selected = category == option
                                Surface(
                                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { category = option },
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text(option, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = summary,
                            onValueChange = { summary = it.take(80).replace(Regex("[\\r\\n]"), " ") },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (isBug) "Issue summary *" else "Feature summary *") },
                            placeholder = { Text(if (isBug) "e.g. Playback drops out over USB DAC" else "e.g. Add smart queue filters") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                        )
                        Text("${summary.length}/80", modifier = Modifier.align(Alignment.End), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(6000) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (isBug) "Description & steps to reproduce *" else "How should it work? *") },
                            placeholder = { Text(if (isBug) "1. What were you doing?\n2. What happened?\n3. What did you expect?" else "Describe the behavior, use case and why it would be useful.") },
                            minLines = 4,
                            maxLines = 7,
                            shape = RoundedCornerShape(12.dp),
                        )
                        Text(if (isBug) "Include what happened versus what you expected." else "Specific use cases are more useful than a one-line request.", modifier = Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (isBug) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(16.dp), border = AudifyCardDefaults.border(), elevation = AudifyCardDefaults.elevation()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.PersonSearch, null, tint = MaterialTheme.colorScheme.primary)
                                    Column(Modifier.weight(1f)) {
                                        Text("System logs and diagnostics", style = MaterialTheme.typography.titleSmall)
                                        Text("Device and audio-route details; raw logcat is restricted by Android", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IosSwitch(checked = includeDiagnostics, onCheckedChange = { includeDiagnostics = it })
                                }
                                if (includeDiagnostics) {
                                    HorizontalRule()
                                    FeedbackDetail("Device", "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
                                    FeedbackDetail("Audify", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                                    FeedbackDetail("Audio output", "${outputStatus.sink} · ${outputStatus.deviceName}")
                                    FeedbackDetail("Audio format", "${(outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())?.let { "$it Hz" } ?: "Not reported"} · ${AudioOutputStatus.encodingLabel(outputStatus)}")
                                    Row(Modifier.fillMaxWidth().clickable { showDiagnosticPreview = !showDiagnosticPreview }, verticalAlignment = Alignment.CenterVertically) {
                                        Text("View diagnostic preview", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                        Icon(if (showDiagnosticPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    if (showDiagnosticPreview) {
                                        Text(diagnosticLines().entries.joinToString("\n") { "${it.key}: ${it.value}" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Text("Reports are public. Do not include personal or account information.", modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }

                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            submitting = true
                            error = null
                            scope.launch {
                                runCatching {
                                    FeedbackRepository.submit(
                                        kind = kind,
                                        category = category,
                                        title = summary,
                                        description = description,
                                        includeDiagnostics = includeDiagnostics,
                                        diagnosticDetails = diagnosticLines(),
                                    )
                                }.onSuccess { result ->
                                    error = null
                                    receipt = result
                                    FeedbackRepository.rememberIssue(context, FeedbackRepository.TrackedIssue(result.number, result.url, summary.trim()))
                                    trackedIssues = FeedbackRepository.trackedIssues(context)
                                }.onFailure { error = it.message ?: "Could not submit feedback. Try again." }
                                submitting = false
                            }
                        },
                        enabled = !submitting && receipt == null && summary.trim().length in 4..80 && description.trim().length in 10..6000,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = CircleShape,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(16.dp))
                        Text(if (submitting) "Submitting…" else if (receipt != null) "Submitted" else if (isBug) "Submit bug report" else "Submit suggestion", modifier = Modifier.padding(start = 8.dp))
                    }
                    receipt?.let { submitted ->
                        Text("Submitted as #${submitted.number}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                        Text("You can track replies and status changes in Your reports above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, submitted.url.toUri())) }, modifier = Modifier.fillMaxWidth()) { Text("View GitHub issue") }
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                    }
                    if (isBug) {
                        OutlinedButton(
                            onClick = { exportDiagnostics.launch("audify-diagnostics.txt") },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Rounded.SystemUpdateAlt, null, Modifier.size(16.dp))
                            Text("Export diagnostic bundle (.txt)", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyInfo) {
        AlertDialog(
            onDismissRequest = { showPrivacyInfo = false },
            title = { Text("About feedback data") },
            text = {
                Text(
                    if (isBug) "If enabled, diagnostics include your device, Android version and active audio-route details. Reports are public. Do not include personal or account information."
                    else "Reports are public. Do not include personal or account information."
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showPrivacyInfo = false }) { Text("Got it") }
            },
        )
    }
}

/**
 * One tracked report. The status is a pill so the state reads at a glance, and
 * the report opens in place: the sheet already holds the reply conversation,
 * so sending the listener to a browser to find it is a detour.
 */
@Composable
private fun ReportEntryCard(
    tracked: FeedbackRepository.TrackedIssue,
    detail: FeedbackRepository.IssueDetail?,
    loading: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenOnGitHub: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
        border = AudifyCardDefaults.border(),
        elevation = AudifyCardDefaults.elevation(),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        tracked.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    when {
                        detail != null -> ReportStatusPill(
                            text = detail.status,
                            closed = detail.state.equals("closed", ignoreCase = true),
                        )
                        loading -> Text(
                            "Checking…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> ReportStatusPill(text = "Not checked", closed = true)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        buildString {
                            append("#${tracked.number}")
                            detail?.updatedAt?.takeIf(String::isNotBlank)?.let { append(" \u00B7 updated $it") }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Hide report" else "Show report",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (expanded && detail != null) {
                HorizontalRule()
                if (detail.labels.isNotEmpty()) {
                    Text(
                        detail.labels.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (detail.body.isNotBlank()) {
                    Text("Original report", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(detail.body, style = MaterialTheme.typography.bodySmall)
                }
                if (detail.comments.isNotEmpty()) {
                    HorizontalRule()
                    Text("Replies", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    detail.comments.forEach { comment ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    comment.author,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                comment.createdAt?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(comment.body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                OutlinedButton(onClick = onOpenOnGitHub, modifier = Modifier.fillMaxWidth()) {
                    Text("Open on GitHub")
                }
            }
        }
    }
}

/** The report state, in the theme's accent while the report is still open. */
@Composable
private fun ReportStatusPill(text: String, closed: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (closed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (closed) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun FeedbackDetail(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HorizontalRule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}
