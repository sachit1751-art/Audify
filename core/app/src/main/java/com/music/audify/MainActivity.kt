@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.music.audify

import androidx.core.net.toUri
import android.app.PictureInPictureParams
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.content.res.Configuration
import android.util.Rational
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.widget.FrameLayout
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import com.music.audify.ui.icons.SfIcons
import com.music.audify.ui.player.AndroidMusicVideo
import com.music.audify.ui.player.MusicVideoEngine
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upgrade
import com.music.audify.data.listentogether.ServerConnectionState
import com.music.audify.wear.WearBridge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.music.audify.ui.components.rememberElasticRefreshState
import com.music.audify.ui.components.LocalPixelCatController
import com.music.audify.ui.components.PixelCatSpeechBubble
import com.music.audify.ui.components.LocalPixelCatAnimationLoader
import com.music.audify.ui.components.PixelCatFrameSequence
import com.music.audify.ui.components.PixelCatController
import com.music.audify.ui.components.PixelCatTouchRelay
import com.music.audify.ui.components.PixelCatPointerAction
import com.music.audify.ui.components.PixelCatPlayerOverlay
import com.music.audify.ui.components.PixelCatPose
import com.music.audify.ui.components.PixelCatSprite
import com.music.audify.ui.components.GlassAlertDialog
import com.music.audify.ui.components.AlertRule
import com.music.audify.ui.components.AlertAction
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import com.music.audify.neko.engine.ANekoTouchRelay
import com.music.audify.neko.engine.ANekoSkinRuntime
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.music.audify.auth.SpotifyLoginScreen
import com.music.audify.auth.WebSessionMode
import com.music.audify.auth.YtMusicLoginScreen
import com.music.audify.data.AppUpdateChecker
import com.music.audify.data.canvas.SpotifyToken
import com.music.audify.data.LocalMediaRepository
import com.music.audify.data.local.LocalFirstRepository
import com.music.audify.data.listentogether.JamInviteLink
import com.music.audify.data.listentogether.ListenTogether
import com.music.audify.data.listentogether.partyQueueIndexOf
import com.music.audify.data.NerdStats
import com.music.audify.data.model.HomeShelf
import com.music.audify.data.model.MoodGenre
import com.music.audify.data.stats.ListeningStats
import com.music.audify.data.stats.LocalLibraryStore
import com.music.audify.data.stats.ReplayPeriod
import com.music.audify.data.stats.ListeningHourBlock
import com.music.audify.data.stats.selectTimeAwareHourBlock
import com.music.audify.data.stats.selectTimeAwareDiscoveryShelf
import com.music.audify.data.TrackLog
import com.music.audify.data.innertube.InnertubeParser
import com.music.audify.data.model.BrowseType
import com.music.audify.data.model.LikeStatus
import com.music.audify.data.model.PlaybackSourceType
import com.music.audify.data.model.SearchFilter
import com.music.audify.data.model.SearchResult
import com.music.audify.data.model.ShelfItem
import com.music.audify.data.model.Song
import com.music.audify.data.model.SPOTIFY_MISSING_PREFIX
import com.music.audify.data.model.SPOTIFY_PENDING_PREFIX
import com.music.audify.data.playlist.rankSpeedDialTracks
import com.music.audify.data.model.isUnresolvedSpotify
import com.music.audify.data.model.isVisibleWithExplicitFilter
import com.music.audify.data.model.UiState
import com.music.audify.data.model.withoutVideos
import com.music.audify.data.model.UserPlaylist
import com.music.audify.data.model.EntityType
import com.music.audify.data.model.SearchHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.music.audify.data.model.durationMillis
import com.music.audify.data.scrobbling.LastFM
import com.music.audify.data.settings.AppSettings
import com.music.audify.data.discord.DiscordSocialPresence
import com.music.audify.data.settings.BitPerfectMode
import com.music.audify.data.settings.LastPlayerScreen
import com.music.audify.ui.AddonBlockedAlert
import com.music.audify.data.settings.LibrarySort
import com.music.audify.data.settings.ThemeMode
import com.music.audify.data.settings.ThemePacks
import com.music.audify.ui.components.AccountProfileSelector
import com.music.audify.ui.components.JellyMenuBody
import com.music.audify.ui.components.iosMenuJelly
import com.music.audify.ui.components.jellyMenuRow
import com.music.audify.ui.components.rememberJellyMenuTouch
import com.music.audify.ui.components.DacVolumeHud
import com.music.audify.ui.components.LocalPlayingBarsMotion
import com.music.audify.ui.components.PlayingBarsAnimationHost
import com.music.audify.ui.components.handleDacVolumeKey
import com.music.audify.ui.components.VolumeHud
import com.music.audify.ui.navigation.AppDestination
import com.music.audify.ui.navigation.resolveAdjacentTabDragStep
import com.music.audify.ui.navigation.resolveTabDragTarget
import com.music.audify.ui.navigation.TabPageDragCommand
import com.music.audify.ui.components.CoverFlightHost
import com.music.audify.ui.components.CoverFlightLayer
import com.music.audify.ui.components.LocalCoverVisibilityScope
import com.music.audify.ui.navigation.AppRoute
import com.music.audify.ui.motion.MotionTokens
import com.music.audify.ui.screens.EqualizerPresetPage
import com.music.audify.ui.screens.SettingsChoiceKind
import com.music.audify.ui.screens.SettingsChoicePage
import com.music.audify.ui.components.SpotifyImportAlert
import com.music.audify.ui.screens.AccountAndScrobblingScreen
import com.music.audify.ui.screens.DiscordDialog
import com.music.audify.ui.screens.DiscordDialogHost
import com.music.audify.ui.screens.DiscordCommunityInviteDialog
import com.music.audify.ui.screens.DiscordScreen
import com.music.audify.ui.screens.EqualizerScreen
import com.music.audify.ui.screens.HistoryScreen
import com.music.audify.ui.screens.RecognizeScreen
import com.music.audify.ui.screens.RecognitionHistoryScreen
import com.music.audify.ui.screens.LibraryReplayEntry
import com.music.audify.ui.screens.LibraryGamificationEntry
import com.music.audify.ui.screens.SmartPlaylistsScreen
import com.music.audify.ui.screens.rememberSmartPlaylistShelfItems
import com.music.audify.ui.screens.SMART_PLAYLIST_BROWSE_PREFIX
import com.music.audify.ui.screens.libraryDeviceItems
import com.music.audify.ui.screens.SPOTIFY_BROWSE_ID
import com.music.audify.ui.screens.libraryLinks
import com.music.audify.ui.screens.CACHE_FOLDER_BROWSE_ID
import com.music.audify.ui.screens.ListenTogetherScreen
import com.music.audify.ui.screens.PartyServerEditor
import com.music.audify.ui.screens.SignatureApiEditor
import com.music.audify.ui.screens.SettingsScreen
import com.music.audify.ui.screens.WearOsScreen
import com.music.audify.ui.screens.SourceEditorAlert
import com.music.audify.ui.screens.SourcesScreen
import com.music.audify.ui.screens.SampleDiscoverySheet
import com.music.audify.ui.screens.NetworkUsageSheet
import com.music.audify.ui.screens.SpotifyLibraryScreen
import com.music.audify.data.spotify.SPOTIFY_PAGE_PREFIX
import com.music.audify.playback.AudioCache
import com.music.audify.playback.LinkRequest
import com.music.audify.playback.MusicLink
import com.music.audify.playback.SongLinkMatch
import com.music.audify.playback.SongLinkResolver
import com.music.audify.playback.OriginalVersion
import com.music.audify.playback.PlayerDeepLink
import com.music.audify.playback.QueueCoordinator
import com.music.audify.playback.QueueCoordinator.asQueueEntry
import com.music.audify.playback.QueueShuffle
import com.music.audify.playback.randomPlayableShuffleStartIndex
import com.music.audify.playback.QueueSource
import com.music.audify.playback.cast.CastController
import com.music.audify.data.model.QueueTier
import com.music.audify.playback.autoplayEnabledFor
import com.music.audify.playback.beginRadioQueue
import com.music.audify.playback.commitRadioQueue
import com.music.audify.playback.fromAutoplay
import com.music.audify.playback.hasYouTubeOriginal
import com.music.audify.playback.loadAutoplayTracks
import com.music.audify.playback.RadioRecommendationExplanationState
import com.music.audify.playback.RadioRecommendationReason
import com.music.audify.playback.playSongs
import com.music.audify.playback.BoundedQueuePlanner
import com.music.audify.playback.playBoundedContext
import com.music.audify.playback.contextEntryKey
import com.music.audify.playback.toMediaItem
import com.music.audify.playback.toSong
import com.music.audify.playback.toggleAutoplay
import com.music.audify.playback.toggleShuffle
import com.music.audify.playback.upgradeQuality
import com.music.audify.playback.revertToOriginal
import com.music.audify.playback.swapToVersion
import com.music.audify.playback.smart.VersionAudioAligner
import com.music.audify.download.DownloadStore
import com.music.audify.download.MediaTagger
import com.music.audify.download.DownloadTarget
import com.music.audify.download.Downloads
import com.music.audify.ui.components.BrowseActionsMenu
import com.music.audify.ui.components.BrowseTarget
import com.music.audify.ui.components.ConfirmationAlert
import com.music.audify.ui.components.InfoAlert
import com.music.audify.ui.components.DownloadManagerPage
import com.music.audify.ui.components.PlaylistPickerSheet
import com.music.audify.ui.components.ReorderPlaylistPage
import com.music.audify.ui.components.LongPressOrigin
import com.music.audify.ui.components.MenuAnchor
import com.music.audify.ui.components.menuAnchor
import com.music.audify.ui.components.macOSPopupMorph
import com.music.audify.ui.components.IosMenuPopover
import com.music.audify.ui.components.SongActionsMenu
import com.music.audify.ui.components.SkipSegmentsDialog
import com.music.audify.ui.components.HeldContextMenu
import com.music.audify.ui.components.cancelCoverFlight
import com.music.audify.ui.components.coverFlightPagesOpen
import com.music.audify.ui.components.startCoverFlightFor
import com.music.audify.ui.components.HeldItem
import androidx.media3.session.MediaController
import com.music.audify.playback.QualityUpgrade
import com.music.audify.playback.rememberMediaController
import com.music.audify.playback.rememberPlayerState
import com.music.audify.playback.setQueueDragActive
import com.music.audify.ui.MainViewModel
import com.music.audify.ui.SearchSource
import com.music.audify.ui.components.BottomFadeScrim
import com.music.audify.ui.components.ProgressiveScrollEdgeBlur
import com.music.audify.ui.components.TopFadeBlur
import com.music.audify.ui.components.TopBarContentGap
import com.music.audify.ui.components.ScrollBlurEdge
import com.music.audify.ui.components.FloatingBarsTapGuard
import com.music.audify.ui.components.BottomTab
import com.music.audify.ui.components.FLOATING_BAR_MAX_WIDTH
import com.music.audify.ui.components.FloatingBottomBar
import com.music.audify.ui.components.GlassNavBar
import com.music.audify.ui.components.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.music.audify.ui.components.FrostedTopBar
import com.music.audify.ui.components.LastfmLoginAlert
import com.music.audify.ui.components.LocalAppBackdrop
import com.music.audify.ui.components.AppSegmentedControlStyle
import com.music.audify.ui.components.LocalLiquidGlassEnabled
import com.music.audify.ui.components.LocalSegmentedControlStyle
import com.music.audify.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.audify.ui.components.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.graphics.layer.drawLayer
import com.music.audify.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.audify.ui.components.backdrop.backdrops.rememberSnapshotBackdrop
import com.music.audify.ui.components.backdrop.backdrops.snapshotBackdropSource

import com.music.audify.ui.components.backdrop.effects.blur
import com.music.audify.ui.components.isGlassSupported
import com.music.audify.data.sources.SourceConfig
import com.music.audify.data.sources.SourceKind
import com.music.audify.data.sources.SourceRegistry
import com.music.audify.ui.components.ListenBrainzTokenAlert
import com.music.audify.ui.components.MiniPlayer
import com.music.audify.ui.components.QueueActionNotice
import com.music.audify.ui.components.QueueActionNoticeHost
import com.music.audify.ui.components.TopBarAccountButton
import com.music.audify.ui.screens.SegmentedControl
import com.music.audify.ui.screens.LocalMostPlayedArt
import com.music.audify.ui.player.LocalMotionLyricLine
import com.motion.lyrics.MotionLyricLine
import com.motion.lyrics.toMotionWords
import com.music.audify.ui.screens.LocalMixCoverBackground
import com.music.audify.ui.components.OrganicFluidBackground
import com.music.audify.ui.screens.MostPlayedArt
import com.music.audify.ui.components.SearchField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.music.audify.sharedui.resources.Res as SharedRes
import com.music.audify.sharedui.resources.search_hint
import com.music.audify.sharedui.resources.search_addons_hint
import com.music.audify.sharedui.resources.search_library_hint
import com.music.audify.ui.components.TopBarDownloadButton
import com.music.audify.ui.components.optimizedHazeEffect
import com.music.audify.ui.components.topBarContentPadding
import com.music.audify.ui.components.topBarHeight
import com.music.audify.ui.components.AppLanguageDialog
import com.music.audify.ui.components.HomeLayoutDialog
import com.music.audify.ui.components.TranslationLanguageDialog
import com.music.audify.ui.components.LyricsSourcesDialog
import com.music.audify.ui.components.ServerEditorHost
import com.music.audify.ui.components.UpdateAvailableDialog
import com.music.audify.ui.components.WebDavConflictAlert
import com.music.audify.ui.components.FieldConfig
import com.music.audify.ui.icons.LocalCloseIcon
import com.music.audify.ui.icons.LocalShareIcon
import com.music.audify.ui.icons.AudifyIcons
import androidx.media3.common.Player
import com.music.audify.data.YtMusicRepository
import com.music.audify.data.TopPicks
import com.music.audify.data.model.TopPick
import com.music.audify.data.model.TopPickKind
import com.music.audify.data.model.TopPickMood
import com.music.audify.ui.screens.MoodGridPage
import com.music.audify.ui.player.NowPlayingScreen
import com.music.audify.ui.player.PlayerSheetMotion
import com.music.audify.ui.player.AddSongsRequest
import com.music.audify.ui.components.AddSongsDialog
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import com.music.audify.ui.player.PlayerPanel
import com.music.audify.ui.player.SingControlSheet
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.layout.onSizeChanged
import com.music.audify.ui.player.LocalPlayerDock
import com.music.audify.ui.player.recedeBehindPlayer
import com.music.audify.ui.player.skipDrawWhenPlayerCovers
import com.music.audify.ui.player.PlayerDock
import com.music.audify.ui.screens.DetailScreen
import com.music.audify.ui.screens.sortedForDetail
import com.music.audify.ui.screens.ExploreScreen
import com.music.audify.ui.screens.mixKeyColors
import com.music.audify.ui.screens.LocalFolder
import com.music.audify.ui.screens.LocalFolderState
import com.music.audify.ui.screens.LocalFolderTab
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.vector.ImageVector
import com.music.audify.ui.screens.localizedLabel
import com.music.audify.data.LocalGroups
import com.music.audify.data.OfflinePlaylists
import com.music.audify.data.toGroup
import com.music.audify.data.settings.LibraryViewType
import com.music.audify.data.settings.LocalMusicSort
import com.music.audify.ui.screens.HomeScreen
import com.music.audify.ui.screens.isQuickPicksShelfTitle
import com.music.audify.ui.screens.buildLocalQuickPicks
import com.music.audify.ui.screens.withLocalQuickPicks
import com.music.audify.ui.screens.LibraryGridPage
import com.music.audify.ui.screens.LibraryScreen
import com.music.audify.ui.screens.MoodGenrePlaylistsScreen
import com.music.audify.ui.screens.SearchScreen
import com.music.audify.data.settings.SongSort
import com.music.audify.ui.onboarding.OnboardingState
import com.music.audify.ui.onboarding.SetupWizard
import com.music.audify.ui.replay.ReplayScreen
import com.music.audify.ui.replay.cards
import com.music.audify.ui.replay.ReplayShareSheet
import com.music.audify.ui.replay.ReplayStories
import com.music.audify.ui.replay.ReplayStoryPage
import com.music.audify.ui.replay.formatListening
import com.music.audify.ui.replay.rememberReplayState
import com.music.audify.ui.gamification.GamificationScreen
import com.music.audify.ui.theme.AudifyTheme
import com.music.audify.ui.theme.rememberArtworkPalette
import com.music.audify.data.canvas.AppleArtistArtRepository
import com.music.audify.data.canvas.keyColors
import com.music.audify.ui.theme.SystemBarIcons
import com.music.audify.ui.utils.rememberIosOverscrollFactory
import com.music.audify.ui.performance.resolvePerformanceRefreshRate
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import java.util.Locale

private fun List<HomeShelf>.withoutVideosPreservingQuickPicks(): List<HomeShelf> =
    flatMap { shelf ->
        if (isQuickPicksShelfTitle(shelf.title)) listOf(shelf)
        else listOf(shelf).withoutVideos()
    }

/**
 * Reads the listener's own music into the Quick picks fallback row. The row's
 * shape lives in buildLocalQuickPicks so it can be tested without Android.
 */
private suspend fun localQuickPicks(context: android.content.Context): List<ShelfItem> {
    val played = runCatching { ListeningStats.trackSnapshot() }
        .getOrDefault(emptyList())
        .sortedWith(
            compareByDescending<com.music.audify.data.stats.ListeningTrackSnapshot> { it.plays }
                .thenByDescending { it.lastPlayedAtEpochMs },
        )
        .map { it.song }
    val local = runCatching { LocalMediaRepository.getLocalMusic(context) }.getOrDefault(emptyList())
    val downloaded = runCatching { LocalMediaRepository.getDownloadedSongs(context) }.getOrDefault(emptyList())
    return buildLocalQuickPicks(
        playbackHistory = LocalLibraryStore.history.value,
        mostPlayed = played,
        favorites = LocalLibraryStore.favorites.value,
        downloaded = downloaded,
        deviceMusic = local,
    )
}

private const val TOP_FADE_START = 0.55f
private const val TOP_FADE_RAMP = 0.3f
private const val INITIAL_RADIO_TRACKS = 24

internal fun shouldSkipAfterDislike(
    previousStatus: LikeStatus,
    targetVideoId: String,
    currentVideoId: String?,
): Boolean = previousStatus != LikeStatus.DISLIKE && targetVideoId == currentVideoId

class MainActivity : AppCompatActivity() {

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Let Compose finish hit-testing and consuming this event before Neko
        // decides whether it was an app-control gesture or an empty-page tap.
        val action = event.actionMasked
        val rawX = event.rawX
        val rawY = event.rawY
        val touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        val handled = super.dispatchTouchEvent(event)
        // Compose's Final pass has now identified controls and scroll gestures.
        // Relay only unconsumed background touches to the player companion.
        val interactionBlocked = ANekoTouchRelay.isInteractionBlocked()
        when (action) {
            MotionEvent.ACTION_DOWN -> PixelCatTouchRelay.dispatch(
                PixelCatPointerAction.DOWN, rawX, rawY, touchSlop, interactionBlocked,
            )
            MotionEvent.ACTION_MOVE -> PixelCatTouchRelay.dispatch(
                PixelCatPointerAction.MOVE, rawX, rawY, touchSlop, interactionBlocked,
            )
            MotionEvent.ACTION_UP -> PixelCatTouchRelay.dispatch(
                PixelCatPointerAction.UP, rawX, rawY, touchSlop, interactionBlocked,
            )
            MotionEvent.ACTION_CANCEL -> PixelCatTouchRelay.dispatch(
                PixelCatPointerAction.CANCEL, rawX, rawY, touchSlop, interactionBlocked,
            )
        }
        ANekoTouchRelay.dispatch(action, rawX, rawY)
        return handled
    }
    private var lastAppliedHighPerformance: Boolean? = null
    private var lastAppliedRefreshRate: Int? = null
    private var pipMode by mutableStateOf(false)

    override fun onStart() {
        super.onStart()
        DiscordSocialPresence.attachActivity(this)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isInPictureInPictureMode) return
        // Android 12+ uses the auto-enter flag maintained by
        // updatePictureInPictureAvailability(). Calling enterPictureInPictureMode
        // here as well races the system's own transition on some launchers.
        // Keep the explicit fallback only for Android 8–11.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
        if (!isPictureInPictureEligible(
                MusicVideoEngine.shownVideoId.value,
                MusicVideoEngine.hasActiveSurface.value,
                hasVisibleMusicVideoFrame(),
            )
        ) return
        runCatching { enterPictureInPictureMode(pictureInPictureParams()) }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode = isInPictureInPictureMode
    }

    private fun pictureInPictureParams(): PictureInPictureParams {
        val aspect = pictureInPictureAspectRatio(MusicVideoEngine.aspect.value)
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational((aspect * 1_000).toInt(), 1_000))
            .apply {
                val source = android.graphics.Rect()
                if (MusicVideoEngine.frameOn.value?.getGlobalVisibleRect(source) == true && !source.isEmpty) {
                    setSourceRectHint(source)
                }
            }
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(
                        isPictureInPictureEligible(
                            MusicVideoEngine.shownVideoId.value,
                            MusicVideoEngine.hasActiveSurface.value,
                            hasVisibleMusicVideoFrame(),
                        ),
                    )
                    setSeamlessResizeEnabled(true)
                }
            }
            .build()
    }

    /** A claimed surface is not enough: it must still be attached and on screen. */
    private fun hasVisibleMusicVideoFrame(): Boolean {
        val frame = MusicVideoEngine.frameOn.value ?: return false
        if (!frame.isAttachedToWindow) return false
        val visibleRect = android.graphics.Rect()
        return frame.getGlobalVisibleRect(visibleRect) && !visibleRect.isEmpty
    }

    private fun updatePictureInPictureAvailability(available: Boolean, aspect: Float) {
        val ratio = pictureInPictureAspectRatio(aspect)
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational((ratio * 1_000).toInt(), 1_000))
            .apply {
                val source = android.graphics.Rect()
                if (MusicVideoEngine.frameOn.value?.getGlobalVisibleRect(source) == true && !source.isEmpty) {
                    setSourceRectHint(source)
                }
            }
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(available)
                    setSeamlessResizeEnabled(true)
                }
            }
            .build()
        runCatching { setPictureInPictureParams(params) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiscordSocialPresence.attachActivity(this)
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        PlayerDeepLink.consume(intent)
        JamInviteLink.consume(intent)
        MusicLink.consume(intent)
        setContent {
            val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
            val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
            val selectedThemePackId by AppSettings.selectedThemePackId.collectAsStateWithLifecycle()
            val customThemePacks by AppSettings.customThemePacks.collectAsStateWithLifecycle()
            val themeBackgroundUri by AppSettings.themeBackgroundUri.collectAsStateWithLifecycle()
            val backgroundStyle by AppSettings.backgroundStyle.collectAsStateWithLifecycle()
            val nekoAnimationResources = remember {
                mapOf(
                    PixelCatPose.IDLE to listOf("mati1", "kaki1", "kaki2", "mati1"),
                    PixelCatPose.BLINK to listOf("mati1", "mati2", "mati1"),
                    PixelCatPose.LOOK_LEFT to listOf("left1", "left2", "left1"),
                    PixelCatPose.LOOK_RIGHT to listOf("right1", "right2", "right1"),
                    PixelCatPose.BREAD_MODE to listOf("mati1", "mati2", "mati1"),
                    PixelCatPose.SURPRISED to listOf("akubi1", "akubi_l", "akubi_r", "akubi2"),
                    PixelCatPose.LISTEN to listOf("awake", "mati1", "awake"),
                    PixelCatPose.PAW_WAVE to listOf("akubi_l", "akubi_r", "akubi_l"),
                    PixelCatPose.STRETCH to listOf("down1", "down2", "down1"),
                    PixelCatPose.YAWN to listOf("akubi1", "akubi_l", "akubi_r", "akubi2"),
                    PixelCatPose.SLEEP to listOf("sleep1", "sleep2"),
                    PixelCatPose.IMPATIENT to listOf("kaki1", "kaki2", "kaki1"),
                    PixelCatPose.SLEEPY to listOf("sleep1", "sleep2", "sleep1"),
                    PixelCatPose.ALERT to listOf("awake", "mati1", "awake"),
                    PixelCatPose.MUSIC_DANCE to listOf("left1", "right1", "left2", "right2"),
                    PixelCatPose.BLEP to listOf("mati2"),
                    PixelCatPose.TAIL_WAG to listOf("left1", "right1", "left2", "right2"),
                    PixelCatPose.WAKE to listOf("awake", "mati1", "mati2"),
                    PixelCatPose.JUMP_PLAYER to listOf("up1", "up2", "up1"),
                    PixelCatPose.SIT_PROGRESS to listOf("mati1"),
                    PixelCatPose.HOP to listOf("up1", "up2", "up1"),
                    PixelCatPose.WALKING to listOf("left1", "left2", "right1", "right2"),
                    PixelCatPose.CURIOUS to listOf("left1", "right1", "left2", "right2"),
                    PixelCatPose.LOOK_TOUCH to listOf("left1", "left2", "right1"),
                    PixelCatPose.ZOOMIES to listOf("up1", "upright1", "right1", "dwright1", "down1", "dwleft1", "left1", "upleft1"),
                    PixelCatPose.LOVE to listOf("akubi1", "akubi2", "akubi_l", "akubi_r"),
                    PixelCatPose.MIDNIGHT to listOf("sleep1", "sleep2", "mati2"),
                    PixelCatPose.MAIN_CHARACTER to listOf("mati1", "kaki1", "kaki2", "mati2"),
                )
            }
            val nekoBitmapCache = remember { android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(20) }
            val nekoAnimationLoader: suspend (PixelCatPose) -> PixelCatFrameSequence? = { pose ->
                val assetNames = nekoAnimationResources[pose] ?: listOf("mati1")
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val frames = assetNames.mapNotNull { assetName ->
                        nekoBitmapCache.get(assetName) ?: assets.open("aneko-classic/$assetName.png").use { stream ->
                            BitmapFactory.decodeStream(
                                stream,
                                null,
                                BitmapFactory.Options().apply { inSampleSize = 2 },
                            )?.asImageBitmap()?.also { nekoBitmapCache.put(assetName, it) }
                        }
                    }
                    PixelCatFrameSequence(
                        frames = frames,
                        frameDurationMs = when (pose) {
                            PixelCatPose.IDLE, PixelCatPose.SLEEP -> 780L
                            PixelCatPose.LISTEN, PixelCatPose.SIT_PROGRESS -> 520L
                            PixelCatPose.MUSIC_DANCE, PixelCatPose.ZOOMIES -> 190L
                            PixelCatPose.YAWN, PixelCatPose.WAKE, PixelCatPose.JUMP_PLAYER -> 280L
                            // Match the companion's normal cadence instead of the
                            // accelerated 150 ms player-only walk cycle.
                            PixelCatPose.WALKING, PixelCatPose.HOP -> 250L
                            PixelCatPose.CURIOUS, PixelCatPose.LOVE -> 360L
                            else -> 250L
                        },
                        repeat = pose in setOf(PixelCatPose.IDLE, PixelCatPose.SLEEP, PixelCatPose.LISTEN, PixelCatPose.MUSIC_DANCE, PixelCatPose.WALKING, PixelCatPose.CURIOUS, PixelCatPose.ZOOMIES, PixelCatPose.LOVE),
                    )
                }
            }
            val selectedThemePack = remember(selectedThemePackId, customThemePacks) {
                ThemePacks.resolve(selectedThemePackId, customThemePacks)
            }
            LaunchedEffect(selectedThemePackId, customThemePacks) {
                WearBridge.themeChanged(this@MainActivity)
            }
            val highPerformance by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
            val liquidGlassEnabled by AppSettings.liquidGlass.collectAsStateWithLifecycle()
            val iosOverscrollFactory = rememberIosOverscrollFactory()
            val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
            var onboardingReveal by remember { mutableFloatStateOf(0f) }
            var showOnboarding by remember {
                mutableStateOf(OnboardingState.shouldShow(this@MainActivity))
            }
            val onboardingReplay by OnboardingState.replay.collectAsStateWithLifecycle()
            LaunchedEffect(onboardingReplay) {
                if (onboardingReplay) {
                    onboardingReveal = 0f
                    showOnboarding = true
                    OnboardingState.replayHandled()
                }
            }
            LaunchedEffect(showOnboarding) {
                if (!showOnboarding) onboardingReveal = 0f
            }
            val composeView = LocalView.current
            LaunchedEffect(highPerformance, performanceRefreshRate, composeView) {
                applyPerformanceMode(highPerformance, performanceRefreshRate, composeView)
            }
            val darkTheme = when (theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(darkTheme) { AppSettings.syncGlassPresetTheme(darkTheme) }
            AudifyTheme(
                darkTheme = darkTheme,
                font = appFont,
                themePack = selectedThemePack,
                backgroundUri = themeBackgroundUri,
            ) {
                val backdropBaseColor = MaterialTheme.colorScheme.background
                val hasWallpaper = !themeBackgroundUri.isNullOrBlank() ||
                    backgroundStyle != com.music.audify.data.settings.AppBackgroundStyle.PLAIN
                val paintBackdrop: ContentDrawScope.() -> Unit = remember(backdropBaseColor, hasWallpaper) {
                    {
                        drawRect(backdropBaseColor.copy(alpha = if (hasWallpaper) .24f else 1f))
                        drawContent()
                    }
                }
                val appBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)
                CompositionLocalProvider(
                    LocalOverscrollFactory provides iosOverscrollFactory,
                    LocalPixelCatAnimationLoader provides nekoAnimationLoader,
                    LocalLiquidGlassEnabled provides liquidGlassEnabled,
                    LocalSegmentedControlStyle provides AppSegmentedControlStyle,
                    LocalShareIcon provides SfIcons.Share,
                    LocalCloseIcon provides SfIcons.Close,
                    LocalMostPlayedArt provides { covers, motion, modifier ->
                        MostPlayedArt(covers, motion, modifier)
                    },
                    LocalMixCoverBackground provides { colors, motion, modifier ->
                        OrganicFluidBackground(
                            modifier = modifier,
                            colors = colors,
                            animationSpeed = if (motion) 2.2f else 0f,
                        )
                    },
                    LocalAppBackdrop provides appBackdrop,
                    LocalMotionLyricLine provides { line, position, style, inactive, active, modifier ->
                        val motionWords = remember(line) { line.toMotionWords() }
                        val sparkle by AppSettings.lyricsSparkle.collectAsStateWithLifecycle()
                        MotionLyricLine(
                            text = line.text,
                            words = motionWords,
                            positionProvider = position,
                            style = style,
                            inactiveColor = inactive,
                            activeColor = active,
                            modifier = modifier,
                            sparkle = sparkle,
                        )
                    },
                ) {
                    com.music.audify.ui.components.PopupTapOriginTracker()
                    val pipVideoId by MusicVideoEngine.shownVideoId.collectAsStateWithLifecycle()
                    val pipAspect by MusicVideoEngine.aspect.collectAsStateWithLifecycle()
                    val pipSurfaceActive by MusicVideoEngine.hasActiveSurface.collectAsStateWithLifecycle()
                    val pipFrame by MusicVideoEngine.frameOn.collectAsStateWithLifecycle()
                    SideEffect {
                        updatePictureInPictureAvailability(
                            isPictureInPictureEligible(
                                pipVideoId,
                                pipSurfaceActive,
                                hasVisibleMusicVideoFrame(),
                            ),
                            pipAspect,
                        )
                    }
                    // Keep Android's enter/exit animation anchored to the
                    // visible video as it moves in a scrolling player or
                    // changes size. A one-time source rect goes stale after
                    // those layout changes and produces a jarring PiP zoom.
                    DisposableEffect(pipFrame) {
                        val frame = pipFrame
                        if (frame == null) {
                            onDispose { }
                        } else {
                            val refreshSourceRect = {
                                updatePictureInPictureAvailability(
                                    isPictureInPictureEligible(
                                        MusicVideoEngine.shownVideoId.value,
                                        MusicVideoEngine.hasActiveSurface.value,
                                        MusicVideoEngine.frameOn.value === frame &&
                                            hasVisibleMusicVideoFrame(),
                                    ),
                                    MusicVideoEngine.aspect.value,
                                )
                            }
                            val layoutListener = android.view.ViewTreeObserver.OnGlobalLayoutListener {
                                refreshSourceRect()
                            }
                            val scrollListener = android.view.ViewTreeObserver.OnScrollChangedListener {
                                refreshSourceRect()
                            }
                            var observedTree: android.view.ViewTreeObserver? = null
                            fun removeListeners() {
                                observedTree?.let { observer ->
                                    if (observer.isAlive) {
                                        observer.removeOnGlobalLayoutListener(layoutListener)
                                        observer.removeOnScrollChangedListener(scrollListener)
                                    }
                                }
                                observedTree = null
                            }
                            fun registerListeners() {
                                removeListeners()
                                val observer = frame.viewTreeObserver
                                if (observer.isAlive) {
                                    observer.addOnGlobalLayoutListener(layoutListener)
                                    observer.addOnScrollChangedListener(scrollListener)
                                    observedTree = observer
                                }
                                refreshSourceRect()
                            }
                            val attachListener = object : View.OnAttachStateChangeListener {
                                override fun onViewAttachedToWindow(view: View) {
                                    registerListeners()
                                }

                                override fun onViewDetachedFromWindow(view: View) {
                                    removeListeners()
                                    refreshSourceRect()
                                }
                            }
                            frame.addOnAttachStateChangeListener(attachListener)
                            if (frame.isAttachedToWindow) registerListeners()
                            onDispose {
                                frame.removeOnAttachStateChangeListener(attachListener)
                                removeListeners()
                            }
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val appWindowWidth = maxWidth
                        val appWindowHeight = maxHeight
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        // Consumption is reported per pointer event, not per
                                        // gesture. Keep a consumed press blocked until every
                                        // pointer is released so ANeko cannot mistake the tail
                                        // end of a button/scroll gesture for an empty-page tap.
                                        // The Activity relay runs after this Final pass, including
                                        // on ACTION_UP, so retain the decision until the next DOWN.
                                        var blockedForGesture = false
                                        while (true) {
                                            val pointerEvent = awaitPointerEvent(PointerEventPass.Final)
                                            val consumed = pointerEvent.changes.any { it.isConsumed }
                                            val startsNewGesture =
                                                pointerEvent.changes.any { it.pressed && !it.previousPressed } &&
                                                    pointerEvent.changes.none { it.previousPressed }
                                            if (startsNewGesture) blockedForGesture = false
                                            if (consumed) blockedForGesture = true
                                            ANekoTouchRelay.setInteractionBlocked(blockedForGesture)
                                        }
                                    }
                                }
                                .graphicsLayer {
                                    alpha = if (pipMode) 0f else 1f
                                    val p = onboardingReveal
                                    val scale = 1f - 0.06f * p
                                    scaleX = scale
                                    scaleY = scale
                                    translationY = -size.height * 0.02f * p
                                    clip = true
                                    shape = RoundedCornerShape((30f * p).dp)
                                },
                        ) {
                            AudifyApp(
                                darkTheme = darkTheme,
                                windowWidth = appWindowWidth,
                                windowHeight = appWindowHeight,
                                appBackdrop = appBackdrop,
                                onboardingVisible = showOnboarding,
                            )
                        }
                        if (pipMode) {
                            pipVideoId?.let { videoId ->
                                Box(Modifier.fillMaxSize().background(Color.Black)) {
                                    AndroidMusicVideo(
                                        videoId = videoId,
                                        fit = true,
                                        onRenderedChanged = {},
                                        modifier = Modifier.fillMaxSize(),
                                        priority = 100,
                                        forceForeground = true,
                                    )
                                }
                            }
                        }
                        if (showOnboarding) {
                            SetupWizard(
                                onFinished = { showOnboarding = false },
                                onReveal = { onboardingReveal = it },
                            )
                        }
                    }
                }
            }
        }
        val decorView = window.decorView
        var firstFrameReported = false
        decorView.viewTreeObserver.addOnDrawListener(object : android.view.ViewTreeObserver.OnDrawListener {
            override fun onDraw() {
                if (firstFrameReported) return
                firstFrameReported = true
                decorView.post {
                    if (decorView.viewTreeObserver.isAlive) {
                        decorView.viewTreeObserver.removeOnDrawListener(this)
                    }
                    reportFullyDrawn()
                }
            }
        })
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        handleDacVolumeKey(event) || super.dispatchKeyEvent(event)

    private fun applyPerformanceMode(enabled: Boolean, refreshRate: Int, composeView: View) {
        val supportedRefreshRate = composeView.display.resolvePerformanceRefreshRate(refreshRate)
        if (lastAppliedHighPerformance == enabled && lastAppliedRefreshRate == supportedRefreshRate) {
            return
        }
        lastAppliedHighPerformance = enabled
        lastAppliedRefreshRate = supportedRefreshRate

        window.attributes = window.attributes.apply {
            preferredRefreshRate = if (enabled) supportedRefreshRate.toFloat() else 0f
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.setFrameRatePowerSavingsBalanced(!enabled)
            composeView.requestedFrameRate = if (enabled) {
                supportedRefreshRate.toFloat()
            } else {
                View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        PlayerDeepLink.consume(intent)
        JamInviteLink.consume(intent)
        MusicLink.consume(intent)
    }
}

/** PiP is offered only while a real music-video frame has an active surface. */
internal fun isPictureInPictureEligible(
    videoId: String?,
    hasActiveSurface: Boolean,
    hasRenderedFrame: Boolean,
): Boolean = !videoId.isNullOrBlank() && hasActiveSurface && hasRenderedFrame

/** Android PiP accepts a narrower range than every video aspect ratio. */
internal fun pictureInPictureAspectRatio(aspect: Float): Float =
    aspect.takeIf { it.isFinite() && it > 0f }?.coerceIn(1f / 2.39f, 2.39f) ?: (16f / 9f)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudifyApp(
    darkTheme: Boolean,
    windowWidth: Dp,
    windowHeight: Dp,
    appBackdrop: LayerBackdrop,
    onboardingVisible: Boolean,
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val sampleHistory by LocalLibraryStore.history.collectAsStateWithLifecycle()
    val sampleFavorites by LocalLibraryStore.favorites.collectAsStateWithLifecycle()
    val listeningRevision by ListeningStats.smartPlaylistRevision.collectAsStateWithLifecycle()
    val speedDialTracksResult by produceState<List<Song>?>(
        initialValue = null,
        sampleHistory,
        sampleFavorites,
        listeningRevision,
    ) {
        value = withContext(Dispatchers.IO) {
            rankSpeedDialTracks(
                favorites = sampleFavorites,
                history = sampleHistory,
                listening = ListeningStats.trackSnapshot(),
            )
        }
    }
    val speedDialTracks = speedDialTracksResult.orEmpty()
    val speedDialLoading = speedDialTracksResult == null
    val speedDialShelf = remember(speedDialTracks) {
        val quickTracks = speedDialTracks.map { song ->
                com.music.audify.data.model.ShelfItem(
                    title = song.title,
                    subtitle = song.artist,
                    thumbnailUrl = song.thumbnailUrl,
                    videoId = song.videoId,
                    browseId = null,
                    isVideo = song.isVideo,
                    localUri = song.localUri,
                    localPath = song.localPath,
                )
            }
        com.music.audify.data.model.HomeShelf(
            title = com.music.audify.data.model.LOCAL_SPEED_DIAL_TITLE,
            items = quickTracks,
        )
    }
    val resources = LocalResources.current
    val webdavUploadSummaryTemplate = stringResource(R.string.webdav_upload_summary)
    val noAudioVersionMessage = stringResource(R.string.no_audio_version)
    val noVideoVersionMessage = stringResource(R.string.no_video_version)
    val radioStartedTemplate = stringResource(R.string.radio_started)
    val partyQueueFullTemplate = stringResource(R.string.party_queue_full)
    val songAddedToQueueMessage = stringResource(R.string.song_added_to_queue)
    val songWillPlayNextMessage = stringResource(R.string.song_will_play_next)
    val artistLabel = stringResource(R.string.artist)
    val albumLabel = stringResource(R.string.album)
    val couldntFindTemplate = stringResource(R.string.couldnt_find)
    val spotifyLabel = stringResource(R.string.spotify)
    val playlistReorderedMessage = stringResource(R.string.playlist_reordered)
    val reorderFailedMessage = stringResource(R.string.reorder_failed)
    val searchSourceAddonsLabel = stringResource(R.string.search_source_addons)
    val localMusicLabel = stringResource(R.string.local_music)
    val versionSwitchInPartyMessage = stringResource(R.string.version_switch_in_party)
    val wifiOnlyDownloadRefusalMessage = stringResource(R.string.wifi_only_download_refusal)
    val alreadyDownloadedMessage = stringResource(R.string.already_downloaded)
    val noTracksHereMessage = stringResource(R.string.no_tracks_here)
    val couldntLoadTracksMessage = stringResource(R.string.couldnt_load_tracks)
    val storageRequiredSaveMessage = stringResource(R.string.storage_required_save)
    val storageRequiredReadMessage = stringResource(R.string.storage_required_read)
    val songAddedToPlaylistMessage = stringResource(R.string.song_added_to_playlist)
    val songAlreadyInPlaylistMessage = stringResource(R.string.song_already_in_playlist)
    val failedMessage = stringResource(R.string.failed)
    val spotifyImportLocalFallbackTemplate = stringResource(R.string.spotify_import_local_fallback)
    val spotifyImportDoneTemplate = stringResource(R.string.spotify_import_done)
    val pinnedPlaylistLimitTemplate = stringResource(R.string.pinned_playlist_limit)
    val playlistPinnedMessage = stringResource(R.string.playlist_pinned)
    val playlistUnpinnedMessage = stringResource(R.string.playlist_unpinned)
    val couldntOpenLinkMessage = stringResource(R.string.couldnt_open_link)
    val loginFailedMessage = stringResource(R.string.login_failed)
    val clipboard = LocalClipboard.current
    val hazeState = remember { HazeState() }
    val glassActive = LocalLiquidGlassEnabled.current && isGlassSupported()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val catCompanionEnabled by AppSettings.catCompanionEnabled.collectAsStateWithLifecycle()
    val catCompanionSpeed by AppSettings.catCompanionSpeed.collectAsStateWithLifecycle()
    val catController = remember { PixelCatController() }
    LaunchedEffect(Unit) {
        val localHour = java.time.LocalTime.now().hour
        catController.setNightMode(localHour in 0..4)
    }
    var showCatCompanionIntro by remember { mutableStateOf(false) }
    LaunchedEffect(catCompanionEnabled, onboardingVisible) {
        if (!catCompanionEnabled) {
            showCatCompanionIntro = false
        } else if (!onboardingVisible && AppSettings.consumeCatCompanionIntro()) {
            showCatCompanionIntro = true
        }
    }
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val glassSamplesBackdrop = glassActive && !reduceDynamicBlur
    val navBarScroll = rememberFloatingTabBarScrollConnection(expandThreshold = 250.dp)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(selectedTab) {
        catController.onActivity()
        catController.onScreenChanged(
            when (selectedTab) {
                TAB_HOME -> "home"
                TAB_EXPLORE -> "explore"
                TAB_SEARCH -> "search"
                else -> "library"
            },
        )
        if (selectedTab == TAB_EXPLORE || selectedTab == TAB_SEARCH) viewModel.onExploreShown()
    }
    var showNowPlaying by remember { mutableStateOf(false) }
    androidx.compose.runtime.SideEffect { VolumeHud.suppressed = showNowPlaying }
    val appForeground = com.music.audify.ui.rememberIsForeground()
    LaunchedEffect(catController, appForeground, catCompanionEnabled) {
        if (appForeground && catCompanionEnabled) {
            while (true) {
                delay(500)
                catController.tick()
            }
        }
    }
    val appMotion = appForeground && !showNowPlaying
    PlayingBarsAnimationHost(enabled = appMotion)
    val homeArtworkMotion = appMotion && selectedTab == TAB_HOME
    val playerDock = remember { PlayerDock() }
    val playerSheetScope = rememberCoroutineScope()
    val playerSheetMotion = remember {
        PlayerSheetMotion(
            scope = playerSheetScope,
            dock = playerDock,
            shown = { showNowPlaying },
            setShown = { showNowPlaying = it },
        )
    }
    playerSheetMotion.windowInfo = LocalWindowInfo.current
    val reducePlayerMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val activeDock = playerDock.takeIf { !reducePlayerMotion }
    // The regular dock-driven sheet does not toggle showNowPlaying. Track its
    // actual open fraction so the companion enters the player and the home-bar
    // sprite is hidden while the dedicated scrubber companion takes over.
    val playerPanelOpen by remember(activeDock, showNowPlaying) {
        derivedStateOf { showNowPlaying || (activeDock?.openFraction() ?: 0f) > 0f }
    }
    LaunchedEffect(playerPanelOpen) {
        catController.onPlayerVisibilityChanged(playerPanelOpen)
    }
    LaunchedEffect(activeDock) {
        try {
            androidx.compose.runtime.snapshotFlow { (activeDock?.openFraction() ?: 0f) > 0f }
                .collect { com.music.audify.ui.screens.HeroMotion.frozen = it }
        } finally {
            com.music.audify.ui.screens.HeroMotion.frozen = false
        }
    }
    playerSheetMotion.flingVelocity = with(LocalDensity.current) { PLAYER_PULL_FLING_VELOCITY.toPx() }
    val dismissPlayer: () -> Unit = {
        if (reducePlayerMotion) showNowPlaying = false else playerSheetMotion.close()
    }
    val openPlayerRequested by PlayerDeepLink.pending.collectAsStateWithLifecycle()
    LaunchedEffect(openPlayerRequested) {
        if (openPlayerRequested) {
            showNowPlaying = true
            PlayerDeepLink.handled()
        }
    }
    var webSession by remember { mutableStateOf<WebSessionMode?>(null) }
    var replayLandingPage by rememberSaveable { mutableStateOf(ReplayStoryPage.INTRO) }
    var replayStory by rememberSaveable { mutableStateOf<ReplayStoryPage?>(null) }
    var showReplayShare by rememberSaveable { mutableStateOf(false) }
    var replaySharePage by rememberSaveable { mutableStateOf<ReplayStoryPage?>(null) }
    var showSampleDiscovery by remember { mutableStateOf(false) }
    var showDataUsage by remember { mutableStateOf(false) }

    var editingSource by remember { mutableStateOf<SourceConfig?>(null) }
    var confirmJioSaavn by remember { mutableStateOf(false) }
    var confirmBitPerfect by remember { mutableStateOf<BitPerfectMode?>(null) }
    var confirmFixedVolume by remember { mutableStateOf(false) }
    var blockedAddonSong by remember { mutableStateOf<com.music.audify.data.model.Song?>(null) }
    var addonLeftOutOfDownload by remember {
        mutableStateOf<Pair<String, SourceRegistry.DownloadExclusion>?>(null)
    }
    var editingPartyServer by remember { mutableStateOf(false) }
    var editingSignatureApi by remember { mutableStateOf(false) }
    var librarySortMenuOpen by remember { mutableStateOf(false) }
    var showLyricsSources by remember { mutableStateOf(false) }
    var showSingSheet by remember { mutableStateOf(false) }
    var showAppLanguage by remember { mutableStateOf(false) }
    var showHomeLayout by remember { mutableStateOf(false) }
    var showTranslationLanguage by remember { mutableStateOf(false) }
    var showAccountSelector by remember { mutableStateOf(false) }
    var accountSelectorLeaving by remember { mutableStateOf(false) }
    var showListenBrainzLogin by remember { mutableStateOf(false) }
    var showLastfmLogin by remember { mutableStateOf(false) }
    var showWebDavEditor by remember { mutableStateOf(false) }
    var showSmbEditor by remember { mutableStateOf(false) }
    var showSpotifyLogin by remember { mutableStateOf(false) }
    var discordDialog by remember { mutableStateOf<DiscordDialog?>(null) }
    var songActions by remember { mutableStateOf<Song?>(null) }
    var providerSheetMode by remember { mutableStateOf<com.music.audify.ui.components.ProviderSheetMode?>(null) }
    var songInfoTarget by remember { mutableStateOf<Song?>(null) }
    var songInfoBackdrop by remember {
        mutableStateOf<com.music.audify.ui.components.backdrop.Backdrop?>(null)
    }
    var showLyricsOffset by remember { mutableStateOf(false) }
    var skipSegmentsTarget by remember { mutableStateOf<Song?>(null) }
    var menuFromPlayer by remember { mutableStateOf(false) }
    var menuFromHistory by remember { mutableStateOf(false) }
    var songMenuOrigin by remember { mutableStateOf<HeldItem?>(null) }
    var songMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    val playerBackdrop = rememberSnapshotBackdrop()
    val livePlayerBackdrop = rememberLayerBackdrop()
    var playerLiveCanvas by remember { mutableStateOf(false) }
    val pageBackdrop = rememberSnapshotBackdrop()
    val openSongMenu: (Song) -> Unit = { song ->
        menuFromPlayer = false
        songMenuOrigin = LongPressOrigin.consume()
        songMenuAnchor = MenuAnchor.consume()
        songActions = song
    }
    var linksLoading by remember { mutableStateOf(false) }
    var playlistTarget by remember { mutableStateOf<Song?>(null) }
    var playlistTargetSongs by remember { mutableStateOf<List<Song>?>(null) }
    var creatingPlaylist by remember { mutableStateOf(false) }
    var addSongsPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var offlinePlaylistTarget by remember { mutableStateOf<Song?>(null) }
    var offlinePlaylistTargetSongs by remember { mutableStateOf<List<Song>?>(null) }
    var creatingOfflinePlaylist by remember { mutableStateOf(false) }
    var showSpotifyImportDialog by remember { mutableStateOf(false) }
    var browseActions by remember { mutableStateOf<BrowseTarget?>(null) }
    var homeHideCandidateId by remember { mutableStateOf<String?>(null) }
    var browseMenuOrigin by remember { mutableStateOf<HeldItem?>(null) }
    var browseMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    var browseRenameInSheet by remember { mutableStateOf(false) }
    var reorderTarget by remember { mutableStateOf<UserPlaylist?>(null) }
    var reorderEntries by remember { mutableStateOf<UiState<List<Song>>>(UiState.Loading) }
    var reorderSaving by remember { mutableStateOf(false) }
    val openBrowseMenu: (BrowseTarget) -> Unit = { target ->
        browseMenuOrigin = LongPressOrigin.consume()
        browseMenuAnchor = MenuAnchor.consume()
        browseRenameInSheet = false
        browseActions = target
    }
    val autoplay by AppSettings.autoplay.collectAsStateWithLifecycle()
    val partyState by ListenTogether.state.collectAsStateWithLifecycle()
    val autoplayEnabled = autoplayEnabledFor(partyState, autoplay)
    var searchFocusRequested by remember { mutableStateOf(false) }
    val searchFieldFocus = remember { FocusRequester() }
    var searchFieldFocused by remember { mutableStateOf(false) }
    var playRequestGeneration by remember { mutableIntStateOf(0) }
    val playbackStartMutex = remember { Mutex() }
    var activeRadioSeed by remember { mutableStateOf<Pair<String, String>?>(null) }

    val onboardingComplete by AppSettings.onboardingComplete.collectAsStateWithLifecycle()
    var showDiscordCommunityInvite by rememberSaveable { mutableStateOf(false) }
    var showChristmasGreeting by rememberSaveable { mutableStateOf(false) }
    var showNewYearGreeting by rememberSaveable { mutableStateOf(false) }
    var showStudyBreakNotice by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(onboardingVisible) {
        if (!onboardingVisible && OnboardingState.shouldShowDiscordInvite(context)) {
            // Existing listeners see it promptly after updating. Fresh installs
            // get some time to settle into the app after finishing setup.
            delay(if (OnboardingState.isFreshInstall(context)) 45_000L else 1_200L)
            if (OnboardingState.shouldShowDiscordInvite(context)) {
                OnboardingState.markDiscordInviteShown(context)
                showDiscordCommunityInvite = true
            }
        }
    }
    LaunchedEffect(appForeground, onboardingVisible) {
        if (!appForeground || onboardingVisible) return@LaunchedEffect
        val preferences = context.getSharedPreferences("seasonal_announcements", android.content.Context.MODE_PRIVATE)
        while (true) {
            val today = java.time.LocalDate.now()
            val year = today.year
            val dismissed = preferences.getBoolean("christmas_${year}_dismissed", false)
            if (today.monthValue == 12 && today.dayOfMonth == 25) {
                if (!dismissed) showChristmasGreeting = true
                break
            }
            val nextChristmas = java.time.LocalDate.of(
                if (today.monthValue < 12 || (today.monthValue == 12 && today.dayOfMonth < 25)) year else year + 1,
                12,
                25,
            ).atStartOfDay(java.time.ZoneId.systemDefault())
            val waitMillis = java.time.Duration.between(
                java.time.ZonedDateTime.now(),
                nextChristmas,
            ).toMillis().coerceAtLeast(1L)
            delay(waitMillis)
        }
    }
    LaunchedEffect(appForeground, onboardingVisible) {
        if (!appForeground || onboardingVisible) return@LaunchedEffect
        val preferences = context.getSharedPreferences("seasonal_announcements", android.content.Context.MODE_PRIVATE)
        val shownCountKey = "study_break_notice_shown_count"
        val firstShownAtKey = "study_break_notice_first_shown_at"
        delay(1_000L)
        val shownCount = preferences.getInt(shownCountKey, 0)
        if (shownCount >= 2) return@LaunchedEffect
        if (shownCount == 0) {
            // Persist the appearance before presenting it so process restarts
            // cannot cause the same first notice to show again.
            preferences.edit()
                .putInt(shownCountKey, 1)
                .putLong(firstShownAtKey, System.currentTimeMillis())
                .apply()
            showStudyBreakNotice = true
            return@LaunchedEffect
        }
        val firstShownAt = preferences.getLong(firstShownAtKey, 0L)
        if (firstShownAt <= 0L) return@LaunchedEffect
        val secondNoticeAt = firstShownAt +
            java.util.concurrent.TimeUnit.DAYS.toMillis(35)
        val remaining = secondNoticeAt - System.currentTimeMillis()
        if (remaining > 0L) delay(remaining)
        if (appForeground && !onboardingVisible && !showStudyBreakNotice &&
            preferences.getInt(shownCountKey, 0) == 1
        ) {
            preferences.edit().putInt(shownCountKey, 2).apply()
            showStudyBreakNotice = true
        }
    }
    LaunchedEffect(appForeground, onboardingVisible) {
        if (!appForeground || onboardingVisible) return@LaunchedEffect
        val preferences = context.getSharedPreferences("seasonal_announcements", android.content.Context.MODE_PRIVATE)
        while (true) {
            val today = java.time.LocalDate.now()
            val year = today.year
            if (today.monthValue == 1 && today.dayOfMonth == 1) {
                if (!preferences.getBoolean("new_year_${year}_dismissed", false)) {
                    showNewYearGreeting = true
                }
                break
            }
            val nextNewYear = java.time.LocalDate.of(year + 1, 1, 1)
                .atStartOfDay(java.time.ZoneId.systemDefault())
            val waitMillis = java.time.Duration.between(
                java.time.ZonedDateTime.now(),
                nextNewYear,
            ).toMillis().coerceAtLeast(1L)
            delay(waitMillis)
        }
    }

    val navigator = viewModel.navigator
    val detailStack by viewModel.detailStack.collectAsStateWithLifecycle()
    val topEntry = navigator.visibleEntry(detailStack.size)
    val artistShelfRoute = topEntry?.route as? AppRoute.ArtistShelf
    val visibleEntry = topEntry?.takeIf { artistShelfRoute == null }
    val detailActiveShelf = artistShelfRoute?.shelf
    val route = visibleEntry?.route
    var recognitionResultVisible by remember { mutableStateOf(false) }
    var recognitionBackToReadyToken by remember { mutableIntStateOf(0) }
    val glassPreviewPage =
        (route as? AppRoute.SettingsChoice)?.choice == SettingsChoiceKind.LIQUID_GLASS
    LaunchedEffect(glassPreviewPage) {
        if (glassPreviewPage) navBarScroll.expand()
    }
    val topDetail = detailStack.lastOrNull()
    androidx.compose.runtime.SideEffect {
        coverFlightPagesOpen(detailStack.map { it.browseId })
    }
    val detail = topDetail?.takeIf { visibleEntry == null }
    LaunchedEffect(detail?.browseId) {
        if (reorderTarget?.browseId != detail?.browseId) reorderTarget = null
    }

    SystemBarIcons(
        dark = !darkTheme && !showNowPlaying && route != AppRoute.Replay && replayStory == null && !onboardingVisible,
    )

    var youtubeSyncStatus by remember { mutableStateOf<String?>(null) }
    var youtubeSyncRefreshing by remember { mutableStateOf(false) }
    val homeState by viewModel.home.collectAsStateWithLifecycle()
    val selectedHomeProvider by AppSettings.homeProvider.collectAsStateWithLifecycle()
    val hideHomeRecents by AppSettings.hideHomeRecents.collectAsStateWithLifecycle()
    val hideHomeBranding by AppSettings.hideHomeBranding.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val hideExplicitContent by AppSettings.hideExplicitContent.collectAsStateWithLifecycle()
    val hiddenHomePlaylists by AppSettings.hiddenHomePlaylists.collectAsStateWithLifecycle()
    LaunchedEffect(homeState, hiddenHomePlaylists.keys) {
        val hiddenIds = hiddenHomePlaylists.keys
        if (hiddenIds.isNotEmpty()) {
            val metadata = withContext(Dispatchers.Default) {
                (homeState as? UiState.Success)?.data.orEmpty().asSequence()
                    .flatMap { it.items.asSequence() }
                    .filter { it.browseId in hiddenIds && it.videoId == null }
                    .mapNotNull { item ->
                        item.browseId?.let { id ->
                            id to AppSettings.HiddenHomePlaylist(item.title, item.subtitle, item.thumbnailUrl)
                        }
                    }
                    .toMap()
            }
            AppSettings.updateHiddenHomePlaylistMetadata(metadata)
        }
    }
    val hideHomeMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val dismissHomeSignInBanner by AppSettings.dismissHomeSignInBanner.collectAsStateWithLifecycle()
    val libraryArtistsRow by AppSettings.libraryArtistsRow.collectAsStateWithLifecycle()
    val libraryLayout by AppSettings.libraryLayout.collectAsStateWithLifecycle()
    val visibleHomeState = remember(homeState, hideHomeVideos, hideHomeRecents, hideExplicitContent, hiddenHomePlaylists) {
        val loaded = homeState as? UiState.Success
        if (loaded != null && (hideHomeVideos || hideHomeRecents || hideExplicitContent || hiddenHomePlaylists.isNotEmpty())) {
            var shelves = loaded.data
            if (hiddenHomePlaylists.isNotEmpty()) {
                shelves = shelves.mapNotNull { shelf ->
                    val visible = shelf.items.filterNot { item ->
                        item.videoId == null && item.browseId != null && item.browseId in hiddenHomePlaylists
                    }
                    shelf.copy(items = visible).takeIf { visible.isNotEmpty() }
                }
            }
            if (hideHomeRecents) shelves = shelves.filterNot { it.title == YtMusicRepository.RECENT_TITLE }
            if (hideHomeVideos) shelves = shelves.withoutVideosPreservingQuickPicks()
            if (hideExplicitContent) {
                shelves = shelves.mapNotNull { shelf ->
                    val visible = shelf.items.filter { isVisibleWithExplicitFilter(it.isExplicit, true) }
                    shelf.copy(items = visible).takeIf { visible.isNotEmpty() }
                }
            }
            UiState.Success(shelves)
        } else {
            homeState
        }
    }

    var updateDialogShown by rememberSaveable { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    val updateAvailable by viewModel.updateAvailable.collectAsStateWithLifecycle()
    val updateNotice = updateAvailable

    LaunchedEffect(updateNotice) {
        if (updateNotice != null && !updateDialogShown) {
            updateDialogShown = true
            showUpdateDialog = true
        }
    }
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val exploreState by viewModel.explore.collectAsStateWithLifecycle()
    val selectedMoodGenre by viewModel.selectedMoodGenre.collectAsStateWithLifecycle()
    val moodGenreShelves by viewModel.moodGenreShelves.collectAsStateWithLifecycle()
    val libraryState by viewModel.library.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val searchSource by viewModel.searchSource.collectAsStateWithLifecycle()
    val libraryResults by viewModel.libraryResults.collectAsStateWithLifecycle()
    val addonResults by viewModel.addonResults.collectAsStateWithLifecycle()
    val dataSaverEnabled by AppSettings.dataSaverEnabled.collectAsStateWithLifecycle()
    val addonCeiling = AppSettings.ceilingFor(
        wifi = AppSettings.audioQualityWifi.collectAsStateWithLifecycle().value,
        cellular = AppSettings.audioQualityCellular.collectAsStateWithLifecycle().value,
        metered = AppSettings.meteredConnection.collectAsStateWithLifecycle().value,
        override = AppSettings.streamCeilingOverride.collectAsStateWithLifecycle().value,
    ).let { selected ->
        if (dataSaverEnabled) com.music.audify.data.settings.AudioQuality.LOW else selected
    }
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
    val incomingJamInvite by JamInviteLink.pending.collectAsStateWithLifecycle()
    var activeJamInviteCode by rememberSaveable { mutableStateOf<String?>(null) }
    var activeJamInviteServer by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(incomingJamInvite) {
        val invite = incomingJamInvite ?: return@LaunchedEffect
        activeJamInviteCode = invite.code
        activeJamInviteServer = invite.serverUrl
        dismissPlayer()
        replayStory = null
        showReplayShare = false
        webSession = null
        navigator.reset(AppRoute.Settings, AppRoute.ListenTogether)
        JamInviteLink.handled()
    }
    LaunchedEffect(signedIn, activeJamInviteCode) {
        if (signedIn && activeJamInviteCode != null) {
            navigator.pushAll(AppRoute.Settings, AppRoute.ListenTogether)
        }
    }
    val account by viewModel.account.collectAsStateWithLifecycle()
    val selectedChannelName by viewModel.selectedChannelName.collectAsStateWithLifecycle()
    val googleAccounts by viewModel.googleAccounts.collectAsStateWithLifecycle()
    val activeAccountId by viewModel.activeAccountId.collectAsStateWithLifecycle()
    val activeProfileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    LaunchedEffect(route, activeAccountId, activeProfileId) {
        // Reuse the account state already collected for the app instead of
        // creating duplicate subscriptions just for the Settings status row.
        // Also avoid initializing sync infrastructure during Home startup.
        if (route != AppRoute.Settings && route !is AppRoute.SettingsSection) {
            return@LaunchedEffect
        }
        val syncAccountId = activeAccountId
        val syncProfileId = activeProfileId
        youtubeSyncRefreshing = true
        try {
            youtubeSyncStatus = if (syncAccountId == null || syncProfileId == null) {
                "Sign in to view sync status."
            } else {
                runCatching {
                    LocalFirstRepository.initialize(context)
                    LocalFirstRepository.syncStatusText(syncAccountId, syncProfileId)
                }
                    .getOrElse { "Sync status unavailable: ${it.message ?: "unknown error"}" }
            }
        } finally {
            youtubeSyncRefreshing = false
        }
    }
    val historyState by viewModel.history.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val lyricsSource by viewModel.lyricsSource.collectAsStateWithLifecycle()
    val lyricsChecked by viewModel.lyricsChecked.collectAsStateWithLifecycle()
    val lyricsProviderStates by viewModel.lyricsProviderStates.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val searchSuggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val searchLoadingMore by viewModel.searchLoadingMore.collectAsStateWithLifecycle()
    val searchScrollReset by viewModel.searchScrollReset.collectAsStateWithLifecycle()
    val releaseLibrary by viewModel.releaseLibrary.collectAsStateWithLifecycle()
    val isLocalDetail = detail?.browseId.isDeviceFolder()
    val isReleaseDetail = detail != null && !isLocalDetail && detail.type != BrowseType.ARTIST
    val detailSongSorts by AppSettings.detailSongSorts.collectAsStateWithLifecycle()
    val songSort = topDetail?.browseId?.let { detailSongSorts[it] } ?: SongSort.DEFAULT
    var songSortMenuOpen by remember { mutableStateOf(false) }
    var detailActionsExpanded by rememberSaveable(topDetail?.browseId) { mutableStateOf(false) }
    val downloadedMusicSort by AppSettings.downloadedMusicSort.collectAsStateWithLifecycle()
    val localMusicSort by AppSettings.localMusicSort.collectAsStateWithLifecycle()
    val downloadedMusicViewType by AppSettings.downloadedMusicViewType.collectAsStateWithLifecycle()
    val localMusicViewType by AppSettings.localMusicViewType.collectAsStateWithLifecycle()
    val folderSortOf: (String) -> LocalMusicSort = { id ->
        if (id == "local:downloads") downloadedMusicSort else localMusicSort
    }
    val folderViewTypeOf: (String) -> LibraryViewType = { id ->
        if (id == "local:downloads") downloadedMusicViewType else localMusicViewType
    }
    var folderMenuOpen by remember { mutableStateOf(false) }
    var detailSearching by rememberSaveable(topDetail?.browseId) { mutableStateOf(false) }
    val likeStatuses by viewModel.likeStatuses.collectAsStateWithLifecycle()
    val offlineLiked by OfflinePlaylists.liked.collectAsStateWithLifecycle()
    val offlinePlaylists by OfflinePlaylists.playlists.collectAsStateWithLifecycle()
    val offlinePlaylistGroups = remember(offlinePlaylists) { offlinePlaylists.map { it.toGroup() } }
    val likeStatusOf: (Song) -> LikeStatus = { song ->
        val uri = song.localUri
        when {
            uri != null -> if (uri in offlineLiked) LikeStatus.LIKE else LikeStatus.INDIFFERENT
            else -> likeStatuses[song.videoId] ?: LikeStatus.INDIFFERENT
        }
    }
    val toggleLikeOf: (Song) -> Unit = { song ->
        val becomingFavourite = likeStatusOf(song) != LikeStatus.LIKE
        if (song.localUri != null) OfflinePlaylists.toggleLike(song) else viewModel.toggleLike(song.videoId)
        catController.onFavouriteToggled(becomingFavourite)
    }
    val pinnedToOriginal by OriginalVersion.pinned.collectAsStateWithLifecycle()
    val qualityUpgradesInFlight by NerdStats.racingLossless.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val ownedPlaylistPages by viewModel.playlistOwned.collectAsStateWithLifecycle()
    val playlistsLoading by viewModel.playlistsLoading.collectAsStateWithLifecycle()

    val savedDownloads by Downloads.saved.collectAsStateWithLifecycle()
    val localMusicFolderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val filterNonMusicAudio by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    val webdavUrl by AppSettings.webdavUrl.collectAsStateWithLifecycle()
    val smbHost by AppSettings.smbHost.collectAsStateWithLifecycle()
    val librarySort by AppSettings.librarySort.collectAsStateWithLifecycle()
    val savedCollections by Downloads.collections.collectAsStateWithLifecycle()
    val downloadedReleases = remember(savedCollections, savedDownloads) {
        Downloads.savedReleases()
    }
    val pinnedCards by AppSettings.pinnedCards.collectAsStateWithLifecycle()
    val spotifyPinnedItems = remember(pinnedCards) {
        pinnedCards.map { (id, card) ->
            ShelfItem(
                title = card.title,
                subtitle = card.subtitle,
                thumbnailUrl = card.thumbnailUrl,
                videoId = null,
                browseId = id,
            )
        }
    }
    val localPlaylists by com.music.audify.data.spotify.LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val smartPlaylistDefinitions by com.music.audify.data.playlist.SmartPlaylistStore.definitions.collectAsStateWithLifecycle()
    val localPlaylistSubtitleFormat = stringResource(R.string.local_playlist_subtitle)
    val localPlaylistItems = remember(localPlaylists, localPlaylistSubtitleFormat) {
        localPlaylists.map { playlist ->
            ShelfItem(
                title = playlist.title,
                subtitle = String.format(java.util.Locale.getDefault(), localPlaylistSubtitleFormat, playlist.songs.size),
                thumbnailUrl = playlist.coverUrl
                    ?: playlist.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
                videoId = null,
                browseId = playlist.browseId,
            )
        }
    }
    val downloadIdFor: (String?) -> String? = { id ->
        id?.let { Downloads.recordIdOf(it) ?: it }?.takeIf { it in savedCollections }
    }
    LaunchedEffect(savedDownloads, savedCollections, topDetail?.browseId, localPlaylists) {
        val openPage = topDetail ?: return@LaunchedEffect
        val open = openPage.browseId
        val folder = LocalGroups.folderOf(open) ?: open
        if (openPage.songs !is UiState.Loading &&
            (folder == "local:downloads" || folder == CACHE_FOLDER_BROWSE_ID || Downloads.recordIdOf(open) != null ||
                com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(open) != null)
        ) {
            viewModel.reloadLocalDetail(open)
        }
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        val open = topDetail?.browseId ?: return@LifecycleEventEffect
        if (open == "local:downloads" || LocalGroups.folderOf(open) == "local:downloads") {
            viewModel.reloadLocalDetail(open)
        }
    }
    LaunchedEffect(topDetail?.browseId, offlinePlaylists) {
        val openPage = topDetail ?: return@LaunchedEffect
        if (openPage.songs !is UiState.Loading && OfflinePlaylists.isOfflinePlaylist(openPage.browseId)) {
            viewModel.reloadLocalDetail(openPage.browseId)
        }
    }
    LaunchedEffect(localMusicFolderUri, filterNonMusicAudio) {
        val open = topDetail?.browseId
        if (open == "local:all" || LocalGroups.folderOf(open) == "local:all") {
            viewModel.reloadLocalDetail(open!!)
        }
    }
    LaunchedEffect(webdavUrl) {
        if (topDetail?.browseId == com.music.audify.data.webdav.WebDavConfig.BROWSE_ID) {
            viewModel.reloadLocalDetail(com.music.audify.data.webdav.WebDavConfig.BROWSE_ID)
        }
    }
    LaunchedEffect(smbHost) {
        if (topDetail?.browseId == com.music.audify.data.smb.SmbConfig.BROWSE_ID) {
            viewModel.reloadLocalDetail(com.music.audify.data.smb.SmbConfig.BROWSE_ID)
        }
    }
    val controller = rememberMediaController()
    val player = rememberPlayerState(controller)
    LaunchedEffect(player.isPlaying) {
        catController.onPlaybackChanged(player.isPlaying)
    }
    var observedNekoTrackId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(player.song?.videoId) {
        val trackId = player.song?.videoId ?: return@LaunchedEffect
        if (observedNekoTrackId != null && observedNekoTrackId != trackId) {
            catController.onTrackChanged(player.song.title)
        }
        observedNekoTrackId = trackId
    }
    LaunchedEffect(player.error) {
        if (player.error != null) catController.onPlaybackError()
    }
    val panelArtUrl = com.music.audify.ui.components.rememberRemoteArtworkUrl(player.song)
    val panelArtColor = com.music.audify.ui.theme.rememberArtworkPanelColor(panelArtUrl)
        ?: androidx.compose.ui.graphics.Color(0xFF151517)
    androidx.compose.runtime.SideEffect { playerDock.panelColor = panelArtColor }
    DisposableEffect(controller) {
        MusicVideoEngine.attach(controller)
        onDispose { MusicVideoEngine.attach(null) }
    }
    val awaitingPartyStart by ListenTogether.awaitingStart.collectAsStateWithLifecycle()
    val playPauseBusy = player.isLoading || awaitingPartyStart
    val controlsLocked = partyState.controlsLocked
    var queueNotice by remember { mutableStateOf<QueueActionNotice?>(null) }
    var queueNoticeId by remember { mutableIntStateOf(0) }
    val showQueueNotice: (String) -> Unit = { message ->
        queueNoticeId += 1
        queueNotice = QueueActionNotice(queueNoticeId, message)
    }
    LaunchedEffect(queueNotice?.id) {
        val shown = queueNotice ?: return@LaunchedEffect
        delay(3_000)
        if (queueNotice?.id == shown.id) queueNotice = null
    }
    val hostOnlyMessage = stringResource(R.string.listen_together_host_only_notice)
    val showHostOnlyNotice: () -> Unit = { showQueueNotice(hostOnlyMessage) }

    val refusedByHost: () -> Boolean = {
        val locked = ListenTogether.state.value.controlsLocked
        if (locked) showHostOnlyNotice()
        locked
    }

    val togglePlayPause: () -> Unit = {
        controller?.let { c ->
            val party = ListenTogether.state.value
            if (party.controlsLocked && !party.playback.isPlaying && !c.isPlaying) {
                showHostOnlyNotice()
            } else if (c.isPlaying) {
                c.pause()
            } else {
                c.play()
            }
        }
    }
    val shuffleEnabled by QueueShuffle.enabled.collectAsStateWithLifecycle()
    com.music.audify.ui.components.StarPromptHost(isPlaying = player.isPlaying)
    val versionContext = LocalContext.current
    val missingVersions = remember { mutableStateListOf<String>() }
    var convertedFromVideo by remember { mutableStateOf<Song?>(null) }
    var convertedAudioId by remember { mutableStateOf<String?>(null) }
    var switchingAudioVersion by remember { mutableStateOf(false) }
    var keepVideoId by remember { mutableStateOf<String?>(null) }
    var convertedFromAudio by remember { mutableStateOf<Song?>(null) }
    var convertedVideoId by remember { mutableStateOf<String?>(null) }
    var optimisticVersionSong by remember { mutableStateOf<Song?>(null) }

    val syncedLyricsEnabled by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val lyricsSources by AppSettings.lyricsSources.collectAsStateWithLifecycle()
    val lyricsSourceOrder by AppSettings.lyricsSourceOrder.collectAsStateWithLifecycle()
    val prioritizeSyllableSync by AppSettings.prioritizeSyllableSync.collectAsStateWithLifecycle()
    LaunchedEffect(
        player.song?.videoId, player.durationMs, syncedLyricsEnabled, lyricsSources,
        lyricsSourceOrder, prioritizeSyllableSync,
    ) {
        player.song?.let {
            viewModel.loadLyrics(
                it.videoId,
                it.title,
                it.artist,
                player.durationMs.takeIf { ms -> ms > 0L } ?: it.durationMillis(),
                it.albumName,
                it.localUri,
            )
        }
    }

    val homeListState = rememberLazyListState()
    val exploreListState = rememberLazyListState()
    val moodGenreListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val historyListState = rememberLazyListState()
    val libraryShowAllGridState = rememberLazyGridState()
    val moodsGridState = rememberLazyGridState()
    val searchListState = rememberLazyListState()
    val currentListState = when (selectedTab) {
        TAB_HOME -> homeListState
        TAB_EXPLORE -> if (selectedMoodGenre == null) exploreListState else moodGenreListState
        TAB_LIBRARY -> libraryListState
        else -> if (selectedMoodGenre == null) searchListState else moodGenreListState
    }

    val homePull = rememberElasticRefreshState()
    val explorePull = rememberElasticRefreshState()
    val libraryPull = rememberElasticRefreshState()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val currentFeed = when {
        route != null || detail != null -> null
        selectedTab == TAB_HOME -> MainViewModel.Feed.HOME
        selectedTab == TAB_EXPLORE -> MainViewModel.Feed.EXPLORE
        selectedTab == TAB_LIBRARY -> MainViewModel.Feed.LIBRARY
        else -> null
    }
    LaunchedEffect(currentFeed, selectedHomeProvider) {
        if (currentFeed == MainViewModel.Feed.HOME) viewModel.onHomeShown()
        if (currentFeed == MainViewModel.Feed.LIBRARY) viewModel.onLibraryShown()
    }
    LaunchedEffect(selectedTab) { cancelCoverFlight() }

    val scrolled by remember(currentListState) {
        derivedStateOf {
            currentListState.firstVisibleItemIndex > 0 ||
                currentListState.firstVisibleItemScrollOffset > 24
        }
    }

    val replayEntryId = navigator.entries.lastOrNull { it.route == AppRoute.Replay }?.id
    val replayListState = remember(replayEntryId, replayLandingPage) { LazyListState() }
    val replayScrolled by remember(replayListState) {
        derivedStateOf {
            replayListState.firstVisibleItemIndex > 0 ||
                replayListState.firstVisibleItemScrollOffset > 24
        }
    }

    val detailListStates = remember { mutableMapOf<String, LazyListState>() }
    val detailListState = topDetail?.browseId?.let { browseId ->
        detailListStates.getOrPut(browseId) { LazyListState() }
    } ?: remember { LazyListState() }
    val localFolderStates = remember { mutableMapOf<String, LocalFolderState>() }
    LaunchedEffect(detailStack.map { it.browseId }) {
        val open = detailStack.mapTo(HashSet()) { it.browseId }
        detailListStates.keys.retainAll(open)
        localFolderStates.keys.retainAll(open)
    }
    val showListenTogetherTab by AppSettings.showListenTogetherTab.collectAsStateWithLifecycle()
    val showSearchTab by AppSettings.showSearchTab.collectAsStateWithLifecycle()
    LaunchedEffect(showSearchTab) {
        if (showSearchTab && selectedTab == TAB_EXPLORE) {
            selectedTab = TAB_SEARCH
        } else if (!showSearchTab && selectedTab == TAB_SEARCH) {
            selectedTab = TAB_EXPLORE
            searchFocusRequested = false
        }
    }
    val togetherTabIndex = togetherBarIndex(showListenTogetherTab)
    val settingsTabIndex = settingsBarIndex(showListenTogetherTab)
    val pageStates = rememberSaveableStateHolder()
    val pageKeysSeen = remember { mutableSetOf<String>() }
    val livePageKeys = navigator.entries.map { AppDestination.Route(it).key } +
        detailStack.map { AppDestination.Release(it.browseId).key } +
        com.music.audify.ui.navigation.routeBackedPrimaryTabKeys(
            settingsTabIndex = settingsTabIndex,
            togetherTabIndex = togetherTabIndex,
            settingsOnStack = AppRoute.Settings in navigator,
            togetherOnStack = AppRoute.ListenTogether in navigator,
        )
    LaunchedEffect(livePageKeys) {
        val gone = pageKeysSeen.filter { it !in livePageKeys }
        gone.forEach(pageStates::removeState)
        pageKeysSeen.removeAll(gone.toSet())
    }
    val detailTitleDrop = with(LocalDensity.current) { DETAIL_TITLE_DROP.toPx() }

    val pageScroll = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val pageScrollByKey = remember { mutableMapOf<String, Float>() }
    val pageScrollHolder = remember { object { var key: String = "" } }
    val pageTitleFadePx = with(LocalDensity.current) { 64.dp.toPx() }
    val pageScrollConnection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): androidx.compose.ui.geometry.Offset {
                if (consumed.y != 0f) {
                    val next = (pageScroll.floatValue - consumed.y).coerceAtLeast(0f)
                    pageScroll.floatValue = next
                    pageScrollByKey[pageScrollHolder.key] = next
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    val detailScrolled by remember(detailListState, detailTitleDrop) {
        derivedStateOf {
            detailListState.firstVisibleItemIndex > 0 ||
                detailListState.firstVisibleItemScrollOffset > detailTitleDrop
        }
    }

    val homeLabel = stringResource(R.string.home)
    val exploreLabel = stringResource(R.string.explore)
    val libraryLabel = stringResource(R.string.library)
    val searchLabel = stringResource(R.string.search)
    val settingsLabel = stringResource(R.string.settings)
    val listenTogetherTabLabel = stringResource(R.string.listen_together_tab)
    val historyLabel = stringResource(R.string.history)
    val replayLabel = stringResource(R.string.replay)
    val queueLabel = stringResource(R.string.queue)
    val sharedLinkLabel = stringResource(R.string.shared_link)
    val openedFileLabel = stringResource(R.string.opened_file)
    val tabs = remember(homeLabel, exploreLabel, libraryLabel, searchLabel, settingsLabel, listenTogetherTabLabel, showListenTogetherTab, showSearchTab) {
        buildList {
            add(BottomTab(homeLabel, AudifyIcons.Home))
            if (showSearchTab) add(BottomTab(searchLabel, AudifyIcons.Search))
            else add(BottomTab(exploreLabel, AudifyIcons.TabExplore))
            add(BottomTab(libraryLabel, AudifyIcons.TabLibrary))
            if (showListenTogetherTab) add(BottomTab(listenTogetherTabLabel, SfIcons.Groups))
            add(BottomTab(settingsLabel, Icons.Rounded.Settings))
        }
    }
    val selectedBarIndex = selectedBarIndexFor(
        selectedTab = selectedTab,
        route = route,
        showListenTogetherTab = showListenTogetherTab,
        settingsOnStack = AppRoute.Settings in navigator,
        showSearchTab = showSearchTab,
    )

    val scope = rememberCoroutineScope()

    fun uploadToWebDav(songs: List<Song>) {
        scope.launch {
            val summary = com.music.audify.data.webdav.WebDavUploads.upload(context, songs)
            if (summary.total > 0) {
                showQueueNotice(
                    webdavUploadSummaryTemplate
                        .replace("%1\$d", summary.uploaded.toString())
                        .replace("%2\$d", summary.skipped.toString())
                        .replace("%3\$d", summary.failed.toString()),
                )
            }
            if (summary.uploaded > 0 &&
                topDetail?.browseId == com.music.audify.data.webdav.WebDavConfig.BROWSE_ID
            ) {
                viewModel.reloadLocalDetail(com.music.audify.data.webdav.WebDavConfig.BROWSE_ID)
            }
        }
    }

    suspend fun switchToMusicOnly(song: Song, pauseWhileResolving: Boolean) {
        val c = controller ?: return
        val index = c.currentMediaItemIndex
        if (index !in 0 until c.mediaItemCount ||
            c.currentMediaItem?.mediaId != song.videoId ||
            switchingAudioVersion
        ) return

        val resumeAfterResolution = pauseWhileResolving && c.playWhenReady
        switchingAudioVersion = true
        keepVideoId = null
        val holdUntilAligned = AppSettings.smartVersionAlignment.value
        if (holdUntilAligned) AppSettings.versionAlignmentInProgress.value = true
        if (pauseWhileResolving) c.pause()
        try {
            TrackLog.d("Player", "audio switch requested for '${song.title}'", song.videoId)
            val audio = runCatching { YtMusicRepository.resolveAudio(song) }.getOrNull()
            val stillCurrent = c.currentMediaItemIndex == index &&
                c.currentMediaItem?.mediaId == song.videoId

            if (audio == null || audio.videoId == song.videoId) {
                TrackLog.w("Player", "audio switch found no distinct official song", song.videoId)
                val confirmedMissing = audio != null && YtMusicRepository.hasNoAudioVersion(song.videoId)
                if (confirmedMissing && song.videoId !in missingVersions) missingVersions += song.videoId
                if (stillCurrent && confirmedMissing) showQueueNotice(noAudioVersionMessage)
                if (stillCurrent && resumeAfterResolution) c.play()
                return
            }
            if (!stillCurrent) {
                TrackLog.d("Player", "audio switch discarded; listener changed track", song.videoId)
                return
            }

            convertedFromVideo = song
            convertedAudioId = audio.videoId
            TrackLog.d("Player", "audio switch applying '${audio.title}' (${audio.videoId})", song.videoId)
            val target = audio.copy(
                isVideoOrigin = true,
                queueTier = song.queueTier,
                queueEntryId = song.queueEntryId,
                radioName = song.radioName,
                playbackSource = song.playbackSource,
                playbackSourceType = song.playbackSourceType,
                playbackSourceId = song.playbackSourceId,
            )
            if (!holdUntilAligned ||
                VersionAudioAligner.getCachedOffsetMs(song.videoId, target.videoId) != null ||
                YtMusicRepository.versionTimeMap(song.videoId, target.videoId) != null
            ) {
                optimisticVersionSong = target
            }
            if (holdUntilAligned) AppSettings.versionAlignmentInProgress.value = false
            c.swapToVersion(target)
        } finally {
            if (holdUntilAligned) AppSettings.versionAlignmentInProgress.value = false
            switchingAudioVersion = false
        }
    }

    suspend fun switchToVideo(song: Song, pauseWhileResolving: Boolean) {
        val c = controller ?: return
        val index = c.currentMediaItemIndex
        if (index !in 0 until c.mediaItemCount ||
            c.currentMediaItem?.mediaId != song.videoId ||
            switchingAudioVersion
        ) return

        val resumeAfterResolution = pauseWhileResolving && c.playWhenReady
        switchingAudioVersion = true
        val holdUntilAligned = AppSettings.smartVersionAlignment.value
        if (holdUntilAligned) AppSettings.versionAlignmentInProgress.value = true
        if (pauseWhileResolving) c.pause()
        try {
            TrackLog.d("Player", "video switch requested for '${song.title}'", song.videoId)
            val video = runCatching { YtMusicRepository.resolveVideo(song) }.getOrNull()
            val stillCurrent = c.currentMediaItemIndex == index &&
                c.currentMediaItem?.mediaId == song.videoId

            if (video == null || video.videoId == song.videoId) {
                TrackLog.w("Player", "video switch found no distinct video", song.videoId)
                if (song.videoId !in missingVersions) missingVersions += song.videoId
                if (stillCurrent) showQueueNotice(noVideoVersionMessage)
                if (stillCurrent && resumeAfterResolution) c.play()
                return
            }
            if (!stillCurrent) {
                TrackLog.d("Player", "video switch discarded; listener changed track", song.videoId)
                return
            }

            convertedFromAudio = song
            convertedVideoId = video.videoId
            TrackLog.d("Player", "video switch applying '${video.title}' (${video.videoId})", song.videoId)
            val target = video.copy(
                queueTier = song.queueTier,
                queueEntryId = song.queueEntryId,
                radioName = song.radioName,
                playbackSource = song.playbackSource,
                playbackSourceType = song.playbackSourceType,
                playbackSourceId = song.playbackSourceId,
            )
            if (!holdUntilAligned ||
                VersionAudioAligner.getCachedOffsetMs(song.videoId, target.videoId) != null ||
                YtMusicRepository.versionTimeMap(song.videoId, target.videoId) != null
            ) {
                optimisticVersionSong = target
            }
            if (holdUntilAligned) AppSettings.versionAlignmentInProgress.value = false
            c.swapToVersion(target)
        } finally {
            if (holdUntilAligned) AppSettings.versionAlignmentInProgress.value = false
            switchingAudioVersion = false
        }
    }

    fun playFrom(
        allSongs: List<Song>,
        allIndex: Int,
        source: QueueSource,
        boundedContext: Boolean = false,
        continuationToken: String? = null,
    ) {
        if (allSongs.getOrNull(allIndex)?.isUnresolvedSpotify == true) return
        val songs = allSongs.filterNot { it.isUnresolvedSpotify }
        val index = songs.indexOf(allSongs.getOrNull(allIndex)).coerceAtLeast(0)
        val requestGeneration = ++playRequestGeneration
        activeRadioSeed = null
        scope.launch {
            playbackStartMutex.withLock {
                if (requestGeneration != playRequestGeneration) return@withLock
                if (refusedByHost()) return@withLock
                val c = controller ?: return@withLock
                val currentTimeline = player.queue.takeIf { it.size == c.mediaItemCount }
                    ?: (0 until c.mediaItemCount).map { c.getMediaItemAt(it).toSong() }
                val currentIndex = c.currentMediaItemIndex

                if (ListenTogether.state.value.inParty) {
                    val selectedSong = songs.getOrNull(index) ?: return@withLock
                    val party = ListenTogether.state.value
                    val partyQueue = party.queue.items
                    val partyIndex = partyQueueIndexOf(party.queue, party.playback, party.playback.track?.videoId)
                    val upcomingPartyTracks = if (partyIndex >= 0) {
                        partyQueue.drop(partyIndex + 1)
                    } else {
                        emptyList()
                    }
                    val timeline = QueueCoordinator.buildPartyPlaybackQueue(
                        tappedSong = selectedSong,
                        source = source,
                        upcomingPartyTracks = upcomingPartyTracks,
                    )
                    c.playSongs(timeline, 0)
                } else {
                    val bounded = boundedContext || songs.size > BoundedQueuePlanner.MAX_PHYSICAL_CONTEXT
                    if (bounded && !CastController.state.value.casting) {
                        c.playBoundedContext(songs, index, source, continuationToken)
                    } else {
                        val result = QueueCoordinator.buildContextQueue(
                            currentTimeline = currentTimeline,
                            currentIndex = currentIndex,
                            newContextSongs = songs,
                            selectedIndex = index,
                            contextSource = source,
                        )
                        c.playSongs(result.timeline, result.startIndex)
                    }
                }
            }
        }
    }
    val play: (List<Song>, Int) -> Unit = { songs, index ->
        val first = songs.getOrNull(index)
        val source = QueueSource(
            title = first?.playbackSource ?: first?.albumName ?: queueLabel,
            type = first?.playbackSourceType ?: PlaybackSourceType.QUEUE,
            id = first?.playbackSourceId,
        )
        playFrom(songs, index, source)
    }
    var lastTrackId by remember { mutableStateOf(player.song?.videoId) }
    LaunchedEffect(player.song?.videoId) {
        val id = player.song?.videoId ?: return@LaunchedEffect
        val previous = lastTrackId
        lastTrackId = id
        if (previous != null && previous != id &&
            AppSettings.lastPlayerScreen.value == LastPlayerScreen.LYRICS
        ) {
            AppSettings.setLastPlayerScreen(LastPlayerScreen.MAIN)
        }
    }
    LaunchedEffect(player.song?.videoId) {
        if (optimisticVersionSong?.videoId == player.song?.videoId ||
            (optimisticVersionSong != null && player.song?.videoId != convertedAudioId && player.song?.videoId != convertedVideoId && player.song?.videoId != keepVideoId)
        ) {
            optimisticVersionSong = null
        }
        if (activeRadioSeed?.first != player.song?.videoId) activeRadioSeed = null
        if (keepVideoId != player.song?.videoId) keepVideoId = null
        if (player.song?.videoId != convertedAudioId) {
            convertedFromVideo = null
            convertedAudioId = null
            switchingAudioVersion = false
        }
        if (player.song?.videoId != convertedVideoId) {
            convertedFromAudio = null
            convertedVideoId = null
            switchingAudioVersion = false
        }
    }

    val playRadio: (Song, QueueSource) -> Unit = { song, source ->
        playRequestGeneration++
        activeRadioSeed = null
        if (song.isVideo) com.music.audify.playback.MusicOnlyPlayback.keep(song.videoId)
        scope.launch {
            if (refusedByHost()) return@launch
            val c = controller ?: return@launch
            val currentTimeline = player.queue.takeIf { it.size == c.mediaItemCount }
                ?: (0 until c.mediaItemCount).map { c.getMediaItemAt(it).toSong() }
            val currentIndex = c.currentMediaItemIndex
            val oneOffQueue = QueueCoordinator.buildOneOffQueue(
                currentTimeline = currentTimeline,
                currentIndex = currentIndex,
                tappedSong = song,
                source = source,
            )
            c.playSongs(oneOffQueue, 0)
        }
    }

    val startRadio: (Song) -> Unit = { song ->
        val originalController = controller
        if (originalController != null && !refusedByHost()) {
            val request = ++playRequestGeneration
            val originalManualQueue = (0 until originalController.mediaItemCount)
                .map { originalController.getMediaItemAt(it) }
                .filterNot { it.fromAutoplay }
                .map { it.mediaId }
            scope.launch {
                val seed = song.copy(
                    radioName = song.title,
                    playbackSource = song.title,
                    playbackSourceType = PlaybackSourceType.SHARED_LINK,
                    playbackSourceId = song.videoId,
                )
                val related = loadAutoplayTracks(
                    existing = listOf(seed),
                    seedSong = seed,
                    limit = INITIAL_RADIO_TRACKS,
                ).getOrElse {
                    if (request == playRequestGeneration) {
                        Toast.makeText(context, R.string.couldnt_load_tracks, Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                if (related.isEmpty()) {
                    if (request == playRequestGeneration) {
                        Toast.makeText(context, R.string.couldnt_load_tracks, Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                val activeController = controller
                val activeManualQueue = (0 until activeController.mediaItemCount)
                    .map { activeController.getMediaItemAt(it) }
                    .filterNot { it.fromAutoplay }
                    .map { it.mediaId }
                if (request != playRequestGeneration || activeManualQueue != originalManualQueue) {
                    return@launch
                }
                activeController.beginRadioQueue()
                val currentIndex = activeController.currentMediaItemIndex
                val currentItem = activeController.currentMediaItem
                if (currentIndex >= 0 && currentItem?.mediaId == song.videoId) {
                    activeController.addMediaItems(currentIndex + 1, related.map { it.toMediaItem() })
                    val oldTail = currentIndex + 1 + related.size
                    if (oldTail < activeController.mediaItemCount) {
                        activeController.removeMediaItems(oldTail, activeController.mediaItemCount)
                    }
                    if (currentIndex > 0) activeController.removeMediaItems(0, currentIndex)
                    activeRadioSeed = song.videoId to song.title
                } else {
                    activeRadioSeed = null
                    activeController.playSongs(listOf(seed) + related, 0)
                }
                activeController.commitRadioQueue()
                Toast.makeText(
                    context,
                    radioStartedTemplate.replace("%1\$s", song.title),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
    val openTopPick: (TopPick, String) -> Unit = { pick, label ->
        val pageId = when (pick.kind) {
            TopPickKind.LATEST_RELEASE -> pick.browseId
            TopPickKind.FEATURED_ARTIST, TopPickKind.ARTIST_AND_SIMILAR -> pick.artistBrowseId
            TopPickKind.PERSONAL_STATION, TopPickKind.NEW_RELEASE_MIX, TopPickKind.DISCOVERY_STATION ->
                pick.watch?.playlistId
                    ?.takeIf { it.isNotBlank() && !it.startsWith("RDAMVM") }
                    ?.let { if (it.startsWith("VL")) it else "VL$it" }
            else -> null
        }
        if (pick.kind == TopPickKind.MOST_PLAYED) {
            viewModel.openMostPlayed(pick, label)
        } else if (pick.kind == TopPickKind.MADE_FOR_YOU_MIX) {
            viewModel.openMix(pick, label)
        } else if (pageId != null) {
            viewModel.openDetail(
                browseId = pageId,
                title = pick.title.ifBlank { label },
                subtitle = pick.artistName.orEmpty(),
                thumbnailUrl = pick.images.firstOrNull(),
            )
        } else if (controller != null && !refusedByHost()) {
            val request = ++playRequestGeneration
            scope.launch {
                val songs = TopPicks.queue(pick).getOrNull().orEmpty()
                if (request != playRequestGeneration) return@launch
                val activeController = controller
                if (songs.isEmpty()) {
                    Toast.makeText(context, R.string.couldnt_load_tracks, Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val sourceId = pick.watch?.playlistId ?: pick.mood?.name
                val station = songs.map {
                    it.copy(
                        radioName = label,
                        playbackSource = label,
                        playbackSourceType = PlaybackSourceType.HOME,
                        playbackSourceId = sourceId,
                    )
                }
                activeRadioSeed = null
                activeController.beginRadioQueue()
                activeController.playSongs(station, 0)
                activeController.commitRadioQueue()
            }
        }
    }
    val playMood: (TopPickMood, String) -> Unit = { mood, title ->
        openTopPick(TopPicks.moodStation(mood), title)
    }
    val addToQueue: (Song) -> Unit = { song ->
        scope.launch {
            if (refusedByHost()) return@launch
            controller?.let {
                if (ListenTogether.state.value.inParty) {
                    val upcoming = (it.mediaItemCount - (it.currentMediaItemIndex + 1)).coerceAtLeast(0)
                    if (upcoming >= 25) {
                        showQueueNotice(partyQueueFullTemplate.replace("%1\$d", "25"))
                        return@launch
                    }
                }
                val current = it.currentMediaItem?.toSong()
                val timeline = player.queue.takeIf { q -> q.size == it.mediaItemCount }
                    ?: (0 until it.mediaItemCount).map { idx -> it.getMediaItemAt(idx).toSong() }
                val at = QueueCoordinator.findUserQueueInsertionIndex(
                    timeline = timeline,
                    currentIndex = it.currentMediaItemIndex,
                    isNext = false,
                )
                val queued = song.copy(
                    radioName = current?.radioName,
                    playbackSource = current?.playbackSource ?: queueLabel,
                    playbackSourceType = current?.playbackSourceType ?: PlaybackSourceType.QUEUE,
                    playbackSourceId = current?.playbackSourceId,
                ).asQueueEntry(QueueTier.USER_QUEUE)
                it.addMediaItem(at, queued.toMediaItem())
                showQueueNotice(songAddedToQueueMessage)
                catController.onQueueUpdated()
            }
        }
    }
    val playNext: (Song) -> Unit = { song ->
        scope.launch {
            if (refusedByHost()) return@launch
            controller?.let {
                if (ListenTogether.state.value.inParty) {
                    val upcoming = (it.mediaItemCount - (it.currentMediaItemIndex + 1)).coerceAtLeast(0)
                    if (upcoming >= 25) {
                        showQueueNotice(partyQueueFullTemplate.replace("%1\$d", "25"))
                        return@launch
                    }
                }
                val current = it.currentMediaItem?.toSong()
                val timeline = player.queue.takeIf { q -> q.size == it.mediaItemCount }
                    ?: (0 until it.mediaItemCount).map { idx -> it.getMediaItemAt(idx).toSong() }
                val at = QueueCoordinator.findUserQueueInsertionIndex(
                    timeline = timeline,
                    currentIndex = it.currentMediaItemIndex,
                    isNext = true,
                )
                val queued = song.copy(
                    radioName = current?.radioName,
                    playbackSource = current?.playbackSource ?: queueLabel,
                    playbackSourceType = current?.playbackSourceType ?: PlaybackSourceType.QUEUE,
                    playbackSourceId = current?.playbackSourceId,
                ).asQueueEntry(QueueTier.USER_QUEUE)
                it.addMediaItem(at, queued.toMediaItem())
                showQueueNotice(songWillPlayNextMessage)
                catController.onQueueUpdated(playingNext = true)
            }
        }
    }
    val onSongSwipe: (Song) -> Unit = { song ->
        if (AppSettings.swipeToPlayNext.value) playNext(song) else addToQueue(song)
    }

    fun openByName(
        browseId: String?,
        name: String,
        subtitle: String?,
        type: BrowseType,
        artwork: String? = null,
    ) {
        if (browseId != null) {
            val credit = subtitle ?: if (type == BrowseType.ARTIST) artistLabel else albumLabel
            viewModel.openDetail(browseId, name, credit, artwork, type)
            return
        }
        scope.launch {
            val filter = if (type == BrowseType.ARTIST) {
                SearchFilter.ARTISTS
            } else {
                SearchFilter.ALBUMS
            }
            val query = listOfNotNull(name, subtitle).joinToString(" ")
            val hit = YtMusicRepository.search(query, filter).getOrNull()
                ?.filterIsInstance<SearchResult.Browse>()
                ?.firstOrNull()
                ?.item
            if (hit == null) {
                Toast.makeText(
                    context,
                    couldntFindTemplate.replace("%1\$s", name),
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                viewModel.openDetail(
                    hit.browseId,
                    hit.title,
                    hit.subtitle,
                    hit.thumbnailUrl ?: artwork,
                    hit.type,
                )
            }
        }
    }

    val recognizedSongPrefetch = remember { mutableMapOf<String, kotlinx.coroutines.Deferred<Song?>>() }
    fun recognizedSongKey(title: String, artists: String) =
        "${title.trim().lowercase(Locale.ROOT)}|${artists.trim().lowercase(Locale.ROOT)}"

    suspend fun searchRecognizedSong(title: String, artists: String): Song? =
        runCatching {
            YtMusicRepository.search("$title $artists", SearchFilter.SONGS).getOrNull()
                ?.firstNotNullOfOrNull { result ->
                    when (result) {
                        is SearchResult.Track -> result.song
                        is SearchResult.TopTrack -> result.song
                        is SearchResult.Browse -> null
                    }
                }
        }.getOrNull()

    fun prepareRecognizedSong(title: String, artists: String) {
        val key = recognizedSongKey(title, artists)
        if (recognizedSongPrefetch.containsKey(key)) return
        recognizedSongPrefetch.clear()
        recognizedSongPrefetch[key] = scope.async(Dispatchers.IO) {
            searchRecognizedSong(title, artists)
        }
    }

    fun playRecognizedSong(title: String, artists: String) {
        scope.launch {
            val key = recognizedSongKey(title, artists)
            val song = recognizedSongPrefetch.remove(key)?.await()
                ?: searchRecognizedSong(title, artists)
            if (song == null) {
                Toast.makeText(context, couldntFindTemplate.replace("%1\$s", title), Toast.LENGTH_SHORT).show()
            } else {
                playFrom(listOf(song), 0, QueueSource(title, PlaybackSourceType.SEARCH))
            }
        }
    }

    fun openRecognizedArtist(artists: String) {
        val artistName = artists.split(
            Regex("\\s*(?:,|&|\\bfeat\\.?\\b|\\bx\\b)\\s*", RegexOption.IGNORE_CASE),
        ).firstOrNull().orEmpty().trim()
        if (artistName.isBlank()) return
        scope.launch {
            val browseId = YtMusicRepository.findArtistPageId(artistName).getOrNull()
            if (browseId == null) {
                Toast.makeText(
                    context,
                    couldntFindTemplate.replace("%1\$s", artistName),
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                viewModel.openDetail(browseId, artistName, artistLabel, null, BrowseType.ARTIST)
            }
        }
    }

    val queueSongs: (List<Song>, Boolean) -> Unit = { songs, next ->
        if (songs.isNotEmpty()) {
            scope.launch {
                if (refusedByHost()) return@launch
                val c = controller
                if (c == null || c.mediaItemCount == 0) {
                    play(songs, 0)
                } else {
                    val toAdd = if (ListenTogether.state.value.inParty) {
                        val upcoming = (c.mediaItemCount - (c.currentMediaItemIndex + 1)).coerceAtLeast(0)
                        val slotsLeft = (25 - upcoming).coerceAtLeast(0)
                        if (slotsLeft <= 0) {
                            showQueueNotice(partyQueueFullTemplate.replace("%1\$d", "25"))
                            return@launch
                        }
                        songs.take(slotsLeft)
                    } else {
                        songs
                    }
                    val timeline = player.queue.takeIf { q -> q.size == c.mediaItemCount }
                        ?: (0 until c.mediaItemCount).map { idx -> c.getMediaItemAt(idx).toSong() }
                    val at = QueueCoordinator.findUserQueueInsertionIndex(
                        timeline = timeline,
                        currentIndex = c.currentMediaItemIndex,
                        isNext = next,
                    )
                    val current = c.currentMediaItem?.toSong()
                    c.addMediaItems(
                        at,
                        toAdd.map {
                            it.copy(
                                radioName = current?.radioName,
                                playbackSource = current?.playbackSource ?: queueLabel,
                                playbackSourceType = current?.playbackSourceType
                                    ?: PlaybackSourceType.QUEUE,
                                playbackSourceId = current?.playbackSourceId,
                            ).asQueueEntry(QueueTier.USER_QUEUE).toMediaItem()
                        },
                    )
                    val message = resources.getQuantityString(
                        if (next) R.plurals.songs_will_play_next else R.plurals.songs_added_to_queue,
                        toAdd.size,
                        toAdd.size,
                    )
                    showQueueNotice(message)
                }
            }
        }
    }
    val addSongsToQueue: (List<Song>) -> Unit = { songs -> queueSongs(songs, false) }
    val playSongsNext: (List<Song>) -> Unit = { songs -> queueSongs(songs, true) }

    var songLinkMatch by remember { mutableStateOf<SongLinkMatch?>(null) }
    val linkRequest by MusicLink.pending.collectAsStateWithLifecycle()
    LaunchedEffect(linkRequest, controller) {
        val request = linkRequest ?: return@LaunchedEffect
        val session = controller ?: return@LaunchedEffect
        when (request) {
            is LinkRequest.Track -> {
                val song = YtMusicRepository.trackLinks(request.videoId).getOrNull()
                if (song == null) {
                    Toast.makeText(
                        context,
                        couldntOpenLinkMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    playRadio(
                        song,
                        QueueSource(sharedLinkLabel, PlaybackSourceType.SHARED_LINK, song.videoId),
                    )
                }
            }
            is LinkRequest.Page -> {
                dismissPlayer()
                viewModel.openDetail(request.browseId, title = "")
            }
            is LinkRequest.Search -> {
                val songs = if (!request.play) null else {
                    YtMusicRepository.search(request.query, SearchFilter.SONGS).getOrNull()
                        ?.filterIsInstance<SearchResult.Track>()
                }
                val top = songs?.firstOrNull()?.song
                if (top != null) {
                    playRadio(top, QueueSource(searchLabel, PlaybackSourceType.SEARCH))
                } else {
                    dismissPlayer()
                    navigator.clear()
                    selectedTab = TAB_SEARCH
                    viewModel.searchFor(request.query)
                }
            }
            LinkRequest.Resume -> if (session.mediaItemCount > 0) session.play()
            is LinkRequest.LocalFile -> {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        request.uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                val song = LocalMediaRepository.songFromUri(context, request.uri)
                playFrom(
                    listOf(song),
                    0,
                    QueueSource(openedFileLabel, PlaybackSourceType.SHARED_LINK, song.localUri),
                )
                showNowPlaying = true
            }
            is LinkRequest.CrossPlatform -> {
                songLinkMatch = null
                val resolved = withContext(Dispatchers.IO) {
                    SongLinkResolver.resolve(request.url)
                }
                resolved.onSuccess { match ->
                    com.music.audify.playback.SharedWithMeStore.add(
                        context, match.title, match.artist, request.url,
                    )
                    songLinkMatch = match
                }
                    .onFailure { error ->
                        Toast.makeText(
                            context,
                            error.message ?: "Couldn't find this track on other services.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
            }
        }
        MusicLink.handled()
    }
    songLinkMatch?.let { match ->
        com.music.audify.ui.components.SongLinkResultsSheet(
            match = match,
            onDismiss = { songLinkMatch = null },
        )
    }

    val onBrowseLongPress: (ShelfItem) -> Unit = { item ->
        val id = item.browseId
        val type = id?.let { viewModel.browseTypeOf(it) }
        if (id?.startsWith(SMART_PLAYLIST_BROWSE_PREFIX) == true) {
            val definitionId = id.removePrefix(SMART_PLAYLIST_BROWSE_PREFIX)
            openBrowseMenu(
                BrowseTarget(
                    browseId = id,
                    title = item.title,
                    subtitle = item.subtitle,
                    thumbnailUrl = item.thumbnailUrl,
                    type = BrowseType.PLAYLIST,
                    songs = com.music.audify.data.spotify.LocalPlaylistStore
                        .getPlaylist("smart_$definitionId")?.songs.orEmpty(),
                ),
            )
        } else if (id != null && type != BrowseType.ARTIST && type != BrowseType.OTHER) {
            openBrowseMenu(
                BrowseTarget(
                    browseId = id,
                    title = item.title,
                    subtitle = item.subtitle,
                    thumbnailUrl = item.thumbnailUrl,
                    type = type ?: BrowseType.OTHER,
                    downloadId = downloadIdFor(id),
                ),
            )
        }
    }

    val shelfSong: (ShelfItem) -> Song? = { item ->
        item.videoId?.let { videoId ->
            Song(
                videoId = videoId,
                title = item.title,
                artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                thumbnailUrl = item.thumbnailUrl,
                isVideo = item.isVideo,
                localUri = item.localUri,
                localPath = item.localPath,
            )
        }
    }

    val onShelfLongPress: (ShelfItem) -> Unit = { item ->
        val song = shelfSong(item)
        if (song != null) openSongMenu(song) else onBrowseLongPress(item)
    }

    val withBrowseSongs: (BrowseTarget, (List<Song>) -> Unit) -> Unit = { target, action ->
        val stamp: (List<Song>) -> Unit = { songs ->
            action(
                songs.map { song ->
                    song.copy(
                        albumName = if (target.type == BrowseType.ALBUM) {
                            song.albumName ?: target.title
                        } else {
                            song.albumName
                        },
                        playbackSource = target.title,
                        playbackSourceType = PlaybackSourceType.BROWSE,
                        playbackSourceId = target.browseId,
                    )
                },
            )
        }
        when {
            target.songs.isNotEmpty() -> stamp(target.songs)
            target.browseId == null ->
                Toast.makeText(context, noTracksHereMessage, Toast.LENGTH_SHORT).show()
            else -> viewModel.collectSongs(target.browseId, target.thumbnailUrl) { result ->
                result.fold(
                    onSuccess = stamp,
                    onFailure = {
                        val message = it.message ?: couldntLoadTracksMessage
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    var downloadPending by remember { mutableStateOf<List<Song>>(emptyList()) }
    var downloadPendingFrom by remember { mutableStateOf<DownloadTarget?>(null) }
    val notifyPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    val storagePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val songs = downloadPending
        val from = downloadPendingFrom
        downloadPending = emptyList()
        downloadPendingFrom = null
        when {
            songs.isEmpty() -> Unit
            granted -> {
                songs.forEach { Downloads.enqueue(context, it, from?.title) }
                if (from != null) Downloads.markRequested(from.id, songs.map { it.videoId })
            }
            else -> Toast
                .makeText(context, storageRequiredSaveMessage, Toast.LENGTH_SHORT)
                .show()
        }
    }
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.reloadLocalDetail("local:all")
            viewModel.reloadLocalDetail("local:downloads")
            viewModel.loadLibrarySongs()
        } else {
            Toast.makeText(context, storageRequiredReadMessage, Toast.LENGTH_SHORT).show()
        }
    }
    val mediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val onSearchSourceChange: (SearchSource) -> Unit = { source ->
        if (source == SearchSource.LIBRARY && !LocalMediaRepository.canReadLocalMusic(context)) {
            mediaPermissionLauncher.launch(mediaPermission)
        }
        viewModel.setSearchSource(source)
    }
    val onLibraryItemClick: (ShelfItem) -> Unit = { item ->
        item.browseId?.let { id ->
            if (id == "local:samples") {
                showSampleDiscovery = true
                return@let
            }
            if (id.startsWith(SMART_PLAYLIST_BROWSE_PREFIX)) {
                val definitionId = id.removePrefix(SMART_PLAYLIST_BROWSE_PREFIX)
                val playlist = localPlaylists.firstOrNull { it.id == "smart_$definitionId" }
                viewModel.openDetail(
                    browseId = playlist?.browseId ?: "local:playlist:smart_$definitionId",
                    title = playlist?.title ?: item.title,
                    subtitle = playlist?.let { "${it.songs.size} songs" } ?: item.subtitle,
                    thumbnailUrl = playlist?.coverUrl ?: item.thumbnailUrl,
                    type = BrowseType.PLAYLIST,
                )
                return@let
            }
            if (id == SPOTIFY_BROWSE_ID) {
                navigator.push(AppRoute.Spotify)
                return@let
            }
            if ((id == "local:all" || id == "local:downloads") && !LocalMediaRepository.canReadLocalMusic(context)) {
                mediaPermissionLauncher.launch(mediaPermission)
            }
            viewModel.openDetail(
                browseId = id,
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
            )
        }
    }
    val startDownload: (List<Song>, DownloadTarget?) -> Unit = { requested, from ->
        val saved = Downloads.saved.value
        val songs = requested
            .filter { it.videoId !in saved }
            .map { song ->
                val cover = from?.thumbnailUrl
                if (song.thumbnailUrl.isNullOrBlank() && !cover.isNullOrBlank()) {
                    song.copy(thumbnailUrl = cover)
                } else {
                    song
                }
            }
        val blocked = songs.isNotEmpty() && !AppSettings.downloadsAllowedNow &&
            songs.none { Downloads.servableFromCache(it.videoId) }
        if (songs.isNotEmpty() && !blocked) {
            val needsStorage = AppSettings.exportDownloads.value && DownloadStore.needsLegacyPermission() &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) != PackageManager.PERMISSION_GRANTED

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }

            if (needsStorage) {
                downloadPending = songs
                downloadPendingFrom = from
                storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                songs.forEach { Downloads.enqueue(context, it, from?.title) }
                if (from != null) Downloads.markRequested(from.id, songs.map { it.videoId })
            }
            if (!songs.all { Downloads.servableFromCache(it.videoId) }) {
                SourceRegistry.addonsLeftOutOfDownloads()
                    .firstOrNull { (config, why) -> explainedDownloadExclusions.add("${config.id}:$why") }
                    ?.let { (config, why) ->
                        addonLeftOutOfDownload = config.displayName to why
                        songActions = null
                    }
            }
        }
        if (from != null && !blocked) {
            Downloads.rememberCollection(from, requested)
            if (!from.thumbnailUrl.isNullOrBlank()) {
                scope.launch(Dispatchers.IO) {
                    MediaTagger.cacheArtwork(context.applicationContext, from.thumbnailUrl)
                        ?.let { Downloads.rememberCollectionArtwork(from.id, it) }
                }
            }
        }
        when {
            blocked -> Toast.makeText(
                context,
                wifiOnlyDownloadRefusalMessage,
                Toast.LENGTH_LONG,
            ).show()
            requested.size > 1 -> {
                val message = if (songs.isEmpty()) {
                    alreadyDownloadedMessage
                } else {
                    resources.getQuantityString(
                        R.plurals.downloading_song_count,
                        songs.size,
                        songs.size,
                    )
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val downloadFromCache: (List<Song>) -> Unit = { songs ->
        val cleaned = songs.map { it.copy(downloadFormat = null, localDateAddedSeconds = null) }
        Downloads.preferCachedCopy(cleaned.map { it.videoId })
        startDownload(cleaned, null)
    }
    val removedFromCacheMessage = stringResource(R.string.removed_from_cache)
    val removeFromCache: (List<Song>) -> Unit = { songs ->
        scope.launch {
            val removed = songs.sumOf { AudioCache.remove(it.videoId) }
            if (removed > 0) showQueueNotice(removedFromCacheMessage)
        }
    }
    val downloadSong: (Song) -> Unit = { song ->
        val withDuration = if (song.durationMillis() <= 0L &&
            player.song?.videoId == song.videoId && player.durationMs > 0L
        ) {
            song.copy(durationText = formatDurationText(player.durationMs))
        } else {
            song
        }
        startDownload(listOf(withDuration), null)
    }

    val floatingBarsHeight = remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val bottomChromeSpace = with(density) { floatingBarsHeight.intValue.toDp() } +
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
    val listPadding = PaddingValues(
        top = topBarContentPadding(),
        bottom = bottomChromeSpace,
    )

    val appleArtVersion by AppleArtistArtRepository.updates.collectAsStateWithLifecycle()
    val detailApple = remember(topDetail?.browseId, topDetail?.type, appleArtVersion) {
        topDetail?.takeIf { it.type == BrowseType.ARTIST }
            ?.let { AppleArtistArtRepository.cached(it.browseId) }
    }
    val detailPalette = rememberArtworkPalette(
        imageUrl = detailApple?.heroUrl ?: topDetail?.thumbnailUrl
            ?: topDetail?.takeIf {
                it.browseId == "local:downloads" || it.browseId == "local:all" || it.browseId == "local:cache"
            }?.let { folderPage ->
                (folderPage.songs as? UiState.Success)?.data?.firstOrNull { it.thumbnailUrl != null }?.thumbnailUrl
            },
        keyColors = detailApple?.keyColors() ?: topDetail?.mix?.let { mixKeyColors(it) },
    )

    val replayOpen = route == AppRoute.Replay || replayStory != null || showReplayShare ||
        (selectedTab == TAB_LIBRARY && detail == null && route == null)
    val (replay, setReplayPeriod) = rememberReplayState(replayOpen)
    val replayCards = remember(replay.summary) {
        replay.summary?.takeUnless { it.isEmpty }?.cards(context).orEmpty()
    }
    val timeAwareShelfEnabled by AppSettings.showTimeAwareShelf.collectAsStateWithLifecycle()
    val timeAwareShelfTitles = mapOf(
        ListeningHourBlock.MORNING to stringResource(R.string.time_aware_morning_picks),
        ListeningHourBlock.AFTERNOON to stringResource(R.string.time_aware_afternoon_picks),
        ListeningHourBlock.EVENING to stringResource(R.string.time_aware_evening_picks),
        ListeningHourBlock.LATE_NIGHT to stringResource(R.string.time_aware_late_night_picks),
    )
    val timeAwareShelfSubtitle = stringResource(R.string.time_aware_shelf_subtitle)
    val timeAwareShelf by produceState<HomeShelf?>(
        initialValue = null,
        selectedTab,
        route,
        detail,
        timeAwareShelfEnabled,
        homeState,
    ) {
        value = null
        if (!timeAwareShelfEnabled || selectedTab != TAB_HOME || route != null || detail != null) return@produceState
        val availableShelves = (homeState as? UiState.Success)?.data.orEmpty()
        if (availableShelves.isEmpty()) return@produceState
        while (true) {
            val now = java.time.LocalTime.now()
            val block = selectTimeAwareHourBlock(now, ListeningStats.summary(ReplayPeriod.ALL_TIME).hourOfDay.map(Long::toInt))
            val quickPickIds = availableShelves
                .firstOrNull { isQuickPicksShelfTitle(it.title) }
                ?.items.orEmpty().mapNotNull { it.videoId }.toSet()
            val sourceShelf = block?.let {
                selectTimeAwareDiscoveryShelf(availableShelves, it, quickPickIds)
            }
            val picks = sourceShelf?.items.orEmpty()
                .filter { it.videoId != null || it.browseId != null }
                .distinctBy { it.videoId ?: it.browseId ?: it.title }
                .take(3)
            value = block?.takeIf { picks.isNotEmpty() }?.let { selectedBlock ->
                HomeShelf(
                    title = timeAwareShelfTitles.getValue(selectedBlock),
                    items = picks,
                    subtitle = timeAwareShelfSubtitle,
                )
            }
            val millisToNextHour = ((60 - now.minute) * 60_000L - now.second * 1_000L - now.nano / 1_000_000L)
                .coerceAtLeast(1_000L)
            delay(millisToNextHour)
        }
    }

    val playerShowing = showNowPlaying
    var links by remember { mutableStateOf<Song?>(null) }
    LaunchedEffect(player.song?.videoId, playerShowing) {
        links = null
        linksLoading = false
        if (!playerShowing) return@LaunchedEffect
        val current = player.song ?: return@LaunchedEffect
        if (current.albumId != null && current.artistId != null) return@LaunchedEffect
        linksLoading = true
        links = YtMusicRepository.trackLinks(current.videoId).getOrNull()
        linksLoading = false
    }
    val playerSong = player.song?.let { current ->
        val extra = links?.takeIf { it.videoId == current.videoId } ?: return@let current
        current.copy(
            artistId = current.artistId ?: extra.artistId,
            albumId = current.albumId ?: extra.albumId,
            albumName = current.albumName ?: extra.albumName,
        )
    }
    LaunchedEffect(playerSong) {
        if (playerSong != null && songActions?.videoId == playerSong.videoId) {
            songActions = playerSong
        }
    }

    val nowPlaying: @Composable (Song) -> Unit = { song ->
        val effectiveSong = optimisticVersionSong?.takeIf {
            it.videoId == convertedAudioId || it.videoId == convertedVideoId || it.videoId == keepVideoId ||
            it.videoId == YtMusicRepository.cachedAudioVersion(song.videoId)?.videoId ||
            it.videoId == YtMusicRepository.cachedAudioVersion(song.videoId)?.videoId
        } ?: song
        val displayedSong = activeRadioSeed
            ?.takeIf { (videoId, _) -> effectiveSong.radioName == null && videoId == effectiveSong.videoId }
            ?.let { (videoId, name) ->
                effectiveSong.copy(
                    radioName = name,
                    playbackSource = name,
                    playbackSourceType = PlaybackSourceType.SHARED_LINK,
                    playbackSourceId = videoId,
                )
            }
            ?: effectiveSong
        val playedBy = partyState
            .takeIf {
                it.inParty && it.playback.track?.videoId == displayedSong.videoId
            }
            ?.playback
            ?.let { playback ->
                playback.startedByName?.takeIf(String::isNotBlank)
                    ?: partyState.members.firstOrNull {
                        it.memberId == playback.startedBy
                    }?.displayName?.takeIf(String::isNotBlank)
            }
        NowPlayingScreen(
            song = displayedSong,
            playedBy = playedBy,
            accountName = account?.name,
            windowWidth = windowWidth,
            windowHeight = windowHeight,
            menuOpen = { songActions != null && menuFromPlayer && songMenuOrigin == null },
            onLiveCanvasChanged = { playerLiveCanvas = it },
            ambientXpLabel = if (player.isPlaying && !AppSettings.incognitoMode.value) {
                if (java.time.LocalTime.now().hour in 0..4) "2× XP · Midnight Hour" else "XP earned while listening"
            } else {
                null
            },
            singOverlay = {
                if (showSingSheet) SingControlSheet(displayedSong) { showSingSheet = false }
            },
            isPlaying = player.isPlaying,
            isLoading = playPauseBusy,
            position = player.position,
            durationMs = player.durationMs,
            audioVersionSwitching = switchingAudioVersion,
            qualityUpgraded = player.isQualityUpgraded,
            onPlayPause = {
                togglePlayPause()
            },
            onNext = { controller?.seekToNextMediaItem() },
            onPrevious = { controller?.seekToPrevious() },
            onBlockedControl = showHostOnlyNotice,
            onSeekFraction = { fraction ->
                controller?.let { player ->
                    val duration = player.duration
                    if (duration > 0) {
                        player.seekTo(
                            (fraction * duration).toLong()
                                .coerceIn(0L, (duration - SEEK_END_GUARD_MS).coerceAtLeast(0L)),
                        )
                    }
                }
            },
            onSeek = { target ->
                controller?.let { player ->
                    val duration = player.duration
                    player.seekTo(
                        if (duration > 0) {
                            target.coerceIn(0L, (duration - SEEK_END_GUARD_MS).coerceAtLeast(0L))
                        } else {
                            target.coerceAtLeast(0L)
                        },
                    )
                }
            },
            queue = player.queue,
            queueIndex = player.queueIndex,
            hasPrevious = player.hasPrevious,
            hasNext = player.hasNext,
            repeatMode = player.repeatMode,
            shuffleEnabled = shuffleEnabled,
            autoplayEnabled = autoplayEnabled,
            signedIn = signedIn,
            likeStatus = likeStatusOf(song),
            onToggleLike = { toggleLikeOf(song) },
            onToggleShuffle = { controller?.toggleShuffle() },
            onCycleRepeat = {
                controller?.let {
                    val next = when (it.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    AppSettings.setRepeatMode(next)
                    it.repeatMode = next
                }
            },
            onToggleAutoplay = {
                controller?.toggleAutoplay()
            },
            onJumpTo = { index ->
                controller?.let { c ->
                    c.seekTo(index, 0L)
                    c.play()
                }
            },
            onRemoveFromQueue = { index, _ -> controller?.removeMediaItem(index) },
            onMoveInQueue = { from, to -> controller?.moveMediaItem(from, to) },
            onQueueDragActiveChange = { active -> controller?.setQueueDragActive(active) },
            onOpenMenu = {
                menuFromPlayer = true
                songMenuOrigin = null
                songMenuAnchor = MenuAnchor.consume()
                songActions = song
                if (!AppSettings.reduceDynamicBlur.value && !playerLiveCanvas) playerBackdrop.capture()
            },
            onOpenSongInfo = {
                songInfoBackdrop = if (playerLiveCanvas) livePlayerBackdrop else playerBackdrop
                songInfoTarget = displayedSong
                songActions = null
            },
            onOpenAlbum = { id ->
                dismissPlayer()
                viewModel.openDetail(
                    id,
                    song.albumName ?: song.title,
                    song.artist,
                    song.thumbnailUrl,
                    BrowseType.ALBUM,
                )
            },
            onOpenArtist = { id, name ->
                dismissPlayer()
                if (id != null) {
                    viewModel.openDetail(
                        id,
                        name,
                        artistLabel,
                        null,
                        BrowseType.ARTIST,
                    )
                } else {
                    scope.launch {
                        val found = YtMusicRepository.findArtistPageId(name).getOrNull()
                        if (found != null) {
                            viewModel.openDetail(
                                found,
                                name,
                                artistLabel,
                                null,
                                BrowseType.ARTIST,
                            )
                        } else {
                            Toast.makeText(
                                context,
                                couldntFindTemplate.replace("%1\$s", name),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            },
            onOpenPlaybackSource = openSource@{
                val sourceType = displayedSong.playbackSourceType ?: PlaybackSourceType.QUEUE
                val sourceTitle = displayedSong.playbackSource
                    ?: displayedSong.albumName
                    ?: queueLabel
                val sourceId = displayedSong.playbackSourceId

                dismissPlayer()
                navigator.clear()

                when (sourceType) {
                    PlaybackSourceType.BROWSE -> {
                        val id = sourceId ?: return@openSource
                        viewModel.closeMoodGenre()
                        viewModel.openDetail(id, sourceTitle)
                    }
                    PlaybackSourceType.HOME -> {
                        viewModel.closeMoodGenre()
                        selectedTab = TAB_HOME
                    }
                    PlaybackSourceType.SEARCH -> {
                        viewModel.closeMoodGenre()
                        selectedTab = TAB_SEARCH
                    }
                    PlaybackSourceType.HISTORY -> {
                        navigator.push(AppRoute.History)
                        viewModel.loadHistory()
                    }
                    PlaybackSourceType.REPLAY -> {
                        replayLandingPage = ReplayStoryPage.INTRO
                        navigator.push(AppRoute.Replay)
                    }
                    PlaybackSourceType.EXPLORE -> selectedTab = TAB_SEARCH
                    PlaybackSourceType.SHARED_LINK -> {
                        val id = sourceId ?: return@openSource
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                "https://music.youtube.com/watch?v=$id".toUri(),
                            ),
                        )
                    }
                    PlaybackSourceType.QUEUE -> Unit
                }
            },
            lyrics = lyrics,
            lyricsSourceName = lyricsSource?.name,
            lyricsProviderStates = lyricsProviderStates,
            onSelectLyricsProvider = viewModel::selectLyricsProvider,
            lyricsUnavailable = lyricsChecked && lyrics.isNullOrEmpty(),
            lyricsOffsetOpen = showLyricsOffset,
            onDismissLyricsOffset = { showLyricsOffset = false },
            onListenTogether = {
                dismissPlayer()
                navigator.pushAll(AppRoute.Settings, AppRoute.ListenTogether)
            },
            onClearQueue = {
                controller?.let { c ->
                    QueueCoordinator.clearUserQueue(c)
                }
            },
        )
    }

    val canGoBack = navigator.entries.isNotEmpty() || detailStack.isNotEmpty() ||
        selectedMoodGenre != null || selectedTab != TAB_HOME
    val goBack: () -> Unit = {
        if (route == AppRoute.Recognize && recognitionResultVisible) {
            recognitionResultVisible = false
            recognitionBackToReadyToken++
        } else if (!navigator.pop() && !viewModel.closeMoodGenre()) selectedTab = TAB_HOME
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        BackHandler(enabled = canGoBack, onBack = goBack)
        val replayDrawable = replay.summary?.isEmpty == false
        BackHandler(enabled = replayDrawable && replayStory != null && !showReplayShare) { replayStory = null }
        BackHandler(enabled = replayDrawable && showReplayShare) { showReplayShare = false }
        BackHandler(enabled = showUpdateDialog) { showUpdateDialog = false }
        BackHandler(enabled = showListenBrainzLogin) { showListenBrainzLogin = false }
        BackHandler(enabled = showLastfmLogin) { showLastfmLogin = false }
        BackHandler(enabled = discordDialog != null) { discordDialog = null }
        BackHandler(enabled = editingSource != null) { editingSource = null }
        BackHandler(enabled = editingPartyServer) { editingPartyServer = false }
        BackHandler(enabled = editingSignatureApi) { editingSignatureApi = false }

        Row(
            Modifier
                .fillMaxSize()
                .skipDrawWhenPlayerCovers(activeDock)
                .snapshotBackdropSource(pageBackdrop),
        ) {
            val currentPageDestination = when {
                visibleEntry?.route == AppRoute.Settings -> AppDestination.PrimaryTab(settingsTabIndex)
                showListenTogetherTab && visibleEntry?.route == AppRoute.ListenTogether ->
                    AppDestination.PrimaryTab(togetherTabIndex)
                visibleEntry != null -> AppDestination.Route(visibleEntry)
                detail != null -> AppDestination.Release(detail.browseId)
                selectedTab in TAB_HOME..TAB_LIBRARY -> AppDestination.PrimaryTab(selectedTab)
                selectedTab == TAB_SEARCH && showSearchTab -> AppDestination.Tab(TAB_SEARCH)
                else -> AppDestination.Tab(selectedTab)
            }
            val pageTransitionState = remember {
                SeekableTransitionState(currentPageDestination)
            }
            val pageTransition = rememberTransition(pageTransitionState)
            var tabPageDragActive by remember { mutableStateOf(false) }
            var tabPageDragStartIndex by remember { mutableIntStateOf(selectedBarIndex) }
            var tabPageDragStartDestination by remember { mutableStateOf(currentPageDestination) }
            var lastDragPosition by remember { mutableFloatStateOf(selectedBarIndex.toFloat()) }
            var activeAnchorIndex by remember { mutableIntStateOf(selectedBarIndex) }
            val pageTransitionRunning by remember(pageTransition, tabPageDragActive) {
                derivedStateOf {
                    tabPageDragActive ||
                        pageTransition.isRunning ||
                        pageTransition.currentState != pageTransition.targetState
                }
            }
            val tabPageDragCommands = remember { Channel<TabPageDragCommand>(Channel.UNLIMITED) }

            fun destinationForBarIndex(index: Int): AppDestination = when {
                showSearchTab && index == searchBarIndex(true) -> AppDestination.Tab(TAB_SEARCH)
                else -> AppDestination.PrimaryTab(index)
            }

            suspend fun seekPageForTabPosition(
                position: Float,
                startDestination: AppDestination,
            ) {
                val maxPos = tabs.lastIndex.coerceAtLeast(0).toFloat()
                val bounded = (position.takeIf(Float::isFinite) ?: lastDragPosition).coerceIn(0f, maxPos)
                val step = resolveAdjacentTabDragStep(
                    position = bounded,
                    previousPosition = lastDragPosition,
                    lastIndex = tabs.lastIndex,
                )
                lastDragPosition = bounded

                if (step.fromIndex == step.toIndex) {
                    activeAnchorIndex = step.fromIndex
                    val exactDest = if (step.fromIndex == tabPageDragStartIndex) {
                        startDestination
                    } else {
                        destinationForBarIndex(step.fromIndex)
                    }
                    pageTransitionState.snapTo(exactDest)
                    return
                }

                if (activeAnchorIndex != step.fromIndex) {
                    activeAnchorIndex = step.fromIndex
                    val anchorDest = if (step.fromIndex == tabPageDragStartIndex) {
                        startDestination
                    } else {
                        destinationForBarIndex(step.fromIndex)
                    }
                    pageTransitionState.snapTo(anchorDest)
                }

                pageTransitionState.seekTo(
                    fraction = step.fraction,
                    targetState = destinationForBarIndex(step.toIndex),
                )
            }

            LaunchedEffect(tabPageDragCommands, tabs.lastIndex) {
                for (command in tabPageDragCommands) {
                    when (command) {
                        is TabPageDragCommand.Seek -> {
                            seekPageForTabPosition(
                                position = command.position,
                                startDestination = command.startDestination,
                            )
                        }
                        is TabPageDragCommand.Settle -> {
                            seekPageForTabPosition(
                                position = command.position,
                                startDestination = tabPageDragStartDestination,
                            )
                            val swipeSpeed = kotlin.math.abs(
                                command.velocityTabsPerSecond.takeIf { it.isFinite() } ?: 0f,
                            )
                            pageTransitionState.animateTo(
                                destinationForBarIndex(command.targetIndex),
                                animationSpec = spring(
                                    dampingRatio = 0.86f,
                                    stiffness = (520f + swipeSpeed * 80f).coerceIn(520f, 900f),
                                ),
                            )
                            activeAnchorIndex = command.targetIndex
                            lastDragPosition = command.targetIndex.toFloat()
                            tabPageDragActive = false
                        }
                        is TabPageDragCommand.Cancel -> {
                            pageTransitionState.animateTo(command.destination)
                            activeAnchorIndex = tabPageDragStartIndex
                            lastDragPosition = tabPageDragStartIndex.toFloat()
                            tabPageDragActive = false
                        }
                    }
                }
            }

            val dragStartTabIndex = when {
                detail != null -> null
                visibleEntry == null -> selectedBarIndex
                AppRoute.Settings in navigator -> settingsTabIndex
                showListenTogetherTab && AppRoute.ListenTogether in navigator -> togetherTabIndex
                else -> null
            }

            LaunchedEffect(currentPageDestination, tabPageDragActive) {
                if (!tabPageDragActive) {
                    activeAnchorIndex = selectedBarIndex
                    lastDragPosition = selectedBarIndex.toFloat()
                    if (pageTransitionState.targetState != currentPageDestination) {
                        pageTransitionState.animateTo(currentPageDestination)
                    }
                }
            }

            // Keep the callbacks handed to the persistent navigation chrome
            // referentially stable. Their changing inputs are read only when a
            // gesture actually fires, not on every page recomposition.
            val latestDragStartIndex by rememberUpdatedState(dragStartTabIndex)
            val latestPageDestination by rememberUpdatedState(currentPageDestination)
            val latestDragActive by rememberUpdatedState(tabPageDragActive)
            val latestDragAnchor by rememberUpdatedState(tabPageDragStartIndex)
            val latestDragStartDestination by rememberUpdatedState(tabPageDragStartDestination)
            val latestSelectedBarIndex by rememberUpdatedState(selectedBarIndex)
            val latestTabLastIndex by rememberUpdatedState(tabs.lastIndex)
            val onTabDragStart: () -> Unit = remember(tabs) {
                {
                    val startIndex = latestDragStartIndex
                    if (startIndex != null && startIndex in tabs.indices) {
                        tabPageDragStartIndex = startIndex
                        tabPageDragStartDestination = latestPageDestination
                        activeAnchorIndex = startIndex
                        lastDragPosition = startIndex.toFloat()
                        tabPageDragActive = true
                    }
                }
            }
            val onTabDragProgress: (Float) -> Unit = remember {
                { position ->
                    if (latestDragActive && latestDragAnchor in 0..latestTabLastIndex) {
                        tabPageDragCommands.trySend(
                            TabPageDragCommand.Seek(
                                position = position,
                                startDestination = latestDragStartDestination,
                            ),
                        )
                    }
                }
            }
            val onTabDragEnd: (Float, Float) -> Int = remember {
                { position, velocityTabsPerSecond ->
                    val targetIndex = resolveTabDragTarget(
                        position = position,
                        velocityTabsPerSecond = velocityTabsPerSecond,
                        lastIndex = latestTabLastIndex,
                    )
                    if (latestDragActive && latestDragAnchor in 0..latestTabLastIndex) {
                        tabPageDragCommands.trySend(
                            TabPageDragCommand.Settle(
                                position = position,
                                targetIndex = targetIndex,
                                velocityTabsPerSecond = velocityTabsPerSecond,
                            ),
                        )
                        targetIndex
                    } else {
                        latestSelectedBarIndex
                    }
                }
            }
            val onTabDragCancel: () -> Unit = remember {
                {
                    if (latestDragActive) {
                        tabPageDragCommands.trySend(TabPageDragCommand.Cancel(latestPageDestination))
                    }
                }
            }

            CoverFlightHost(Modifier.weight(1f).fillMaxHeight(), overlay = false) {
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                        .then(
                            if (glassActive && glassSamplesBackdrop && !pageTransitionRunning) {
                                Modifier.layerBackdrop(appBackdrop)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    val responsivePageMaxWidth = if (maxWidth >= 700.dp) {
                        minOf(maxWidth * 0.9f, 1200.dp)
                    } else {
                        maxWidth
                    }
                    val pageTransitionContent: @Composable () -> Unit = {
                        pageTransition.AnimatedContent(
                            contentKey = { it.key },
                            transitionSpec = {
                                val initial = initialState
                                val target = targetState
                                val initialTabIndex = (initial as? AppDestination.PrimaryTab)?.index
                                    ?: tabPageDragStartIndex.takeIf {
                                        tabPageDragActive && initial == tabPageDragStartDestination
                                    }
                                val targetTabIndex = (target as? AppDestination.PrimaryTab)?.index
                                    ?: tabPageDragStartIndex.takeIf {
                                        tabPageDragActive && target == tabPageDragStartDestination
                                    }
                                val tabSwap = initialTabIndex != null && targetTabIndex != null
                                val libraryTab = AppDestination.PrimaryTab(TAB_LIBRARY)
                                fun AppDestination.isSettingsDestination(): Boolean = when (this) {
                                    is AppDestination.PrimaryTab -> index == settingsTabIndex
                                    is AppDestination.Route -> entry.route == AppRoute.Settings ||
                                        entry.route is AppRoute.SettingsSection ||
                                        entry.route is AppRoute.SettingsChoice ||
                                        entry.route == AppRoute.HiddenPlaylists ||
                                        entry.route == AppRoute.SharedWithMe
                                    else -> false
                                }
                                val settingsPageSwap = initial.isSettingsDestination() && target.isSettingsDestination()
                                fun AppDestination.isSearchDestination(): Boolean = when (this) {
                                    is AppDestination.PrimaryTab -> index == TAB_SEARCH
                                    is AppDestination.Tab -> index == TAB_SEARCH
                                    else -> false
                                }
                                val searchTabSwap = initial.isSearchDestination() || target.isSearchDestination()
                                    val searchToRecognize = initial.isSearchDestination() &&
                                        (target as? AppDestination.Route)?.entry?.route == AppRoute.Recognize
                                fun AppDestination.isShowAll() =
                                    (this as? AppDestination.Route)?.entry?.route is AppRoute.LibraryShowAll
                                val libraryShowAllSwap = (initial.isShowAll() && target == libraryTab) ||
                                    (target.isShowAll() && initial == libraryTab)
                                if (reducePlayerMotion) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    val forward = when {
                                        tabSwap -> targetTabIndex >= initialTabIndex
                                        libraryShowAllSwap -> target.isShowAll()
                                        initial is AppDestination.Route && target is AppDestination.Route ->
                                            target.entry.id >= initial.entry.id
                                        target is AppDestination.Route || target is AppDestination.Release -> true
                                        initial is AppDestination.Route || initial is AppDestination.Release -> false
                                        else -> true
                                    }
                                    val direction = if (forward) 1 else -1
                                    if (searchTabSwap) {
                                        if (searchToRecognize) {
                                            (fadeIn(tween(MotionTokens.SEARCH_RECOGNITION_FADE_IN_MS, easing = MotionTokens.STANDARD_EASING)) +
                                                scaleIn(
                                                    animationSpec = tween(MotionTokens.EXPRESSIVE_MS, easing = MotionTokens.STANDARD_EASING),
                                                    initialScale = 0.94f,
                                                )) togetherWith
                                                (fadeOut(tween(MotionTokens.SHORT_FADE_MS, easing = MotionTokens.STANDARD_EASING)) +
                                                    scaleOut(
                                                        animationSpec = tween(MotionTokens.SEARCH_RECOGNITION_EXIT_MS, easing = MotionTokens.STANDARD_EASING),
                                                        targetScale = 1.025f,
                                                    ))
                                        } else {
                                            // Search builds a heavier result/input tree than the other tabs.
                                            // Avoid translating two full-width pages at once on entry/exit.
                                            fadeIn(tween(MotionTokens.SEARCH_TAB_ENTER_MS, easing = MotionTokens.STANDARD_EASING)) togetherWith
                                                fadeOut(tween(MotionTokens.SEARCH_TAB_EXIT_MS, easing = MotionTokens.STANDARD_EASING))
                                        }
                                    } else {
                                        (fadeIn(tween(
                                            MotionTokens.NAVIGATION_FADE_MS,
                                            easing = MotionTokens.STANDARD_EASING,
                                        )) + slideInHorizontally(
                                            animationSpec = tween(
                                                MotionTokens.NAVIGATION_TRANSITION_MS,
                                                easing = MotionTokens.STANDARD_EASING,
                                            ),
                                        ) { direction * when {
                                            tabSwap -> it
                                            settingsPageSwap -> it / 4
                                            else -> it / 28
                                        } }) togetherWith
                                            (fadeOut(tween(
                                                MotionTokens.NAVIGATION_FADE_MS,
                                                easing = MotionTokens.STANDARD_EASING,
                                            )) + slideOutHorizontally(
                                                animationSpec = tween(
                                                    MotionTokens.NAVIGATION_TRANSITION_MS,
                                                    easing = MotionTokens.STANDARD_EASING,
                                                ),
                                        ) { -direction * when {
                                            tabSwap -> it
                                            settingsPageSwap -> it / 4
                                            else -> it / 28
                                        } })
                                    }
                                }
                            },
                            modifier = Modifier
                                .widthIn(max = responsivePageMaxWidth)
                                .fillMaxSize()
                                .align(Alignment.TopCenter)
                                .nestedScroll(pageScrollConnection)
                                .then(
                                    if (glassActive && !glassPreviewPage) {
                                        Modifier.nestedScroll(navBarScroll)
                                    } else {
                                        Modifier
                                    },
                                )
                                .recedeBehindPlayer(activeDock),
                        ) { destination ->
                            val key = destination.key
                            LaunchedEffect(key) {
                                pageScrollHolder.key = key
                                pageScroll.floatValue = pageScrollByKey[key] ?: 0f
                            }
                            val pageRoute = (destination as? AppDestination.Route)?.entry?.route
                                ?: when ((destination as? AppDestination.PrimaryTab)?.index) {
                                    settingsTabIndex -> AppRoute.Settings
                                    togetherTabIndex -> AppRoute.ListenTogether
                                    else -> null
                                }
                            val live = (destination as? AppDestination.Release)?.let { release ->
                                detailStack.lastOrNull()?.takeIf { it.browseId == release.browseId }
                            }
                            val held = remember(key) { mutableStateOf(live) }
                            if (live != null) held.value = live
                            val page = held.value
                            val pageDetailListState = remember(key) {
                                detailListStates.getOrPut(key) { LazyListState() }
                            }
                            val pageContent: @Composable () -> Unit = {
                                if (pageRoute == AppRoute.History) {
                                    HistoryScreen(
                                        state = historyState,
                                        listState = historyListState,
                                        currentSong = player.song,
                                        isPlaying = player.isPlaying,
                                        onSongClick = { songs, index ->
                                            playFrom(songs, index, QueueSource(historyLabel, PlaybackSourceType.HISTORY))
                                        },
                                        onSongLongPress = { song ->
                                            menuFromHistory = true
                                            openSongMenu(song)
                                        },
                                        onSongSwipe = onSongSwipe,
                                        onRetry = viewModel::loadHistory,
                                        contentPadding = listPadding,
                                    )
                                } else if (pageRoute == AppRoute.Recognize) {
                                    RecognizeScreen(
                                        contentPadding = listPadding,
                                        onRecognitionStarted = { if (player.isPlaying) controller?.pause() },
                                        onPlaySong = ::playRecognizedSong,
                                        onPrepareSong = ::prepareRecognizedSong,
                                        onOpenArtist = ::openRecognizedArtist,
                                        backToReadyToken = recognitionBackToReadyToken,
                                        onResultVisibilityChanged = { recognitionResultVisible = it },
                                    )
                                } else if (pageRoute == AppRoute.RecognitionHistory) {
                                    RecognitionHistoryScreen(
                                        contentPadding = PaddingValues(
                                            top = (topBarContentPadding() - 12.dp).coerceAtLeast(0.dp),
                                            bottom = bottomChromeSpace,
                                        ),
                                        onPlaySong = ::playRecognizedSong,
                                        onOpenArtist = ::openRecognizedArtist,
                                    )
                                } else if (pageRoute is AppRoute.LibraryShowAll) {
                                    pageRoute.shelf.let { shelf ->
                                        LibraryGridPage(
                                            shelf = shelf,
                                            gridState = libraryShowAllGridState,
                                            onItemClick = onLibraryItemClick,
                                            onItemLongPress = onBrowseLongPress,
                                            onNewPlaylist = if (shelf.title == YtMusicRepository.PLAYLISTS_SHELF) {
                                                { creatingPlaylist = true }
                                            } else {
                                                null
                                            },
                                            contentPadding = listPadding,
                                        )
                                    }
                                } else if (pageRoute == AppRoute.SmartPlaylists) {
                                    SmartPlaylistsScreen(
                                        contentPadding = listPadding,
                                        initialShowEditor = true,
                                        onDismissScreen = { navigator.pop() },
                                    )
                                } else if (pageRoute == AppRoute.Moods) {
                                    MoodGridPage(
                                        gridState = moodsGridState,
                                        onClick = playMood,
                                        contentPadding = listPadding,
                                    )
                                } else if (pageRoute == AppRoute.Replay) {
                                    ReplayScreen(
                                        state = replay,
                                        holder = account?.name.orEmpty(),
                                        onPeriodChange = setReplayPeriod,
                                        onOpenStory = { replayStory = it },
                                        onPlaySong = { song ->
                                            playRadio(song, QueueSource(replayLabel, PlaybackSourceType.REPLAY))
                                        },
                                        onOpenArtist = { id, name ->
                                            openByName(id, name, null, BrowseType.ARTIST)
                                        },
                                        onOpenAlbum = { id, title, artist, art ->
                                            openByName(id, title, artist, BrowseType.ALBUM, art)
                                        },
                                        onShare = {
                                            replaySharePage = null
                                            showReplayShare = true
                                        },
                                        contentPadding = listPadding,
                                        listState = replayListState,
                                        landingPage = replayLandingPage,
                                    )
                                } else if (pageRoute == AppRoute.Gamification) {
                                    GamificationScreen(
                                        contentPadding = listPadding,
                                        onBack = { navigator.pop() },
                                    )
                                } else if (pageRoute is AppRoute.Podcasts) {
                                    com.music.audify.ui.screens.PodcastsScreen(
                                        initialProviderShow = pageRoute.initialShow,
                                        onPlay = { episode ->
                                            val item = com.music.audify.playback.PlayableMedia.Podcast(episode)
                                                .toMediaItem(com.music.audify.playback.QueueEntryMetadata(java.util.UUID.randomUUID().toString()))
                                            val activeController = controller
                                            if (activeController == null) {
                                                Toast.makeText(context, "Player is still connecting. Try again in a moment.", Toast.LENGTH_SHORT).show()
                                            } else {
                                                scope.launch {
                                                    runCatching {
                                                        activeController.setMediaItems(listOf(item), 0, 0L)
                                                        activeController.prepare()
                                                        activeController.play()
                                                    }
                                                        .onFailure { error ->
                                                            android.util.Log.e("Audify", "Could not hand podcast episode to playback service: ${episode.stableId}", error)
                                                            Toast.makeText(context, error.message ?: "Could not start podcast playback", Toast.LENGTH_LONG).show()
                                                        }
                                                }
                                            }
                                        },
                                        onPlayProvider = { episode ->
                                            val videoId = episode.videoId
                                            if (videoId != null) {
                                                val song = Song(videoId, episode.title, episode.subtitle, episode.thumbnailUrl)
                                                playFrom(listOf(song), 0, QueueSource("YouTube Music Podcasts", PlaybackSourceType.BROWSE))
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else if (pageRoute == AppRoute.Spotify) {
                                    SpotifyLibraryScreen(
                                        onOpenPlaylist = { playlist ->
                                            viewModel.openDetail(
                                                browseId = SPOTIFY_PAGE_PREFIX + playlist.id,
                                                title = playlist.name,
                                                subtitle = playlist.owner ?: spotifyLabel,
                                                thumbnailUrl = playlist.imageUrl,
                                                type = BrowseType.PLAYLIST,
                                            )
                                        },
                                        onOpenLogin = { showSpotifyLogin = true },
                                        contentPadding = listPadding,
                                    )
                                } else if (pageRoute == AppRoute.Discord) {
                                    DiscordScreen(
                                        song = player.song,
                                        positionMs = player.position.positionMs,
                                        durationMs = player.durationMs,
                                        onOpenDialog = { discordDialog = it },
                                        contentPadding = listPadding,
                                    )
                                } else if (pageRoute == AppRoute.AccountScrobbling) {
                                    AccountAndScrobblingScreen(
                                        signedIn = signedIn,
                                        account = account,
                                        channelName = selectedChannelName,
                                        onSignIn = {
                                            navigator.clear()
                                            webSession = WebSessionMode.SIGN_IN
                                        },
                                        onSwitchChannel = {
                                            viewModel.loadChannels()
                                            showAccountSelector = true
                                        },
                                        onSignOut = { viewModel.signOut() },
                                        onOpenListenBrainzLogin = { showListenBrainzLogin = true },
                                        onOpenLastfmLogin = { showLastfmLogin = true },
                                        onOpenDiscord = { navigator.push(AppRoute.Discord) },
                                        onOpenSpotify = { navigator.push(AppRoute.Spotify) },
                                        contentPadding = listPadding,
                                    )
                                } else if (pageRoute == AppRoute.WearOs) {
                                    WearOsScreen(contentPadding = listPadding)
                                } else if (pageRoute == AppRoute.Sources) {
                                    SourcesScreen(
                                        contentPadding = listPadding,
                                        onEditSource = { editingSource = it },
                                        onEditWebDav = { showWebDavEditor = true },
                                        onEditSmb = { showSmbEditor = true },
                                        onConfirmJioSaavn = { confirmJioSaavn = true },
                                    )
                                } else if (pageRoute == AppRoute.Downloads) {
                                    DownloadManagerPage(
                                        onCleared = { navigator.pop() },
                                        contentPadding = listPadding,
                                    )
                                } else if (pageRoute == AppRoute.ListenTogether) {
                                    ListenTogetherScreen(
                                        signedIn = signedIn,
                                        inviteCode = activeJamInviteCode,
                                        inviteServer = activeJamInviteServer,
                                        onInviteHandled = {
                                            activeJamInviteCode = null
                                            activeJamInviteServer = null
                                        },
                                        onSignIn = {
                                            navigator.clear()
                                            webSession = WebSessionMode.SIGN_IN
                                        },
                                        contentPadding = listPadding,
                                        onEditServer = { editingPartyServer = true },
                                    )
                                } else if (pageRoute == AppRoute.Equalizer) {
                                    EqualizerScreen(
                                        contentPadding = listPadding,
                                        onOpenPresets = { navigator.push(AppRoute.EqualizerPresets) },
                                    )
                                } else if (pageRoute == AppRoute.EqualizerPresets) {
                                    EqualizerPresetPage(
                                        onChosen = { navigator.pop() },
                                        contentPadding = listPadding,
                                    )
                                    } else if (pageRoute == AppRoute.HiddenPlaylists) {
                                        com.music.audify.ui.screens.HiddenPlaylistsScreen(
                                            contentPadding = listPadding,
                                            onOpenPlaylist = { browseId, title, subtitle, thumbnailUrl ->
                                                viewModel.openDetail(
                                                    browseId = browseId,
                                                    title = title,
                                                    subtitle = subtitle.ifBlank { "Playlist" },
                                                    thumbnailUrl = thumbnailUrl,
                                                    type = BrowseType.PLAYLIST,
                                                )
                                            },
                                        )
                                    } else if (pageRoute == AppRoute.SharedWithMe) {
                                        com.music.audify.ui.screens.SharedWithMeScreen(contentPadding = listPadding)
                                    } else if (pageRoute is AppRoute.SettingsChoice) {
                                    SettingsChoicePage(
                                        choice = pageRoute.choice,
                                        onChosen = { navigator.pop() },
                                        onConfirmBitPerfect = { confirmBitPerfect = it },
                                        onSpotifyCanvasAuth = { showSpotifyLogin = true },
                                        contentPadding = listPadding,
                                    )
                                } else if (pageRoute == AppRoute.Settings || pageRoute is AppRoute.SettingsSection) {
                                    SettingsScreen(
                                        section = (pageRoute as? AppRoute.SettingsSection)?.category,
                                        onOpenSection = { navigator.push(AppRoute.SettingsSection(it)) },
                                        onOpenHiddenPlaylists = { navigator.push(AppRoute.HiddenPlaylists) },
                                        onOpenSharedWithMe = { navigator.push(AppRoute.SharedWithMe) },
                                        onOpenChoice = { navigator.push(AppRoute.SettingsChoice(it)) },
                                        windowWidth = windowWidth,
                                        signedIn = signedIn,
                                        account = account,
                                        onSignIn = {
                                            navigator.clear()
                                            webSession = WebSessionMode.SIGN_IN
                                        },
                                        onSignOut = { viewModel.signOut() },
                                        onAccountScrobbling = { navigator.push(AppRoute.AccountScrobbling) },
                                        onEqualizer = { navigator.push(AppRoute.Equalizer) },
                                        onOpenReplay = {
                                            replayLandingPage = ReplayStoryPage.INTRO
                                            navigator.push(AppRoute.Replay)
                                        },
                                        onOpenDataUsage = { showDataUsage = true },
                                        onWearOs = { navigator.push(AppRoute.WearOs) },
                                        youtubeSyncStatus = youtubeSyncStatus,
                                        youtubeSyncRefreshing = youtubeSyncRefreshing,
                                        onRefreshYouTubeSync = {
                                            scope.launch {
                                                youtubeSyncRefreshing = true
                                                val accountId = viewModel.activeAccountId.value
                                                val profileId = viewModel.activeProfileId.value
                                                try {
                                                    youtubeSyncStatus = if (accountId == null || profileId == null) {
                                                        "Sign in to view sync status."
                                                    } else {
                                                        runCatching {
                                                            LocalFirstRepository.initialize(context)
                                                            LocalFirstRepository.syncStatusText(accountId, profileId)
                                                        }
                                                            .getOrElse { "Sync status unavailable: ${it.message ?: "unknown error"}" }
                                                    }
                                                } finally {
                                                    youtubeSyncRefreshing = false
                                                }
                                            }
                                        },
                                        onLyricsSources = { showLyricsSources = true },
                                        onTranslationLanguage = { showTranslationLanguage = true },
                                        onSources = { navigator.push(AppRoute.Sources) },
                                        onListenTogether = { navigator.push(AppRoute.ListenTogether) },
                                        onSpotifyCanvasAuth = { showSpotifyLogin = true },
                                        onAppLanguage = { showAppLanguage = true },
                                        onCustomizeHome = { showHomeLayout = true },
                                        onHomeProviderChanged = { viewModel.loadHome() },
                                        onEditSignatureApi = { editingSignatureApi = true },
                                        onConfirmBitPerfect = { confirmBitPerfect = it },
                                        onConfirmFixedVolume = { confirmFixedVolume = true },
                                        contentPadding = listPadding,
                                    )
                                } else if (page != null) {
                                    val folder = if (page.browseId.isDeviceFolder()) {
                                        val isDownloads = page.browseId == "local:downloads"
                                        val isCache = page.browseId == CACHE_FOLDER_BROWSE_ID
                                        val isDevice = page.browseId == "local:all"
                                        val folderSongs = (page.songs as? UiState.Success)?.data.orEmpty()
                                        val downloadCollections = remember(folderSongs, savedCollections, isDownloads) {
                                            if (isDownloads) Downloads.collectionsAmong(folderSongs) else emptyList()
                                        }
                                        LocalFolder(
                                            state = localFolderStates.getOrPut(page.browseId) { LocalFolderState() },
                                            sort = folderSortOf(page.browseId),
                                            viewType = folderViewTypeOf(page.browseId),
                                            collections = downloadCollections,
                                            selectable = isDownloads || isCache,
                                            onOpenGroup = viewModel::openLocalGroup,
                                            onGroupLongPress = { group ->
                                                openBrowseMenu(
                                                    BrowseTarget(
                                                        browseId = group.browseId,
                                                        title = group.title,
                                                        subtitle = group.subtitle,
                                                        thumbnailUrl = group.thumbnailUrl,
                                                        type = group.type,
                                                        songs = group.songs,
                                                        downloadId = group.downloadId,
                                                    ),
                                                )
                                            },
                                            onDelete = if (isDownloads) {
                                                { selected ->
                                                    scope.launch {
                                                        selected.forEach { song -> Downloads.delete(context, song.videoId) }
                                                    }
                                                }
                                            } else {
                                                null
                                            },
                                            onUpload = if (isDownloads &&
                                                com.music.audify.data.webdav.WebDavConfig.isConfigured(webdavUrl)
                                            ) {
                                                { selected -> uploadToWebDav(selected) }
                                            } else {
                                                null
                                            },
                                            onDownload = if (isCache) downloadFromCache else null,
                                            onRemoveFromCache = if (isCache) removeFromCache else null,
                                            tabs = if (isDevice) LocalFolderTab.DEVICE else LocalFolderTab.BASIC,
                                            playlists = if (isDevice) offlinePlaylistGroups else emptyList(),
                                            onCreatePlaylist = if (isDevice) ({ creatingOfflinePlaylist = true }) else null,
                                        )
                                    } else {
                                        null
                                    }
                                    val withAlbum: (Song) -> Song = { song ->
                                        if (page.type == BrowseType.ALBUM) {
                                            song.copy(albumName = song.albumName ?: page.title)
                                        } else {
                                            song
                                        }
                                    }
                                    fun playDetailSongs(songs: List<Song>, index: Int) {
                                        if (ListenTogether.state.value.controlsLocked) {
                                            refusedByHost()
                                            return
                                        }
                                        val source = QueueSource(
                                            page.title,
                                            PlaybackSourceType.BROWSE,
                                            page.browseId,
                                        )
                                        val selected = songs.getOrNull(index)
                                        val pageSongKeys =
                                            (page.songs as? UiState.Success)?.data.orEmpty().mapTo(HashSet()) { it.contextEntryKey() }
                                        val useBounded =
                                            (page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST) &&
                                                selected?.contextEntryKey()?.let(pageSongKeys::contains) == true &&
                                                !CastController.state.value.casting
                                        val latestPage = if (useBounded) {
                                            viewModel.takePlaybackContext(page.browseId)
                                        } else {
                                            null
                                        }
                                        val latestSongs = latestPage
                                            ?.let { (it.songs as? UiState.Success)?.data.orEmpty() }
                                            ?.map(withAlbum)
                                            ?.takeIf { it.isNotEmpty() }
                                        val queue = latestSongs ?: songs.map(withAlbum)
                                        if (queue.isEmpty()) return
                                        val queueIndex = selected?.let { tapped ->
                                            queue.indexOfFirst { it.contextEntryKey() == tapped.contextEntryKey() }
                                        }?.takeIf { it >= 0 } ?: index
                                        playFrom(
                                            queue,
                                            queueIndex.coerceIn(queue.indices),
                                            source,
                                            boundedContext = useBounded,
                                            continuationToken = latestPage?.continuation ?: page.continuation,
                                        )
                                    }
                                    val reordering = reorderTarget?.takeIf { it.browseId == page.browseId }
                                    val removeSelectedFromPage: ((List<Song>) -> Unit)? = when {
                                        viewModel.editablePlaylist(page.browseId) != null -> {
                                            { selected -> viewModel.removeFromPlaylist(page.browseId, selected) }
                                        }
                                        com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(page.browseId) != null -> {
                                            { selected ->
                                                scope.launch {
                                                    com.music.audify.data.spotify.LocalPlaylistStore.removeSongs(page.browseId, selected)
                                                }
                                            }
                                        }
                                        OfflinePlaylists.isOfflinePlaylist(page.browseId) -> {
                                            { selected -> OfflinePlaylists.removeSongs(page.browseId, selected) }
                                        }
                                        else -> null
                                    }
                                    LaunchedEffect(page.browseId) {
                                        if (!page.browseId.startsWith("local:playlist:smart_")) {
                                            viewModel.resolvePlaylistOwnership(page.browseId)
                                        }
                                    }
                                    DetailScreen(
                                        page = page,
                                        currentSong = player.song,
                                        isPlaying = player.isPlaying,
                                        listState = pageDetailListState,
                                        activeShelf = detailActiveShelf,
                                        onActiveShelfChange = { shelf ->
                                            if (shelf != null) navigator.push(AppRoute.ArtistShelf(page.browseId, shelf))
                                            else navigator.pop()
                                        },
                                        onSongClick = ::playDetailSongs,
                                        onSongLongPress = { openSongMenu(withAlbum(it)) },
                                        onSongSwipe = { onSongSwipe(withAlbum(it)) },
                                        onShuffle = { songs ->
                                            val startIndex = randomPlayableShuffleStartIndex(songs)
                                            if (startIndex != null) {
                                                QueueShuffle.enableForNextQueue()
                                                playDetailSongs(songs, startIndex)
                                            } else if (songs.isNotEmpty()) {
                                                Toast.makeText(
                                                    context,
                                                    R.string.spotify_matches_still_loading,
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        },
                                        onSectionItemClick = { item ->
                                            val video = shelfSong(item)?.takeIf { item.browseId == null }
                                            if (video != null) {
                                                playRadio(video, QueueSource(page.title, PlaybackSourceType.BROWSE, page.browseId))
                                            } else {
                                                item.browseId?.let { id ->
                                                    viewModel.openDetail(
                                                        browseId = id,
                                                        title = item.title,
                                                        subtitle = item.subtitle,
                                                        thumbnailUrl = item.thumbnailUrl,
                                                        type = BrowseType.ALBUM,
                                                    )
                                                }
                                            }
                                        },
                                        onSectionItemLongPress = onShelfLongPress,
                                        searching = detailSearching && page.browseId == detail?.browseId,
                                        onSearchingChange = { detailSearching = it },
                                        onArtistClick = { id, name ->
                                            viewModel.openDetail(id, name, "Artist", null, BrowseType.ARTIST)
                                        },
                                        onAddSuggested = { song -> viewModel.addSuggestedSong(page.browseId, song) },
                                        onRetry = { viewModel.retryDetail(page.browseId) },
                                        onLoadMore = viewModel::loadMoreDetail,
                                        onDownloadSelected = if (OfflinePlaylists.isOfflinePlaylist(page.browseId)) {
                                            null
                                        } else {
                                            { selected ->
                                                startDownload(
                                                    selected.filterNot {
                                                        it.videoId.startsWith(SPOTIFY_PENDING_PREFIX) ||
                                                            it.videoId.startsWith(SPOTIFY_MISSING_PREFIX)
                                                    },
                                                    null,
                                                )
                                            }
                                        },
                                        onAddSelectedToPlaylist = { selected ->
                                            if (selected.isNotEmpty()) {
                                                val deviceFiles = selected.all { song ->
                                                    song.localUri != null &&
                                                        (song.videoId.startsWith("content://") || song.videoId.startsWith("file://"))
                                                }
                                                if (deviceFiles) {
                                                    playlistTargetSongs = null
                                                    playlistTarget = null
                                                    offlinePlaylistTargetSongs = selected
                                                    offlinePlaylistTarget = null
                                                } else {
                                                    offlinePlaylistTargetSongs = null
                                                    offlinePlaylistTarget = null
                                                    playlistTarget = null
                                                    playlistTargetSongs = selected
                                                    viewModel.loadPlaylists()
                                                }
                                            }
                                        },
                                        onRemoveSelectedFromPlaylist = removeSelectedFromPage,
                                        onLoadAllSongs = if (page.type == BrowseType.ARTIST) null else { onResult ->
                                            viewModel.collectSongs(page.browseId, page.thumbnailUrl) { result ->
                                                result.exceptionOrNull()?.let { failure ->
                                                    Toast.makeText(
                                                        context,
                                                        failure.message ?: "Could not load all songs",
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                }
                                                onResult(result)
                                            }
                                        },
                                        onAddSongs = if (localPlaylists.any { it.browseId == page.browseId }) {
                                            {
                                                addSongsPlaylist = localPlaylists.firstOrNull { it.browseId == page.browseId }
                                                    ?.let { lp ->
                                                        UserPlaylist(
                                                            playlistId = lp.id,
                                                            title = page.title,
                                                            subtitle = "",
                                                            thumbnailUrl = lp.coverUrl ?: page.thumbnailUrl,
                                                        )
                                                    }
                                            }
                                        } else if (signedIn &&
                                            page.type == BrowseType.PLAYLIST &&
                                            ownedPlaylistPages[page.browseId] == true
                                        ) {
                                            {
                                                addSongsPlaylist = playlists.firstOrNull { it.browseId == page.browseId }
                                                    ?: UserPlaylist(
                                                        playlistId = page.browseId.removePrefix("VL"),
                                                        title = page.title,
                                                        subtitle = "",
                                                        thumbnailUrl = page.thumbnailUrl,
                                                    )
                                            }
                                        } else {
                                            null
                                        },
                                        onToggleLibrary = if (signedIn) {
                                            { viewModel.toggleLibrary(page.browseId) }
                                        } else {
                                            null
                                        },
                                        onToggleSubscription = if (signedIn) {
                                            { viewModel.toggleSubscription(page.browseId) }
                                        } else {
                                            null
                                        },
                                        releaseLibrary = releaseLibrary,
                                        onLoadReleaseLibrary = viewModel::loadReleaseLibrary,
                                        onToggleReleaseLibrary = if (signedIn) {
                                            viewModel::toggleReleaseLibrary
                                        } else {
                                            null
                                        },
                                        songSort = songSort,
                                        folder = folder,
                                        contentPadding = listPadding,
                                        reorder = if (reordering != null) {
                                            { palette ->
                                                ReorderPlaylistPage(
                                                    playlist = reordering,
                                                    entries = reorderEntries,
                                                    saving = reorderSaving,
                                                    palette = palette,
                                                    contentPadding = PaddingValues(
                                                        bottom = listPadding.calculateBottomPadding(),
                                                    ),
                                                    onClose = { reorderTarget = null },
                                                    onRetry = {
                                                        reorderEntries = UiState.Loading
                                                        viewModel.loadPlaylistEntries(reordering) { result ->
                                                            if (reorderTarget != reordering) return@loadPlaylistEntries
                                                            reorderEntries = result.fold(
                                                                onSuccess = { UiState.Success(it) },
                                                                onFailure = { UiState.Error(failedMessage) },
                                                            )
                                                        }
                                                    },
                                                    onSave = { reordered ->
                                                        val original = (reorderEntries as? UiState.Success)?.data.orEmpty()
                                                        reorderSaving = true
                                                        viewModel.reorderPlaylist(reordering, original, reordered) { saved ->
                                                            reorderSaving = false
                                                            showQueueNotice(
                                                                if (saved) playlistReorderedMessage else reorderFailedMessage,
                                                            )
                                                            if (saved && reorderTarget == reordering) reorderTarget = null
                                                        }
                                                    },
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                } else when (
                                    (destination as? AppDestination.PrimaryTab)?.index
                                        ?: (destination as? AppDestination.Tab)?.index
                                        ?: selectedTab
                                ) {
                                    TAB_HOME -> HomeScreen(
                                        state = visibleHomeState,
                                        providerHeaderFlow = viewModel.homeHeader,
                                        homeLayoutFlow = AppSettings.homeLayout,
                                        loadingMoreFlow = viewModel.homeLoadingMore,
                                        recentlyPlayedLoadingFlow = viewModel.homeRecentlyPlayedLoading,
                                        hideRecentlyPlayed = hideHomeRecents,
                                        speedDialShelf = speedDialShelf,
                                        speedDialLoading = speedDialLoading,
                                        onShuffleSpeedDial = { if (speedDialTracks.isNotEmpty()) play(speedDialTracks.shuffled(), 0) },
                                        speedDialShuffleSongs = speedDialTracks,
                                        listState = homeListState,
                                        currentSong = player.song,
                                        isPlaying = player.isPlaying,
                                        title = stringResource(if (hideHomeBranding) R.string.home else R.string.listen_now),
                                        hideBranding = hideHomeBranding,
                                        signedIn = signedIn,
                                        showSignInBanner = !dismissHomeSignInBanner,
                                        onDismissSignInBanner = { AppSettings.setDismissHomeSignInBanner(true) },
                                        onSignIn = { webSession = WebSessionMode.SIGN_IN },
                                        onItemClick = { item, shelfTitle ->
                                            val song = shelfSong(item)
                                            val browseId = item.browseId
                                            when {
                                                browseId?.startsWith(SMART_PLAYLIST_BROWSE_PREFIX) == true -> {
                                                    val definitionId = browseId.removePrefix(SMART_PLAYLIST_BROWSE_PREFIX)
                                                    val smartPlaylist = localPlaylists.firstOrNull { it.id == "smart_$definitionId" }
                                                    viewModel.openDetail(
                                                        browseId = smartPlaylist?.browseId ?: "local:playlist:smart_$definitionId",
                                                        title = smartPlaylist?.title ?: item.title,
                                                        subtitle = smartPlaylist?.let { "${it.songs.size} songs" } ?: item.subtitle,
                                                        thumbnailUrl = smartPlaylist?.coverUrl ?: item.thumbnailUrl,
                                                        type = BrowseType.PLAYLIST,
                                                    )
                                                }
                                                song != null -> playRadio(
                                                    song,
                                                    QueueSource(shelfTitle, PlaybackSourceType.HOME),
                                                )
                                                browseId != null -> viewModel.openDetail(
                                                    browseId = browseId,
                                                    title = item.title,
                                                    subtitle = item.subtitle,
                                                    thumbnailUrl = item.thumbnailUrl,
                                                )
                                            }
                                        },
                                        onItemLongPress = { item ->
                                            homeHideCandidateId = item.browseId?.takeIf { item.videoId == null }
                                            onShelfLongPress(item)
                                        },
                                        onRetry = viewModel::loadHome,
                                        refreshing = MainViewModel.Feed.HOME in refreshing,
                                        onRefresh = { viewModel.refresh(MainViewModel.Feed.HOME) },
                                        pullState = homePull,
                                        contentPadding = listPadding,
                                        onLoadMore = viewModel::loadMoreHome,
                                        leadHero = true,
                                        listenerName = account?.name,
                                        onTopPickClick = null,
                                        onMoodClick = playMood.takeUnless {
                                            hideHomeMoods || selectedHomeProvider == com.music.audify.data.settings.HomeProvider.SPOTIFY
                                        },
                                        onMoodsShowAll = { navigator.push(AppRoute.Moods) },
                                        homeLayoutSourceState = homeState,
                                        normalizeHomeLayout = selectedHomeProvider != com.music.audify.data.settings.HomeProvider.SPOTIFY,
                                        onHomeLayoutNormalized = AppSettings::setHomeLayout,
                                        timeAwareShelf = timeAwareShelf.takeUnless {
                                            selectedHomeProvider == com.music.audify.data.settings.HomeProvider.SPOTIFY
                                        },
                                        onPlaySongs = { songs -> play(songs, 0) },
                                        artworkMotion = homeArtworkMotion,
                                        onSearchClick = { selectedTab = TAB_SEARCH },
                                        onCustomizeClick = { showHomeLayout = true },
                                        account = account ?: googleAccounts
                                            .firstOrNull { it.accountId == activeAccountId }
                                            ?.let { saved ->
                                                val profile = saved.profiles.firstOrNull { it.profileId == activeProfileId }
                                                    ?: saved.profiles.firstOrNull()
                                                com.music.audify.data.model.Account(
                                                    name = profile?.name ?: saved.name,
                                                    email = saved.email,
                                                    thumbnailUrl = profile?.avatar,
                                                )
                                            },
                                        onAccountClick = {
                                            if (signedIn) viewModel.loadChannels()
                                            showAccountSelector = true
                                        },
                                        onListenTogetherClick = { navigator.push(AppRoute.ListenTogether) },
                                        onPodcastsClick = { show -> navigator.push(AppRoute.Podcasts(show)) },
                                        smartPlaylistItems = rememberSmartPlaylistShelfItems(),
                                    )
                                    TAB_EXPLORE -> {
                                        AnimatedContent(
                                            targetState = selectedMoodGenre,
                                            contentKey = { it?.let { mood -> "${mood.browseId}|${mood.params}" } ?: "explore-grid" },
                                            transitionSpec = {
                                                if (reducePlayerMotion) {
                                                    EnterTransition.None togetherWith ExitTransition.None
                                                } else if (targetState != null) {
                                                    // The destination settles in place; only a short, low-distance
                                                    // lift and scale cue signals that the category opened.
                                                    (fadeIn(tween(MotionTokens.CATEGORY_FADE_MS)) +
                                                        slideInVertically(
                                                            animationSpec = tween(
                                                                MotionTokens.CATEGORY_TRANSITION_MS,
                                                                easing = MotionTokens.STANDARD_EASING,
                                                            ),
                                                        ) { it / 18 } +
                                                        scaleIn(
                                                            initialScale = .985f,
                                                            animationSpec = tween(
                                                                MotionTokens.CATEGORY_TRANSITION_MS,
                                                                easing = MotionTokens.STANDARD_EASING,
                                                            ),
                                                        )) togetherWith
                                                        (fadeOut(tween(MotionTokens.CATEGORY_EXIT_MS)) + slideOutVertically(
                                                            animationSpec = tween(
                                                                MotionTokens.CATEGORY_EXIT_MS,
                                                                easing = MotionTokens.STANDARD_EASING,
                                                            ),
                                                        ) { -it / 24 })
                                                } else {
                                                    (fadeIn(tween(MotionTokens.CATEGORY_FADE_MS)) + slideInVertically(
                                                        animationSpec = tween(
                                                            MotionTokens.CATEGORY_TRANSITION_MS,
                                                            easing = MotionTokens.STANDARD_EASING,
                                                        ),
                                                    ) { -it / 24 }) togetherWith
                                                        (fadeOut(tween(MotionTokens.CATEGORY_EXIT_MS)) +
                                                            slideOutVertically(
                                                                animationSpec = tween(
                                                                    MotionTokens.CATEGORY_EXIT_MS,
                                                                    easing = MotionTokens.STANDARD_EASING,
                                                                ),
                                                            ) { it / 18 } +
                                                            scaleOut(
                                                                targetScale = .985f,
                                                                animationSpec = tween(
                                                                    MotionTokens.CATEGORY_EXIT_MS,
                                                                    easing = MotionTokens.STANDARD_EASING,
                                                                ),
                                                            ))
                                                }
                                            },
                                            label = "exploreMoodPageTransition",
                                        ) { category ->
                                            if (category != null) MoodGenrePlaylistsScreen(
                                            title = category.title,
                                            state = moodGenreShelves,
                                            listState = moodGenreListState,
                                            onItemClick = { item ->
                                                item.videoId?.let { videoId ->
                                                    playRadio(
                                                        Song(
                                                            videoId = videoId,
                                                            title = item.title,
                                                            artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                                                            thumbnailUrl = item.thumbnailUrl,
                                                            isVideo = item.isVideo,
                                                        ),
                                                        QueueSource(
                                                            category.title,
                                                            PlaybackSourceType.EXPLORE,
                                                            category.browseId,
                                                        ),
                                                    )
                                                } ?: item.browseId?.let { browseId ->
                                                    viewModel.openDetail(
                                                        browseId = browseId,
                                                        title = item.title,
                                                        subtitle = item.subtitle,
                                                        thumbnailUrl = item.thumbnailUrl,
                                                    )
                                                }
                                            },
                                            onRetry = { viewModel.openMoodGenre(category) },
                                            contentPadding = listPadding,
                                            ) else ExploreScreen(
                                        moodState = exploreState,
                                        onCategoryClick = viewModel::openMoodGenre,
                                        listState = exploreListState,
                                        onRetry = viewModel::loadExplore,
                                        refreshing = MainViewModel.Feed.EXPLORE in refreshing,
                                        onRefresh = { viewModel.refresh(MainViewModel.Feed.EXPLORE) },
                                        pullState = explorePull,
                                        contentPadding = listPadding,
                                            )
                                        }
                                    }
                                    TAB_SEARCH -> selectedMoodGenre?.let { category ->
                                        MoodGenrePlaylistsScreen(
                                            title = category.title,
                                            state = moodGenreShelves,
                                            listState = moodGenreListState,
                                            onItemClick = { item ->
                                                item.videoId?.let { videoId ->
                                                    playRadio(
                                                        Song(
                                                            videoId = videoId,
                                                            title = item.title,
                                                            artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                                                            thumbnailUrl = item.thumbnailUrl,
                                                            isVideo = item.isVideo,
                                                        ),
                                                        QueueSource(
                                                            category.title,
                                                            PlaybackSourceType.EXPLORE,
                                                            category.browseId,
                                                        ),
                                                    )
                                                } ?: item.browseId?.let { browseId ->
                                                    viewModel.openDetail(
                                                        browseId = browseId,
                                                        title = item.title,
                                                        subtitle = item.subtitle,
                                                        thumbnailUrl = item.thumbnailUrl,
                                                    )
                                                }
                                            },
                                            onRetry = { viewModel.openMoodGenre(category) },
                                            contentPadding = listPadding,
                                        )
                                    } ?: SearchScreen(
                                        query = query,
                                        onQueryChange = viewModel::onQueryChange,
                                        filter = filter,
                                        currentSong = player.song,
                                        isPlaying = player.isPlaying,
                                        onFilterChange = viewModel::onFilterChange,
                                        results = results,
                                        loadingMore = searchLoadingMore,
                                        onLoadMore = viewModel::loadMoreSearchResults,
                                        listState = searchListState,
                                        scrollResetTrigger = searchScrollReset,
                                        focusRequested = searchFocusRequested,
                                        onFocusHandled = { searchFocusRequested = false },
                                        onSongClick = { songs, index ->
                                            songs.getOrNull(index)?.let { song ->
                                                viewModel.recordEntity(SearchHistoryEntity(
                                                    id = song.videoId,
                                                    title = song.title,
                                                    subtitle = song.artist.ifEmpty { "" },
                                                    artworkUrl = song.thumbnailUrl,
                                                    entityType = EntityType.TRACK,
                                                ))
                                                playRadio(song, QueueSource(searchLabel, PlaybackSourceType.SEARCH))
                                            }
                                        },
                                        onSongLongPress = openSongMenu,
                                        onSongSwipe = onSongSwipe,
                                        onTopResultPlay = { song ->
                                            viewModel.recordEntity(SearchHistoryEntity(
                                                id = song.videoId,
                                                title = song.title,
                                                subtitle = song.artist.ifEmpty { "" },
                                                artworkUrl = song.thumbnailUrl,
                                                entityType = EntityType.TRACK,
                                            ))
                                            playRadio(song, QueueSource(searchLabel, PlaybackSourceType.SEARCH))
                                        },
                                        onBrowseClick = { item ->
                                            viewModel.recordEntity(SearchHistoryEntity(
                                                id = item.browseId,
                                                title = item.title,
                                                subtitle = item.subtitle.ifBlank { "" },
                                                artworkUrl = item.thumbnailUrl,
                                                entityType = when (item.type) {
                                                    BrowseType.ALBUM -> EntityType.ALBUM
                                                    BrowseType.ARTIST -> EntityType.ARTIST
                                                    BrowseType.PLAYLIST -> EntityType.PLAYLIST
                                                    BrowseType.PODCAST, BrowseType.OTHER -> EntityType.OTHER
                                                },
                                            ))
                                            viewModel.openDetail(
                                                browseId = item.browseId,
                                                title = item.title,
                                                subtitle = item.subtitle,
                                                thumbnailUrl = item.thumbnailUrl,
                                                type = item.type,
                                            )
                                        },
                                        onBrowseLongPress = { item ->
                                            if (item.type != BrowseType.ARTIST) {
                                                openBrowseMenu(
                                                    BrowseTarget(
                                                        browseId = item.browseId,
                                                        title = item.title,
                                                        subtitle = item.subtitle,
                                                        thumbnailUrl = item.thumbnailUrl,
                                                        type = item.type,
                                                        downloadId = downloadIdFor(item.browseId),
                                                    ),
                                                )
                                            }
                                        },
                                        history = searchHistory,
                                        suggestions = searchSuggestions,
                                        typeaheadResults = viewModel.typeaheadResults.collectAsStateWithLifecycle().value,
                                        onSubmit = viewModel::submitSearch,
                                        onSuggestionClick = viewModel::searchFor,
                                        onHistoryClick = { entity ->
                                            when (entity.entityType) {
                                                EntityType.TRACK -> {
                                                    playRadio(
                                                        com.music.audify.data.model.Song(
                                                            videoId = entity.id,
                                                            title = entity.title,
                                                            artist = entity.subtitle,
                                                            thumbnailUrl = entity.artworkUrl,
                                                        ),
                                                        QueueSource(entity.title, PlaybackSourceType.SEARCH),
                                                    )
                                                }
                                                EntityType.ALBUM, EntityType.ARTIST, EntityType.PLAYLIST, EntityType.OTHER -> {
                                                    viewModel.openDetail(
                                                        browseId = entity.id,
                                                        title = entity.title,
                                                        subtitle = entity.subtitle,
                                                        thumbnailUrl = entity.artworkUrl,
                                                    )
                                                }
                                            }
                                        },
                                        onHistoryRemove = viewModel::removeSearch,
                                        onHistoryClear = viewModel::clearSearchHistory,
                                        onTypeaheadLongPress = openSongMenu,
                                        contentPadding = listPadding,
                                        topPadding = topBarHeight() + 4.dp,
                                        showField = false,
                                        sourceSwitcher = {
                                            SegmentedControl(
                                                options = listOf(
                                                    stringResource(R.string.search_source_youtube),
                                                    stringResource(R.string.library),
                                                    stringResource(R.string.search_source_addons),
                                                ),
                                                selectedIndex = searchSource.ordinal,
                                                onSelect = { index -> onSearchSourceChange(SearchSource.entries[index]) },
                                            )
                                        },
                                        exploreState = exploreState,
                                        onCategoryClick = viewModel::openMoodGenre,
                                        onExploreRetry = viewModel::loadExplore,
                                        fieldFocused = searchFieldFocused,
                                        onFieldFocusChange = { searchFieldFocused = it },
                                        searchingLibrary = searchSource == SearchSource.LIBRARY,
                                        libraryResults = libraryResults,
                                        searchingAddons = searchSource == SearchSource.ADDONS,
                                        addonResults = addonResults,
                                        isBlocked = { song ->
                                            val configId = SourceRegistry.parseTrackKey(song.videoId)?.first
                                            !SourceRegistry.permitsForPlayback(configId, addonCeiling)
                                        },
                                        onBlockedSongClick = { song -> blockedAddonSong = song },
                                        addonHistory = viewModel.addonSearchHistory.collectAsStateWithLifecycle().value,
                                        onAddonHistoryClick = { term ->
                                            viewModel.onQueryChange(term)
                                            viewModel.submitSearch()
                                        },
                                        onAddonHistoryRemove = viewModel::removeAddonSearch,
                                        onAddonHistoryClear = viewModel::clearAddonSearchHistory,
                                        onLibrarySongClick = { songs, index ->
                                            playFrom(
                                                songs,
                                                index,
                                                if (searchSource == SearchSource.ADDONS) {
                                                    QueueSource(
                                                        searchSourceAddonsLabel,
                                                        PlaybackSourceType.BROWSE,
                                                        "addons:search",
                                                    )
                                                } else {
                                                    QueueSource(
                                                        localMusicLabel,
                                                        PlaybackSourceType.BROWSE,
                                                        "local:all",
                                                    )
                                                },
                                            )
                                        },
                                    )
                                    else -> LibraryScreen(
                                        signedIn = signedIn,
                                        state = libraryState,
                                        listState = libraryListState,
                                        onShelfItemClick = onLibraryItemClick,
                                        onShelfItemLongPress = onBrowseLongPress,
                                        onNewPlaylist = { creatingPlaylist = true },
                                        onImportSpotifyPlaylist = { showSpotifyImportDialog = true },
                                        onShowAll = { shelf -> navigator.push(AppRoute.LibraryShowAll(shelf)) },
                                        replay = {
                                            LibraryReplayEntry(
                                                cards = replayCards,
                                                loading = replay.loading,
                                                onOpenReplay = { page ->
                                                    replayLandingPage = page
                                                    navigator.push(AppRoute.Replay)
                                                },
                                            )
                                        },
                                        gamification = {
                                            LibraryGamificationEntry(onClick = { navigator.push(AppRoute.Gamification) })
                                        },
                                        onSignIn = { webSession = WebSessionMode.SIGN_IN },
                                        onRetry = viewModel::loadLibrary,
                                        refreshing = MainViewModel.Feed.LIBRARY in refreshing,
                                        offline = AudioCache.isOffline(),
                                        onRefresh = { viewModel.refresh(MainViewModel.Feed.LIBRARY) },
                                        pullState = libraryPull,
                                        contentPadding = listPadding,
                                        links = libraryLinks(offline = AudioCache.isOffline()),
                                        deviceItems = libraryDeviceItems(downloadedReleases) + localPlaylistItems.filterNot {
                                            it.browseId?.startsWith("local:playlist:smart_") == true
                                        },
                                        pinnedExtraItems = spotifyPinnedItems,
                                        artistsRow = libraryArtistsRow,
                                        onArtistsRowChange = AppSettings::setLibraryArtistsRow,
                                        layout = libraryLayout,
                                        smartPlaylistItems = rememberSmartPlaylistShelfItems(),
                                        onCreateSmartPlaylist = { navigator.push(AppRoute.SmartPlaylists) },
                                    )
                                }
                            }
                            val barsMotion = appMotion && transition.targetState == EnterExitState.Visible
                            CompositionLocalProvider(
                                LocalPlayingBarsMotion provides barsMotion,
                                LocalCoverVisibilityScope provides this@AnimatedContent,
                            ) {
                                val primaryTabIndex = (destination as? AppDestination.PrimaryTab)?.index
                                if (destination is AppDestination.Tab ||
                                    (primaryTabIndex != null && primaryTabIndex in TAB_HOME..TAB_LIBRARY)
                                ) {
                                    pageContent()
                                } else {
                                    pageKeysSeen += key
                                    pageStates.SaveableStateProvider(key, pageContent)
                                }
                            }
                        }
                    }
                    pageTransitionContent()

                    CoverFlightLayer()
                }


                val isDetailVisible = detail != null &&
                    (detail.type == BrowseType.ALBUM ||
                        detail.type == BrowseType.PLAYLIST ||
                        detail.type == BrowseType.ARTIST) &&
                    !isLocalDetail
                val chromePageColor = if (isDetailVisible) {
                    detailPalette.background
                } else {
                    MaterialTheme.colorScheme.background
                }
                val artistListState = detail
                    ?.takeIf { isDetailVisible && it.type == BrowseType.ARTIST }
                    ?.let { detailListStates.getOrPut(it.browseId) { LazyListState() } }
                val playlistListState = detail
                    ?.takeIf { isDetailVisible && it.type == BrowseType.PLAYLIST }
                    ?.let { detailListStates.getOrPut(it.browseId) { LazyListState() } }
                val homeHeadingVisible = route == null && detail == null && selectedTab == TAB_HOME
                val headerListState = artistListState ?: playlistListState
                    ?: homeListState.takeIf { homeHeadingVisible }
                val homeHeaderBlend = animateFloatAsState(
                    targetValue = if (homeHeadingVisible) 1f else 0f,
                    animationSpec = if (reducePlayerMotion) tween(MotionTokens.INSTANT_MS) else androidx.compose.animation.core.spring(
                        dampingRatio = 0.5f,
                        stiffness = 260f,
                    ),
                    label = "homeHeaderBlend",
                )
                val fadeStart = if (artistListState != null) TOP_FADE_START else 0f
                val fadeRamp = if (artistListState != null || playlistListState != null) TOP_FADE_RAMP else 1f
                val playlistFadeStartPx = with(LocalDensity.current) { TopBarContentGap.toPx() }
                val topFadeAlpha by remember(
                    headerListState, fadeStart, fadeRamp, playlistListState, playlistFadeStartPx,
                ) {
                    derivedStateOf {
                        val list = headerListState ?: return@derivedStateOf 1f
                        if (list.firstVisibleItemIndex > 0) return@derivedStateOf 1f
                        val header = list.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.index == 0 }?.size?.toFloat()
                            ?: return@derivedStateOf 0f
                        val startPx = if (playlistListState != null) playlistFadeStartPx else header * fadeStart
                        ((list.firstVisibleItemScrollOffset - startPx) /
                            (header * fadeRamp)).coerceIn(0f, 1f)
                    }
                }
                TopFadeBlur(
                    hazeState = hazeState,
                    pageColor = chromePageColor,
                    scrimColor = chromePageColor,
                    modifier = Modifier.align(Alignment.TopCenter),
                    alpha = topFadeAlpha,
                )
                BottomFadeScrim(
                    pageColor = chromePageColor,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .rotate(180f)
                        .graphicsLayer { alpha = 1f - topFadeAlpha },
                )

                val homeLogoHalf = with(androidx.compose.ui.platform.LocalDensity.current) {
                    (MaterialTheme.typography.displayLarge.fontSize * 0.9f).toDp()
                } / 2
                FrostedTopBar(
                    title = when (route) {
                        AppRoute.Spotify -> stringResource(R.string.spotify)
                        AppRoute.Downloads -> stringResource(R.string.downloads)
                        AppRoute.SmartPlaylists -> "Smart Playlists"
                        AppRoute.Discord -> "Discord"
                        AppRoute.History -> stringResource(R.string.history)
                        AppRoute.Recognize -> "Recognize"
                        AppRoute.RecognitionHistory -> "Recognition history"
                        is AppRoute.LibraryShowAll -> route.shelf.title
                        is AppRoute.ArtistShelf -> route.shelf.title
                        AppRoute.Moods -> stringResource(R.string.find_your_mood)
                        AppRoute.AccountScrobbling -> stringResource(R.string.account_scrobbling)
                        AppRoute.Sources -> stringResource(R.string.sources)
                        AppRoute.WearOs -> stringResource(R.string.wear_os_section)
                        AppRoute.ListenTogether -> stringResource(R.string.listen_together)
                        AppRoute.Equalizer -> stringResource(R.string.equalizer)
                        AppRoute.Settings -> stringResource(R.string.settings)
                        is AppRoute.SettingsSection -> stringResource(route.category.title)
                        is AppRoute.SettingsChoice -> stringResource(route.choice.title)
                        AppRoute.HiddenPlaylists -> "Hidden playlists"
                        AppRoute.SharedWithMe -> "Shared with me"
                        AppRoute.EqualizerPresets -> stringResource(R.string.equalizer_preset)
                        AppRoute.Replay -> stringResource(R.string.replay)
                        AppRoute.Gamification -> "Your listening journey"
                        is AppRoute.Podcasts -> "Podcasts"
                        null -> when {
                            detail != null && detailActiveShelf != null -> detailActiveShelf.title
                            detail != null -> detail.title
                            selectedMoodGenre != null -> selectedMoodGenre?.title.orEmpty()
                            selectedTab == TAB_SEARCH -> searchLabel
                            else -> tabs.getOrElse(selectedTab) { tabs.first() }.let {
                                if (it.label == "Play") stringResource(R.string.listen_now) else it.label
                            }
                        }
                    },
                    transparentBackdrop = true,
                    accessoryTransparent = false,
                    artworkPageChrome = true,
                    backButtonHazeState = hazeState,
                    trailingTitle = if (detail != null && detailActiveShelf != null) detail.title else null,
                    floatingTitle = if (detail == null && selectedMoodGenre == null) {
                        when (route) {
                            AppRoute.Settings -> stringResource(R.string.settings)
                            AppRoute.Recognize -> "Recognize"
                            is AppRoute.SettingsSection ->
                                com.music.audify.ui.screens.settingsCategoryBarTitle(route.category)
                            is AppRoute.SettingsChoice ->
                                com.music.audify.ui.screens.settingsChoiceBarTitle(route.choice)
                            AppRoute.HiddenPlaylists -> "Hidden playlists"
                            AppRoute.SharedWithMe -> "Shared with me"
                            AppRoute.AccountScrobbling -> stringResource(R.string.bar_title_account)
                            AppRoute.Discord -> stringResource(R.string.discord)
                            AppRoute.Equalizer -> stringResource(R.string.equalizer)
                            AppRoute.EqualizerPresets -> stringResource(R.string.equalizer_preset)
                            AppRoute.ListenTogether -> stringResource(R.string.listen_together)
                            AppRoute.Sources -> stringResource(R.string.source)
                            AppRoute.WearOs -> stringResource(R.string.wear_os_section)
                            else -> null
                        }
                    } else null,
                    floatingTitleAlpha = {
                        // The large in-page heading owns the top of a page.
                        // Reveal the compact floating title only as that heading
                        // scrolls away, rather than showing both at once.
                        if (route == AppRoute.Recognize) 1f
                        else (pageScroll.floatValue / pageTitleFadePx).coerceIn(0f, 1f)
                    },
                    actionsHidden = showAccountSelector && !accountSelectorLeaving,
                    scrolled = {
                        when {
                            route == AppRoute.Replay -> replayScrolled
                            route != null -> true
                            detail != null && detailActiveShelf != null -> true
                            detail != null -> detailScrolled
                            selectedMoodGenre != null -> true
                            else -> scrolled || selectedTab == TAB_SEARCH
                        }
                    },
                    refreshing = currentFeed != null && currentFeed in refreshing,
                    onBack = when {
                        route != null || detail != null || selectedMoodGenre != null -> goBack
                        else -> null
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            val blend = homeHeaderBlend.value
                            if (blend != 0f) {
                                val rest = (18.dp + homeLogoHalf).toPx()
                                val scrolledPx = if (homeListState.firstVisibleItemIndex > 0) {
                                    rest
                                } else {
                                    homeListState.firstVisibleItemScrollOffset.toFloat()
                                }
                                translationY = blend * (rest - scrolledPx).coerceAtLeast(0f)
                            }
                        },
                    accessory = if (
                        selectedTab == TAB_SEARCH && route == null && detail == null && selectedMoodGenre == null
                    ) {
                        {
                            val keyboard = LocalSoftwareKeyboardController.current
                            LaunchedEffect(searchFocusRequested) {
                                if (searchFocusRequested) {
                                    delay(700L)
                                    if (searchFocusRequested && selectedTab == TAB_SEARCH) {
                                        searchFieldFocus.requestFocus()
                                        keyboard?.show()
                                        searchFocusRequested = false
                                    }
                                }
                            }
                            SearchField(
                                query = query,
                                onQueryChange = viewModel::onQueryChange,
                                onSubmit = viewModel::submitSearch,
                                focusRequester = searchFieldFocus,
                                onFocusChange = { searchFieldFocused = it },
                                placeholder = org.jetbrains.compose.resources.stringResource(
                                    if (searchSource == SearchSource.LIBRARY) {
                                        SharedRes.string.search_library_hint
                                    } else if (searchSource == SearchSource.ADDONS) {
                                        SharedRes.string.search_addons_hint
                                    } else {
                                        SharedRes.string.search_hint
                                    },
                                ),
                            )
                        }
                    } else null,
                    actions = {
                        if (route == AppRoute.ListenTogether) ListenTogetherStatusIndicator()
                        if (route == null && detail == null && selectedTab == TAB_HOME) {
                            updateNotice?.let { update ->
                                IconButton(onClick = { showUpdateDialog = true }) {
                                    Icon(
                                        Icons.Rounded.Upgrade,
                                        contentDescription = stringResource(R.string.update_available, update.version),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        if (!(route != null && AppRoute.Settings in navigator)) {
                            if (route == null && detail == null && selectedTab == TAB_LIBRARY) {
                                IconButton(
                                    onClick = {
                                        navigator.push(AppRoute.History)
                                        viewModel.loadHistory()
                                    },
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = stringResource(R.string.listening_history),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (route is AppRoute.LibraryShowAll) {
                                Box {
                                    IconButton(onClick = { librarySortMenuOpen = true }) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Sort,
                                            contentDescription = stringResource(R.string.sort_library),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                            if ((isReleaseDetail || isLocalDetail) && detail != null) {
                                val releaseSongs = (detail.songs as? UiState.Success)?.data.orEmpty()
                                val actionsOpen = detailActionsExpanded || detailSearching
                                ActionReveal(visible = actionsOpen && releaseSongs.isNotEmpty()) {
                                    IconButton(onClick = { detailSearching = !detailSearching }) {
                                        Icon(
                                            if (detailSearching) Icons.Rounded.Close else AudifyIcons.Search,
                                            contentDescription = stringResource(
                                                if (detailSearching) R.string.close_search else R.string.search_this_list,
                                            ),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                                ActionReveal(visible = actionsOpen) {
                                    IconButton(
                                        onClick = { if (isLocalDetail) folderMenuOpen = true else songSortMenuOpen = true },
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Sort,
                                            contentDescription = stringResource(
                                                if (isLocalDetail) R.string.sort_music else R.string.sort_songs,
                                            ),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                                ActionReveal(visible = !actionsOpen || (isReleaseDetail && releaseSongs.isNotEmpty())) {
                                    IconButton(
                                        modifier = Modifier.menuAnchor(),
                                        onClick = {
                                            if (!actionsOpen) detailActionsExpanded = true else openBrowseMenu(BrowseTarget(
                                                browseId = detail.browseId,
                                                title = detail.title,
                                                subtitle = detail.subtitle,
                                                thumbnailUrl = detail.thumbnailUrl,
                                                type = detail.type,
                                                songs = releaseSongs.sortedForDetail(songSort).map { song ->
                                                    if (detail.type == BrowseType.ALBUM) {
                                                        song.copy(albumName = song.albumName ?: detail.title)
                                                    } else {
                                                        song
                                                    }
                                                },
                                                fromCard = false,
                                                downloadId = downloadIdFor(detail.browseId),
                                            ))
                                        },
                                    ) {
                                        Icon(
                                            Icons.Rounded.MoreHoriz,
                                            contentDescription = stringResource(R.string.more),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                                ActionReveal(visible = actionsOpen, bounce = true) {
                                    IconButton(
                                        onClick = {
                                            detailSearching = false
                                            detailActionsExpanded = false
                                        },
                                    ) {
                                        Icon(
                                            SfIcons.Close,
                                            contentDescription = stringResource(R.string.close),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                            if (detail != null && !isLocalDetail && detail.type == BrowseType.ARTIST &&
                                detailActiveShelf == null && detail.browseId.startsWith("UC")
                            ) {
                                IconButton(
                                    onClick = {
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "https://music.youtube.com/channel/${detail.browseId}",
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, detail.title))
                                    },
                                ) {
                                    Icon(
                                        SfIcons.Share,
                                        contentDescription = stringResource(R.string.share),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (route != AppRoute.Downloads) {
                                TopBarDownloadButton(onClick = { navigator.push(AppRoute.Downloads) })
                            }
                            if (route == AppRoute.Recognize) {
                                // Recognition owns the normal account slot on
                                // this page: history replaces the avatar here.
                                IconButton(onClick = { navigator.push(AppRoute.RecognitionHistory) }) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = "Recognition history",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            } else if (
                                selectedTab == TAB_SEARCH && route == null && detail == null &&
                                selectedMoodGenre == null
                            ) {
                                // Search owns this slot while its root page is visible:
                                // keep the profile action everywhere else, but use it
                                // here as the one-tap entry to music recognition.
                                IconButton(onClick = { navigator.push(AppRoute.Recognize) }) {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = "Recognize music",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            } else if (
                                selectedTab != TAB_HOME && !isReleaseDetail &&
                                route != AppRoute.ListenTogether && route != AppRoute.Recognize
                            ) TopBarAccountButton(
                                account = account ?: googleAccounts
                                    .firstOrNull { it.accountId == activeAccountId }
                                    ?.let { saved ->
                                        val profile = saved.profiles.firstOrNull { it.profileId == activeProfileId }
                                            ?: saved.profiles.firstOrNull()
                                        com.music.audify.data.model.Account(
                                            name = profile?.name ?: saved.name,
                                            email = saved.email,
                                            thumbnailUrl = profile?.avatar,
                                        )
                                    },
                                onClick = {
                                    if (signedIn) viewModel.loadChannels()
                                    showAccountSelector = true
                                },
                                onSwipeProfile = { forward -> viewModel.stepProfile(forward) },
                                hidden = showAccountSelector && !accountSelectorLeaving,
                            )
                        }
                    },
                )

                BottomFadeScrim(
                    pageColor = chromePageColor,
                    withMiniPlayer = player.song != null,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )

                FloatingBarsTapGuard(
                    barsHeight = { floatingBarsHeight.intValue },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )

                val onTabSelected: (Int) -> Unit = remember(
                    showListenTogetherTab,
                    showSearchTab,
                    togetherTabIndex,
                    settingsTabIndex,
                ) {
                    tabSelected@{ barIndex ->
                        catController.onActivity()
                        if (showListenTogetherTab && barIndex == togetherTabIndex) {
                            navigator.clear()
                            viewModel.closeMoodGenre()
                            navigator.push(AppRoute.ListenTogether)
                            return@tabSelected
                        }
                        if (showSearchTab && barIndex == searchBarIndex(true)) {
                            navigator.clear()
                            viewModel.closeMoodGenre()
                            selectedTab = TAB_SEARCH
                            searchFocusRequested = true
                            return@tabSelected
                        }
                        if (barIndex == settingsTabIndex) {
                            if (AppRoute.Settings !in navigator) {
                                navigator.clear()
                                viewModel.closeMoodGenre()
                                navigator.push(AppRoute.Settings)
                            }
                            return@tabSelected
                        }
                        val index = when {
                            showSearchTab && barIndex == 1 -> TAB_SEARCH
                            !showSearchTab && barIndex == 1 -> TAB_EXPLORE
                            barIndex == 2 -> TAB_LIBRARY
                            else -> barIndex
                        }
                        navigator.clear()
                        viewModel.closeMoodGenre()
                        selectedTab = index
                        searchFieldFocused = false
                    }
                }
                val latestChromePlayPause by rememberUpdatedState(togglePlayPause)
                val latestChromeController by rememberUpdatedState(controller)
                val latestChromeBlockedNotice by rememberUpdatedState(showHostOnlyNotice)
                val onChromePlayPause: () -> Unit = remember { { latestChromePlayPause() } }
                val onChromeNext: () -> Unit = remember { { latestChromeController?.seekToNextMediaItem() } }
                val onChromePrevious: () -> Unit = remember { { latestChromeController?.seekToPrevious() } }
                val onChromeBlockedControl: () -> Unit = remember { { latestChromeBlockedNotice() } }
                val onChromeExpand: () -> Unit = remember(reducePlayerMotion, playerSheetMotion) {
                    if (reducePlayerMotion) ({ showNowPlaying = true }) else ({ playerSheetMotion.open() })
                }
                val onChromeHeightChanged: (Int) -> Unit = remember {
                    { height -> floatingBarsHeight.intValue = height }
                }

                CompositionLocalProvider(LocalPixelCatController provides catController) {
                    AudifyNavigationChrome(
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .widthIn(max = FLOATING_BAR_MAX_WIDTH)
                            .fillMaxWidth(),
                        glassActive = glassActive,
                        tabs = tabs,
                        selectedIndex = selectedBarIndex,
                        onTabSelected = onTabSelected,
                        onTabDragStart = onTabDragStart,
                        onTabDragProgress = onTabDragProgress,
                        onTabDragEnd = onTabDragEnd,
                        onTabDragCancel = onTabDragCancel,
                        scrollConnection = navBarScroll,
                        song = player.song,
                        isPlaying = player.isPlaying,
                        isLoading = playPauseBusy,
                        hazeState = hazeState,
                        onPlayPause = onChromePlayPause,
                        onNext = onChromeNext,
                        onPrevious = onChromePrevious,
                        onExpand = onChromeExpand,
                        controlsLocked = controlsLocked,
                        onBlockedControl = onChromeBlockedControl,
                        dock = activeDock,
                        pull = playerSheetMotion.takeIf { !reducePlayerMotion },
                        queueNotice = queueNotice,
                        onHeightChanged = onChromeHeightChanged,
                    )
                }
            }
        }

        val playerRaised = showNowPlaying && playerSong != null

        Isolated {
            val pageMenuUp =
                (songActions != null && songMenuOrigin == null && !(menuFromPlayer && playerRaised)) ||
                    (browseActions != null && browseMenuOrigin == null && !browseRenameInSheet) ||
                    songInfoTarget != null
            LaunchedEffect(pageMenuUp, reduceDynamicBlur) {
                if (pageMenuUp && !reduceDynamicBlur && isGlassSupported()) {
                    pageBackdrop.capture()
                } else {
                    pageBackdrop.release()
                }
            }
        }

        val songMenuBody: @Composable (Song) -> Unit = { heldSong ->
            val fromPlayer = menuFromPlayer
            val needsLinks = !fromPlayer && heldSong.localUri == null &&
                heldSong.videoId.isNotBlank() &&
                (heldSong.albumId == null || heldSong.artistId == null)
            var menuLinks by remember(heldSong.videoId) { mutableStateOf<Song?>(null) }
            var menuLinksLoading by remember(heldSong.videoId) { mutableStateOf(needsLinks) }
            LaunchedEffect(heldSong.videoId, needsLinks) {
                if (!needsLinks) return@LaunchedEffect
                menuLinksLoading = true
                menuLinks = YtMusicRepository.trackLinks(heldSong.videoId).getOrNull()
                menuLinksLoading = false
            }
            val song = menuLinks?.takeIf { needsLinks && it.videoId == heldSong.videoId }?.let { extra ->
                heldSong.copy(
                    artistId = heldSong.artistId ?: extra.artistId,
                    albumId = heldSong.albumId ?: extra.albumId,
                    albumName = heldSong.albumName ?: extra.albumName,
                )
            } ?: heldSong
            val share: () -> Unit = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.videoId}")
                }
                context.startActivity(Intent.createChooser(sendIntent, song.title))
                songActions = null
            }
            val openPage: (String, String, String, BrowseType) -> Unit = { id, title, sub, type ->
                songActions = null
                dismissPlayer()
                val art = song.thumbnailUrl.takeUnless { type == BrowseType.ARTIST }
                viewModel.openDetail(id, title, sub, art, type)
            }
            val versionEffectiveSong = optimisticVersionSong?.takeIf {
                it.videoId == convertedAudioId || it.videoId == convertedVideoId || it.videoId == keepVideoId ||
                    it.videoId == YtMusicRepository.cachedAudioVersion(song.videoId)?.videoId ||
                    it.videoId == YtMusicRepository.cachedAudioVersion(song.videoId)?.videoId
            } ?: song
            fun versionAlignmentPending(targetId: String): Boolean =
                AppSettings.smartVersionAlignment.value &&
                    VersionAudioAligner.getCachedOffsetMs(song.videoId, targetId) == null &&
                    YtMusicRepository.versionTimeMap(song.videoId, targetId) == null
            val menuIsAudioVersion = if (optimisticVersionSong != null) {
                !optimisticVersionSong!!.isVideo
            } else {
                !song.isVideo && convertedVideoId != song.videoId
            }
            val onToggleVersion: (() -> Unit)? = if (
                controller?.currentMediaItem?.mediaId == song.videoId
            ) {
                toggle@{
                    songActions = null
                    if (partyState.inParty) {
                        showQueueNotice(versionSwitchInPartyMessage)
                        return@toggle
                    }
                    if (switchingAudioVersion) return@toggle
                    val c = controller
                    val original = convertedFromVideo
                    val originalAudio = convertedFromAudio
                    when {
                        original != null && (
                            convertedAudioId == song.videoId ||
                                convertedAudioId == versionEffectiveSong.videoId ||
                                convertedAudioId == optimisticVersionSong?.videoId
                            ) -> {
                            keepVideoId = original.videoId
                            convertedFromVideo = null
                            convertedAudioId = null
                            if (!versionAlignmentPending(original.videoId)) optimisticVersionSong = original
                            c.swapToVersion(original)
                        }
                        originalAudio != null && (
                            convertedVideoId == song.videoId ||
                                convertedVideoId == versionEffectiveSong.videoId ||
                                convertedVideoId == optimisticVersionSong?.videoId
                            ) -> {
                            convertedFromAudio = null
                            convertedVideoId = null
                            if (!versionAlignmentPending(originalAudio.videoId)) optimisticVersionSong = originalAudio
                            c.swapToVersion(originalAudio)
                        }
                        versionEffectiveSong.isVideo || song.isVideo -> {
                            val cached = YtMusicRepository.cachedAudioVersion(song.videoId)
                                ?: YtMusicRepository.cachedAudioVersion(versionEffectiveSong.videoId)
                            if (cached != null && cached.videoId != song.videoId &&
                                !versionAlignmentPending(cached.videoId)
                            ) {
                                optimisticVersionSong = cached.copy(
                                    isVideoOrigin = true,
                                    queueTier = song.queueTier,
                                    queueEntryId = song.queueEntryId,
                                    radioName = song.radioName,
                                    playbackSource = song.playbackSource,
                                    playbackSourceType = song.playbackSourceType,
                                    playbackSourceId = song.playbackSourceId,
                                )
                            }
                            scope.launch { switchToMusicOnly(song, pauseWhileResolving = false) }
                        }
                        else -> {
                            val cached = YtMusicRepository.cachedVideoVersion(song.videoId)
                                ?: YtMusicRepository.cachedVideoVersion(versionEffectiveSong.videoId)
                            if (cached != null && cached.videoId != song.videoId &&
                                !versionAlignmentPending(cached.videoId)
                            ) {
                                optimisticVersionSong = cached.copy(
                                    queueTier = song.queueTier,
                                    queueEntryId = song.queueEntryId,
                                    radioName = song.radioName,
                                    playbackSource = song.playbackSource,
                                    playbackSourceType = song.playbackSourceType,
                                    playbackSourceId = song.playbackSourceId,
                                )
                            }
                            scope.launch { switchToVideo(song, pauseWhileResolving = false) }
                        }
                    }
                }
            } else {
                null
            }
            LaunchedEffect(song.videoId) { viewModel.loadSongMenu(song.videoId) }
            val editable = viewModel.editablePlaylist(detail?.browseId)
                ?.takeIf { !fromPlayer && song.setVideoId != null }
            val cacheVersion by AudioCache.contentsChanged.collectAsStateWithLifecycle()
            val inCache by produceState(false, song.videoId, cacheVersion) {
                value = song.localUri == null &&
                    withContext(Dispatchers.IO) { AudioCache.holds(song.videoId) }
            }
            val trackSpatialOverrides by AppSettings.spatialAudioByTrack.collectAsStateWithLifecycle()
            val spatialAudioGlobal by AppSettings.spatialAudio.collectAsStateWithLifecycle()
            val spatialAudioOn = trackSpatialOverrides[song.videoId] ?: spatialAudioGlobal
            val radioRecommendationReasons by RadioRecommendationExplanationState.byVideoId.collectAsStateWithLifecycle()
            val recommendationExplanation = when (radioRecommendationReasons[song.videoId]) {
                RadioRecommendationReason.FAMILIAR_ARTIST -> stringResource(R.string.radio_reason_familiar_artist)
                RadioRecommendationReason.NEW_ARTIST -> stringResource(R.string.radio_reason_new_artist)
                RadioRecommendationReason.HIGHER_MEASURED_ENERGY -> stringResource(R.string.radio_reason_higher_energy)
                RadioRecommendationReason.LOWER_MEASURED_ENERGY -> stringResource(R.string.radio_reason_lower_energy)
                RadioRecommendationReason.PROVIDER_ORDER -> stringResource(R.string.radio_reason_provider_order)
                RadioRecommendationReason.STATS_SKIPPED -> stringResource(R.string.radio_reason_skipped)
                RadioRecommendationReason.STATS_LISTENED_THROUGH -> stringResource(R.string.radio_reason_listened_through)
                null -> null
            }
            SongActionsMenu(
                song = song,
                signedIn = signedIn,
                likeStatus = likeStatusOf(song),
                onPlayNext = { playNext(song); songActions = null },
                onAddToQueue = { addToQueue(song); songActions = null },
                onStartRadio = { startRadio(song); songActions = null },
                onDownload = {
                    if (!fromPlayer && detail?.browseId == CACHE_FOLDER_BROWSE_ID) {
                        downloadFromCache(listOf(song))
                    } else {
                        downloadSong(song)
                    }
                },
                onOpenSing = if (fromPlayer) {
                    {
                        songActions = null
                        showSingSheet = true
                    }
                } else null,
                onFindBestPart = if (fromPlayer) {
                    {
                        songActions = null
                        scope.launch {
                            // The active player owns the authoritative duration. A
                            // Song model can have no duration (especially local and
                            // newly resolved tracks); clamping against zero made
                            // Best Part seek straight back to the beginning.
                            val activeController = controller
                            val requestedMediaId = song.videoId
                            val duration = activeController?.duration?.takeIf { it > 0L }
                                ?: song.durationMillis().takeIf { it > 0L }
                                ?: 0L
                            runCatching {
                                com.music.audify.ui.player.PlayerPlatform.host.bestPart(
                                    song,
                                    duration,
                                    lyrics.orEmpty(),
                                )
                            }.onSuccess { start ->
                                if (start != null && duration > 0L && start in 1 until duration &&
                                    activeController?.currentMediaItem?.mediaId == requestedMediaId
                                ) {
                                    activeController.seekTo(start)
                                    Toast.makeText(context, "Jumped to the best part", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "No clear best part found for this track", Toast.LENGTH_SHORT).show()
                                }
                            }.onFailure {
                                Toast.makeText(context, "Couldn't find the best part. Try again later.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                } else null,
                onUploadToWebDav =
                    if (com.music.audify.data.webdav.WebDavConfig.isConfigured(webdavUrl) &&
                        com.music.audify.data.webdav.WebDavUploads.isUploadable(song)
                    ) {
                        {
                            songActions = null
                            uploadToWebDav(listOf(song))
                        }
                    } else {
                        null
                    },
                onToggleLike = { toggleLikeOf(song) },
                onToggleDislike = {
                    val previousStatus = viewModel.toggleDislike(song.videoId)
                    if (
                        previousStatus != null &&
                        shouldSkipAfterDislike(
                            previousStatus = previousStatus,
                            targetVideoId = song.videoId,
                            currentVideoId = player.song?.videoId,
                        )
                    ) {
                        controller?.seekToNextMediaItem()
                    }
                },
                canAddToPlaylist = localPlaylists.isNotEmpty(),
                onAddToPlaylist = {
                    songActions = null
                    if (song.localUri != null && (song.videoId.startsWith("content://") || song.videoId.startsWith("file://"))) {
                        offlinePlaylistTargetSongs = null
                        offlinePlaylistTarget = song
                    } else {
                        playlistTargetSongs = null
                        viewModel.loadPlaylists()
                        playlistTarget = song
                    }
                },
                onRemoveFromPlaylist = editable?.let {
                    {
                        songActions = null
                        viewModel.removeFromPlaylist(it.browseId, song)
                    }
                } ?: detail?.browseId
                    ?.takeIf {
                        !fromPlayer && com.music.audify.data.spotify.LocalPlaylistStore.getPlaylist(it) != null
                    }
                    ?.let { id ->
                        {
                            songActions = null
                            scope.launch {
                                com.music.audify.data.spotify.LocalPlaylistStore.removeSong(id, song)
                            }
                        }
                    }
                    ?: detail?.browseId
                    ?.takeIf { !fromPlayer && song.localUri != null && OfflinePlaylists.isOfflinePlaylist(it) }
                    ?.let { id ->
                        {
                            songActions = null
                            OfflinePlaylists.remove(id, song)
                        }
                    },
                onRemoveFromCache = if (inCache) {
                    {
                        songActions = null
                        removeFromCache(listOf(song))
                    }
                } else {
                    null
                },
                onRemoveFromHistory = song.feedbackToken?.takeIf { menuFromHistory }?.let { token ->
                    {
                        songActions = null
                        viewModel.removeFromHistory(token, onFailure = {
                            Toast.makeText(context, R.string.remove_from_history_failed, Toast.LENGTH_SHORT).show()
                        })
                    }
                },
                onOpenAlbum = { id ->
                    openPage(
                        id,
                        song.albumName ?: song.title,
                        song.artist,
                        BrowseType.ALBUM,
                    )
                },
                onOpenArtist = { id ->
                    openPage(id, song.artist, artistLabel, BrowseType.ARTIST)
                },
                resolvingLinks = if (fromPlayer) linksLoading else needsLinks && menuLinksLoading,
                showSleepTimer = fromPlayer,
                onChangeProvider = if (fromPlayer) {
                    {
                        songActions = null
                        providerSheetMode = com.music.audify.ui.components.ProviderSheetMode.CHANGE
                    }
                } else null,
                onSearchProvider = if (fromPlayer) {
                    {
                        songActions = null
                        providerSheetMode = com.music.audify.ui.components.ProviderSheetMode.SEARCH
                    }
                } else null,
                showRadioIntentControl = fromPlayer && !partyState.inParty,
                recommendationExplanation = recommendationExplanation,
                onRollbackToOriginal = if (fromPlayer &&
                    song.hasYouTubeOriginal() &&
                    song.localUri == null &&
                    song.videoId !in pinnedToOriginal &&
                    !playingYouTubesOwn(song.videoId, controller) &&
                    controller?.currentMediaItem?.mediaId == song.videoId
                ) {
                    {
                        controller.revertToOriginal()
                        songActions = null
                    }
                } else {
                    null
                },
                onUpgradeQuality = if (fromPlayer &&
                    (
                        song.videoId in pinnedToOriginal ||
                            playingYouTubesOwn(song.videoId, controller)
                        ) &&
                    song.localUri == null &&
                    controller?.currentMediaItem?.mediaId == song.videoId
                ) {
                    {
                        controller.upgradeQuality()
                        songActions = null
                    }
                } else {
                    null
                },
                upgradeQualityInProgress = fromPlayer && song.videoId in qualityUpgradesInFlight,
                onToggleAudioVersion = onToggleVersion,
                isAudioVersion = menuIsAudioVersion,
                audioVersionMissing = song.videoId in missingVersions ||
                    (song.isVideo && YtMusicRepository.hasNoAudioVersion(song.videoId)),
                onShare = share.takeIf { song.videoId.isNotBlank() },
                onCopyLog = if (fromPlayer) {
                    {
                        songActions = null
                        scope.launch {
                            val text = TrackLog.forTrack(song, NerdStats.current.value)
                            clipboard.setClipEntry(androidx.compose.ui.platform.ClipEntry(android.content.ClipData.newPlainText("Audify track log", text)))
                            Toast.makeText(
                                context,
                                resources.getQuantityString(
                                    R.plurals.log_copied_line_count,
                                    text.lineSequence().count(),
                                    text.lineSequence().count(),
                                ),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                } else {
                    null
                },
                onLyricsOffset = if (fromPlayer) {
                    {
                        songActions = null
                        showLyricsOffset = true
                    }
                } else {
                    null
                },
                onSkipSegments = if (fromPlayer && song.videoId.isNotBlank()) {
                    {
                        songActions = null
                        skipSegmentsTarget = song
                    }
                } else {
                    null
                },
                onToggleSpatialAudio = if (fromPlayer && song.videoId.isNotBlank()) {
                    { AppSettings.setSpatialAudioForTrack(song.videoId, !spatialAudioOn) }
                } else {
                    null
                },
                spatialAudioOn = spatialAudioOn,
            )
        }

        @Composable
        fun DrawNowPlayingOverlay() {
            if (playerRaised) {
                DisposableEffect(playerSheetMotion) {
                    playerDock.sheetOffset = playerSheetMotion::position
                    onDispose {
                        playerDock.sheetOffset = null
                        playerSheetMotion.onSheetGone()
                    }
                }
                BackHandler { dismissPlayer() }
                val addSongsOpen by AddSongsRequest.open.collectAsStateWithLifecycle()
                val addSongsTypeahead by viewModel.typeaheadResults.collectAsStateWithLifecycle()
                var addSongsSuggestions by remember { mutableStateOf<List<Song>?>(null) }
                var addSongsPrevFilter by remember { mutableStateOf<SearchFilter?>(null) }
                DisposableEffect(Unit) {
                    AddSongsRequest.hide()
                    onDispose {
                        if (AddSongsRequest.open.value) {
                            viewModel.onQueryChange("")
                            addSongsPrevFilter?.let { viewModel.onFilterChange(it) }
                        }
                        AddSongsRequest.hide()
                    }
                }
                LaunchedEffect(addSongsOpen) {
                    if (!addSongsOpen) return@LaunchedEffect
                    if (!reduceDynamicBlur && !playerLiveCanvas) playerBackdrop.capture()
                    viewModel.onQueryChange("")
                    addSongsPrevFilter = filter
                    viewModel.onFilterChange(SearchFilter.ALL)
                    addSongsSuggestions = null
                    val seed = player.song
                    loadAutoplayTracks(existing = player.queue, seedSong = seed, limit = 8)
                        .onSuccess { addSongsSuggestions = it }
                        .onFailure { addSongsSuggestions = emptyList() }
                }
                val playerMenuUp = (songActions != null && songMenuOrigin == null && menuFromPlayer) ||
                    addSongsOpen || songInfoTarget != null || addonLeftOutOfDownload != null
                LaunchedEffect(playerMenuUp, reduceDynamicBlur) {
                    if (!playerMenuUp || reduceDynamicBlur) {
                        delay(SNAPSHOT_RELEASE_DELAY_MS)
                        playerBackdrop.release()
                    }
                }
                PlayerPanel(
                    dock = activeDock,
                    motion = playerSheetMotion.takeIf { !reducePlayerMotion },
                    song = playerSong,
                    isPlaying = player.isPlaying,
                    isLoading = playPauseBusy,
                    controlsLocked = controlsLocked,
                    onBlockedControl = showHostOnlyNotice,
                    onPlayPause = togglePlayPause,
                    onNext = { controller?.seekToNextMediaItem() },
                    onPrevious = { controller?.seekToPrevious() },
                    scrimAlpha = PLAYER_SCRIM_ALPHA,
                    onLaidOut = { size ->
                        playerDock.sheetTravel = size.height.toFloat()
                        playerSheetMotion.laidOut = true
                    },
                    overlay = {
                        IosMenuPopover(
                            item = songActions?.takeIf { songMenuOrigin == null && menuFromPlayer },
                            anchor = songMenuAnchor,
                            onDismiss = { songActions = null },
                            backdrop = if (playerLiveCanvas) livePlayerBackdrop else playerBackdrop,
                        ) { song ->
                            songMenuBody(song)
                        }
                        AddSongsDialog(
                            open = addSongsOpen,
                            query = query,
                            onQueryChange = viewModel::onQueryChange,
                            onSubmit = viewModel::submitSearch,
                            results = results,
                            typeahead = addSongsTypeahead,
                            suggestions = addSongsSuggestions,
                            filter = filter,
                            onFilterChange = viewModel::onFilterChange,
                            onLiveSearch = viewModel::searchQuiet,
                            backdrop = if (playerLiveCanvas) livePlayerBackdrop else playerBackdrop,
                            onAdd = { song -> addToQueue(song) },
                            onDismiss = {
                                AddSongsRequest.hide()
                                viewModel.onQueryChange("")
                                addSongsPrevFilter?.let { viewModel.onFilterChange(it) }
                                addSongsPrevFilter = null
                            },
                        )
                        providerSheetMode?.let { mode ->
                            com.music.audify.ui.components.ProviderActionsSheet(
                                song = playerSong,
                                controller = controller,
                                mode = mode,
                                onDismiss = { providerSheetMode = null },
                            )
                        }
                    },
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(
                                when {
                                    reduceDynamicBlur -> Modifier
                                    playerLiveCanvas -> Modifier.layerBackdrop(livePlayerBackdrop)
                                    else -> Modifier.snapshotBackdropSource(playerBackdrop)
                                },
                            ),
                    ) {
                        CompositionLocalProvider(
                            LocalPlayerDock provides activeDock,
                            LocalPixelCatController provides catController,
                        ) {
                            nowPlaying(playerSong)
                        }
                        if (catCompanionEnabled && playerPanelOpen && appForeground && !showCatCompanionIntro) {
                            PixelCatPlayerOverlay(
                                controller = catController,
                                movementSpeed = catCompanionSpeed,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        DrawNowPlayingOverlay()

        ReplayOverlay(
            replay = replay,
            story = replayStory,
            onStoryChange = { replayStory = it },
            shareVisible = showReplayShare,
            onShareVisibleChange = { showReplayShare = it },
            sharePage = replaySharePage,
            onSharePageChange = { replaySharePage = it },
            accountName = account?.name.orEmpty(),
            controller = controller,
        )

        @Composable
        fun DrawTrackMenuOverlay() {
            Isolated {
                HeldContextMenu(
                    item = songActions,
                    held = songMenuOrigin,
                    hazeState = hazeState,
                    onDismiss = { songActions = null },
                    onPreviewClick = { song ->
                        songActions = null
                        val knownAlbumId = song.albumId
                        if (knownAlbumId != null) {
                            viewModel.openDetail(knownAlbumId, song.albumName ?: song.title, song.artist, song.thumbnailUrl, BrowseType.ALBUM)
                        } else if (song.localUri == null && song.videoId.isNotBlank()) {
                            scope.launch {
                                val links = YtMusicRepository.trackLinks(song.videoId).getOrNull()
                                val resolvedAlbumId = links?.albumId
                                if (resolvedAlbumId != null) {
                                    viewModel.openDetail(
                                        resolvedAlbumId,
                                        song.albumName ?: links.albumName ?: song.title,
                                        song.artist,
                                        song.thumbnailUrl,
                                        BrowseType.ALBUM,
                                    )
                                }
                            }
                        }
                    },
                ) { song ->
                    songMenuBody(song)
                }
                LaunchedEffect(playerRaised) {
                    if (!playerRaised && menuFromPlayer) songActions = null
                }
                IosMenuPopover(
                    item = songActions?.takeIf { songMenuOrigin == null && !(menuFromPlayer && playerRaised) },
                    anchor = songMenuAnchor,
                    onDismiss = { songActions = null },
                    backdrop = pageBackdrop,
                    hazeState = hazeState,
                ) { song ->
                    songMenuBody(song)
                }
                LaunchedEffect(songActions == null) {
                    if (songActions == null) {
                        songMenuOrigin = null
                        songMenuAnchor = null
                        menuFromHistory = false
                    }
                }
            }
        }
        DrawTrackMenuOverlay()

        // Run the original ANeko motion engine as a non-blocking overlay. The
        // Activity dispatch relay observes raw touch targets without consuming
        // app gestures; consumed Compose controls are excluded from chasing.
        if (catCompanionEnabled && appForeground && !showCatCompanionIntro && !playerPanelOpen) {
            MainPagePixelCatOverlay(
                controller = catController,
                movementSpeed = catCompanionSpeed,
                modifier = Modifier.fillMaxSize(),
            )
        }

        @Composable
        fun DrawRemainingDialogs() {
            songInfoTarget?.let { info ->
                com.music.audify.ui.components.SongInfoDialog(info, backdrop = songInfoBackdrop) {
                    songInfoTarget = null
                }
            }

            if (playlistTarget != null || playlistTargetSongs != null || creatingPlaylist) {
                val target = playlistTarget
                val targetSongs = playlistTargetSongs ?: listOfNotNull(target)
                val batchSelection = playlistTargetSongs != null
                val dismiss = {
                    playlistTarget = null
                    playlistTargetSongs = null
                    creatingPlaylist = false
                }
                val localChoices = remember(localPlaylists) {
                    localPlaylists.map { lp ->
                        UserPlaylist(
                            playlistId = lp.id,
                            title = lp.title,
                            subtitle = resources.getQuantityString(
                                R.plurals.song_count_plural,
                                lp.songs.size,
                                lp.songs.size,
                            ),
                            thumbnailUrl = lp.coverUrl ?: lp.songs.firstNotNullOfOrNull { it.thumbnailUrl },
                        )
                    }
                }
                PlaylistPickerSheet(
                    playlists = playlists + localChoices,
                    loading = playlistsLoading,
                    song = target,
                    songs = targetSongs,
                    selectionCount = if (batchSelection) targetSongs.size else 0,
                    startCreating = targetSongs.isEmpty(),
                    onDismiss = dismiss,
                    onAdd = { picked ->
                        if (targetSongs.isNotEmpty()) {
                            val report = { added: Int, alreadyThere: Int, failed: Int ->
                                showQueueNotice(
                                    when {
                                        targetSongs.size == 1 && added > 0 && failed == 0 -> songAddedToPlaylistMessage
                                        targetSongs.size == 1 && added == 0 && alreadyThere > 0 && failed == 0 -> songAlreadyInPlaylistMessage
                                        targetSongs.size == 1 && added == 0 -> failedMessage
                                        else -> resources.getString(
                                            R.string.bulk_playlist_add_summary,
                                            added,
                                            alreadyThere,
                                            failed,
                                        )
                                    },
                                )
                            }
                            if (targetSongs.size == 1 && !batchSelection) {
                                viewModel.addToPlaylists(picked, targetSongs.single(), report)
                            } else {
                                viewModel.addSongsToPlaylists(picked, targetSongs, report)
                            }
                        }
                    },
                    onCreate = { title, privacy, cover ->
                        viewModel.createPlaylist(
                            title = title,
                            privacy = privacy,
                            songs = targetSongs,
                            cover = cover,
                            onFailed = { failure ->
                                Toast.makeText(context, failure.message ?: "Could not create playlist", Toast.LENGTH_LONG).show()
                            },
                            onCreated = { created ->
                                catController.onPlaylistCreated(created.title)
                                if (created.playlistId.startsWith("sp_local_")) {
                                    Toast.makeText(context, "Playlist saved on this device. Sign in to sync it to YouTube Music.", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "Playlist created in YouTube Music.", Toast.LENGTH_SHORT).show()
                                }
                                viewModel.openDetail(
                                    created.browseId,
                                    created.title,
                                    created.subtitle,
                                    created.thumbnailUrl,
                                    BrowseType.PLAYLIST,
                                )
                                if (targetSongs.isEmpty()) {
                                    addSongsPlaylist = created
                                }
                            },
                        )
                    },
                )
            }
            if (offlinePlaylistTarget != null || offlinePlaylistTargetSongs != null || creatingOfflinePlaylist) {
                val target = offlinePlaylistTarget
                val targetSongs = offlinePlaylistTargetSongs ?: listOfNotNull(target)
                val dismiss = {
                    offlinePlaylistTarget = null
                    offlinePlaylistTargetSongs = null
                    creatingOfflinePlaylist = false
                }
                val choices = remember(offlinePlaylists) {
                    offlinePlaylists.map { playlist ->
                        UserPlaylist(
                            playlistId = playlist.id,
                            title = playlist.title,
                            subtitle = resources.getQuantityString(
                                R.plurals.song_count_plural,
                                playlist.songs.size,
                                playlist.songs.size,
                            ),
                            thumbnailUrl = playlist.songs.firstNotNullOfOrNull { it.thumbnailUrl }
                                .takeUnless { playlist.isLiked },
                        )
                    }
                }
                PlaylistPickerSheet(
                    playlists = choices,
                    loading = false,
                    song = target,
                    songs = targetSongs,
                    startCreating = targetSongs.isEmpty(),
                    offline = true,
                    onDismiss = dismiss,
                    onAdd = { picked ->
                        if (targetSongs.isNotEmpty()) {
                            val result = OfflinePlaylists.add(picked.mapTo(HashSet()) { it.playlistId }, targetSongs)
                            showQueueNotice(
                                when {
                                    result.added > 1 -> resources.getQuantityString(
                                        R.plurals.added_to_playlists_notice, result.added, result.added,
                                    )
                                    result.added == 1 -> songAddedToPlaylistMessage
                                    result.alreadyThere > 0 -> songAlreadyInPlaylistMessage
                                    else -> failedMessage
                                },
                            )
                        }
                    },
                    onCreate = { title, _, _ ->
                        OfflinePlaylists.create(title, targetSongs)
                        if (targetSongs.size == 1) showQueueNotice(songAddedToPlaylistMessage)
                        else if (targetSongs.size > 1) showQueueNotice(resources.getString(R.string.bulk_playlist_add_summary, targetSongs.size, 0, 0))
                    },
                )
            }

            val plAddTypeahead by viewModel.typeaheadResults.collectAsStateWithLifecycle()
            var plAddSuggestions by remember { mutableStateOf<List<Song>?>(null) }
            var plAddPrevFilter by remember { mutableStateOf<SearchFilter?>(null) }
            val plAddOpen = addSongsPlaylist != null
            val closeAddSongs: () -> Unit = {
                if (addSongsPlaylist != null) {
                    addSongsPlaylist = null
                    viewModel.onQueryChange("")
                    plAddPrevFilter?.let { viewModel.onFilterChange(it) }
                    plAddPrevFilter = null
                }
            }
            LaunchedEffect(plAddOpen) {
                if (!plAddOpen) return@LaunchedEffect
                viewModel.onQueryChange("")
                plAddPrevFilter = filter
                viewModel.onFilterChange(SearchFilter.ALL)
                plAddSuggestions = null
                val seed = player.song
                if (seed == null) {
                    plAddSuggestions = emptyList()
                    return@LaunchedEffect
                }
                loadAutoplayTracks(existing = player.queue, seedSong = seed, limit = 8)
                    .onSuccess { plAddSuggestions = it }
                    .onFailure { plAddSuggestions = emptyList() }
            }
            AddSongsDialog(
                open = plAddOpen,
                title = stringResource(R.string.add_songs_to_playlist),
                query = query,
                onQueryChange = viewModel::onQueryChange,
                onSubmit = viewModel::submitSearch,
                results = results,
                typeahead = plAddTypeahead,
                suggestions = plAddSuggestions,
                filter = filter,
                onFilterChange = viewModel::onFilterChange,
                onLiveSearch = viewModel::searchQuiet,
                backdrop = null,
                hazeState = hazeState,
                onAdd = { song ->
                    addSongsPlaylist?.let { pl ->
                        viewModel.addToPlaylists(listOf(pl), song) { added, alreadyThere, failed ->
                            if (added == 0 && alreadyThere == 0 && failed > 0) {
                                showQueueNotice(failedMessage)
                            }
                        }
                    }
                },
                onDismiss = closeAddSongs,
            )

            if (showSpotifyImportDialog) {
                BackHandler { showSpotifyImportDialog = false }
                SpotifyImportAlert(
                    hazeState = hazeState,
                    signedIn = signedIn,
                    onMergeIntoLocal = { playlistId, songs ->
                        scope.launch {
                            val added = com.music.audify.data.spotify.LocalPlaylistStore.addSongs(playlistId, songs)
                            showQueueNotice("Added $added tracks to the local playlist")
                        }
                    },
                    onImported = { title, privacy, songs ->
                        viewModel.createPlaylistWithVideoIds(
                            title,
                            privacy,
                            songs.map { it.videoId },
                            songs,
                            onResult = { browseId, pTitle, savedLocally ->
                                showQueueNotice(
                                    (if (savedLocally && signedIn) spotifyImportLocalFallbackTemplate else spotifyImportDoneTemplate)
                                        .replace("%1\$s", pTitle),
                                )
                                browseId?.let { id ->
                                    viewModel.openDetail(id, pTitle, "${songs.size} songs", songs.firstOrNull()?.thumbnailUrl)
                                }
                            },
                        )
                    },
                    onDismiss = { showSpotifyImportDialog = false },
                )
            }

            val browseMenuBody: @Composable (BrowseTarget) -> Unit = { target ->
                val smartDefinition = target.browseId
                    ?.let { id ->
                        when {
                            id.startsWith(SMART_PLAYLIST_BROWSE_PREFIX) -> id.removePrefix(SMART_PLAYLIST_BROWSE_PREFIX)
                            id.startsWith("local:playlist:smart_") -> id.removePrefix("local:playlist:smart_")
                            else -> null
                        }
                    }
                    ?.let { id -> smartPlaylistDefinitions.firstOrNull { it.id == id } }
                val act: ((List<Song>) -> Unit) -> () -> Unit = { action ->
                    {
                        browseActions = null
                        withBrowseSongs(target, action)
                    }
                }
                LaunchedEffect(target.browseId) {
                    if (smartDefinition == null && target.browseId?.startsWith(SPOTIFY_PAGE_PREFIX) != true) {
                        viewModel.resolvePlaylistOwnership(target.browseId)
                    }
                }
                val ownedPlaylists by viewModel.playlistOwned.collectAsStateWithLifecycle()
                val playlist = target.browseId
                    ?.takeIf { signedIn && ownedPlaylists[it] == true }
                    ?.let { id -> playlists.firstOrNull { it.browseId == id } }
                val remote = target.browseId?.let {
                    !it.startsWith("local:") && !it.startsWith(SMART_PLAYLIST_BROWSE_PREFIX)
                } == true
                val downloadable = remote || target.browseId?.let {
                    it.startsWith("local:playlist:sp_local_") || it.startsWith("local:playlist:smart_") ||
                        it.startsWith(SMART_PLAYLIST_BROWSE_PREFIX)
                } == true
                val pinnedPlaylists by AppSettings.pinnedPlaylists.collectAsStateWithLifecycle()
                val pinnableId = target.browseId?.takeIf { id ->
                    target.type == BrowseType.PLAYLIST &&
                        !id.startsWith(OfflinePlaylists.PREFIX) && !id.startsWith(LocalGroups.PREFIX)
                }
                val offlineEditable = OfflinePlaylists.get(target.browseId)?.takeUnless { it.isLiked }
                val localEditable = target.browseId?.let { id ->
                    localPlaylists.firstOrNull { it.browseId == id }
                        ?.takeUnless { it.id.startsWith("smart_") }
                }
                BrowseActionsMenu(
                    target = target.copy(
                        playlist = playlist ?: offlineEditable?.let {
                            UserPlaylist(playlistId = it.id, title = it.title, subtitle = "", thumbnailUrl = null)
                        } ?: localEditable?.let {
                            UserPlaylist(
                                playlistId = it.id,
                                title = it.title,
                                subtitle = "",
                                thumbnailUrl = it.coverUrl ?: it.songs.firstNotNullOfOrNull { s -> s.thumbnailUrl },
                            )
                        } ?: smartDefinition?.let {
                            UserPlaylist(
                                playlistId = target.browseId.orEmpty(),
                                title = it.title,
                                subtitle = "Smart Playlist · ${target.songs.size} tracks",
                                thumbnailUrl = target.thumbnailUrl,
                            )
                        },
                    ),
                    onRenameInSheet = {
                        browseRenameInSheet = true
                        browseMenuOrigin = null
                    },
                    startRenaming = browseRenameInSheet,
                    onPlayNext = act(playSongsNext),
                    onAddToQueue = act(addSongsToQueue),
                    onPlay = act { songs -> play(songs, 0) }.takeIf { target.fromCard },
                    onShuffle = act { songs ->
                        QueueShuffle.enableForNextQueue()
                        play(songs, songs.indices.random())
                    }.takeIf { target.fromCard },
                    onOpen = target.browseId
                        ?.takeIf { target.fromCard }
                        ?.let { id ->
                            {
                                browseActions = null
                                if (id.startsWith(SMART_PLAYLIST_BROWSE_PREFIX)) {
                                    val definitionId = id.removePrefix(SMART_PLAYLIST_BROWSE_PREFIX)
                                    val local = localPlaylists.firstOrNull { it.id == "smart_$definitionId" }
                                    viewModel.openDetail(
                                        browseId = local?.browseId ?: "local:playlist:smart_$definitionId",
                                        title = local?.title ?: target.title,
                                        subtitle = local?.let { "${it.songs.size} songs" } ?: target.subtitle,
                                        thumbnailUrl = local?.coverUrl ?: target.thumbnailUrl,
                                        type = BrowseType.PLAYLIST,
                                    )
                                } else {
                                    viewModel.openDetail(
                                        browseId = id,
                                        title = target.title,
                                        subtitle = target.subtitle,
                                        thumbnailUrl = target.thumbnailUrl,
                                        type = target.type,
                                    )
                                }
                            }
                        },
                    onDownloadAll = act { songs ->
                        startDownload(
                            songs,
                            target.browseId
                                ?.takeIf { target.type != BrowseType.ARTIST }
                                ?.let { id ->
                                    DownloadTarget(
                                        id = id,
                                        title = target.title,
                                        subtitle = target.subtitle,
                                        thumbnailUrl = target.thumbnailUrl,
                                        playlist = target.type == BrowseType.PLAYLIST,
                                    )
                                },
                        )
                    }.takeIf { downloadable },
                    onShare = target.browseId
                        ?.takeIf { remote && (target.type == BrowseType.ALBUM || target.type == BrowseType.PLAYLIST) }
                        ?.let { id ->
                            {
                                val url = if (id.startsWith(SPOTIFY_PAGE_PREFIX)) {
                                    "https://open.spotify.com/playlist/${id.removePrefix(SPOTIFY_PAGE_PREFIX)}"
                                } else if (id.startsWith(com.music.audify.data.spotify.SPOTIFY_ALBUM_PREFIX)) {
                                    "https://open.spotify.com/album/${id.removePrefix(com.music.audify.data.spotify.SPOTIFY_ALBUM_PREFIX)}"
                                } else if (target.type == BrowseType.PLAYLIST) {
                                    "https://music.youtube.com/playlist?list=${id.removePrefix("VL")}"
                                } else {
                                    "https://music.youtube.com/browse/$id"
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, url)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, target.title))
                                browseActions = null
                            }
                        },
                    isPinned = pinnableId != null && pinnableId in pinnedPlaylists,
                    onHideFromHome = target.browseId?.takeIf { id ->
                        target.type == BrowseType.PLAYLIST && id == homeHideCandidateId
                    }?.let { id ->
                        {
                            AppSettings.hideHomePlaylist(id, target.title, target.subtitle, target.thumbnailUrl)
                            homeHideCandidateId = null
                            browseActions = null
                        }
                    },
                    onTogglePin = pinnableId?.let { id ->
                        {
                            val wasPinned = id in pinnedPlaylists
                            // A card is kept for every pin, not only Spotify ones: a
                            // pinned playlist that no loaded shelf holds (opened from
                            // search or a link) still has to appear in the pinned area
                            // of the Library tab.
                            val nowPinned = AppSettings.togglePinnedPlaylist(
                                id,
                                if (wasPinned) {
                                    null
                                } else {
                                    AppSettings.PinnedCard(target.title, target.subtitle, target.thumbnailUrl)
                                },
                            )
                            val message = when {
                                nowPinned && !wasPinned -> playlistPinnedMessage
                                !nowPinned && wasPinned -> playlistUnpinnedMessage
                                !nowPinned -> pinnedPlaylistLimitTemplate.replace(
                                    "%1\$d",
                                    AppSettings.MAX_PINNED_PLAYLISTS.toString(),
                                )
                                else -> null
                            }
                            message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                            browseActions = null
                        }
                    },
                    onRename = playlist?.let { p ->
                        { name: String ->
                            browseActions = null
                            viewModel.renamePlaylist(p, name)
                        }
                    } ?: offlineEditable?.let { p ->
                        { name: String ->
                            browseActions = null
                            OfflinePlaylists.rename(p.browseId, name)
                            viewModel.retitleDetail(p.browseId, name.trim())
                        }
                    } ?: localEditable?.let { p ->
                        { name: String ->
                            browseActions = null
                            scope.launch {
                                com.music.audify.data.spotify.LocalPlaylistStore.renamePlaylist(p.browseId, name.trim())
                                viewModel.retitleDetail(p.browseId, name.trim())
                            }
                        }
                    } ?: smartDefinition?.let { definition ->
                        { name: String ->
                            browseActions = null
                            com.music.audify.data.playlist.SmartPlaylistStore.save(definition.copy(title = name.trim()))
                            scope.launch {
                                com.music.audify.data.spotify.LocalPlaylistStore.renamePlaylist("smart_${definition.id}", name.trim())
                                viewModel.retitleDetail("local:playlist:smart_${definition.id}", name.trim())
                            }
                        }
                    },
                    onChangeCover = playlist?.let { p ->
                        { uri: android.net.Uri? -> viewModel.setPlaylistCover(p, uri) }
                    } ?: localEditable?.let { p ->
                        { uri: android.net.Uri? -> viewModel.setLocalPlaylistCover(p.browseId, uri) }
                    } ?: smartDefinition?.let { definition ->
                        { uri: android.net.Uri? ->
                            viewModel.setLocalPlaylistCover("local:playlist:smart_${definition.id}", uri)
                        }
                    },
                    onReorder = playlist?.let { p ->
                        {
                            browseActions = null
                            if (detail?.browseId != p.browseId) {
                                viewModel.openDetail(
                                    browseId = p.browseId,
                                    title = p.title,
                                    subtitle = p.subtitle,
                                    thumbnailUrl = p.thumbnailUrl,
                                    type = BrowseType.PLAYLIST,
                                )
                            }
                            detailSearching = false
                            reorderTarget = p
                            reorderEntries = UiState.Loading
                            reorderSaving = false
                            viewModel.loadPlaylistEntries(p) { result ->
                                if (reorderTarget != p) return@loadPlaylistEntries
                                reorderEntries = result.fold(
                                    onSuccess = { UiState.Success(it) },
                                    onFailure = { UiState.Error(failedMessage) },
                                )
                            }
                        }
                    },
                    onDelete = playlist?.let { p ->
                        {
                            browseActions = null
                            viewModel.deletePlaylist(p)
                        }
                    } ?: offlineEditable?.let { p ->
                        {
                            browseActions = null
                            if (detail?.browseId == p.browseId) viewModel.closeDetail()
                            OfflinePlaylists.delete(p.browseId)
                        }
                    } ?: localEditable?.let { p ->
                        {
                            browseActions = null
                            if (detail?.browseId == p.browseId) viewModel.closeDetail()
                            com.music.audify.data.PlaylistCovers.remove(context, p.browseId)
                            if (p.browseId in pinnedPlaylists) AppSettings.togglePinnedPlaylist(p.browseId)
                            scope.launch {
                                com.music.audify.data.spotify.LocalPlaylistStore.deletePlaylist(p.browseId)
                            }
                        }
                    } ?: smartDefinition?.let { definition ->
                        {
                            browseActions = null
                            val localId = "local:playlist:smart_${definition.id}"
                            if (detail?.browseId == localId) viewModel.closeDetail()
                            target.browseId.takeIf { it in pinnedPlaylists }?.let(AppSettings::togglePinnedPlaylist)
                            com.music.audify.data.playlist.SmartPlaylistStore.delete(definition.id)
                            scope.launch {
                                com.music.audify.data.spotify.LocalPlaylistStore.deletePlaylist(localId)
                            }
                        }
                    },
                    onDeleteDownload = target.downloadId?.let { id ->
                        {
                            browseActions = null
                            scope.launch { Downloads.deleteCollection(context, id) }
                        }
                    },
                )
            }

            Isolated {
                browseActions?.takeIf { browseRenameInSheet }?.let { target ->
                    ModalBottomSheet(
                        onDismissRequest = { browseActions = null },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        containerColor = MaterialTheme.colorScheme.background,
                    ) {
                        browseMenuBody(target)
                    }
                }
                HeldContextMenu(
                    item = browseActions,
                    held = browseMenuOrigin,
                    hazeState = hazeState,
                    onDismiss = { browseActions = null },
                    onPreviewClick = { target ->
                        val targetId = target.browseId
                        if (targetId != null) startCoverFlightFor(targetId, animate = !reducePlayerMotion)
                        browseActions = null
                        if (targetId != null) {
                            viewModel.openDetail(
                                browseId = targetId,
                                title = target.title,
                                subtitle = target.subtitle,
                                thumbnailUrl = target.thumbnailUrl,
                                type = target.type,
                            )
                        }
                    },
                ) { target ->
                    browseMenuBody(target)
                }
                IosMenuPopover(
                    item = browseActions?.takeIf { browseMenuOrigin == null && !browseRenameInSheet },
                    anchor = browseMenuAnchor,
                    onDismiss = { browseActions = null },
                    backdrop = pageBackdrop,
                    hazeState = hazeState,
                ) { target ->
                    browseMenuBody(target)
                }
                LaunchedEffect(browseActions == null) {
                    if (browseActions == null) {
                        homeHideCandidateId = null
                        browseMenuOrigin = null
                        browseMenuAnchor = null
                        browseRenameInSheet = false
                    }
                }
            }

            webSession?.let { mode ->
                BackHandler { webSession = null }
                var captureRequest by remember(mode) { mutableIntStateOf(0) }
                var captureFailed by remember(mode) { mutableStateOf(false) }
                var pageReady by remember(mode) { mutableStateOf(false) }
                var confirmingProfile by remember(mode) { mutableStateOf(false) }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { webSession = null }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = when (mode) {
                                        WebSessionMode.SIGN_IN -> stringResource(R.string.sign_in_youtube_music)
                                        WebSessionMode.SWITCH_CHANNEL -> stringResource(R.string.choose_profile)
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                if (pageReady) {
                                    Text(
                                        text = if (captureFailed) {
                                            stringResource(R.string.profile_unavailable)
                                        } else {
                                            stringResource(R.string.switch_profile_hint)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                            }
                            if (pageReady) {
                                TextButton(onClick = {
                                    captureFailed = false
                                    confirmingProfile = true
                                    captureRequest++
                                }, enabled = !confirmingProfile) {
                                    Text(
                                        if (confirmingProfile) stringResource(R.string.checking)
                                        else stringResource(R.string.use_this_profile),
                                    )
                                }
                            }
                        }
                        YtMusicLoginScreen(
                            mode = mode,
                            initialCookie = if (mode == WebSessionMode.SWITCH_CHANNEL) {
                                googleAccounts.firstOrNull { it.accountId == activeAccountId }?.cookie
                            } else null,
                            captureRequest = captureRequest,
                            onPageReady = { pageReady = it },
                            onCaptureUnavailable = {
                                confirmingProfile = false
                                captureFailed = true
                            },
                            onCaptured = { session ->
                                viewModel.onWebSession(session, mode) { accepted ->
                                    confirmingProfile = false
                                    if (accepted) {
                                        webSession = null
                                        if (mode == WebSessionMode.SIGN_IN) {
                                            navigator.clear()
                                            selectedTab = TAB_LIBRARY
                                        }
                                    } else {
                                        captureFailed = true
                                    }
                                }
                            },
                        )
                    }
                }
            }

            if (showUpdateDialog && onboardingComplete) {
                updateNotice?.let { update ->
                    UpdateAvailableDialog(
                        version = update.version,
                        notes = update.notes,
                        hazeState = hazeState,
                        onDismiss = { showUpdateDialog = false },
                        onDownload = {
                            if (update.apkUrl != null) {
                                scope.launch { AppUpdateChecker.downloadApk(context) }
                            } else {
                                context.startActivity(Intent(Intent.ACTION_VIEW, update.releaseUrl.toUri()))
                                showUpdateDialog = false
                            }
                        },
                        onCancelDownload = {
                            AppUpdateChecker.cancelDownload()
                        },
                        onInstall = {
                            val ready = AppUpdateChecker.download.value as? AppUpdateChecker.DownloadState.Ready
                            ready?.let { AppUpdateChecker.installApk(context, it.file) }
                        },
                        onOpenReleasePage = {
                            AppUpdateChecker.resetDownload()
                            context.startActivity(Intent(Intent.ACTION_VIEW, update.releaseUrl.toUri()))
                            showUpdateDialog = false
                        },
                    )
                }
            }

            if (showDiscordCommunityInvite) {
                DiscordCommunityInviteDialog(
                    onDismiss = { showDiscordCommunityInvite = false },
                    onJoin = {
                        showDiscordCommunityInvite = false
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, "https://discord.gg/PUQ7BFryK".toUri()))
                        }
                    },
                )
            }

            if (showLyricsSources) {
                BackHandler { showLyricsSources = false }
                LyricsSourcesDialog(
                    hazeState = hazeState,
                    onDismiss = { showLyricsSources = false },
                )
            }

            skipSegmentsTarget?.let { target ->
                SkipSegmentsDialog(
                    trackId = target.videoId,
                    trackTitle = target.title,
                    artistName = target.artist,
                    artworkUrl = target.thumbnailUrl,
                    durationMs = target.durationMillis().takeIf { it > 0L }
                        ?: controller?.takeIf { it.currentMediaItem?.mediaId == target.videoId }
                            ?.duration?.takeIf { it > 0L }
                        ?: 0L,
                    onDismiss = { skipSegmentsTarget = null },
                )
            }

            PopMenuHost(songSortMenuOpen) {
                BackHandler { songSortMenuOpen = false }
                FrostedSortMenu(
                    hazeState = hazeState,
                    selected = songSort,
                    onSelect = { option ->
                        detail?.browseId?.let { AppSettings.setDetailSongSort(it, option) }
                        songSortMenuOpen = false
                    },
                    onFlipDateDirection = {
                        detail?.browseId?.let { browseId ->
                            val next = when (songSort) {
                                SongSort.DATE_ADDED_DESC -> SongSort.DATE_ADDED_ASC
                                SongSort.DATE_ADDED_ASC -> SongSort.DATE_ADDED_DESC
                                else -> SongSort.DATE_ADDED_DESC
                            }
                            AppSettings.setDetailSongSort(browseId, next)
                        }
                    },
                    onDismiss = { songSortMenuOpen = false },
                )
            }

            PopMenuHost(librarySortMenuOpen) {
                BackHandler { librarySortMenuOpen = false }
                FrostedMenuPanel(hazeState = hazeState, onDismiss = { librarySortMenuOpen = false }) {
                    LibrarySort.entries.forEach { option ->
                        FrostedMenuRow(
                            label = option.localizedLabel(),
                            checked = option == librarySort,
                            onClick = {
                                AppSettings.setLibrarySort(option)
                                librarySortMenuOpen = false
                            },
                        )
                    }
                }
            }

            val menuFolder = detail?.browseId?.takeIf { it.isDeviceFolder() }
            PopMenuHost(folderMenuOpen && menuFolder != null) {
                if (menuFolder == null) return@PopMenuHost
                BackHandler { folderMenuOpen = false }
                val downloadsFolder = menuFolder == "local:downloads"
                val viewType = folderViewTypeOf(menuFolder)
                FrostedFolderMenu(
                    hazeState = hazeState,
                    sort = folderSortOf(menuFolder),
                    viewType = viewType,
                    onSort = { option ->
                        if (downloadsFolder) AppSettings.setDownloadedMusicSort(option)
                        else AppSettings.setLocalMusicSort(option)
                        folderMenuOpen = false
                    },
                    onToggleViewType = {
                        val next = if (viewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                        if (downloadsFolder) AppSettings.setDownloadedMusicViewType(next)
                        else AppSettings.setLocalMusicViewType(next)
                        folderMenuOpen = false
                    },
                    onDismiss = { folderMenuOpen = false },
                )
            }

            LaunchedEffect(showAccountSelector) {
                if (!showAccountSelector) accountSelectorLeaving = false
            }
            if (showAccountSelector) {
                BackHandler { showAccountSelector = false }
                AccountProfileSelector(
                    accounts = googleAccounts,
                    activeAccountId = activeAccountId,
                    activeProfileId = activeProfileId,
                    hazeState = hazeState,
                    onSelect = { selected, profile -> viewModel.selectProfile(selected.accountId, profile.profileId) },
                    onAddAccount = {
                        showAccountSelector = false
                        webSession = WebSessionMode.SIGN_IN
                    },
                    onRemoveAccount = { selected ->
                        viewModel.removeAccount(selected.accountId)
                        showAccountSelector = false
                    },
                    onOpenSettings = {
                        showAccountSelector = false
                        navigator.push(AppRoute.Settings)
                    },
                    onDismiss = { showAccountSelector = false },
                    onClosing = { accountSelectorLeaving = true },
                )
            }

            if (showAppLanguage) {
                BackHandler { showAppLanguage = false }
                AppLanguageDialog(
                    hazeState = hazeState,
                    onDismiss = { showAppLanguage = false },
                )
            }

            if (showHomeLayout) {
                BackHandler { showHomeLayout = false }
                val layoutShelves = remember(homeState, hideHomeVideos) {
                    val loaded = (homeState as? UiState.Success)?.data.orEmpty()
                    if (hideHomeVideos) loaded.withoutVideosPreservingQuickPicks() else loaded
                }
                HomeLayoutDialog(
                    hazeState = hazeState,
                    shelves = layoutShelves,
                    libraryShelves = (libraryState as? UiState.Success)?.data?.shelves.orEmpty(),
                    onDismiss = { showHomeLayout = false },
                )
            }

            if (showTranslationLanguage) {
                BackHandler { showTranslationLanguage = false }
                TranslationLanguageDialog(
                    hazeState = hazeState,
                    onDismiss = { showTranslationLanguage = false },
                )
            }

            if (showListenBrainzLogin) {
                ListenBrainzLoginDialog(
                    hazeState = hazeState,
                    onSave = { token ->
                        AppSettings.setListenBrainzToken(token.trim())
                        showListenBrainzLogin = false
                    },
                    onDismiss = { showListenBrainzLogin = false },
                )
            }

            if (showLastfmLogin) {
                var usernameInput by remember { mutableStateOf("") }
                var passwordInput by remember { mutableStateOf("") }
                var lastfmError by remember { mutableStateOf<String?>(null) }
                var lastfmLoading by remember { mutableStateOf(false) }
                LastfmLoginAlert(
                    hazeState = hazeState,
                    usernameInput = usernameInput,
                    onUsernameInputChange = { usernameInput = it },
                    passwordInput = passwordInput,
                    onPasswordInputChange = { passwordInput = it },
                    error = lastfmError,
                    loading = lastfmLoading,
                    onSignIn = {
                        lastfmLoading = true
                        lastfmError = null
                        scope.launch {
                            try {
                                LastFM.initialize(
                                    apiKey = AppSettings.lastfmApiKey.value,
                                    secret = AppSettings.lastfmSecret.value,
                                )
                                LastFM.getMobileSession(usernameInput.trim(), passwordInput)
                                    .onSuccess { auth ->
                                        AppSettings.setLastfmSessionKey(auth.session.key)
                                        AppSettings.setLastfmUsername(auth.session.name)
                                        AppSettings.setLastfmEnabled(true)
                                        showLastfmLogin = false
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
                    onDismiss = { if (!lastfmLoading) showLastfmLogin = false },
                )
            }

            if (showWebDavEditor) {
                BackHandler { showWebDavEditor = false }
                WebDavEditorDialog(hazeState) { showWebDavEditor = false }
            }

            if (showSmbEditor) {
                BackHandler { showSmbEditor = false }
                SmbEditorDialog(hazeState) { showSmbEditor = false }
            }

            WebDavUploadConflictDialog(hazeState)

            if (showSpotifyLogin) {
                BackHandler { showSpotifyLogin = false }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { showSpotifyLogin = false }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            Text(
                                stringResource(R.string.spotify_sign_in),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        SpotifyLoginScreen(
                            modifier = Modifier.navigationBarsPadding(),
                            onConnected = { token ->
                                AppSettings.setSpotifySpdcToken(token)
                                showSpotifyLogin = false
                                // The login cookie is the Canvas credential source.
                                // Mint the web-player bearer now so Canvas is ready
                                // immediately; accessToken() refreshes it on expiry.
                                scope.launch { SpotifyToken.accessToken() }
                            },
                        )
                    }
                }
            }

            if (showSampleDiscovery) {
                BackHandler { showSampleDiscovery = false }
                SampleDiscoverySheet(
                    songs = (sampleHistory + sampleFavorites).distinctBy { it.videoId },
                    onPlay = { song ->
                        showSampleDiscovery = false
                        playFrom(
                            listOf(song),
                            0,
                            QueueSource("Music Samples", PlaybackSourceType.BROWSE, "local:samples"),
                        )
                    },
                    onDismiss = { showSampleDiscovery = false },
                )
            }

            if (showDataUsage) {
                BackHandler { showDataUsage = false }
                NetworkUsageSheet(onDismiss = { showDataUsage = false })
            }

            discordDialog?.let { which ->
                DiscordDialogHost(
                    which = which,
                    hazeState = hazeState,
                    onDismiss = { discordDialog = null },
                )
            }

            if (editingPartyServer) {
                PartyServerEditor(
                    hazeState = hazeState,
                    onDismiss = { editingPartyServer = false },
                )
            }

            if (editingSignatureApi) {
                SignatureApiEditor(
                    hazeState = hazeState,
                    onDismiss = { editingSignatureApi = false },
                )
            }

            editingSource?.let { config ->
                SourceEditorAlert(
                    hazeState = hazeState,
                    config = config,
                    onDismiss = { editingSource = null },
                    onSaved = { editingSource = null },
                    onDelete = {
                        SourceRegistry.remove(config.id)
                        editingSource = null
                    },
                    scope = scope,
                )
            }

            if (confirmJioSaavn) {
                ConfirmationAlert(
                    hazeState = hazeState,
                    title = stringResource(R.string.enable_jiosaavn),
                    description = stringResource(R.string.jiosaavn_mismatch_warning),
                    confirmLabel = stringResource(R.string.enable_anyway),
                    onConfirm = {
                        SourceRegistry.configs.value
                            .firstOrNull { it.kind == SourceKind.JIOSAAVN }
                            ?.let { SourceRegistry.setEnabled(it.id, true) }
                        confirmJioSaavn = false
                    },
                    onDismiss = { confirmJioSaavn = false },
                )
            }

            confirmBitPerfect?.let { mode ->
                ConfirmationAlert(
                    hazeState = hazeState,
                    title = stringResource(R.string.bit_perfect_confirm_title),
                    description = stringResource(R.string.bit_perfect_confirm_message),
                    confirmLabel = stringResource(R.string.enable),
                    onConfirm = {
                        AppSettings.setBitPerfectMode(mode)
                        confirmBitPerfect = null
                    },
                    onDismiss = { confirmBitPerfect = null },
                )
            }

            if (confirmFixedVolume) {
                ConfirmationAlert(
                    hazeState = hazeState,
                    title = stringResource(R.string.usb_allow_fixed_volume_confirm_title),
                    description = stringResource(R.string.usb_allow_fixed_volume_confirm_message),
                    confirmLabel = stringResource(R.string.enable),
                    onConfirm = {
                        AppSettings.setUsbAllowFixedVolume(true)
                        confirmFixedVolume = false
                    },
                    onDismiss = { confirmFixedVolume = false },
                )
            }

            DacVolumeHud(hazeState)

            blockedAddonSong?.let { song ->
                AddonBlockedAlert(
                    hazeState = hazeState,
                    song = song,
                    onDismiss = { blockedAddonSong = null },
                )
            }

            addonLeftOutOfDownload?.let { (addon, why) ->
                val appBackdrop = LocalAppBackdrop.current
                val alertBackdrop = if (playerRaised && !reduceDynamicBlur) {
                    if (playerLiveCanvas) livePlayerBackdrop else playerBackdrop
                } else {
                    appBackdrop
                }
                LaunchedEffect(Unit) {
                    if (playerRaised && !reduceDynamicBlur && !playerLiveCanvas && !playerBackdrop.hasStill) {
                        playerBackdrop.capture()
                    }
                }
                CompositionLocalProvider(LocalAppBackdrop provides alertBackdrop) {
                    InfoAlert(
                        hazeState = hazeState,
                        title = stringResource(R.string.download_addon_left_out_title, addon),
                        description = when (why) {
                            SourceRegistry.DownloadExclusion.DOWNLOADS_NOT_ALLOWED ->
                                stringResource(R.string.download_addon_not_allowed, addon)
                            SourceRegistry.DownloadExclusion.NEEDS_LOSSLESS_OUTPUT ->
                                stringResource(R.string.download_addon_needs_lossless_output, addon)
                        },
                        onDismiss = { addonLeftOutOfDownload = null },
                        inOwnWindow = playerRaised || songActions != null || browseActions != null,
                    )
                }
            }
        }
        DrawRemainingDialogs()
        if (showCatCompanionIntro) {
            PixelCatWelcomeDialog(onDismiss = { showCatCompanionIntro = false })
        }
        if (showChristmasGreeting) {
            ChristmasGreetingDialog(
                onDismiss = {
                    val year = java.time.LocalDate.now().year
                    context.getSharedPreferences("seasonal_announcements", android.content.Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean("christmas_${year}_dismissed", true)
                        .apply()
                    showChristmasGreeting = false
                },
            )
        }
        if (showNewYearGreeting) {
            NewYearGreetingDialog(
                onDismiss = {
                    val year = java.time.LocalDate.now().year
                    context.getSharedPreferences("seasonal_announcements", android.content.Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean("new_year_${year}_dismissed", true)
                        .apply()
                    showNewYearGreeting = false
                },
            )
        }
        if (showStudyBreakNotice) {
            StudyBreakNoticeDialog(onDismiss = {
                showStudyBreakNotice = false
            })
        }
    }
}

@Composable
private fun PixelCatWelcomeDialog(onDismiss: () -> Unit) {
    GlassAlertDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PixelCatSprite(
                pose = PixelCatPose.PAW_WAVE,
                size = 76.dp,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Your little music companion",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "Neko wanders around Audify. In the main player, it joins the progress bar, reacts to playback and can be petted without covering your controls.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            NekoInstructionRow("DRAG", "Pick Neko up and move it anywhere on the screen.")
            Spacer(Modifier.height(12.dp))
            NekoInstructionRow("TOUCH", "Tap to pet, double-tap for a little dance.")
            Spacer(Modifier.height(12.dp))
            NekoInstructionRow("SLEEP", "Press and hold to let Neko rest. Hold again to wake it.")
            Spacer(Modifier.height(14.dp))
            Text(
                text = "You can switch Neko off anytime in Settings → Appearance.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        AlertRule()
        AlertAction(label = "Let's go", emphasised = true, onClick = onDismiss)
    }
}

@Composable
private fun ChristmasGreetingDialog(onDismiss: () -> Unit) {
    GlassAlertDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "✦  ❄  🎄  ❄  ✦",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Merry Christmas!",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Wishing you and your loved ones a Christmas full of warmth, laughter, and little moments worth remembering. We hope Santa has you safely on the nice list this year — and if not, there's always next Christmas.\n\nThank you for being part of Audify. Here's to more music, more memories, and a wonderful year ahead.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "WITH LOVE FROM THE AUDIFY TEAM",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        AlertRule()
        AlertAction(label = "Enjoy the music", emphasised = true, onClick = onDismiss)
    }
}

@Composable
private fun NewYearGreetingDialog(onDismiss: () -> Unit) {
    GlassAlertDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "✦",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Box(
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 4.dp)
                    .size(58.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "🎆",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Happy New Year!",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "A fresh year, a fresh playlist, and plenty of new memories. Thank you for making Audify part of your days. Here's to discovering great music, sharing more moments, and making every beat count in the year ahead.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "WITH BEST WISHES FROM THE AUDIFY TEAM",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        AlertRule()
        AlertAction(label = "Let's make it a great year", emphasised = true, onClick = onDismiss)
    }
}

@Composable
private fun StudyBreakNoticeDialog(onDismiss: () -> Unit) {
    GlassAlertDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "📚",
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "NOTICE",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "A little pause. I'll be back soon.",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "I've got exams coming up, so I'll be taking a short break from development to focus on them. During this time, updates, issue fixes and replies may take a little longer than usual.\n\nThank you for your patience, support and for being part of the Audify community. See you very soon!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = "THANK YOU FOR BEING PART OF AUDIFY",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        AlertRule()
        AlertAction(label = "Got it", emphasised = true, onClick = onDismiss)
    }
}

@Composable
private fun NekoInstructionRow(label: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(66.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = description,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReplayOverlay(
    replay: com.music.audify.ui.replay.ReplayState,
    story: com.music.audify.ui.replay.ReplayStoryPage?,
    onStoryChange: (com.music.audify.ui.replay.ReplayStoryPage?) -> Unit,
    shareVisible: Boolean,
    onShareVisibleChange: (Boolean) -> Unit,
    sharePage: com.music.audify.ui.replay.ReplayStoryPage?,
    onSharePageChange: (com.music.audify.ui.replay.ReplayStoryPage?) -> Unit,
    accountName: String,
    controller: androidx.media3.session.MediaController?,
) {
    story?.let { start ->
        replay.summary?.takeUnless { it.isEmpty }?.let { summary ->
            ReplayStories(
                summary = summary,
                start = start,
                onClose = { onStoryChange(null) },
                onShare = { card ->
                    onSharePageChange(card)
                    onShareVisibleChange(true)
                },
                paused = shareVisible,
                mainPlayer = controller,
            )
        }
    }

    if (shareVisible) {
        replay.summary?.takeUnless { it.isEmpty }?.let { summary ->
            ModalBottomSheet(
                onDismissRequest = { onShareVisibleChange(false) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.colorScheme.background,
            ) {
                ReplayShareSheet(
                    summary = summary,
                    holder = accountName,
                    memberSince = replay.memberSince,
                    page = sharePage,
                    onDismiss = { onShareVisibleChange(false) },
                )
            }
        }
    }
}

private val explainedDownloadExclusions = java.util.Collections.synchronizedSet(mutableSetOf<String>())
private val OnboardingDismissEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Composable
private fun WebDavUploadConflictDialog(hazeState: HazeState) {
    val conflict by com.music.audify.data.webdav.WebDavUploads.conflict.collectAsStateWithLifecycle()
    conflict?.let { request ->
        var applyToAll by remember(request) { mutableStateOf(false) }
        val answer: (com.music.audify.data.webdav.WebDavUploads.Choice) -> Unit = { choice ->
            request.answer.complete(
                com.music.audify.data.webdav.WebDavUploads.Resolution(choice, applyToAll),
            )
        }
        BackHandler { answer(com.music.audify.data.webdav.WebDavUploads.Choice.SKIP) }
        WebDavConflictAlert(
            hazeState = hazeState,
            fileName = request.fileName,
            showApplyToAll = request.remaining > 0,
            applyToAll = applyToAll,
            onApplyToAllChange = { applyToAll = it },
            onOverwrite = { answer(com.music.audify.data.webdav.WebDavUploads.Choice.OVERWRITE) },
            onKeepBoth = { answer(com.music.audify.data.webdav.WebDavUploads.Choice.KEEP_BOTH) },
            onSkip = { answer(com.music.audify.data.webdav.WebDavUploads.Choice.SKIP) },
            onDismiss = { answer(com.music.audify.data.webdav.WebDavUploads.Choice.SKIP) },
        )
    }
}

@Composable
private fun WebDavEditorDialog(hazeState: HazeState, onDismiss: () -> Unit) {
    val url by AppSettings.webdavUrl.collectAsStateWithLifecycle()
    val username by AppSettings.webdavUsername.collectAsStateWithLifecycle()
    val password by AppSettings.webdavPassword.collectAsStateWithLifecycle()
    ServerEditorHost(
        hazeState = hazeState,
        title = stringResource(R.string.webdav),
        description = stringResource(R.string.webdav_description),
        fields = listOf(
            FieldConfig(
                initial = url,
                placeholder = stringResource(R.string.smb_server_hint),
                keyboardType = KeyboardType.Uri,
            ),
            FieldConfig(
                initial = username,
                placeholder = stringResource(R.string.username),
            ),
            FieldConfig(
                initial = password,
                placeholder = stringResource(R.string.password),
                keyboardType = KeyboardType.Password,
                isPassword = true,
            ),
        ),
        canSubmit = { it[0].isNotBlank() },
        testFailedRes = R.string.webdav_test_failed,
        onTest = { (serverUrl, user, pass) ->
            com.music.audify.data.webdav.WebDavRepository.testConnection(
                serverUrl.trim(),
                user.trim(),
                pass,
            )
        },
        onSave = { (serverUrl, user, pass) ->
            AppSettings.setWebDavUrl(serverUrl.trim())
            AppSettings.setWebDavUsername(user.trim())
            AppSettings.setWebDavPassword(pass)
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}
@Composable
private fun SmbEditorDialog(hazeState: HazeState, onDismiss: () -> Unit) {
    val host by AppSettings.smbHost.collectAsStateWithLifecycle()
    val share by AppSettings.smbShare.collectAsStateWithLifecycle()
    val basePath by AppSettings.smbBasePath.collectAsStateWithLifecycle()
    val username by AppSettings.smbUsername.collectAsStateWithLifecycle()
    val password by AppSettings.smbPassword.collectAsStateWithLifecycle()
    ServerEditorHost(
        hazeState = hazeState,
        title = stringResource(R.string.smb),
        description = stringResource(R.string.smb_description),
        fields = listOf(
            FieldConfig(
                initial = host,
                placeholder = stringResource(R.string.smb_server_hint),
                keyboardType = KeyboardType.Uri,
            ),
            FieldConfig(
                initial = share,
                placeholder = stringResource(R.string.smb_share_hint),
            ),
            FieldConfig(
                initial = basePath,
                placeholder = stringResource(R.string.smb_folder_hint),
            ),
            FieldConfig(
                initial = username,
                placeholder = stringResource(R.string.username),
            ),
            FieldConfig(
                initial = password,
                placeholder = stringResource(R.string.password),
                keyboardType = KeyboardType.Password,
                isPassword = true,
            ),
        ),
        canSubmit = { it[0].isNotBlank() && it[1].isNotBlank() },
        testFailedRes = R.string.smb_test_failed,
        onTest = { (serverHost, serverShare, folder, user, pass) ->
            com.music.audify.data.smb.SmbRepository.testConnection(
                serverHost.trim(),
                serverShare.trim(),
                folder.trim(),
                user.trim(),
                pass,
            )
        },
        onSave = { (serverHost, serverShare, folder, user, pass) ->
            AppSettings.setSmbHost(serverHost.trim())
            AppSettings.setSmbShare(serverShare.trim())
            AppSettings.setSmbBasePath(folder.trim())
            AppSettings.setSmbUsername(user.trim())
            AppSettings.setSmbPassword(pass)
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}

@Composable
private fun ListenBrainzLoginDialog(
    hazeState: HazeState,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val savedToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()
    var tokenInput by remember(savedToken) { mutableStateOf(savedToken) }
    ListenBrainzTokenAlert(
        hazeState = hazeState,
        tokenInput = tokenInput,
        onTokenInputChange = { tokenInput = it },
        onSave = { onSave(tokenInput) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun ListenTogetherStatusIndicator() {
    val state by ListenTogether.serverConnectionState.collectAsStateWithLifecycle()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        when (val connection = state) {
            is ServerConnectionState.CustomFallback -> {
                Icon(
                    Icons.Rounded.CloudOff,
                    contentDescription = stringResource(
                        R.string.listen_together_top_bar_fallback,
                        stringResource(R.string.listen_together_ping, connection.latencyMs),
                    ),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.listen_together_ping, connection.latencyMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                )
            }
            is ServerConnectionState.CustomOnline -> {
                Text(
                    text = stringResource(R.string.listen_together_ping, connection.latencyMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            is ServerConnectionState.DefaultOnline -> {
                Text(
                    text = stringResource(R.string.listen_together_ping, connection.latencyMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            ServerConnectionState.Checking -> {
                Text(
                    text = stringResource(R.string.listen_together_server_checking),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            ServerConnectionState.Offline -> {
                Text(
                    text = stringResource(R.string.listen_together_server_offline_dash),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun <T> floatOrTypedTween(durationMillis: Int) =
    androidx.compose.animation.core.tween<T>(durationMillis)

@Composable
private fun LibrarySort.localizedLabel(): String = when (this) {
    LibrarySort.DEFAULT -> stringResource(R.string.sort_default)
    LibrarySort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    LibrarySort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
}

/**
 * Folds a top bar action in and out. A top-level wrapper on purpose: called from
 * inside the bar's Row it would resolve to RowScope.AnimatedVisibility, which the
 * compiler rejects from that nested scope.
 */
@Composable
private fun ActionReveal(visible: Boolean, bounce: Boolean = false, content: @Composable () -> Unit) {
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = visible,
        enter = when {
            reduceMotion -> EnterTransition.None
            bounce -> fadeIn(floatOrTypedTween(140)) +
                expandHorizontally(spring(dampingRatio = 0.55f, stiffness = 420f)) +
                scaleIn(spring(dampingRatio = 0.35f, stiffness = 380f), initialScale = 0.3f)
            else -> fadeIn(floatOrTypedTween(180)) + expandHorizontally(floatOrTypedTween(220))
        },
        exit = if (reduceMotion) ExitTransition.None
            else fadeOut(floatOrTypedTween(120)) + shrinkHorizontally(floatOrTypedTween(200)),
    ) {
        content()
    }
}

/**
 * The track-list sort menu, styled after the account switcher: a full-screen
 * scrim to catch the dismissal tap, and the options on a frosted panel that
 * blurs the page behind it. Composed here in the main hierarchy rather than
 * as a popup window — which is exactly what lets the haze see the content it
 * is blurring.
 */
@Composable
private fun FrostedSortMenu(
    hazeState: HazeState,
    selected: SongSort,
    onSelect: (SongSort) -> Unit,
    onFlipDateDirection: () -> Unit,
    onDismiss: () -> Unit,
) {
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss) {
        val dateActive = selected == SongSort.DATE_ADDED_ASC ||
            selected == SongSort.DATE_ADDED_DESC
        val arrowRotation by animateFloatAsState(
            targetValue = if (selected == SongSort.DATE_ADDED_ASC) 180f else 0f,
            animationSpec = floatOrTypedTween(durationMillis = MotionTokens.duration(reduceMotion, 200)),
            label = "dateAddedArrow",
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .jellyMenuRow(onClick = onFlipDateDirection)
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.sort_date_added_toggle),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            if (dateActive) {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.rotate(arrowRotation),
                )
            }
        }
        SongSort.entries
            .filter { it != SongSort.DATE_ADDED_ASC && it != SongSort.DATE_ADDED_DESC }
            .forEach { option ->
                FrostedMenuRow(
                    label = option.localizedLabel(),
                    checked = option == selected,
                    onClick = { onSelect(option) },
                )
            }
    }
}

/**
 * A device folder's menu, off the same button: list or grid for its tabs, then
 * its sort orders — the Files app's arrangement, view first and order under it.
 */
@Composable
private fun FrostedFolderMenu(
    hazeState: HazeState,
    sort: LocalMusicSort,
    viewType: LibraryViewType,
    onSort: (LocalMusicSort) -> Unit,
    onToggleViewType: () -> Unit,
    onDismiss: () -> Unit,
) {
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss) {
        val grid = viewType == LibraryViewType.GRID
        FrostedMenuRow(
            label = stringResource(if (grid) R.string.switch_to_list_view else R.string.switch_to_grid_view),
            checked = false,
            onClick = onToggleViewType,
            icon = if (grid) AudifyIcons.ListView else AudifyIcons.GridView,
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        LocalMusicSort.entries.forEach { option ->
            FrostedMenuRow(
                label = option.localizedLabel(),
                checked = option == sort,
                onClick = { onSort(option) },
            )
        }
    }
}

/** 0 to 1 as a menu pops in and back to 0 as it folds away; 1 where nothing animates it. */
private val LocalMenuPop = androidx.compose.runtime.staticCompositionLocalOf<() -> Float> { { 1f } }

/**
 * Keeps a menu composed while it plays its way out. A bare `if (open) Menu()`
 * removes it the instant the flag drops, so there is never a frame left to
 * animate. The pop is a spring that overshoots a little on the way in and a
 * short ease on the way out; the panel reads it through [LocalMenuPop] at draw
 * time, so a frame of it is a redraw and not a recomposition.
 */
@Composable
private fun PopMenuHost(visible: Boolean, content: @Composable () -> Unit) {
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    var present by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            present = true
            progress.animateTo(1f, com.music.audify.ui.components.MacOSPopupSpec().openSpring)
        } else {
            progress.animateTo(0f, com.music.audify.ui.components.MacOSPopupSpec().closeSpring)
            present = false
        }
    }
    if (present) {
        CompositionLocalProvider(LocalMenuPop provides { progress.value }) { content() }
    }
}

/** The scrim and frosted panel both top-bar menus are drawn on. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun FrostedMenuPanel(
    hazeState: HazeState,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val shape = MaterialTheme.shapes.extraLarge
    val touch = rememberJellyMenuTouch()
    val pop = LocalMenuPop.current
    Box(
        Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.TopEnd,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = pop().coerceIn(0f, 1f) }
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = .48f)),
        )
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = shape,
            modifier = Modifier
                .padding(top = 56.dp, end = 20.dp)
                .macOSPopupMorph(progress = pop, cornerRadius = 28.dp)
                .iosMenuJelly(touch, 1f, 0f)
                .width(IntrinsicSize.Max)
                .clip(shape)
                .then(
                    if (reduceDynamicBlur) {
                        Modifier.background(MaterialTheme.colorScheme.surface)
                    } else {
                        Modifier.optimizedHazeEffect(
                            state = hazeState,
                            style = HazeMaterials.thin(MaterialTheme.colorScheme.surface),
                        )
                    },
                )
                .clickable(onClick = {}),
        ) {
            JellyMenuBody(touch, content = content)
        }
    }
}

/** One option on a frosted menu: its label, and a tick or [icon] at the end. */
@Composable
private fun FrostedMenuRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .jellyMenuRow(onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (checked) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        } else if (icon != null) {
            Spacer(Modifier.width(16.dp))
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SongSort.localizedLabel(): String = when (this) {
    SongSort.DEFAULT -> stringResource(R.string.sort_default)
    SongSort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    SongSort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
    SongSort.DATE_ADDED_ASC -> stringResource(R.string.sort_date_added_oldest)
    SongSort.DATE_ADDED_DESC -> stringResource(R.string.sort_date_added)
}

/**
 * Whether this page id is one of the device folders — `local:downloads`,
 * `local:all` and the rest, the pages with Songs / Artists / Albums tabs.
 */
private fun String?.isDeviceFolder(): Boolean =
    this != null && startsWith("local:") &&
        !startsWith(Downloads.PLAYLIST_PREFIX) && !startsWith(LocalGroups.PREFIX) &&
        !startsWith(OfflinePlaylists.PREFIX)

/**
 * Whether [videoId] is the track playing, and is known to be playing YouTube's
 * own copy — which decides whether the player menu leads with "Revert to
 * original" or with "Upgrade quality".
 */
private fun playingYouTubesOwn(videoId: String, controller: MediaController?): Boolean {
    val item = controller?.currentMediaItem?.takeIf { it.mediaId == videoId } ?: return false
    val uri = item.localConfiguration?.uri
    return QualityUpgrade.isKnownToBePlayingYouTubesOwn(
        videoId,
        uri?.let(QualityUpgrade::cacheTag),
        uri?.let(AudioCache::originOf),
    )
}

/** `M:SS`/`H:MM:SS`, the same shape [String?.durationMillis] parses back. */
private fun formatDurationText(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(Locale.ROOT, minutes, seconds)
}

private const val SEEK_END_GUARD_MS = 1_000L
private val DETAIL_TITLE_DROP = 320.dp
private val PLAYER_PULL_FLING_VELOCITY = 400.dp
private const val PLAYER_SCRIM_ALPHA = 0.32f

/**
 * Stable composition boundary for the persistent bottom navigation/player
 * chrome. Page transitions and screen content are siblings of this subtree;
 * ordinary page-state changes can now skip this entire surface when its inputs
 * have not changed.
 */
@Composable
private fun AudifyNavigationChrome(
    modifier: Modifier,
    glassActive: Boolean,
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    onTabDragStart: () -> Unit,
    onTabDragProgress: (Float) -> Unit,
    onTabDragEnd: (Float, Float) -> Int,
    onTabDragCancel: () -> Unit,
    scrollConnection: com.music.audify.ui.components.floatingtabbar.FloatingTabBarScrollConnection,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    hazeState: HazeState,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    controlsLocked: Boolean,
    onBlockedControl: () -> Unit,
    dock: PlayerDock?,
    pull: PlayerSheetMotion?,
    queueNotice: QueueActionNotice?,
    onHeightChanged: (Int) -> Unit,
) {
    if (glassActive) {
        Box(modifier) {
            // Preserve the original measured glass-bar layout and touch surface.
            Column(
                modifier = Modifier.fillMaxWidth().onSizeChanged { onHeightChanged(it.height) },
            ) {
                QueueActionNoticeHost(queueNotice)
                GlassNavBar(
                    tabs = tabs,
                    selectedIndex = selectedIndex,
                    onTabSelected = onTabSelected,
                    onTabDragStart = onTabDragStart,
                    onTabDragProgress = onTabDragProgress,
                    onTabDragEnd = onTabDragEnd,
                    onTabDragCancel = onTabDragCancel,
                    showChristmasSnow = false,
                    searchSeparate = false,
                    scrollConnection = scrollConnection,
                    song = song,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onExpand = onExpand,
                    controlsLocked = controlsLocked,
                    onBlockedControl = onBlockedControl,
                    dock = dock,
                    pull = pull,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    } else {
        Column(
            modifier = modifier.onSizeChanged { onHeightChanged(it.height) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            QueueActionNoticeHost(queueNotice)
            song?.let { currentSong ->
                MiniPlayer(
                    song = currentSong,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    hazeState = hazeState,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onExpand = onExpand,
                    controlsLocked = controlsLocked,
                    onBlockedControl = onBlockedControl,
                    dock = dock,
                    pull = pull,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
            FloatingBottomBar(
                tabs = tabs,
                selectedIndex = selectedIndex,
                hazeState = hazeState,
                onTabSelected = onTabSelected,
                onTabDragStart = onTabDragStart,
                onTabDragProgress = onTabDragProgress,
                onTabDragEnd = onTabDragEnd,
                onTabDragCancel = onTabDragCancel,
                showChristmasSnow = false,
                // The full-screen ANeko runtime owns the companion sprite.
                showCompanion = false,
            )
        }
    }
}

@Composable
private fun Isolated(content: @Composable () -> Unit) = content()

/**
 * Main-page ANeko host. Its frequently changing position is observed only by
 * the speech bubble's placement lambda, never by the large AudifyApp screen.
 */
@Composable
private fun MainPagePixelCatOverlay(
    controller: PixelCatController,
    movementSpeed: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val composeView = LocalView.current
    val nekoRuntime = remember(context) { ANekoSkinRuntime.create(context) }
    SideEffect { nekoRuntime.setMovementSpeed(movementSpeed) }
    var nekoPosition by remember(nekoRuntime) { mutableStateOf(IntOffset.Zero) }
    var bubbleSize by remember(nekoRuntime) { mutableStateOf(IntSize.Zero) }

    DisposableEffect(nekoRuntime, composeView, controller) {
        // A full-size AndroidView inside Compose wins Compose's sibling
        // hit-test even when its native FrameLayout returns false. Host Neko
        // as a native sibling of the Compose view instead: Android can then
        // fall through to Compose everywhere outside the small cat ImageView.
        val contentRoot = composeView.rootView.findViewById<ViewGroup>(android.R.id.content)
        var overlayHost: FrameLayout? = null
        if (contentRoot != null) {
            var composeHost: View = composeView
            while (composeHost.parent is ViewGroup && composeHost.parent !== contentRoot) {
                composeHost = composeHost.parent as View
            }
            if (composeHost.parent === contentRoot) {
                val nativeOverlay = FrameLayout(context).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    clipChildren = false
                    clipToPadding = false
                    // Only the positioned cat child handles touch. The empty
                    // full-window host must never become a click target.
                    isClickable = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    isLongClickable = false
                    elevation = composeHost.elevation + 1f
                }
                contentRoot.addView(
                    nativeOverlay,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
                overlayHost = nativeOverlay
                nekoRuntime.attach(
                    container = nativeOverlay,
                    onPet = controller::onPet,
                    onDoublePet = controller::onDoublePet,
                    onLongPress = controller::onNapModeChanged,
                    onBackgroundTouch = controller::onTouchAt,
                    onPositionChanged = { x, y -> nekoPosition = IntOffset(x, y) },
                    onDragStarted = controller::onDragStarted,
                    onDragMoved = controller::onDragMoved,
                    onDragEnded = controller::onDragEnded,
                    displayWidth = contentRoot.resources.displayMetrics.widthPixels,
                    displayHeight = contentRoot.resources.displayMetrics.heightPixels,
                )
            }
        }
        onDispose {
            nekoRuntime.detach()
            overlayHost?.let { host ->
                (host.parent as? ViewGroup)?.removeView(host)
            }
        }
    }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val pageWidthPx = with(density) { maxWidth.roundToPx() }
        val spriteSizePx = with(density) { 42.dp.roundToPx() }
        val bubbleGapPx = with(density) { 8.dp.roundToPx() }

        CompositionLocalProvider(LocalPixelCatController provides controller) {
            PixelCatSpeechBubble(
                modifier = Modifier
                    .onSizeChanged { bubbleSize = it }
                    .offset {
                        // Read both states during placement. Moving ANeko then
                        // repositions only this bubble, without recomposing or
                        // remeasuring the screen or the AndroidView host.
                        val centerX = nekoPosition.x + spriteSizePx / 2
                        val x = (centerX - bubbleSize.width / 2)
                            .coerceIn(0, (pageWidthPx - bubbleSize.width).coerceAtLeast(0))
                        val y = (nekoPosition.y - bubbleSize.height - bubbleGapPx)
                            .coerceAtLeast(0)
                        IntOffset(x, y)
                    },
            )
        }
    }
}

private const val SNAPSHOT_RELEASE_DELAY_MS = 400L

private const val TAB_HOME = 0
internal const val TAB_EXPLORE = 1
internal const val TAB_LIBRARY = 2
internal const val TAB_SEARCH = 3
