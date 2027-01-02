@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.music.audify.ui.screens

import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import com.music.audify.ui.icons.SfIcons
import com.music.audify.playback.sing.SingModelStore
import com.music.audify.ui.player.SingSupportDialog
import com.music.audify.ui.player.hasShownSingSupportPrompt
import com.music.audify.ui.player.markSingSupportPromptShown
import com.music.audify.ui.motion.MotionTokens
import com.music.audify.sharedui.resources.Res
import com.music.audify.sharedui.resources.spotify_logo
import com.music.audify.sharedui.resources.youtube_music_logo
import android.content.Context
import androidx.annotation.StringRes
import android.content.Intent
import android.media.AudioFormat
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.WebAssetOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Wifi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import com.music.audify.data.lyrics.translationLanguageName
import com.music.audify.data.storage.CacheCleanupScheduler
import com.music.audify.ui.components.MacOSAlertDialog
import com.music.audify.ui.components.AudifyAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import com.music.audify.ui.components.IosSwitch
import com.music.audify.ui.components.IosSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.abs
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import org.jetbrains.compose.resources.painterResource as composePainterResource
import androidx.compose.ui.text.font.FontWeight
import com.music.audify.AppIcon
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halilibo.richtext.markdown.Markdown
import com.halilibo.richtext.ui.RichTextStyle
import com.halilibo.richtext.ui.material3.RichText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import com.music.audify.ui.components.GlassConfirmDialog
import com.music.audify.ui.components.GlassAlertDialog
import com.music.audify.ui.components.AlertAction
import com.music.audify.ui.components.AlertRule
import com.music.audify.ui.components.GlassSegmentedControl
import com.music.audify.ui.components.LiquidThemeSelector
import com.music.audify.ui.components.PillSegmentedControl
import com.music.audify.ui.components.QrCode
import com.music.audify.ui.components.isGlassSupported
import com.music.audify.ui.components.languageDisplayNameRes
import com.music.audify.ui.components.MessageState
import com.music.audify.ui.components.SearchField
import com.music.audify.ui.components.liquidGlassRim
import com.music.audify.ui.components.lightweightLiquidGlass
import com.music.audify.ui.components.LocalLiquidGlassEnabled
import com.music.audify.ui.components.thumbnailBorder
import com.music.audify.ui.performance.resolvePerformanceRefreshRate
import com.music.audify.ui.performance.supportedPerformanceRefreshRates
import com.music.audify.data.model.Account
import com.music.audify.data.LocalMediaRepository
import com.music.audify.data.AppUpdateChecker
import com.music.audify.data.AppUpdateScheduler
import com.music.audify.data.local.LocalFirstRepository
import com.music.audify.data.NerdStats
import com.music.audify.data.scrobbling.LastFM
import com.music.audify.data.listentogether.ListenTogether
import com.music.audify.data.settings.AppSettings
import com.music.audify.ui.onboarding.OnboardingState
import com.music.audify.data.settings.HomeProvider
import com.music.audify.data.settings.AppBackgroundStyle
import com.music.audify.data.settings.SearchHistory
import com.music.audify.data.settings.OutputPcmMode
import com.music.audify.data.settings.GlassClarity
import com.music.audify.data.settings.GlassCustom
import com.music.audify.data.settings.GlassIndicator
import com.music.audify.data.settings.GlassPreset
import com.music.audify.data.settings.BitPerfectMode
import com.music.audify.playback.AudioOutputStatus
import com.music.audify.playback.audio.bitperfect.BitPerfectOutput
import com.music.audify.data.settings.AutomixPerformanceMode
import com.music.audify.R
import com.music.audify.data.sources.DeviceCodecs
import com.music.audify.data.settings.AudioQuality
import com.music.audify.data.settings.DownloadQuality
import com.music.audify.data.settings.ThemeMode
import androidx.compose.ui.graphics.luminance
import com.music.audify.data.settings.AppFont
import com.music.audify.data.settings.ThemePack
import com.music.audify.data.settings.ThemePacks
import com.music.audify.data.settings.ThemeSurfaceStyle
import com.music.audify.data.stats.Backup
import com.music.audify.playback.AudioCache
import com.music.audify.playback.SharedWithMeStore
import com.music.audify.ui.player.fullBleedArtworkAvailable
import androidx.compose.runtime.produceState
import com.music.audify.data.canvas.CanvasCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import com.music.audify.playback.smart.AutomixModels
import kotlin.math.roundToInt
import java.util.Locale

/**
 * Grouped settings, in the shape phones have taught people to expect: inset
 * cards of rows, a leading glyph per row, the current value on the right, and a
 * plain-language footer under any group whose effect isn't obvious from its
 * title. Anything with more than two choices opens a sheet rather than pushing
 * a row of chips into the layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The window's width, for the gates that depend on it. */
    windowWidth: Dp,
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onAccountScrobbling: () -> Unit,
    onEqualizer: () -> Unit,
    onOpenReplay: () -> Unit,
    onOpenDataUsage: () -> Unit = {},
    modifier: Modifier = Modifier,
    onWearOs: () -> Unit = {},
    youtubeSyncStatus: String? = null,
    youtubeSyncRefreshing: Boolean = false,
    onRefreshYouTubeSync: () -> Unit = {},
    onLyricsSources: () -> Unit,
    onTranslationLanguage: () -> Unit,
    onSources: () -> Unit,
    onListenTogether: () -> Unit,
    onSpotifyCanvasAuth: () -> Unit,
    onAppLanguage: () -> Unit,
    onEditSignatureApi: () -> Unit,
    /**
     * Asks before [mode] is turned on: it hands volume to the DAC at full
     * scale. Shown in the app's frosted alert, which needs the app's blur.
     */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    /** Asks before a DAC with no settable volume may play at full scale. */
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    /**
     * The category this page is, or null for the main page â€” which lists the
     * categories rather than their rows, until something is typed into its
     * search field.
     */
    section: SettingsCategory? = null,
    /** Opens one category as a page of its own. */
    onOpenSection: (SettingsCategory) -> Unit = {},
    /** Opens the dedicated grid of playlists hidden from Home. */
    onOpenHiddenPlaylists: () -> Unit = {},
    /** Opens the dedicated list of tracks received through shared links. */
    onOpenSharedWithMe: () -> Unit = {},
    /** Opens a choice with more options than its row can show, as a page. */
    onOpenChoice: (SettingsChoiceKind) -> Unit = {},
    /** Opens the dialog that orders and hides Home's rows. */
    onCustomizeHome: () -> Unit = {},
    onHomeProviderChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    // About has no dependency on playback, DAC, download or theme state. Keep
    // it out of the large settings composition so opening this page does not
    // subscribe to dozens of unrelated StateFlows and build every settings
    // page's state on the way in.
    if (section == SettingsCategory.ABOUT) {
        val version = remember(context) {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                .getOrNull() ?: "1.0"
        }
        AboutSettingsContent(version = version, modifier = modifier, contentPadding = contentPadding)
        return
    }
    val unknownErrorMessage = stringResource(R.string.unknown_error)
    val exportSucceededTemplate = stringResource(R.string.export_succeeded)
    val exportFailedTemplate = stringResource(R.string.export_failed)
    val importSucceededTemplate = stringResource(R.string.import_succeeded)
    val importFailedTemplate = stringResource(R.string.import_failed)
    val backupExportingMessage = stringResource(R.string.backup_exporting)
    val backupExportedTimestampWarning = stringResource(R.string.backup_exported_timestamp_warning)
    val backupCheckingFileMessage = stringResource(R.string.backup_checking_file)
    val backupRestoringMessage = stringResource(R.string.backup_restoring)
    val backupUnknownVersionMessage = stringResource(R.string.backup_unknown_version)
    val backupUnknownDateMessage = stringResource(R.string.backup_unknown_date)
    val backupRestoreScopeMessage = stringResource(R.string.backup_restore_scope)
    val canvasCacheClearedMessage = stringResource(R.string.canvas_cache_cleared)
    val imageCacheClearedMessage = stringResource(R.string.image_cache_cleared)
    val songCacheClearedMessage = stringResource(R.string.song_cache_cleared)
    val loginFailedMessage = stringResource(R.string.login_failed)

    val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val metered by AppSettings.meteredConnection.collectAsStateWithLifecycle()
    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val crossfadeOnSkip by AppSettings.crossfadeOnSkip.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val automixPerformance by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val pauseOnMute by AppSettings.pauseOnMute.collectAsStateWithLifecycle()
    val resumeOnBluetooth by AppSettings.resumeOnBluetooth.collectAsStateWithLifecycle()
    val dolbyAtmos by AppSettings.dolbyAtmos.collectAsStateWithLifecycle()
    val directSourceStream by AppSettings.directSourceStream.collectAsStateWithLifecycle()
    // A property of the hardware, so it is read once rather than remembered
    // against a key that can never change â€” see [DeviceCodecs.playsDolbyAtmos],
    // which caches the codec-list walk for the life of the process.
    val dolbyAtmosSupported = DeviceCodecs.playsDolbyAtmos
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val nerdStats by AppSettings.showNerdStats.collectAsStateWithLifecycle()
    val syncSmartPlaylistsToYouTubeMusic by AppSettings.syncSmartPlaylistsToYouTubeMusic.collectAsStateWithLifecycle()
    val listenTogetherButton by AppSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val listenTogetherTab by AppSettings.showListenTogetherTab.collectAsStateWithLifecycle()
    val searchTab by AppSettings.showSearchTab.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val incognitoMode by AppSettings.incognitoMode.collectAsStateWithLifecycle()
    val karaokeMode by AppSettings.karaokeMode.collectAsStateWithLifecycle()
    val singModelStore = remember(context) { SingModelStore.get(context) }
    val backupScope = rememberCoroutineScope()
    val singModelStates by singModelStore.states.collectAsStateWithLifecycle()
    val singModelState = singModelStates[SingModelStore.Model.SING_MODEL] ?: SingModelStore.State.Missing
    // 0 = idle, 2 = downloading, 4 = failed.
    var singModelStep by remember { mutableIntStateOf(0) }
    var showSingSupportDialog by remember { mutableStateOf(false) }
    val startSingModelDownload: () -> Unit = {
        singModelStep = 2
        backupScope.launch { singModelStore.download(SingModelStore.Model.SING_MODEL) }
    }
    val enableSingAfterSupport: () -> Unit = {
        if (singModelStore.ready(SingModelStore.Model.SING_MODEL)) {
            AppSettings.setKaraokeMode(true)
        } else if (singModelStep == 0 || singModelStep == 4) {
            startSingModelDownload()
        }
    }
    val requestSingEnable: () -> Unit = {
        if (hasShownSingSupportPrompt(context)) enableSingAfterSupport()
        else showSingSupportDialog = true
    }
    LaunchedEffect(singModelStep, singModelState) {
        if (singModelStep == 2) {
            when (singModelState) {
                SingModelStore.State.Ready -> {
                    // Finishing model installation must never enable an audio
                    // effect implicitly. The user can switch Sing on explicitly
                    // after the model is ready.
                    singModelStep = 0
                }
                is SingModelStore.State.Failed -> singModelStep = 4
                else -> Unit
            }
        }
    }
    val coverSlideAnimation by AppSettings.coverSlideAnimation.collectAsStateWithLifecycle()
    val coverFluidAnimation by AppSettings.coverFluidAnimation.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val liquidGlassSupported = isGlassSupported()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val liquidFlow by AppSettings.liquidFlow.collectAsStateWithLifecycle()
    val lyricsSparkle by AppSettings.lyricsSparkle.collectAsStateWithLifecycle()
    val signatureApiEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val signatureApiUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val fullBleedArtwork by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val legacyMeshGradient by AppSettings.legacyMeshGradient.collectAsStateWithLifecycle()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val lyricStrip by AppSettings.lyricStrip.collectAsStateWithLifecycle()
    val lyricsSources by AppSettings.lyricsSources.collectAsStateWithLifecycle()
    val translationLanguage by AppSettings.translationLanguage.collectAsStateWithLifecycle()
    val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val selectedThemePackId by AppSettings.selectedThemePackId.collectAsStateWithLifecycle()
    val customThemePacks by AppSettings.customThemePacks.collectAsStateWithLifecycle()
    val themeBackgroundUri by AppSettings.themeBackgroundUri.collectAsStateWithLifecycle()
    val backgroundStyle by AppSettings.backgroundStyle.collectAsStateWithLifecycle()
    val amoledDisplayColors by AppSettings.amoledDisplayColors.collectAsStateWithLifecycle()
    val sessionId by AppSettings.audioSessionId.collectAsStateWithLifecycle()
    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val dacVolume by BitPerfectOutput.hardwareVolume.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()
    val loudnessNormalization by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val loudnessOffOnSpeaker by AppSettings.loudnessOffOnSpeaker.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val playingFormat by NerdStats.current.collectAsStateWithLifecycle()
    val playingDolbyAtmos = playingFormat?.isDolbyAtmos == true
    val cacheLimitBytes by AppSettings.audioCacheLimitBytes.collectAsStateWithLifecycle()
    val canvasCacheLimitBytes by AppSettings.canvasCacheLimitBytes.collectAsStateWithLifecycle()
    val downloadQuality by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val wifiOnlyDownloads by AppSettings.wifiOnlyDownloads.collectAsStateWithLifecycle()
    val dataSaverEnabled by AppSettings.dataSaverEnabled.collectAsStateWithLifecycle()
    val betaUpdatesEnabled by AppSettings.betaUpdatesEnabled.collectAsStateWithLifecycle()
    val automaticUpdateChecks by AppSettings.automaticUpdateChecks.collectAsStateWithLifecycle()
    val includePreReleaseUpdates by AppSettings.includePreReleaseUpdates.collectAsStateWithLifecycle()
    val downloadLikedSongs by AppSettings.downloadLikedSongs.collectAsStateWithLifecycle()
    val exportDownloads by AppSettings.exportDownloads.collectAsStateWithLifecycle()
    val autoDownloadLikedSongs by AppSettings.autoDownloadLikedSongs.collectAsStateWithLifecycle()
    val downloadFolderUri by AppSettings.downloadFolderUri.collectAsStateWithLifecycle()
    val syncDownloadedPlaylists by AppSettings.syncDownloadedPlaylists.collectAsStateWithLifecycle()
    val stopOnTaskRemoved by AppSettings.stopOnTaskRemoved.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val hideStatusBarInPlayer by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val hideSongStatus by AppSettings.hideSongStatus.collectAsStateWithLifecycle()
    val showQueueHistory by AppSettings.showQueueHistory.collectAsStateWithLifecycle()
    val hapticFeedbackEnabled by AppSettings.hapticFeedbackEnabled.collectAsStateWithLifecycle()
    val swipeToPlayNext by AppSettings.swipeToPlayNext.collectAsStateWithLifecycle()
    val dontRepeatSuggestions by AppSettings.dontRepeatSuggestions.collectAsStateWithLifecycle()
    val smartVersionAlignment by AppSettings.smartVersionAlignment.collectAsStateWithLifecycle()
    val autoMusicOnly by AppSettings.autoMusicOnly.collectAsStateWithLifecycle()
    val hideHomeBranding by AppSettings.hideHomeBranding.collectAsStateWithLifecycle()
    val catCompanionEnabled by AppSettings.catCompanionEnabled.collectAsStateWithLifecycle()
    val catCompanionSpeed by AppSettings.catCompanionSpeed.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val squareVideoCovers by AppSettings.squareVideoCovers.collectAsStateWithLifecycle()
    val stillVideoCovers by AppSettings.stillVideoCovers.collectAsStateWithLifecycle()
    val filterNonMusicAudio by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    val localMusicFolderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
    val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
    val currentDisplay = LocalView.current.display
    val supportedRefreshRates = remember(currentDisplay) {
        currentDisplay.supportedPerformanceRefreshRates()
    }
    val selectedPerformanceRefreshRate = remember(currentDisplay, performanceRefreshRate) {
        currentDisplay.resolvePerformanceRefreshRate(performanceRefreshRate)
    }

    LaunchedEffect(selectedPerformanceRefreshRate, performanceRefreshRate) {
        if (selectedPerformanceRefreshRate != performanceRefreshRate) {
            AppSettings.setPerformanceRefreshRate(selectedPerformanceRefreshRate)
        }
    }

    // Scrobbling states
    val lastfmEnabled by AppSettings.lastfmEnabled.collectAsStateWithLifecycle()
    val lastfmUsername by AppSettings.lastfmUsername.collectAsStateWithLifecycle()
    val lastfmSessionKey by AppSettings.lastfmSessionKey.collectAsStateWithLifecycle()
    val lastfmScrobbleEnabled by AppSettings.lastfmScrobbleEnabled.collectAsStateWithLifecycle()
    val lastfmNowPlayingEnabled by AppSettings.lastfmNowPlaying.collectAsStateWithLifecycle()
    val scrobbleMinDuration by AppSettings.scrobbleMinDuration.collectAsStateWithLifecycle()
    val scrobbleDelayPercent by AppSettings.scrobbleDelayPercent.collectAsStateWithLifecycle()
    val scrobbleDelaySeconds by AppSettings.scrobbleDelaySeconds.collectAsStateWithLifecycle()
    val listenBrainzEnabled by AppSettings.listenBrainzEnabled.collectAsStateWithLifecycle()
    val listenBrainzToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()
    val automaticCacheCleanup by AppSettings.automaticCacheCleanup.collectAsStateWithLifecycle()

    val replayGenres by AppSettings.replayGenres.collectAsStateWithLifecycle()
    val showTimeAwareShelf by AppSettings.showTimeAwareShelf.collectAsStateWithLifecycle()
    val hideExplicitContent by AppSettings.hideExplicitContent.collectAsStateWithLifecycle()

    // Read here so the row can say "In a party Â· ABC123" rather than making
    // somebody open the screen to find out whether they are still in one.
    val party by ListenTogether.state.collectAsStateWithLifecycle()

    // Filters the rows below â€” see [SettingsSearch]. Blank shows everything,
    // exactly as if the field weren't there.
    // Saveable so a search survives a trip into one of the pages it found.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var homeProviderMenuExpanded by remember { mutableStateOf(false) }
    val homeProvider by AppSettings.homeProvider.collectAsStateWithLifecycle()
    // What the last export or import did, shown on the row that did it rather
    // than as a toast: a backup is the one action here whose outcome nobody can
    // check by looking at the app afterwards. Held per direction, or an import's
    // result reports itself under the word "Export".
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var isExportingBackup by remember { mutableStateOf(false) }
    var isImportingBackup by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }
    var showExportBackupDialog by remember { mutableStateOf(false) }
    var showYouTubeSyncDialog by remember { mutableStateOf(false) }
    var importPreview by remember { mutableStateOf<Backup.Preview?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var storageDetailsExpanded by rememberSaveable { mutableStateOf(false) }
    // Popup konfirmasi unduh model Automix: 0 tidak tampil, 1 tanya.
    // Unduhannya berjalan di AutomixModelService dan tampil di manager unduhan.
    var automixModelStep by remember { mutableIntStateOf(0) }
    val automixDownloading by AutomixModels.downloading.collectAsStateWithLifecycle()
    val automixModelProgress by AutomixModels.progress.collectAsStateWithLifecycle()
    var automixModelsReady by remember { mutableStateOf<Boolean?>(null) }
    val startAutomixDownload: () -> Unit = {
        automixModelStep = 0
        AutomixModels.start(context)
    }
    // A stale restored Automix preference must not leave the feature enabled
    // without its verified models. Merely opening Settings is a passive check:
    // only the user's explicit ON action below may ask to download them.
    LaunchedEffect(smartFade, automixDownloading) {
        val ready = withContext(Dispatchers.IO) { AutomixModels.isReady(context) }
        automixModelsReady = ready
        if (smartFade) {
            if (!ready) {
                AppSettings.setSmartFadeEnabled(false)
                // Do not show the download confirmation during Settings entry.
                // The next explicit attempt to enable Automix opens it.
                automixModelStep = 0
            }
        }
    }
    // Batas baru yang lebih kecil dari isi cache ditahan dulu (belum disimpan) sampai user setuju.
    var pendingSongLimitBytes by remember { mutableStateOf<Long?>(null) }
    var pendingCanvasLimitBytes by remember { mutableStateOf<Long?>(null) }
    var confirmSongShrink by remember { mutableStateOf(false) }
    var confirmCanvasShrink by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(pendingSongLimitBytes) {
        if (pendingSongLimitBytes != null) {
            delay(600)
            confirmSongShrink = true
        }
    }
    androidx.compose.runtime.LaunchedEffect(pendingCanvasLimitBytes) {
        if (pendingCanvasLimitBytes != null) {
            delay(600)
            confirmCanvasShrink = true
        }
    }
    var showPerformanceWarning by remember { mutableStateOf(false) }
    var showPerformanceConfirmation by remember { mutableStateOf(false) }
    val wallpaperMutex = remember { kotlinx.coroutines.sync.Mutex() }
    var wallpaperSelectionGeneration by remember { mutableIntStateOf(0) }
    val backupTimestamps by produceState(
        initialValue = Backup.lastAutomaticBackupAt(context) to Backup.lastExternalBackupAt(context),
        context,
    ) {
        while (isActive) {
            value = Backup.lastAutomaticBackupAt(context) to Backup.lastExternalBackupAt(context)
            delay(30_000L)
        }
    }

    val batterySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        showPerformanceConfirmation = true
    }
    // Drops the persisted grant of a folder that is no longer chosen so stale
    // trees don't pile up. A tree the other folder setting still uses is kept.
    fun releaseFolderGrant(old: String, stillUsed: String) {
        if (old.isBlank() || old == stillUsed) return
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                old.toUri(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }
    val localMusicFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { folder ->
        if (folder == null) return@rememberLauncherForActivityResult
        val granted = runCatching {
            context.contentResolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }.isSuccess
        if (granted) {
            val previous = AppSettings.localMusicFolderUri.value
            AppSettings.setLocalMusicFolderUri(folder.toString())
            if (previous != folder.toString()) {
                releaseFolderGrant(previous, AppSettings.downloadFolderUri.value)
            }
        } else {
            Toast.makeText(context, "Couldn't get access to that folder", Toast.LENGTH_SHORT).show()
        }
    }
    val downloadFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { folder ->
        if (folder == null) return@rememberLauncherForActivityResult
        val granted = runCatching {
            context.contentResolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.isSuccess
        if (granted) {
            val previous = AppSettings.downloadFolderUri.value
            AppSettings.setDownloadFolderUri(folder.toString())
            // A custom folder is an exported download, so it needs this on.
            AppSettings.setExportDownloads(true)
            if (previous != folder.toString()) {
                releaseFolderGrant(previous, AppSettings.localMusicFolderUri.value)
            }
        } else {
            Toast.makeText(context, "Couldn't get access to that folder", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Both halves go through the system document picker rather than a path of
     * this app's own choosing. That is what puts the file somewhere the user can
     * actually find it â€” Drive, Files, a folder they already back up â€” and it
     * means neither direction needs a storage permission, since the grant
     * arrives with the document they picked.
     */
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { target ->
        if (target == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            isExportingBackup = true
            exportStatus = backupExportingMessage
            try {
                exportStatus = Backup.exportTo(context, target).fold(
                    onSuccess = { months ->
                        exportSucceededTemplate.replace("%1\$s", context.countOfMonths(months.months)) +
                            "\nFavorites: ${months.favorites} · History: ${months.history}" +
                            "\nPlaylists: ${months.playlists} · Smart Playlists: ${months.smartPlaylists}" +
                            "\nListener Hub: " + (months.gamification?.let { "Level ${it.level} · ${it.xp} XP · ${it.longestStreakDays} day best streak" }
                                ?: "Progress will be rebuilt from listening history") +
                            "\nSettings: ${months.settings}" +
                            if (months.timestampSaved) "" else "\n$backupExportedTimestampWarning"
                    },
                    onFailure = {
                        exportFailedTemplate.replace("%1\$s", context.backupFailureMessage(it, unknownErrorMessage))
                    },
                )
            } finally {
                isExportingBackup = false
            }
        }
    }
    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            isImportingBackup = true
            importStatus = backupCheckingFileMessage
            try {
                Backup.preview(context, source).fold(
                    onSuccess = { preview ->
                        pendingImportUri = source
                        importPreview = preview
                        importStatus = null
                    },
                    onFailure = {
                        importStatus = importFailedTemplate.replace("%1\$s", context.backupFailureMessage(it, unknownErrorMessage))
                    },
                )
            } finally {
                isImportingBackup = false
            }
        }
    }
    val themeBackgroundPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { imageUri ->
        if (imageUri != null) {
            val generation = ++wallpaperSelectionGeneration
            backupScope.launch {
                wallpaperMutex.lock()
                try {
                    var storedFile: java.io.File? = null
                    try {
                        val resolver = context.contentResolver
                        val persistable = runCatching {
                            resolver.takePersistableUriPermission(
                                imageUri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION,
                            )
                        }.isSuccess
                        try {
                            val wallpaperDirectory = java.io.File(context.noBackupFilesDir, "theme-backgrounds")
                            withContext(Dispatchers.IO) {
                                val input = resolver.openInputStream(imageUri)
                                    ?: error("Unable to open the selected image")
                                // Copy once into a bounded staging file, then
                                // inspect that exact file. This avoids relying
                                // on provider reopen/mark/reset semantics.
                                val saved = try {
                                    com.music.audify.data.settings.ThemeBackgroundStorage
                                        .copyToPrivateStorage(input, wallpaperDirectory)
                                } catch (failure: Throwable) {
                                    runCatching { input.close() }
                                    throw failure
                                }
                                // Assign before any dispatcher hand-off so the
                                // outer cancellation handler can always clean it.
                                storedFile = saved
                                val bounds = android.graphics.BitmapFactory.Options().apply {
                                    inJustDecodeBounds = true
                                }
                                try {
                                    android.graphics.BitmapFactory.decodeFile(saved.absolutePath, bounds)
                                    com.music.audify.data.settings.ThemeBackgroundStorage
                                        .validateImageDimensions(bounds.outWidth, bounds.outHeight)
                                    saved
                                } catch (failure: Throwable) {
                                    com.music.audify.data.settings.ThemeBackgroundStorage.removeIfOwned(
                                        saved,
                                        wallpaperDirectory,
                                    )
                                    storedFile = null
                                    throw failure
                                }
                            }
                        } finally {
                            if (persistable) runCatching {
                                resolver.releasePersistableUriPermission(
                                    imageUri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                )
                            }
                        }
                        val savedFile = checkNotNull(storedFile)
                        if (generation == wallpaperSelectionGeneration) {
                            val previousUri = AppSettings.themeBackgroundUri.value
                            AppSettings.setThemeBackgroundUri(savedFile.toUri().toString())
                            if (!previousUri.isNullOrBlank() && previousUri != savedFile.toUri().toString()) {
                                releaseThemeBackground(context, previousUri)
                            }
                        } else {
                            com.music.audify.data.settings.ThemeBackgroundStorage.removeIfOwned(
                                savedFile,
                                java.io.File(context.noBackupFilesDir, "theme-backgrounds"),
                            )
                        }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        storedFile?.let {
                            com.music.audify.data.settings.ThemeBackgroundStorage.removeIfOwned(
                                it,
                                java.io.File(context.noBackupFilesDir, "theme-backgrounds"),
                            )
                        }
                        throw cancelled
                    } catch (failure: Throwable) {
                        Toast.makeText(
                            context,
                            failure.message ?: "Couldn't save that image",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                } finally {
                    wallpaperMutex.unlock()
                }
            }
        }
    }
    var themeToExport by remember { mutableStateOf<ThemePack?>(null) }
    val themeExportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { target ->
        val pack = themeToExport
        themeToExport = null
        if (target != null && pack != null) {
            runCatching {
                context.contentResolver.openOutputStream(target)?.bufferedWriter()?.use {
                    it.write(ThemePacks.encode(pack))
                } ?: error("Unable to write theme file")
            }.onFailure {
                Toast.makeText(context, it.message ?: "Could not export theme", Toast.LENGTH_LONG).show()
            }
        }
    }
    var feedbackKind by rememberSaveable { mutableStateOf("bug") }
    var showFeedbackDialog by rememberSaveable { mutableStateOf(false) }
    var showListenBrainzTokenDialog by remember { mutableStateOf(false) }
    var showLastfmLoginDialog by remember { mutableStateOf(false) }
    val scrobbleScope = rememberCoroutineScope()

    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }
    val latestRelease by AppUpdateChecker.latestRelease.collectAsStateWithLifecycle()
    val updateChecking by AppUpdateChecker.checking.collectAsStateWithLifecycle()
    val updateDownload by AppUpdateChecker.download.collectAsStateWithLifecycle()
    LaunchedEffect(section) {
        if (section == SettingsCategory.UPDATES && latestRelease == null) {
            AppUpdateChecker.check(betaUpdatesEnabled)
        }
    }

    // Made fresh on every pass rather than remembered: it tallies the rows
    // that answered to the query, and that tally has to start from zero each
    // time the query changes.
    //
    // A category page shows all of its rows, so it searches for nothing. The
    // main page searches every category at once: typed into, it lays out the
    // rows that answer from all of them, as the single page Settings once was.
    val search = SettingsSearch(if (section == null) searchQuery else "", inPage = section != null)
    val searching = section == null && searchQuery.isNotBlank()
    fun shows(category: SettingsCategory) = section == category ||
        (section == SettingsCategory.MISCELLANEOUS && category == SettingsCategory.CONTENT) || searching

    // What is left after a keystroke is a different list, and the offset the
    // last one was scrolled to means nothing in it.
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    // Scroll offsets change on every frame. Only the scrollability boundary matters
    // here, so derive the boolean and avoid recomposing the entire settings tree
    // while the user is dragging through the long page.
    val settingsCanScroll by remember(scrollState) {
        androidx.compose.runtime.derivedStateOf {
            scrollState.canScrollForward || scrollState.canScrollBackward
        }
    }
    var isFirstSearchComposition by remember { mutableStateOf(true) }
    LaunchedEffect(searchQuery) {
        if (isFirstSearchComposition) {
            // Skip the initial composition â€” on Activity recreation, and on
            // coming back from a page opened here: rememberSaveable already
            // restored the scroll position and the query it belongs to.
            isFirstSearchComposition = false
        } else {
            isFirstSearchComposition = false
            scrollState.scrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // Keep settings readable on tablets/foldables while remaining edge-to-edge
            // on phones; the full-width outer slot centers this capped content.
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = 720.dp)
            // A page that fits has nothing to scroll, so it takes no drag at all:
            // otherwise the rubber band pulls it off its place for no reason.
            .verticalScroll(
                scrollState,
                enabled = settingsCanScroll,
            )
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(section?.title ?: R.string.settings))
        if (section == null) {
            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSubmit = {},
                placeholder = stringResource(R.string.settings_search_hint),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                // The recipe the playlist pills wear: a light fill, the glass rim
                // the floating bars have, and a bright edge. Tinted from the
                // theme's own text colour so it reads on a light page too.
                chrome = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                .liquidGlassRim(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
            )

            SearchableSettingsGroup(search, header = null) {
                row("Home catalogue", "music catalogue", "spotify", "youtube", "home", "feed", "source") {
                    Box(Modifier.fillMaxWidth()) {
                        SettingsRow(
                            iconPainter = composePainterResource(
                                if (homeProvider == HomeProvider.SPOTIFY) Res.drawable.spotify_logo
                                else Res.drawable.youtube_music_logo,
                            ),
                            title = "Home catalogue",
                            subtitle = if (homeProvider == HomeProvider.SPOTIFY) {
                                "Spotify · Home catalogue and feed"
                            } else {
                                "YouTube Music · Home catalogue and feed"
                            },
                            onClick = { homeProviderMenuExpanded = true },
                        )
                        DropdownMenu(
                            expanded = homeProviderMenuExpanded,
                            onDismissRequest = { homeProviderMenuExpanded = false },
                            modifier = Modifier.width(260.dp),
                        ) {
                            DropdownMenuItem(
                                text = { Text("YouTube Music") },
                                leadingIcon = {
                                    Image(
                                        painter = composePainterResource(Res.drawable.youtube_music_logo),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        contentScale = ContentScale.Fit,
                                    )
                                },
                                trailingIcon = if (homeProvider == HomeProvider.YOUTUBE) {
                                    { Icon(Icons.Rounded.Check, contentDescription = "Selected") }
                                } else null,
                                onClick = {
                                    homeProviderMenuExpanded = false
                                    if (homeProvider != HomeProvider.YOUTUBE) {
                                        AppSettings.setHomeProvider(HomeProvider.YOUTUBE)
                                        onHomeProviderChanged()
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Spotify") },
                                leadingIcon = {
                                    Image(
                                        painter = composePainterResource(Res.drawable.spotify_logo),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        contentScale = ContentScale.Fit,
                                    )
                                },
                                trailingIcon = if (homeProvider == HomeProvider.SPOTIFY) {
                                    { Icon(Icons.Rounded.Check, contentDescription = "Selected") }
                                } else null,
                                onClick = {
                                    homeProviderMenuExpanded = false
                                    if (homeProvider != HomeProvider.SPOTIFY) {
                                        AppSettings.setHomeProvider(HomeProvider.SPOTIFY)
                                        onHomeProviderChanged()
                                    }
                                },
                            )
                        }
                    }
                }
                val accountTitle = stringResource(R.string.account_integrations)
                // What the row opens is the scrobbling screen, so the services it
                // signs into are worth typing at this field even though none of
                // them is named on the row itself.
                row(accountTitle, "scrobbling", "last.fm", "listenbrainz") {
                    SettingsRow(
                        icon = SfIcons.Person,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = accountTitle,
                        subtitle = account?.email?.takeIf { it.isNotBlank() }
                            ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                        onClick = onAccountScrobbling,
                    )
                }
                // Sits with the account rather than with Playback: a party is up to
                // five signed-in people, and being signed in is the whole of what
                // the row needs before it will do anything.
                val listenTogetherTitle = stringResource(R.string.listen_together)
                row(listenTogetherTitle, "jam", "party", "sync", "friends") {
                    SettingsRow(
                        icon = SfIcons.Groups,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = listenTogetherTitle,
                        subtitle = party.code?.let {
                            stringResource(R.string.listen_together_in_party, it)
                        } ?: stringResource(R.string.listen_together_subtitle),
                        badge = party.members.size.takeIf { party.inParty && it > 1 }?.toString(),
                        onClick = onListenTogether,
                    )
                }
            }

            // The row that used to sit at the top of this group was called
            // "Lossless / HQ Audio" and toggled `SourceRegistry.setModuleEnabled` â€”
            // it switched the *module source* on and off, not lossless. Sources
            // above lists that as the module's own row now. Lossless itself is no
            // longer a setting at all â€” see
            // [SourceResolver.requestForNow][com.music.audify.data.sources.SourceResolver.requestForNow].
            SearchableSettingsGroup(search, header = stringResource(R.string.audio_quality)) {
                val sourceTitle = stringResource(R.string.source)
                val sourceSubtitle = stringResource(R.string.sources_subtitle)
                row(sourceTitle, sourceSubtitle, "addon", "lossless") {
                    SettingsRow(
                        icon = SfIcons.Extension,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = sourceTitle,
                        subtitle = sourceSubtitle,
                        onClick = onSources,
                    )
                }
                // One line on purpose: it qualifies the row above rather than
                // being a setting of its own, so it reads as part of Sources.
                val directSourceTitle = stringResource(R.string.direct_source_stream)
                // Drawn like the animated-cover cellular line: no icon, no divider.
                row(directSourceTitle, "addon", "direct", "prefetch", "read-ahead", divided = false) {
                    // Off for the length of a party: holding every fetch until a
                    // track is about to play would leave this phone behind the
                    // others at each sync â€” see [DirectSourceGate.isActive].
                    SettingsSubRow(
                        title = directSourceTitle,
                        checked = directSourceStream && !party.inParty,
                        onCheckedChange = AppSettings::setDirectSourceStream,
                        subtitle = stringResource(R.string.direct_source_stream_in_party).takeIf { party.inParty },
                        enabled = !party.inParty,
                    )
                }
                val onWifiTitle = stringResource(R.string.on_wifi)
                row(onWifiTitle, "wi-fi", "streaming quality") {
                    SettingsRow(
                        icon = SfIcons.Wifi,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = onWifiTitle,
                        badge = stringResource(R.string.in_use).takeIf { metered == false },
                        value = wifiQuality.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_WIFI) },
                    )
                }
                val onMobileDataTitle = stringResource(R.string.on_mobile_data)
                row(onMobileDataTitle, "cellular", "streaming quality") {
                    SettingsRow(
                        icon = SfIcons.SignalCellularAlt,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = onMobileDataTitle,
                        badge = stringResource(R.string.in_use).takeIf { metered == true },
                        value = cellularQuality.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_QUALITY_CELLULAR) },
                    )
                }
                // Sits with the quality ceilings rather than with Playback: it
                // decides which version of a track gets fetched, the same question
                // the two rows above answer, and not how one is played back.
                //
                // Greyed rather than hidden where the device can't decode E-AC-3.
                // A missing row reads as a feature the app doesn't have; a disabled
                // one with a reason under it is the difference between "Audify
                // has no Atmos" and "this phone has no Dolby decoder", and only the
                // second is true. The stored preference is left untouched either
                // way â€” see [AppSettings.dolbyAtmos].
                val dolbyAtmosTitle = stringResource(R.string.dolby_atmos)
                row(dolbyAtmosTitle, "surround", "e-ac-3") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SettingsRow(
                            iconPainter = painterResource(R.drawable.ic_dolby_atmos),
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = dolbyAtmosTitle,
                            subtitle = stringResource(
                                if (dolbyAtmosSupported) {
                                    R.string.dolby_atmos_subtitle
                                } else {
                                    R.string.dolby_atmos_unavailable
                                },
                            ),
                            enabled = dolbyAtmosSupported,
                            trailing = {
                                IosSwitch(
                                    checked = dolbyAtmos && dolbyAtmosSupported,
                                    onCheckedChange = AppSettings::setDolbyAtmos,
                                    enabled = dolbyAtmosSupported,
                                )
                            },
                            onClick = { AppSettings.setDolbyAtmos(!dolbyAtmos) },
                        )
                    }
                }
            }

            // The categories, each a page of its own â€” until there is a query,
            // when their rows answer here instead (below).
            if (!searching) {
                SettingsCategoryList(onOpen = onOpenSection)
            }
        }

        // Its own group rather than rows bolted onto the two above, because a
        // download is not a third kind of connection. The ceilings answer "what
        // does this minute cost"; these answer "what am I keeping, and when may
        // it be fetched" â€” and those two questions only make sense read
        // together, which is what puts them side by side here.
        if (shows(SettingsCategory.DOWNLOADS)) SearchableSettingsGroup(
            search,
            header = stringResource(R.string.downloads),
            rowDivider = {
                HorizontalDivider(
                    // Align the rule with the row labels, not the card edge or
                    // the leading icons. A quiet full-pixel rule reads as a
                    // deliberate list separator instead of a stray hairline.
                    modifier = Modifier.padding(start = 40.dp, end = 16.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                )
            },
        ) {
            val downloadQualityTitle = stringResource(R.string.download_quality)
            row(downloadQualityTitle, "offline", "lossless") {
                SettingsRow(
                    icon = SfIcons.Download,
                    title = downloadQualityTitle,
                    subtitle = stringResource(R.string.download_quality_subtitle, downloadQuality.perTrack),
                    value = downloadQuality.localizedLabel(),
                    onClick = { onOpenChoice(SettingsChoiceKind.DOWNLOAD_QUALITY) },
                )
            }
            // Reads as part of Download quality above it, not as a setting
            // of its own â€” same treatment as Play animated cover over
            // cellular gets under Animated cover art.
            val downloadWifiOnlyTitle = stringResource(R.string.download_wifi_only)
            row(downloadWifiOnlyTitle, "wi-fi", "cellular") {
                SettingsRow(
                    icon = Icons.Rounded.Wifi,
                    title = downloadWifiOnlyTitle,
                    badge = stringResource(R.string.blocking).takeIf { wifiOnlyDownloads && metered == true },
                    trailing = {
                        IosSwitch(checked = wifiOnlyDownloads, onCheckedChange = AppSettings::setWifiOnlyDownloads)
                    },
                    onClick = { AppSettings.setWifiOnlyDownloads(!wifiOnlyDownloads) },
                )
            }
            val downloadLikedTitle = stringResource(R.string.download_liked_songs)
            row(downloadLikedTitle, "liked music", "offline", "automatic") {
                val keepLikedSongsDownloaded = downloadLikedSongs || autoDownloadLikedSongs
                val setKeepLikedSongsDownloaded: (Boolean) -> Unit = { enabled ->
                    // One user-facing control owns both paths: keep the full
                    // Liked Music collection in sync and immediately enqueue
                    // tracks liked from playback.
                    AppSettings.setDownloadLikedSongs(enabled)
                    AppSettings.setAutoDownloadLikedSongs(enabled)
                }
                SettingsRow(
                    icon = SfIcons.LibraryMusic,
                    title = downloadLikedTitle,
                    subtitle = stringResource(R.string.download_liked_songs_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = keepLikedSongsDownloaded,
                            onCheckedChange = setKeepLikedSongsDownloaded,
                        )
                    },
                    onClick = { setKeepLikedSongsDownloaded(!keepLikedSongsDownloaded) },
                )
            }
            val exportDownloadsTitle = stringResource(R.string.export_compatible_downloads)
            row(exportDownloadsTitle, "music folder") {
                SettingsRow(
                    icon = Icons.Rounded.FileDownload,
                    title = exportDownloadsTitle,
                    subtitle = (LocalMediaRepository.selectedFolderLabel(downloadFolderUri) ?: "Music/Audify")
                        .takeIf { exportDownloads },
                    trailing = {
                        IosSwitch(checked = exportDownloads, onCheckedChange = AppSettings::setExportDownloads)
                    },
                    onClick = { AppSettings.setExportDownloads(!exportDownloads) },
                )
            }
            val downloadFolderTitle = "Download folder"
            row(downloadFolderTitle, "folder", "location", "music folder") {
                SettingsRow(
                    icon = SfIcons.Folder,
                    title = downloadFolderTitle,
                    subtitle = LocalMediaRepository.selectedFolderLabel(downloadFolderUri)?.let { label ->
                        if (exportDownloads) label else "$label Â· export is off"
                    } ?: "Default",
                    onClick = {
                        downloadFolderPicker.launch(downloadFolderUri.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    },
                )
            }
            if (downloadFolderUri.isNotBlank()) {
                val useDefaultDownloadFolderTitle = "Use default download folder"
                row(useDefaultDownloadFolderTitle, "folder") {
                    SettingsRow(
                        icon = SfIcons.Folder,
                        title = useDefaultDownloadFolderTitle,
                        subtitle = "Music/Audify",
                        onClick = {
                            releaseFolderGrant(downloadFolderUri, AppSettings.localMusicFolderUri.value)
                            AppSettings.setDownloadFolderUri("")
                        },
                    )
                }
            }
            val syncPlaylistsTitle = stringResource(R.string.sync_downloaded_playlists)
            row(syncPlaylistsTitle, "playlist", "new songs", "background", "automatic") {
                SettingsRow(
                    icon = Icons.Rounded.PlaylistPlay,
                    title = syncPlaylistsTitle,
                    subtitle = stringResource(R.string.sync_downloaded_playlists_subtitle),
                    trailing = {
                        IosSwitch(checked = syncDownloadedPlaylists, onCheckedChange = AppSettings::setSyncDownloadedPlaylists)
                    },
                    onClick = { AppSettings.setSyncDownloadedPlaylists(!syncDownloadedPlaylists) },
                )
            }
        }

        if (shows(SettingsCategory.PLAYBACK)) SearchableSettingsGroup(
            search,
            header = stringResource(R.string.playback),
            footer = stringResource(R.string.bit_perfect_bypassed_footer).takeIf { bitPerfectReady },
        ) {
            row("Data Saver", "mobile data", "network", "streaming", "lyrics", "prefetch", "background sync") {
                SettingsRow(
                    icon = SfIcons.SignalCellularAlt,
                    title = "Data Saver",
                    subtitle = when {
                        !dataSaverEnabled -> "Reduce streaming quality, artwork, video resolution and background network activity across the app."
                        else -> "Active · Low audio quality, lighter artwork, lower video resolution and reduced background requests. Your saved settings return when switched off."
                    },
                    badge = "Active app-wide".takeIf { dataSaverEnabled },
                    trailing = {
                        IosSwitch(checked = dataSaverEnabled, onCheckedChange = AppSettings::setDataSaverEnabled)
                    },
                    onClick = { AppSettings.setDataSaverEnabled(!dataSaverEnabled) },
                )
            }
            val outputPrecisionTitle = stringResource(R.string.output_precision)
            row(outputPrecisionTitle, "pcm", "bit depth", "sample rate", "dac") {
                SettingsRow(
                    icon = SfIcons.GraphicEq,
                    title = outputPrecisionTitle,
                    subtitle = buildString {
                        append(outputStatus.sink)
                        append(" Â· ")
                        append(outputStatus.deviceName)
                        (outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())
                            ?.let { append(" Â· ${it / 1000.0} kHz") }
                        append(" Â· ")
                        append(AudioOutputStatus.encodingLabel(outputStatus))
                    },
                )
                ClassicSegmentedControl(
                    options = OutputPcmMode.entries.map(OutputPcmMode::label),
                    selectedIndex = OutputPcmMode.entries.indexOf(outputPcmMode),
                    onSelect = { AppSettings.setOutputPcmMode(OutputPcmMode.entries[it]) },
                    modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 16.dp),
                )
            }
            val preferUsbDacTitle = stringResource(R.string.prefer_usb_dac)
            row(preferUsbDacTitle, "headphone", "output") {
                SettingsSubRow(
                    title = preferUsbDacTitle,
                    checked = preferUsbDac,
                    onCheckedChange = AppSettings::setPreferUsbDac,
                    badge = stringResource(R.string.connected).takeIf { outputStatus.isUsb },
                )
            }
            val bitPerfectTitle = stringResource(R.string.bit_perfect_output)
            row(bitPerfectTitle, "usb", "dac", "exclusive", "hi-res", "bitperfect") {
                // The mode and the device it names can both be long, so they
                // go under the title rather than beside it, where they left
                // the title and status no room.
                SettingsRow(
                    icon = SfIcons.Usb,
                    title = bitPerfectTitle,
                    subtitleContent = {
                        Column {
                            Text(
                                text = bitPerfectSubtitle(bitPerfectMode, bitPerfectStatus),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = bitPerfectMode.localizedLabel(),
                                modifier = Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    onClick = { onOpenChoice(SettingsChoiceKind.BIT_PERFECT) },
                )
            }
            // The DAC's own attenuator: the only volume direct USB has, since
            // nothing upstream may scale a sample. It and the row after it
            // belong to Bit-perfect output, so neither is divided from it.
            dacVolume?.let { volume ->
                val dacVolumeTitle = stringResource(R.string.dac_volume)
                row(dacVolumeTitle, "volume", "usb", "dac", divided = false) {
                    SliderRow(
                        icon = SfIcons.VolumeUp,
                        title = dacVolumeTitle,
                        subtitle = stringResource(R.string.dac_volume_subtitle),
                        value = "%.1f dB".format(volume.currentDb),
                        sliderValue = volume.currentDb.toFloat(),
                        onSliderValue = { BitPerfectOutput.setHardwareVolume(it.toDouble()) },
                        valueRange = volume.minDb.toFloat()..volume.maxDb.toFloat(),
                        steps = 0,
                    )
                }
            }
            if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                val fixedVolumeTitle = stringResource(R.string.usb_allow_fixed_volume)
                row(fixedVolumeTitle, "volume", "usb", "dac", divided = false) {
                    SettingsSubRow(
                        title = fixedVolumeTitle,
                        subtitle = stringResource(R.string.usb_allow_fixed_volume_subtitle),
                        checked = usbAllowFixedVolume,
                        onCheckedChange = { on ->
                            if (on) onConfirmFixedVolume() else AppSettings.setUsbAllowFixedVolume(false)
                        },
                    )
                }
            }
            if (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isSupported) {
                val convertTitle = stringResource(R.string.convert_for_limited_dac)
                row(convertTitle, "convert", "resample", "usb", "dac", "bitperfect", divided = false) {
                    SettingsSubRow(
                        title = convertTitle,
                        subtitle = stringResource(R.string.convert_for_limited_dac_subtitle),
                        checked = convertForLimitedDac,
                        onCheckedChange = AppSettings::setConvertForLimitedDac,
                    )
                }
            }
            val loudnessTitle = stringResource(R.string.loudness_normalization)
            row(loudnessTitle, "loudness", "volume", "normalize", "replaygain", "lufs") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.VolumeUp,
                        title = loudnessTitle,
                        subtitle = stringResource(R.string.loudness_normalization_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = loudnessNormalization,
                                onCheckedChange = AppSettings::setLoudnessNormalization,
                            )
                        },
                        onClick = { AppSettings.setLoudnessNormalization(!loudnessNormalization) },
                    )
                }
            }
            val loudnessSpeakerTitle = stringResource(R.string.loudness_off_on_speaker)
            row(loudnessSpeakerTitle, "loudness", "speaker", "normalize") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsSubRow(
                        title = loudnessSpeakerTitle,
                        checked = loudnessOffOnSpeaker,
                        onCheckedChange = AppSettings::setLoudnessOffOnSpeaker,
                    )
                }
            }
            val crossfadeTitle = stringResource(R.string.crossfade)
            row(crossfadeTitle, "fade", "gapless") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SliderRow(
                        icon = SfIcons.Waves,
                        title = crossfadeTitle,
                        subtitle = if (smartFade) "Fallback length when Automix cannot analyse a track." else stringResource(R.string.crossfade_subtitle),
                        value = if (crossfade == 0) stringResource(R.string.off) else "${crossfade}s",
                        sliderValue = crossfade.toFloat(),
                        onSliderValue = { AppSettings.setCrossfadeSeconds(it.roundToInt()) },
                        valueRange = 0f..12f,
                        steps = 11,
                    )
                }
            }
            val crossfadeOnSkipTitle = stringResource(R.string.crossfade_on_skip)
            row(crossfadeOnSkipTitle, "crossfade", "skip", "next", "previous", "cover") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Waves,
                        title = crossfadeOnSkipTitle,
                        subtitle = stringResource(R.string.crossfade_on_skip_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = crossfadeOnSkip,
                                onCheckedChange = AppSettings::setCrossfadeOnSkip,
                            )
                        },
                        onClick = { AppSettings.setCrossfadeOnSkip(!crossfadeOnSkip) },
                    )
                }
            }
            val toggleAutomix: (Boolean) -> Unit = { on ->
                when {
                    !on && automixDownloading -> AutomixModels.cancel()
                    !on -> AppSettings.setSmartFadeEnabled(false)
                    automixDownloading -> Unit
                    AutomixModels.isReady(context) -> AppSettings.setSmartFadeEnabled(true)
                    else -> automixModelStep = 1
                }
            }
            val automixTitle = stringResource(R.string.automix)
            row(automixTitle, "crossfade", "smart fade", "mix") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = automixTitle,
                        subtitle = when {
                            automixDownloading -> stringResource(R.string.automix_downloading_models, automixModelProgress)
                            automixModelsReady == true && smartFade -> stringResource(R.string.automix_on_models_verified)
                            automixModelsReady == true -> stringResource(R.string.automix_off_models_verified)
                            automixModelsReady == false -> stringResource(R.string.automix_off_models_need_download)
                            smartFade -> stringResource(R.string.automix_enabled_subtitle)
                            else -> stringResource(R.string.automix_disabled_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = smartFade || automixDownloading,
                                onCheckedChange = { on -> toggleAutomix(on) },
                            )
                        },
                        onClick = { toggleAutomix(!(smartFade || automixDownloading)) },
                    )
                }
            }
            val automixPerformanceTitle = stringResource(R.string.automix_performance)
            row(automixPerformanceTitle, "cpu", "battery") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Tune,
                        title = automixPerformanceTitle,
                        subtitle = stringResource(R.string.automix_performance_subtitle),
                        value = automixPerformance.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUTOMIX_PERFORMANCE) },
                    )
                }
            }
            val skipSilenceTitle = stringResource(R.string.skip_silence)
            row(skipSilenceTitle, "silence") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.VolumeOff,
                        title = skipSilenceTitle,
                        // Silence skipping is Media3's own processor, and
                        // `DefaultAudioSink.configure` appends that processor list
                        // only on its 16-bit branch â€” the float branch gets the
                        // format converter and nothing else. So on a float track
                        // this switch really does nothing, and the row says so
                        // rather than letting someone toggle it and wonder. The
                        // equaliser is unaffected: it runs upstream of that sink.
                        subtitle = if (outputStatus.actualEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            stringResource(R.string.skip_silence_float_subtitle)
                        } else {
                            stringResource(R.string.skip_silence_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = skipSilence,
                                onCheckedChange = AppSettings::setSkipSilence,
                            )
                        },
                        onClick = { AppSettings.setSkipSilence(!skipSilence) },
                    )
                }
            }
            val pauseOnMuteTitle = "Pause on mute"
            row(pauseOnMuteTitle, "mute", "volume zero", "pause") {
                SettingsRow(
                    icon = SfIcons.VolumeOff,
                    title = pauseOnMuteTitle,
                    subtitle = "Pause playback when device media volume is turned all the way down.",
                    trailing = { IosSwitch(checked = pauseOnMute, onCheckedChange = AppSettings::setPauseOnMute) },
                    onClick = { AppSettings.setPauseOnMute(!pauseOnMute) },
                )
            }
            val resumeBluetoothTitle = "Resume on Bluetooth reconnect"
            row(resumeBluetoothTitle, "bluetooth", "headphones", "reconnect") {
                SettingsRow(
                    icon = SfIcons.Bluetooth,
                    title = resumeBluetoothTitle,
                    subtitle = "Resume only when Bluetooth reconnects after headphones disconnect unexpectedly.",
                    trailing = { IosSwitch(checked = resumeOnBluetooth, onCheckedChange = AppSettings::setResumeOnBluetooth) },
                    onClick = { AppSettings.setResumeOnBluetooth(!resumeOnBluetooth) },
                )
            }
            val spatialAudioTitle = stringResource(R.string.spatial_audio)
            row(spatialAudioTitle, "surround", "3d") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.SurroundSound,
                        title = spatialAudioTitle,
                        // Widening a JOC stream would fight the object-based mix
                        // Dolby has already spatialized, so the service holds this
                        // off for the duration of an Atmos track â€” see
                        // `PlaybackService.applySpatialAudioEnabled`. Said on the
                        // row because the switch stays where the listener left it,
                        // and a switch reading "on" over an effect that is not
                        // running is the same silent lie the equaliser screen used
                        // to tell.
                        subtitle = if (playingDolbyAtmos) {
                            stringResource(R.string.spatial_audio_atmos_subtitle)
                        } else {
                            stringResource(R.string.spatial_audio_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = spatialAudio,
                                onCheckedChange = AppSettings::setSpatialAudio,
                            )
                        },
                        onClick = { AppSettings.setSpatialAudio(!spatialAudio) },
                    )
                }
            }
            // The system panel is not listed here as well. A device with a
            // Dolby or Dirac panel has something Audify cannot reproduce and
            // keeps its row â€” but one level in, at the foot of the equaliser
            // screen, rather than as a second equaliser entry alongside ours.
            val equalizerTitle = stringResource(R.string.equalizer)
            row(equalizerTitle, "eq", "bass", "treble") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Tune,
                        title = equalizerTitle,
                        subtitle = stringResource(R.string.equalizer_subtitle),
                        onClick = onEqualizer,
                    )
                }
            }
            val karaokeTitle = "Sing (Beta)"
            row(karaokeTitle, "karaoke", "sing", "spleeter ai", "remove vocals") {
                SettingsRow(
                    icon = SfIcons.MusicNote,
                    title = karaokeTitle,
                    subtitle = when {
                        singModelStep == 2 -> "Downloading AI model · ${((singModelState as? SingModelStore.State.Downloading)?.fraction?.times(100f)?.toInt() ?: 0)}%"
                        karaokeMode -> "Vocal reduction is on · Beta"
                        singModelState is SingModelStore.State.Ready -> "Model ready · Switch on to use Sing"
                        else -> "Optional on-device AI vocal separation"
                    },
                    trailing = {
                        IosSwitch(
                            checked = karaokeMode || singModelStep == 2,
                            enabled = singModelStep != 2,
                            onCheckedChange = { enabled ->
                                if (!enabled) AppSettings.setKaraokeMode(false) else requestSingEnable()
                            },
                        )
                    },
                    onClick = {
                        if (singModelStep == 2) return@SettingsRow
                        if (karaokeMode) AppSettings.setKaraokeMode(false) else requestSingEnable()
                    },
                )
            }
        }

        if (shows(SettingsCategory.CONTENT)) SearchableSettingsGroup(search, header = stringResource(R.string.content_feed)) {
            val audioFirstTitle = stringResource(R.string.auto_music_only)
            row(audioFirstTitle, "video", "audio", "music video", "convert", "autoplay") {
                SettingsRow(
                    icon = SfIcons.MusicNote,
                    title = audioFirstTitle,
                    subtitle = stringResource(R.string.auto_music_only_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = autoMusicOnly,
                            onCheckedChange = AppSettings::setAutoMusicOnly,
                        )
                    },
                    onClick = { AppSettings.setAutoMusicOnly(!autoMusicOnly) },
                )
            }
            val hideExplicitTitle = "Hide explicit content"
            row(hideExplicitTitle, "explicit", "content filter", "clean") {
                SettingsRow(
                    icon = SfIcons.FilterAlt,
                    title = hideExplicitTitle,
                    subtitle = "Hide tracks and catalogue items positively marked explicit. Unmarked items remain visible.",
                    trailing = { IosSwitch(checked = hideExplicitContent, onCheckedChange = AppSettings::setHideExplicitContent) },
                    onClick = { AppSettings.setHideExplicitContent(!hideExplicitContent) },
                )
            }
            val timeAwareTitle = "Time-aware discovery"
            row(timeAwareTitle, "discovery", "time of day", "morning", "evening") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = timeAwareTitle,
                    subtitle = "Adapt the discovery shelf to the time of day.",
                    trailing = { IosSwitch(checked = showTimeAwareShelf, onCheckedChange = AppSettings::setShowTimeAwareShelf) },
                    onClick = { AppSettings.setShowTimeAwareShelf(!showTimeAwareShelf) },
                )
            }
            val hideHomeVideosTitle = stringResource(R.string.hide_home_videos)
            row(hideHomeVideosTitle, "video", "music video", "home", "feed") {
                SettingsRow(
                    icon = SfIcons.Video,
                    title = hideHomeVideosTitle,
                    subtitle = stringResource(R.string.hide_home_videos_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideHomeVideos,
                            onCheckedChange = AppSettings::setHideHomeVideos,
                        )
                    },
                    onClick = { AppSettings.setHideHomeVideos(!hideHomeVideos) },
                )
            }
            val hideHomeBrandingTitle = stringResource(R.string.hide_home_branding)
            row(hideHomeBrandingTitle, "logo", "wordmark", "branding", "home", "title", "minimal") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideHomeBrandingTitle,
                    subtitle = stringResource(R.string.hide_home_branding_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideHomeBranding,
                            onCheckedChange = AppSettings::setHideHomeBranding,
                        )
                    },
                    onClick = { AppSettings.setHideHomeBranding(!hideHomeBranding) },
                )
            }
            val customizeHomeTitle = stringResource(R.string.customize_home)
            row(customizeHomeTitle, "layout", "order", "arrange", "reorder", "rows", "home", "feed") {
                SettingsRow(
                    icon = SfIcons.PlaylistPlay,
                    title = customizeHomeTitle,
                    subtitle = stringResource(R.string.customize_home_subtitle),
                    onClick = onCustomizeHome,
                )
            }
            val squareVideoCoversTitle = stringResource(R.string.square_video_covers)
            row(squareVideoCoversTitle, "video", "thumbnail", "cover", "artwork", "square", "player") {
                SettingsRow(
                    icon = SfIcons.Album,
                    title = squareVideoCoversTitle,
                    subtitle = stringResource(R.string.square_video_covers_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = squareVideoCovers,
                            onCheckedChange = AppSettings::setSquareVideoCovers,
                        )
                    },
                    onClick = { AppSettings.setSquareVideoCovers(!squareVideoCovers) },
                )
            }
            val stillVideoCoversTitle = stringResource(R.string.still_video_covers)
            row(stillVideoCoversTitle, "video", "cover", "thumbnail", "artwork", "player", "still") {
                SettingsRow(
                    icon = SfIcons.Video,
                    title = stillVideoCoversTitle,
                    subtitle = stringResource(R.string.still_video_covers_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = stillVideoCovers,
                            onCheckedChange = AppSettings::setStillVideoCovers,
                        )
                    },
                    onClick = { AppSettings.setStillVideoCovers(!stillVideoCovers) },
                )
            }
        }

        if (shows(SettingsCategory.APPEARANCE)) SearchableSettingsGroup(search, header = stringResource(R.string.appearance)) {
            row("Neko", "pixel cat", "cat", "companion", "pet", "mascot", "animation", "beta") {
                Column {
                    SettingsRow(
                        icon = Icons.Rounded.Pets,
                        title = "Neko (Beta)",
                        subtitle = "A roaming companion that reacts to touch and playback",
                        trailing = {
                            IosSwitch(
                                checked = catCompanionEnabled,
                                onCheckedChange = AppSettings::setCatCompanionEnabled,
                            )
                        },
                        onClick = { AppSettings.setCatCompanionEnabled(!catCompanionEnabled) },
                    )
                    AnimatedVisibility(visible = catCompanionEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = ROW_INSET, end = ROW_INSET, bottom = 16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Movement speed",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${(catCompanionSpeed * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IosSlider(
                                value = catCompanionSpeed,
                                onValueChange = AppSettings::setCatCompanionSpeed,
                                valueRange = 0.5f..2f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            val themeTitle = stringResource(R.string.theme)
            row(themeTitle, "dark mode", "light mode") {
                SettingsRow(icon = Icons.Rounded.Brightness4, title = themeTitle)
                ClassicSegmentedControl(
                    options = ThemeMode.entries.map { it.localizedLabel() },
                    selectedIndex = ThemeMode.entries.indexOf(theme),
                    onSelect = { AppSettings.setThemeMode(ThemeMode.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 16.dp),
                )
            }
            val fontTitle = stringResource(R.string.font)
            row(fontTitle, "typeface", "sf pro", "legacy") {
                SettingsRow(icon = SfIcons.Font, title = fontTitle, subtitle = "Choose the typeface used throughout AUDIFY.")
                ClassicSegmentedControl(
                    options = listOf("Audify", "System", "Serif"),
                    selectedIndex = when (appFont) {
                        AppFont.DEFAULT, AppFont.LEGACY -> 0
                        AppFont.SYSTEM -> 1
                        AppFont.SERIF -> 2
                    },
                    onSelect = { index -> AppSettings.setAppFont(when (index) {
                        1 -> AppFont.SYSTEM
                        2 -> AppFont.SERIF
                        else -> AppFont.DEFAULT
                    }) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 16.dp),
                )
            }
            row("Colour themes", "theme packs", "palette", "colours") {
                Text(
                    text = "Colour themes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = ROW_INSET, top = 8.dp, bottom = 8.dp),
                )
                val previewDarkTheme = when (theme) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = ROW_INSET),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (ThemePacks.builtIns + customThemePacks).forEach { pack ->
                        val selected = selectedThemePackId == pack.id
                        Column(
                            modifier = Modifier.width(112.dp).clip(RoundedCornerShape(18.dp))
                                .clickable { AppSettings.setThemePack(pack.id) }
                                .padding(vertical = 8.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(12.dp))
                                    .background(Color((if (previewDarkTheme) ThemePacks.darkBackgroundHex(pack)
                                        else ThemePacks.lightBackgroundHex(pack)).toColorInt()))
                            ) {
                                Box(Modifier.fillMaxWidth().height(10.dp).background(Color(pack.primaryHex.toColorInt())))
                                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(pack.primaryHex, pack.secondaryHex, pack.tertiaryHex).forEach { hex ->
                                        Box(Modifier.size(18.dp).clip(CircleShape).background(Color(hex.toColorInt())))
                                    }
                                }
                            }
                            Text(pack.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                            if (selected) Text("Selected", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            val selectedCustomTheme = customThemePacks.firstOrNull { it.id == selectedThemePackId }
            if (selectedCustomTheme != null) {
                row("Export custom theme", "save theme", "share palette", "json") {
                    SettingsRow(
                        icon = SfIcons.Share,
                        title = "Export custom theme",
                        subtitle = "Save ${selectedCustomTheme.name} as a portable JSON file",
                        onClick = {
                            themeToExport = selectedCustomTheme
                            themeExportPicker.launch("${selectedCustomTheme.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")
                        },
                    )
                }
                row("Delete custom theme", "remove palette", "delete theme") {
                    SettingsRow(
                        icon = SfIcons.Trash,
                        title = "Delete selected custom theme",
                        subtitle = "Remove ${selectedCustomTheme.name} from this device",
                        onClick = { AppSettings.deleteCustomThemePack(selectedCustomTheme.id) },
                    )
                }
            }
            row("Background", "built-in background", "ocean", "custom background", "wallpaper", "image") {
                Text(
                    "Built-in background",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 8.dp, bottom = 8.dp),
                )
                Text(
                    "Choose a built-in gradient for the whole app, or use a custom photo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 8.dp),
                )
                ClassicSegmentedControl(
                    options = AppBackgroundStyle.entries.map { it.label },
                    selectedIndex = AppBackgroundStyle.entries.indexOf(backgroundStyle).coerceAtLeast(0),
                    onSelect = { index -> AppSettings.setBackgroundStyle(AppBackgroundStyle.entries[index]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 16.dp),
                )
                SettingsRow(
                    icon = SfIcons.Folder,
                    title = "Custom background",
                    subtitle = if (themeBackgroundUri.isNullOrBlank()) "Use a photo behind app surfaces" else "A custom photo is active",
                    onClick = { themeBackgroundPicker.launch(arrayOf("image/*")) },
                )
                if (!themeBackgroundUri.isNullOrBlank()) {
                    AsyncImage(
                        model = themeBackgroundUri,
                        contentDescription = "Current app background preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .padding(horizontal = ROW_INSET)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    TextButton(
                        onClick = {
                            wallpaperSelectionGeneration++
                            val previousUri = themeBackgroundUri
                            AppSettings.setThemeBackgroundUri(null)
                            releaseThemeBackground(context, previousUri)
                        },
                        modifier = Modifier.padding(start = ROW_INSET),
                    ) { Text("Remove background") }
                }
            }
            val reduceAnimationTitle = stringResource(R.string.reduce_animation)
            row(reduceAnimationTitle, "motion") {
                SettingsRow(
                    icon = SfIcons.MotionPhotosOff,
                    title = reduceAnimationTitle,
                    subtitle = stringResource(R.string.reduce_animation_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = reduceAnimation,
                            onCheckedChange = AppSettings::setReduceAnimation,
                        )
                    },
                    onClick = { AppSettings.setReduceAnimation(!reduceAnimation) },
                )
            }
            val coverSlideTitle = stringResource(R.string.cover_slide_animation)
            val coverStyleValue = stringResource(
                when {
                    !coverSlideAnimation -> R.string.cover_style_off
                    coverFluidAnimation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> R.string.cover_style_fluid
                    else -> R.string.cover_style_slide
                },
            )
            row(coverSlideTitle, "cover", "slide", "animation", "animasi", "sampul", "fluid", "liquid", "morph", "cair", "canvas", "video", "spotify", "cellular", "seluler", "animated") {
                SettingsRow(
                    icon = SfIcons.Animation,
                    title = coverSlideTitle,
                    value = coverStyleValue,
                    onClick = { onOpenChoice(SettingsChoiceKind.COVER_ANIMATION) },
                )
            }
            val reduceDynamicBlurTitle = stringResource(R.string.reduce_dynamic_blur)
            row(reduceDynamicBlurTitle, "blur", "performance") {
                SettingsRow(
                    icon = SfIcons.BlurOff,
                    title = reduceDynamicBlurTitle,
                    subtitle = stringResource(R.string.reduce_dynamic_blur_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = reduceDynamicBlur,
                            onCheckedChange = AppSettings::setReduceDynamicBlur,
                        )
                    },
                    onClick = { AppSettings.setReduceDynamicBlur(!reduceDynamicBlur) },
                )
            }
            val progressiveBlurTitle = stringResource(R.string.progressive_blur)
            row(progressiveBlurTitle, "scroll", "edge", "blur", "fade", "progressive") {
                SettingsRow(
                    icon = SfIcons.BlurOn,
                    title = progressiveBlurTitle,
                    subtitle = stringResource(R.string.glass_progressive_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = progressiveBlur,
                            onCheckedChange = AppSettings::setProgressiveBlur,
                        )
                    },
                    onClick = { AppSettings.setProgressiveBlur(!progressiveBlur) },
                )
            }
            val liquidGlassTitle = stringResource(R.string.liquid_glass)
            row(liquidGlassTitle, "glass", "blur") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = liquidGlassTitle,
                    subtitle = stringResource(
                        if (liquidGlassSupported) {
                            R.string.liquid_glass_subtitle
                        } else {
                            R.string.liquid_glass_unavailable
                        },
                    ),
                    enabled = liquidGlassSupported,
                    trailing = {
                        IosSwitch(
                            checked = liquidGlass,
                            onCheckedChange = AppSettings::setLiquidGlass,
                            enabled = liquidGlassSupported,
                        )
                    },
                    onClick = { AppSettings.setLiquidGlass(!liquidGlass) },
                )
            }
            // One line, like Direct Source Stream under Sources, and only while
            // Liquid Glass is on: it qualifies the glass rather than standing on
            // its own. Its own switch because it costs frames of its own. Reduce
            // dynamic blur turns it off.
            if (liquidGlass && liquidGlassSupported) {
                val glassSettingsTitle = stringResource(R.string.glass_settings)
                row(
                    glassSettingsTitle,
                    "glass", "liquid", "kaca", "blur", "refraction", "refraksi", "rainbow", "pelangi",
                    "chromatic", "clarity", "frosted", "tint", "shadow", "bayangan", "progressive",
                    divided = false,
                ) {
                    SettingsRow(
                        icon = SfIcons.Tune,
                        title = glassSettingsTitle,
                        subtitle = stringResource(R.string.glass_settings_subtitle),
                        onClick = { onOpenChoice(SettingsChoiceKind.LIQUID_GLASS) },
                    )
                }
            }
            // Left out where the player won't honour it: a window too wide for
            // the player to fill and too narrow to stand a page beside it keeps
            // the sleeve either way. A docked pane is a phone's width, so it does
            // honour it â€” see [fullBleedArtworkAvailable].
            if (fullBleedArtworkAvailable(windowWidth)) {
                val fullScreenCoverArtTitle = stringResource(R.string.full_screen_cover_art)
                row(fullScreenCoverArtTitle, "artwork", "player") {
                    SettingsRow(
                        icon = SfIcons.Fullscreen,
                        title = fullScreenCoverArtTitle,
                        subtitle = stringResource(R.string.full_screen_cover_art_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = fullBleedArtwork,
                                onCheckedChange = AppSettings::setFullBleedArtwork,
                            )
                        },
                        onClick = { AppSettings.setFullBleedArtwork(!fullBleedArtwork) },
                    )
                }
            }
            val legacyMeshGradientTitle = stringResource(R.string.legacy_mesh_gradient)
            row(legacyMeshGradientTitle, "background", "player") {
                SettingsRow(
                    icon = SfIcons.Gradient,
                    title = legacyMeshGradientTitle,
                    subtitle = stringResource(R.string.legacy_mesh_gradient_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = legacyMeshGradient,
                            onCheckedChange = AppSettings::setLegacyMeshGradient,
                        )
                    },
                    onClick = { AppSettings.setLegacyMeshGradient(!legacyMeshGradient) },
                )
            }
            // Sampul animasi, data seluler, dan Spotify Canvas ada di halaman Cover animation.
            val artistSignaturesTitle = stringResource(R.string.artist_signatures)
            row(artistSignaturesTitle, "signature", "artist", "logo") {
                SettingsRow(
                    icon = SfIcons.Draw,
                    title = artistSignaturesTitle,
                    subtitle = stringResource(R.string.artist_signatures_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = signatureApiEnabled,
                            onCheckedChange = AppSettings::setSignatureApiEnabled,
                        )
                    },
                    onClick = { AppSettings.setSignatureApiEnabled(!signatureApiEnabled) },
                )
            }
            if (signatureApiEnabled) {
                val signatureUrlTitle = stringResource(R.string.artist_signatures_url)
                row(signatureUrlTitle, "signature", "api", "url", divided = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onEditSignatureApi)
                            .padding(start = ROW_INSET, end = ROW_INSET, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = signatureApiUrl.ifBlank {
                                stringResource(R.string.artist_signatures_unconfigured)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Chevron()
                    }
                }
            }
            val syncedLyricsTitle = stringResource(R.string.synced_lyrics)
            // Same reasoning as Animated cover art above: the lyrics source and
            // translation rows are only here while this is on.
            row(syncedLyricsTitle, "lyrics", "translation", "lrclib", "musixmatch") {
                SettingsRow(
                    icon = SfIcons.Notes,
                    title = syncedLyricsTitle,
                    subtitle = stringResource(R.string.synced_lyrics_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = syncedLyrics,
                            onCheckedChange = AppSettings::setSyncedLyrics,
                        )
                    },
                    onClick = { AppSettings.setSyncedLyrics(!syncedLyrics) },
                )
            }
            // Nothing to choose between while the feature is off, and the
            // sources are third-party services being reached on the user's
            // connection â€” which is the part worth being able to narrow.
            if (syncedLyrics) {
                val lyricStripTitle = stringResource(R.string.lyric_strip)
                row(lyricStripTitle, "lyrics", "strip", "player") {
                    SettingsRow(
                        icon = SfIcons.Notes,
                        title = lyricStripTitle,
                        subtitle = stringResource(R.string.lyric_strip_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = lyricStrip,
                                onCheckedChange = AppSettings::setLyricStrip,
                            )
                        },
                        onClick = { AppSettings.setLyricStrip(!lyricStrip) },
                    )
                }
                val lyricsBlurTitle = stringResource(R.string.blur_unfocused_lyrics)
                row(lyricsBlurTitle, "lyrics", "blur") {
                    SettingsRow(
                        icon = SfIcons.BlurOn,
                        title = lyricsBlurTitle,
                        subtitle = stringResource(R.string.blur_unfocused_lyrics_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = lyricsBlur,
                                onCheckedChange = AppSettings::setLyricsBlur,
                            )
                        },
                        onClick = { AppSettings.setLyricsBlur(!lyricsBlur) },
                    )
                }
                val liquidFlowTitle = stringResource(R.string.liquid_flow)
                row(liquidFlowTitle, "lyrics", "liquidflow", "effect") {
                    SettingsRow(
                        icon = SfIcons.Waves,
                        title = liquidFlowTitle,
                        subtitle = stringResource(R.string.liquid_flow_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = liquidFlow,
                                onCheckedChange = AppSettings::setLiquidFlow,
                            )
                        },
                        onClick = { AppSettings.setLiquidFlow(!liquidFlow) },
                    )
                }
                // Sparkle adalah bagian dari efek LiquidFlow, jadi pengaturannya
                // hanya muncul saat LiquidFlow nyala.
                if (liquidFlow) {
                    val lyricsSparkleTitle = stringResource(R.string.lyrics_sparkle)
                    row(lyricsSparkleTitle, "lyrics", "sparkle", "particles", "liquidflow") {
                        SettingsRow(
                            icon = SfIcons.AutoAwesome,
                            title = lyricsSparkleTitle,
                            subtitle = stringResource(R.string.lyrics_sparkle_subtitle),
                            trailing = {
                                IosSwitch(
                                    checked = lyricsSparkle,
                                    onCheckedChange = AppSettings::setLyricsSparkle,
                                )
                            },
                            onClick = { AppSettings.setLyricsSparkle(!lyricsSparkle) },
                        )
                    }
                }
                val lyricsSourcesTitle = stringResource(R.string.lyrics_sources)
                row(lyricsSourcesTitle, "lyrics", "lrclib", "musixmatch") {
                    SettingsRow(
                        icon = SfIcons.Language,
                        title = lyricsSourcesTitle,
                        subtitle = lyricsSources
                            .sortedBy { it.ordinal }
                            .joinToString(", ") { it.label }
                            .ifEmpty { stringResource(R.string.no_lyrics_sources_enabled) },
                        trailing = { Chevron() },
                        onClick = onLyricsSources,
                    )
                }
                val translationLanguageTitle = stringResource(R.string.translation_language)
                row(translationLanguageTitle, "lyrics", "translate") {
                    SettingsRow(
                        icon = SfIcons.Translate,
                        title = translationLanguageTitle,
                        subtitle = if (translationLanguage.isBlank()) {
                            stringResource(R.string.translation_language_subtitle)
                        } else {
                            translationLanguageName(
                                translationLanguage,
                                AppCompatDelegate.getApplicationLocales().get(0) ?: LocalLocale.current.platformLocale,
                            )
                        },
                        trailing = { Chevron() },
                        onClick = onTranslationLanguage,
                    )
                }
            }
        }

        if (shows(SettingsCategory.PERFORMANCE)) SearchableSettingsGroup(search, header = stringResource(R.string.performance)) {
            val highPerformanceModeTitle = stringResource(R.string.high_performance_mode)
            row(highPerformanceModeTitle, "frame rate", "refresh rate", "hz", "battery", "smooth") {
                SettingsRow(
                    icon = SfIcons.Performance,
                    title = highPerformanceModeTitle,
                    subtitle = if (highPerformanceMode) {
                        stringResource(R.string.high_performance_active, selectedPerformanceRefreshRate)
                    } else {
                        stringResource(R.string.high_performance_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = highPerformanceMode,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    showPerformanceWarning = true
                                } else {
                                    AppSettings.setHighPerformanceMode(false)
                                }
                            },
                        )
                    },
                    onClick = {
                        if (highPerformanceMode) {
                            AppSettings.setHighPerformanceMode(false)
                        } else {
                            showPerformanceWarning = true
                        }
                    },
                )
            }
            if (highPerformanceMode) {
                val refreshRateTitle = stringResource(R.string.refresh_rate)
                row(refreshRateTitle, "hz", "frame rate") {
                    SettingsRow(
                        icon = SfIcons.FrameRate,
                        title = refreshRateTitle,
                    )
                    ClassicSegmentedControl(
                        options = supportedRefreshRates.map { "$it Hz" },
                        selectedIndex = supportedRefreshRates.indexOf(selectedPerformanceRefreshRate),
                        onSelect = { index ->
                            AppSettings.setPerformanceRefreshRate(supportedRefreshRates[index])
                        },
                        modifier = Modifier.padding(
                            start = TEXT_INSET,
                            end = ROW_INSET,
                            bottom = 16.dp,
                        ),
                    )
                }
            }
        }

        if (shows(SettingsCategory.LOCAL_MUSIC)) SearchableSettingsGroup(search, header = stringResource(R.string.local_music)) {
            val localMusicFolderTitle = stringResource(R.string.local_music_folder)
            row(localMusicFolderTitle, "folder", "offline", "files") {
                SettingsRow(
                    icon = SfIcons.Folder,
                    title = localMusicFolderTitle,
                    subtitle = when {
                        localMusicFolderUri.isBlank() -> stringResource(R.string.all_audio_folders)
                        !LocalMediaRepository.hasFolderAccess(context) -> "Access lost, tap to choose again"
                        else -> LocalMediaRepository.selectedFolderLabel(localMusicFolderUri)
                            ?: stringResource(R.string.all_audio_folders)
                    },
                    onClick = {
                        localMusicFolderPicker.launch(localMusicFolderUri.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    },
                )
            }
            if (localMusicFolderUri.isNotBlank()) {
                val useAllAudioFoldersTitle = stringResource(R.string.use_all_audio_folders)
                row(useAllAudioFoldersTitle, "folder") {
                    SettingsRow(
                        icon = SfIcons.LibraryMusic,
                        title = useAllAudioFoldersTitle,
                        subtitle = stringResource(R.string.use_all_audio_folders_subtitle),
                        onClick = {
                            releaseFolderGrant(localMusicFolderUri, AppSettings.downloadFolderUri.value)
                            AppSettings.setLocalMusicFolderUri("")
                        },
                    )
                }
            }
            val filterNonMusicAudioTitle = stringResource(R.string.filter_non_music_audio)
            row(filterNonMusicAudioTitle, "podcast", "recording") {
                SettingsRow(
                    icon = SfIcons.FilterAlt,
                    title = filterNonMusicAudioTitle,
                    subtitle = stringResource(R.string.filter_non_music_audio_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = filterNonMusicAudio,
                            onCheckedChange = AppSettings::setFilterNonMusicAudio,
                        )
                    },
                    onClick = { AppSettings.setFilterNonMusicAudio(!filterNonMusicAudio) },
                )
            }
        }

        val cacheUnlimited = cacheLimitBytes == AppSettings.UNLIMITED_CACHE_LIMIT_BYTES
        // The slider's last stop, one step past the largest fixed size, is
        // "Unlimited" â€” see [AppSettings.setAudioCacheLimitBytes].
        val cacheLimitMb = if (cacheUnlimited) CACHE_UNLIMITED_STOP_MB else (cacheLimitBytes / (1024 * 1024)).toInt()
        val unlimitedLabel = stringResource(R.string.song_cache_unlimited)
        val cacheLimitLabel = if (cacheUnlimited) unlimitedLabel else formatCacheSize(cacheLimitMb)
        if (shows(SettingsCategory.STORAGE)) SearchableSettingsGroup(search, header = stringResource(R.string.storage)) {
            LaunchedEffect(Unit) { AudioCache.initAsync(context) }
            StorageUsagePanel(
                context = context,
                songLimitBytes = cacheLimitBytes,
                canvasLimitBytes = canvasCacheLimitBytes,
                automaticCleanup = automaticCacheCleanup,
                scope = backupScope,
                onSongLimitSelected = { bytes ->
                    if (bytes < AudioCache.usedBytes()) pendingSongLimitBytes = bytes
                    else AppSettings.setAudioCacheLimitBytes(bytes)
                },
                onCanvasLimitSelected = { bytes ->
                    if (bytes < CanvasCache.usedBytes()) pendingCanvasLimitBytes = bytes
                    else AppSettings.setCanvasCacheLimitBytes(bytes)
                },
            )
        }

        if (shows(SettingsCategory.PRIVACY_AND_DATA)) SearchableSettingsGroup(search, header = stringResource(R.string.settings_privacy_data)) {
            row("Permission Manager", "permissions", "access", "microphone", "notifications", "bluetooth", "music library") {
                PermissionManagerSettingsSection(context)
            }
            val dataUsageTitle = stringResource(R.string.data_usage)
            row(dataUsageTitle, "network", "bytes", "mobile data", "wifi", "usage") {
                SettingsRow(
                    icon = SfIcons.SignalCellularAlt,
                    title = dataUsageTitle,
                    subtitle = stringResource(R.string.data_usage_subtitle),
                    onClick = onOpenDataUsage,
                )
            }
            val replayTitle = stringResource(R.string.replay)
            row(replayTitle, "stats", "history", "wrapped") {
                SettingsRow(
                    icon = SfIcons.BarChart,
                    title = replayTitle,
                    subtitle = stringResource(R.string.replay_subtitle),
                    onClick = onOpenReplay,
                )
            }
            val incognitoTitle = stringResource(R.string.incognito_mode)
            row(incognitoTitle, "privacy", "incognito", "history", "stats", "scrobble") {
                SettingsRow(
                    icon = SfIcons.History,
                    title = incognitoTitle,
                    subtitle = buildString {
                        append(stringResource(R.string.incognito_mode_subtitle))
                        if (party.inParty) {
                            append(" ")
                            append(stringResource(R.string.incognito_mode_party_note))
                        }
                    },
                    trailing = {
                        IosSwitch(
                            checked = incognitoMode,
                            onCheckedChange = AppSettings::setIncognitoMode,
                        )
                    },
                    onClick = { AppSettings.setIncognitoMode(!incognitoMode) },
                )
            }
            val clearSearchHistoryTitle = "Clear search history"
            row(clearSearchHistoryTitle, "search", "recent searches", "privacy") {
                SettingsRow(
                    icon = SfIcons.History,
                    title = clearSearchHistoryTitle,
                    subtitle = "Remove recent searches saved on this device.",
                    onClick = {
                        SearchHistory.clearAll()
                        Toast.makeText(context, "Search history cleared", Toast.LENGTH_SHORT).show()
                    },
                )
            }
            row("YouTube Music sync", "youtube", "smart playlist", "sync", "pending", "conflict", "cloud") {
                SettingsRow(
                    iconPainter = composePainterResource(Res.drawable.youtube_music_logo),
                    title = "YouTube Music sync",
                    subtitle = if (syncSmartPlaylistsToYouTubeMusic) {
                        "Smart Playlist sync is enabled · Tap to manage sync and view errors"
                    } else {
                        "Smart Playlists stay on this device · Tap to configure YouTube Music sync"
                    },
                    value = if (syncSmartPlaylistsToYouTubeMusic) "On" else "Off",
                    onClick = { showYouTubeSyncDialog = true },
                )
            }
            val workOutGenresTitle = stringResource(R.string.work_out_genres)
            row(workOutGenresTitle, "genre", "replay") {
                SettingsRow(
                    icon = SfIcons.LocalOffer,
                    title = workOutGenresTitle,
                    subtitle = if (replayGenres) {
                        stringResource(R.string.replay_genres_enabled_subtitle)
                    } else {
                        stringResource(R.string.replay_genres_disabled_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = replayGenres,
                            onCheckedChange = AppSettings::setReplayGenres,
                        )
                    },
                    onClick = { AppSettings.setReplayGenres(!replayGenres) },
                )
            }
        }

        if (shows(SettingsCategory.BACKUP)) SearchableSettingsGroup(search, header = stringResource(R.string.backup)) {
            val exportDataTitle = stringResource(R.string.export_data)
            row(exportDataTitle, "backup", "export", "save") {
                SettingsRow(
                    icon = SfIcons.FileUpload,
                    title = exportDataTitle,
                    subtitleContent = {
                        val status = if (isExportingBackup) stringResource(R.string.backup_exporting) else exportStatus
                        val formatter = java.text.DateFormat.getDateTimeInstance()
                        val automaticAt = backupTimestamps.first
                        val externalAt = backupTimestamps.second
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (status != null) {
                                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                            }
                            Text(stringResource(R.string.export_data_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.backup_automatic_scope), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                if (automaticAt > 0L) stringResource(R.string.backup_last_automatic, formatter.format(java.util.Date(automaticAt))) else stringResource(R.string.backup_automatic_not_created),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                if (externalAt > 0L) stringResource(R.string.backup_last_external, formatter.format(java.util.Date(externalAt))) else stringResource(R.string.backup_external_not_created),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    enabled = !isExportingBackup && !isImportingBackup,
                    onClick = { exportStatus = null; showExportBackupDialog = true },
                )
            }
            val importDataTitle = stringResource(R.string.import_data)
            row(importDataTitle, "backup", "restore", "import") {
                SettingsRow(
                    icon = SfIcons.FileDownload,
                    title = importDataTitle,
                    subtitleContent = {
                        Text(
                            if (isImportingBackup) stringResource(R.string.backup_checking_file) else importStatus ?: stringResource(R.string.import_data_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                        )
                    },
                    enabled = !isExportingBackup && !isImportingBackup,
                    onClick = { importStatus = null; confirmImport = true },
                )
            }
        }

        // No footer: it only restated the stop-on-close row's own subtitle,
        // which sits four rows above it and says the same thing in fewer words.
        if (shows(SettingsCategory.MISCELLANEOUS)) SearchableSettingsGroup(search, header = stringResource(R.string.miscellaneous)) {
            val showNerdStatsTitle = stringResource(R.string.show_nerd_stats)
            row(showNerdStatsTitle, "player", "audio", "quality", "codec", "automix", "bitrate") {
                SettingsRow(
                    icon = SfIcons.BarChart,
                    title = showNerdStatsTitle,
                    subtitle = stringResource(R.string.show_nerd_stats_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = nerdStats,
                            onCheckedChange = AppSettings::setShowNerdStats,
                        )
                    },
                    onClick = { AppSettings.setShowNerdStats(!nerdStats) },
                )
            }
            row("AMOLED display colours", "amoled", "pure black", "oled", "display", "battery") {
                SettingsRow(
                    icon = SfIcons.Brightness,
                    title = "AMOLED display colours",
                    subtitle = "Use pure black surfaces throughout dark mode while keeping text and controls readable",
                    trailing = {
                        IosSwitch(
                            checked = amoledDisplayColors,
                            onCheckedChange = AppSettings::setAmoledDisplayColors,
                        )
                    },
                    onClick = { AppSettings.setAmoledDisplayColors(!amoledDisplayColors) },
                )
            }
            row(stringResource(R.string.wear_os_section), "watch", "wear os", "wearable") {
                WearOsSettingsRow(onClick = onWearOs)
            }
            val playNextOnSwipeTitle = stringResource(R.string.play_next_on_swipe)
            row(playNextOnSwipeTitle, "swipe", "queue") {
                SettingsRow(
                    icon = SfIcons.PlaylistPlay,
                    title = playNextOnSwipeTitle,
                    subtitle = if (swipeToPlayNext) {
                        stringResource(R.string.swipe_plays_next)
                    } else {
                        stringResource(R.string.swipe_adds_to_queue)
                    },
                    trailing = {
                        IosSwitch(
                            checked = swipeToPlayNext,
                            onCheckedChange = AppSettings::setSwipeToPlayNext,
                        )
                    },
                    onClick = { AppSettings.setSwipeToPlayNext(!swipeToPlayNext) },
                )
            }
            val dontRepeatSongsTitle = stringResource(R.string.dont_repeat_songs)
            row(dontRepeatSongsTitle, "radio", "suggestions") {
                SettingsRow(
                    icon = SfIcons.History,
                    title = dontRepeatSongsTitle,
                    subtitle = stringResource(R.string.dont_repeat_songs_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = dontRepeatSuggestions,
                            onCheckedChange = AppSettings::setDontRepeatSuggestions,
                        )
                    },
                    onClick = { AppSettings.setDontRepeatSuggestions(!dontRepeatSuggestions) },
                )
            }
            val stopMusicOnCloseTitle = stringResource(R.string.stop_music_on_close)
            row(stopMusicOnCloseTitle, "notification", "background") {
                SettingsRow(
                    icon = SfIcons.MusicOff,
                    title = stopMusicOnCloseTitle,
                    subtitle = stringResource(R.string.stop_music_on_close_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = stopOnTaskRemoved,
                            onCheckedChange = AppSettings::setStopOnTaskRemoved,
                        )
                    },
                    onClick = { AppSettings.setStopOnTaskRemoved(!stopOnTaskRemoved) },
                )
            }
            val hideVolumeBarTitle = stringResource(R.string.hide_volume_bar)
            row(hideVolumeBarTitle, "volume", "player") {
                SettingsRow(
                    icon = SfIcons.VolumeOff,
                    title = hideVolumeBarTitle,
                    subtitle = stringResource(R.string.hide_volume_bar_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideVolumeBar,
                            onCheckedChange = AppSettings::setHideVolumeBar,
                        )
                    },
                    onClick = { AppSettings.setHideVolumeBar(!hideVolumeBar) },
                )
            }
            val listenTogetherTabTitle = stringResource(R.string.show_listen_together_tab)
            row(listenTogetherTabTitle, "party", "jam", "tab", "navbar", "navigation", "listen together") {
                SettingsRow(
                    icon = SfIcons.Groups,
                    title = listenTogetherTabTitle,
                    subtitle = stringResource(R.string.show_listen_together_tab_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = listenTogetherTab,
                            onCheckedChange = AppSettings::setShowListenTogetherTab,
                        )
                    },
                    onClick = { AppSettings.setShowListenTogetherTab(!listenTogetherTab) },
                )
            }
            val searchTabVisibilityTitle = "Search tab"
            row(searchTabVisibilityTitle, "search", "tab", "navbar", "navigation", "explore", "bottom bar") {
                SettingsRow(
                    icon = Icons.Rounded.Search,
                    title = searchTabVisibilityTitle,
                    subtitle = "Replace Explore in the bottom navigation with Search. Tapping it opens search directly.",
                    trailing = {
                        IosSwitch(
                            checked = searchTab,
                            onCheckedChange = AppSettings::setShowSearchTab,
                        )
                    },
                    onClick = { AppSettings.setShowSearchTab(!searchTab) },
                )
            }
            val listenTogetherButtonTitle = stringResource(R.string.show_listen_together_button)
            row(listenTogetherButtonTitle, "party", "jam", "output", "headphones", "player") {
                SettingsRow(
                    icon = SfIcons.Groups,
                    title = listenTogetherButtonTitle,
                    subtitle = stringResource(R.string.show_listen_together_button_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = listenTogetherButton,
                            onCheckedChange = AppSettings::setShowListenTogetherButton,
                        )
                    },
                    onClick = { AppSettings.setShowListenTogetherButton(!listenTogetherButton) },
                )
            }
            val hideStatusBarTitle = stringResource(R.string.hide_status_bar_in_player)
            row(hideStatusBarTitle, "status bar", "immersive", "fullscreen", "player") {
                SettingsRow(
                    icon = SfIcons.WebAssetOff,
                    title = hideStatusBarTitle,
                    subtitle = stringResource(R.string.hide_status_bar_in_player_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideStatusBarInPlayer,
                            onCheckedChange = AppSettings::setHideStatusBarInPlayer,
                        )
                    },
                    onClick = { AppSettings.setHideStatusBarInPlayer(!hideStatusBarInPlayer) },
                )
            }
            val hapticFeedbackTitle = stringResource(R.string.haptic_feedback)
            row(hapticFeedbackTitle, "haptic", "vibration", "touch feedback") {
                SettingsRow(
                    icon = SfIcons.Settings,
                    title = hapticFeedbackTitle,
                    subtitle = stringResource(R.string.haptic_feedback_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hapticFeedbackEnabled,
                            onCheckedChange = AppSettings::setHapticFeedbackEnabled,
                        )
                    },
                    onClick = { AppSettings.setHapticFeedbackEnabled(!hapticFeedbackEnabled) },
                )
            }
            val showQueueHistoryTitle = stringResource(R.string.show_queue_history)
            row(showQueueHistoryTitle, "player", "queue", "history", "previously played") {
                SettingsRow(
                    icon = SfIcons.History,
                    title = showQueueHistoryTitle,
                    subtitle = stringResource(R.string.show_queue_history_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showQueueHistory,
                            onCheckedChange = AppSettings::setShowQueueHistory,
                        )
                    },
                    onClick = { AppSettings.setShowQueueHistory(!showQueueHistory) },
                )
            }
            val hideSongStatusTitle = stringResource(R.string.hide_song_status)
            row(hideSongStatusTitle, "player", "playing from", "played by") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = hideSongStatusTitle,
                    subtitle = stringResource(R.string.hide_song_status_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = hideSongStatus,
                            onCheckedChange = AppSettings::setHideSongStatus,
                        )
                    },
                    onClick = { AppSettings.setHideSongStatus(!hideSongStatus) },
                )
            }
        }

        if (shows(SettingsCategory.UPDATES)) {
            if (section == SettingsCategory.UPDATES) {
                var releaseNotesExpanded by rememberSaveable(latestRelease?.version) { mutableStateOf(true) }
                val updateAvailable = latestRelease?.updateAvailable == true
                val statusTitle = when (updateDownload) {
                    is AppUpdateChecker.DownloadState.Downloading -> "Downloading update…"
                    is AppUpdateChecker.DownloadState.Ready -> "Update ready to install"
                    is AppUpdateChecker.DownloadState.Failed -> "Download failed"
                    else -> when {
                    updateChecking -> "Checking for updates…"
                    updateAvailable -> "An update is available"
                    latestRelease != null -> "Your software is up to date"
                    else -> "Check for updates"
                    }
                }
                val statusColor = if (updateAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Hero status panel: intentionally separate from the changelog so
                    // the primary action remains visible on short phone screens.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f))
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(statusColor.copy(alpha = 0.13f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (updateAvailable) SfIcons.Upgrade else SfIcons.Downloaded,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Text(
                            text = when (updateDownload) {
                                is AppUpdateChecker.DownloadState.Downloading -> "DOWNLOADING"
                                is AppUpdateChecker.DownloadState.Ready -> "READY TO INSTALL"
                                is AppUpdateChecker.DownloadState.Failed -> "DOWNLOAD FAILED"
                                else -> if (updateChecking) "CHECKING" else if (updateAvailable) "UPDATE AVAILABLE" else "UP TO DATE"
                            },
                            modifier = Modifier
                                .padding(top = 16.dp)
                                .clip(RoundedCornerShape(50))
                                .background(statusColor.copy(alpha = 0.18f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = statusTitle,
                            modifier = Modifier.padding(top = 16.dp),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Audify v$version  ·  Android ${Build.VERSION.RELEASE}",
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        latestRelease?.let { release ->
                            Text(
                                text = "Latest release · v${release.version}",
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        val downloading = updateDownload as? AppUpdateChecker.DownloadState.Downloading
                        if (downloading != null) {
                            LinearProgressIndicator(
                                progress = { downloading.fraction },
                                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(4.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            )
                            Text(
                                text = "${(downloading.fraction * 100).toInt()}% downloaded",
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = { AppUpdateChecker.cancelDownload() },
                                modifier = Modifier.align(Alignment.End),
                            ) { Text("Cancel download") }
                        }
                        (updateDownload as? AppUpdateChecker.DownloadState.Failed)?.let { failed ->
                            Text(failed.message, modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(enabled = !updateChecking && downloading == null && updateDownload !is AppUpdateChecker.DownloadState.Ready) {
                                    backupScope.launch {
                                        val result = if (updateAvailable) true else AppUpdateChecker.check(betaUpdatesEnabled)
                                        if (result == true) {
                                            if (AppUpdateChecker.available.value?.apkUrl != null) {
                                                AppUpdateChecker.downloadApk(context)
                                            } else {
                                                AppUpdateChecker.available.value?.releaseUrl?.let(context::openLink)
                                            }
                                        } else if (result == null) {
                                            Toast.makeText(context, "Couldn't check GitHub. Check your connection.", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when {
                                    updateChecking -> "Checking…"
                                    downloading != null -> "Downloading…"
                                    updateDownload is AppUpdateChecker.DownloadState.Ready -> "Downloaded"
                                    updateAvailable -> "↓  Download update"
                                    else -> "↻  Check for update"
                                },
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (updateDownload is AppUpdateChecker.DownloadState.Ready) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable {
                                    (updateDownload as? AppUpdateChecker.DownloadState.Ready)?.let { AppUpdateChecker.installApk(context, it.file) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Install update", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f))
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Automatic update checks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("Check for releases in the background and download verified APKs. Installation always requires your approval.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IosSwitch(
                                checked = automaticUpdateChecks,
                                onCheckedChange = { enabled ->
                                    AppSettings.setAutomaticUpdateChecks(enabled)
                                    AppUpdateScheduler.sync(context, enabled)
                                },
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Beta updates", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("Automatically download the latest GitHub pre-release APK. It will never install without your approval.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IosSwitch(
                                checked = includePreReleaseUpdates || betaUpdatesEnabled,
                                onCheckedChange = { enabled ->
                                    AppSettings.setIncludePreReleaseUpdates(enabled)
                                    AppSettings.setBetaUpdatesEnabled(enabled)
                                    if (enabled) backupScope.launch {
                                        val result = AppUpdateChecker.check(includePrerelease = true)
                                        if (result == true && AppSettings.downloadsAllowedNow) {
                                            AppUpdateChecker.downloadApk(context)
                                        }
                                    }
                                },
                            )
                        }
                    }

                    latestRelease?.let { release ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { releaseNotesExpanded = !releaseNotesExpanded }
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(SfIcons.Notes, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                }
                                Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                                    Text("What’s new in this version", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("v${release.version}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (releaseNotesExpanded) "⌃" else "⌄", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
                            }
                            if (releaseNotesExpanded) {
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 16.dp),
                                ) {
                                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                                        RichText(style = RichTextStyle.Default) {
                                            Markdown(release.notes?.takeIf(String::isNotBlank)
                                                ?: "No release notes were published for this version.")
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = { context.openLink(release.releaseUrl) },
                                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                                ) {
                                    Text("See full changelog on GitHub ↗")
                                }
                            }
                        }
                    }
                }
            } else SearchableSettingsGroup(search, header = stringResource(R.string.updates)) {
                row("Check for updates", "update", "version", "release", "github") {
                    SettingsRow(
                        icon = SfIcons.Upgrade,
                        title = "Check for updates",
                        subtitle = latestRelease?.let { "Latest release · v${it.version}" } ?: "Check GitHub for the latest Audify release.",
                        onClick = { backupScope.launch { AppUpdateChecker.check() } },
                    )
                }
            }
        }

        if (shows(SettingsCategory.ABOUT)) {
            SearchableSettingsGroup(search, header = stringResource(R.string.about)) {
                row("Report a problem", "bug", "feedback", "issue") { SettingsRow(icon = SfIcons.Info, title = "Report a problem", subtitle = "Tell us what went wrong", onClick = { feedbackKind = "bug"; showFeedbackDialog = true }) }
                row("Request a feature", "feature", "feedback", "idea") { SettingsRow(icon = SfIcons.AutoAwesome, title = "Request a feature", subtitle = "Suggest something you’d like to see", onClick = { feedbackKind = "feature"; showFeedbackDialog = true }) }
                row("Audify $version", "version", "app information") { SettingsRow(icon = SfIcons.Info, title = "Audify $version", subtitle = "YouTube Music & Listen Together Backend") }
                row("GitHub", "source code", "repository") { SettingsRow(icon = SfIcons.Info, title = "GitHub", subtitle = "View the Audify source code", onClick = { context.openLink("https://github.com/sachit1751-art/Audify") }) }
            }
        }

        if (shows(SettingsCategory.LANGUAGE)) SearchableSettingsGroup(search, header = stringResource(R.string.language)) {
            val appLanguageTitle = stringResource(R.string.app_language)
            row(appLanguageTitle, "locale", "translate") {
                val selectedLanguage = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
                    ?: LocalLocale.current.platformLocale.toLanguageTag()
                SettingsRow(
                    icon = SfIcons.Language,
                    title = appLanguageTitle,
                    subtitle = stringResource(languageDisplayNameRes(selectedLanguage)),
                    onClick = onAppLanguage,
                )
            }
        }

        if (shows(SettingsCategory.ADVANCED)) SearchableSettingsGroup(search, header = stringResource(R.string.advanced_options)) {
            row("Shared with me", "shared", "links", "received", "opened") {
                val sharedCount = remember { SharedWithMeStore.getAll(context).size }
                SettingsRow(
                    icon = SfIcons.History,
                    title = "Shared with me",
                    subtitle = if (sharedCount == 0) "Received tracks" else "$sharedCount shared track${if (sharedCount == 1) "" else "s"}",
                    onClick = onOpenSharedWithMe,
                )
            }
            val hiddenHomePlaylists by AppSettings.hiddenHomePlaylists.collectAsStateWithLifecycle()
            row("Hidden playlists", "hidden", "restore", "home", "playlist") {
                SettingsRow(
                    icon = SfIcons.VisibilityOff,
                    title = "Hidden playlists",
                    subtitle = if (hiddenHomePlaylists.isEmpty()) "Playlists you hide from Home will appear here" else "${hiddenHomePlaylists.size} hidden · Tap a playlist to restore it",
                    onClick = onOpenHiddenPlaylists,
                )
            }
            row("Replay onboarding", "setup", "welcome", "first launch", "wizard") {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = "Replay onboarding",
                    subtitle = "Run the first-time setup again",
                    onClick = { OnboardingState.requestReplay() },
                )
            }
            val smartAlignmentTitle = stringResource(R.string.smart_version_alignment)
            row(smartAlignmentTitle, "alignment", "sync", "waveform", "video", "audio", "skit", "intro") {
                SettingsRow(
                    icon = SfIcons.GraphicEq,
                    title = smartAlignmentTitle,
                    subtitle = stringResource(R.string.smart_version_alignment_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = smartVersionAlignment,
                            onCheckedChange = AppSettings::setSmartVersionAlignment,
                        )
                    },
                    onClick = { AppSettings.setSmartVersionAlignment(!smartVersionAlignment) },
                )
            }
            val appIconTitle = stringResource(R.string.app_icon)
            row(appIconTitle, "icon", "launcher", "logo") {
                var selectedIcon by remember { mutableStateOf(AppIcon.current(context)) }
                SettingsRow(icon = SfIcons.Apps, title = appIconTitle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = ROW_INSET, end = ROW_INSET, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AppIcon.entries.forEach { option ->
                        val selected = option == selectedIcon
                        Column(
                            modifier = Modifier
                                .width(84.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable {
                                    runCatching {
                                        AppIcon.apply(context.applicationContext, option)
                                        AppIcon.current(context.applicationContext)
                                    }.onSuccess { appliedIcon ->
                                        selectedIcon = appliedIcon
                                    }.onFailure { error ->
                                        android.util.Log.e("Audify", "Could not change launcher icon to ${option.name}", error)
                                        android.widget.Toast.makeText(
                                            context,
                                            "Couldn't change app icon. Please try again.",
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        when (option) {
                                            AppIcon.LiquidGlass -> Brush.linearGradient(
                                                listOf(Color(0xFF00D4FF), Color(0xFF168BFF), Color(0xFF245BDB)),
                                            )
                                            AppIcon.Previous -> Brush.linearGradient(
                                                listOf(Color(0xFF1B253A), Color(0xFF1B253A)),
                                            )
                                            else -> Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.surfaceVariant,
                                                    MaterialTheme.colorScheme.surfaceVariant,
                                                ),
                                            )
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(option.previewRes),
                                    contentDescription = stringResource(option.labelRes),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Text(
                                text = stringResource(option.labelRes),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            if (selected) {
                                Text(
                                    text = stringResource(R.string.audify_selected),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Read after every group above has had its turn at the query, which is
        // what makes this an accurate "nothing here" rather than a guess.
        if (searching && !search.anyMatch) {
            MessageState(stringResource(R.string.settings_search_empty, searchQuery))
        }

        // The version line is the page's colophon, not a setting: it belongs to
        // the whole list, so it goes when the list is narrowed to a few rows.
        if (section == null && searchQuery.isBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Audify $version",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.footer_github),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable {
                            context.openLink("https://github.com/sachit1751-art/Audify")
                        },
                    )
                    Text(
                        text = stringResource(R.string.footer_developer),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable {
                            context.openLink("https://github.com/sachit1751-art")
                        },
                    )
                    Text(
                        text = "Website",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable {
                            context.openLink("https://audify-music.vercel.app")
                        },
                    )
                }
                Text(
                    text = "Made by Sachit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    if (showFeedbackDialog) FeedbackDialog(kind = feedbackKind, onDismiss = { showFeedbackDialog = false })

    if (confirmSongShrink) {
        pendingSongLimitBytes?.let { pending ->
            IosConfirmDialog(
                title = stringResource(R.string.cache_shrink_title),
                message = stringResource(
                    R.string.cache_shrink_warning,
                    formatStoredBytes(AudioCache.usedBytes()),
                    formatCacheSize((pending / (1024 * 1024)).toInt()),
                ),
                confirmText = stringResource(R.string.cache_shrink_confirm),
                dismissText = stringResource(R.string.cancel),
                destructive = true,
                onDismiss = {
                    confirmSongShrink = false
                    pendingSongLimitBytes = null
                },
                onConfirm = {
                    confirmSongShrink = false
                    pendingSongLimitBytes = null
                    AppSettings.setAudioCacheLimitBytes(pending)
                },
            )
        }
    }

    if (confirmCanvasShrink) {
        pendingCanvasLimitBytes?.let { pending ->
            IosConfirmDialog(
                title = stringResource(R.string.cache_shrink_title),
                message = stringResource(
                    R.string.cache_shrink_warning,
                    formatStoredBytes(CanvasCache.usedBytes()),
                    formatCacheSize((pending / (1024 * 1024)).toInt()),
                ),
                confirmText = stringResource(R.string.cache_shrink_confirm),
                dismissText = stringResource(R.string.cancel),
                destructive = true,
                onDismiss = {
                    confirmCanvasShrink = false
                    pendingCanvasLimitBytes = null
                },
                onConfirm = {
                    confirmCanvasShrink = false
                    pendingCanvasLimitBytes = null
                    AppSettings.setCanvasCacheLimitBytes(pending)
                },
            )
        }
    }

    // Automix needs two models that are not in the APK; ask before fetching them.
    if (automixModelStep == 1) {
        IosConfirmDialog(
            title = stringResource(R.string.automix_model_title),
            message = stringResource(R.string.automix_model_message),
            confirmText = stringResource(R.string.automix_model_download),
            dismissText = stringResource(R.string.cancel),
            onDismiss = { automixModelStep = 0 },
            onConfirm = { startAutomixDownload() },
        )
    }
    if (singModelStep == 2) {
        val fraction = (singModelState as? SingModelStore.State.Downloading)?.fraction ?: 0f
        GlassAlertDialog(onDismiss = { singModelStep = 0 }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    imageVector = SfIcons.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
                Text(
                    text = "Downloading Sing (Beta)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Spleeter · 36 MB · Stored on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Downloading and verifying", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            AlertRule()
            AlertAction(label = "Continue in background", emphasised = true, onClick = { singModelStep = 0 })
        }
    }
    if (singModelStep == 4) {
        val reason = (singModelState as? SingModelStore.State.Failed)?.reason ?: "Please try again."
        IosConfirmDialog(
            title = "Model download failed",
            message = reason,
            confirmText = "OK",
            dismissText = "Close",
            onDismiss = { singModelStep = 0 },
            onConfirm = { singModelStep = 0 },
        )
    }
    if (showSingSupportDialog) {
        SingSupportDialog(
            onStarOpened = {
                markSingSupportPromptShown(context)
                showSingSupportDialog = false
                backupScope.launch {
                    // Give the GitHub page time to open before starting the
                    // optional model download behind the browser.
                    kotlinx.coroutines.delay(2_500L)
                    enableSingAfterSupport()
                }
            },
        )
    }
    importPreview?.let { preview ->
        IosConfirmDialog(
            title = "Restore backup?",
            message = stringResource(
                R.string.restore_preview_body,
                preview.songs,
                preview.history,
                preview.playlists,
                preview.months,
                preview.settings,
                preview.from.ifBlank { backupUnknownVersionMessage },
                preview.at.ifBlank { backupUnknownDateMessage },
            ) + "\nSmart Playlists: ${preview.smartPlaylists}" +
                "\nListener Hub: " + (preview.gamification?.let { "Level ${it.level} · ${it.xp} XP · ${it.longestStreakDays} day best streak" }
                    ?: "Progress will be rebuilt from listening history") +
                "\n\n" + backupRestoreScopeMessage,
            confirmText = "Restore",
            dismissText = stringResource(R.string.cancel),
            onDismiss = { importPreview = null; pendingImportUri = null },
            onConfirm = {
                val uri = pendingImportUri
                importPreview = null
                pendingImportUri = null
                if (uri != null) backupScope.launch {
                    isImportingBackup = true
                    importStatus = backupRestoringMessage
                    try {
                        importStatus = Backup.importFrom(context, uri).fold(
                            onSuccess = {
                                importSucceededTemplate
                                    .replace("%1\$s", context.countOfMonths(it.months))
                                    .replace("%2\$s", it.from)
                                    .plus("\nListener Hub progress restored from listening history.")
                            },
                            onFailure = { importFailedTemplate.replace("%1\$s", context.backupFailureMessage(it, unknownErrorMessage)) },
                        )
                    } finally {
                        isImportingBackup = false
                    }
                }
            },
        )
    }

    // Asked before the picker opens rather than after a file is chosen: the
    // thing being confirmed is that this device's own history is about to be
    // thrown away, and that is true whichever file gets picked.
    if (confirmImport) {
        IosConfirmDialog(
            title = stringResource(R.string.import_backup_title),
            message = stringResource(R.string.import_backup_warning),
            confirmText = stringResource(R.string.choose_file),
            dismissText = stringResource(R.string.cancel),
            onDismiss = { confirmImport = false },
            onConfirm = {
                confirmImport = false
                importPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
        )
    }

    if (showPerformanceWarning) {
        IosConfirmDialog(
            title = stringResource(R.string.high_performance_before_enabling),
            message = stringResource(R.string.high_performance_battery_warning),
            confirmText = stringResource(R.string.open_battery_settings),
            dismissText = stringResource(R.string.cancel),
            onDismiss = { showPerformanceWarning = false },
            onConfirm = {
                showPerformanceWarning = false
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                val settingsIntent = intent.takeIf {
                    it.resolveActivity(context.packageManager) != null
                } ?: Intent(Settings.ACTION_SETTINGS)
                batterySettingsLauncher.launch(settingsIntent)
            },
        )
    }

    if (showExportBackupDialog) {
        MacOSAlertDialog(
            onDismissRequest = { showExportBackupDialog = false },
            title = { Text("Export your Audify data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your backup will include:", fontWeight = FontWeight.SemiBold)
                    Text("• Favorites and listening history\n• Regular playlists and Smart Playlist rules\n• Listening statistics\n• App preferences and appearance settings")
                    Text("Passwords, API tokens, downloaded audio, caches and device-specific folder or wallpaper access are excluded.")
                    Text("The backup is a portable JSON file. Keep it somewhere safe; anyone with the file can read the included listening data.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showExportBackupDialog = false
                    exportPicker.launch(Backup.suggestedName())
                }) { Text("Choose location") }
            },
            dismissButton = {
                TextButton(onClick = { showExportBackupDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (showYouTubeSyncDialog) {
        MacOSAlertDialog(
            onDismissRequest = { showYouTubeSyncDialog = false },
            title = { Text("YouTube Music sync") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose whether Audify may create and update Smart Playlists in the currently selected YouTube Music account. Your local playlists remain available when this is off.")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Sync Smart Playlists", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (syncSmartPlaylistsToYouTubeMusic) "Uploads are allowed for Smart Playlists only."
                                else "Nothing is uploaded while sync is off.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IosSwitch(
                            checked = syncSmartPlaylistsToYouTubeMusic,
                            onCheckedChange = AppSettings::setSyncSmartPlaylistsToYouTubeMusic,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Current account status", fontWeight = FontWeight.SemiBold)
                    if (youtubeSyncRefreshing) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    Text(
                        youtubeSyncStatus ?: "Checking sync status…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 9,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!signedIn) {
                        Text("Sign in to YouTube Music to start syncing. Enabling this setting now will not upload anything until an account is available.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showYouTubeSyncDialog = false }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = onRefreshYouTubeSync, enabled = !youtubeSyncRefreshing) {
                    Text(if (youtubeSyncRefreshing) "Refreshing…" else "Refresh status")
                }
            },
        )
    }

    if (showPerformanceConfirmation) {
        IosConfirmDialog(
            title = stringResource(R.string.enable_high_performance_title),
            message = stringResource(R.string.enable_high_performance_confirmation),
            confirmText = stringResource(R.string.enable),
            dismissText = stringResource(R.string.not_yet),
            onDismiss = { showPerformanceConfirmation = false },
            onConfirm = {
                showPerformanceConfirmation = false
                AppSettings.setHighPerformanceMode(true)
            },
        )
    }

    if (showListenBrainzTokenDialog) {
        var tokenInput by remember { mutableStateOf(listenBrainzToken) }
        MacOSAlertDialog(
            onDismissRequest = { showListenBrainzTokenDialog = false },
            title = { Text(stringResource(R.string.listenbrainz_token)) },
            text = {
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text(stringResource(R.string.api_token)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppSettings.setListenBrainzToken(tokenInput.trim())
                    showListenBrainzTokenDialog = false
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showListenBrainzTokenDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showLastfmLoginDialog) {
        var usernameInput by remember { mutableStateOf("") }
        var passwordInput by remember { mutableStateOf("") }
        var lastfmError by remember { mutableStateOf<String?>(null) }
        var lastfmLoading by remember { mutableStateOf(false) }
        MacOSAlertDialog(
            onDismissRequest = { if (!lastfmLoading) showLastfmLoginDialog = false },
            title = { Text(stringResource(R.string.lastfm_login)) },
            text = {
                Column {
                    if (lastfmError != null) {
                        Text(
                            text = lastfmError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text(stringResource(R.string.username)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text(stringResource(R.string.password)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        lastfmLoading = true
                        lastfmError = null
                        scrobbleScope.launch {
                            try {
                                // Use the credentials supplied for this build.
                                LastFM.initialize(
                                    apiKey = AppSettings.lastfmApiKey.value,
                                    secret = AppSettings.lastfmSecret.value,
                                )
                                LastFM.getMobileSession(usernameInput.trim(), passwordInput)
                                    .onSuccess { auth ->
                                        AppSettings.setLastfmSessionKey(auth.session.key)
                                        AppSettings.setLastfmUsername(auth.session.name)
                                        AppSettings.setLastfmEnabled(true)
                                        showLastfmLoginDialog = false
                                    }
                                    .onFailure { e ->
                                        lastfmError = e.message ?: loginFailedMessage
                                    }
                            } catch (e: Exception) {
                            lastfmError = e.message ?: loginFailedMessage
                            } finally {
                                lastfmLoading = false
                            }
                        }
                    },
                    enabled = !lastfmLoading && usernameInput.isNotBlank() && passwordInput.isNotBlank(),
                ) {
                    Text(stringResource(if (lastfmLoading) R.string.signing_in else R.string.sign_in))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLastfmLoginDialog = false }, enabled = !lastfmLoading) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

}

/** Opens [url] in the browser; shows the address instead when nothing can open it. */
private fun Context.openLink(url: String) {
    runCatching {
        startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        Toast.makeText(this, url, Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun AboutSettingsContent(
    version: String,
    modifier: Modifier,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val discordIcon = ImageVector.vectorResource(R.drawable.ic_discord)
    var feedbackKind by rememberSaveable { mutableStateOf("bug") }
    var showFeedbackDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        // The Stitch About page is an editorial, centered page — not the
        // standard SettingsPageTitle + settings-group template.
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.size(80.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    contentDescription = "Audify app logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                )
                Box(
                    Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface).padding(8.dp)
                        .clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                )
            }
            Text("Audify", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
            Surface(
                modifier = Modifier.padding(top = 8.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    Text("v$version · Stable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                "Built late at night with care. Free, ad-free music for listeners who respect craft.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.padding(top = 16.dp, bottom = 24.dp).widthIn(max = 320.dp),
            )
        }

        // Separate inset story card, matching the reference's Silent Impact block.
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).padding(8.dp), contentAlignment = Alignment.Center) {
                    Icon(SfIcons.HeartFill, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                    }
                    Text("Built late at night, shaped by you", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
                }
                Text(
                    "Audify is 100% independent. No tracking, no ads, no funding—just one person coding late at night for listeners who care about music.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp,
                )
            }
        }

        // One continuous action card, with the exact row order from Stitch.
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                AboutActionRow(discordIcon, "Join our Discord", "Meet other Audify listeners and talk with the dev.", MaterialTheme.colorScheme.primary) {
                    context.openLink("https://discord.gg/PUQ7BFryK")
                }
                AboutActionDivider()
                AboutActionRow(SfIcons.AutoAwesome, "Suggest a feature", "Have an idea for audio control or UI?", MaterialTheme.colorScheme.primary) {
                    feedbackKind = "feature"; showFeedbackDialog = true
                }
                AboutActionDivider()
                AboutActionRow(SfIcons.Bug, "Report a bug", "Something not working right? We fix it fast.", MaterialTheme.colorScheme.error) {
                    feedbackKind = "bug"; showFeedbackDialog = true
                }
                AboutActionDivider()
                AboutActionRow(SfIcons.Star, "Star on GitHub", "sachit1751-art/Audify · Keeps project alive", Color(0xFFFFB74D), trailingIcon = SfIcons.Open) {
                    context.openLink("https://github.com/sachit1751-art/Audify")
                }
                AboutActionDivider()
                AboutActionRow(SfIcons.Person, "Contact Core Developer", "sachit1771@gmail.com", MaterialTheme.colorScheme.onSurfaceVariant, trailingIcon = SfIcons.Person) {
                    context.openLink("mailto:sachit1771@gmail.com")
                }
                AboutActionDivider()
                AboutActionRow(SfIcons.Person, "Contact Lead Developer", "ziadshaker56@gmail.com", MaterialTheme.colorScheme.onSurfaceVariant, trailingIcon = SfIcons.Person) {
                    context.openLink("mailto:ziadshaker56@gmail.com")
                }
            }
        }

    }

    if (showFeedbackDialog) FeedbackDialog(kind = feedbackKind, onDismiss = { showFeedbackDialog = false })
}

@Composable
private fun AboutActionDivider() {
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    badge: String? = null,
    trailingIcon: ImageVector = SfIcons.ChevronRight,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (badge != null) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(badge, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.SemiBold)
            }
        }
        Icon(trailingIcon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
    }
}

/** One tappable link in the settings footer card. */
@Composable
private fun FooterLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = SfIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
    }
}

/** "3 months of listening" â€” the unit a backup is actually measured in. */
private fun Context.countOfMonths(months: Int): String = if (months == 0) {
    getString(R.string.no_listening_history)
} else {
    resources.getQuantityString(R.plurals.listening_month_count, months, months)
}

/** Translate storage/provider failures into a next step instead of exposing raw exceptions. */
private fun Context.backupFailureMessage(error: Throwable, unknown: String): String = when (error) {
    is Backup.RestoreRollbackException -> getString(R.string.backup_error_restore_rollback)
    is SecurityException -> getString(R.string.backup_error_access)
    is java.io.FileNotFoundException -> getString(R.string.backup_error_missing)
    is java.io.IOException -> getString(R.string.backup_error_io)
    is IllegalArgumentException -> getString(R.string.backup_error_invalid)
    is IllegalStateException -> getString(R.string.backup_error_generic)
    else -> unknown.ifBlank { getString(R.string.backup_error_generic) }
}

@Composable
private fun AudioQuality.localizedLabel(): String = stringResource(
    when (this) {
        AudioQuality.LOW -> R.string.low
        AudioQuality.MEDIUM -> R.string.medium
        AudioQuality.HIGH -> R.string.high
        AudioQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun DownloadQuality.localizedLabel(): String = stringResource(
    when (this) {
        DownloadQuality.STANDARD -> R.string.standard
        DownloadQuality.HIGH -> R.string.high
        DownloadQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun ThemeMode.localizedLabel(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.system
        ThemeMode.LIGHT -> R.string.light
        ThemeMode.DARK -> R.string.dark
    },
)

@Composable
private fun AppFont.localizedLabel(): String = when (this) {
    AppFont.DEFAULT -> stringResource(R.string.font_default)
    AppFont.SYSTEM -> stringResource(R.string.system)
    AppFont.SERIF -> "Serif"
    AppFont.LEGACY -> stringResource(R.string.font_legacy)
}

/** The typeface each [AppFont] sets, named under its label. */
@Composable
private fun AppFont.description(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default_subtitle
        AppFont.SYSTEM, AppFont.SERIF -> R.string.font_default_subtitle
        AppFont.LEGACY -> R.string.font_legacy_subtitle
    },
)

@Composable
private fun AutomixPerformanceMode.localizedLabel(): String = stringResource(
    when (this) {
        AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient
        AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced
        AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance
    },
)

/**
 * Hands the device's own effect panel this app's audio session.
 *
 * Shared with [EqualizerScreen], which offers the same escape hatch a second
 * time next to the equaliser it might be an alternative to.
 */
internal fun openEqualizer(context: Context, sessionId: Int) {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.no_equalizer), Toast.LENGTH_SHORT).show()
    }
}

/** Above this, the cache limit slider's subtitle warns rather than reassures. */
/** Storage management surface. Every displayed size is measured from the live cache. */
@Composable
private fun StorageUsagePanel(
    context: Context,
    songLimitBytes: Long,
    canvasLimitBytes: Long,
    automaticCleanup: Boolean,
    scope: kotlinx.coroutines.CoroutineScope,
    onSongLimitSelected: (Long) -> Unit,
    onCanvasLimitSelected: (Long) -> Unit,
) {
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val imageLoader = remember(context) { SingletonImageLoader.get(context) }
    var songBytes by remember { mutableStateOf(0L) }
    var songCount by remember { mutableIntStateOf(0) }
    var artworkBytes by remember { mutableStateOf(0L) }
    var artworkCount by remember { mutableIntStateOf(0) }
    var clipBytes by remember { mutableStateOf(0L) }
    var clipCount by remember { mutableIntStateOf(0) }
    var selectedSongs by rememberSaveable { mutableStateOf(true) }
    var selectedArtwork by rememberSaveable { mutableStateOf(true) }
    var selectedClips by rememberSaveable { mutableStateOf(true) }
    var songSlider by remember(songLimitBytes) { mutableStateOf(if (songLimitBytes == AppSettings.UNLIMITED_CACHE_LIMIT_BYTES) 10752f else (songLimitBytes / (1024 * 1024)).toFloat()) }
    var clipSlider by remember(canvasLimitBytes) { mutableStateOf((canvasLimitBytes / (1024 * 1024)).toFloat()) }
    var cleanupAgeMenuExpanded by rememberSaveable { mutableStateOf(false) }
    val cleanupAgeDays by AppSettings.automaticCacheCleanupAgeDays.collectAsStateWithLifecycle()
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var operationInProgress by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val stats = withContext(Dispatchers.IO) {
                val imageDir = java.io.File(context.cacheDir, "image_cache")
                val remoteArtDir = java.io.File(context.cacheDir, "remote_art")
                Triple(
                    AudioCache.usedBytes() to AudioCache.cachedSongs().size,
                    (cacheDirectoryBytes(imageDir) + cacheDirectoryBytes(remoteArtDir)) to
                        (cacheDirectoryFileCount(imageDir) + cacheDirectoryFileCount(remoteArtDir)),
                    CanvasCache.usedBytes() to CanvasCache.clipCount(),
                )
            }
            songBytes = stats.first.first; songCount = stats.first.second
            artworkBytes = stats.second.first; artworkCount = stats.second.second
            clipBytes = stats.third.first; clipCount = stats.third.second
            delay(2_000)
        }
    }

    val totalBytes = songBytes + artworkBytes + clipBytes
    val selectedBytes = (if (selectedSongs) songBytes else 0L) + (if (selectedArtwork) artworkBytes else 0L) + (if (selectedClips) clipBytes else 0L)
    val hasSelection = selectedBytes > 0L
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val songTint by animateColorAsState(MaterialTheme.colorScheme.primary, tween(MotionTokens.duration(reduceAnimation, MotionTokens.STANDARD_MS)), label = "storageSongTint")
    val artworkTint by animateColorAsState(MaterialTheme.colorScheme.tertiary, tween(MotionTokens.duration(reduceAnimation, MotionTokens.STANDARD_MS)), label = "storageArtworkTint")
    val clipsTint by animateColorAsState(MaterialTheme.colorScheme.secondary, tween(MotionTokens.duration(reduceAnimation, MotionTokens.STANDARD_MS)), label = "storageClipsTint")
    val trackTint by animateColorAsState(MaterialTheme.colorScheme.surfaceVariant, tween(MotionTokens.duration(reduceAnimation, MotionTokens.STANDARD_MS)), label = "storageTrackTint")

    @Composable
    fun StorageActionButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
        androidx.compose.material3.Button(
            onClick = onClick,
            enabled = enabled && !operationInProgress,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = muted,
            ),
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Text(text, maxLines = 1) }
    }

    @Composable
    fun CacheRow(checked: Boolean, title: String, detail: String, bytes: Long, onChecked: (Boolean) -> Unit) {
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).animateContentSize(tween(MotionTokens.duration(reduceAnimation, MotionTokens.QUICK_MS))).toggleable(value = checked, role = Role.Checkbox, onValueChange = onChecked).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = checked, onCheckedChange = null)
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatStoredBytes(bytes), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                val percent = if (totalBytes > 0L) bytes.toDouble() / totalBytes * 100.0 else 0.0
                Text("${"%.1f".format(java.util.Locale.ROOT, percent)}%", style = MaterialTheme.typography.labelSmall, color = muted)
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        // 1. Compact usage summary block, following the reference's separate-card hierarchy.
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, borderColor.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                .animateContentSize(tween(MotionTokens.duration(reduceAnimation, MotionTokens.STANDARD_MS))).padding(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Cache used", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(formatStoredBytes(totalBytes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text("Audio, artwork and animated covers", style = MaterialTheme.typography.bodySmall, color = muted)
            val songWeight by animateFloatAsState(songBytes.coerceAtLeast(0L).toFloat(), tween(MotionTokens.duration(reduceAnimation, MotionTokens.EXPRESSIVE_MS)), label = "songCacheSegment")
            val artworkWeight by animateFloatAsState(artworkBytes.coerceAtLeast(0L).toFloat(), tween(MotionTokens.duration(reduceAnimation, MotionTokens.EXPRESSIVE_MS)), label = "artworkCacheSegment")
            val clipsWeight by animateFloatAsState(clipBytes.coerceAtLeast(0L).toFloat(), tween(MotionTokens.duration(reduceAnimation, MotionTokens.EXPRESSIVE_MS)), label = "clipsCacheSegment")
            Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(trackTint)) {
                if (totalBytes > 0L) {
                    if (songBytes > 0) Box(Modifier.weight(songWeight.coerceAtLeast(0.001f)).fillMaxSize().background(songTint))
                    if (artworkBytes > 0) Box(Modifier.weight(artworkWeight.coerceAtLeast(0.001f)).fillMaxSize().background(artworkTint))
                    if (clipBytes > 0) Box(Modifier.weight(clipsWeight.coerceAtLeast(0.001f)).fillMaxSize().background(clipsTint))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(
                    Triple("Audio", songBytes, songTint),
                    Triple("Artwork", artworkBytes, artworkTint),
                    Triple("Clips", clipBytes, clipsTint),
                ).forEach { (label, bytes, tint) ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(tint))
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
                            Text(formatStoredBytes(bytes), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
            Text("Audio cache limit: ${if (songLimitBytes == AppSettings.UNLIMITED_CACHE_LIMIT_BYTES) "Unlimited" else formatCacheSize((songLimitBytes / (1024 * 1024)).toInt())}", style = MaterialTheme.typography.labelSmall, color = muted)
        }

        // 2. Selectable cache categories and one explicit bulk-clear action.
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, borderColor.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                .animateContentSize(tween(MotionTokens.duration(reduceAnimation, MotionTokens.STANDARD_MS))).padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text("Manage cache", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 8.dp))
            CacheRow(selectedSongs, "Song audio", "$songCount cached tracks", songBytes) { selectedSongs = it }
            HorizontalDivider(color = borderColor.copy(alpha = 0.18f))
            CacheRow(selectedArtwork, "Artwork", "$artworkCount cached images", artworkBytes) { selectedArtwork = it }
            HorizontalDivider(color = borderColor.copy(alpha = 0.18f))
            CacheRow(selectedClips, "Animated covers", "$clipCount cached clips", clipBytes) { selectedClips = it }
            Text("Synced lyrics and metadata are not stored in a separate disposable cache.", style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.padding(vertical = 8.dp))
            StorageActionButton(
            text = if (operationInProgress) "Clearing…" else if (hasSelection) "Clear selected · ${formatStoredBytes(selectedBytes)}" else "Select caches to clear",
            enabled = hasSelection,
            onClick = {
                val clearSongs = selectedSongs && songBytes > 0L
                val clearArtwork = selectedArtwork && artworkBytes > 0L
                val clearClips = selectedClips && clipBytes > 0L
                val clearedBytes = selectedBytes
                operationInProgress = true
                statusMessage = null
                scope.launch {
                    try {
                        if (clearSongs) AudioCache.clear()
                        withContext(Dispatchers.IO) {
                            if (clearClips) CanvasCache.clear()
                            if (clearArtwork) {
                                imageLoader.memoryCache?.clear()
                                imageLoader.diskCache?.clear()
                                java.io.File(context.cacheDir, "remote_art").deleteRecursively()
                            }
                        }
                        selectedSongs = false; selectedArtwork = false; selectedClips = false
                        statusIsError = false
                        statusMessage = "Cleared ${formatStoredBytes(clearedBytes)} of selected cache."
                    } catch (error: Exception) {
                        statusIsError = true
                        statusMessage = "Couldn’t clear cache: ${error.localizedMessage ?: "operation failed"}"
                    } finally {
                        operationInProgress = false
                    }
                }
            })
            Text("Saved downloads and playlists are not affected.", style = MaterialTheme.typography.bodySmall, color = muted)
            AnimatedVisibility(
                visible = statusMessage != null,
                enter = if (reduceAnimation) {
                    fadeIn(tween(MotionTokens.QUICK_MS))
                } else {
                    fadeIn(androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMedium)) +
                        expandVertically(androidx.compose.animation.core.spring(dampingRatio = 0.88f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))
                },
                exit = if (reduceAnimation) {
                    fadeOut(tween(MotionTokens.QUICK_MS))
                } else {
                    fadeOut(androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessHigh)) +
                        shrinkVertically(androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = androidx.compose.animation.core.Spring.StiffnessMedium))
                },
            ) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background((if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary).copy(alpha = 0.10f))
                    .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (statusIsError) Icons.Rounded.Info else Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(statusMessage.orEmpty(), modifier = Modifier.padding(start = 8.dp),
                        color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // 3. Cache limits are visually isolated from destructive actions.
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, borderColor.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                .padding(16.dp),
        ) {
        Text("Cache limits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Choose how much space Audify can use for temporary media.", style = MaterialTheme.typography.bodySmall, color = muted)
        Text("Song cache limit", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(if (songSlider >= 10752f) "Unlimited" else formatCacheSize(songSlider.toInt()), color = accent, style = MaterialTheme.typography.labelLarge)
        IosSlider(
            value = songSlider,
            onValueChange = { songSlider = it },
            valueRange = 512f..10752f,
            steps = 39,
            onValueChangeFinished = {
                onSongLimitSelected(if (songSlider >= 10752f) AppSettings.UNLIMITED_CACHE_LIMIT_BYTES else songSlider.toLong() * 1024 * 1024)
                statusIsError = false
                statusMessage = "Song cache limit saved."
            },
            modifier = Modifier.fillMaxWidth(),
            activeColor = accent,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("512 MB", color = muted, style = MaterialTheme.typography.labelSmall); Text("10 GB+", color = muted, style = MaterialTheme.typography.labelSmall)
        }
        HorizontalDivider(color = borderColor.copy(alpha = 0.18f))
        Text("Animated cover cache limit", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(formatCacheSize(clipSlider.toInt()), color = accent, style = MaterialTheme.typography.labelLarge)
        IosSlider(
            value = clipSlider,
            onValueChange = { clipSlider = it },
            valueRange = 128f..5120f,
            steps = 38,
            onValueChangeFinished = {
                onCanvasLimitSelected(clipSlider.toLong() * 1024 * 1024)
                statusIsError = false
                statusMessage = "Animated cover cache limit saved."
            },
            modifier = Modifier.fillMaxWidth(),
            activeColor = accent,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("128 MB", color = muted, style = MaterialTheme.typography.labelSmall); Text("5 GB", color = muted, style = MaterialTheme.typography.labelSmall)
        }
        }

        // 4. Maintenance tools form their own block, separate from cache sizing.
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, borderColor.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                .padding(16.dp),
        ) {
        Text("Cache maintenance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Automatic cleanup", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("Remove expired temporary cache files.", style = MaterialTheme.typography.bodySmall, color = muted)
                }
                IosSwitch(checked = automaticCleanup, onCheckedChange = {
                    AppSettings.setAutomaticCacheCleanup(it)
                    statusIsError = false
                    statusMessage = if (it) "Automatic cleanup enabled." else "Automatic cleanup disabled."
                })
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Remove temporary files after", fontWeight = FontWeight.SemiBold)
                    Text("Choose an expiry period", style = MaterialTheme.typography.bodySmall, color = muted)
                }
                Box(
                    modifier = Modifier.width(160.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Surface(
                        onClick = { cleanupAgeMenuExpanded = true },
                        modifier = Modifier.heightIn(min = 42.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.38f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                if (cleanupAgeDays == 1) "1 day" else "$cleanupAgeDays days",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(Icons.Rounded.ExpandMore, contentDescription = "Choose cleanup period", tint = muted)
                        }
                    }
                    DropdownMenu(
                        expanded = cleanupAgeMenuExpanded,
                        onDismissRequest = { cleanupAgeMenuExpanded = false },
                        modifier = Modifier.width(160.dp),
                        shape = RoundedCornerShape(10.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 2.dp,
                        shadowElevation = 10.dp,
                    ) {
                        listOf(1, 7, 14, 30).forEach { days ->
                            DropdownMenuItem(
                                text = { Text(if (days == 1) "1 day" else "$days days") },
                                onClick = {
                                    AppSettings.setAutomaticCacheCleanupAgeDays(days)
                                    cleanupAgeMenuExpanded = false
                                },
                                trailingIcon = if (cleanupAgeDays == days) {
                                    { Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = accent) }
                                } else null,
                            )
                        }
                    }
                }
            }
            StorageActionButton(text = "Run cleanup now", onClick = {
                operationInProgress = true
                scope.launch {
                    try {
                        CacheCleanupScheduler.runNow(context)
                        withContext(Dispatchers.IO) {
                            val expiryMs = cleanupAgeDays.toLong() * 24 * 60 * 60 * 1000
                            CanvasCache.cleanupExpired(expiryMs)
                            com.music.audify.data.remote.RemoteArtworkStore.cleanupExpired(context, expiryMs)
                        }
                        statusIsError = false
                        statusMessage = "Expired temporary media cleaned."
                    } catch (error: Exception) {
                        statusIsError = true
                        statusMessage = "Cleanup failed: ${error.localizedMessage ?: "operation failed"}"
                    } finally {
                        operationInProgress = false
                    }
                }
            })
        }
    }

}

/** A dedicated, playable grid for playlists hidden from the Home feed. */
@Composable
fun HiddenPlaylistsScreen(
    contentPadding: PaddingValues,
    onOpenPlaylist: (browseId: String, title: String, subtitle: String, thumbnailUrl: String?) -> Unit,
) {
    val hiddenPlaylists by AppSettings.hiddenHomePlaylists.collectAsStateWithLifecycle()
    if (hiddenPlaylists.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(SfIcons.PlaylistPlay, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(16.dp))
            Text("No hidden playlists", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Playlists you hide from Home will appear here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Hidden playlists", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${hiddenPlaylists.size} ${if (hiddenPlaylists.size == 1) "playlist" else "playlists"} hidden from your Home feed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(hiddenPlaylists.toList(), key = { it.first }) { (browseId, playlist) ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { onOpenPlaylist(browseId, playlist.title, playlist.subtitle, playlist.thumbnailUrl) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!playlist.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = playlist.thumbnailUrl,
                            contentDescription = "${playlist.title} playlist cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            SfIcons.PlaylistPlay,
                            contentDescription = "Playlist artwork unavailable",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Open playlist", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    playlist.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    minLines = 2,
                    modifier = Modifier.clickable {
                        onOpenPlaylist(browseId, playlist.title, playlist.subtitle, playlist.thumbnailUrl)
                    },
                )
                Text(
                    playlist.subtitle.ifBlank { "Playlist" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                TextButton(
                    onClick = { AppSettings.restoreHomePlaylist(browseId) },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                ) { Text("Restore to Home") }
            }
        }
    }
}

private fun cacheDirectoryBytes(directory: java.io.File): Long =
    if (!directory.exists()) 0L else directory.walkTopDown().filter { it.isFile }.sumOf { it.length() }

private fun cacheDirectoryFileCount(directory: java.io.File): Int =
    if (!directory.exists()) 0 else directory.walkTopDown().count { it.isFile }

private const val CACHE_WARNING_MB = 2048

/**
 * Where the cache limit slider's "Unlimited" stop sits: one 512MB step past
 * [AppSettings.MAX_CACHE_LIMIT_BYTES], so the fixed sizes keep their positions.
 */
private const val CACHE_UNLIMITED_STOP_MB = 10 * 1024 + 512

/** "512 MB", "2 GB", "2.5 GB" â€” whichever reads more naturally at that size. */
private fun formatCacheSize(mb: Int): String {
    if (mb < 1024) return "$mb MB"
    val gb = mb / 1024f
    return if (gb == gb.toInt().toFloat()) "${gb.toInt()} GB" else "%.1f GB".format(Locale.ROOT, gb)
}

/** "850 KB", "42.3 MB", "1.20 GB" â€” the exact size stored, finer than [formatCacheSize]. */
private fun formatStoredBytes(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.2f GB".format(Locale.ROOT, gb)
        mb >= 1.0 -> "%.1f MB".format(Locale.ROOT, mb)
        kb >= 1.0 -> "%.0f KB".format(Locale.ROOT, kb)
        else -> "$bytes B"
    }
}

/** Who you're signed in as, straight from YouTube Music's account menu. */
@Composable
internal fun AccountCard(
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onClick: (() -> Unit)? = null,
    /** Sits inside a [SettingsGroup] that already supplies the card, so draws none of its own. */
    grouped: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (grouped) {
                    Modifier
                } else {
                    Modifier
                        .padding(horizontal = GROUP_INSET)
                        .clip(GroupShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                },
            )
            .then(
                when {
                    signedIn && onClick != null -> Modifier.clickable(onClick = onClick)
                    !signedIn -> Modifier.clickable(onClick = onSignIn)
                    else -> Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (account?.thumbnailUrl != null) {
            AsyncImage(
                model = account.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape).thumbnailBorder(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SfIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = account?.name
                    ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = account?.email?.takeIf { it.isNotBlank() }
                    ?: stringResource(
                        if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!signedIn) {
            Spacer(Modifier.width(8.dp))
            Chevron()
        }
    }
}

/**
 * A setting the bit-perfect output bypasses, faded and closed to touch while
 * that output is ready. With the mode on but its DAC unplugged the setting
 * works, and looks it.
 *
 * Only the touches that would change something are taken, so the page still
 * scrolls when a swipe starts on one of these rows: the press and the
 * release (no ripple, no click, no switch flip) and a sideways drag (no
 * slider). A vertical drag is left alone, and the list's scrolling still
 * starts from a press that was taken, so it scrolls as from any other row.
 */
@Composable
private fun BypassedByBitPerfect(bypassed: Boolean, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(if (bypassed) 0.38f else 1f, label = "bypassed")
    // A Column, not a Box: a row can be several stacked pieces (a title row
    // and its control), and a Box would draw them over one another.
    Column(
        Modifier
            .alpha(alpha)
            .then(
                if (bypassed) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).consume()
                            var sideways: Boolean? = null
                            var travel = Offset.Zero
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { change ->
                                    when {
                                        change.changedToUpIgnoreConsumed() -> change.consume()
                                        change.positionChanged() -> {
                                            travel += change.positionChange()
                                            if (sideways == null && travel.getDistance() > viewConfiguration.touchSlop / 2) {
                                                sideways = abs(travel.x) > abs(travel.y)
                                            }
                                            if (sideways == true) change.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }
}

@Composable
private fun BitPerfectMode.localizedLabel(): String = stringResource(
    when (this) {
        BitPerfectMode.OFF -> R.string.off
        BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
        BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
        BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
    },
)

/** Whether this phone can use [this] at all, independent of what is plugged in. */
private val BitPerfectMode.isSupported: Boolean
    get() = when (this) {
        BitPerfectMode.OFF -> true
        BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
        BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
        BitPerfectMode.USB_DIRECT -> true
    }

@Composable
private fun BitPerfectMode.description(): String = stringResource(
    when {
        this == BitPerfectMode.USB_ANDROID && !isSupported -> R.string.bit_perfect_requires_android_14
        this == BitPerfectMode.DAP_EXCLUSIVE && !isSupported -> R.string.bit_perfect_requires_android_8_1
        this == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
        this == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
        this == BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct_subtitle
        else -> R.string.bit_perfect_mode_dap_exclusive_subtitle
    },
)

/**
 * What the exclusive output is doing now, rather than what was asked of it:
 * a mode can be on while the playing track still goes through the mixer.
 */
@Composable
private fun bitPerfectSubtitle(mode: BitPerfectMode, status: BitPerfectOutput.Status): String = when {
    mode == BitPerfectMode.OFF || !mode.isSupported -> mode.description()
    status.active && status.dacLimited -> stringResource(
        R.string.bit_perfect_status_dac_limited,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.active && !status.exact -> stringResource(
        R.string.bit_perfect_status_inexact,
        status.deviceName.orEmpty(),
    )
    status.active -> stringResource(
        R.string.bit_perfect_status_active,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.fallbackReason != null -> stringResource(R.string.bit_perfect_status_unavailable, status.fallbackReason)
    else -> stringResource(R.string.bit_perfect_status_waiting)
}

// ---- Building blocks --------------------------------------------------------

internal val GroupShape = RoundedCornerShape(16.dp)
internal val GROUP_INSET = 16.dp
internal val ROW_INSET = 16.dp
internal val ICON_SIZE = 22.dp
internal val ICON_SLOT_WIDTH = 36.dp
internal val ICON_GAP = 16.dp

/** Where a row's text starts â€” dividers are inset to match, as on iOS. */
internal val TEXT_INSET = ROW_INSET + ICON_SLOT_WIDTH + 10.dp

/**
 * What is typed into the field under the Settings title, and whether anything
 * on the screen has answered to it.
 *
 * A blank query matches everything, so the screen with the field untouched is
 * the screen as it was before there was a field. Rows ask [matches] as they
 * are composed; the empty state at the foot of the list reads [anyMatch] after
 * every group has had its turn, which is why this is made fresh on each pass
 * rather than remembered.
 */
private class SettingsSearch(
    private val query: String,
    /** Drawing one category's page rather than the main one: its top bar names it. */
    val inPage: Boolean = false,
) {
    // Trimmed, because a trailing space is a typo rather than a search for
    // something ending in one â€” and on a phone keyboard it is one keystroke
    // away from every word typed.
    var anyMatch = false
        private set

    fun matches(vararg keywords: String?): Boolean {
        val hit = settingsSearchMatches(query, *keywords)
        if (hit) anyMatch = true
        return hit
    }
}

/** Collects the rows of one group that survived the search. */
private class SettingsGroupScope(
    private val search: SettingsSearch,
    private val header: String?,
) {
    class Entry(val divided: Boolean, val content: @Composable () -> Unit)

    val entries = mutableListOf<Entry>()

    /**
     * One searchable setting. [keywords] is everything somebody might type
     * looking for it: its title at least, plus whatever its subtitle or the
     * controls under it say that the title doesn't â€” "Spotify", say, for the
     * canvas link that lives under Animated cover art.
     *
     * [divided] is false for the rows drawn as part of the row above them
     * rather than as settings in their own right, so they keep hugging their
     * parent when both survive the filter.
     */
    fun row(
        vararg keywords: String?,
        divided: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        // The header counts for every row beneath it: searching "playback"
        // should turn up the playback group entire, not nothing at all.
        if (search.matches(header, *keywords)) entries += Entry(divided, content)
    }
}

/**
 * A [SettingsGroup] whose rows are filtered by the search field, and which
 * takes itself off the screen when none of them are left. Dividers fall
 * between the rows that survived rather than around the gaps left by the ones
 * that didn't, so a filtered card is indistinguishable from a hand-written one.
 *
 * Inline so [content] is not a restartable lambda of its own. It only collects
 * rows into [SettingsGroupScope.entries], and drawing them happens here: as its
 * own recompose scope, a setting it reads â€” Automix hiding the crossfade
 * slider, say â€” re-ran it alone, filling a list nothing redrew, and the row
 * only came or went whenever something else recomposed the screen.
 */
@Composable
private fun SearchableSettingsGroup(
    search: SettingsSearch,
    header: String? = null,
    footer: String? = null,
    topSpacing: Dp = 16.dp,
    rowDivider: @Composable () -> Unit = { RowDivider() },
    content: @Composable SettingsGroupScope.() -> Unit,
) {
    val scope = SettingsGroupScope(search, header)
    scope.content()
    if (scope.entries.isEmpty()) return
    // A category's page is titled by its large heading; the header over its
    // first card would only say the same word again. The card takes the
    // header's place, straight under the heading, as on Account's page.
    val inPageHeader = header != null && search.inPage
    SettingsGroup(
        header = header.takeUnless { inPageHeader },
        footer = footer,
        topSpacing = if (inPageHeader) 0.dp else topSpacing,
    ) {
        scope.entries.forEachIndexed { index, entry ->
            when {
                index > 0 && entry.divided -> rowDivider()
                // An undivided row is drawn tight to the top because something
                // it belongs to is usually above it. Filtered down to itself it
                // has nothing to sit under, so it is given that room back.
                index == 0 && !entry.divided -> Spacer(Modifier.height(8.dp))
            }
            entry.content()
        }
    }
}

/** The large page heading beneath the compact title in the floating top bar. */
@Composable
internal fun SettingsPageTitle(text: String) {
    LargePageHeading(
        title = text,
        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
    )
}

/**
 * One inset card of rows, with an uppercase header above and an optional
 * plain-language [footer] below. Rows are separated by [RowDivider].
 */
@Composable
internal fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    /** Room above the card, where there is no [header] to provide it. */
    topSpacing: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    if (header != null) {
        Text(
            text = header.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 8.dp,
                end = GROUP_INSET,
                top = 16.dp,
                bottom = 8.dp,
            ),
        )
    } else {
        Spacer(Modifier.height(topSpacing))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            // Settings is a stable, flat page. Liquid Glass belongs to the
            // floating navigation surfaces; applying its tint to every group
            // made the Settings palette shift when the global toggle changed.
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                GroupShape,
            ),
    ) {
        content()
    }
    if (footer != null) {
        Text(
            text = footer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 8.dp,
                end = GROUP_INSET + 8.dp,
                top = 8.dp,
            ),
        )
    }
}

@Composable
internal fun RowDivider() {
    // A consistent, quiet rule separates every setting row without turning
    // the card into a high-contrast table. Keep the same component shared by
    // Settings and dedicated configuration screens such as Sources.
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.58f)),
    )
}

/**
 * The standard row: glyph, title, optional subtitle, and on the right either
 * [trailing] (a switch, say) or the current [value] followed by a chevron.
 *
 * [iconPainter] is for the handful of rows whose glyph is a drawable rather
 * than a Material icon â€” the Dolby double-D, which is a mark and not something
 * to approximate with the nearest speaker outline. Exactly one of it and [icon]
 * is expected; the painter wins where both are given.
 */
@Composable
internal fun SettingsRow(
    icon: ImageVector? = null,
    iconTint: Color? = null,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    iconPainter: Painter? = null,
    iconPainterTile: Boolean = false,
    onClick: (() -> Unit)? = null,
    toggleableValue: Boolean? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                when {
                    toggleableValue != null && onClick != null -> Modifier.toggleable(
                        value = toggleableValue,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = { onClick() },
                    )
                    onClick != null -> Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    else -> Modifier
                },
            )
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        // Keep leading artwork and trailing controls centred against the full
        // row height, including rows with multi-line descriptions.
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconPainter != null || icon != null) {
            Box(
                modifier = Modifier.width(ICON_SLOT_WIDTH).height(ICON_SIZE),
                contentAlignment = Alignment.Center,
            ) {
                if (iconPainter != null) {
                    // Preserve official multi-colour provider artwork; vector
                    // settings glyphs continue to use the theme accent below.
                    if (iconPainterTile) {
                        Box(
                            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .padding(4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = iconPainter,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        Image(
                            painter = iconPainter,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(ICON_SIZE),
                        )
                    }
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint ?: MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(ICON_SIZE),
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) {
            trailing()
        } else if (value != null || onClick != null) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
            }
            Chevron()
        }
    }
}

/**
 * A toggle that reads as part of the option above it rather than a setting
 * of its own: no icon, no divider, and pulled up close against its parent
 * instead of getting the same breathing room a full [SettingsRow] gets.
 */
@Composable
internal fun SettingsSubRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.45f)
            .padding(start = ROW_INSET, end = ROW_INSET, top = 0.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

/** Marks the connection whose ceiling is actually in force right now. */
@Composable
internal fun Badge(text: String) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
internal fun Chevron() {
    Icon(
        SfIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.size(20.dp),
    )
}

/** A continuous setting: label and current value on one line, track beneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderRow(
    icon: ImageVector,
    title: String,
    value: String,
    sliderValue: Float,
    onSliderValue: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    subtitle: String? = null,
) {
    // The thumb is a glass lens over the bar (see IosSlider); only the fill
    // takes the accent.
    Column(Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 16.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
            Spacer(Modifier.width(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Bare track: the step ticks and the end-stop dot are noise when the
        // value is already spelled out on the line above.
        IosSlider(
            value = sliderValue,
            onValueChange = onSliderValue,
            valueRange = valueRange,
            steps = steps,
            activeColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),
        )
    }
}

/** Sign out: centered, accent-coloured, no glyph â€” the shape of a real one. */
@Composable
internal fun DestructiveRow(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Sliding pill selector, for the handful of settings with two or three states â€”
 * and the Search tab's source switcher. See [PillSegmentedControl].
 */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    PillSegmentedControl(options, selectedIndex, onSelect, modifier, enabled)
}

/** The original 1.9.2 selector, retained specifically for Theme and Font. */
@Composable
private fun ClassicSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.outline)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val chosen = index == selectedIndex
            val pill by animateColorAsState(
                targetValue = if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent,
                animationSpec = tween(150),
                label = "classicSegmentPill",
            )
            val labelColor by animateColorAsState(
                targetValue = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(150),
                label = "classicSegmentLabel",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(pill)
                    .clickable(enabled = enabled) {
                        if (!chosen) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(index)
                        }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SharedWithMeScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(SharedWithMeStore.getAll(context)) }
    LaunchedEffect(Unit) { entries = SharedWithMeStore.getAll(context) }

    if (entries.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(SfIcons.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(38.dp))
            Spacer(Modifier.height(16.dp))
            Text("Nothing shared yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        return
    }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
    ) {
        items(entries.size) { index ->
            val entry = entries[index]
            SettingsRow(
                icon = SfIcons.MusicNote,
                title = entry.title.ifBlank { "Unknown track" },
                subtitle = listOf(
                    entry.artist,
                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                        .format(java.util.Date(entry.openedAt)),
                ).filter(String::isNotBlank).joinToString(" · "),
            )
            if (index != entries.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp, end = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                )
            }
        }
    }
}

/** Requests the app's declared runtime permissions only after an explicit user action. */
@Composable
private fun PermissionManagerSettingsSection(context: Context) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var showPermissionConfirmation by remember { mutableStateOf(false) }

    val requestedPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= 33) {
                add("Music and audio" to android.Manifest.permission.READ_MEDIA_AUDIO)
                add("Notifications" to android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add("Music and audio" to android.Manifest.permission.READ_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT <= 28) {
                    add("Save audio to shared storage" to android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
            add("Microphone · music recognition" to android.Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 31) {
                add("Nearby Bluetooth devices" to android.Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { refreshKey++ }
    val permissionStates = remember(refreshKey, requestedPermissions) {
        requestedPermissions.map { (label, permission) ->
            Triple(label, permission, androidx.core.content.ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED)
        }
    }
    val grantedCount = permissionStates.count { it.third }
    val installUnknownAppsAllowed = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    SettingsRow(
        icon = SfIcons.Lock,
        title = "Permission Manager",
        subtitle = "$grantedCount/${permissionStates.size} permissions granted",
        value = if (expanded) "Hide" else "Manage",
        onClick = { expanded = !expanded; refreshKey++ },
    )
    if (expanded) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(
                "APP PERMISSIONS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
            )
            permissionStates.forEach { (label, _, granted) ->
                val permissionIcon = when {
                    label.startsWith("Music and audio") -> SfIcons.MusicNote
                    label.startsWith("Notifications") -> Icons.Rounded.Notifications
                    label.startsWith("Microphone") -> Icons.Rounded.Mic
                    label.startsWith("Nearby Bluetooth") -> SfIcons.Bluetooth
                    else -> SfIcons.Lock
                }
                PermissionManagerStatusRow(
                    icon = permissionIcon,
                    title = label.substringBefore(" ·"),
                    status = if (granted) "Allowed" else "Not granted",
                    granted = granted,
                    optional = label.contains("optional", ignoreCase = true) ||
                        label.startsWith("Microphone") || label.startsWith("Nearby Bluetooth"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = { showPermissionConfirmation = true },
                    enabled = permissionStates.any { !it.third },
                ) {
                    Text(if (permissionStates.any { !it.third }) "Request permissions" else "All permissions allowed")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Text(
                "SPECIAL ACCESS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
            )
            if (Build.VERSION.SDK_INT >= 26) {
                PermissionManagerActionRow(
                    icon = Icons.Rounded.Apps,
                    title = "Install unknown apps",
                    status = if (installUnknownAppsAllowed) "Allowed" else "Off",
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            },
                        )
                    },
                )
            }
            PermissionManagerActionRow(
                icon = Icons.Rounded.SmartDisplay,
                title = "Picture-in-Picture",
                onClick = {
                    val pipSettings = Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS").apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    runCatching { context.startActivity(pipSettings) }.onFailure {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            },
                        )
                    }
                },
            )
            PermissionManagerActionRow(
                icon = SfIcons.Extension,
                title = "Supported music links",
                onClick = {
                    val linkSettings = if (Build.VERSION.SDK_INT >= 31) {
                        Intent("android.settings.APP_OPEN_BY_DEFAULT_SETTINGS").apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    } else {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    }
                    runCatching { context.startActivity(linkSettings) }.onFailure {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            },
                        )
                    }
                },
                actionLabel = "Link settings",
            )
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        },
                    )
                },
                modifier = Modifier.align(Alignment.End),
            ) { Text("More app settings") }
        }
    }

    if (showPermissionConfirmation) {
        GlassConfirmDialog(
            title = "Continue to permission request?",
            message = "Android will ask for the permissions that are not allowed. Optional access can be declined.",
            confirmLabel = "Continue",
            dismissLabel = "Cancel",
            onConfirm = {
                showPermissionConfirmation = false
                val missing = permissionStates.filterNot { it.third }.map { it.second }
                if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
            },
            onDismiss = { showPermissionConfirmation = false },
        )
    }
}

@Composable
private fun PermissionManagerStatusRow(
    icon: ImageVector,
    title: String,
    status: String,
    granted: Boolean,
    optional: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        if (optional) {
            Text("Optional", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = if (granted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                status,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PermissionManagerActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    status: String? = null,
    actionLabel: String = "Open",
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        if (status != null) {
            Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onClick) { Text(actionLabel) }
    }
}

// ---- Pages ------------------------------------------------------------------

/**
 * The groups of Settings that are pages of their own, in the order the main
 * page lists them. Account, Listen Together and Audio quality aren't here:
 * they stay on the main page, where they always were.
 */
enum class SettingsCategory(@param:StringRes val title: Int) {
    DOWNLOADS(R.string.downloads),
    PLAYBACK(R.string.playback),
    APPEARANCE(R.string.appearance),
    PERFORMANCE(R.string.performance),
    LOCAL_MUSIC(R.string.local_music),
    STORAGE(R.string.storage),
    PRIVACY_AND_DATA(R.string.settings_privacy_data),
    BACKUP(R.string.backup),
    UPDATES(R.string.updates),
    MISCELLANEOUS(R.string.miscellaneous),
    LANGUAGE(R.string.language),
    ADVANCED(R.string.advanced_options),
    ABOUT(R.string.about),
    CONTENT(R.string.content_feed),
    ;

    val icon: ImageVector
        get() = when (this) {
            DOWNLOADS -> Icons.Rounded.Download
            PLAYBACK -> Icons.Rounded.SmartDisplay
            APPEARANCE -> Icons.Rounded.Brightness4
            PERFORMANCE -> Icons.Rounded.BarChart
            LOCAL_MUSIC -> Icons.Rounded.Folder
            STORAGE -> Icons.Rounded.Storage
            PRIVACY_AND_DATA -> Icons.Rounded.VisibilityOff
            BACKUP -> Icons.Rounded.FileUpload
            UPDATES -> Icons.Rounded.Download
            MISCELLANEOUS -> Icons.Rounded.Apps
            LANGUAGE -> Icons.Rounded.Language
            ADVANCED -> Icons.Rounded.Extension
            ABOUT -> Icons.Rounded.Info
            CONTENT -> SfIcons.FilterAlt
        }
}

/** The settings whose options are a page of their own â€” see [SettingsChoicePage]. */
enum class SettingsChoiceKind(@param:StringRes val title: Int) {
    AUDIO_QUALITY_WIFI(R.string.on_wifi),
    AUDIO_QUALITY_CELLULAR(R.string.on_mobile_data),
    DOWNLOAD_QUALITY(R.string.download_quality),
    AUTOMIX_PERFORMANCE(R.string.automix_performance),
    BIT_PERFECT(R.string.bit_perfect_output),
    FONT(R.string.font),
    COVER_ANIMATION(R.string.cover_slide_animation),
    LIQUID_GLASS(R.string.glass_settings),
}

/**
 * Halaman khusus Liquid Glass: setiap efek yang dipakai kaca (blur, warna,
 * refraksi, pelangi, tepi, bayangan, kualitas) punya slider sendiri, dikelompokkan
 * per efek. 100% = tampilan bawaan; slider ditumpuk di atas preset kejernihan.
 */
@Composable
private fun LiquidGlassSettingsContent() {
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val frosted by AppSettings.frostedGlass.collectAsStateWithLifecycle()
    val clarity by AppSettings.glassClarity.collectAsStateWithLifecycle()
    val custom by AppSettings.glassCustom.collectAsStateWithLifecycle()
    val indicator by AppSettings.glassIndicator.collectAsStateWithLifecycle()
    val supported = isGlassSupported()
    val active = liquidGlass && supported
    val lensActive = active && !frosted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    fun percent(v: Float) = "${(v * 100f).roundToInt()}%"

    SettingsGroup(footer = if (active) null else stringResource(R.string.glass_enable_hint)) {
        SettingsRow(
            icon = SfIcons.AutoAwesome,
            title = stringResource(R.string.liquid_glass),
            subtitle = stringResource(
                if (supported) R.string.liquid_glass_subtitle else R.string.liquid_glass_unavailable,
            ),
            enabled = supported,
            trailing = {
                IosSwitch(
                    checked = liquidGlass,
                    onCheckedChange = AppSettings::setLiquidGlass,
                    enabled = supported,
                )
            },
            onClick = { AppSettings.setLiquidGlass(!liquidGlass) },
        )
    }

    SettingsGroup(
        header = stringResource(R.string.glass_section_preset),
        footer = stringResource(R.string.glass_footer_preset),
    ) {
        GlassSliderRow(
            title = stringResource(R.string.glass_clarity),
            valueText = percent(clarity.level),
            value = clarity.level,
            range = 0f..1f,
            enabled = active,
            onValueChange = { AppSettings.setGlassClarity(it) },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ROW_INSET, end = ROW_INSET, top = 8.dp, bottom = 16.dp),
            ) {
                Text(
                    text = stringResource(R.string.glass_clarity_clear),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = active) { AppSettings.setGlassClarity(GlassClarity.CLEAR_LEVEL) }
                        .padding(vertical = 8.dp),
                )
                Text(
                    text = stringResource(R.string.glass_clarity_balanced),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = active) { AppSettings.setGlassClarity(GlassClarity.BALANCED_LEVEL) }
                        .padding(vertical = 8.dp),
                )
                Text(
                    text = stringResource(R.string.glass_clarity_frosted),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = active) { AppSettings.setGlassClarity(GlassClarity.FROSTED_LEVEL) }
                        .padding(vertical = 8.dp),
                )
            }
        }
    }

    SettingsGroup(
        header = stringResource(R.string.glass_section_ready_presets),
        footer = stringResource(R.string.glass_footer_ready_presets),
    ) {
        GlassPreset.values().forEachIndexed { index, preset ->
            if (index > 0) RowDivider()
            val selected = preset.matches(clarity.level, custom, indicator, frosted)
            SettingsRow(
                title = stringResource(preset.titleRes()),
                subtitle = stringResource(preset.subtitleRes()),
                enabled = active,
                trailing = {
                    if (selected) {
                        Text(
                            text = "\u2713",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                onClick = { AppSettings.applyGlassPreset(preset) },
            )
        }
    }

    SettingsGroup(header = stringResource(R.string.glass_section_color)) {
        GlassSliderRow(
            title = stringResource(R.string.glass_blur),
            valueText = percent(custom.blur),
            value = custom.blur,
            range = 0f..2.5f,
            enabled = active,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(blur = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_saturation),
            valueText = percent(custom.saturation),
            value = custom.saturation,
            range = 0f..2.5f,
            enabled = active,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(saturation = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_tint),
            valueText = percent(custom.tint),
            value = custom.tint,
            range = 0f..2.5f,
            enabled = active,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(tint = it)) },
        )
    }

    SettingsGroup(
        header = stringResource(R.string.glass_section_refraction),
        footer = stringResource(R.string.glass_footer_refraction),
    ) {
        GlassSliderRow(
            title = stringResource(R.string.glass_refraction_amount),
            valueText = percent(custom.refraction),
            value = custom.refraction,
            range = 0f..2.5f,
            enabled = lensActive,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(refraction = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_refraction_width),
            valueText = percent(custom.refractionWidth),
            value = custom.refractionWidth,
            range = 0.2f..2.5f,
            enabled = lensActive,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(refractionWidth = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_rainbow),
            valueText = if (custom.rainbow < 0f) {
                stringResource(R.string.glass_auto)
            } else {
                percent(custom.rainbow)
            },
            value = custom.rainbowStrength(clarity.chromatic),
            range = 0f..3f,
            enabled = lensActive,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(rainbow = it)) },
        )
        RowDivider()
        SettingsRow(
            title = stringResource(R.string.glass_depth),
            subtitle = stringResource(R.string.glass_depth_subtitle),
            enabled = lensActive,
            trailing = {
                IosSwitch(
                    checked = custom.depth,
                    onCheckedChange = { AppSettings.setGlassCustom(custom.copy(depth = it)) },
                    enabled = lensActive,
                )
            },
            onClick = { AppSettings.setGlassCustom(custom.copy(depth = !custom.depth)) },
        )
    }

    SettingsGroup(
        header = stringResource(R.string.glass_ind_section_rest),
        footer = stringResource(R.string.glass_ind_footer_rest),
    ) {
        SettingsRow(
            title = stringResource(R.string.glass_ind_rest_lens),
            subtitle = stringResource(R.string.glass_ind_rest_lens_subtitle),
            enabled = lensActive,
            trailing = {
                IosSwitch(
                    checked = indicator.restLens,
                    onCheckedChange = { AppSettings.setGlassIndicator(indicator.copy(restLens = it)) },
                    enabled = lensActive,
                )
            },
            onClick = { AppSettings.setGlassIndicator(indicator.copy(restLens = !indicator.restLens)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_rest_refraction),
            valueText = percent(indicator.restRefraction),
            value = indicator.restRefraction,
            range = 0f..2.5f,
            enabled = lensActive && indicator.restLens,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(restRefraction = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_rest_width),
            valueText = percent(indicator.restRefractionWidth),
            value = indicator.restRefractionWidth,
            range = 0.2f..2.5f,
            enabled = lensActive && indicator.restLens,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(restRefractionWidth = it)) },
        )
    }

    SettingsGroup(header = stringResource(R.string.glass_ind_section_lift)) {
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_lift_refraction),
            valueText = percent(indicator.liftRefraction),
            value = indicator.liftRefraction,
            range = 0f..2.5f,
            enabled = lensActive,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(liftRefraction = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_lift_width),
            valueText = percent(indicator.liftRefractionWidth),
            value = indicator.liftRefractionWidth,
            range = 0.2f..2.5f,
            enabled = lensActive,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(liftRefractionWidth = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_rainbow),
            valueText = percent(indicator.rainbow),
            value = indicator.rainbow,
            range = 0f..3f,
            enabled = lensActive,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(rainbow = it)) },
        )
        RowDivider()
        SettingsRow(
            title = stringResource(R.string.glass_depth),
            subtitle = stringResource(R.string.glass_depth_subtitle),
            enabled = lensActive,
            trailing = {
                IosSwitch(
                    checked = indicator.depth,
                    onCheckedChange = { AppSettings.setGlassIndicator(indicator.copy(depth = it)) },
                    enabled = lensActive,
                )
            },
            onClick = { AppSettings.setGlassIndicator(indicator.copy(depth = !indicator.depth)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_lift_height),
            valueText = percent(indicator.lift),
            value = indicator.lift,
            range = 0f..2f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(lift = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_icon_lift),
            valueText = percent(indicator.iconLift),
            value = indicator.iconLift,
            range = 0f..2f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(iconLift = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_squash),
            valueText = percent(indicator.squash),
            value = indicator.squash,
            range = 0f..3f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(squash = it)) },
        )
    }

    SettingsGroup(header = stringResource(R.string.glass_ind_section_surface)) {
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_blur),
            valueText = percent(indicator.blur),
            value = indicator.blur,
            range = 0f..3f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(blur = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_saturation),
            valueText = percent(indicator.saturation),
            value = indicator.saturation,
            range = 0f..2.5f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(saturation = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_brightness),
            valueText = percent(indicator.brightness),
            value = indicator.brightness,
            range = 0f..4f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(brightness = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_fill),
            valueText = percent(indicator.fill),
            value = indicator.fill,
            range = 0f..3f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(fill = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_rim),
            valueText = percent(indicator.rim),
            value = indicator.rim,
            range = 0f..2f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(rim = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_inner_shadow),
            valueText = percent(indicator.innerShadow),
            value = indicator.innerShadow,
            range = 0f..2f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(innerShadow = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_inner_radius),
            valueText = percent(indicator.innerRadius),
            value = indicator.innerRadius,
            range = 0f..3f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(innerRadius = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_ind_shadow),
            valueText = percent(indicator.shadow),
            value = indicator.shadow,
            range = 0f..3f,
            enabled = active,
            onValueChange = { AppSettings.setGlassIndicator(indicator.copy(shadow = it)) },
        )
    }

    SettingsGroup(header = stringResource(R.string.glass_section_edge)) {
        GlassSliderRow(
            title = stringResource(R.string.glass_rim),
            valueText = percent(custom.rim),
            value = custom.rim,
            range = 0f..1f,
            enabled = active,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(rim = it)) },
        )
        RowDivider()
        GlassSliderRow(
            title = stringResource(R.string.glass_shadow),
            valueText = percent(custom.shadow),
            value = custom.shadow,
            range = 0f..3f,
            enabled = active && !frosted,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(shadow = it)) },
        )
    }

    SettingsGroup(
        header = stringResource(R.string.glass_section_performance),
        footer = stringResource(R.string.glass_footer_performance),
    ) {
        GlassSliderRow(
            title = stringResource(R.string.glass_quality),
            valueText = percent(custom.quality),
            value = custom.quality,
            range = 0.5f..1.5f,
            enabled = active,
            onValueChange = { AppSettings.setGlassCustom(custom.copy(quality = it)) },
        )
        RowDivider()
        SettingsRow(
            title = stringResource(R.string.frosted_glass),
            subtitle = stringResource(R.string.glass_frosted_subtitle),
            enabled = active,
            trailing = {
                IosSwitch(
                    checked = frosted,
                    onCheckedChange = AppSettings::setFrostedGlass,
                    enabled = active,
                )
            },
            onClick = { AppSettings.setFrostedGlass(!frosted) },
        )
    }

    SettingsGroup {
        SettingsRow(
            icon = SfIcons.Tune,
            title = stringResource(R.string.glass_reset),
            enabled = active && !GlassPreset.DEFAULT.matches(clarity.level, custom, indicator, frosted),
            onClick = { AppSettings.applyGlassPreset(GlassPreset.DEFAULT) },
        )
    }
    Spacer(Modifier.height(24.dp))
}

private fun GlassPreset.titleRes(): Int = when (this) {
    GlassPreset.DEFAULT -> R.string.glass_preset_default
    GlassPreset.PERFORMANCE -> R.string.glass_preset_performance
    GlassPreset.BEST_EXPERIENCE -> R.string.glass_preset_best_experience
}

private fun GlassPreset.subtitleRes(): Int = when (this) {
    GlassPreset.DEFAULT -> R.string.glass_preset_default_subtitle
    GlassPreset.PERFORMANCE -> R.string.glass_preset_performance_subtitle
    GlassPreset.BEST_EXPERIENCE -> R.string.glass_preset_best_experience_subtitle
}

/** Satu baris slider: judul dan nilai di atas, slider di bawah, [below] opsional di bawah slider. */
@Composable
private fun GlassSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    below: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .padding(top = 16.dp, bottom = if (below == null) 14.dp else 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = ROW_INSET, end = ROW_INSET, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        IosSlider(
            value = value.coerceIn(range),
            onValueChange = onValueChange,
            valueRange = range,
            steps = 0,
            enabled = enabled,
            activeColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = ROW_INSET),
        )
        below?.invoke()
    }
}

/** Judul pendek untuk pil melayang di bar atas; judul asli tetap dipakai di daftar. */
@Composable
fun settingsCategoryBarTitle(category: SettingsCategory): String = stringResource(
    when (category) {
        SettingsCategory.ADVANCED -> R.string.bar_title_advanced
        else -> category.title
    },
)

@Composable
fun settingsChoiceBarTitle(choice: SettingsChoiceKind): String = stringResource(
    when (choice) {
        SettingsChoiceKind.AUTOMIX_PERFORMANCE -> R.string.bar_title_automix
        SettingsChoiceKind.BIT_PERFECT -> R.string.bar_title_bit_perfect
        SettingsChoiceKind.AUDIO_QUALITY_CELLULAR -> R.string.bar_title_mobile_data
        else -> choice.title
    },
)

/** Dialog konfirmasi bergaya iOS: judul dan pesan di tengah, dua tombol sejajar dengan pemisah. */
@Composable
private fun IosConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    GlassConfirmDialog(
        title = title,
        message = message,
        confirmLabel = confirmText,
        dismissLabel = dismissText,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = destructive,
    )
}

/** The original Settings category rows: native-size glyphs, labels and chevrons. */
@Composable
private fun SettingsCategoryList(onOpen: (SettingsCategory) -> Unit) {
    val categories = listOf(
        SettingsCategory.DOWNLOADS,
        SettingsCategory.PLAYBACK,
        SettingsCategory.APPEARANCE,
        SettingsCategory.PERFORMANCE,
        SettingsCategory.LOCAL_MUSIC,
        SettingsCategory.STORAGE,
        SettingsCategory.PRIVACY_AND_DATA,
        SettingsCategory.BACKUP,
        SettingsCategory.UPDATES,
        SettingsCategory.MISCELLANEOUS,
        SettingsCategory.LANGUAGE,
        SettingsCategory.ADVANCED,
        SettingsCategory.ABOUT,
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.forEach { category ->
            SettingsGroup(topSpacing = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(category) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(category.title),
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp, end = 8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Chevron()
                }
            }
        }
    }
}

/**
 * One of [SettingsChoiceKind]'s settings as a page: its options in a card,
 * the one in force ticked, and what the choice is about in the footer. A pick
 * is saved at once and [onChosen] then leaves the page, as the drawer this
 * replaces closed on one.
 */
@Composable
fun SettingsChoicePage(
    choice: SettingsChoiceKind,
    onChosen: () -> Unit,
    /** Asks before a bit-perfect mode is turned on â€” see [SettingsScreen]. */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    modifier: Modifier = Modifier,
    /** Opens Spotify sign-in when the listener wants to connect or refresh Canvas access. */
    onSpotifyCanvasAuth: () -> Unit = {},
    contentPadding: PaddingValues,
) {
    val spotifyCanvasConnected by AppSettings.spotifySpdcToken.collectAsStateWithLifecycle()
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(choice.title))
        when (choice) {
            SettingsChoiceKind.AUDIO_QUALITY_WIFI, SettingsChoiceKind.AUDIO_QUALITY_CELLULAR -> {
                val wifi = choice == SettingsChoiceKind.AUDIO_QUALITY_WIFI
                val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
                val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
                ChoiceGroup(
                    // Best first â€” the option most people want shouldn't be last.
                    options = AudioQuality.entries.reversed(),
                    selected = if (wifi) wifiQuality else cellularQuality,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_hourly, it.detail, it.hourly) },
                    footer = stringResource(
                        R.string.audio_quality_connection,
                        stringResource(if (wifi) R.string.wifi else R.string.mobile_data).lowercase(LocalLocale.current.platformLocale),
                    ),
                ) { quality ->
                    // Writes the one ceiling being edited and nothing else â€”
                    // which sources a rung consults is read per stream off the
                    // connection in force; see [AudioQuality.permits].
                    if (wifi) AppSettings.setAudioQualityWifi(quality) else AppSettings.setAudioQualityCellular(quality)
                    onChosen()
                }
            }

            // Priced per track rather than per hour, unlike the streaming
            // ceilings: a stream is paid for again on every replay, a download
            // once. Same list, different question.
            SettingsChoiceKind.DOWNLOAD_QUALITY -> {
                val selected by AppSettings.downloadQuality.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = DownloadQuality.entries.reversed(),
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_per_track, it.detail, it.perTrack) },
                    footer = stringResource(R.string.download_quality_dialog_subtitle),
                ) { quality ->
                    AppSettings.setDownloadQuality(quality)
                    onChosen()
                }
            }

            SettingsChoiceKind.AUTOMIX_PERFORMANCE -> {
                val selected by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AutomixPerformanceMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = {
                        stringResource(
                            when (it) {
                                AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient_subtitle
                                AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced_subtitle
                                AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance_subtitle
                            },
                        )
                    },
                    footer = stringResource(R.string.automix_performance_warning),
                ) { mode ->
                    AppSettings.setAutomixPerformanceMode(mode)
                    onChosen()
                }
            }

            SettingsChoiceKind.BIT_PERFECT -> {
                val selected by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = BitPerfectMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.bit_perfect_sheet_warning),
                    enabled = { it.isSupported },
                ) { mode ->
                    onChosen()
                    // Leaving the mode needs no warning; entering it hands
                    // volume to the DAC, at full scale.
                    if (mode == BitPerfectMode.OFF) AppSettings.setBitPerfectMode(mode) else onConfirmBitPerfect(mode)
                }
            }

            // Semua animasi cover dalam satu halaman, dibagi tiga blok: transisi
            // pindah cover, sampul animasi, dan Spotify Canvas. Efek cair terkunci
            // selama animasi pindah cover mati; data seluler dan Spotify Canvas
            // terkunci selama sampul animasi mati (nilainya tetap tersimpan).
            SettingsChoiceKind.COVER_ANIMATION -> {
                val slide by AppSettings.coverSlideAnimation.collectAsStateWithLifecycle()
                val fluid by AppSettings.coverFluidAnimation.collectAsStateWithLifecycle()
                val mixOnly by AppSettings.coverMixOnlyEffects.collectAsStateWithLifecycle()
                val animatedCanvas by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
                val canvasOverCellular by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
                SettingsGroup(header = stringResource(R.string.cover_section_transition)) {
                    SettingsRow(
                        icon = SfIcons.Animation,
                        title = stringResource(R.string.cover_slide_animation),
                        subtitle = stringResource(R.string.cover_slide_animation_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = slide,
                                onCheckedChange = AppSettings::setCoverSlideAnimation,
                            )
                        },
                        onClick = { AppSettings.setCoverSlideAnimation(!slide) },
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        RowDivider()
                        SettingsRow(
                            icon = SfIcons.Waves,
                            title = stringResource(R.string.cover_fluid_animation),
                            subtitle = stringResource(
                                if (slide) R.string.cover_fluid_animation_subtitle else R.string.cover_fluid_animation_locked,
                            ),
                            enabled = slide,
                            trailing = {
                                IosSwitch(
                                    checked = fluid,
                                    onCheckedChange = AppSettings::setCoverFluidAnimation,
                                    enabled = slide,
                                )
                            },
                            onClick = { AppSettings.setCoverFluidAnimation(!fluid) },
                        )
                    }
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = stringResource(R.string.cover_mix_only_animation),
                        subtitle = stringResource(
                            if (slide) R.string.cover_mix_only_animation_subtitle else R.string.cover_fluid_animation_locked,
                        ),
                        enabled = slide,
                        trailing = {
                            IosSwitch(
                                checked = mixOnly,
                                onCheckedChange = AppSettings::setCoverMixOnlyEffects,
                                enabled = slide,
                            )
                        },
                        onClick = { AppSettings.setCoverMixOnlyEffects(!mixOnly) },
                    )
                }
                // Default mati: klip berulang selama lagu diputar, jadi di data
                // seluler biayanya terulang di setiap putaran â€” lihat
                // AppSettings.canvasOverCellular.
                SettingsGroup(header = stringResource(R.string.cover_section_animated)) {
                    SettingsRow(
                        icon = SfIcons.Video,
                        title = stringResource(R.string.animated_cover_art),
                        subtitle = stringResource(R.string.animated_cover_art_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = animatedCanvas,
                                onCheckedChange = AppSettings::setAnimatedCanvas,
                            )
                        },
                        onClick = { AppSettings.setAnimatedCanvas(!animatedCanvas) },
                    )
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.SignalCellularAlt,
                        title = stringResource(R.string.animated_cover_cellular),
                        subtitle = if (animatedCanvas) null else stringResource(R.string.animated_cover_locked),
                        enabled = animatedCanvas,
                        trailing = {
                            IosSwitch(
                                checked = canvasOverCellular,
                                onCheckedChange = AppSettings::setCanvasOverCellular,
                                enabled = animatedCanvas,
                            )
                        },
                        onClick = { AppSettings.setCanvasOverCellular(!canvasOverCellular) },
                    )
                }
                SettingsGroup(header = stringResource(R.string.cover_section_spotify)) {
                    SettingsRow(
                        icon = SfIcons.Video,
                        title = stringResource(R.string.integrate_spotify_canvas),
                        subtitle = stringResource(
                            when {
                                !animatedCanvas -> R.string.animated_cover_locked
                                spotifyCanvasConnected.isNotBlank() -> R.string.spotify_canvas_connected_auto
                                else -> R.string.spotify_canvas_needs_login
                            },
                        ),
                        enabled = animatedCanvas,
                        trailing = { Chevron() },
                        onClick = onSpotifyCanvasAuth,
                    )
                }
            }

            SettingsChoiceKind.LIQUID_GLASS -> LiquidGlassSettingsContent()

            SettingsChoiceKind.FONT -> {
                val selected by AppSettings.appFont.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AppFont.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.font_footer),
                ) { font ->
                    AppSettings.setAppFont(font)
                    onChosen()
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

/**
 * A card of options, one of them ticked: the body of every choice page. A
 * label and a dimmer line under it per option; [enabled] greys out the ones
 * this device can't take.
 */
@Composable
internal fun <T> ChoiceGroup(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    footer: String?,
    detail: (@Composable (T) -> String)? = null,
    enabled: (T) -> Boolean = { true },
    onSelect: (T) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Every page it is the body of leads with its large heading â€” see
    // [SettingsPageTitle], whose own bottom padding is all the room it needs.
    SettingsGroup(footer = footer, topSpacing = 0.dp) {
        options.forEachIndexed { index, option ->
            if (index > 0) {
                Spacer(Modifier.height(8.dp))
            }
            val available = enabled(option)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = available) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option)
                    }
                    .alpha(if (available) 1f else 0.45f)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = ROW_INSET, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    detail?.let {
                        Text(
                            text = it(option),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (option == selected) {
                    Spacer(Modifier.width(16.dp))
                    Icon(
                        SfIcons.Check,
                        contentDescription = stringResource(R.string.audify_selected),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private fun releaseThemeBackground(context: Context, uriString: String?) {
    if (uriString.isNullOrBlank()) return
    val uri = runCatching { uriString.toUri() }.getOrNull() ?: return
    if (uri.scheme == "file") {
        runCatching {
            val file = java.io.File(uri.path ?: return)
            val newStorage = java.io.File(context.noBackupFilesDir, "theme-backgrounds")
            val legacyStorage = context.filesDir
            if (!com.music.audify.data.settings.ThemeBackgroundStorage.removeIfOwned(file, newStorage) &&
                file.canonicalFile.parentFile == legacyStorage.canonicalFile &&
                file.name.startsWith("audify-wallpaper-") && file.extension == "img"
            ) file.delete()
        }
    } else if (uri.scheme == "content") {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }
}
