package com.music.audify.ui.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.isSpecified
import com.music.audify.data.model.ArtistCredit
import com.music.audify.data.model.CreditSegment
import com.music.audify.data.model.creditSegments
import com.music.audify.sharedui.resources.*

import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.vectorResource
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.audify.ui.components.LINE_FADE
import com.music.audify.ui.components.LocalPixelCatCompanionEnabled
import com.music.audify.ui.components.LocalPixelCatController
import com.music.audify.ui.components.PixelCatPose
import com.music.audify.ui.components.PixelCatSprite
import com.music.audify.ui.components.PixelCatController
import com.music.audify.ui.components.PixelCatSpeechBubble
import com.music.audify.ui.graphics.fadingEdges
import com.music.audify.ui.haptics.Haptic
import com.music.audify.ui.haptics.rememberHaptics
import com.music.audify.ui.icons.AudifyIcons
import com.music.audify.ui.motion.microPressScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.data.NerdStats
import com.music.audify.data.listentogether.PartyMember
import com.music.audify.data.settings.TrackAnalysisState
import com.music.audify.data.settings.AudioQuality
import com.music.audify.data.model.Song
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import androidx.compose.runtime.rememberCoroutineScope

/**
 * How long the shuffle glyph ignores further taps after one lands.
 *
 * Toggling shuffle replaces the upcoming stretch of the live queue. A second
 * tap while that command is crossing the session boundary could otherwise ask
 * to undo work that has not landed yet. One tap is all a toggle can usefully
 * mean in that window, so the rest are dropped rather than queued behind it.
 */
private const val SHUFFLE_TAP_WINDOW_MS = 400L
/**
 * The same gate for AutoPlay, held longer because its work is heavier: the
 * toggle crosses to the playback service, tears down the in-flight suggestion
 * load, and then either strips AutoPlay's tracks out of the queue or goes back
 * to the network for a fresh set of them.
 */
private const val AUTOPLAY_TAP_WINDOW_MS = 700L

/**
 * "Playing from …", "Played by …" or the radio station — what the player is
 * playing *out of*, in the words the caption uses.
 */
@Composable
internal fun playbackOriginText(song: Song, playedBy: String?): String =
    playedBy?.let {
        stringResource(Res.string.played_by, it)
    } ?: song.radioName?.let {
        stringResource(Res.string.playing_radio, it)
    } ?: stringResource(
        Res.string.playing_from,
        song.playbackSource ?: song.albumName ?: stringResource(Res.string.queue),
    )

/**
 * The small caption naming what the player is playing out of — see
 * [playbackOriginText]. Tappable, back to that place.
 */
@Composable
internal fun PlaybackOriginCaption(
    text: String,
    onClick: () -> Unit,
    textAlign: TextAlign,
    /** Inside the touch target, so it widens what a finger can hit. */
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.55f),
                offset = Offset(0f, 1f),
                blurRadius = 4f,
            ),
        ),
        color = LocalPlayerTint.current,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(contentPadding),
    )
}

/**
 * The seek bar, with elapsed and remaining either side under it and
 * [centerLabel] — the quality badge — between them.
 */
@Composable
internal fun PlayerScrubber(
    /**
     * Where the handle is, read in here so the playhead's tick recomposes the
     * bar and its two times rather than the player the bar sits in.
     */
    shown: () -> Float,
    durationMs: Long,
    /** A version switch's wait, drawn along the bar — see [ThinSlider.loading]. */
    loading: Boolean,
    /** An analysed Automix handoff, drawn as a travelling sheen. */
    mixing: Boolean,
    transitionWindow: ClosedFloatingPointRange<Float>?,
    replayHeatmap: List<Float> = emptyList(),
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    centerLabel: @Composable BoxScope.() -> Unit = {},
) {
    val shown = shown()
    // Held as a State and read only inside the bar's draw: the blend republishes
    // every fade tick, and collecting it by value here would recompose the
    // scrubber and its labels thirty times a second for a change only the
    // canvas needs.
    val mixBlend = PlayerSettings.smartMixBlend.collectAsStateWithLifecycle()
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    // One clock for the bar and the "Mixing" label, so they breathe on the same beat.
    val mixPulse = rememberMixPulse({ mixBlend.value }, enabled = !reduceAnimation)
    val catCompanionEnabled = LocalPixelCatCompanionEnabled.current
    // PlayerPanel may host its content in a separate sheet composition. Keep a
    // local controller fallback so the scrubber never silently degrades into a
    // static sprite if that host does not forward the app-level CompositionLocal.
    val catController = LocalPixelCatController.current ?: remember { PixelCatController() }
    // The player can be hosted in a sheet whose lifecycle owner is not the
    // Activity's resumed owner. Keep its companion clock local to the visible
    // scrubber as well, so progress-bar wandering never depends on the home
    // screen ticker being active. Controller ticks are idempotent at this rate.
    LaunchedEffect(catController, catCompanionEnabled) {
        if (!catCompanionEnabled) return@LaunchedEffect
        catController.onPlayerVisibilityChanged(true)
        while (true) {
            delay(250)
            catController.tick()
        }
    }
    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val scrubberWidthPx = with(density) { maxWidth.roundToPx() }
            val catProgressPosition = remember(catController) {
                Animatable(catController.progressPosition)
            }
            // Resolve the hit target at pointer-down time from the same animated
            // position used for drawing, without making every animation frame
            // recompose the whole scrubber.
            val catHitPosition = remember(catProgressPosition, catCompanionEnabled) {
                { catProgressPosition.value.takeIf { catCompanionEnabled } }
            }
            LaunchedEffect(catController.pose) {
                if (catController.pose == PixelCatPose.WALKING) {
                    catProgressPosition.animateTo(
                        targetValue = catController.progressPosition,
                        animationSpec = tween(durationMillis = 2_600, easing = FastOutSlowInEasing),
                    )
                } else {
                    // Interrupt at the exact rendered point (e.g. a scrub or a pet),
                    // rather than snapping back to the previous destination.
                    val renderedPosition = catProgressPosition.value
                    catController.freezeProgressPosition(renderedPosition)
                    catProgressPosition.snapTo(renderedPosition)
                }
            }
            ThinSlider(
                value = shown,
                onValueChange = { value ->
                    catController.lookAt(value)
                    onScrub(value)
                },
                onValueChangeFinished = onScrubFinished,
                loading = loading,
                mixing = mixing,
                mixPulse = mixPulse,
                transitionWindow = transitionWindow,
                replayHeatmap = replayHeatmap,
                companionPosition = catHitPosition,
                onCompanionTap = catController::onPet,
                onCompanionDoubleTap = catController::onDoublePet,
                onCompanionLongPress = catController::onNapToggle,
            )
            if (catCompanionEnabled) {
                CompositionLocalProvider(LocalPixelCatController provides catController) {
                    PixelCatSpeechBubble(
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = (-58).dp),
                    )
                    PixelCatSprite(
                        pose = PixelCatPose.LISTEN,
                        size = 42.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            // Read the Animatable during placement, not composition:
                            // each animation frame moves only this sprite, without
                            // recomposing or remeasuring the seek bar and its labels.
                            .offset {
                                // Position by the full 48dp interaction target, not
                                // the 42dp artwork, so the touch region stays centred.
                                val catWidthPx = with(density) { 48.dp.roundToPx() }
                                val x = (scrubberWidthPx * catProgressPosition.value).roundToInt() -
                                    catWidthPx / 2
                                // Keep the target inside ThinSlider's hit bounds so
                                // taps are petting gestures and drags remain scrubs.
                                val y = with(density) { (-4).dp.roundToPx() }
                                IntOffset(x, y)
                            },
                        pettable = true,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // The slider's touch target extends well past the drawn bar,
                // so pull the labels back up under it.
                .offset(y = (-2).dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatTime((shown * durationMs).toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalPlayerTint.current.copy(alpha = 0.55f),
                )
                Text(
                    text = "-" + formatTime(durationMs - (shown * durationMs).toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalPlayerTint.current.copy(alpha = 0.55f),
                )
            }
            // Pinned to the box's own centre rather than squeezed into the gap
            // between the two timestamps: that gap's width changes by a digit's
            // worth every time a minute rolls over. Cross-faded with "Mixing"
            // for as long as a blend holds the bar.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = 1f - mixPulse.cover },
            ) {
                centerLabel()
            }
            val mixingShown by remember { derivedStateOf { mixPulse.cover > 0f } }
            if (mixingShown) {
                MixingLabel(mixPulse, Modifier.align(Alignment.Center))
            }
        }
    }
}

/**
 * "Mixing", in the quality badge's place while an Automix blend runs, breathing on the same
 * beat as the bar above it. Its opacity is read in a graphics layer, so the pulse redraws the
 * label every frame without recomposing it. Plain text in the badge's own type, no icon and
 * no glow: over artwork, a white haze reads as grey fog rather than light.
 */
@Composable
private fun MixingLabel(pulse: MixPulse, modifier: Modifier = Modifier) {
    val tint = LocalPlayerTint.current
    Text(
        text = stringResource(Res.string.mixing),
        modifier = modifier
            // Opens the mix view. Plain text that takes taps: no padding, no
            // ripple, so it lays out exactly as the label always did and
            // nothing around it moves when it appears.
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { MixViewRequest.open = true }
            .graphicsLayer { alpha = pulse.cover * pulse.alpha(1f, restShare = MIXING_LABEL_REST) }
            // Offscreen, so the shine below recolours only the glyphs and not
            // whatever the label is drawn over.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val strength = pulse.shineStrength
                if (strength > 0.01f) {
                    val width = size.width
                    val band = width * 0.6f
                    val center = -band + pulse.shine * (width + 2 * band)
                    val base = tint.copy(alpha = 0.85f - 0.3f * strength)
                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(0f to base, 0.5f to tint, 1f to base),
                            start = Offset(center - band, 0f),
                            end = Offset(center + band, 0f),
                        ),
                        blendMode = BlendMode.SrcIn,
                    )
                }
            },
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Medium,
            fontSize = (MaterialTheme.typography.labelMedium.fontSize.value + BADGE_SIZE_BUMP).sp,
        ),
        color = LocalPlayerTint.current.copy(alpha = 0.85f),
        maxLines = 1,
    )
}

/** How far "Upgrading quality" fades between breaths, and how long each half takes. */
private const val UPGRADING_PULSE_LOW = 0.4f
private const val UPGRADING_PULSE_MS = 900

/** The label dips only to half between beats: text fading further stops reading as a word. */
private const val MIXING_LABEL_REST = 0.5f

/**
 * Sp over labelMedium for the quality badge and what stands in for it. Was a
 * whole point at SemiBold, which shouted next to the timestamps either side.
 */
private const val BADGE_SIZE_BUMP = 0.5f

/**
 * The colour every secondary line and glyph in the player is set in — artist,
 * timestamps, quality badge, the lyrics/output/queue row, the menu glyphs.
 *
 * Apple Music sets those in the sleeve's own colour lifted pale rather than a
 * translucent white — see [com.music.audify.ui.theme.rememberPlayerTint].
 * Provided at the top of the player; white anywhere it isn't, while the
 * sleeve is still being read, and while a Spotify Canvas fills the screen,
 * where there is no sleeve colour to echo. The title, transport, seek and
 * volume bars stay white on purpose.
 */
internal val LocalPlayerTint = compositionLocalOf { Color.White }

/**
 * The quality badge between the timestamps — "Lossless", "Hi-Res", a loading
 * shimmer while a lossless source is still being looked for.
 */
@Composable
internal fun PlaybackQualityLabel(
    song: Song,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val showNerdStats by PlayerSettings.showNerdStats.collectAsStateWithLifecycle()
    if (!showNerdStats) return
    val wifiQuality by PlayerSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellularQuality by PlayerSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val dataSaverEnabled by PlayerSettings.dataSaverEnabled.collectAsStateWithLifecycle()
    val metered by PlayerSettings.meteredConnection.collectAsStateWithLifecycle()
    val ceilingOverride by PlayerSettings.streamCeilingOverride.collectAsStateWithLifecycle()
    val rawNerdStats by NerdStats.current.collectAsStateWithLifecycle()
    // Decoder telemetry is global, but this composable can briefly recompose
    // with the incoming Song before the renderer publishes its new format.
    // Never let the previous track's FLAC/Atmos measurement decorate this one.
    val nerdStats = rawNerdStats?.takeIf { it.mediaId == song.videoId }
    // Whether this playback session is even asking for a lossless stream — the
    // same computation SourceResolver.requestForNow() makes, mirrored here so
    // "Loading lossless" only appears when a lossless fetch is actually in
    // flight, not on every buffering YouTube track. Override included: while
    // the watch caps the stream nothing lossless is being looked for.
    val chosenQuality = if (metered == true) cellularQuality else wifiQuality
    val preferredEffectiveQuality = ceilingOverride
        ?.takeIf { it.ordinal < chosenQuality.ordinal }
        ?: chosenQuality
    val effectiveQuality = if (dataSaverEnabled && metered == true) AudioQuality.LOW else preferredEffectiveQuality
    // Whether a module is still racing YouTube for this exact track — see
    // [NerdStats.racingLossless]. YouTube can win that race and already be
    // playing while the module lookup is still running detached, and the badge
    // should keep saying "loading" through that stretch rather than going
    // blank only to possibly say "loading" again a moment later.
    val racingLossless by NerdStats.racingLossless.collectAsStateWithLifecycle()
    val dolbyAtmosActiveSetting by PlayerSettings.dolbyAtmosActive.collectAsStateWithLifecycle()
    val dolbyAtmosActive = dolbyAtmosActiveSetting && nerdStats != null
    LosslessOrStats(
        isLoading = isLoading,
        dolbyAtmosActive = dolbyAtmosActive,
        stillRacing = song.videoId in racingLossless,
        losslessRequested = effectiveQuality == AudioQuality.LOSSLESS,
        nerdStats = nerdStats,
        modifier = modifier,
    )
}

/**
 * Stats for nerds, on the foot of the sleeve: the measured stream, and under
 * it what Automix's analysis is doing. Nothing at all while the setting is off.
 */
@Composable
internal fun SleeveNerdStats(song: Song, modifier: Modifier = Modifier) {
    val showNerdStats by PlayerSettings.showNerdStats.collectAsStateWithLifecycle()
    if (!showNerdStats) return
    val rawNerdStats by NerdStats.current.collectAsStateWithLifecycle()
    val nerdStats = rawNerdStats?.takeIf { it.mediaId == song.videoId }
    val smartFadeOn by PlayerSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val smartAnalysis by PlayerSettings.smartAnalysis.collectAsStateWithLifecycle()
    val automixDetail by PlayerSettings.automixDetail.collectAsStateWithLifecycle()
    // A party doesn't mix, and doesn't analyse for one either — see
    // [com.music.audify.playback.CrossfadeController]. So the two flows above
    // simply stop moving there, and the stats line has to say why rather than
    // leave their last values on screen as if they still described something.
    //
    // Read off the party rather than published as a third flow: it is the same
    // fact the controller and the analyzer each read for themselves, and a
    // mirror of it could only ever disagree.
    val inParty by remember {
        PlayerPlatform.host.party.map { it.inParty }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = PlayerPlatform.host.party.value.inParty)
    // A plain white line reads fine over the usual dark tile, but a light
    // stretch of an animated cover — sky, snow, a pale sleeve — washes it out
    // entirely. The shadow costs nothing on a dark background and is what
    // keeps it legible on a bright one.
    val nerdStyle = MaterialTheme.typography.labelSmall.copy(
        shadow = Shadow(
            color = Color.Black.copy(alpha = 0.55f),
            offset = Offset(0f, 1f),
            blurRadius = 4f,
        ),
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        nerdStats?.describe()?.let { stats ->
            Text(
                text = stats,
                style = nerdStyle,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        // Only when Automix is actually switched on: otherwise this would
        // report on analysis nothing is going to use, which is noise rather
        // than a stat.
        if (smartFadeOn) {
            Text(
                // Both sides always named, even when they agree, so the line
                // reads the same way every time and the eye can find the half
                // it wants without re-parsing the sentence.
                text = when {
                    // Ahead of the video case because it is the broader one:
                    // in a party nothing is analysed for any song, video or
                    // not, so naming the video limitation there would describe
                    // a rule that is not the one in force.
                    inParty -> stringResource(Res.string.automix_stopped_in_party)
                    song.isVideoOrigin ->
                        stringResource(Res.string.automix_not_supported_video)
                    // The detailed line once the controller has one: each song's
                    // grid, then the planned mix — the loops and what cleared them.
                    automixDetail != null -> automixDetail!!
                    else -> stringResource(
                        Res.string.automix_analysis_status,
                        smartAnalysis.current.localizedLabel(),
                        smartAnalysis.next.localizedLabel(),
                    )
                },
                style = nerdStyle,
                // Dimmer than the measured line above it: that one describes
                // the audio, this one describes the app, and the ranking
                // should show.
                color = Color.White.copy(alpha = 0.5f),
                // The detailed line runs long on a phone: a second line rather
                // than an ellipsis through the part that says what the mix is.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Previous, play/pause, next.
 *
 * [compact] is the landscape player on a phone, where the portrait player's
 * 100dp play target is a third of the window's height on its own.
 */
@Composable
internal fun TransportRow(
    isPlaying: Boolean,
    /**
     * Lit whenever back has something to do — a track to step to, or enough
     * elapsed to restart this one. Faded and inert, not removed, while a party
     * host holds the controls: the transport keeps its shape either way.
     */
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    compact: Boolean = false,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Mochy's transport proportions: equal circular hit targets, broad
        // skip glyphs, and a play/pause glyph at 73% of the button diameter.
        val buttonSize = (maxWidth * 0.21f).coerceIn(
            if (compact) 58.dp else 64.dp,
            if (compact) 76.dp else 96.dp,
        )
        val iconSize = buttonSize * 0.73f
        val gap = (maxWidth * 0.09f).coerceIn(18.dp, 40.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportGlyph(
                icon = Res.drawable.ic_player_previous,
                contentDescription = stringResource(Res.string.widget_previous),
                size = iconSize * 2f,
                touchSize = buttonSize,
                onClick = onPrevious,
                enabled = previousEnabled,
                haptic = Haptic.SkipPrevious,
                direction = -1,
            )
            // Keep transport live while a source resolves or buffers. The player
            // state owns the icon morph; a loading spinner must never take its slot.
            TransportGlyph(
                icon = if (isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play,
                contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                size = iconSize,
                touchSize = buttonSize,
                onClick = onPlayPause,
                haptic = if (isPlaying) Haptic.Pause else Haptic.Resume,
            )
            TransportGlyph(
                icon = Res.drawable.ic_player_next,
                contentDescription = stringResource(Res.string.widget_next),
                size = iconSize * 2f,
                touchSize = buttonSize,
                onClick = onNext,
                enabled = nextEnabled,
                haptic = Haptic.SkipNext,
                direction = 1,
            )
        }
    }
}

/** ThinSlider's fixed touch target at the volume bar's size: 6dp + 22dp. */
internal val VOLUME_ROW_HEIGHT = 28.dp

/** The volume bar between its two speaker glyphs. */
@Composable
internal fun VolumeRow(
    /**
     * Read inside the row, so the level's tween recomposes the row alone rather
     * than the whole player around it.
     */
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.VolumeDown,
            contentDescription = null,
            tint = LocalPlayerTint.current.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        ThinSlider(
            value = value(),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            idleHeight = 3.dp,
            activeHeight = 6.dp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Icon(
            Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = null,
            tint = LocalPlayerTint.current.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Lyrics, the capsule, and the queue — the row both layouts end on.
 *
 * The capsule swaps: output and party normally, the three playback modes while
 * the queue is up, since that is when they are what you are about to reach for.
 * It stays centred between the two glyphs either way.
 */
@Composable
internal fun PlayerActionRow(
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    autoplayEnabled: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onOpenOutput: () -> Unit,
    onListenTogether: () -> Unit,
    /** Opens [ListenTogetherMembersSheet] rather than settings directly. */
    onOpenListenTogetherMembers: () -> Unit,
) {
    val showPartyButton by PlayerSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val inParty = rememberPartyBadge().inParty
    // Just the output glyph in the middle.
    val compact = !showPartyButton && !inParty
    // Shared by the badge and the cut-out it leaves in the queue glyph, so the two
    // fade together and vanish as the queue page opens.
    val anyMode = shuffleEnabled || repeatMode != RepeatModes.OFF
    val badgeVisibility by animateFloatAsState(
        targetValue = if (anyMode && !queueOpen) 1f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "queueModeBadge",
    )
    // One badge at a time: a round 22dp disc holding a single 14dp icon.
    val badgeWidth = 22.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Sized for the wider of the two capsules — the three-up one — whether
        // that or the output/party one is up, so the lyrics and queue glyphs
        // hold still as they swap. A lone output glyph is spaced as though the
        // two-up capsule held it — closer in, without crowding — and they part
        // again as the queue opens to make room.
        val edgeInset = ((maxWidth - BOTTOM_ACTION_SIZE * 2 - pillWidth(3)) / 4).coerceAtLeast(0.dp)
        val compactInset = ((maxWidth - BOTTOM_ACTION_SIZE * 2 - pillWidth(2)) / 4 + 3.dp).coerceAtLeast(0.dp)
        val closeIn = compactInset - edgeInset
        // Held as State and read only in the glyphs' placement, so the slide
        // re-places two glyphs a frame rather than recomposing and remeasuring
        // the row — the capsule's own animation included — on every one.
        val compactness = animateFloatAsState(
            targetValue = if (compact) 1f else 0f,
            // In step with the capsule's own width change.
            animationSpec = tween(220),
            label = "actionRowCompact",
        )
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = edgeInset),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((closeIn.toPx() * compactness.value).roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                BottomGlyph(
                    icon = AudifyIcons.LyricsQuote,
                    contentDescription = stringResource(if (lyricsOpen) Res.string.close_lyrics else Res.string.open_lyrics),
                    // Lyrics and the queue are two things to show in one place, so
                    // opening either closes the other; lit to say which is up.
                    onClick = onToggleLyrics,
                    highlighted = lyricsOpen,
                )
            }
            // Shuffle, repeat and AutoPlay now live under the current song in
            // the queue panel, so the capsule no longer swaps while it is open.
            OutputPartyPill(
                onOutput = onOpenOutput,
                onParty = onListenTogether,
                onOpenMembers = onOpenListenTogetherMembers,
            )
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .offset { IntOffset(-(closeIn.toPx() * compactness.value).roundToInt(), 0) },
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val v = badgeVisibility
                            if (v > 0.001f) {
                                // The badge's rect, grown by a gap, erased from the glyph.
                                val s = 0.6f + 0.4f * v
                                val gap = 2.dp.toPx()
                                val halfW = (badgeWidth.toPx() / 2f + gap) * s
                                val halfH = (11.dp.toPx() + gap) * s
                                val cx = (BOTTOM_ACTION_SIZE - 1.dp).toPx() - badgeWidth.toPx() / 2f
                                // The badge's centre: its 3dp drop plus half its 22dp height.
                                val cy = 14.dp.toPx()
                                drawRoundRect(
                                    color = Color.Black.copy(alpha = v),
                                    topLeft = Offset(cx - halfW, cy - halfH),
                                    size = Size(halfW * 2f, halfH * 2f),
                                    cornerRadius = CornerRadius(halfH, halfH),
                                    blendMode = BlendMode.DstOut,
                                )
                            }
                        },
                ) {
                    BottomGlyph(
                        icon = AudifyIcons.Queue,
                        contentDescription = stringResource(Res.string.up_next),
                        onClick = onToggleQueue,
                        highlighted = queueOpen,
                        haptic = if (queueOpen) Haptic.Tap else Haptic.Expand,
                    )
                }
                QueueModeBadges(
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    visibility = badgeVisibility,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-1).dp, y = 3.dp),
                )
            }
        }
    }
}

/**
 * Plain glyph button (no disc, like Apple Music) used for the track menu and
 * the like control. The filled star carries the liked state as a shape —
 * see [AudifyIcons.StarFilled].
 */
@Composable
internal fun CircleGlyph(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    haptic: Haptic = Haptic.Tap,
    size: Dp = 34.dp,
    modifier: Modifier = Modifier,
    /** Memainkan animasi pop saat [active] berubah (tombol suka). */
    popOnActive: Boolean = false,
) {
    val haptics = rememberHaptics()
    val ringColor = LocalPlayerTint.current
    val pop = remember { Animatable(1f) }
    val tilt = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    var armed by remember { mutableStateOf(false) }
    if (popOnActive) {
        LaunchedEffect(active) {
            // Komposisi pertama hanya menampilkan keadaan awal, tanpa animasi.
            if (!armed) {
                armed = true
                return@LaunchedEffect
            }
            if (active) {
                launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
                }
                launch {
                    tilt.snapTo(-28f)
                    tilt.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow))
                }
                pop.snapTo(0.5f)
                pop.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMedium))
            } else {
                burst.snapTo(0f)
                tilt.snapTo(0f)
                pop.animateTo(0.78f, tween(durationMillis = 90))
                pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)

            .drawBehind {
                val p = burst.value
                if (p > 0f && p < 1f) {
                    drawCircle(
                        color = ringColor.copy(alpha = (1f - p) * 0.55f),
                        radius = this.size.minDimension / 2f * p,
                        style = Stroke(width = 2.dp.toPx() * (1f - p) + 0.5f),
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.play(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = icon,
            animationSpec = tween(durationMillis = 180),
            label = "playerMenuGlyph",
        ) { glyph ->
            Icon(
                imageVector = glyph,
                contentDescription = contentDescription,
                tint = LocalPlayerTint.current,
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                        rotationZ = tilt.value
                    },
            )
        }
    }
}

/**
 * Transport / bottom glyphs. The circular clip belongs on the touch target,
 * never on the [Icon] — clipping the icon itself shaves the corners off wide
 * glyphs like fast-forward and the queue list.
 */
@Composable
private fun TransportGlyph(
    icon: DrawableResource,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp,
    touchSize: androidx.compose.ui.unit.Dp = size,
    onClick: () -> Unit,
    enabled: Boolean = true,
    haptic: Haptic = Haptic.Tap,
    /** Vertical squash of the glyph alone; its width and touch box are untouched. */
    heightScale: Float = 1f,
    /** -1 kicks the glyph left, 1 kicks it right on tap; 0 means no kick. */
    direction: Int = 0,
) {
    val haptics = rememberHaptics()
    // Faded rather than hidden: the row keeps its shape at the ends of a queue.
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.3f,
        label = "transportAlpha",
    )
    // Apple Music style press: the glyph shrinks under the finger and springs
    // back with a small overshoot on release. Read only in graphicsLayer, so it
    // never recomposes.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale = animateFloatAsState(
        targetValue = if (pressed && enabled) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 720f),
        label = "transportPress",
    )
    // Soft disc under the finger while it is held.
    val pressDisc by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.18f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 70 else 260),
        label = "transportDisc",
    )
    // On tap: the glyph is kicked the way it points and rebounds, with a ring.
    val scope = rememberCoroutineScope()
    val kick = remember { Animatable(0f) }
    Box(
        modifier = Modifier
            .size(touchSize)
            .drawBehind {
                if (pressDisc > 0f) {
                    drawCircle(
                        color = Color.White.copy(alpha = pressDisc),
                        radius = this.size.minDimension / 2f,
                    )
                }
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
            ) {
                haptics.play(haptic)
                if (direction != 0) {
                    scope.launch {
                        kick.snapTo(0f)
                        kick.animateTo(direction.toFloat(), tween(durationMillis = 80, easing = FastOutSlowInEasing))
                        kick.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow))
                    }
                }
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        // Play and pause morph into each other (scale + fade, springy) instead of
        // swapping in one frame; skip glyphs never change so they never animate.
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (
                    fadeIn(tween(durationMillis = 120, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.78f,
                            animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                        )
                    ) togetherWith (
                    fadeOut(tween(75)) +
                        scaleOut(targetScale = 0.78f, animationSpec = tween(90, easing = FastOutSlowInEasing))
                    )
            },
            contentAlignment = Alignment.Center,
            label = "transportGlyph",
        ) { glyph ->
            Icon(
                painter = painterResource(glyph),
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = alpha),
                modifier = Modifier
                    .then(
                        if (direction != 0) {
                            Modifier.width(size).height(size * (64f / 100f))
                        } else {
                            Modifier.size(size)
                        }
                    )
                    .graphicsLayer {
                        val k = kick.value
                        translationX = k * 12.dp.toPx()
                        scaleX = pressScale.value * (1f + kotlin.math.abs(k) * 0.15f)
                        scaleY = pressScale.value * (1f - kotlin.math.abs(k) * 0.06f)
                    }
                    .then(if (heightScale != 1f) Modifier.graphicsLayer { scaleY = heightScale } else Modifier),
            )
        }
    }
}

/** The skip glyphs' width, and their touch box, beside the larger play button. */
private val PLAYER_SKIP_ICON_SIZE = 53.dp
private val PLAYER_SKIP_TOUCH_SIZE = 53.dp

/**
 * The skip glyphs are drawn a little flatter than they are wide, so the pair
 * reads lower and longer next to the play button without losing any width.
 */
private const val PLAYER_SKIP_HEIGHT_SCALE = 0.85f

private val BOTTOM_ACTION_SIZE = 44.dp

/** What the lyrics and queue glyphs are drawn at inside [BOTTOM_ACTION_SIZE]. */
private val BOTTOM_ICON_SIZE = 26.dp

/**
 * The lit lyrics/queue tile, measured off Apple Music's: the glyph fills about
 * three quarters of it, its corners about a fifth, and it is the tint at a
 * little over half strength so the artwork still colours it.
 */
private val BOTTOM_ACTIVE_TILE_SIZE = 35.dp
private val BOTTOM_ACTIVE_TILE_CORNER = 7.dp
private const val BOTTOM_ACTIVE_TILE_ALPHA = 0.62f

/**
 * One half of the output capsule — wider than it is tall, so the capsule reads
 * as a capsule rather than as two circles that have been pushed together.
 */
// The count reserve is kept on both halves, so entering a party never makes
// the capsule lopsided or shifts the queue control beside it.
private val PILL_SEGMENT_WIDTH = 64.dp

/**
 * Optical sizes, not equal ones.
 *
 * Headphones is a tall, narrow glyph and Person a taller, narrower one, so
 * drawn at the same nominal size the second reads as the bigger of the two.
 * These are the numbers at which they look like a matched pair. Every other
 * output glyph is fitted to the box Headphones fills at that size — 75% of it
 * tall, at most 85% wide — either in its own drawable or by
 * [PILL_OUTPUT_WIDE_SIZE] / [PILL_OUTPUT_TALL_SIZE] for the Material ones.
 */
private val PILL_OUTPUT_SIZE = 23.dp
private val PILL_PARTY_SIZE = 22.dp

/** Cast and Tv run 92% of their box wide; at 23dp they read bigger than the rest. */
private val PILL_OUTPUT_WIDE_SIZE = 22.dp

/** Watch is drawn the full height of its box. */
private val PILL_OUTPUT_TALL_SIZE = 17.dp

/** What a segment's glyph is drawn at when it has no optical quirk to correct. */
private val PILL_ICON_SIZE = 24.dp

/** How wide a capsule of [segments] comes out, dividers included. */
private fun pillWidth(segments: Int): Dp =
    PILL_SEGMENT_WIDTH * segments + 1.dp * (segments - 1)

/**
 * A row of controls joined into one capsule.
 *
 * The join is a hairline rather than a gap, which is what makes several
 * controls read as a single object — the shape the player uses for a set of
 * choices that all answer the same question. There are two: where the sound is
 * going, and how the queue is played.
 */
@Composable
private fun Pill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .height(BOTTOM_ACTION_SIZE)
            .clip(CircleShape)
            .background(LocalPlayerTint.current.copy(alpha = 0.12f))
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun PillDivider() {
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(LocalPlayerTint.current.copy(alpha = 0.20f)),
    )
}

/**
 * The two ends of "where is this playing": the output capsule.
 *
 * Both halves answer the same question and so belong to one control rather than
 * two glyphs that happen to sit side by side — the device the sound leaves by
 * (see [rememberOutputGlyph]), the party for which *people* it reaches.
 *
 * Video vs audio-only used to live here as a third segment; it now lives in
 * the player's own three-dot menu, beside Revert to original and Upgrade
 * quality — the same kind of choice, offered the same way. This capsule is
 * back to the two icons it always otherwise had, at their original spacing.
 */
@Composable
private fun OutputPartyPill(
    onOutput: () -> Unit,
    onParty: () -> Unit,
    /** Who's in it, before the settings page — see [ListenTogetherMembersSheet]. */
    onOpenMembers: () -> Unit,
) {
    val badge = rememberPartyBadge()
    val shown by PlayerSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val output = rememberOutputGlyph()
    // Party half hidden only outside a party: once in one, this is the way to
    // who's in it. Without it the output glyph stands alone, drawn like the
    // lyrics and queue glyphs either side rather than as half a capsule.
    if (!shown && !badge.inParty) {
        BottomGlyph(
            icon = output.icon,
            iconSize = output.size * (BOTTOM_ICON_SIZE / PILL_OUTPUT_SIZE),
            fluidPress = true,
            contentDescription = stringResource(Res.string.audio_output),
            onClick = onOutput,
        )
        return
    }
    Pill {
        PillSegment(
            icon = output.icon,
            iconSize = output.size,
            fluidPress = true,
            contentDescription = stringResource(Res.string.audio_output),
            onClick = onOutput,
        )
        PillDivider()
        PillSegment(
            // Person rather than Groups: the three-person glyph is drawn half
            // the height of Headphones and wider than the segment holding it,
            // so the two halves of the capsule never looked like a pair.
            icon = Icons.Rounded.Person,
            iconSize = PILL_PARTY_SIZE,
            // The count is here and nowhere else: spoken, it is the whole
            // point of the control; drawn, it would cost the capsule its
            // symmetry for something the caption below already implies.
            contentDescription = if (badge.inParty) {
                stringResource(Res.string.listen_together_open_count, badge.members)
            } else {
                stringResource(Res.string.listen_together_open)
            },
            // Already in a party, this opens who's in it rather than the
            // settings page directly; there is nothing to create or join once
            // there is a party, so [onParty] only ever fires beforehand.
            onClick = if (badge.inParty) onOpenMembers else onParty,
            highlighted = badge.inParty,
            trailingLabel = badge.members.takeIf { badge.inParty }?.toString(),
        )
    }
}

/**
 * What the output segment shows: the thing the music is coming out of, the way
 * Apple Music's AirPlay button does — the phone, buds, a speaker — rather than
 * headphones whatever is actually playing it.
 *
 * Off-device first: while casting or on the watch, the phone's own route is
 * not where anybody is listening.
 */
@Composable
private fun rememberOutputGlyph(): OutputGlyph {
    val cast by PlayerPlatform.host.castState.collectAsStateWithLifecycle()
    val watch by PlayerPlatform.host.watchOutput.collectAsStateWithLifecycle()
    val active = rememberAudioOutputs().firstOrNull { it.isActive }
    return when {
        cast.connectedName != null -> OutputGlyph(Icons.Rounded.CastConnected, PILL_OUTPUT_WIDE_SIZE)
        watch.active -> OutputGlyph(Icons.Rounded.Watch, PILL_OUTPUT_TALL_SIZE)
        else -> when (active?.kind) {
            // No active row is the phone too — the caption under the pill
            // says "This phone" in the same case. Cast rather than a phone:
            // on the phone itself the button's job is to send it elsewhere.
            null, AudioOutputKind.PHONE -> OutputGlyph(vectorResource(Res.drawable.ic_output_airplay))
            AudioOutputKind.BLUETOOTH -> when (active.form) {
                BluetoothForm.BUDS -> OutputGlyph(vectorResource(Res.drawable.ic_output_buds))
                BluetoothForm.SPEAKER -> OutputGlyph(vectorResource(Res.drawable.ic_output_speaker))
                BluetoothForm.CAR -> OutputGlyph(Icons.Rounded.DirectionsCar)
                // Headphones doubles as the neutral "some audio device" glyph:
                // a device that won't say what it is gets that, not a guess.
                BluetoothForm.HEADPHONES, BluetoothForm.UNKNOWN -> OutputGlyph(Icons.Rounded.Headphones)
            }
            AudioOutputKind.WIRED, AudioOutputKind.USB -> OutputGlyph(Icons.Rounded.Headphones)
            AudioOutputKind.HDMI -> OutputGlyph(Icons.Rounded.Tv, PILL_OUTPUT_WIDE_SIZE)
            AudioOutputKind.OTHER -> OutputGlyph(vectorResource(Res.drawable.ic_output_speaker))
        }
    }
}

/** An output glyph and the size that makes it match the others — see [PILL_OUTPUT_SIZE]. */
private data class OutputGlyph(val icon: ImageVector, val size: Dp = PILL_OUTPUT_SIZE)

/**
 * One control inside a [Pill] — [BottomGlyph]'s twin, squared off.
 *
 * Same behaviour down to the tap window, and deliberately not the same
 * composable: a glyph's highlight is a circle sized to itself, and a segment's
 * has to fill its share of the capsule edge to edge or the join stops reading
 * as one.
 */
@Composable
private fun PillSegment(
    contentDescription: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    iconSize: Dp = PILL_ICON_SIZE,
    label: String? = null,
    trailingLabel: String? = null,
    highlighted: Boolean = false,
    haptic: Haptic = Haptic.Tap,
    loading: Boolean = false,
    fluidPress: Boolean = false,
    /** See [BottomGlyph], where the same window means the same thing. */
    tapWindowMs: Long = 0L,
    /** Per-segment override — see [OutputPartyPill]'s three-up capsule. */
    width: Dp = PILL_SEGMENT_WIDTH,
) {
    val haptics = rememberHaptics()
    val lastTap = remember { mutableLongStateOf(-tapWindowMs) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .width(width)
            .height(BOTTOM_ACTION_SIZE)
            .then(if (fluidPress) Modifier.fluidPress(interaction) else Modifier)
            .background(if (highlighted) LocalPlayerTint.current.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = !loading,
            ) {
                val now = uptimeMillis()
                if (now - lastTap.longValue >= tapWindowMs) {
                    lastTap.longValue = now
                    haptics.play(haptic)
                    onClick()
                }
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        val tint = LocalPlayerTint.current.copy(alpha = if (highlighted) 1f else 0.75f)
        Crossfade(
            targetState = loading,
            animationSpec = tween(durationMillis = 200),
            label = "pillSegmentLoading",
        ) { isLoading ->
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(17.dp),
                    color = LocalPlayerTint.current,
                    strokeWidth = 2.dp,
                )
            } else if (icon != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The size travels with the icon, so the outgoing glyph
                    // fades at its own size rather than the incoming one's.
                    Crossfade(
                        targetState = icon to iconSize,
                        animationSpec = tween(durationMillis = 200),
                        label = "pillSegmentIcon",
                    ) { (currentIcon, currentSize) ->
                        Icon(
                            imageVector = currentIcon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(currentSize),
                        )
                    }
                    if (trailingLabel != null) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = trailingLabel,
                            color = tint,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else if (label != null) {
                Text(
                    text = label,
                    color = tint,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** The three fields of a party the player draws — see [OutputPartyPill]. */
private data class PartyBadge(
    val inParty: Boolean,
    val members: Int,
    val hostFirstName: String?,
)

private fun PartyUi.badge(): PartyBadge = PartyBadge(
    inParty = inParty,
    members = members.size,
    hostFirstName = members.firstOrNull(PartyMember::isHost)
        ?.displayName
        ?.trim()
        ?.split(Regex("\\s+"))
        ?.firstOrNull()
        ?.takeIf { it.isNotBlank() },
)

/**
 * Whether the host has taken control of the party this device is listening in.
 *
 * Same `distinctUntilChanged` treatment as [rememberPartyBadge], and for the
 * same reason: this answer changes about twice a party, while the state it is
 * read from is replaced every few seconds.
 *
 * @see ListenTogether.State.controlsLocked
 */
@Composable
internal fun rememberControlsLocked(): Boolean {
    val locked = remember {
        PlayerPlatform.host.party.map { it.controlsLocked }.distinctUntilChanged()
    }
    return locked
        .collectAsStateWithLifecycle(initialValue = PlayerPlatform.host.party.value.controlsLocked)
        .value
}

/**
 * [PartyBadge] as it changes, and only when it actually does.
 *
 * `distinctUntilChanged` is the point of this: the party's own state is
 * replaced on every heartbeat and every position report, none of which move any
 * of these three fields.
 */
@Composable
private fun rememberPartyBadge(): PartyBadge {
    val badges = remember {
        PlayerPlatform.host.party.map { it.badge() }.distinctUntilChanged()
    }
    return badges
        .collectAsStateWithLifecycle(initialValue = PlayerPlatform.host.party.value.badge())
        .value
}

/**
 * Small marks on the corner of the queue glyph saying which playback modes are
 * on — shuffle, repeat (with a 1 for repeat-one) — so the state is visible
 * without opening the queue. Nothing at all while both are off.
 */
@Composable
private fun QueueModeBadges(
    shuffleEnabled: Boolean,
    repeatMode: Int,
    visibility: Float,
    modifier: Modifier = Modifier,
) {
    if (visibility <= 0.001f) return
    val tint = LocalPlayerTint.current
    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = visibility
                scaleX = 0.6f + 0.4f * visibility
                scaleY = 0.6f + 0.4f * visibility
            }
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.34f))
            .size(22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Only one badge at a time. Priority: repeat-one, then shuffle,
        // then repeat-all.
        val badgeIcon = when {
            repeatMode == RepeatModes.ONE -> AudifyIcons.RepeatOne
            shuffleEnabled -> AudifyIcons.Shuffle
            repeatMode != RepeatModes.OFF -> AudifyIcons.Repeat
            else -> null
        }
        if (badgeIcon != null) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun BottomGlyph(
    icon: ImageVector?,
    contentDescription: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    haptic: Haptic = Haptic.Tap,
    label: String? = null,
    fluidPress: Boolean = false,
    iconSize: Dp = BOTTOM_ICON_SIZE,
    /**
     * Shortest gap between taps that both reach [onClick]. A tap inside the
     * window of the last one is dropped whole — haptic included, so a swallowed
     * tap doesn't buzz as though something happened. The default lets every tap
     * through: only the glyphs whose work is too heavy to repeat at finger speed
     * ask for a window.
     */
    tapWindowMs: Long = 0L,
) {
    val haptics = rememberHaptics()
    // Read only from the click handler, never during composition, so writing it
    // costs no recomposition. Starts a full window in the past so the first tap
    // is never the one that gets swallowed.
    val lastTap = remember { mutableLongStateOf(-tapWindowMs) }
    val tileColor = LocalPlayerTint.current.copy(alpha = BOTTOM_ACTIVE_TILE_ALPHA)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(BOTTOM_ACTION_SIZE)
            .then(
                if (fluidPress) Modifier.fluidPress(interaction)
                else Modifier.microPressScale(interactionSource = interaction),
            )
            // Lit, Apple's way: a rounded tile with the glyph cut out of it, the
            // artwork showing through. The glyph is drawn first and the tile over
            // it with SrcOut, which keeps the tile only where the glyph is not.
            // Offscreen only while lit, so an unlit glyph costs no extra layer.
            .then(
                if (highlighted) {
                    Modifier
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val side = BOTTOM_ACTIVE_TILE_SIZE.toPx()
                            val corner = BOTTOM_ACTIVE_TILE_CORNER.toPx()
                            drawRoundRect(
                                color = tileColor,
                                topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f),
                                size = Size(side, side),
                                cornerRadius = CornerRadius(corner, corner),
                                blendMode = BlendMode.SrcOut,
                            )
                        }
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                val now = uptimeMillis()
                if (now - lastTap.longValue >= tapWindowMs) {
                    lastTap.longValue = now
                    haptics.play(haptic)
                    onClick()
                }
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        val tint = LocalPlayerTint.current.copy(alpha = if (highlighted) 1f else 0.75f)
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        } else if (label != null) {
            Text(
                text = label,
                color = tint,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Fluid press feedback: the control squishes under the finger and springs back
 * with a little overshoot, while a soft halo blooms behind it and fades out.
 */
@Composable
private fun Modifier.fluidPress(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val squish by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 420f),
        label = "fluidPressSquish",
    )
    val halo by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(if (pressed) 120 else 320, easing = FastOutSlowInEasing),
        label = "fluidPressHalo",
    )
    val tint = LocalPlayerTint.current
    return this
        .drawBehind {
            if (halo > 0.001f) {
                drawCircle(
                    color = tint.copy(alpha = 0.18f * halo),
                    radius = size.minDimension / 2f * (0.55f + 0.45f * halo),
                )
            }
        }
        .graphicsLayer {
            scaleX = 1f - 0.16f * squish
            scaleY = 1f - 0.24f * squish
        }
}

/** A credit that links somewhere, when [browseId] is known. */
internal fun Modifier.opensPage(browseId: String?, onOpen: (String) -> Unit): Modifier =
    if (browseId == null) {
        this
    } else {
        clip(LinkPressShape).clickable { onOpen(browseId) }
    }

/**
 * The press shape of anything in the player that links somewhere.
 *
 * Shared with [opensPage] so a credited name inside the artist line and a whole
 * title row above it answer a finger the same way, rather than one drawing a
 * rounded ripple and the other a square one.
 */
private val LinkPressShape = RoundedCornerShape(6.dp)

/** How fast the title/artist marquee crawls — unhurried, not a ticker. */
private const val MARQUEE_DP_PER_SEC = 26f

/** Clear air between the tail of the line and the copy chasing it round. */
private val MARQUEE_GAP = 48.dp

/** How long a line sits back at its start before the next pass — the "5 seconds" rest. */
private const val MARQUEE_REST_MS = 5_000L

/** Artist's head start is ceded to the title when both are scrolling, so they don't start as one block. */
internal const val MARQUEE_ARTIST_STAGGER_MS = 3_000L



/**
 * A single line of text that scrolls in place, only when it is too long for
 * [modifier]'s width to show in full.
 *
 * Idle text never animates — the scroll only kicks in once measurement proves
 * an ellipsis would otherwise be needed. When it does, the line is drawn twice
 * with [MARQUEE_GAP] between the copies and the pair is crawled leftwards by
 * exactly one copy-plus-gap: the trailing copy chases the leading one in from
 * the right and lands precisely where it started, so the offset reset at the
 * end of the pass falls under a copy already in position and cannot be seen.
 * The line therefore only ever travels one way — right to left, round and back
 * to its resting place — rather than bouncing back the way it came.
 *
 * A pass is: wait [startDelayMillis] (used to stagger the artist line behind
 * the title), crawl one full loop, then rest [MARQUEE_REST_MS] at the start
 * before going again. [onOverflowChange] reports whether this line is scrolling
 * at all, so a sibling line can decide whether it needs to stagger behind it.
 *
 * A line too long for its width fades out at its end rather than stopping at
 * a hard edge, as Apple's does, and once it is crawling at its start too — see
 * [marqueeFade]. [leading] and [trailing] sit either side of the line,
 * outside the crawl — the explicit badge goes before the title.
 *
 * With [enabled] false the line holds still at its start — no copies, no
 * animation, nothing left running off screen — and only fades at its end.
 */
@Composable
internal fun MarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    startDelayMillis: Long = 0L,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onOverflowChange: (Boolean) -> Unit = {},
    // Room the parent has given this line to its left, out to the screen's edge:
    // the line rests this far in, and crawls and fades out across it.
    edgeBleed: Dp = 0.dp,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    // Without a badge the room sits inside the line's own box, so the crawl and
    // its fade reach the edge. With one, it sits in front of the badge.
    val lineInset = if (leading == null) edgeBleed else 0.dp
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            Spacer(Modifier.width(edgeBleed))
            leading()
            Spacer(Modifier.width(6.dp))
        }
        BoxWithConstraints(Modifier.weight(1f, fill = false).clipToBounds()) {
            val maxWidthPx = constraints.maxWidth - with(density) { lineInset.roundToPx() }
            val layout = remember(text, style, maxWidthPx) {
                textMeasurer.measure(text = text, style = style, maxLines = 1, softWrap = false)
            }
            val overflowing = layout.size.width > maxWidthPx
            val crawls = enabled && overflowing
            LaunchedEffect(crawls) { onOverflowChange(crawls) }

            // One whole copy plus the gap behind it: that is the distance at
            // which the second copy is sitting exactly where the first was.
            val travelPx = if (crawls) {
                layout.size.width + with(density) { MARQUEE_GAP.roundToPx() }
            } else {
                0
            }

            val offsetX = remember { Animatable(0f) }
            LaunchedEffect(text, travelPx, startDelayMillis) {
                offsetX.snapTo(0f)
                if (travelPx <= 0) return@LaunchedEffect
                val pxPerMs = with(density) { MARQUEE_DP_PER_SEC.dp.toPx() } / 1000f
                val scrollMs = (travelPx / pxPerMs).roundToInt().coerceAtLeast(400)
                delay(startDelayMillis)
                while (true) {
                    offsetX.animateTo(-travelPx.toFloat(), tween(scrollMs, easing = LinearEasing))
                    // Invisible: the trailing copy has arrived at the leading
                    // one's starting mark, so the line is already back where
                    // this puts it.
                    offsetX.snapTo(0f)
                    delay(MARQUEE_REST_MS)
                }
            }

            Row(
                // Measured unbounded so the copies actually lay out at their
                // full width, wider than the clipped box around them — bounded,
                // the text is truncated during its own measurement and sliding
                // it sideways just moves an already-cut string.
                modifier = Modifier
                    .marqueeFade(overflowing, travelPx) { offsetX.value }
                    .padding(start = lineInset)
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarqueeLine(text = text, style = style, color = color)
                if (crawls) {
                    Spacer(Modifier.width(MARQUEE_GAP))
                    MarqueeLine(text = text, style = style, color = color)
                }
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

/**
 * A marquee line's fades, where it [overflows] its box: out at its end always,
 * and at its start while it is away from its resting place — in over the first
 * fade's width of a pass of [travelPx] and back out over the last, by when the
 * copy chasing it has arrived where it started. [offset] is read as it draws.
 */
private fun Modifier.marqueeFade(overflows: Boolean, travelPx: Int, offset: () -> Float): Modifier =
    if (!overflows) {
        this
    } else {
        composed {
            val fadePx = with(LocalDensity.current) { LINE_FADE.toPx() }
            fadingEdges(
                LINE_FADE,
                start = {
                    val moved = -offset()
                    minOf(moved, travelPx - moved) / fadePx
                },
                end = { 1f },
            )
        }
    }

/** One copy of a marquee's line, laid out at its full width rather than clipped. */
@Composable
private fun MarqueeLine(text: String, style: TextStyle, color: Color) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
    )
}

/**
 * The artist line: [MarqueeText] again, with every credited name in it tappable.
 *
 * ## Why not a scrolling row of links
 *
 * It was tried, and it is the obvious thing to reach for. It cannot be made to
 * work: a scroll state has to mutate to move the text, and every mutation
 * cancels whatever the finger was doing. With the crawl advancing the row every
 * frame, a tap that landed was a tap on whatever name the crawl had moved a name
 * into the finger's place — tapping "Blacha 2115" opened "Bedoes 2115". The
 * crawl also ran a scroll mutation per frame, which is what stopped a drag from
 * ever holding the row still.
 *
 * [MarqueeText] has neither problem, because it never scrolls anything. It
 * measures the string, draws it twice, and slides the pair with an
 * `Animatable` — no scroll state, no pointer interaction, and a tap lands on the
 * name that is under it. So this is that component, unchanged in every respect
 * that can be seen: same measurement, same clip, same two copies with the same
 * gap, same travel, same pace, same rest, same stagger, same ellipsis-free
 * clipping.
 *
 * The only difference is inside the copies, where the single line of text is now
 * the stretches [creditSegments] cut it into. The stretches are laid out back to
 * back with no gap of their own, so the line measures and draws the same; only
 * the stretches that are credited carry a tap target, and a credit with no
 * channel behind it carries none.
 */
@Composable
internal fun ArtistCreditsMarquee(
    /** The credit line as the source spelled it — this is what gets drawn. */
    text: String,
    credits: List<ArtistCredit>,
    style: TextStyle,
    color: Color,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    startDelayMillis: Long = 0L,
    // As on [MarqueeText]: room to the left, out to the screen's edge.
    edgeBleed: Dp = 0.dp,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val segments = remember(text, credits) { creditSegments(text, credits) }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f, fill = false).clipToBounds()) {
            val maxWidthPx = constraints.maxWidth - with(density) { edgeBleed.roundToPx() }
            // Measured as one string, exactly as the single-line version measured
            // it, so the line starts crawling at the same moment and travels the
            // same distance.
            val layout = remember(text, style, maxWidthPx) {
                textMeasurer.measure(text = text, style = style, maxLines = 1, softWrap = false)
            }
            val overflowing = layout.size.width > maxWidthPx
            val crawls = enabled && overflowing
            val travelPx = if (crawls) {
                layout.size.width + with(density) { MARQUEE_GAP.roundToPx() }
            } else {
                0
            }

            val offsetX = remember { Animatable(0f) }
            LaunchedEffect(text, travelPx, startDelayMillis) {
                offsetX.snapTo(0f)
                if (travelPx <= 0) return@LaunchedEffect
                val pxPerMs = with(density) { MARQUEE_DP_PER_SEC.dp.toPx() } / 1000f
                val scrollMs = (travelPx / pxPerMs).roundToInt().coerceAtLeast(400)
                delay(startDelayMillis)
                while (true) {
                    offsetX.animateTo(-travelPx.toFloat(), tween(scrollMs, easing = LinearEasing))
                    // Invisible, for the reason the single-line version's is: the
                    // trailing copy has arrived where the leading one started.
                    offsetX.snapTo(0f)
                    delay(MARQUEE_REST_MS)
                }
            }

            Row(
                modifier = Modifier
                    .marqueeFade(overflowing, travelPx) { offsetX.value }
                    .padding(start = edgeBleed)
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CreditLine(segments = segments, style = style, color = color, onOpenArtist = onOpenArtist)
                if (crawls) {
                    Spacer(Modifier.width(MARQUEE_GAP))
                    CreditLine(segments = segments, style = style, color = color, onOpenArtist = onOpenArtist)
                }
            }
        }
    }
}

/**
 * One copy of the credit line: its stretches laid end to end, each credited one
 * tappable.
 *
 * No padding and no gap around a name, because any air of the project's own
 * would be air the single-line version never had — a name's tap target is its
 * glyphs, which is what the title above it does too.
 */
@Composable
private fun CreditLine(
    segments: List<CreditSegment>,
    style: TextStyle,
    color: Color,
    onOpenArtist: (browseId: String?, name: String) -> Unit,
) {
    segments.forEach { segment ->
        val credit = segment.credit
        Text(
            text = segment.text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = if (credit == null) {
                Modifier
            } else {
                Modifier
                    // The same shape a whole linked row presses with, so a name
                    // answers a finger the way the title above it does.
                    .clip(LinkPressShape)
                    // Tappable even with no channel behind it. YouTube links the
                    // credited artists inconsistently — the same album leaves
                    // one name linked and another not — so a name without an id
                    // is a name the reader still expects to be able to open, and
                    // the host resolves it by asking for that exact name and
                    // opening only what answers to it exactly.
                    .clickable { onOpenArtist(credit.browseId, credit.name) }
            },
        )
    }
}

/**
 * Measure a child wider than its slot by [gutter] on each side and place it back
 * over that margin, still reporting the original width to the parent.
 *
 * The lists are the only things in the player you can scroll, and the side
 * padding left a strip of bare sheet down each edge. A finger that drifted into
 * one scrolled nothing and closed the player instead. Matching content padding
 * puts every row back exactly where it was drawn, so this is invisible.
 */
internal fun Modifier.bleedHorizontally(gutter: Dp): Modifier = layout { measurable, constraints ->
    val extra = gutter.roundToPx() * 2
    val widened = if (constraints.hasBoundedWidth) {
        constraints.copy(
            minWidth = constraints.minWidth + extra,
            maxWidth = constraints.maxWidth + extra,
        )
    } else {
        constraints
    }
    val placeable = measurable.measure(widened)
    val width = (placeable.width - extra).coerceAtLeast(0)
    layout(width, placeable.height) {
        placeable.place(-(placeable.width - width) / 2, 0)
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return "%d:%02d".format(Locale.ROOT, minutes, seconds)
}

/**
 * Display the codec and resolution the active decoder reports receiving.
 *
 * Deliberately uses the measured renderer format in NerdStats, never the
 * provider's claimed StreamFormat, so a source label cannot manufacture a
 * FLAC badge. Shared by every player surface using PlayerControls.
 */
private fun confirmedLosslessLabel(stats: NerdStats.Snapshot): String {
    val codec = NerdStats.codecLabel(stats.mimeType)
    val resolution = buildList {
        stats.bitDepth?.takeIf { it > 0 }?.let { add("${it}-bit") }
        stats.sampleRateHz?.takeIf { it > 0 }?.let { rate ->
            val whole = rate / 1_000
            val tenth = (rate % 1_000) / 100
            add(if (tenth == 0) "${whole} kHz" else "${whole}.${tenth} kHz")
        }
    }
    return when {
        codec != null && resolution.isNotEmpty() -> "$codec · ${resolution.joinToString(" / ")}"
        codec != null -> "$codec · ${if (stats.isHiRes) "Hi-Res Lossless" else "Lossless"}"
        stats.isHiRes -> "Hi-Res Lossless"
        else -> "Lossless"
    }
}

/**
 * The gap between the two timestamps under the seek bar: just the "Lossless"
 * badge when one applies, and nothing otherwise. The stats line that used to
 * fall back to lives inside the sleeve now (see the bottom-centre overlay on
 * the artwork Box above), so there is no tap here to swap it in — the two say
 * the same thing at different resolutions, both read off the stream being
 * decoded rather than off what a source offered to send.
 */
@Composable
private fun LosslessOrStats(
    isLoading: Boolean,
    stillRacing: Boolean,
    losslessRequested: Boolean,
    nerdStats: NerdStats.Snapshot?,
    dolbyAtmosActive: Boolean,
    modifier: Modifier = Modifier,
) {
    when {
        // Still resolving — either the player itself is buffering, or a
        // module is still racing YouTube for this track in the background
        // (see [NerdStats.racingLossless]) even though YouTube already won
        // and is audible. Either way nothing measured yet to confirm with,
        // so this is a statement of intent, not a result — no shimmer, so
        // it never reads as "confirmed" before it is.
        // [stillRacing] on its own, not gated on the lossless preference: a
        // module outranks YouTube on the strength of the source order alone,
        // so the lookup runs — and can come back lossless — with that switch
        // off. Gating this on it left the badge blank through the wait and
        // then jumped straight to "Hi-Res Lossless".
        // The [isLoading] half is gated on `nerdStats == null` rather than
        // `nerdStats?.isLossless != true`: `isLoading` is just
        // `STATE_BUFFERING`, which a seek trips for a track whose quality
        // question was already settled — swallowing back into cache still
        // rebuffers. Gating on `!= true` read that rebuffer as "resolving"
        // again and flashed "Upgrading Quality" over a track already known
        // to be, say, Hi-Quality with no lossless copy anywhere. Once
        // [nerdStats] exists there is something measured to show instead, so
        // only a genuinely unmeasured track — or a real race via
        // [stillRacing] — earns this label.
        (stillRacing && nerdStats?.isLossless != true) ||
            (isLoading && losslessRequested && nerdStats == null) -> LosslessLabel(
            text = stringResource(Res.string.upgrading_quality),
            iconPainter = painterResource(Res.drawable.ic_lossless),
            // Breathes for as long as the search runs: a wait, not a result,
            // and the one badge state that is still going to change.
            pulsing = true,
            animated = false,
            modifier = modifier,
        )
        nerdStats?.isLossless == true -> LosslessLabel(
            // Same line Tidal, Qobuz and Apple Music draw it at — see
            // [NerdStats.Snapshot.isHiRes].
            text = confirmedLosslessLabel(nerdStats),
            iconPainter = painterResource(Res.drawable.ic_lossless),
            // Keep the confirmed format badge steady. The old perpetual
            // shimmer made the quality indicator look unstable while the
            // actual decoder format was already settled.
            animated = false,
            modifier = modifier,
        )
        nerdStats?.isDolbyAtmos == true || dolbyAtmosActive -> LosslessLabel(
            text = "Dolby Atmos",
            animated = true,
            iconPainter = painterResource(Res.drawable.ic_dolby_atmos),
            modifier = modifier,
        )
        // Lossy, but the good end of lossy — a module's 320kbps tier, which
        // for a great many tracks is the best copy that exists anywhere the
        // app can reach. See [NerdStats.Snapshot.isHiQuality].
        nerdStats?.isHiQuality == true -> LosslessLabel(
            text = stringResource(Res.string.high_quality),
            animated = false,
            iconPainter = rememberVectorPainter(Icons.Rounded.Headphones),
            // A Material glyph's own size is 24dp; the badge's are drawn small.
            iconSize = 13.dp,
            modifier = modifier,
        )
        // Below that, no badge: "Medium Quality" and "Data Saver" are gone.
        // The space under the bar is kept for what is worth announcing.
        else -> {}
    }
}

/** A quality glyph ahead of the status label. */
@Composable
private fun LosslessLabel(
    text: String,
    animated: Boolean,
    iconPainter: Painter,
    modifier: Modifier = Modifier,
    /** Fades the whole label in and out, for a state that is still in progress. */
    pulsing: Boolean = false,
    /** Unspecified draws [iconPainter] at its own size. */
    iconSize: Dp = Dp.Unspecified,
) {
    // Only while asked for, and not at all under "Reduce animation": the
    // label then just holds still, which says "waiting" well enough.
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val pulse = if (pulsing && !reduceAnimation) {
        rememberInfiniteTransition(label = "upgradingPulse").animateFloat(
            initialValue = 1f,
            targetValue = UPGRADING_PULSE_LOW,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = UPGRADING_PULSE_MS, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "upgradingPulseAlpha",
        )
    } else {
        null
    }
    Row(
        // Read in the layer, so a frame of the pulse is a redraw of this one
        // label — no recomposition, no relayout. ModulateAlpha fades each draw
        // call in place rather than through an offscreen buffer: the glyph and
        // the word never overlap, so there is nothing a buffer would fix.
        modifier = modifier.graphicsLayer {
            alpha = pulse?.value ?: 1f
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = LocalPlayerTint.current.copy(alpha = if (animated) 0.7f else 0.45f)
        // At the drawable's own size — the wave is wide, the double-D
        // nearly square, and one box squashed one of them.
        Icon(
            painter = iconPainter,
            contentDescription = null,
            tint = tint,
            modifier = if (iconSize.isSpecified) Modifier.size(iconSize) else Modifier,
        )
        Spacer(Modifier.width(4.dp))
        if (animated) {
            ShimmerText(text = text)
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    // This badge sits between two time labels in a narrow
                    // player row. A slightly smaller fixed size is preferable
                    // to ellipsizing the final word (notably "High quality").
                    fontSize = 10.5.sp,
                ),
                color = LocalPlayerTint.current.copy(alpha = 0.45f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

/**
 * "Lossless", with a highlight band sweeping left to right across it every
 * three seconds — confirmed, not just claimed, so it's worth the shine.
 *
 * The band's width is measured off the text itself via [onSizeChanged]
 * rather than assumed, so the sweep always clears the word fully at both
 * ends instead of being sized for whatever length happened to be typical.
 *
 * [style] and [baseAlpha] default to the quality badge's own look; the output
 * caption under the transport passes its own so the same sweep can run across
 * a differently-sized, centred line without the badge's styling leaking in.
 */
@Composable
private fun ShimmerText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Medium,
        fontSize = (MaterialTheme.typography.labelMedium.fontSize.value + BADGE_SIZE_BUMP).sp,
    ),
    baseAlpha: Float = 0.55f,
) {
    val transition = rememberInfiniteTransition(label = "lossless-shimmer")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lossless-shimmer-progress",
    )
    val tint = LocalPlayerTint.current
    val baseColor = tint.copy(alpha = baseAlpha)
    // The glyphs are laid out and drawn once, in the plain tint, and the moving
    // band is painted over them in the draw phase with SrcIn — which keeps the
    // glyphs' coverage and takes the gradient's colour, the same pixels a
    // brush in the text style draws. As a brush the band was part of the
    // style, so every frame of the sweep recomposed the text for the whole
    // length of a lossless track.
    Text(
        text = text,
        style = style,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val width = size.width
                val band = width * 0.6f
                val center = -band + progress.value * (width + 2 * band)
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(0f to baseColor, 0.5f to tint, 1f to baseColor),
                        start = Offset(center - band, 0f),
                        end = Offset(center + band, 0f),
                    ),
                    blendMode = BlendMode.SrcIn,
                )
            },
    )
}

/**
 * "FLAC · 24-bit · 96.0 kHz · 4608 kbps · Stereo" — whichever of those the
 * player has actually reported. A figure it hasn't is dropped rather than
 * filled in, so a short line means little was known, never that something was
 * invented.
 *
 * Bitrate is stated for a lossless stream too, and is the rate its samples
 * decode to — 1411 for 16-bit/44.1kHz, 4608 for 24-bit/96kHz. It is the same
 * figure Tidal, Qobuz and Apple Music print next to a lossless track, and the
 * one a listener can carry from track to track; a FLAC's compressed rate
 * cannot, because it says more about how compressible that recording was than
 * about the copy being played.
 */
@Composable
private fun NerdStats.Snapshot.describe(): String? {
    val parts = buildList {
        codecLabel(mimeType)?.let(::add)
        bitDepth?.let { add(stringResource(Res.string.bit_depth, it)) }
        sampleRateHz?.let { add(NerdStats.megahertzLabel(it) ?: "%.1f kHz".format(Locale.ROOT, it / 1000f)) }
        bitrateKbps?.let { add("$it kbps") }
        channels?.let {
            add(
                when (it) {
                    1 -> stringResource(Res.string.mono)
                    2 -> stringResource(Res.string.stereo)
                    else -> stringResource(Res.string.channel_count, it)
                },
            )
        }
    }
    return parts.joinToString(" · ").takeIf { it.isNotEmpty() }
}

/** The codec under its usual name rather than its MIME type. */
private fun codecLabel(mimeType: String?): String? = when {
    mimeType == null -> null
    mimeType.endsWith("opus") -> "Opus"
    mimeType.endsWith("mp4a-latm") -> "AAC"
    mimeType.endsWith("vorbis") -> "Vorbis"
    mimeType.endsWith("mpeg") -> "MP3"
    mimeType.endsWith("flac") -> "FLAC"
    mimeType.endsWith("alac") -> "ALAC"
    else -> mimeType.substringAfter('/').uppercase(Locale.ROOT)
}

/** Wording for the stats line; see [TrackAnalysisState]. */
@Composable
private fun TrackAnalysisState.localizedLabel(): String = when (this) {
    TrackAnalysisState.ANALYSED -> stringResource(Res.string.analysis_complete)
    TrackAnalysisState.REFINING -> stringResource(Res.string.analysis_refining)
    TrackAnalysisState.ANALYSING -> stringResource(Res.string.analysis_in_progress)
    TrackAnalysisState.WAITING -> stringResource(Res.string.waiting)
    TrackAnalysisState.FAILED -> stringResource(Res.string.failed)
}
