package com.music.audify.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.Constraints
import com.music.audify.ui.graphics.FADE_CURVE_STOPS
import com.music.audify.ui.graphics.smootherStep
import com.music.audify.playback.PlaybackPosition
import com.music.audify.sharedui.resources.*

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ImageBitmap
import com.music.audify.ui.components.TrackTextSwitch
import com.music.audify.ui.components.VideoThumbnails
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import com.music.audify.ui.theme.rememberPlayerTint
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.channels.Channel
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.delay
import kotlin.math.abs
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Close
import com.music.audify.ui.icons.LocalShareIcon
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.stringArrayResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.animation.core.snap
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.audify.ui.components.ExplicitBadge
import com.music.audify.ui.components.menuAnchor
import com.music.audify.ui.theme.HideStatusBar
import com.music.audify.ui.theme.rememberScreenOrientation
import com.music.audify.ui.theme.StatusBarIcons
import com.music.audify.ui.theme.stableStatusBarInsets
import com.music.audify.ui.theme.rememberArtworkTopBandLuminance
import com.music.audify.ui.theme.topBandScrimAlpha
import com.music.audify.ui.LyricsProviderState
import com.music.audify.ui.haptics.Haptic
import com.music.audify.ui.haptics.rememberHaptics
import com.music.audify.ui.icons.AudifyIcons
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.audify.data.canvas.CanvasSource
import com.music.audify.data.lyrics.LyricLine
import com.music.audify.data.lyrics.LyricsSource
import com.music.audify.data.settings.LastPlayerScreen
import com.music.audify.data.model.LikeStatus
import com.music.audify.data.model.PlaybackSourceType
import com.music.audify.data.model.PLAYER_ART_PX
import com.music.audify.data.model.Song
import com.music.audify.playback.BACK_RESTARTS_AFTER_MS
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import com.music.audify.ui.components.optimizedHazeEffect
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt


/** Collapsed-header geometry, shared by the layout and its animation. */
/**
 * Comfortably over the sleeve's drawn size on a phone, without wasting bytes.
 *
 * A rung on the app-wide ladder rather than a number of the player's own, so a
 * large home-screen widget asks for the same copy — see [PLAYER_ART_PX].
 */
internal const val ART_PX = PLAYER_ART_PX

/**
 * How many further goes a cover that failed to load gets.
 *
 * Small on purpose. This is here for the connection that drops for a moment or
 * the request that loses a race with the app coming back to the foreground, not
 * for a track whose artwork has genuinely gone: past a few tries the answer is
 * not going to change, and the placeholder tile is the honest thing to draw.
 */
internal const val ART_RETRIES = 3

/** How long to leave it before trying a failed cover again. */
internal const val ART_RETRY_DELAY_MS = 1_500L

/**
 * How long a canvas lookup waits for the track's album name before giving up
 * on it. Long enough to cover the album lookup on a normal connection, short
 * enough not to be noticed on a track that has no album to find.
 */
internal const val ALBUM_SETTLE_MS = 700L

/** Long enough for the post-upgrade rollback cue to be noticed without lingering. */
private const val REVERT_CUE_MS = 2_600L

/**
 * How close the player's reported position has to get to a released scrub
 * handle before the handle stops being drawn where it was dropped. Wide enough
 * to swallow a coarse progress tick, tight enough that the handle doesn't hand
 * over while it is still visibly wrong.
 */
internal const val SEEK_SETTLE_TOLERANCE_MS = 1_500L

/**
 * How long that handle is held at the drop point regardless. A backstop, not a
 * schedule: a seek normally settles in a tick or two, and this only decides how
 * long a seek that never settles can freeze the bar for. Generous enough that a
 * slow buffer still hands over smoothly rather than snapping back.
 */
internal const val SEEK_SETTLE_TIMEOUT_MS = 4_000L

private val THUMB_SIZE = 54.dp
private val HEADER_HEIGHT = 60.dp
private val ART_TITLE_GAP = 20.dp

/**
 * How far the title and artist move down on a full-bleed cover when the lyric
 * line is switched off, so they sit closer to the progress bar. The cover's
 * banner and its blur are lengthened by the same amount, which keeps the title
 * inside the blur instead of over the picture.
 */
private val HERO_TITLE_DROP = 32.dp
/** Card (non full-bleed) mode: how far the cover sits lower, as in Apple Music. */
private val CARD_ART_DROP = 27.dp
/** Card (non full-bleed) mode: how far the title, artist, like and more row sits lower. */
private val CARD_TITLE_DROP = 49.dp
/**
 * How long the sleeve takes to travel the whole way between the full player and
 * the queue's header.
 *
 * Spent in proportion rather than in full: a drag released four fifths of the
 * way up has a fifth of the journey left and gets a fifth of the time for it.
 * Only the toggle, which travels end to end, ever spends all of it.
 */
private const val QUEUE_TRAVEL_MS = 420
/**
 * How far up the sleeve has to have been dragged for a release to carry on
 * opening the queue rather than falling back, as a share of the sleeve's travel.
 *
 * Well under half, because the gesture is only ever *started* deliberately —
 * there is nothing else an upward drag on the artwork could have meant — so the
 * doubt a halfway line exists to settle isn't there.
 */
private const val QUEUE_CARRY_FRACTION = 0.3f
/**
 * How fast a release has to be moving, in pixels a second, to decide the queue
 * on its own and overrule [QUEUE_CARRY_FRACTION].
 *
 * A flick is a whole gesture in its own right: it says "open" without ever
 * asking the finger to travel, and the distance it covered is beside the point.
 */
private const val QUEUE_FLICK_VELOCITY = 450f
/**
 * The handle strip above the artwork, which always hands drags to the sheet.
 *
 * It isn't the only place that does — the artwork and the credits under it pass
 * theirs on as well, which is what makes the whole top of the player closable
 * rather than just its topmost 32dp. See the dismiss band in `NowPlayingScreen`.
 */
private val DISMISS_STRIP_HEIGHT = 32.dp
/** The breathing room above the sleeve, needed twice: once to apply, once to measure past. */
private val ART_BOX_TOP_PAD = 8.dp
/**
 * Share of the motion-artwork banner's height given over to its dissolve.
 *
 * Generous on purpose: the banner has no card edge to stop at, so anything
 * short enough to still be reading as artwork where it ends reads as a picture
 * that was cut off rather than one that ran out.
 */
private const val HERO_FADE_FRACTION = 0.42f
/** Kept transparent so the cover remains edge-to-edge, while aiding icon contrast. */
/** A modest floor while a subview replaces the hero with its blurred artwork backdrop. */
private const val SUBVIEW_STATUS_SCRIM_MIN_ALPHA = 0.40f

/**
 * How often the legacy mesh re-reads the colours of a playing Canvas clip.
 *
 * Every three seconds, with the mesh's own fade easing each read into the last
 * so the backdrop arrives at its new colour rather than cutting to it. The read is
 * the expensive half — a texture readback off the GPU — and this is the number
 * that decides how many of them there are; the fade is the cheap half and is
 * over well inside the gap, which leaves the backdrop still for most of it.
 */
private const val MESH_REFRESH_MS = 3_000L

/** How long a full-screen Spotify Canvas holds still after the player has opened. */
private const val SPOTIFY_CANVAS_RESUME_DELAY_MS = 1_000L

/** Tinggi dek kaca Spotify Canvas sebagai bagian dari layar; sama dengan lapisan kaca hidupnya. */
private const val SPOTIFY_DECK_HEIGHT_FRACTION = 0.56f

/** [image] selebar scope, rata atas, rasio aslinya tanpa crop; yang melewati tepi bawah terpotong. */
private fun DrawScope.drawFrameTopAligned(image: ImageBitmap) {
    if (size.width <= 0f || size.height <= 0f) return
    val dstHeight = (size.width * image.height / image.width).roundToInt().coerceAtLeast(1)
    drawContext.canvas.save()
    drawContext.canvas.clipRect(0f, 0f, size.width, size.height)
    drawImage(image = image, dstSize = IntSize(size.width.roundToInt(), dstHeight))
    drawContext.canvas.restore()
}

/** Bentuk klip hero yang sedang tampil, ditulis tiap komposisi dan dibaca saat skip. */
private class HeroClipGeometry {
    var portrait = false
    var bannerHeightPx = 0f
    var fade = 0f
}

/**
 * Frame klip hero di tempat klipnya tadi: scope ini seukuran player, sama dengan view klip.
 * Portrait: selebar isi klip, rata atas, rasio aslinya. Lainnya: selebar player setinggi
 * banner. Tepi bawah dipudarkan seperti klip hidupnya (smootherstep sampai tepi bawah isi).
 */
private fun DrawScope.drawHeldClipFrame(image: ImageBitmap, clip: HeldClipFrame) {
    if (size.width <= 0f || size.height <= 0f || image.width <= 0 || image.height <= 0) return
    val aspect = image.width.toFloat() / image.height
    val width: Float
    val height: Float
    if (clip.portrait) {
        width = minOf(size.width, size.height * aspect)
        height = width / aspect
    } else {
        width = size.width
        height = minOf(clip.bannerHeightPx, size.height)
    }
    if (height <= 0f) return
    drawImage(
        image = image,
        dstOffset = IntOffset(((size.width - width) / 2f).roundToInt(), 0),
        dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
    )
    if (clip.fade > 0.001f) {
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                    val t = i / FADE_CURVE_STOPS.toFloat()
                    t to Color.Black.copy(alpha = 1f - smootherStep(t))
                },
                startY = height * (1f - clip.fade.coerceAtMost(1f)),
                endY = height,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
}

/** [image] filling this scope, centred and cropped as [ContentScale.Crop] would. */
private fun DrawScope.drawCropped(image: ImageBitmap) {
    if (size.width <= 0f || size.height <= 0f) return
    val scale = maxOf(size.width / image.width, size.height / image.height)
    val srcWidth = (size.width / scale).roundToInt().coerceIn(1, image.width)
    val srcHeight = (size.height / scale).roundToInt().coerceIn(1, image.height)
    drawImage(
        image = image,
        srcOffset = IntOffset((image.width - srcWidth) / 2, (image.height - srcHeight) / 2),
        srcSize = IntSize(srcWidth, srcHeight),
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
    )
}

/** An animated cover's frame, and where in its clip it was taken. */
@Immutable
internal class CanvasStill(val url: String, val image: ImageBitmap, val positionMs: Long)

/**
 * The animated cover's frame from where it last held still for the player
 * moving, kept outside the player so it outlives the player closing. One at a
 * time: it is only ever wanted for the clip that is on screen.
 */
internal object CanvasStills {
    var current by mutableStateOf<CanvasStill?>(null)

    /** Lagu pemilik [current]: dipakai selagi klip lagu itu belum selesai dicari di player yang baru dibuka. */
    var songKey: String? = null

    /** Whether [current] is still the clip's frame, rather than one it has played on from. */
    var fresh by mutableStateOf(false)
}

/** The player's side margin. Scrollable panels reach back across it. */
internal val PLAYER_GUTTER = 32.dp
/**
 * How wide the player's content is ever allowed to get. A sleeve and a volume
 * slider stretched right across a tablet aren't a bigger player, just a coarser
 * one; past this the column stops growing and centres itself instead. Phones
 * are narrower than this, so for them it does nothing.
 */
internal val PLAYER_MAX_WIDTH = 560.dp
/**
 * The width from which the player counts as tablet-sized: its backdrop is
 * the full-cover blur in every state, legacy mesh or not, and Settings keeps
 * the full-bleed artwork switch listed — see
 * [fullBleedArtworkAvailable].
 *
 * 700dp is the figure the docked-player layout used to call "tablet sized"
 * (a 360dp page beside a 340dp pane). That layout is gone; the number stays,
 * so removing it moved no breakpoint.
 */
private val TABLET_PLAYER_MIN_WIDTH = 700.dp

/**
 * The least a landscape window has to offer before the player splits into its
 * two columns: enough that each half still holds what it is given — the sleeve
 * above the lyrics / output / queue row on the left, the credits and transport
 * on the right — with the bottom row's three-up capsule still fitting across
 * the narrower half.
 *
 * Low enough to take in a phone turned sideways, which is the point: a phone in
 * landscape and a tablet in landscape are the same shape, and they get the same
 * layout rather than the portrait player squashed into a window it was never
 * drawn for.
 */
private val LANDSCAPE_PLAYER_MIN_WIDTH = 560.dp

/**
 * The artwork's own play/pause/scrub pose in the landscape layout. Three flat
 * scales and one priority rule: paused always wins outright over a scrub in
 * progress, rather than the two combining — there is one artwork, in one of
 * three settled poses, never a blend of two.
 */
private const val ARTWORK_EXPANDED_SCALE = 1f
private const val ARTWORK_PAUSE_SHRINK_SCALE = 0.88f
private const val ARTWORK_DRAG_SHRINK_SCALE = 0.94f

/**
 * The curve and duration those three poses move between — an ease-out cubic
 * over 500ms rather than a spring. A spring reads wrong for a press-and-release
 * gesture specifically: it visibly lags a quick scrub and keeps settling after
 * the finger has already lifted.
 *
 * The phone layout keeps its own bouncy spring ([artScale]) — it is answering a
 * different thing there, a sleeve that also collapses into a header, and the
 * bounce is the signature.
 */
private val ArtworkScaleEasing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
private const val ARTWORK_SCALE_DURATION_MS = 500

/** Retry frame capture across display frames while a Canvas surface is becoming ready. */
private const val PANEL_FRAME_GRAB_ATTEMPTS = 8

/**
 * How far a tall screen is allowed to push the transport from the blocks either
 * side of it.
 *
 * The spare height has to land somewhere, and above and below the play button is
 * where it reads as room rather than as a hole. Past this it stops reading as one
 * group of controls, so the rest goes back to the artwork block.
 */
private val CONTROL_GAP_SPREAD_MAX = 24.dp
/**
 * The spread [NowPlayingScreen] settled on the last time it was laid out.
 *
 * It follows from the window, so it is very nearly the same answer on every open
 * — and the player is torn down with its sheet, so without this the first frame
 * of each open would show the unspread gaps and then step to the real ones. Only
 * a head start: the frame after re-derives it either way. A plain var because
 * that is all it is, a cache of a measurement, not state anything observes.
 */
private var lastControlSpread: Dp = 0.dp

/**
 * Whether the full-bleed banner had settled the last time the player was open
 * — the same kind of head start as [lastControlSpread], for the same reason:
 * the player is torn down with its sheet, and without this every open would
 * start on the card and then grow it out into the banner it was a moment ago.
 */
private var lastHeroSettled = false

/**
 * How much of the sheet's travel the rest of the player has gone by before
 * the artwork arrives at the mini player: it is fully faded with this share of
 * the way still to go.
 */
private const val DOCK_FADE_LEAD = 0.15f

/** How far open the player is when the rest of it (title, controls) is fully solid. */
private const val DOCK_FADE_FULL = 0.6f

/** The least the faded player is drawn at while docking — see the player's fade. */
private const val DOCK_FADE_FLOOR = 1f / 255f

/** Lama clip animasi cover (Apple/Spotify) padam ke thumbnail saat mix/crossfade mulai, dan kembali setelahnya. */
private const val CLIP_MIX_FADE_OUT_MS = 900
private const val CLIP_MIX_FADE_IN_MS = 500

/**
 * Backdrop cover yang diburamkan baru mulai muncul setelah sleeve yang terbang
 * dari mini player melewati titik ini. Sebelumnya backdrop ikut memudar bersama
 * sheet dan terlihat sebagai salinan cover ukuran penuh di belakang cover kecil
 * yang masih terbang (tampak seperti dua cover).
 */
private const val DOCK_BACKDROP_FROM = 0.15f

/** Seberapa jauh drag (0..1 dari mini ke penuh) saat cover sudah selebar panel dan menutup sudutnya. */
private const val DOCK_COVER_FULL_AT = 0.6f

/** Untuk cover kartu (bukan full-bleed): drag sejauh ini sebelum cover mencapai ukuran penuh. */
private const val DOCK_CARD_FULL_AT = 0.9f

/** Smoothstep: membesar bertahap, tidak melonjak di awal drag. */
private fun dockEaseCard(t: Float): Float {
    val x = (t / DOCK_CARD_FULL_AT).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** Untuk thumbnail header (menu lirik/queue): cover ikut panel sampai drag sejauh ini, baru menyatu ke mini. */
private const val DOCK_THUMB_FULL_AT = 0.35f

/** Smoothstep: cover thumbnail tetap di panelnya, baru turun ke mini player di akhir drag. */
private fun dockEaseThumb(t: Float): Float {
    val x = (t / DOCK_THUMB_FULL_AT).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** Drag sejauh ini cover masih seukuran cover mini, supaya muat di panel yang baru setinggi pill. */
private const val DOCK_COVER_START_AT = 0.05f

/**
 * Di awal drag cover kartu ditahan di tengah tinggi panel (jarak atas dan bawah
 * sama). Penuh sejak drag sejauh [DOCK_CENTRE_RISE_AT], bertahan sampai
 * [DOCK_CENTRE_HOLD_TO], lalu lepas bertahap sampai [DOCK_CENTRE_END_AT] ke
 * jalur terbang biasa. Di 0 pengaruhnya 0, jadi cover tidak melompat dari mini.
 */
private const val DOCK_CENTRE_RISE_AT = 0.06f
private const val DOCK_CENTRE_HOLD_TO = 0.30f
private const val DOCK_CENTRE_END_AT = 0.70f

/**
 * Cover kartu tidak boleh melayang di atas posisi akhirnya relatif terhadap
 * sheet (centring dan kaki yang ditahan di mini player mengangkatnya), lalu
 * turun lagi di ujung. Dari [DOCK_SETTLE_FROM] sampai [DOCK_SETTLE_TO] terbuka,
 * cover ditarik pelan ke posisi akhirnya; setelah itu ia naik bersama sheet.
 */
private const val DOCK_SETTLE_FROM = 0.30f
private const val DOCK_SETTLE_TO = 0.60f

private fun dockSmooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Smoothstep: 0 di mini player dan sampai [DOCK_COVER_START_AT], 1 begitu drag melewati
 * [DOCK_COVER_FULL_AT]. Tertunda di awal supaya cover tidak lebih besar dari panelnya.
 */
private fun dockEase(t: Float): Float {
    val x = ((t - DOCK_COVER_START_AT) / (DOCK_COVER_FULL_AT - DOCK_COVER_START_AT)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/**
 * Posisi/ukuran cover terbang (canvas maupun thumbnail biasa) di antara mini
 * player dan sleeve. Mengikuti kurva lebar panel, jadi cover tidak turun ke
 * mini player selagi panel masih lebar.
 */
private fun dockFlyEase(t: Float): Float =
    panelWideEase(t) * dockSmooth(t / DOCK_FLY_SOFT_START_AT)

/**
 * Drag sejauh ini cover terbang dilandaikan dulu (kemiringan 0 di awal), supaya
 * tidak melonjak di 10% pertama drag. Setelahnya sama dengan [panelWideEase].
 */
private const val DOCK_FLY_SOFT_START_AT = 0.3f

/**
 * The share of the sheet's travel the artwork rides on its way to the cover. All
 * of it bowed the path below the straight line and cut the cover's foot off at
 * the panel's edge; a quarter keeps it close to a straight line.
 */
private const val DOCK_RIDE_SHARE = 1f

/**
 * Jarak antara kaki cover terbang (tanpa canvas) dan tepi bawah panel selagi
 * panel di-drag. Jarak ini tumbuh dari 0 di mini player sampai penuh pada
 * [DOCK_GAP_FULL_AT] terbuka, jadi cover tetap mendarat pas di mini player.
 */
private val DOCK_PANEL_BOTTOM_GAP = 14.dp
private const val DOCK_GAP_FULL_AT = 0.3f

/**
 * How much of the way to its target the artwork's ride share moves each frame.
 * Switching the share outright whenever the sheet changed direction put the
 * cover on a different path for the same sheet position: drag up and it was
 * here, drag down and it was somewhere else.
 */
private const val DOCK_RIDE_EASE = 0.2f

/**
 * The title row, drawn over the flying artwork while docking: gone by this
 * far open, and solid [DOCK_TITLE_SOLID_SPAN] further on.
 */
private const val DOCK_TITLE_GONE = 0.2f
private const val DOCK_TITLE_SOLID_SPAN = 0.15f

/**
 * Where, as the player docks, the clip's frame starts to dissolve into the
 * plain thumbnail the mini player's cover shows, and how much of the trip the
 * dissolve takes. Whole thumbnail by the time the cover is reached.
 */
private const val DOCK_ART_SWAP_FROM = 0.15f
private const val DOCK_ART_SWAP_SPAN = 0.15f

/** Arah membuka (mini ke big): thumbnail cepat berganti ke frame canvas selagi cover masih kecil. */
private const val DOCK_ART_SWAP_OPEN_FROM = 0.2f
private const val DOCK_ART_SWAP_OPEN_SPAN = 0.2f

/**
 * What one frame of docking into the mini player worked out — see
 * [PlayerDock]. Written while the sleeve is laid out and read further down
 * the same frame, by the tile inside the sleeve and by the player's draw; plain
 * fields rather than state, because nothing should recompose or re-lay out for
 * them — the sheet's offset already drives every frame that reads them.
 */
private class DockFrame {
    /**
     * Where the player sits on screen with the sheet fully open. State, the
     * one field here that is: it arrives a frame after the sheet first lays
     * out, and the frame it arrives in has to hear about it.
     */
    var anchor: Offset? by mutableStateOf(null)
    /** The player's size [anchor] was measured at. */
    var anchorFor = IntSize.Zero
    /** The mini player's cover, in the sleeve's box. */
    var miniInBox: Rect? = null
    /** The sheet's offset this frame, in the whole pixels it is placed at. */
    var offset = 0f
    /** The offset one frame earlier, for telling which way the sheet is going. */
    var lastOffset = Float.NaN
    /** Whether the sheet last moved up (opening) rather than down (closing). */
    var opening = true
    /** How much of that the artwork rides — see `dockRide`. */
    var ride = 0f
    /** The share of [ride] in force, eased between opening's and closing's. */
    var rideShare = 1f
    /** Whether the sleeve recorded itself into the sleeve layer on its last draw. */
    var recorded = false
    /** The sleeve as laid out, in the same box. */
    var sleeve: Rect = Rect.Zero
    /**
     * The sleeve's corner as a shape, made again only when its radius moves:
     * both of the sleeve's clipping layers ask for it, on every frame of any
     * transition, and an unchanged radius needs no new shape.
     */
    private var cornerRadius = Dp.Unspecified
    private var corner: Shape = RectangleShape
    fun cornerShape(radius: Dp): Shape {
        if (radius != cornerRadius) {
            cornerRadius = radius
            corner = RoundedCornerShape(radius)
        }
        return corner
    }
    /** Where the sleeve's pixels land in the player, for drawing it on top. */
    var portalLeft = 0f
    var portalTop = 0f
    /**
     * How much smaller than laid out the sleeve is drawn there. Always 1 for
     * the portrait sleeve, which is re-laid out at its size each frame; the
     * landscape one keeps its layout and is scaled down onto the cover.
     */
    var portalScale = 1f
    /** The player itself, for placing the landscape sleeve within it. */
    var host: LayoutCoordinates? = null
    /** The landscape sleeve, as last placed. */
    var landscapeArt: LayoutCoordinates? = null
    /** The title and menu row, as last placed — drawn above the flying artwork. */
    var titleRow: LayoutCoordinates? = null
    /** The handle strip at the top, as last placed — drawn above the flying artwork too. */
    var strip: LayoutCoordinates? = null
}

/**
 * One frame of the landscape sleeve's trip to the mini player: where it is
 * drawn in the player, and how small. See `landscapeDockPose`.
 */
private class LandscapeDockPose(val left: Float, val top: Float, val scale: Float)

/**
 * Isi panel lirik lagu yang sedang tampil. Hanya ditulis dari SideEffect saat
 * [trackId] masih sama dengan lagu yang diputar, jadi saat lagu berganti ia
 * masih memegang lirik lagu lama sampai panel selesai memudar.
 */
private class LyricsHold(var trackId: String) {
    var lines: List<LyricLine> = emptyList()
    var subLines: List<LyricLine>? = null
    var looking: Boolean = true
}

/** Salinan [LyricsHold] yang dipakai panel selama memudar keluar. */
private class LyricsExit(
    val trackId: String,
    val lines: List<LyricLine>,
    val subLines: List<LyricLine>?,
    val looking: Boolean,
)

/** The placeholder tile's corners — one shape, not a new one every frame it moves. */
private val TileShape = RoundedCornerShape(8.dp)

/**
 * [content], for as long as [shown] says so.
 *
 * Asked in a scope of its own, which is the whole point: the player's
 * collapse thresholds flip partway through a moving sleeve, and read where the
 * gated thing sits — in the player's own body, or in the box around the
 * artwork — each flip recomposed all of that on a frame of the movement, for
 * one caption or one line of stats coming or going.
 */
@Composable
private fun WhileShown(shown: () -> Boolean, content: @Composable () -> Unit) {
    if (shown()) content()
}

/**
 * Whether the full-bleed artwork switch is worth listing in Settings for a
 * window this wide. Public so the settings sheet can leave the switch out
 * entirely where it would do nothing.
 *
 * A window narrow enough that the player fills it is where the setting
 * acts: edge to edge there means the artwork *is* the screen. The tablet
 * half is left from the docked player, whose phone-width pane ran the
 * artwork edge to edge too; with the pane gone the portrait player no
 * longer goes full bleed at these widths, but the switch is still listed
 * there, unchanged, until that is decided on its own.
 */
fun fullBleedArtworkAvailable(windowWidth: Dp): Boolean =
    playerFillsWindow(windowWidth) || tabletSizedPlayer(windowWidth)

/** A portrait music video's still cover may use the phone's full-bleed artwork layout. */
internal fun videoStillArtworkUsesFullBleed(
    videoMode: Boolean,
    enabled: Boolean,
    windowWidth: Dp,
    windowHeight: Dp,
): Boolean = videoMode && enabled && windowWidth <= windowHeight && playerFillsWindow(windowWidth)

/**
 * Whether a player given the whole of a window this wide is still narrow enough
 * to run its artwork edge to edge.
 */
private fun playerFillsWindow(windowWidth: Dp): Boolean =
    windowWidth <= PLAYER_MAX_WIDTH + PLAYER_GUTTER * 2

/**
 * Whether the player is tablet-sized — see [TABLET_PLAYER_MIN_WIDTH].
 *
 * [windowWidth] is the width of the *window*, measured rather than read off
 * `Configuration.screenWidthDp`: in a freeform or desktop window that can
 * report the display instead of the window, and it lands a beat late when
 * the window is dragged.
 */
private fun tabletSizedPlayer(windowWidth: Dp): Boolean =
    windowWidth >= TABLET_PLAYER_MIN_WIDTH

/**
 * Whether the player takes its landscape shape: the sleeve and the lyrics /
 * output / queue row in the left column, and the right column showing the
 * credits and transport, the lyrics or the queue — one of the three at a time.
 *
 * The same answer for a tablet and a phone on its side. Both are asked the
 * same question, the window's own proportions, rather than what kind of
 * device this is.
 *
 * Width alone isn't enough: a tablet held upright can be as wide as a phone
 * held sideways, and the two-column layout is a landscape shape, not a "wide
 * enough" one. Upright, every device gets the portrait player — a tall window
 * is the shape it was drawn for.
 */
fun landscapePlayerAvailable(windowWidth: Dp, windowHeight: Dp): Boolean =
    windowWidth > windowHeight && windowWidth >= LANDSCAPE_PLAYER_MIN_WIDTH

/** How long the player stands under the lyrics untouched before standing down. */
private const val LYRICS_CONTROLS_IDLE_MS = 5_000L
/** Default Spotify Canvas delay before its optional automatic collapse. */
private const val SPOTIFY_CANVAS_CONTROLS_IDLE_MS = 5_000L
/** Sisa durasi lagu saat kontrol canvas Spotify dipaksa muncul dan dikunci terbuka. */
private const val SPOTIFY_CANVAS_END_REVEAL_MS = 12_000L
/** One shared travel time keeps the deck, credits and stats moving as a unit. */
private const val SPOTIFY_CANVAS_CONTROLS_ANIMATION_MS = 420
/** The deck's fade back in on returning from lyrics or the queue. */
private const val PLAYER_DECK_FADE_IN_MS = 700
/** Shared top-only scrim transition for the Canvas lower deck. */
private const val SPOTIFY_DECK_TOP_FADE_FRACTION = 0.28f

// The lower glass and the controls use one piece of motion. Keeping the slide
// specification here prevents a busy frame from exposing slightly different
// timings between the surface and the player drawn over it.
private fun playerDeckSlideIn() = slideInVertically(
    animationSpec = tween(
        SPOTIFY_CANVAS_CONTROLS_ANIMATION_MS,
        easing = FastOutSlowInEasing,
    ),
    initialOffsetY = { it },
)

private fun playerDeckSlideOut() = slideOutVertically(
    animationSpec = tween(
        SPOTIFY_CANVAS_CONTROLS_ANIMATION_MS,
        easing = FastOutSlowInEasing,
    ),
    targetOffsetY = { it },
)

/**
 * One lower-deck component, with one animation value owning both its pixels
 * and the space it occupies.
 *
 * A slide-only AnimatedVisibility kept the full height until its last frame;
 * combining slide and size transitions fixed that but let two transition
 * layers overlap when the presentation mode changed while returning to main.
 * This layout reports a fraction of the deck's real height instead. Since the
 * weighted player/panel above it consumes the remainder, the deck's top and
 * everything drawn from it move together. The subtree is removed only after
 * the exit reaches zero, retaining neither an invisible player nor a duplicate.
 *
 * [fadeIn], read at the moment [visible] turns true, reveals the deck at its
 * full height at once and fades it up instead. Returning to the main player
 * with the deck stood down, the sleeve sized itself against the deck's missing
 * height and was then squeezed as the deck slid up under it — the artwork
 * swelling to fill the screen and shrinking back over one 420ms trip.
 */
@Composable
private fun SlidingPlayerDeck(
    visible: Boolean,
    reveal: Animatable<Float, AnimationVector1D>,
    modifier: Modifier = Modifier,
    fadeIn: () -> Boolean = { false },
    content: @Composable () -> Unit,
) {
    var mounted by remember { mutableStateOf(visible) }
    val alpha = remember { Animatable(1f) }

    LaunchedEffect(visible) {
        if (visible) {
            if (fadeIn() && reveal.value < 1f) {
                alpha.snapTo(0f)
                reveal.snapTo(1f)
                mounted = true
                // Slower than the slide, and linear: on FastOutSlowIn the deck
                // was most of the way up within a few frames and read as
                // simply being there.
                alpha.animateTo(
                    1f,
                    tween(PLAYER_DECK_FADE_IN_MS, easing = LinearEasing),
                )
            } else {
                // Hidden part-way through a fade: the slide starts from
                // wherever the height is, with the pixels whole again.
                alpha.snapTo(1f)
                mounted = true
                reveal.animateTo(
                    1f,
                    tween(
                        SPOTIFY_CANVAS_CONTROLS_ANIMATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        } else {
            reveal.animateTo(
                0f,
                tween(
                    SPOTIFY_CANVAS_CONTROLS_ANIMATION_MS,
                    easing = FastOutSlowInEasing,
                ),
            )
            mounted = false
        }
    }

    if (mounted) {
        Box(
            modifier = modifier
                .graphicsLayer { this.alpha = alpha.value }
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minHeight = 0))
                    val animatedHeight = (placeable.height * reveal.value)
                        .roundToInt()
                        .coerceIn(constraints.minHeight, constraints.maxHeight)
                    layout(placeable.width, animatedHeight) {
                        // No second translation: the weighted sibling above moves
                        // this component's origin as its reported height changes.
                        placeable.placeRelative(0, 0)
                    }
                },
        ) {
            content()
        }
    }
}

private const val PLAYER_LIGHT_ART_LUMINANCE = 0.58f

/**
 * Apple Music's Now Playing, closely: artwork that shrinks when paused, a
 * hairline scrubber with elapsed / remaining either side, oversized transport
 * glyphs, a volume capsule flanked by speaker icons, and lyrics / AirPlay /
 * queue along the bottom.
 */
@Composable
@OptIn(ExperimentalHazeApi::class, ExperimentalHazeMaterialsApi::class)
fun NowPlayingScreen(
    song: Song,
    /** Who selected this track in the active Listen Together session. */
    playedBy: String? = null,
    isPlaying: Boolean,
    isLoading: Boolean,
    /**
     * The playhead, read only where it is drawn — never here. Passed as the
     * object rather than its value because a value read at this level is a
     * read in this function's own scope, and it ticks twice a second: the whole
     * player recomposed with it. See [PlaybackPosition].
     */
    position: PlaybackPosition,
    durationMs: Long,
    /** A version switch (video vs audio-only), triggered from the player's
     * menu, is fetching and measuring the target cut. */
    audioVersionSwitching: Boolean,
    /** The player has just swapped this item to a higher-quality source. */
    qualityUpgraded: Boolean,
    queue: List<Song>,
    queueIndex: Int,
    hasPrevious: Boolean,
    hasNext: Boolean,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    autoplayEnabled: Boolean,
    signedIn: Boolean,
    accountName: String?,
    likeStatus: LikeStatus,
    onToggleLike: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    /**
     * A control the host has taken away was reached for anyway.
     *
     * The buttons are gone while a party is locked, but a swipe has no button
     * to remove — so the gesture answers instead of silently doing nothing.
     */
    onBlockedControl: () -> Unit,
    onSeek: (Long) -> Unit,
    /**
     * Seek to a fraction of the track, for the scrubber.
     *
     * Separate from [onSeek] because the scrubber is the one caller that knows
     * *where along the bar* it wants to go rather than a time. Converting that
     * here would use this screen's cached duration, which lags a track change by
     * however long the session takes to report the new one — long enough to drop
     * the handle on a bar still scaled to the previous song and seek to the
     * wrong fraction of the current one. The conversion belongs wherever the
     * freshest duration is.
     */
    onSeekFraction: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onJumpTo: (Int) -> Unit,
    onRemoveFromQueue: (Int, Song) -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    /**
     * A queue row started or stopped being dragged.
     *
     * Lets the caller tell a jam's party sync that a reorder is in progress, so
     * it can hold its publish until the row is dropped instead of sending one
     * for every neighbour the drag crosses. See [PartySync.beginQueueDrag].
     */
    onQueueDragActiveChange: (Boolean) -> Unit = {},
    onClearQueue: () -> Unit,
    onOpenMenu: () -> Unit,
    /** Opens Song Info directly from the expanded artwork. */
    onOpenSongInfo: () -> Unit = {},
    /** Opens the shared track actions menu for a track selected from the queue. */
    onOpenQueueSongMenu: (Song, androidx.compose.ui.geometry.Rect?) -> Unit = { _, _ -> },
    onOpenAlbum: (String) -> Unit,
    /**
     * Opens an artist's page. [browseId] is null for anyone but the lead credit:
     * a track carries a channel id for its main artist and nothing for the rest,
     * so the host resolves those by [name].
     */
    onOpenArtist: (browseId: String?, name: String) -> Unit,
    /** Return to the queue-level page named by the caption above the player. */
    onOpenPlaybackSource: () -> Unit,
    /**
     * Open Listen Together, from the party half of the output capsule.
     *
     * The player does not decide whether it has to get out of the way first:
     * the settings page it opens is drawn under the player sheet, and closing
     * the sheet is the caller's business.
     */
    onListenTogether: () -> Unit,
    lyrics: List<LyricLine>?,
    // Nullable enums are deliberately passed across the Compose boundary as
    // names. On a track change the ViewModel clears this value before lyrics
    // resolve; keeping it as an enum here lets generated enum comparison call
    // ordinal() on that intentional null during recomposition.
    lyricsSourceName: String?,
    lyricsProviderStates: Map<LyricsSource, LyricsProviderState>,
    onSelectLyricsProvider: (LyricsSource) -> Unit,
    lyricsUnavailable: Boolean,
    lyricsOffsetOpen: Boolean,
    onDismissLyricsOffset: () -> Unit,
    /** The width of the window the player is in — see [fullBleedArtworkAvailable]. */
    windowWidth: Dp,
    /**
     * The window's height, alongside [windowWidth] — needed for exactly one
     * thing: telling a portrait window apart from a landscape one, in
     * [landscapePlayerAvailable]. Width alone can't; a big tablet's portrait
     * width comfortably clears a phone's landscape width.
     */
    windowHeight: Dp,
    /**
     * Whether the host's ⋯ menu is up over the player. Like the player's own
     * drawers it pauses a canvas — see [overlayOpen]. Asked rather than
     * passed: as a value, every open and close of the menu re-ran all of this
     * screen, on the very frame the menu starts to grow.
     */
    menuOpen: () -> Boolean = { false },
    /**
     * Whether a full-screen Spotify Canvas is the player's picture. It keeps
     * playing under the host's ⋯ menu, so that menu blurs the player live
     * rather than a still of it.
     */
    onLiveCanvasChanged: (Boolean) -> Unit = {},
    singOverlay: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    /** A host-derived XP hint; null while paused or private listening is active. */
    ambientXpLabel: String? = null,
) {
    val density = LocalDensity.current
    val haptics = rememberHaptics()

    // Remote tracks whose art lives inside the file resolve it here, once —
    // every surface below reads the same value rather than each triggering
    // its own extraction.
    val remoteArt = rememberRemoteArtworkUrl(song)
    // This is produced by the palette's existing 128 px decode and cache. It
    // samples the upper band rather than the whole sleeve because that is what
    // lies beneath the status bar when the player expands to full bleed.
    val artTopLuminance = rememberArtworkTopBandLuminance(remoteArt, ART_PX)
    val artworkStatusScrimAlpha = topBandScrimAlpha(artTopLuminance)
    // The sleeve's own colour, lifted pale, read off the decode the scrim above
    // already made. Plain white until it is known, and for a sleeve with no
    // colour to give.
    val artworkTint = rememberPlayerTint(remoteArt, ART_PX) ?: Color.White
    // The player backdrop is deliberately darkened/blurred from the artwork.
    // Its foreground must therefore stay pale even when the extracted tint is
    // bright; inverting a pale tint to near-black made controls and unsung lyric
    // lines disappear against dark mesh surfaces on saturated covers.
    val contrastArtworkTint = artworkTint

    // Match system-bar foreground to the actual artwork. A white sleeve needs
    // dark status icons; forcing light icons made the source caption disappear.
    StatusBarIcons(dark = (artTopLuminance ?: 0f) >= PLAYER_LIGHT_ART_LUMINANCE)
    // Composed only while the player is, so closing it brings the bar back.
    // The layout below reads [stableStatusBarInsets] and keeps its place.
    val hideStatusBar by PlayerSettings.hideStatusBar.collectAsStateWithLifecycle()
    HideStatusBar(hideStatusBar)

    // Kept local to the player: a modal player is not in the page's Haze
    // source tree, so it needs its own source for the same frosted material as
    // the bottom navigation pill.
    val playerHaze = remember { HazeState() }
    var showAudioPipeline by remember { mutableStateOf(false) }
    var showCast by remember { mutableStateOf(false) }
    // Sheet offset lirik tetap tersusun sebentar setelah ditutup supaya animasi keluarnya sempat jalan.
    var lyricsOffsetSheetHeld by remember { mutableStateOf(lyricsOffsetOpen) }
    LaunchedEffect(lyricsOffsetOpen) {
        if (lyricsOffsetOpen) {
            lyricsOffsetSheetHeld = true
        } else {
            delay(220)
            lyricsOffsetSheetHeld = false
        }
    }
    var showAudioOutput by remember { mutableStateOf(false) }
    var showVideoQuality by remember { mutableStateOf(false) }
    var showLyricsProviders by remember { mutableStateOf(false) }
    // Gated on the Bluetooth permission the first time — see [rememberOutputPicker].
    val openAudioOutput = rememberOutputPicker { showAudioOutput = true }
    // Listening in a party whose host has taken the controls: the transport
    // keeps only play/pause, which from here moves this device alone.
    val controlsLocked = rememberControlsLocked()
    var showListenTogetherMembers by remember { mutableStateOf(false) }
    // Who's actually in the party is worth a look before the settings page —
    // see [ListenTogetherMembersSheet]. Only meaningful once there is a party
    // to show, so the pill and the caption fall back to [onListenTogether]
    // itself (create/join) when there isn't one.
    val openListenTogetherMembers: () -> Unit = { showListenTogetherMembers = true }

    val syncedLyricsEnabled by PlayerSettings.syncedLyrics.collectAsStateWithLifecycle()
    val lyricStripSetting by PlayerSettings.lyricStrip.collectAsStateWithLifecycle()
    val lyricStripEnabled = syncedLyricsEnabled && lyricStripSetting
    val lyricsOffsetMs by PlayerSettings.lyricsOffsetMs.collectAsStateWithLifecycle()
    val lyricsSpeed by PlayerSettings.lyricsSpeed.collectAsStateWithLifecycle()
    // A lambda, not a value: read by the lyric strip and panel in scopes of
    // their own, so a tick recomposes them and not the player around them.
    val lyricsPlayhead = rememberLyricPlayhead(position)
    val seekToLyric: (Long) -> Unit = { lineTimeMs ->
        onSeek(adjustedLyricsSeekTarget(lineTimeMs, lyricsOffsetMs, lyricsSpeed))
    }
    val hideVolumeBar by PlayerSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val hideSongStatus by PlayerSettings.hideSongStatus.collectAsStateWithLifecycle()

    // Animated cover art: the looping video some labels publish alongside a
    // release, laid over the sleeve. A miss is the normal answer — see
    // CanvasRepository, which is also where the "is this actually the right
    // track" check lives.
    val spotifyCanvasAutoHide by PlayerSettings.spotifyCanvasAutoHide.collectAsStateWithLifecycle()
    val mixing by PlayerSettings.smartMixInProgress.collectAsStateWithLifecycle()
    val crossfading by PlayerSettings.crossfadeRunning.collectAsStateWithLifecycle()
    // Lama crossfade next/prev yang sedang berjalan: dissolve cover memakai
    // durasi yang sama supaya gambar dan audio berganti bersamaan.
    val skipCrossfadeMs by PlayerSettings.skipCrossfadeMs.collectAsStateWithLifecycle()
    // Lama mix/crossfade yang sedang berjalan: transisi cover berlangsung selama itu.
    val mixFadeMs by PlayerSettings.mixFadeMs.collectAsStateWithLifecycle()
    // Begitu mix atau crossfade berjalan, clip animasi cover dipadamkan halus
    // sehingga yang tersisa adalah cover thumbnail; transisi ke cover lagu
    // berikutnya lalu berangkat dari gambar diam, bukan dari video yang masih
    // berputar. Kembali menyala setelah transisi selesai.
    val clipMixFade = animateFloatAsState(
        targetValue = if (mixing || crossfading) 0f else 1f,
        animationSpec = tween(
            durationMillis = if (mixing || crossfading) CLIP_MIX_FADE_OUT_MS else CLIP_MIX_FADE_IN_MS,
            easing = FastOutSlowInEasing,
        ),
        label = "clipMixFade",
    )
    // True selagi klip dipadamkan oleh mix/crossfade, dan sampai klip benar-benar
    // kembali penuh. Selama itu yang tampil adalah cover diam, yang tepi bawahnya
    // melebur ke backdrop blur — jadi backdrop itu harus menyala, bukan hitam.
    // Derived: layar ini hanya recompose saat nilainya berganti, bukan tiap frame fade.
    val clipDimmed by remember { derivedStateOf { clipMixFade.value < 0.999f } }
    // A music video plays its own picture where the sleeve is — see
    // [MusicVideoSurface] — and takes the place of any animated cover.
    // Keep the track's audio source untouched; this switch only chooses whether
    // the matching music-video picture is shown in the player.
    var videoModeChoice by remember(song.videoId) { mutableStateOf<Boolean?>(null) }
    val canSwitchVideoMode = song.isVideo && PlayerPlatform.host.musicVideoSupported
    val videoMode = (videoModeChoice ?: showsMusicVideo(song)) && canSwitchVideoMode
    // Square video covers: the picture takes the sleeve's own slot, cropped to
    // it, instead of the full-width box at the video's shape.
    val squareVideo = videoMode && VideoThumbnails.square
    val canvas = rememberCanvasArtwork(song)?.takeUnless { videoMode }?.let {
        // Apple's 3:4 rendition runs under the whole phone screen, the way its
        // own player shows it; the square one stays the fallback.
        val tall = it.portraitUrl
        if (tall != null && playerFillsWindow(windowWidth)) {
            it.copy(url = tall, fallbackUrl = it.url, portraitUrl = null)
        } else it
    }
    // Whether the picture has a frame on screen; the still frame shows until then.
    var videoRendered by remember(song.videoId) { mutableStateOf(false) }
    // The picture's shape, read only at layout (see the sleeve's card rect), so
    // a new aspect re-lays the sleeve out without recomposing the player.
    val videoAspectState = PlayerPlatform.host.musicVideoAspect.collectAsStateWithLifecycle()
    // One rule for a music video: held upright it is the player, sideways it
    // is the whole screen. The full-screen buttons turn the phone's screen
    // rather than switching a layout.
    val screenOrientation = rememberScreenOrientation()
    var canvasAspect by remember(canvas) { mutableFloatStateOf(0f) }
    // Whether the clip actually has a frame on screen right now, and one of
    // them — used to blow the sleeve out to the full-bleed hero treatment and
    // to re-tint the backdrop off the clip's own colours rather than the
    // still sleeve's.
    // All five keyed on the clip rather than the song, so a switch that keeps
    // the same clip — the common case, same title, same search — carries them
    // through untouched: the player never re-reports a first frame, the
    // sleeve never flashes back in under a clip that never went away, and
    // the Spotify deck keeps its state and captured measurements instead of
    // snapping open mid-loop. A different clip resets them with itself.
    val canvasRenderedState = remember(canvas?.url) { mutableStateOf(false) }
    var canvasRendered by canvasRenderedState
    var canvasFrame by remember(canvas?.url) { mutableStateOf<ImageBitmap?>(null) }
    // Spotify's phone presentation starts with the full control deck over its
    // video. It leaves on a Canvas tap, or after the optional idle timeout.
    var spotifyCanvasControlsOpen by remember(canvas?.url) { mutableStateOf(true) }
    // Captured while the deck is fully laid out. SlidingPlayerDeck collapses
    // that deck's measured height, which makes the weighted region grow;
    // retaining both measurements keeps the credits' destination stationary.
    var spotifyCanvasDeckHeight by remember(canvas?.url) { mutableStateOf(0.dp) }
    var spotifyCanvasExpandedTopHeight by remember(canvas?.url) { mutableStateOf(0.dp) }
    // How much of the still artwork the clip is covering, reported by the clip
    // itself. Read from a draw scope rather than in composition: it moves every
    // frame of the fade, and the still art it governs is an AsyncImage whose
    // request is rebuilt on each pass and so would not be skipped.
    val canvasCover = remember(canvas?.url) { mutableFloatStateOf(0f) }
    // v1.5's backdrop, kept behind a switch — see [PlayerSettings.legacyMeshGradient].
    val legacyMesh by PlayerSettings.legacyMeshGradient.collectAsStateWithLifecycle()
    // How often a playing clip's colours are re-read for the legacy mesh — see
    // CanvasArtworkPlayer's refreshFrameEveryMs. Null otherwise: the blurred
    // still cover under every other phone player has nothing to re-tint, and
    // each read is a GPU readback.
    val meshRefreshMs = MESH_REFRESH_MS.takeIf { legacyMesh }

    val scrub = rememberPlayerScrub(song.videoId, position, durationMs)
    var replayHeatmap by remember(song.videoId) { mutableStateOf<List<Float>>(emptyList()) }
    LaunchedEffect(song.videoId, isPlaying) {
        if (isPlaying && replayHeatmap.isEmpty()) {
            replayHeatmap = runCatching { PlayerPlatform.host.bestPartMarkers(song) }.getOrDefault(emptyList())
        }
    }
    // Read by the scrubber itself — see [PlayerScrubber.shown].
    val shown: () -> Float = { scrub.shown(position.positionMs, durationMs) }
    // Back restarts the track rather than stepping back once it is a few
    // seconds in. Derived, so this scope hears about the playhead once, when
    // it crosses that point, rather than on every tick.
    val pastRestartPoint by remember(position) {
        derivedStateOf { position.positionMs > BACK_RESTARTS_AFTER_MS }
    }
    // The queue lives inside the player, Apple-style, rather than in a sheet.
    // Read once when this expanded-player instance is created. Every change is
    // written below, so reopening the player (and a process restart) returns to
    // the same surface on phones and tablets without making this UI state a
    // continuously collected setting.
    val restoredPlayerScreen = remember { PlayerSettings.lastPlayerScreen.value }
    var queueOpen by remember {
        mutableStateOf(restoredPlayerScreen == LastPlayerScreen.QUEUE)
    }
    var lyricsOpen by remember {
        mutableStateOf(restoredPlayerScreen == LastPlayerScreen.LYRICS)
    }
    // Player yang dibuka langsung ke queue harus sudah di posisi 1 sejak awal,
    // seperti animatedCollapse milik lirik. Kalau mulai dari 0, sleeve (atau klip
    // canvas full-bleed) masih berupa banner/kartu dan baru menyusut ke header
    // saat cover sedang terbang dari mini player, sehingga terbangnya tidak mulus.
    val queueSlide = remember {
        mutableFloatStateOf(if (restoredPlayerScreen == LastPlayerScreen.QUEUE) 1f else 0f)
    }
    // Expensive, song-scoped preparation is deliberately staggered. The small
    // backdrop decode runs after the track hand-off has settled; lyrics and
    // queue are then composed offscreen on separate beats rather than all three
    // competing with the song change. Opening a panel early bypasses its wait.
    var playerPrewarmStage by remember(song.videoId) { mutableIntStateOf(0) }
    LaunchedEffect(song.videoId) {
        delay(600)
        playerPrewarmStage = 1 // 128px backdrop decode + CPU blur
        delay(650)
        playerPrewarmStage = 2 // lyrics layout
        delay(650)
        playerPrewarmStage = 3 // queue layout and initial scroll
    }
    // Whether the lyrics or queue list is actively mid-scroll. The player's own
    // swipe gestures — skip-by-drag and the dismiss band — are suppressed for
    // as long as either is true, so a scroll that grazes past a list's edge
    // can never be misread as a drag meant for the player underneath it. Reset
    // whenever the owning panel closes, since a list scrolled mid-transition
    // out never gets a matching "stopped scrolling" event of its own.
    var lyricsScrolling by remember { mutableStateOf(false) }
    var queueScrolling by remember { mutableStateOf(false) }
    LaunchedEffect(lyricsOpen) { if (!lyricsOpen) lyricsScrolling = false }
    LaunchedEffect(queueOpen) { if (!queueOpen) queueScrolling = false }
    val panelScrolling = lyricsScrolling || queueScrolling
    var lyricsControlsOpen by remember {
        mutableStateOf(restoredPlayerScreen == LastPlayerScreen.LYRICS)
    }
    var queueControlsOpen by remember { mutableStateOf(true) }
    // Peralihan Queue <-> Lirik: panel yang keluar tetap dikomposisi dan
    // memudar selama [paneSwap] berjalan 0 -> 1, sementara panel yang masuk
    // memudar naik dengan geser dan skala tipis. Nilainya 1 saat diam, jadi
    // buka/tutup biasa dari layar utama tidak berubah sama sekali.
    var leavingQueue by remember { mutableStateOf(false) }
    var leavingLyrics by remember { mutableStateOf(false) }
    val lyricsHold = remember { LyricsHold(song.videoId) }
    var lyricsExit by remember { mutableStateOf<LyricsExit?>(null) }
    val paneSwap = remember { mutableFloatStateOf(1f) }
    var paneSwapTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(paneSwapTick) {
        if (paneSwapTick == 0) return@LaunchedEffect
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        ) { value, _ -> paneSwap.floatValue = value }
        leavingQueue = false
        leavingLyrics = false
        lyricsExit = null
    }
    // Shared with Spotify's title placement below. The deck and credits must
    // read one clock: the weighted region changes size as this value moves, so
    // independently animating the title towards that moving target makes it
    // trail behind and overlap the deck on the way back in.
    val playerDeckReveal = remember { Animatable(1f) }
    val playerDeckSettledOpen by remember(playerDeckReveal) {
        derivedStateOf { playerDeckReveal.value >= 0.999f }
    }
    LaunchedEffect(lyricsOpen, queueOpen) {
        PlayerSettings.setLastPlayerScreen(
            when {
                lyricsOpen -> LastPlayerScreen.LYRICS
                queueOpen -> LastPlayerScreen.QUEUE
                else -> LastPlayerScreen.MAIN
            },
        )
        // A fresh visit always starts with the half player present. Scrolling
        // the queue can then dismiss it without this effect firing again.
        if (queueOpen) queueControlsOpen = true
    }
    // Change the panel and its controls in the same snapshot. Driving the
    // controls from a LaunchedEffect left one composed frame where lyrics were
    // open but the half-player was not, so every trip into lyrics briefly
    // started an exit animation and reversed it on the following frame.
    val openLyrics: () -> Unit = {
        // Dari queue yang sudah terbuka penuh: crossfade, bukan tukar mendadak.
        if (queueOpen && queueSlide.floatValue >= 0.99f) {
            paneSwap.floatValue = 0f
            leavingQueue = true
            leavingLyrics = false
            paneSwapTick++
        }
        lyricsControlsOpen = true
        lyricsOpen = true
        queueOpen = false
    }
    val closeLyrics: () -> Unit = {
        lyricsControlsOpen = false
        lyricsOpen = false
    }
    val toggleLyrics: () -> Unit = {
        if (lyricsOpen) closeLyrics() else openLyrics()
    }
    val toggleQueue: () -> Unit = {
        val opening = !queueOpen
        if (opening && lyricsOpen) {
            queueSlide.floatValue = 1f
            // Dari lirik: crossfade ke queue.
            paneSwap.floatValue = 0f
            leavingLyrics = true
            leavingQueue = false
            paneSwapTick++
        }
        // With the queue rather than after it, for the reason [openLyrics]
        // gives: left to the effect above, it was a second recomposition of
        // the whole player on the sleeve's first frame of moving.
        if (opening) queueControlsOpen = true
        queueOpen = opening
        if (opening) closeLyrics()
    }
    val lyricsLoadingLines = stringArrayResource(Res.array.lyrics_loading_lines)
    val lyricsLoadingText = remember(lyricsLoadingLines.size) { lyricsLoadingLines.random() }
    val lyricsTranslation = rememberLyricsTranslation(
        trackId = song.videoId,
        lyrics = lyrics,
        lyricsSourceName = lyricsSourceName,
        lyricsUnavailable = lyricsUnavailable,
        loadingText = lyricsLoadingText,
        haptics = haptics,
    )
    // The drawer holding the finished card, set the moment Share is confirmed.
    // Nothing is drawn here: the picture is a bitmap and a canvas, which is the
    // phone's to make, so the request is handed down and the sheet comes back
    // through [PlayerHost.LyricsShareSheet].
    var lyricsShare by remember { mutableStateOf<LyricsShareRequest?>(null) }
    // Whether anything is up over the player: a drawer, a popup, the ⋯ menu.
    // A canvas holds still under them, as it does for the lyrics and the
    // queue — each blurs a still of the player, and a clip playing on behind
    // it is decoding and compositing for nothing anyone can see.
    //
    // Derived, and read only where it is used: read here, opening any of them
    // re-ran this whole screen on the frame it starts to animate in.
    val currentMenuOpen by rememberUpdatedState(menuOpen)
    val currentLyricsOffsetOpen by rememberUpdatedState(lyricsOffsetOpen)
    val overlayOpen = remember {
        derivedStateOf {
            currentMenuOpen() || showAudioPipeline || showCast || showAudioOutput || showVideoQuality ||
                showLyricsProviders || showListenTogetherMembers || lyricsShare != null || currentLyricsOffsetOpen
        }
    }
    val lyricsShareEnabled = lyricsShareAvailable
    val lyricPicker = rememberLyricsPicker(
        song = song,
        lines = lyrics,
        subLines = lyricsTranslation.subLines,
        artworkUrl = remoteArt,
        haptics = haptics,
        onCard = { lyricsShare = it },
    )
    // Ganti lagu saat panel lirik terbuka mengembalikan pemain ke Now Playing:
    // cover, judul, dan artis lagu baru tampil lebih dulu, sedangkan lirik
    // dimuat di belakang layar oleh loadLyrics (yang sudah membatalkan job dan
    // mengabaikan hasil lagu lama lewat generation, serta memakai cache disk).
    // Dipicu oleh videoId, jadi next, previous, queue, playlist, otomatis, dan
    // Auto Mix semuanya lewat jalur yang sama. Panel memudar lewat crossfade
    // [paneSwap] milik Queue <-> Lirik dengan isi lagu lama ditahan, supaya
    // tidak sempat berkedip menjadi skeleton lagu baru.
    SideEffect {
        if (lyricsHold.trackId == song.videoId) {
            if (!lyrics.isNullOrEmpty()) lyricsHold.lines = lyrics
            lyricsHold.subLines = lyricsTranslation.subLines
            lyricsHold.looking = !lyricsUnavailable
        }
    }
    LaunchedEffect(song.videoId) {
        val previousId = lyricsHold.trackId
        if (previousId == song.videoId) return@LaunchedEffect
        // Layout landscape menaruh lirik di samping pemain, jadi tidak ada
        // layar yang perlu dikembalikan.
        if (lyricsOpen && !landscapePlayerAvailable(windowWidth, windowHeight)) {
            lyricsExit = LyricsExit(
                previousId, lyricsHold.lines, lyricsHold.subLines, lyricsHold.looking,
            )
            paneSwap.floatValue = 0f
            leavingLyrics = true
            leavingQueue = false
            paneSwapTick++
            closeLyrics()
        }
        lyricsHold.trackId = song.videoId
        lyricsHold.lines = emptyList()
        lyricsHold.subLines = null
        lyricsHold.looking = true
    }
    // A brief, non-modal confirmation that the three-dot menu now contains a
    // way back to the original YouTube rendition. The control keeps its usual
    // action — opening the menu — so the cue teaches rather than surprises.
    var showRevertCue by remember(song.videoId) { mutableStateOf(false) }
    LaunchedEffect(song.videoId, qualityUpgraded) {
        if (!qualityUpgraded) {
            showRevertCue = false
            return@LaunchedEffect
        }
        showRevertCue = true
        delay(REVERT_CUE_MS)
        showRevertCue = false
    }

    // Lyrics are meant to be read continuously, so hold off the device's normal
    // screen timeout — but only while the panel is actually up. Closing it hands
    // the screen back, and the system starts its own timeout from that moment
    // rather than from whenever the panel was opened.
    //
    // Keyed to [lyricsOpen] rather than written from a SideEffect on every
    // recomposition: this is a piece of state on the window, not a per-frame
    // value, and the panel now outlives a track change (see above), so there is
    // no longer a whole-player recomposition standing behind it as a backstop.
    KeepScreenOn(enabled = lyricsOpen)

    // Back out of the lyrics panel to the player, and only from the player
    // itself out to the mini player.
    //
    // See [PlayerBackHandler] for why this needs more than a BackHandler.
    // Controls being visible must not insert an extra navigation level. Back
    // always leaves lyrics in one step, whether it starts over the lyrics list
    // or over the half-player at the bottom.
    PlayerBackHandler(enabled = lyricsOpen, onBack = closeLyrics)

    // Back out of the queue to the player.
    PlayerBackHandler(enabled = queueOpen) { queueOpen = false }

    // Registered ahead of the pipeline dialog's own handler below: the
    // pipeline is now only ever opened from the row at the bottom of this
    // drawer, so it is always the topmost of the two when both are up, and
    // back has to close it first rather than taking the drawer out from
    // under it.
    PlayerBackHandler(enabled = showAudioOutput) { showAudioOutput = false }

    PlayerBackHandler(enabled = showVideoQuality) { showVideoQuality = false }

    PlayerBackHandler(enabled = showLyricsProviders) { showLyricsProviders = false }

    PlayerBackHandler(enabled = showListenTogetherMembers) { showListenTogetherMembers = false }

    PlayerBackHandler(enabled = showAudioPipeline) { showAudioPipeline = false }

    PlayerBackHandler(enabled = showCast) { showCast = false }

    PlayerBackHandler(enabled = lyricsOffsetOpen, onBack = onDismissLyricsOffset)

    // Both of these sit ahead of [lyricsOpen]'s own handler — see the note on
    // the queue above — because both are drawn *over* the panel rather than
    // instead of it: back should take away whichever of them is up and leave the
    // lyrics underneath exactly where the reader left them.
    PlayerBackHandler(enabled = lyricsShare != null) { lyricsShare = null }

    // Backing out of a pick drops the pick, not the panel: somebody who changed
    // their mind lands on the same verses they started from rather than having
    // to open the whole panel again.
    PlayerBackHandler(enabled = lyricPicker.picking) { lyricPicker.cancel() }

    // 0 = full sleeve, 1 = queue. Everything that moves reads off this.
    //
    // Plain state driven by an animation rather than [animateFloatAsState],
    // because it has two drivers and only one of them is an animation: the
    // toggle at the foot of the player, which travels end to end, and a finger
    // dragging the sleeve upward, which sets it outright. An animation keyed on
    // [queueOpen] cannot be pushed around mid-flight by a drag — and a drag that
    // could only move the *target* would have nothing to show for itself until
    // it was released, then jump from wherever the animation had got to.
    //
    // Read only inside layout and draw lambdas and the thresholds below, never
    // as a value here — see [p].
    // Whether a finger is on the sleeve right now. Parks the settle below rather
    // than leaving the two to write the same value on alternate frames.
    var queueDragging by remember { mutableStateOf(false) }
    // Bumped when a drag hands the value back, so the settle runs again even
    // though [queueOpen] may not have moved: a swipe that gave up short of
    // [QUEUE_CARRY_FRACTION] has to fall back to 0 just as surely as one that
    // carried has to finish reaching 1.
    var queueReleased by remember { mutableIntStateOf(0) }
    LaunchedEffect(queueOpen, queueDragging, queueReleased) {
        if (queueDragging) return@LaunchedEffect
        val target = if (queueOpen) 1f else 0f
        val from = queueSlide.floatValue
        if (from == target) return@LaunchedEffect
        animate(
            initialValue = from,
            targetValue = target,
            animationSpec = tween(
                durationMillis = (QUEUE_TRAVEL_MS * abs(target - from)).roundToInt(),
                easing = FastOutSlowInEasing,
            ),
        ) { value, _ -> queueSlide.floatValue = value }
    }

    // Horizontal fling anywhere on the player skips tracks; the artwork
    // follows the finger so the gesture has something to hold on to.
    val swipeThreshold = with(density) { 72.dp.toPx() }
    // Where the finger has dragged the sleeve to, and the sleeve springing
    // after it. What animateFloatAsState does inside — a conflated channel of
    // targets, each chased from the current velocity — but fed straight from
    // the gesture: as state read here, every pointer move recomposed the whole
    // player just to hand the spring a new target, when the only readers are
    // draw-phase layers.
    val swipeSettle = remember { Animatable(0f) }
    val swipeTargets = remember { Channel<Float>(Channel.CONFLATED) }
    LaunchedEffect(swipeTargets) {
        for (target in swipeTargets) {
            val newest = swipeTargets.tryReceive().getOrNull() ?: target
            launch {
                if (newest != swipeSettle.targetValue) {
                    swipeSettle.animateTo(newest, spring(stiffness = Spring.StiffnessMediumLow))
                }
            }
        }
    }
    val setSwipeOffset: (Float) -> Unit = { swipeTargets.trySend(it) }
    // The skip hint under the sleeve only needs composing while there is a
    // drag to hint at, and which way it points; its fade is drawn, not composed.
    val swipeHintShown by remember(swipeThreshold) {
        derivedStateOf { abs(swipeSettle.value) / swipeThreshold > 0.01f }
    }
    // A leftward drag (negative offset) is the one that skips forward.
    val swipeHintNext by remember { derivedStateOf { swipeSettle.value < 0f } }

    // Signature Apple Music touch: the sleeve shrinks back while paused.
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.86f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "artScale",
    )

    val volume = rememberPlayerVolume()
    // Present when you arrive, out of the way once you are actually reading.
    //
    // The panel opens with the player under it so the scrubber and transport
    // are there to be reached, and this is the other half of that bargain: left
    // alone for [LYRICS_CONTROLS_IDLE_MS] it stands down and gives the words the
    // whole screen. Scrolling up brings it back and restarts the wait, since
    // that write to [lyricsControlsOpen] re-keys this effect.
    //
    // Never while a finger is on the scrubber or the volume bar: those are the
    // two controls that are *being used* while nothing else on screen moves,
    // and timing out underneath them would take the thing away mid-gesture.
    LaunchedEffect(lyricsOpen, lyricsControlsOpen, scrub.scrubbing, volume.dragging) {
        if (lyricsOpen && lyricsControlsOpen && !scrub.scrubbing && !volume.dragging) {
            delay(LYRICS_CONTROLS_IDLE_MS)
            lyricsControlsOpen = false
        }
    }
    // How collapsed the sleeve is, whichever surface asked for it — one 420ms
    // ease for the queue and the lyrics both.
    val animatedCollapse = animateFloatAsState(
        targetValue = if (lyricsOpen || queueOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "sleeveCollapse",
    )
    // A queue tap/drag already owns a 420ms progress value. Reusing it avoids
    // driving this large layout from two independent animations on every frame.
    // Lyrics retain the ordinary collapse animation; switching queue -> lyrics
    // stays at one because its target never changed.
    //
    // A function rather than a value. It moves on every frame of a 420ms
    // collapse and of a finger dragging the queue, and read here as a value it
    // recomposed this whole function on each of those frames — the sleeve, the
    // credits, both panels and the controls, just to move a few of them. Layout
    // and draw lambdas call it where they place or paint; composition only asks
    // the thresholds below, each of which changes once per collapse.
    val p: () -> Float = {
        val queueOwnsCollapse = !lyricsOpen &&
            (queueOpen || queueDragging || queueSlide.floatValue > 0.001f)
        if (queueOwnsCollapse) queueSlide.floatValue else animatedCollapse.value
    }
    val collapseStarted by remember { derivedStateOf { p() > 0f } }
    val collapseAtRest by remember { derivedStateOf { p() == 0f } }
    val collapsePastSettling by remember { derivedStateOf { p() >= 0.01f } }
    val collapsePastHalf by remember { derivedStateOf { p() >= 0.5f } }
    val collapseAlmostDone by remember { derivedStateOf { p() >= 0.999f } }
    val collapseDone by remember { derivedStateOf { p() >= 1f } }
    val queueShowing by remember { derivedStateOf { queueSlide.floatValue > 0.01f } }

    // Whether the sleeve has finished getting out of the way, and how far the
    // panel that replaces it has faded up since.
    //
    // The lyric sheet and the queue list are the two most expensive things this
    // screen can compose — measuring every line of a song, or building a lazy
    // list with drag-reorder state per row — and both used to be composed on
    // the frame the panel was asked for, which is the frame the 420ms collapse
    // above starts on. That put the single heaviest composition of the whole
    // screen directly on top of the one animation the eye is following, and it
    // read as the open stuttering.
    //
    // Held back until [p] has actually arrived, the expensive frame lands while
    // nothing is moving, where a dropped frame costs nothing to look at, and
    // the panel then fades up on its own short curve. The open is a little
    // longer end to end and visibly smoother for it.
    //
    // Declared out here rather than beside either panel on purpose: an
    // [animateFloatAsState] created at the moment its target becomes true is
    // created *at* that target and has nothing left to animate. Living above
    // both panels, this one is already at 0 when they mount.
    //
    // Followed off the snapshot rather than handed a target in composition:
    // read here, [collapseDone] recomposed this whole screen on the first frame
    // of every close — a sleeve already moving, and the heaviest pass this
    // player has, landing on its second frame.
    val panelFade = remember {
        // Already up for a player opened onto a panel, as the animated value
        // this replaces started at its first target.
        Animatable(if (Snapshot.withoutReadObservation { collapseDone }) 1f else 0f)
    }
    LaunchedEffect(Unit) {
        snapshotFlow { collapseDone }.collectLatest { settled ->
            panelFade.animateTo(
                if (settled) 1f else 0f,
                tween(durationMillis = 200, easing = FastOutSlowInEasing),
            )
        }
    }
    val fullBleedSetting by PlayerSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    // A video without a playable inline surface still has a usable still cover.
    // Let that image follow the same full-bleed preference as other artwork.
    val fullBleedArt = fullBleedSetting    // Full-bleed is a phone idiom. What the width has to rule out is a player
    // running a foot wider than the column of controls under it — edge to edge
    // meaning "a picture, and separately some controls" rather than "the
    // artwork *is* the player".
    //
    // One question for the still cover and the clip both, rather than two that
    // could disagree — and they did, twice over. Dissolving a TextureView's
    // bottom edge needs a RenderEffect, so below API 31 the clip was held in its
    // sleeve while the cover behind it went edge to edge, and the artwork
    // changed shape the moment a clip arrived. In the other direction the clip
    // ignored [fullBleedArt] entirely, so turning the setting off still left a
    // clip running the full screen. CanvasArtworkPlayer masks itself on every
    // API level now, and both layers answer to this.
    val spotifyCanvasOnPhone = canvas?.source == CanvasSource.SPOTIFY &&
        playerFillsWindow(windowWidth)
    // Spotify Canvas is the player background on a phone, independent of the
    // still-art full-bleed preference. Other providers and static artwork keep
    // answering to that preference exactly as before.
    // A music video's moving picture stays in its own 16:9 card. Its still cover
    // can nevertheless fill the phone behind it, then follows the same sleeve
    // transition into the mini-player as every other full-bleed cover.
    // Canvas aktif (sumber apa pun) = cover full screen di ponsel, walau
    // pengaturan full-bleed dimatikan. Tanpa canvas, tetap ikut pengaturan.
    val canvasHero = canvas != null && playerFillsWindow(windowWidth)
    val heroMode = videoStillArtworkUsesFullBleed(
        videoMode = videoMode,
        enabled = fullBleedArt,
        windowWidth = windowWidth,
        windowHeight = windowHeight,
    ) || (!videoMode && (
        spotifyCanvasOnPhone ||
            canvasHero ||
            (fullBleedArt && playerFillsWindow(windowWidth))
        ))

    // Whether there's a still image to blow out — a placeholder tile is a card
    // or it is nothing, and going full-bleed with one would just tint the top
    // third of the screen.
    //
    // Keyed on the artwork rather than on the track, because that is what it
    // actually describes and because only Coil can set it back to true. Two
    // tracks off one album share a cover, so skipping between them leaves the
    // request below byte-identical: the painter keeps the Success it already
    // had and never re-emits, so the `onState` that is the sole writer here
    // never fires again. Keyed on the cover there is nothing to reset: the
    // bitmap really is still loaded, so the state stays true.
    // Selama mix/crossfade, sleeve sudah menuju cover lagu tujuan (bukan menunggu
    // lagu berganti), sehingga transisi cover mulai bersamaan dengan teks mixing.
    val mixIncomingArt by PlayerSettings.mixIncomingArtworkUrl.collectAsStateWithLifecycle()
    val art = rememberPlayerArtwork(mixIncomingArt ?: remoteArt)
    PrefetchNeighbourArtwork(queue, queueIndex)
    // clipShowing: lagu yang sedang tampil punya clip animasi yang benar-benar
    // terlihat (bukan sedang dipadamkan oleh mix). Kalau begitu dan lagu diganti
    // manual (next/prev), tidak ada dissolve lewat thumbnail: langsung ke cover
    // lagu berikutnya.
    val dissolve = rememberArtworkDissolve(
        art = art,
        mixing = mixing || crossfading,
        clipShowing = canvas != null && canvasRendered && !mixing && !crossfading,
        queueIndex = queueIndex,
        skipFadeMs = skipCrossfadeMs,
        mixFadeMs = mixFadeMs,
    )
    // Pegangan yang diisi clip canvas dengan pembaca frame hidupnya. Frame itu
    // diambil sesaat sebelum skip, lalu sleeve menganimasikannya keluar menuju
    // cover lagu berikutnya — lihat [ArtworkDissolve.frame].
    val canvasFrameGrab = remember { CanvasFrameGrab() }
    // Pegangan terpisah untuk Spotify Canvas layar penuh: frame-nya tidak
    // dianimasikan di sleeve, tapi di lapisan setinggi layar.
    val fullFrameGrab = remember { CanvasFrameGrab() }
    // Freeze the last Canvas frame when lyrics or queue opens. It becomes a small,
    // pre-blurred bitmap so the panel transition never applies a live full-screen blur.
    var canvasPanelFrame by remember(canvas?.url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(lyricsOpen || queueOpen, canvas?.url) {
        if (!(lyricsOpen || queueOpen) || canvas == null) return@LaunchedEffect
        var fallback: ImageBitmap? = null
        repeat(PANEL_FRAME_GRAB_ATTEMPTS) {
            val grabbed = fullFrameGrab.grab?.invoke() ?: canvasFrameGrab.grab?.invoke()
            if (grabbed != null) {
                if (!isLikelyBlackFrame(grabbed)) {
                    canvasPanelFrame = grabbed
                    return@LaunchedEffect
                }
                fallback = grabbed
            }
            androidx.compose.runtime.withFrameNanos { }
        }
        if (fallback != null) canvasPanelFrame = fallback
    }
    LaunchedEffect(collapseAtRest, lyricsOpen, queueOpen) {
        if (collapseAtRest && !lyricsOpen && !queueOpen) canvasPanelFrame = null
    }
    // Bentuk klip hero yang sedang tampil; diisi tiap komposisi di bawah (setelah
    // clipFadeFraction), dibaca saat skip menahan frame-nya.
    val heroClipGeometry = remember { HeroClipGeometry() }
    val grabClipFrame: () -> Unit = {
        val panelsUp = lyricsOpen || queueOpen
        // Klip hero (Apple dsb.): frame ditahan di lapisan seukuran player, lapisan yang
        // sama dengan tempat klipnya, jadi posisi dan ukurannya persis sama. Di kotak
        // sleeve ia di-crop atau meloncat ukuran saat klip dilepas.
        // Landscape tidak punya banner hero; sleeve-nya tetap tampil walau panel terbuka.
        val inLandscape = landscapePlayerAvailable(windowWidth, windowHeight)
        val heroGrab = if (inLandscape || panelsUp || !heroMode) null else canvasFrameGrab.grab?.invoke()
        dissolve.holdFrame(
            if (!inLandscape && (panelsUp || heroMode)) null else canvasFrameGrab.grab?.invoke(),
        )
        if (heroGrab != null) {
            dissolve.holdFullFrame(
                heroGrab,
                false,
                HeldClipFrame(
                    heroClipGeometry.portrait,
                    heroClipGeometry.bannerHeightPx,
                    heroClipGeometry.fade,
                ),
            )
        } else {
            dissolve.holdFullFrame(
                if (panelsUp) null else fullFrameGrab.grab?.invoke(),
                spotifyCanvasControlsOpen,
            )
        }
    }
    // Lagu baru masuk: frame layar penuh yang tadi ditahan memudar (blur + zoom)
    // menuju layar lagu berikutnya.
    // Di komposisi lagu baru, bukan di efek: frame yang ditahan sudah menutup di frame
    // pertama lagu itu, tepat saat klip lama dilepas.
    remember(song.videoId) { dissolve.showHeldFullFrame() }
    val artNow by rememberUpdatedState(art)
    val canvasRenderedNow by rememberUpdatedState(canvasRenderedState)
    LaunchedEffect(song.videoId) {
        dissolve.runFullTransition {
            // Beri waktu clip lama dilepas, lalu tunggu cover atau frame pertama
            // canvas lagu baru siap. Dibatasi, supaya tidak menahan layar terlalu lama.
            delay(250L)
            withTimeoutOrNull(2_000L) {
                snapshotFlow { artNow.loaded || canvasRenderedNow.value }.first { it }
            }
        }
    }
    val skipNext: () -> Unit = {
        com.music.audify.ui.components.TrackFlow.hint(true)
        grabClipFrame()
        onNext()
    }
    val skipPrevious: () -> Unit = {
        com.music.audify.ui.components.TrackFlow.hint(false)
        grabClipFrame()
        onPrevious()
    }
    // Sticky, unlike [PlayerArtwork.loaded]: the banner is the shape of the player rather
    // than a property of the track in it. Waiting on each new cover would
    // collapse the banner into a card and blow it back out on every skip —
    // twice the length of the whole screen's worth of movement for a change the
    // artwork itself already announces. The frame stays; the cover arrives in
    // it, fading in as Coil fades in everywhere else.
    //
    // Latched off the clip as well as the still art, for a cover that never
    // arrives at all and leaves the banner standing on the clip alone: the clip
    // gives its frame up and takes it back every time the app leaves the screen,
    // and a banner that answered only to that would collapse behind the user's
    // back and blow itself out again in front of them on the way in.
    //
    // Carried across opens too — see [lastHeroSettled]. Settling afresh on
    // every open would be the card visibly growing into the banner each time.
    var heroSettled by remember { mutableStateOf(lastHeroSettled) }
    // Listened for rather than keyed on. As keys, a clip's first frame — which
    // can land in the middle of the sleeve coming back out of a panel —
    // recomposed this whole screen to run a block that, every time after the
    // first, had nothing left to do.
    LaunchedEffect(art, canvasRenderedState) {
        if (heroSettled) return@LaunchedEffect
        snapshotFlow { art.loaded || canvasRenderedState.value }.first { it }
        heroSettled = true
        lastHeroSettled = true
    }
    // The clip that gets the banner, if any. Hoisted because the sleeve keys
    // its opacity on exactly what is mounted here: both are decided in the same
    // composition pass, so the still art is whole again in the very frame the
    // clip goes, rather than a frame later with no artwork anywhere.
    val heroClip = canvas?.takeIf { heroMode && !collapsePastHalf }
    val spotifyCanvasFullscreen = spotifyCanvasOnPhone &&
        heroClip?.source == CanvasSource.SPOTIFY
    val spotifyCanvasPresentation = spotifyCanvasFullscreen && canvasRendered
    val canvasFirstPortrait = !spotifyCanvasFullscreen &&
        heroClip != null && canvasAspect > 0f && canvasAspect < 1f
    // The clip's player, which outlives [heroClip] by the second half of a
    // collapse: mounted from the moment the player is asked back, and let go
    // of once the sleeve has settled into the header. Faded out by the half
    // either way (see its `presentationAlpha`), so nothing on screen tells
    // the two apart — but tearing a decoder and its TextureView down at the
    // half, and building them again there on the way back, blocked the main
    // thread in the middle of the one movement the eye was following. At rest
    // it costs a frame nobody is watching; on the way back it rides the
    // composition the tap already pays for.
    //
    // Everything it is handed is worked out for this clip rather than read off
    // [heroClip], which has gone by the time it is still lingering: re-read
    // off that, its last few frames would resize the view and rebuild its
    // fade for a picture nobody can see.
    val heroClipMounted = canvas?.takeIf {
        heroMode && (!(lyricsOpen || queueOpen) || !collapseDone)
    }
    val clipFullscreen = spotifyCanvasOnPhone &&
        heroClipMounted?.source == CanvasSource.SPOTIFY
    val clipPortrait = !clipFullscreen &&
        heroClipMounted != null && canvasAspect > 0f && canvasAspect < 1f

    // Lagu hampir habis. Derived: layar ini hanya recompose saat nilainya
    // berganti, bukan tiap tick posisi.
    val endingSoon by remember(durationMs) {
        derivedStateOf {
            durationMs > 0L && durationMs - position.positionMs <= SPOTIFY_CANVAS_END_REVEAL_MS
        }
    }
    // Pergantian lagu sedang atau akan terjadi: mix Automix, crossfade biasa
    // (yang sengaja tidak menyalakan smartMixInProgress), atau akhir lagu.
    // Selama itu kontrol dipaksa muncul, tidak bisa disembunyikan, dan timer
    // auto-hide tidak berjalan.
    val transitionHold = mixing || crossfading || endingSoon
    // The setting defaults on, restoring the five-second stand-down, but the
    // listener can keep the deck open indefinitely from Spotify integration.
    // Pausing or interacting with a continuous control suspends the countdown;
    // it starts fresh once playback/interaction resumes.
    LaunchedEffect(
        spotifyCanvasPresentation,
        spotifyCanvasControlsOpen,
        spotifyCanvasAutoHide,
        isPlaying,
        scrub.scrubbing,
        volume.dragging,
        lyricsOpen,
        queueOpen,
        transitionHold,
    ) {
        if (!spotifyCanvasPresentation || !spotifyCanvasControlsOpen ||
            !spotifyCanvasAutoHide || !isPlaying || scrub.scrubbing || volume.dragging ||
            lyricsOpen || queueOpen || transitionHold
        ) return@LaunchedEffect
        delay(SPOTIFY_CANVAS_CONTROLS_IDLE_MS)
        spotifyCanvasControlsOpen = false
    }

    // Returning from a subview, or regaining the TextureView after backgrounding,
    // is a fresh visit, so show the deck again before any optional countdown.
    LaunchedEffect(spotifyCanvasPresentation, lyricsOpen, queueOpen) {
        if (spotifyCanvasPresentation && !lyricsOpen && !queueOpen) {
            spotifyCanvasControlsOpen = true
        }
    }
    // A transition can begin while Canvas is standing alone. Restore and pin
    // the compact deck so both the outgoing and incoming song are identified;
    // normal tap/idle collapsing resumes as soon as the mix finishes.
    LaunchedEffect(spotifyCanvasPresentation, transitionHold) {
        if (spotifyCanvasPresentation && transitionHold) spotifyCanvasControlsOpen = true
    }
    // Whether the banner is the presentation at all: full-bleed is on, and there
    // is something to blow out. The collapse is deliberately *not* part of this:
    // the sleeve goes from banner to thumbnail as one movement, rather than the
    // banner waiting on a threshold and then dissolving into a finished
    // thumbnail — see `sleeveRect` down in the layout.
    val heroT = animateFloatAsState(
        targetValue = if (
            // Latched first, so a clip coming and going isn't listened for
            // once the banner has settled — see [heroSettled].
            heroMode && (heroSettled || art.loaded || canvasRendered)
        ) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "heroCanvas",
    )
    val spotifyChromeAlpha by animateFloatAsState(
        targetValue = if (!spotifyCanvasPresentation || spotifyCanvasControlsOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "spotifyCanvasChrome",
    )
    // How tall that banner is, worked out down in the layout where the sleeve's
    // own geometry is known. Zero until the first measure, which is fine: there
    // is nothing to show that early either.
    var heroHeight by remember { mutableStateOf(0.dp) }
    val heroTitleDrop = if (heroMode && !lyricStripEnabled) HERO_TITLE_DROP else 0.dp
    var playerBounds by remember { mutableStateOf(IntSize.Zero) }
    // The bottom of a top-aligned, contained clip in the full-player view.
    // Use measured pixels and the decoded display aspect, never screen constants.
    fun canvasBottom(portrait: Boolean): Dp =
        if (portrait && playerBounds.width > 0 && playerBounds.height > 0) {
            val viewAspect = playerBounds.width.toFloat() / playerBounds.height
            val videoHeight = if (canvasAspect >= viewAspect) playerBounds.width / canvasAspect
                else playerBounds.height.toFloat()
            with(density) { videoHeight.toDp() }
        } else 0.dp
    // For the mounted clip — see [heroClipMounted].
    val clipBottom = canvasBottom(clipPortrait)
    // Match the old hero's fade height in physical pixels, not its much larger
    // percentage of a portrait video. The mask ends at the real video bottom.
    val clipFadeFraction = if (clipBottom > 0.dp) {
        ((heroHeight - heroTitleDrop).value * HERO_FADE_FRACTION / clipBottom.value).coerceIn(0f, 1f)
    } else 0f
    heroClipGeometry.portrait = clipPortrait
    heroClipGeometry.bannerHeightPx = with(density) { heroHeight.toPx() }
    heroClipGeometry.fade = if (clipPortrait) clipFadeFraction else HERO_FADE_FRACTION
    val statusBarTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()
    // What sits between the status bar and the artwork: the drag strip. Read
    // in three places — the strip itself,
    // the scrim drawn over it and the banner's own height — which all have to
    // agree or the artwork and the credits under it move.
    val topStrip = DISMISS_STRIP_HEIGHT

    // The band of the player a vertical drag belongs to rather than to whatever
    // is under it: from the top of the artwork to the bottom of the credits, in
    // root coordinates. Everything in between is one block — the full sleeve
    // with the title and artist beneath it — and a drag on it closes the player
    // downwards and opens the queue upwards.
    //
    // Read off the layout rather than recomputed, so it stays the block's own
    // shape whatever the screen: a height-bound sleeve on a tablet, a full-bleed
    // banner on a phone.
    //
    // Only ever the *expanded* block, though. Once a panel is up the band is not
    // this pair at all but the header, worked out from the state instead — see
    // the gesture below. The two edges do travel with the sleeve as it collapses,
    // which reads like the band could simply follow them the whole way, and that
    // is exactly what went wrong: the sleeve takes [QUEUE_TRAVEL_MS] to get
    // there, and for that whole half second the queue was already listed and
    // scrollable underneath a band still lying across it. A drag on a row came
    // out as the player closing.
    //
    // Bare numbers rather than a rect: the band runs the full width of the
    // player either way, and on a height-bound sleeve the bare backdrop down
    // each side of it should close the player too — it is part of the same
    // gesture, and a hole there would be a strip the finger mysteriously
    // slides off.
    //
    // Both start at zero, which is a band with no height and so no hole at all
    // until the first layout pass. There is nothing on screen to drag then
    // either.
    var dismissBandTop by remember { mutableFloatStateOf(0f) }
    var dismissBandBottom by remember { mutableFloatStateOf(0f) }
    // The suppressing Column's own coordinates, to put a pointer's local
    // position into the same space as the two edges above.
    var dismissBandSpace by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // Where the caption above the credits leads: the party for a track someone
    // else queued, the queue itself for a queue-built session, and otherwise
    // back to the album or playlist the session was started from.
    val openPlaybackOrigin: () -> Unit = {
        if (playedBy != null) {
            onListenTogether()
        } else if (song.playbackSourceType == PlaybackSourceType.QUEUE) {
            queueOpen = true
            closeLyrics()
        } else {
            onOpenPlaybackSource()
        }
    }

    // Horizontal fling skips tracks. The portrait player hangs it on the whole
    // screen, the landscape one on the sleeve alone — the right column there is
    // full of horizontal sliders and a lyric list that should not be one stray
    // sideways drag away from changing the song.
    val skipSwipeGesture = Modifier.pointerInput(showAudioPipeline, showCast, panelScrolling, controlsLocked) {
        if (showAudioPipeline || showCast || panelScrolling) return@pointerInput
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragCancel = { setSwipeOffset(0f) },
            onDragEnd = {
                // The same two buzzes the transport glyphs give, so swiping the
                // sleeve and tapping skip feel like one gesture with two
                // spellings.
                val crossed = total <= -swipeThreshold || total >= swipeThreshold
                when {
                    // Still tracks the finger and still springs back, so the
                    // sleeve does not feel dead — it just says why it did not
                    // move on.
                    controlsLocked -> if (crossed) onBlockedControl()
                    total <= -swipeThreshold -> {
                        haptics.play(Haptic.SkipNext)
                        skipNext()
                    }
                    total >= swipeThreshold -> {
                        haptics.play(Haptic.SkipPrevious)
                        skipPrevious()
                    }
                }
                setSwipeOffset(0f)
            },
            onHorizontalDrag = { _, delta ->
                total += delta
                // Damped: it's a hint, not a drag-to-position.
                setSwipeOffset(total * 0.35f)
            },
        )
    }

    // The scrubber's two halves, shared by both layouts so a drop point is held
    // the same way in each — see [PlayerScrub.pendingSeek].
    val onScrub: (Float) -> Unit = scrub::drag
    val onScrubFinished: () -> Unit = {
        // On release only. Ticking the whole way along the bar turns a scrub
        // into a rattle, and the beat that matters is the one that says where
        // the playhead landed.
        haptics.play(Haptic.Select)
        scrub.release(onSeekFraction)
    }
    val onVolumeChange: (Float) -> Unit = volume::drag
    val onVolumeChangeFinished: () -> Unit = volume::release

    // Lyrics, output and queue, with the output name under them — the row both
    // layouts end on, and the only thing in the landscape player's left column
    // besides the sleeve.
    val playerActions: @Composable () -> Unit = {
        PlayerActionRow(
            lyricsOpen = lyricsOpen,
            queueOpen = queueOpen,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            autoplayEnabled = autoplayEnabled,
            onToggleLyrics = toggleLyrics,
            onToggleQueue = toggleQueue,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onToggleAutoplay = onToggleAutoplay,
            onOpenOutput = openAudioOutput,
            onListenTogether = onListenTogether,
            onOpenListenTogetherMembers = openListenTogetherMembers,
        )
        // Output name caption removed: the controls sit lower without it.
    }

    // The drawers and dialogs the player raises over itself. Mounted beside
    // whichever layout is on screen, by [FrostedPlayerFrame] — they are
    // overlays over the player, not part of any shape of it.
    val playerOverlays: @Composable () -> Unit = {
        if (showVideoQuality) {
            VideoQualitySheet(
                hazeState = playerHaze,
                onDismiss = { showVideoQuality = false },
            )
        }
        if (showAudioOutput) {
            AudioOutputSheet(
                hazeState = playerHaze,
                accountName = accountName,
                song = song,
                artworkUrl = remoteArt,
                onDismiss = { showAudioOutput = false },
                onOpenPipeline = { showAudioPipeline = true },
                onOpenCast = { showCast = true },
            )
        }
        if (showLyricsProviders) {
            LyricsProviderSheet(
                hazeState = playerHaze,
                currentSourceName = lyricsSourceName,
                states = lyricsProviderStates,
                onSelect = onSelectLyricsProvider,
                onDismiss = { showLyricsProviders = false },
            )
        }
        if (showAudioPipeline) {
            AudioPipelineDialog(
                hazeState = playerHaze,
                isPlaying = isPlaying,
                onDismiss = { showAudioPipeline = false },
            )
        }
        if (showCast) {
            PlayerPlatform.host.CastDialog(
                hazeState = playerHaze,
                onDismiss = { showCast = false },
            )
        }
        singOverlay()
        if (showListenTogetherMembers) {
            ListenTogetherMembersSheet(
                hazeState = playerHaze,
                onDismiss = { showListenTogetherMembers = false },
                onManage = {
                    showListenTogetherMembers = false
                    onListenTogether()
                },
            )
        }
        if (lyricsOffsetOpen || lyricsOffsetSheetHeld) {
            LyricsOffsetSheet(
                visible = lyricsOffsetOpen,
                hazeState = playerHaze,
                onDismiss = onDismissLyricsOffset,
            )
        }
        lyricsShare?.let { request ->
            PlayerPlatform.host.LyricsShareSheet(
                hazeState = playerHaze,
                request = request,
                onDismiss = { lyricsShare = null },
            )
        }
        MixViewOverlay(hazeState = playerHaze)
    }

    // A landscape window — a tablet, or a phone on its side — takes an entirely
    // different shape from the portrait player below: two columns rather than
    // one, see [landscapePlayerAvailable] and [LandscapePlayerLayout].
    //
    // A separate branch rather than something woven into the layout below:
    // the portrait player's collapsing sleeve, hero banner and vertical drag
    // gesture exist to let one tall column be the player, the lyrics and the
    // queue in turn, and in landscape none of them has anything to do — the
    // sleeve never has to get out of anything's way.
    val landscape = landscapePlayerAvailable(windowWidth, windowHeight)
    // Tablet-sized players use the full-cover blur in all three states, and so
    // does the phone unless the legacy mesh is switched on — see the backdrop.
    val tabletArtworkBackdrop = tabletSizedPlayer(windowWidth)
    // Owned by the song-level player composition, not by any one screen state.
    // Opening lyrics/queue, and rotating into or out of landscape, therefore
    // reuse the same tiny pre-blurred bitmap instead of running a screen-sized
    // effect.
    val fullArtworkBlurImage = rememberFullArtworkBlurImage(
        imageUrl = remoteArt,
        artPx = ART_PX,
        // Straight away when it is the main player's backdrop too: the decode
        // and blur run off the main thread, and the last cover's blur is held
        // on screen until this one is ready.
        prepare = !legacyMesh || landscape || tabletArtworkBackdrop || lyricsOpen || queueOpen ||
            playerPrewarmStage >= 1,
    )
    // BitChord's default player uses the artwork's own colour mesh as the
    // backdrop. Keep Audify's prepared blur for lyrics/queue and fallback
    // states, but use the anchored mesh beneath the main portrait player.
    val artworkMesh = rememberArtworkMesh(remoteArt, canvasFrame, ART_PX)
    // A frozen Canvas frame is downsampled and blurred on Dispatchers.Default.
    // Keying by the frame prevents a previous panel's blur flashing on reopen.
    val canvasPanelFrameBlur = androidx.compose.runtime.key(canvasPanelFrame) {
        rememberFullArtworkBlurImage(
            imageUrl = null,
            liveFrame = canvasPanelFrame,
            rejectBlackFrame = false,
        )
    }
    val activeArtworkBlurImage = rememberUpdatedState(
        if ((lyricsOpen || queueOpen) && canvasPanelFrameBlur != null) {
            canvasPanelFrameBlur
        } else {
            fullArtworkBlurImage
        },
    )
    // One movable Image node, not two backdrop call sites. Compose carries it
    // between the portrait and landscape players; only the cached bitmap
    // changes when the artwork preparation above completes for another song.
    // Where the full-bleed banner stops, so the blur can be cropped to match it. Only
    // the portrait phone player has one; everywhere else the plain crop is kept.
    val blurSeamPx = rememberUpdatedState(
        if (heroMode && !landscape && !tabletArtworkBackdrop) with(density) { heroHeight.toPx() } else 0f,
    )
    val fullArtworkBlurContent = remember {
        movableContentOf<Modifier> { backdropModifier ->
            FullArtworkBlurBackdrop(
                image = activeArtworkBlurImage.value,
                modifier = backdropModifier,
                outgoing = dissolve.heldBlur,
                progress = { dissolve.progress },
                seam = { if ((lyricsOpen || queueOpen) && canvasPanelFrameBlur != null) 0f else blurSeamPx.value },
            )
        }
    }
    // Blur yang sedang tampil, dibaca ArtworkDissolve saat cover berganti sebagai
    // blur lama yang harus dilebur keluar bersama cover lamanya.
    SideEffect { dissolve.shownBlur = fullArtworkBlurImage }

    // Docking into the mini player — see [PlayerDock]. Both shapes of the
    // player take part: the portrait sleeve morphs into the cover (see the
    // sleeve), the landscape one is carried and scaled onto it (see
    // [landscapeDockPose]).
    val dock = LocalPlayerDock.current
    if (dock != null) {
        // Attached on first placement below rather than here: until then the
        // sheet's window may not have drawn anything, and the mini player's
        // cover is the only artwork on screen.
        DisposableEffect(dock) {
            onDispose { dock.attached = false }
        }
    }
    val dockFrame = remember { DockFrame() }
    // 1 with the player fully open, falling to 0 as the sheet reaches the mini
    // player. Held at 1 — the player exactly as it always was — with no dock,
    // no cover to dock into, or before the sheet's first placement has told
    // this where on screen it is.
    //
    // The sheet's fraction is read first and always, whatever comes of it: the
    // layout and draw blocks calling this are re-run only for the state they
    // read, and one that bailed out before reading it would never hear the
    // sheet move.
    val dockT: () -> Float = {
        if (dock == null) {
            1f
        } else {
            val open = dock.openFraction()
            if (dockFrame.anchor != null && dock.hasMiniArt()) open else 1f
        }
    }
    val docking: () -> Boolean = { dockT() < 1f }
    // 0 selagi sleeve masih terbang kecil, naik ke 1 di ujung perjalanan; 1 saat
    // player tidak sedang docking.
    val dockBackdropAlpha: () -> Float = {
        if (!docking()) {
            1f
        } else {
            ((dockT() - DOCK_BACKDROP_FROM) / (DOCK_COVER_FULL_AT - DOCK_BACKDROP_FROM)).coerceIn(0f, 1f)
        }
    }
    // The same, for composition: derived, so it recomposes the player twice a
    // trip — as the sheet leaves fully open and as it gets back — rather than
    // on each frame between.
    //
    // What it is for: a clip decoding behind the player while the artwork is
    // flying is work nobody can see — the player is fading out round it — and
    // it was costing frames of exactly the movement the eye is on. Paused for
    // the trip, as for the collapse into the lyrics or the queue; a paused
    // clip keeps its last frame, so nothing blinks.
    val dockMoving by remember { derivedStateOf { docking() } }
    // The rest of the player gets out of the way a little ahead of the artwork,
    // so the cover lands on the bar rather than on a ghost of the player.
    val dockFade: () -> Float = { ((dockT() - DOCK_FADE_LEAD) / (DOCK_FADE_FULL - DOCK_FADE_LEAD)).coerceIn(0f, 1f) }

    // The clip's own frame, standing in for it while the sleeve moves — so
    // opening, closing, and collapsing into the lyrics or the queue carry
    // the frame that was on screen rather than swapping to the still cover
    // and back. The clip already holds still for each of these; this is a copy
    // of that held frame, taken as it pauses (see [CanvasArtworkPlayer]'s
    // captureStill) and drawn by the sleeve, which is what actually moves.
    // Kept across the player closing, so the next open starts on it and the
    // clip is started from the same point, taking over unseen when it paints.
    //
    // Not for a full-screen Spotify Canvas: the sleeve is not where that is.
    //
    // Everything below is read where it is drawn, laid out or handed to the
    // clip's view, never here in composition: a still lands a few frames into
    // the movement, and reading it here would recompose this whole screen in
    // the middle of it.
    // The song's clip, not the banner's mounted player: that one is let go of
    // once the lyrics or the queue are up, and the header thumbnail they leave
    // is the still too.
    val stillClip = canvas?.takeIf { !clipFullscreen }
    val stillUrl = stillClip?.url
    val stillSongKey = "${song.title}|${song.artist}"
    fun still(): CanvasStill? {
        val current = CanvasStills.current ?: return null
        if (stillUrl != null) return current.takeIf { it.url == stillUrl }
        // Player baru dibuka dan canvas-nya belum ditemukan: pakai frame terakhir
        // lagu yang sama, supaya yang tampil bukan thumbnail awal.
        return current.takeIf { !clipFullscreen && CanvasStills.songKey == stillSongKey }
    }
    // The moves the still is for. Not the drawers and popups, under which the
    // clip pauses but nothing moves.
    val stillMoving = collapseStarted || dockMoving || lyricsOpen || queueOpen || queueDragging
    // Whether the still is on screen in the clip's place: while it moves, and
    // until the clip has painted the same frame again.
    fun stillTakesOver(): Boolean = still() != null && CanvasStills.fresh &&
        (collapseStarted || dockMoving || lyricsOpen || queueOpen || queueDragging || !canvasRendered)
    // A portrait still is the clip's whole picture, not the banner's square:
    // top-aligned across the player's width, as the clip is contained, and as
    // tall. Read off the still, which is there before a reopened clip knows
    // its own shape.
    fun stillBottomPx(): Float {
        val still = still()?.image
        // Frame yang ditahan untuk transisi skip punya bentuk klip yang tadi tampil.
        // Sleeve mengikutinya seperti still, supaya frame jatuh tepat di tempat klip
        // tadi berada, bukan di-crop ke kotak banner yang lebih pendek.
        val held = if (still == null) dissolve.frame else null
        val image = still ?: held ?: return 0f
        if (!heroMode || image.width >= image.height || playerBounds.width <= 0) return 0f
        val full = minOf(playerBounds.width * image.height / image.width.toFloat(), playerBounds.height.toFloat())
        // Selama frame dipudarkan, tinggi mengerut mulus ke banner, supaya cover lagu
        // baru tidak melompat ukuran begitu frame dilepas.
        if (held == null || dissolve.outgoing == null) return full
        val banner = with(density) { heroHeight.toPx() }
        return full + (banner - full) * smootherStep(dissolve.progress)
    }
    // The clip's dissolve, held at the banner's height in pixels — see [clipFadeFraction].
    fun stillFadeFraction(): Float {
        val bottom = stillBottomPx()
        if (bottom <= 0f) return HERO_FADE_FRACTION
        return (with(density) { (heroHeight - heroTitleDrop).toPx() } * HERO_FADE_FRACTION / bottom).coerceIn(0f, 1f)
    }
    // Where a clip starts, read once as it mounts — see each — from its still,
    // so the first frame it paints is the one already on screen.
    fun stillAtMount(): CanvasStill? = Snapshot.withoutReadObservation { still() }
    val onStillCaptured: (ImageBitmap?, Long) -> Unit = { image, position ->
        val url = stillClip?.url
        if (image != null && url != null) {
            CanvasStills.current = CanvasStill(url, image, position)
            CanvasStills.songKey = stillSongKey
            CanvasStills.fresh = true
        } else if (url != null && CanvasStills.current?.url != url) {
            // Hanya still milik klip lain yang dibuang. Pembacaan yang gagal
            // tidak boleh menghapus frame terakhir klip ini.
            CanvasStills.current = null
        }
    }
    val onClipResumed: () -> Unit = { CanvasStills.fresh = false }
    // The sleeve, drawn over the faded player while it docks — see the sleeve.
    val sleeveLayer = rememberGraphicsLayer()
    // The plain thumbnail, drawn over the clip's frame while docking so the
    // flying artwork lands as the same picture the mini player's cover shows.
    val thumbLayer = rememberGraphicsLayer()
    // The title row, recorded while docking so it can be drawn over the flying
    // artwork instead of under it.
    val titleLayer = rememberGraphicsLayer()
    // The handle strip (grabber, origin caption, status-bar scrim), likewise.
    val stripLayer = rememberGraphicsLayer()

    // The player's own end of the docking, for whichever shape it takes: where
    // it sits on screen, the fade, and the artwork drawn over that fade.
    val dockHost: Modifier = Modifier
        .then(
            if (dock != null) {
                Modifier.onGloballyPositioned { coordinates ->
                    dockFrame.host = coordinates
                    // Where the player would be fully open, on screen: its
                    // position now, less the sheet's offset that placed it
                    // there. Constant for the life of the sheet, and that
                    // plus the offset of any later frame is where the
                    // player is in that frame.
                    //
                    // Measured once, and again only if the player's size
                    // changes: this is called on every frame the sheet
                    // moves, with the same answer each time. Measuring it
                    // each time also walked the artwork back and forth by a
                    // pixel, the sheet rounding its offset its own way.
                    if (dockFrame.anchor != null && dockFrame.anchorFor == coordinates.size) {
                        return@onGloballyPositioned
                    }
                    val offset = dock.offset() ?: return@onGloballyPositioned
                    dockFrame.anchorFor = coordinates.size
                    dockFrame.anchor = coordinates.positionOnScreen() - Offset(0f, offset.toInt().toFloat())
                    if (!dock.attached) dock.attached = true
                }
            } else {
                Modifier
            },
        )
        // Outside the fade below, so the artwork is the one thing on the
        // player that doesn't fade on its way to the bar. Drawn on top of
        // everything while it travels, as the one thing still moving.
        .drawWithContent {
            drawContent()
            if (docking()) {
                // Only a copy recorded on this very draw: otherwise the sleeve
                // is drawn in place and an older recording lands over it too.
                if (dockFrame.recorded) {
                    translate(dockFrame.portalLeft, dockFrame.portalTop) {
                        val portalScale = dockFrame.portalScale
                        scale(portalScale, portalScale, pivot = Offset.Zero) { drawLayer(sleeveLayer) }
                    }
                }
                // The title and menu stand above the artwork, whose dissolving
                // foot would otherwise wash them out.
                val titleAt = dockFrame.titleRow?.takeIf { it.isAttached }
                val titleHost = dockFrame.host?.takeIf { it.isAttached }
                if (titleAt != null && titleHost != null && titleLayer.size.width > 0) {
                    val at = titleHost.localPositionOf(titleAt, Offset.Zero)
                    titleLayer.alpha = ((dockT() - DOCK_TITLE_GONE) / DOCK_TITLE_SOLID_SPAN).coerceIn(0f, 1f)
                    translate(at.x, at.y) { drawLayer(titleLayer) }
                }
                val stripAt = dockFrame.strip?.takeIf { it.isAttached }
                if (stripAt != null && titleHost != null && stripLayer.size.width > 0) {
                    val at = titleHost.localPositionOf(stripAt, Offset.Zero)
                    stripLayer.alpha = ((dockT() - DOCK_TITLE_GONE) / DOCK_TITLE_SOLID_SPAN).coerceIn(0f, 1f)
                    translate(at.x, at.y) { drawLayer(stripLayer) }
                }

            }
        }
        // Never quite zero while docking. A layer at alpha 0 is skipped
        // outright, children and all — and the sleeve records itself for
        // the draw above from inside it, so for the last stretch of the
        // way home the cover went on being drawn from a stale recording,
        // bigger and higher than the bar's. One step of 255 is nothing to
        // look at and keeps the subtree drawing.
        .graphicsLayer { alpha = if (docking()) dockFade().coerceAtLeast(DOCK_FADE_FLOOR) else 1f }

    // Every secondary line and glyph in the player — artist, timestamps,
    // quality badge, the lyrics/output/queue row — reads this rather than a
    // fixed white, see [LocalPlayerTint].
    // Back to plain white while a Spotify Canvas fills the screen: the video
    // is the backdrop then, not the sleeve the tint was read from.
    val playerTint by animateColorAsState(
        targetValue = if (spotifyCanvasPresentation) Color.White else contrastArtworkTint,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "playerTint",
    )
    // The ⋯ menu's frost for the drawers and popups over the player — see
    // [FrostedPlayerFrame], which records the player for it and draws them
    // beside it. None under "reduce dynamic blur": the panels go opaque, and a
    // recording nothing reads is the cost that setting exists to remove.
    val reportLiveCanvas by rememberUpdatedState(onLiveCanvasChanged)
    LaunchedEffect(spotifyCanvasPresentation) { reportLiveCanvas(spotifyCanvasPresentation) }
    DisposableEffect(Unit) { onDispose { reportLiveCanvas(false) } }
    val frostOff by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val frost = if (frostOff) null else PlayerPlatform.host.rememberPlayerFrost()
    FrostedPlayerFrame(
        modifier = modifier,
        tint = playerTint,
        frost = frost,
        live = spotifyCanvasPresentation,
        // Not the host's ⋯ menu: that takes its own still, of everything.
        overlayOpen = { overlayOpen.value && !currentMenuOpen() },
        overlays = playerOverlays,
    ) {
        if (landscape && videoMode) {
            val versionAligning by PlayerSettings.versionAlignmentInProgress.collectAsStateWithLifecycle()
            val transitionWindow by PlayerSettings.smartTransitionWindow.collectAsStateWithLifecycle()
            Box(modifier = Modifier.fillMaxSize().then(dockHost)) {
                FullscreenVideoPlayer(
                    song = song,
                    isPlaying = isPlaying,
                    artRequest = art.request,
                    rendered = videoRendered,
                    onRenderedChanged = { videoRendered = it },
                    onExitFullscreen = screenOrientation::portrait,
                    onOpenQuality = { showVideoQuality = true },
                    scrubber = {
                        PlayerScrubber(
                            shown = shown,
                            durationMs = durationMs,
                            replayHeatmap = replayHeatmap,
                            loading = versionAligning || audioVersionSwitching ||
                                (isLoading && !scrub.scrubbing && scrub.pendingSeek == null),
                            mixing = mixing && !scrub.scrubbing,
                            transitionWindow = transitionWindow
                                ?.takeIf { !scrub.scrubbing && it.end > it.start }
                                ?.let { it.start..it.end },
                            onScrub = onScrub,
                            onScrubFinished = onScrubFinished,
                        ) {
                            PlaybackQualityLabel(
                                song = song,
                                isLoading = isLoading,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 8.dp),
                            )
                        }
                    },
                    transport = {
                        TransportRow(
                            isPlaying = isPlaying,
                            previousEnabled = !controlsLocked && (hasPrevious || pastRestartPoint),
                            nextEnabled = !controlsLocked && hasNext,
                            onPrevious = skipPrevious,
                            onPlayPause = onPlayPause,
                            onNext = skipNext,
                            compact = true,
                        )
                    },
                )
            }
        } else if (landscape) {
            // Paused always wins outright over a scrub in progress — see
            // [ARTWORK_PAUSE_SHRINK_SCALE].
            val landscapeArtScale by animateFloatAsState(
                targetValue = when {
                    !isPlaying -> ARTWORK_PAUSE_SHRINK_SCALE
                    scrub.scrubbing -> ARTWORK_DRAG_SHRINK_SCALE
                    else -> ARTWORK_EXPANDED_SCALE
                },
                animationSpec = tween(durationMillis = ARTWORK_SCALE_DURATION_MS, easing = ArtworkScaleEasing),
                label = "landscapeArtworkScale",
            )
            val versionAligning by PlayerSettings.versionAlignmentInProgress.collectAsStateWithLifecycle()
            val transitionWindow by PlayerSettings.smartTransitionWindow.collectAsStateWithLifecycle()
            val panelOpen = lyricsOpen || queueOpen
            // Still cover only: a running clip is a TextureView, which the
            // right-edge fade mask cannot reach, so it keeps the square sleeve.
            val landscapeFullBleed = fullBleedArt && canvas == null

            // Where the sleeve is drawn this frame on its way to or from the mini
            // player's cover, or null when it can't be worked out.
            //
            // Unlike the portrait sleeve, this one keeps its layout and is carried:
            // it is square and so is the cover, so a move and a scale take it the
            // whole way, with nothing about the picture's crop to re-lay out. It
            // rides as much of the sheet's travel as it can without passing the
            // cover — the same share, for the same reason, as the portrait
            // sleeve's `dockRide`.
            fun landscapeDockPose(): LandscapeDockPose? {
                // The full-bleed cover is not square, so it is not carried onto
                // the mini player's cover; it fades with the player instead.
                if (dock == null || landscapeFullBleed) return null
                val t = dockT()
                val mini = dock.miniArtOnScreen() ?: return null
                val anchor = dockFrame.anchor ?: return null
                val host = dockFrame.host?.takeIf { it.isAttached } ?: return null
                val sleeve = dockFrame.landscapeArt?.takeIf { it.isAttached } ?: return null
                val offset = (dock.offset() ?: return null).toInt().toFloat()
                val travel = dock.sheetTravel.takeIf { it > 0f } ?: return null
                if (sleeve.size.width <= 0) return null
                val open = Rect(
                    offset = anchor + host.localPositionOf(sleeve, Offset.Zero),
                    size = Size(sleeve.size.width.toFloat(), sleeve.size.height.toFloat()),
                )
                val ride = ((mini.top - open.top) / travel).coerceIn(0f, 1f)
                val rect = lerp(mini, open.translate(0f, offset * ride), t)
                // In the player's own pixels, where it sits this frame.
                return LandscapeDockPose(
                    left = rect.left - anchor.x,
                    top = rect.top - anchor.y - offset,
                    scale = rect.width / open.width,
                )
            }
            // The sleeve's corner as laid out, rounding off into the cover's as it
            // lands. Laid out at full size and drawn scaled, so asked for as the
            // radius that comes out right once it has been scaled.
            val landscapeArtShape: () -> Shape = {
                val t = dockT()
                if (dock == null || t >= 1f) {
                    dockFrame.cornerShape(LANDSCAPE_ART_CORNER)
                } else {
                    val scale = landscapeDockPose()?.scale?.takeIf { it > 0f } ?: 1f
                    dockFrame.cornerShape(lerp(dock.miniArtCorner(), LANDSCAPE_ART_CORNER, t) / scale)
                }
            }

            // Frame klip yang ditahan, seperti di sleeve portrait: TextureView tidak
            // andal digambar ke dalam layer yang terbang, jadi selama docking klip
            // disembunyikan dan salinan frame-nya yang digambar.
            val landscapeStillStart = remember(canvas?.url) { stillAtMount() }
            fun landscapeStillTakesOver(): Boolean =
                still() != null && CanvasStills.fresh && (dockMoving || !canvasRendered)

            Box(modifier = Modifier.fillMaxSize().then(dockHost)) {
                LandscapePlayerLayout(
                    pane = when {
                        lyricsOpen -> PlayerPane.Lyrics
                        queueOpen -> PlayerPane.Queue
                        else -> PlayerPane.Main
                    },
                    fullBleed = landscapeFullBleed,
                    background = { backgroundModifier ->
                        // The whole screen is the sheets' frost source: there is
                        // no full-bleed banner here to be it instead.
                        fullArtworkBlurContent(backgroundModifier.hazeSource(playerHaze))
                    },
                    artwork = { artworkModifier ->
                        LandscapeArtwork(
                            artRequest = art.request,
                            artLoaded = art.loaded,
                            onArtState = art::onState,
                            dissolve = dissolve,
                            canvas = canvas,
                            canvasRendered = canvasRendered,
                            isPlaying = isPlaying,
                            onCanvasRenderedChange = { canvasRendered = it },
                            frameGrab = canvasFrameGrab,
                            // A clip decoding behind a player on its way to the
                            // bar is work nobody sees — see [dockMoving].
                            pausedForTransition = dockMoving || overlayOpen.value,
                            // Sama seperti sleeve portrait: klip dipadamkan halus saat
                            // mix/crossfade supaya dissolve cover di bawahnya terlihat,
                            // lalu klip lagu baru menyala kembali.
                            presentationAlpha = { if (landscapeStillTakesOver()) 0f else clipMixFade.value },
                            startPositionMs = landscapeStillStart?.positionMs ?: 0L,
                            revealInstantly = landscapeStillStart != null,
                            captureStill = dockMoving,
                            onStillCaptured = onStillCaptured,
                            onResumed = onClipResumed,
                            sleeveShape = if (landscapeFullBleed) ({ RectangleShape }) else landscapeArtShape,
                            fadeRightEdge = landscapeFullBleed,
                            // Let go of on the way to the mini player, whose
                            // cover sits flat in its bar.
                            shadowFraction = if (landscapeFullBleed) ({ 0f }) else dockT,
                            modifier = artworkModifier
                                .then(
                                    if (dock != null) {
                                        Modifier.onGloballyPositioned { dockFrame.landscapeArt = it }
                                    } else {
                                        Modifier
                                    },
                                )
                                // While it docks the sleeve is drawn by the player
                                // itself, over everything and outside the player's
                                // fade — see [dockHost] — at the place and size
                                // [landscapeDockPose] gives it.
                                .drawWithContent {
                                    val pose = if (docking()) landscapeDockPose() else null
                                    if (pose != null) {
                                        dockFrame.portalLeft = pose.left
                                        dockFrame.portalTop = pose.top
                                        dockFrame.portalScale = pose.scale
                                        dockFrame.recorded = true
                                        sleeveLayer.record { this@drawWithContent.drawContent() }
                                    } else {
                                        if (docking()) {
                                            // Nowhere to fly to this frame: the
                                            // portal draws nothing rather than a
                                            // stale copy.
                                            dockFrame.portalScale = 0f
                                        }
                                        drawContent()
                                    }
                                }
                                .then(skipSwipeGesture)
                                .graphicsLayer {
                                    // The paused shrink and the swipe nudge are
                                    // let go of on the way, as the portrait
                                    // sleeve's are: the cover does neither.
                                    val t = dockT()
                                    val scale = if (landscapeFullBleed) {
                                        1f
                                    } else if (t >= 1f) {
                                        landscapeArtScale
                                    } else {
                                        1f + (landscapeArtScale - 1f) * t
                                    }
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = if (t >= 1f) swipeSettle.value else swipeSettle.value * t
                                }
                                // With a panel up the sleeve is the way back to
                                // the player, as the portrait thumbnail is.
                                .clickable(
                                    enabled = panelOpen,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    queueOpen = false
                                    closeLyrics()
                                },
                        ) {
                            // Frame klip yang ditahan, digambar menggantikan klip selagi
                            // sleeve terbang ke mini player.
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer {
                                        shape = if (landscapeFullBleed) RectangleShape else landscapeArtShape()
                                        clip = true
                                    }
                                    .drawBehind {
                                        val frame = if (landscapeStillTakesOver()) still()?.image else null
                                        if (frame != null) drawCropped(frame)
                                    },
                            )
                            // The stats belong to the player, not to the sleeve, so
                            // they leave it along with the rest of the player.
                            SleeveNerdStats(
                                song = song,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    // Faded with the player rather than flown with
                                    // the sleeve: the cover in the bar has none.
                                    .graphicsLayer { alpha = if (panelOpen || landscapeFullBleed) 0f else dockFade() },
                            )
                        }
                    },
                    actions = playerActions,
                    mainPane = { compact ->
                        LandscapeMainPane(
                            compact = compact,
                            caption = if (hideSongStatus) null else playbackOriginText(song, playedBy),
                            onOpenCaption = openPlaybackOrigin,
                            credits = {
                                LandscapeCredits(
                                    song = song,
                                    signedIn = signedIn,
                                    likeStatus = likeStatus,
                                    showRevertCue = showRevertCue,
                                    onToggleLike = onToggleLike,
                                    onOpenMenu = onOpenMenu,
                                    onOpenAlbum = onOpenAlbum,
                                    onOpenArtist = onOpenArtist,
                                )
                            },
                            lyricStrip = if (lyricStripEnabled) {
                                {
                                    CurrentLyricStrip(
                                        lines = lyricsTranslation.displayedLyrics,
                                        trackKey = song.videoId,
                                        playhead = lyricsPlayhead,
                                        isPlaying = isPlaying && position.advancing,
                                        durationMs = durationMs,
                                        lyricsUnavailable = lyricsUnavailable,
                                        loadingText = lyricsLoadingText,
                                        onClick = openLyrics,
                                    )
                                }
                            } else {
                                null
                            },
                            scrubber = {
                                PlayerScrubber(
                                    shown = shown,
                                    durationMs = durationMs,
                                    replayHeatmap = replayHeatmap,
                                    loading = versionAligning || audioVersionSwitching ||
                                        (isLoading && !scrub.scrubbing && scrub.pendingSeek == null),
                                    mixing = mixing && !scrub.scrubbing,
                                    transitionWindow = transitionWindow
                                        ?.takeIf { !scrub.scrubbing && it.end > it.start }
                                        ?.let { it.start..it.end },
                                    onScrub = onScrub,
                                    onScrubFinished = onScrubFinished,
                                ) {
                                    PlaybackQualityLabel(
                                        song = song,
                                        isLoading = isLoading,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(horizontal = 8.dp),
                                    )
                                }
                            },
                            transport = {
                                TransportRow(
                                    isPlaying = isPlaying,
                                    previousEnabled = !controlsLocked &&
                                        (hasPrevious || pastRestartPoint),
                                    nextEnabled = !controlsLocked && hasNext,
                                    onPrevious = skipPrevious,
                                    onPlayPause = onPlayPause,
                                    onNext = skipNext,
                                    compact = compact,
                                )
                            },
                            volume = if (hideVolumeBar) {
                                null
                            } else {
                                {
                                    VolumeRow(
                                        value = { volume.level.value },
                                        onValueChange = onVolumeChange,
                                        onValueChangeFinished = onVolumeChangeFinished,
                                    )
                                }
                            },
                        )
                    },
                    lyricsPane = {
                        LandscapeLyricsPane(
                            hasLyrics = lyricsTranslation.displayedLyrics.isNotEmpty(),
                            placeholder = if (lyricsUnavailable) {
                                stringResource(Res.string.lyrics_not_available)
                            } else {
                                lyricsLoadingText
                            },
                            status = lyricsTranslation.status,
                            onStatusClick = { showLyricsProviders = true },
                            picking = lyricPicker.picking,
                            pickBar = {
                                LyricsPickBar(
                                    shareEnabled = lyricPicker.picks.isNotEmpty() &&
                                        !lyricPicker.overBudget,
                                    onCancel = lyricPicker.cancel,
                                    onShare = lyricPicker.share,
                                )
                            },
                            romanizationToggle = {
                                RomanizationToggleButton(
                                    state = lyricsTranslation.romanizationState,
                                    showingRomanization = lyricsTranslation.showingRomanization,
                                    enabled = !lyrics.isNullOrEmpty(),
                                    onClick = lyricsTranslation.toggleRomanization,
                                )
                            },
                            translationToggle = {
                                TranslationToggleButton(
                                    state = lyricsTranslation.translationState,
                                    showingTranslation = lyricsTranslation.showingTranslation,
                                    enabled = !lyrics.isNullOrEmpty(),
                                    onClick = lyricsTranslation.toggleTranslation,
                                )
                            },
                        ) { panelModifier ->
                            LyricsTranslationMotion(
                                trigger = lyricsTranslation.transition,
                                reduceMotion = lyricsTranslation.reduceMotion,
                                modifier = panelModifier,
                            ) { particleProgress ->
                                // [controlsOpen] is a constant `true`: that flag
                                // exists because the portrait player hides its
                                // transport behind the lyrics and needs a tap to
                                // bring it back. Here there is nothing hidden for
                                // a tap to reveal, and leaving the reveal gesture
                                // armed would only eat taps meant for the lines.
                                LyricsPanel(
                                    lines = lyrics.orEmpty(),
                                    subLines = lyricsTranslation.subLines,
                                    artworkUrl = remoteArt,
                                    trackKey = song.videoId,
                                    playhead = lyricsPlayhead,
                                    looking = !lyricsUnavailable,
                                    isPlaying = isPlaying && position.advancing,
                                    onSeekToLine = seekToLyric,
                                    controlsOpen = true,
                                    onRevealControls = {},
                                    onHideControls = {},
                                    translationProgress = particleProgress,
                                    canPick = lyricsShareEnabled,
                                    picking = lyricPicker.picking,
                                    picked = lyricPicker.picks,
                                    onPickLine = lyricPicker.pick,
                                    onTogglePick = lyricPicker.toggle,
                                    centerFocus = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    },
                    queuePane = {
                        InlineQueue(
                            queue = queue,
                            currentIndex = queueIndex,
                            autoplayEnabled = autoplayEnabled,
                            controlsLocked = controlsLocked,
                            onJumpTo = onJumpTo,
                            onRemove = onRemoveFromQueue,
                            onMove = onMoveInQueue,
                            onOpenSongMenu = onOpenQueueSongMenu,
                            onClear = onClearQueue,
                            onDragActiveChange = onQueueDragActiveChange,
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleAutoplay = onToggleAutoplay,
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { playerBounds = it }
                    .then(dockHost)
                    // Never paint a solid black fallback behind the player. When
                    // artwork is unavailable, let the app wallpaper show through;
                    // the legacy mesh still draws its own backdrop below.
                    .background(if (legacyMesh) Color.Black else Color.Transparent),            ) {
                // The same blurred still cover the lyrics and queue use, under the
                // main player as well — square or portrait clip, or still art. The
                // banner and the clip each feather their own bottom edge into it.
                // It is one image blurred once per song off the main thread, so
                // nothing here is re-blurred while the player opens, closes or
                // collapses, or while a clip plays over it.
                //
                // Legacy mesh is the whole backdrop on every page, so the lyrics and
                // queue panels must not crossfade the blurred artwork over it. A
                // full-screen Spotify Canvas is its own backdrop until a panel opens.
                val legacyMeshBackdrop = !tabletArtworkBackdrop && !spotifyCanvasPresentation && legacyMesh
                val artworkMeshBackdrop = !tabletArtworkBackdrop && !legacyMeshBackdrop
                val artworkMeshAlpha by animateFloatAsState(
                    targetValue = when {
                        !artworkMeshBackdrop || lyricsOpen || queueOpen || canvasRendered -> 0f
                        else -> 1f
                    },
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                    label = "artworkMeshBackdropCrossfade",
                )
                val fullArtworkBackdropAlpha by animateFloatAsState(
                    targetValue = if (
                        !canvasRendered &&
                        !legacyMeshBackdrop &&
                        (!artworkMeshBackdrop || lyricsOpen || queueOpen || mixing || crossfading || clipDimmed || dissolve.fullFrame != null) &&
                        (tabletArtworkBackdrop || fullArtworkBlurImage != null) &&
                        (!spotifyCanvasPresentation || lyricsOpen || queueOpen ||
                            mixing || crossfading || clipDimmed || dissolve.fullFrame != null)
                    ) 1f else 0f,
                    // Selagi frame canvas menutup layar, backdrop sudah harus utuh di
                    // bawahnya; kalau masih naik pelan, bagian bawah terlihat gelap
                    // lalu terang saat frame memudar.
                    animationSpec = if (dissolve.fullFrame != null) {
                        snap()
                    } else {
                        tween(durationMillis = 360, easing = FastOutSlowInEasing)
                    },
                    label = "fullArtworkBackdropCrossfade",
                )
                if (artworkMeshBackdrop) {
                    val stillBottom = stillBottomPx()
                    val artworkMeshSeam = when {
                        clipPortrait -> clipBottom
                        stillBottom > 0f -> with(density) { stillBottom.toDp() }
                        heroMode -> heroHeight
                        else -> 0.dp
                    }
                    ArtworkMeshBackdrop(
                        mesh = artworkMesh,
                        modifier = Modifier.graphicsLayer { alpha = artworkMeshAlpha },
                        seam = artworkMeshSeam,
                        blurRadius = 0.dp,
                        blurEnabled = !canvasRendered,
                    )
                }
                if (legacyMeshBackdrop) {
                    // v1.5's backdrop, restored verbatim: no seam, because the blobs
                    // are not anchored to anything on screen — they fill the player and
                    // the artwork simply sits on top of them. Keyed on the track, so
                    // they drift when the player opens and on every skip, then rest.
                    // Position ticks recompose this screen twice a second and must not
                    // drag a full-screen blur along with them, which is why the palette
                    // is passed as one immutable value.
                    MeshGradientBackground(
                        palette = rememberArtworkColors(remoteArt, canvasFrame),
                        trackKey = song.videoId,
                        // Do not animate a full-screen mesh under a moving Canvas/player.
                        paused = (canvas != null && canvasRendered) || dockMoving || collapseStarted,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (canvasRendered) 0f else 1f - fullArtworkBackdropAlpha
                        },
                    )
                }
                fullArtworkBlurContent(
                    Modifier.graphicsLayer { alpha = fullArtworkBackdropAlpha },
                )

                // Mount once, behind the controls. A known portrait aspect changes the
                // invisible view to full-player bounds before its first frame is shown.
                if (heroMode && heroHeight > 0.dp) {
                    heroClipMounted?.let { clip ->
                        val stillStart = remember(clip.url) { stillAtMount() }
                        CanvasArtworkPlayer(
                            canvas = clip,
                            isPlaying = isPlaying,
                            // Paused for the whole collapse into the queue/lyrics panel
                            // and back, not just once it hands off to the still frame at
                            // p >= 0.5 — see [CanvasArtworkPlayer.pausedForTransition].
                            // And for the whole trip to or from the mini player.
                            //
                            // The panels asked first: a collapse a tap asked for is
                            // paused from the tap, and this screen doesn't then listen
                            // for the sleeve's first frame of movement as well.
                            //
                            // Not for the drawers, popups and ⋯ menu over a
                            // full-screen Spotify Canvas, though: that is the whole
                            // screen, and keeps playing under them, blurred live.
                            pausedForTransition = lyricsOpen || queueOpen || queueDragging ||
                                collapseStarted || (overlayOpen.value && !clipFullscreen),
                            // Spotify's 9:16 Canvas is the phone background, so it
                            // covers every edge. Other providers retain the contained
                            // portrait treatment introduced for motion cover art.
                            contentMode = if (clipFullscreen) {
                                CanvasContentMode.CROP
                            } else {
                                CanvasContentMode.FIT_PORTRAIT
                            },
                            alignPortraitTop = clipPortrait,
                            onAspectRatioChanged = { canvasAspect = it },
                            portraitRevealBounds = playerBounds,
                            // Gone by the half, where [heroClip] lets it go — and the
                            // still sleeve collapsing over it takes exactly the cover
                            // this gives up, so the two never leave a gap or a pop
                            // between them.
                            // And with the rest of the player as it docks: a
                            // TextureView doesn't reliably take the fade from a
                            // Compose layer around it.
                            //
                            // Out of sight altogether while its still stands in for it.
                            presentationAlpha = {
                                if (stillTakesOver() || (dockMoving && !clipFullscreen)) 0f
                                else (1f - 2f * p()).coerceIn(0f, 1f) * dockFade() * clipMixFade.value
                            },
                            // A full-screen Spotify Canvas holds its frame for a beat
                            // once the player has come all the way up, rather than
                            // setting off with the end of the movement.
                            resumeDelayMs = if (clipFullscreen) SPOTIFY_CANVAS_RESUME_DELAY_MS else 0L,
                            startPositionMs = stillStart?.positionMs ?: 0L,
                            revealInstantly = stillStart != null,
                            captureStill = stillMoving && !clipFullscreen,
                            onStillCaptured = onStillCaptured,
                            onResumed = onClipResumed,
                            frameGrab = if (clipFullscreen) fullFrameGrab else canvasFrameGrab,
                            onRenderedChanged = { canvasRendered = it },
                            // Frames only for the legacy mesh, the one backdrop still
                            // tinted off the clip.
                            frameCapturePx = if (legacyMesh) CANVAS_FRAME_CAPTURE_PX else 0,
                            onFrameCaptured = {
                                if (!clipFullscreen && !tabletArtworkBackdrop &&
                                    !lyricsOpen && !queueOpen && !queueDragging
                                ) canvasFrame = it
                            },
                            // The full-screen Spotify video has no mesh to re-tint.
                            // Keeping this null also removes the old three-second GPU
                            // readback cadence from this provider alone.
                            refreshFrameEveryMs = if (
                                clipFullscreen || tabletArtworkBackdrop || lyricsOpen || queueOpen ||
                                queueDragging || dockMoving
                            ) {
                                null
                            } else {
                                meshRefreshMs
                            },
                            onCoverChanged = { canvasCover.floatValue = it },
                            bottomFade = when {
                                clipFullscreen -> 0f
                                clipPortrait -> clipFadeFraction
                                else -> HERO_FADE_FRACTION
                            },
                            bottomFadeEndPx = if (clipPortrait) with(density) { clipBottom.toPx() }
                                else null,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .then(
                                    if (clipFullscreen || clipPortrait) Modifier.fillMaxSize()
                                    else Modifier.fillMaxWidth().height(heroHeight),
                                )
                                .hazeSource(playerHaze),
                        )
                    }
                }

                // Frame terakhir Spotify Canvas layar penuh, di atas latar dan di
                // bawah kontrol. Tak terlihat sampai lagu berganti; lalu menutup
                // layar dan memudar dengan zoom + blur. Tidak menangkap sentuhan.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = dissolve.fullProgress
                            val active = dissolve.fullFrame != null && p < 1f
                            // Tetap utuh di seperempat awal, supaya cover baru yang
                            // masuk di atasnya tidak meninggalkan celah di antara keduanya.
                            alpha = if (active) {
                                1f - smootherStep(((p - 0.25f) / 0.75f).coerceIn(0f, 1f))
                            } else {
                                0f
                            }
                            val zoom = if (active) 1f + 0.09f * p else 1f
                            scaleX = zoom
                            scaleY = zoom
                            renderEffect = if (active && renderEffectBlurSupported) {
                                val radius = 30f * smootherStep((p * 1.4f).coerceIn(0f, 1f))
                                if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
                            } else {
                                null
                            }
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            val grabbed = dissolve.fullFrame
                            if (grabbed != null && dissolve.fullProgress < 1f) {
                                val heldClip = dissolve.fullFrameClip
                                if (heldClip != null) {
                                    drawHeldClipFrame(grabbed, heldClip)
                                } else {
                                    drawCropped(grabbed)
                                }
                                drawContent()
                            }
                        },
                ) {
                    // Frame yang diambil hanya berisi video. Blur kaca di bagian bawah
                    // dan dim 50% digambar ulang di atasnya, di lapisan yang sama, supaya
                    // keduanya ikut memudar + zoom + blur bersama frame dan tidak langsung
                    // berganti ke kaca lagu baru.
                    if (dissolve.fullFrame != null && dissolve.fullFrameDeck) {
                        val deckFlat = PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle().value ||
                            !renderEffectBlurSupported
                        val deckBlurPx = with(density) { 48.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .fillMaxHeight(SPOTIFY_DECK_HEIGHT_FRACTION)
                                .graphicsLayer {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                    renderEffect = if (deckFlat) {
                                        null
                                    } else {
                                        BlurEffect(deckBlurPx, deckBlurPx, TileMode.Clamp)
                                    }
                                }
                                .drawWithContent {
                                    val grabbed = dissolve.fullFrame ?: return@drawWithContent
                                    if (deckFlat) {
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.00f to Color.Transparent,
                                                SPOTIFY_DECK_TOP_FADE_FRACTION to Color.Black.copy(alpha = 0.40f),
                                                1.00f to Color.Black.copy(alpha = 0.40f),
                                            ),
                                        )
                                    } else {
                                        // Frame layar penuh, digeser naik supaya bagian
                                        // bawahnya jatuh persis di atas wilayah kaca.
                                        val extra = size.height / SPOTIFY_DECK_HEIGHT_FRACTION - size.height
                                        inset(left = 0f, top = -extra, right = 0f, bottom = 0f) {
                                            drawCropped(grabbed)
                                        }
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.00f to Color.Transparent,
                                                SPOTIFY_DECK_TOP_FADE_FRACTION to Color.Black,
                                                1.00f to Color.Black,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                },
                        )
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                        )
                    }
                }

                // This transparent top gradient is always present while the modal
                // player owns the system bar. Its opacity follows the actual top-band
                // artwork, rather than changing the status-bar glyph colour per cover.
                // A subview replaces that hero with the blurred artwork backdrop, so it gets
                // only a modest floor rather than an opaque status-bar surface.
                val playerSubviewOpen = lyricsOpen || queueOpen || lyricsOffsetOpen ||
                    showAudioPipeline || showCast || showAudioOutput || showVideoQuality || showLyricsProviders ||
                    lyricsShare != null
                val topGradientAlpha = if (playerSubviewOpen) {
                    maxOf(artworkStatusScrimAlpha, SUBVIEW_STATUS_SCRIM_MIN_ALPHA)
                } else {
                    artworkStatusScrimAlpha
                }

                val steps = 8
                val gradientColors = remember(topGradientAlpha) {
                    List(steps) { index ->
                        val progress = index / (steps - 1).toFloat()
                        val factor = (1f - progress).toDouble().pow(1.5).toFloat()
                        Color.Black.copy(alpha = topGradientAlpha * factor)
                    }
                }
                val topScrimBrush = remember(gradientColors) {
                    Brush.verticalGradient(gradientColors)
                }
                // Painted by the handle strip rather than laid out here — see there.

                // Spotify Canvas keeps its pixels sharp across the whole phone. Pure
                // glass blur belongs only under the temporary lower control deck,
                // above the video. When the deck slides away this layer leaves with
                // it as well.
                // Selagi frame canvas lama menutup layar, kaca dan dim hidup ikut
                // tersembunyi (kaca di dalam frame sudah menggantikannya), lalu naik
                // pelan seiring frame memudar — bukan langsung tampil memblur video baru.
                val liveDeckShare: () -> Float = {
                    if (dissolve.fullFrame != null && dissolve.fullProgress < 1f) {
                        smootherStep(dissolve.fullProgress)
                    } else {
                        1f
                    }
                }
                AnimatedVisibility(
                    visible = spotifyCanvasPresentation && spotifyCanvasControlsOpen,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(SPOTIFY_DECK_HEIGHT_FRACTION)
                        .graphicsLayer { alpha = liveDeckShare() },
                    enter = fadeIn(tween(SPOTIFY_CANVAS_CONTROLS_ANIMATION_MS)) + playerDeckSlideIn(),
                    exit = fadeOut(tween(SPOTIFY_CANVAS_CONTROLS_ANIMATION_MS)) + playerDeckSlideOut(),
                ) {
                    // Subscribe only while Spotify's glass layer exists. Static art and
                    // non-Spotify motion covers do not observe this new state at all.
                    val reduceDynamicBlur by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                // Flat, too, while a drawer or the ⋯ menu is up: those
                                // blur the playing Canvas live themselves, and the
                                // deck's glass under them would be a second live blur
                                // of the same video for a deck nobody can see.
                                if (canvasRendered || reduceDynamicBlur || !renderEffectBlurSupported || overlayOpen.value) {
                                    // A real backdrop RenderEffect is unavailable on
                                    // older Android versions and intentionally skipped
                                    // when dynamic blur is reduced. Retain the deck's
                                    // contrast without paying for a fake blur path,
                                    // while keeping the same progressive top edge as
                                    // the live glass surface.
                                    Modifier.background(
                                        Brush.verticalGradient(
                                            0.00f to Color.Transparent,
                                            SPOTIFY_DECK_TOP_FADE_FRACTION to Color.Black.copy(alpha = 0.22f),
                                            1.00f to Color.Black.copy(alpha = 0.22f),
                                        ),
                                    )
                                } else {
                                    Modifier.optimizedHazeEffect(
                                        state = playerHaze,
                                        // Do not use HazeMaterials with Transparent:
                                        // that preset treats transparent RGB as black
                                        // and replaces its alpha with a dark 0.8 tint.
                                        style = HazeStyle(
                                            backgroundColor = Color.Transparent,
                                            tints = emptyList(),
                                            // Canvas stays sharp above the deck; the
                                            // lower glass needs stronger separation
                                            // from a moving video than static artwork.
                                            blurRadius = 48.dp,
                                            noiseFactor = 0f,
                                            fallbackTint = HazeTint(Color.Transparent),
                                        ),
                                    ) {
                                        // This is a continuously changing video, so a
                                        // full third-resolution backdrop is still more
                                        // detail than a 48dp blur can preserve. At 18%
                                        // this processes roughly 30% of the pixels used
                                        // by optimizedHazeEffect's normal 33% path.
                                        inputScale = HazeInputScale.Fixed(0.18f)
                                        canDrawArea = { true }
                                        mask = Brush.verticalGradient(
                                            0.00f to Color.Transparent,
                                            SPOTIFY_DECK_TOP_FADE_FRACTION to Color.Black,
                                            1.00f to Color.Black,
                                        )
                                    }
                                },
                            ),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(stableStatusBarInsets())
                        .navigationBarsPadding()
                        // Observe unclaimed taps across the whole Canvas. Buttons and
                        // the compact metadata row consume their own taps first; empty
                        // video above or below them toggles the lower deck either way.
                        .revealSpotifyCanvasControlsOnTap(
                            enabled = spotifyCanvasPresentation && !transitionHold,
                            onReveal = { spotifyCanvasControlsOpen = true },
                        )
                        // Not while lyrics or the queue are up: the panel fills the
                        // middle of the screen, and a sideways drag over it is a
                        // stray finger, not a request to change the song.
                        .then(if (lyricsOpen || queueOpen) Modifier else skipSwipeGesture),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // The only strip that passes drags through to the sheet, so the
                    // player closes from the handle and the space around it — not from
                    // a stray downward swipe on the artwork or the controls.
                    //
                    // Drawn above the column under it, and the status-bar scrim with
                    // it: the full-bleed sleeve lives in that column and runs up behind
                    // both, and the handle, the caption and the scrim all belong on
                    // top of the artwork. The scrim reaches up past the strip's own
                    // top to the screen's, the band it always covered.
                    Box(
                        modifier = Modifier
                            .zIndex(1f)
                            .fillMaxWidth()
                            .height(topStrip)
                            .onGloballyPositioned { dockFrame.strip = it }
                            // While docking, drawn by the player's own draw above the
                            // artwork rather than here beneath it.
                            .drawWithContent {
                                if (docking()) {
                                    stripLayer.record { this@drawWithContent.drawContent() }
                                } else {
                                    drawContent()
                                }
                            }
                            .drawBehind {
                                // Translated rather than offset: the gradient is laid
                                // out from the canvas origin, not from the rect's.
                                val above = statusBarTop.toPx()
                                translate(top = -above) {
                                    drawRect(
                                        brush = topScrimBrush,
                                        size = Size(size.width, size.height + above),
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        // Thin drag handle, Apple Music style. The strip itself hands
                        // drags to the sheet; this only says it can be pulled down.
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 6.dp)
                                .size(width = 36.dp, height = 3.dp)
                                .graphicsLayer { alpha = (1f - p()) * spotifyChromeAlpha }
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(Color.White.copy(alpha = 0.4f)),
                        )
                        // [p] is the shared album-to-panel transition. Keeping this in
                        // composition until its final frame gives the caption a real
                        // fade on both entry and exit, but removes its click target
                        // entirely once lyrics or the queue owns the player.
                        if (!hideSongStatus) {
                            WhileShown({ !collapseAlmostDone }) {
                                PlaybackOriginCaption(
                                    text = playbackOriginText(song, playedBy),
                                    onClick = openPlaybackOrigin,
                                    textAlign = TextAlign.Center,
                                    contentPadding = PaddingValues(start = PLAYER_GUTTER, end = PLAYER_GUTTER, bottom = 1.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .graphicsLayer { alpha = (1f - p()) * spotifyChromeAlpha },
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            // Swallow vertical drags before the sheet can read them as
                            // "dismiss me". Children that scroll consume first, so the
                            // lists are unaffected. This sits outside the side padding
                            // on purpose: inside it, the two gutters were left as bare
                            // sheet, and a swipe that strayed into one closed the whole
                            // player instead of scrolling the lyrics or the queue.
                            //
                            // With one hole in it, and where that hole is depends on
                            // which screen of the player is up:
                            //
                            //  * The main player — the artwork-and-credits block. Down is
                            //    left unconsumed for the sheet to dismiss with, so the
                            //    player closes from the picture as well as from the
                            //    handle; up is taken here and drags the queue in.
                            //  * The queue or the lyrics — the header those panels sit
                            //    below, and nothing else. Down closes the player, up does
                            //    nothing: there is no sleeve left to pull away from.
                            //
                            // The header is worked out from the state rather than read
                            // off the sleeve, which is the whole point of doing it here:
                            // the sleeve is still on its way for [QUEUE_TRAVEL_MS] after
                            // the queue opens, and a hole that waited for it spent that
                            // half second lying across a list the finger was already
                            // scrolling.
                            .onGloballyPositioned { dismissBandSpace = it }
                            .pointerInput(showAudioPipeline, showCast, panelScrolling) {
                                if (showAudioPipeline || showCast || panelScrolling) return@pointerInput
                                awaitEachGesture {
                                    // Unconsumed on purpose, as the blanket version was:
                                    // the collapsed sleeve's own clickable — the way back
                                    // out of the queue — has taken the press by the time
                                    // an ancestor sees it.
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val space = dismissBandSpace
                                    val y = space?.localToRoot(down.position)?.y
                                        ?: down.position.y
                                    // A panel is up from the moment it is asked for to
                                    // the moment the sleeve has finished growing back —
                                    // never mind where the sleeve is in between.
                                    val panelUp = queueOpen || lyricsOpen ||
                                        queueSlide.floatValue > 0.01f
                                    val bandTop: Float
                                    val bandBottom: Float
                                    if (panelUp) {
                                        bandTop = space?.positionInRoot()?.y ?: 0f
                                        bandBottom = bandTop +
                                            (ART_BOX_TOP_PAD + HEADER_HEIGHT).toPx()
                                    } else {
                                        bandTop = dismissBandTop
                                        bandBottom = dismissBandBottom
                                    }
                                    if (y >= bandTop && y <= bandBottom) {
                                        if (!panelUp) {
                                            dragQueueIn(
                                                down = down,
                                                travel = bandBottom - bandTop -
                                                    HEADER_HEIGHT.toPx(),
                                                slide = queueSlide,
                                                onHold = { queueDragging = it },
                                                onSettle = { open ->
                                                    if (open != queueOpen) {
                                                        haptics.play(
                                                            if (open) Haptic.Expand else Haptic.Tap,
                                                        )
                                                        if (open) queueControlsOpen = true
                                                        queueOpen = open
                                                    }
                                                    queueReleased++
                                                },
                                            )
                                        }
                                        return@awaitEachGesture
                                    }
                                    // A down already taken means the sheet grabbed it
                                    // while "settling" after a scroll (see
                                    // guardSheetFromContentTouches), and the guard is
                                    // about to hand it back to the list under the
                                    // finger. Holding it here would strand that list
                                    // mid-handback, and the list would never scroll.
                                    if (down.isConsumed) return@awaitEachGesture
                                    // What detectVerticalDragGestures does, minus the
                                    // callbacks: cross the slop, then hold the gesture
                                    // to the end so nothing downstream of the first
                                    // event reaches the sheet either.
                                    val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ ->
                                        change.consume()
                                    }
                                    if (drag != null) verticalDrag(drag.id) { it.consume() }
                                }
                            }
                            .padding(horizontal = PLAYER_GUTTER),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                    // ---- Top and centre: artwork, then the credits ----
                    // Everything that changes between the artwork and the queue lives
                    // in this one weighted box, so the controls below it never move.
                    // The loading state the scrubber wears for the length of a version
                    // switch — see [ThinSlider.loading]. The flag is the alignment
                    // half (fetch + measure); [audioVersionSwitching] is the resolve.
                    // Both named here, so there is no frame of the switch with nothing
                    // on screen saying the player is still working.
                    val versionAligning by PlayerSettings.versionAlignmentInProgress.collectAsStateWithLifecycle()
                    val versionSwitching = versionAligning || audioVersionSwitching
                    // Height the artwork block below turns out not to need, spent by the
                    // controls at the foot of the screen. Filled in from inside the box,
                    // where the sleeve's real size is known; see [lastControlSpread].
                    var controlSpread by remember { mutableStateOf(lastControlSpread) }
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = PLAYER_MAX_WIDTH)
                            .fillMaxWidth()
                            .padding(top = ART_BOX_TOP_PAD, bottom = 18.dp),
                    ) {
                        if (spotifyCanvasPresentation && playerDeckSettledOpen &&
                            maxHeight != spotifyCanvasExpandedTopHeight
                        ) {
                            SideEffect { spotifyCanvasExpandedTopHeight = maxHeight }
                        }
                        // The height this box would have if the controls at the foot of
                        // the screen were at their natural size. They aren't: they are
                        // holding [controlSpread] of extra gap, which came out of here,
                        // so adding it back cancels the only thing down there that
                        // depends on what is decided up here.
                        //
                        // The sleeve and the slack below are both worked out from this
                        // rather than from the box as it actually stands, and that is
                        // what keeps the hand-off from creeping. Measured off the real
                        // height, granting the gaps 20dp came back as a box 20dp
                        // shorter and read as a *further* 20dp going spare — so any
                        // moment the controls were briefly shorter than usual (a track
                        // change, where the lyric strip drops back to its loading line,
                        // or coming back from the lyrics panel, where the strip is
                        // rebuilt from scratch) was pocketed for good. The gaps
                        // ratcheted open a little at a time and the sleeve paid for it.
                        val roomy = maxHeight + (if (heroMode) controlSpread else 0.dp)
                        // The sleeve is square, so it is bounded by whichever of the
                        // two axes runs out first: the player's width on a phone, or —
                        // on a tablet, where there is width to spare — the height left
                        // over once the credits row and the gap above it have had
                        // theirs. Sizing it off the width alone is what pushed the
                        // credits down across the scrubber on anything but a phone.
                        val wantArt = minOf(
                            if (heroMode) maxWidth + 48.dp else maxWidth + 16.dp,
                            roomy - ART_TITLE_GAP - HEADER_HEIGHT,
                        )
                        // Held to what the box has actually got, for the single frame it
                        // takes the gaps below to catch up with a change in their own
                        // height: a sleeve a few dp under for one frame is a better
                        // failure than a credits row overhanging the lyric strip.
                        val fullArt = minOf(wantArt, maxHeight - ART_TITLE_GAP - HEADER_HEIGHT)
                            .coerceAtLeast(THUMB_SIZE)
                        // Slot yang sama di mode full-bleed maupun kartu, supaya judul dan
                        // tombol tidak bergeser saat lagu berpindah antar dua mode itu.
                        val slotArt = minOf(
                            maxWidth + 48.dp,
                            roomy - ART_TITLE_GAP - HEADER_HEIGHT,
                            maxHeight - ART_TITLE_GAP - HEADER_HEIGHT,
                        ).coerceAtLeast(fullArt)
                        // What's left over once the sleeve, the gap and the credits have
                        // had theirs. A few dp on a phone; the better part of a
                        // centimetre on anything taller, and since the group is centred,
                        // half of it used to land between the credits and the lyric strip
                        // as one wide hole in the middle of the controls.
                        val slack = (roomy - wantArt - ART_TITLE_GAP - HEADER_HEIGHT)
                            .coerceAtLeast(0.dp)
                        // Handed to the two gaps around the transport row instead, which
                        // is where a tall screen should be doing its breathing.
                        //
                        // Assigned, not added to: [slack] is stated in terms the spread
                        // cannot move, so this is the whole answer in one step, and it
                        // gives the room back just as readily when the controls grow
                        // into it again.
                        //
                        // The settled spread is retained while either panel is up. It is
                        // part of the controls' footprint, not part of the artwork, and
                        // removing it only for lyrics made the half-player jump shorter
                        // at the exact moment the sleeve started collapsing.
                        //
                        // Granted in whole even pixels, and only when it actually moves.
                        // This is a measurement feeding the layout it was measured from,
                        // and [roomy] cancels that by adding the grant back — but only if
                        // this pass's [maxHeight] already reflects the grant about to be
                        // written, which needs the Column above to have re-measured the
                        // controls at that grant already. It doesn't always have: on some
                        // aspect ratios
                        // the cancellation lands a pass late, the grant overshoots, the
                        // next pass corrects past it the other way, and the two chase
                        // each other through the same handful of values forever instead
                        // of settling — a full-amplitude standing oscillation, not the
                        // single-pixel shiver this rounding alone was built to absorb.
                        // See [granted] below for the fix.
                        // Do not feed transitional artwork measurements back into the controls.
                        // The settled player's spread is retained throughout the return animation.
                        // Spotify's compact Canvas state removes the entire deck, making this
                        // weighted box much taller. That newly empty space is not control slack:
                        // recording it here inflated both transport gaps when a queue swipe
                        // brought the deck back. Only measure while the deck is actually present.
                        val controlDeckIsMeasured = !spotifyCanvasPresentation || playerDeckSettledOpen
                        // The panels asked about first, so a collapse on its way in
                        // — whose sleeve leaves rest on its first frame — isn't
                        // listened for here at all.
                        if (!lyricsOpen && !queueOpen && !queueDragging && collapseAtRest && controlDeckIsMeasured) {
                            val target = with(density) {
                                val half = 0.dp
                                    .coerceAtMost(if (heroMode) CONTROL_GAP_SPREAD_MAX * 2 else 0.dp)
                                    .toPx()
                                    .div(2f)
                                    .roundToInt()
                                (half * 2).toDp()
                            }
                            // Stepped towards [target] rather than jumped there in one
                            // grant, so a late cancellation (see above) decays instead of
                            // standing: still one pass to settle when the cancellation
                            // does land on time, and a fast-converging approach rather
                            // than a full-amplitude swing on the passes where it doesn't.
                            val granted = with(density) {
                                val steppedPx = (controlSpread.toPx() +
                                    (target.toPx() - controlSpread.toPx()) * 0.4f)
                                    .roundToInt()
                                steppedPx.toDp()
                            }
                            if (granted != controlSpread) {
                                SideEffect {
                                    controlSpread = granted
                                    lastControlSpread = granted
                                }
                            }
                        }
                        // Artwork and the title row travel together as one block, so
                        // the pair sits centred while the queue is closed — in whatever
                        // the controls couldn't take, which on all but the tallest
                        // screens is nothing.
                        val groupTop = (maxHeight - slotArt - ART_TITLE_GAP - HEADER_HEIGHT)
                            .coerceAtLeast(0.dp) / 2
                        // The lyric strip sits right under the credits row, so the
                        // extra drop would push the artist into it.
                        val cardArtDrop =
                            if (!heroMode && !videoMode && !lyricStripEnabled) CARD_ART_DROP else 0.dp
                        val cardTitleDrop =
                            if (!heroMode && !videoMode && !lyricStripEnabled) CARD_TITLE_DROP else 0.dp
                        // Functions of the collapse, called at placement and measure
                        // — see [p]. Composition never reads them.
                        fun artSize(): Dp = lerp(fullArt, THUMB_SIZE, p())
                        fun artTop(): Dp = lerp(groupTop + (slotArt - fullArt) + cardArtDrop, 0.dp, p())
                        // Expanded and height-bound, the sleeve is narrower than the
                        // player and has to be centred in it; collapsed, it belongs
                        // hard against the left edge with the credits beside it.
                        fun artStart(): Dp = lerp((maxWidth - fullArt) / 2, 0.dp, p())
                        fun regularTitleTop(): Dp =
                            lerp(groupTop + slotArt + ART_TITLE_GAP + heroTitleDrop + cardTitleDrop, 0.dp, p())
                        // Once Spotify's control deck has left, keep the only remaining
                        // player chrome against the bottom edge instead of stranding it
                        // where the artwork's title normally sits near mid-screen.
                        val spotifyTitleRange = if (spotifyCanvasPresentation) {
                            val expandedTopHeight = spotifyCanvasExpandedTopHeight
                                .takeIf { it > 0.dp }
                                ?: maxHeight
                            val collapsedTitleTop = (
                                expandedTopHeight + spotifyCanvasDeckHeight - HEADER_HEIGHT
                            ).coerceAtLeast(0.dp)
                            collapsedTitleTop
                        } else {
                            null
                        }
                        fun currentTitleTop(): Dp = spotifyTitleRange?.let { collapsedTitleTop ->
                            // Read in the placement lambda below. This invalidates only
                            // placement, not composition or measurement, and keeps the
                            // credits on the deck's exact reveal frame.
                            lerp(collapsedTitleTop, regularTitleTop(), playerDeckReveal.value)
                        } ?: regularTitleTop()
                        // Collapsed, the thumbnail is a music video's own shape at
                        // the header's height, as every list shows one — see
                        // [trackArtSize] — and the credits start past it.
                        // The collapsed artwork rect below is always THUMB_SIZE wide,
                        // including music videos (their expanded sleeve may be 16:9).
                        // Using the expanded video's aspect ratio here moved the text
                        // into the square mini artwork as the player collapsed.
                        val thumbWidth = if (videoMode && !squareVideo) THUMB_SIZE * (9f / 16f) else THUMB_SIZE
                        fun titleStart(): Dp = lerp(0.dp, THUMB_SIZE + 12.dp, p())

                        // How far down the *screen* the sleeve's bottom edge sits, which
                        // is where the full-bleed banner has to stop for the credits
                        // below it not to move when it appears. Everything between the
                        // screen's top and this box's own top is fixed padding, so it
                        // can simply be added back up rather than measured.
                        val bannerBottom = statusBarTop + topStrip + ART_BOX_TOP_PAD +
                            groupTop + slotArt + ART_TITLE_GAP / 2 + heroTitleDrop
                        // Frozen while lyrics are up. The controls now retain their full
                        // footprint across the transition, so this answer is identical
                        // on both sides; avoiding writes during the panel keeps the
                        // backdrop independent of its animation. The first pass is
                        // exempt so a player composed with lyrics already open still
                        // receives an anchor.
                        //
                        // Guarded, like the spread above: this runs on every pass, and a
                        // state write from inside a layout is a recomposition asked for
                        // from inside a layout. Writing the same answer back costs a
                        // comparison here and a whole frame if it is left to the snapshot
                        // to notice.
                        val bannerSettled = !lyricsOpen || heroHeight == 0.dp
                        if (bannerSettled && bannerBottom != heroHeight) {
                            SideEffect { heroHeight = bannerBottom }
                        }

                        // Where the sleeve is drawn, as a function of the collapse — see
                        // [p] — in this box's own pixels. Called at measure, placement
                        // and draw; composition never reads it.
                        //
                        // Three rects rather than two. The card is the square sleeve
                        // ([artStart], [artTop], [artSize]); the banner is the
                        // full-bleed artwork — the player's whole width, up behind the
                        // status bar, down to [heroHeight]; the thumbnail is the header.
                        // [heroT] carries the expanded sleeve from the card to the
                        // banner, and the collapse carries either one down to the
                        // thumbnail. One layer the whole way: opening the queue or the
                        // lyrics shrinks the full-bleed artwork itself into the header,
                        // instead of dissolving it over a second, card-sized copy that
                        // shrinks underneath.
                        //
                        // The banner is placed off this box's own edges: above it is
                        // fixed padding (see [bannerBottom]), and either side the
                        // gutter, which the two widths give back between them.
                        val bannerTopPx = with(density) {
                            -(statusBarTop.roundToPx() + topStrip.roundToPx() + ART_BOX_TOP_PAD.roundToPx())
                        }
                        val boxWidthPx = constraints.maxWidth
                        // The sleeve's rects are in left-to-right pixels, but
                        // [artStart] is an inset from the start edge, as the card's
                        // slot and the title row take it. Right to left, the card and
                        // the header thumbnail are measured in from the right.
                        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                        fun fromStart(start: Float, width: Float): Float =
                            if (rtl) boxWidthPx - start - width else start
                        // How far the expanded sleeve is the banner rather than the
                        // card. Zero until there is a banner to be, which is to say
                        // until [heroHeight] and the player's width have been measured.
                        fun bannerShare(): Float =
                            if (heroHeight > 0.dp && playerBounds.width > 0) heroT.value else 0f
                        // How much of the banner is on screen: its share, given up as
                        // the sleeve collapses — the same movement as the collapse
                        // rather than a fade chained after it.
                        fun bannerShown(): Float = bannerShare() * (1f - p())
                        // The card's paused shrink, let go of as it collapses.
                        // None for a music video: a video doesn't breathe.
                        fun cardScale(): Float = if (videoMode) 1f else artScale + (1f - artScale) * p()
                        fun cardRect(): Rect = with(density) {
                            val side = artSize().roundToPx().toFloat()
                            val square = Rect(
                                offset = Offset(
                                    fromStart(artStart().roundToPx().toFloat(), side),
                                    artTop().roundToPx().toFloat(),
                                ),
                                size = Size(side, side),
                            )
                            if (!videoMode || squareVideo) return@with square
                            // A music video's card is its picture box: the
                            // player's full width at the video's shape, centred
                            // on the square's slot — the frame the sleeve flies
                            // to and from the mini player, and morphs from into
                            // the 16:9 header thumbnail as the player collapses.
                            val height = boxWidthPx / videoAspectState.value.coerceIn(1f, 2.4f)
                            val video = Rect(
                                offset = Offset(0f, square.center.y - height / 2f),
                                size = Size(boxWidthPx.toFloat(), height),
                            )
                            val thumbW = thumbWidth.roundToPx().toFloat()
                            val thumbH = THUMB_SIZE.roundToPx().toFloat()
                            val thumb = Rect(Offset(fromStart(0f, thumbW), 0f), Size(thumbW, thumbH))
                            lerp(video, thumb, p())
                        }
                        fun sleeveRect(): Rect {
                            val card = cardRect()
                            val share = bannerShare()
                            if (share == 0f) return card
                            val banner = with(density) {
                                Rect(
                                    offset = Offset(-(playerBounds.width - boxWidthPx) / 2f, bannerTopPx.toFloat()),
                                    // A portrait clip's still is as tall as the clip
                                    // is, from the same top edge.
                                    size = Size(
                                        playerBounds.width.toFloat(),
                                        stillBottomPx().takeIf { it > 0f } ?: heroHeight.roundToPx().toFloat(),
                                    ),
                                )
                            }
                            val thumbSide = with(density) { THUMB_SIZE.roundToPx().toFloat() }
                            val thumb = Rect(Offset(fromStart(0f, thumbSide), 0f), Size(thumbSide, thumbSide))
                            return lerp(card, lerp(banner, thumb, p()), share)
                        }
                        // The box's left edge in the player — the gutter, which the two
                        // widths give back between them.
                        val boxLeftPx = ((playerBounds.width - boxWidthPx) / 2f).roundToInt()
                        // The mini player's cover in this box's own pixels, this frame,
                        // or null when the player isn't docking. The box sits a fixed
                        // padding below the player's top (see [bannerBottom]), and the
                        // player wherever the sheet has put it this frame.
                        fun miniInBox(): Rect? {
                            if (dock == null || !docking()) return null
                            val mini = dock.miniArtOnScreen() ?: return null
                            val anchor = dockFrame.anchor ?: return null
                            val offset = dock.offset() ?: return null
                            dockFrame.offset = offset.toInt().toFloat()
                            return mini.translate(
                                -(anchor.x + boxLeftPx),
                                -(anchor.y + dockFrame.offset - bannerTopPx),
                            )
                        }
                        // How much of the sheet's own travel the artwork rides on its
                        // way between the player and the cover.
                        //
                        // Riding all of it — blending from the cover to where the sleeve
                        // sits on the moving sheet — sent the cover past its mark: that
                        // end of the blend is off the bottom of the screen as the sheet
                        // goes, and for the last stretch it dragged the artwork a good
                        // twenty pixels below the bar before it climbed back. Riding
                        // none of it leaves the artwork standing still under a finger
                        // dragging the player down. This much is the most it can ride and
                        // still never pass the cover — it lands tangentially, its speed
                        // run down to nothing exactly on the cover — and on the way it
                        // still follows the finger most of the way.
                        //
                        // Worked out off the sleeve, once a frame, and shared with the
                        // tile inside it so the two travel together.
                        fun dockRide(sleeve: Rect, mini: Rect): Float {
                            val travel = dock?.travel() ?: return 0f
                            if (travel <= 0f) return 0f
                            // The cover's distance below where the sleeve sits with the
                            // sheet fully open, as a share of the sheet's travel.
                            return ((mini.top + dockFrame.offset - sleeve.top) / travel).coerceIn(0f, 1f)
                        }
                        // Menahan cover tetap di dalam panel selama terbang ke/dari mini
                        // player: tidak lewat tepi atas panel (yang memotong bagian atas
                        // cover) dan tidak keluar dari kiri/kanan. Tepi atas panel di
                        // koordinat kotak ini adalah bannerTopPx.
                        fun fitToPanel(rawSource: Rect, active: Boolean, rest: Rect? = null): Rect {
                            if (!active) return rawSource
                            // Jalur cover kini garis lurus di layar (lihat [towardsDock]) dan
                            // selalu ada di dalam panel, jadi centring, jarak kaki, dan tarikan
                            // "settle" yang membuat cover naik turun dihapus. Tinggal pengaman
                            // supaya cover tidak keluar dari tepi panel.
                            // Cover (kartu maupun banner full-bleed) diletakkan di tengah tinggi
                            // panel selagi panel masih tumbuh dari pill, lalu dilepas pelan ke
                            // garis lurusnya, supaya tidak menempel ke tepi atas panel.
                            val centred = if (dock == null || playerBounds.height <= 0) {
                                rawSource
                            } else {
                                val open = dock.openFraction()
                                val rise = dockSmooth(open / DOCK_CENTRE_RISE_AT)
                                val fall = dockSmooth(
                                    (open - DOCK_CENTRE_HOLD_TO) / (DOCK_CENTRE_END_AT - DOCK_CENTRE_HOLD_TO),
                                )
                                val share = rise * (1f - fall)
                                if (share <= 0f) {
                                    rawSource
                                } else {
                                    val panel = dock.panelBounds(
                                        Size(playerBounds.width.toFloat(), playerBounds.height.toFloat()),
                                    )
                                    val panelTop = bannerTopPx.toFloat()
                                    val panelHeight = panel.bottom - panel.top
                                    val centredTop = panelTop + (panelHeight - rawSource.height) / 2f
                                    rawSource.translate(0f, (centredTop - rawSource.top) * share)
                                }
                            }
                            // Cover kartu (bukan full-bleed) tidak boleh melayang di atas posisi
                            // akhirnya relatif terhadap panel: dari DOCK_SETTLE_FROM sampai
                            // DOCK_SETTLE_TO terbuka ia ditarik pelan ke sana, lalu naik bersama
                            // panel, tidak menempel ke tepi atas. Banner full-bleed tidak berubah.
                            val rect = if (heroMode || dock == null || rest == null) {
                                centred
                            } else {
                                val g = dockSmooth(
                                    (dock.openFraction() - DOCK_SETTLE_FROM) / (DOCK_SETTLE_TO - DOCK_SETTLE_FROM),
                                )
                                if (g <= 0f || centred.top >= rest.top) {
                                    centred
                                } else {
                                    centred.translate(0f, (rest.top - centred.top) * g)
                                }
                            }
                            val minTop = bannerTopPx.toFloat()
                            val minLeft = -boxLeftPx.toFloat()
                            val maxRight = (playerBounds.width - boxLeftPx).toFloat()
                            val dy = if (rect.top < minTop) minTop - rect.top else 0f
                            val dx = when {
                                rect.left < minLeft -> minLeft - rect.left
                                rect.right > maxRight -> maxRight - rect.right
                                else -> 0f
                            }
                            return if (dx == 0f && dy == 0f) rect else rect.translate(dx, dy)
                        }
                        // A rect of the sleeve's, carried as far towards the cover as
                        // the sheet has gone.
                        fun towardsDock(rect: Rect, mini: Rect?): Rect {
                            if (mini == null) return rect
                            // Garis lurus di layar: cover terbang dari cover mini ke posisi
                            // akhirnya yang diam, tidak ikut naik turun bersama sheet. Kotak
                            // ini ikut sheet, jadi tujuan digeser sebesar offset sheet (kecuali
                            // di lirik/queue, p = 1, saat thumbnail memang ikut panel).
                            // Ukuran dan posisinya menyusul lebar panel (dockFlyEase): sudah
                            // hampir penuh ke kanan saat panel selebar layar, tapi tetap
                            // landai di awal drag.
                            val unridden = dockFrame.offset * (1f - p())
                            val open = dockT()
                            val base = dockFlyEase(open)
                            val ease = base + (dockEaseThumb(open) - base) * p()
                            return lerp(mini, rect.translate(0f, -unridden), ease)
                        }
                        // The banner's dissolve, firmed up into the cover's hard edge as
                        // it docks.
                        fun sleeveShown(): Float = bannerShown() * dockEase(dockT())
                        fun sleeveCorner(): Dp {
                            val corner = 8.dp * (1f - sleeveShown())
                            val t = dockT()
                            return if (dock == null || t >= 1f) corner else lerp(dock.miniArtCorner(), corner, t)
                        }

                        // The sleeve proper — card, banner and thumbnail in turn, see
                        // [sleeveRect]. Separate from the slot below, which keeps the
                        // card's place for the stats line and the gestures: a banner
                        // is not where the stats sit, nor where a drag should start.
                        Box(
                            modifier = Modifier
                                // Measured and placed at layout time rather than in
                                // composition, so the collapse costs a layout pass and
                                // not a recomposition per frame. Reports no height and
                                // only the box's width: the banner is wider than this
                                // box, and a child measured past its constraints gets
                                // re-centred on them. The width is so a right-to-left
                                // layout still places this at the box's left edge — a
                                // zero-wide node lands on its right, and the rect below,
                                // in left-to-right pixels, would start from there.
                                .layout { measurable, constraints ->
                                    // Stashed for the tile inside, which is measured
                                    // within this, and for the player's own draw.
                                    val mini = miniInBox()
                                    // Langsung dari cover mini ke rect tujuan (banner full-bleed),
                                    // tanpa mampir ke kartu di tengah: cover tetap menempel di tepi
                                    // kiri dan membesar ke kanan/atas sampai full bleed.
                                    val open = sleeveRect()
                                    // Which way the sheet is going, from its last movement:
                                    // opening rides the sheet as it always did, closing keeps
                                    // to the straighter path (see [DOCK_RIDE_SHARE]).
                                    val moved = dockFrame.offset - dockFrame.lastOffset
                                    if (!moved.isNaN() && moved != 0f) dockFrame.opening = moved < 0f
                                    dockFrame.lastOffset = dockFrame.offset
                                    if (mini != null) {
                                        // Eased toward the share of the direction the
                                        // sheet is going, not switched to it: a drag
                                        // that reverses must not move the cover.
                                        val shareTarget = if (dockFrame.opening) 1f else DOCK_RIDE_SHARE
                                        dockFrame.rideShare += (shareTarget - dockFrame.rideShare) * DOCK_RIDE_EASE
                                        dockFrame.ride = dockRide(open, mini) * dockFrame.rideShare
                                    } else {
                                        dockFrame.rideShare = 1f
                                    }
                                    val rect = fitToPanel(towardsDock(open, mini), mini != null, open)
                                    dockFrame.miniInBox = mini
                                    dockFrame.sleeve = rect
                                    val placeable = measurable.measure(
                                        Constraints.fixed(rect.width.roundToInt(), rect.height.roundToInt()),
                                    )
                                    layout(constraints.maxWidth, 0) {
                                        val x = rect.left.roundToInt()
                                        val y = rect.top.roundToInt()
                                        dockFrame.portalLeft = (boxLeftPx + x).toFloat()
                                        dockFrame.portalScale = 1f
                                        dockFrame.portalTop = (y - bannerTopPx).toFloat()
                                        placeable.place(x, y)
                                    }
                                }
                                // While it docks the sleeve is drawn by the player
                                // itself, over everything and outside the player's
                                // fade, rather than here among the things fading
                                // around it. The same node, laid out right here: only
                                // where its pixels land changes.
                                .drawWithContent {
                                    if (docking()) {
                                        dockFrame.recorded = true
                                        sleeveLayer.record { this@drawWithContent.drawContent() }
                                    } else {
                                        dockFrame.recorded = false
                                        drawContent()
                                    }
                                }
                                .graphicsLayer {
                                    // The paused shrink and the swipe nudge belong to
                                    // the full card alone. A banner shrinking or sliding
                                    // would open bare backdrop down the screen's edges,
                                    // and the mini player's cover does neither.
                                    val share = bannerShare()
                                    val idle = cardScale()
                                    val t = dockT()
                                    val open = idle + (1f - idle) * share
                                    val scale = if (t >= 1f) open else 1f + (open - 1f) * t
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = swipeSettle.value * (1f - p()) * (1f - share) * t
                                }
                                // Haze must observe the drawable layer itself, the
                                // banner included — a source on the surrounding layout
                                // only captured its mesh backdrop.
                                .hazeSource(playerHaze)
                                .graphicsLayer {
                                    // Hands its opacity to a full-bleed clip as the clip
                                    // takes over, and takes it straight back if there
                                    // is no clip mounted to hand it to. The clip is gone
                                    // by the collapse's half, so the sleeve is whole
                                    // again by the time it unmounts.
                                    // Whole while the clip's still is standing in for it.
                                    alpha = (
                                        if (stillTakesOver()) 1f
                                        else if (heroClip != null) 1f - canvasCover.floatValue
                                        else 1f
                                        ) *
                                        // Selama frame Spotify Canvas lama masih menutup
                                        // layar, sleeve lagu baru masuk perlahan di atasnya,
                                        // bukan muncul penuh dengan gambar lama di bawahnya.
                                        (if (dissolve.fullFrame != null && dissolve.fullProgress < 1f) {
                                            smootherStep(dissolve.fullProgress)
                                        } else {
                                            1f
                                        }) *
                                        // A music video has no square sleeve: its
                                        // picture box stands in, still frame first.
                                        // The sleeve is only the collapsed header's
                                        // thumbnail, and what flies to the mini player.
                                        (if (!videoMode || docking()) 1f else (p() * 2f - 1f).coerceIn(0f, 1f))
                                }
                                .graphicsLayer {
                                    val shown = sleeveShown()
                                    // A drop shadow grounds a photo; on the flat
                                    // placeholder tile it has nothing to sit behind, so
                                    // it just reads as a second, darker square ringing
                                    // the first. Only cast it once there's actually art,
                                    // and only as a card: the banner has no edge to cast
                                    // one from, so it comes in over the second half of a
                                    // collapse, once the dissolve has all but gone. Let
                                    // go of on the way to the mini player, whose cover
                                    // sits flat in its bar.
                                    shadowElevation = if (art.loaded || dissolve.outgoing != null || dissolve.cutHold) {
                                        10.dp.toPx() * (1f - 2f * shown).coerceAtLeast(0f) * dockT()
                                    } else {
                                        0f
                                    }
                                    shape = dockFrame.cornerShape(sleeveCorner())
                                    // What `.shadow` did: it clips only when it casts.
                                    clip = art.loaded || dissolve.outgoing != null || dissolve.cutHold
                                }
                                .graphicsLayer {
                                    // Clipped a second time, as `.shadow` and then
                                    // `.clip` always did: a card's anti-aliased corners
                                    // come out as they did before the banner moved in.
                                    shape = dockFrame.cornerShape(sleeveCorner())
                                    clip = true
                                    // The mask below erases part of what this layer
                                    // drew, which it can only do in a buffer of its own.
                                    compositingStrategy = if (sleeveShown() > 0f) {
                                        CompositingStrategy.Offscreen
                                    } else {
                                        CompositingStrategy.Auto
                                    }
                                }
                                // The banner dissolves into the backdrop where the
                                // card's bottom edge would have been, and firms back
                                // up into that edge as it collapses.
                                .drawWithContent {
                                    drawContent()
                                    val shown = sleeveShown()
                                    if (shown > 0f) {
                                        drawRect(
                                            // Along smootherstep, not a straight ramp,
                                            // so neither end of the dissolve shows as a line.
                                            brush = Brush.verticalGradient(
                                                colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                                                    val t = i / FADE_CURVE_STOPS.toFloat()
                                                    t to Color.Black.copy(alpha = 1f - shown * smootherStep(t))
                                                },
                                                startY = size.height * (1f - stillFadeFraction()),
                                                endY = size.height,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                },
                        ) {
                            // Empty state lives on this tile, not the AsyncImage: a
                            // background *and* a painter both trying to fill the same
                            // clipped shape is what read as two overlapping squares
                            // whenever there was nothing to paint. One layer, one square.
                            //
                            // Kept at the card's place and size however much of the
                            // banner the sleeve is standing in for: a placeholder is a
                            // card or it is nothing, and blown out to the banner it
                            // would only tint the top third of the screen. Under the
                            // cover, which hides it the moment there is one.
                            Box(
                                modifier = Modifier
                                    // As wide as the sleeve, for the same reason the
                                    // sleeve is as wide as its box: right to left.
                                    .layout { measurable, constraints ->
                                        val card = fitToPanel(
                                            towardsDock(cardRect(), dockFrame.miniInBox),
                                            dockFrame.miniInBox != null,
                                            cardRect(),
                                        )
                                        val sleeve = dockFrame.sleeve
                                        val placeable = measurable.measure(
                                            Constraints.fixed(card.width.roundToInt(), card.height.roundToInt()),
                                        )
                                        layout(constraints.maxWidth, 0) {
                                            placeable.place(
                                                (card.left - sleeve.left).roundToInt(),
                                                (card.top - sleeve.top).roundToInt(),
                                            )
                                        }
                                    }
                                    .graphicsLayer {
                                        // The card's own shrink and nudge, where the
                                        // sleeve around it is not taking them.
                                        val share = bannerShare()
                                        val idle = cardScale()
                                        val t = dockT()
                                        val scale = if (t >= 1f) {
                                            idle / (idle + (1f - idle) * share)
                                        } else {
                                            (1f + (idle - 1f) * t) / (1f + (idle + (1f - idle) * share - 1f) * t)
                                        }
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = swipeSettle.value * (1f - p()) * share * t
                                        // Its own corners only once it is smaller than
                                        // the sleeve; as the whole card it takes the
                                        // sleeve's clip, as it always did.
                                        shape = TileShape
                                        clip = share > 0f
                                    }
                                    .background(Color.Transparent),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!art.loaded && !canvasRendered && dissolve.outgoing == null && !dissolve.cutHold) {
                                    Icon(
                                        imageVector = AudifyIcons.MusicNote,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.35f),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .graphicsLayer {
                                                val scale = 1f - 0.5f * p()
                                                scaleX = scale
                                                scaleY = scale
                                            },
                                    )
                                }
                            }
                            // Show a small, fast cover while the full player
                            // resolution is still downloading/decoding. It sits
                            // under the main request and disappears as soon as
                            // that request succeeds, so transitions and Canvas
                            // compositing keep their existing ownership.
                            if (!art.loaded && art.url != null) {
                                AsyncImage(
                                    model = art.previewRequest,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = if (art.loaded) 0f else 1f },
                                )
                            }
                            AsyncImage(
                                // Decode at the sleeve's *expanded* size, always.
                                // Coil otherwise sizes the decode to however large
                                // this is when the request goes out — and changing
                                // track from the queue does that while the sleeve is
                                // collapsed to a thumbnail, leaving a thumbnail-sized
                                // bitmap to be blown back up when the queue closes.
                                // Skipping tracks with the transport keeps it sharp
                                // only because the sleeve happens to be full size at
                                // that moment.
                                //
                                // Asked for at the source's own size rather than the
                                // sleeve's: the banner is taller than the card is
                                // wide, and the one bitmap has to serve both shapes
                                // with nothing to upscale between them.
                                model = art.request,
                                contentDescription = null,
                                // Video thumbnails are 16:9; letterboxing them inside
                                // the square sleeve looks like a broken frame.
                                contentScale = ContentScale.Crop,
                                onState = art::onState,
                                // TextureView-backed canvas frames can arrive
                                // before Coil has decoded the sleeve. Alpha alone
                                // doesn't hide this layer for that window: a
                                // TextureView composites through its own hardware
                                // layer, and on some devices that layer wins the
                                // stacking order against a sibling Compose layer
                                // even when that layer's alpha is zero — so the
                                // still image's empty placeholder still shows
                                // through, above a perfectly healthy animated
                                // cover. Skipping the draw call outright leaves
                                // nothing there to composite, in the wrong order
                                // or otherwise; the request stays mounted so
                                // loading still finishes in the background and
                                // [PlayerArtwork.loaded] still flips the moment it does.
                                modifier = Modifier
                                    .fillMaxSize()
                                    // Cover baru meluncur masuk dari arah gerak (next
                                    // dari kanan, previous dari kiri) sambil mengendap
                                    // dari sedikit membesar ke ukuran normal.
                                    .graphicsLayer {
                                        val left = 1f - dissolve.progress
                                        val ease = left * left
                                        // Setelah frame canvas: cover baru muncul dari
                                        // blur + sedikit zoom ke tajam, tanpa geser.
                                        val framed = dissolve.frame != null
                                        val fluid = dissolve.fluid && dissolve.outgoing != null && !framed
                                        val settle = if (dissolve.light) {
                                            1f + 0.02f * ease
                                        } else if (fluid) {
                                            1f + 0.045f * dissolve.punch * ease
                                        } else {
                                            1f + (if (framed) 0.07f else 0.12f) * dissolve.punch * ease
                                        }
                                        scaleX = settle
                                        scaleY = settle
                                        translationX = if (framed || fluid || dissolve.light) {
                                            0f
                                        } else {
                                            dissolve.direction * dissolve.punch * size.width * 0.05f * ease
                                        }
                                        renderEffect = if (fluid) {
                                            dissolve.shaderIn.effect(
                                                incoming = true,
                                                progress = dissolve.progress,
                                                direction = dissolve.direction,
                                                punch = dissolve.punch,
                                                seed = dissolve.seed,
                                                width = size.width,
                                                height = size.height,
                                            )
                                        } else if (framed && renderEffectBlurSupported && ease > 0.01f) {
                                            val radius = 24f * dissolve.punch * ease
                                            BlurEffect(radius, radius, TileMode.Clamp)
                                        } else {
                                            null
                                        }
                                    }
                                    .drawWithContent {
                                        val frame = still()
                                        if (frame == null) {
                                            if (art.loaded || !canvasRendered) drawContent()
                                        } else if (
                                            // The clip's still in place of the cover —
                                            // see [stillTakesOver] — and, for the reason
                                            // above, drawn only while it can be seen.
                                            stillTakesOver() || !canvasRendered ||
                                            (heroMode && canvasCover.floatValue < 1f)
                                        ) {
                                            drawCropped(frame.image)
                                            // Landing on (or leaving) the mini player's
                                            // cover, which is the plain thumbnail: dissolve
                                            // the clip's frame into it rather than swap
                                            // at the last pixel.
                                            val swap = if (dock != null && art.loaded) {
                                                if (dockFrame.opening) {
                                                    ((DOCK_ART_SWAP_OPEN_FROM - dockT()) / DOCK_ART_SWAP_OPEN_SPAN).coerceIn(0f, 1f)
                                                } else {
                                                    ((DOCK_ART_SWAP_FROM - dockT()) / DOCK_ART_SWAP_SPAN).coerceIn(0f, 1f)
                                                }
                                            } else {
                                                0f
                                            }
                                            if (swap > 0f) {
                                                thumbLayer.alpha = swap
                                                thumbLayer.record { this@drawWithContent.drawContent() }
                                                drawLayer(thumbLayer)
                                            }
                                        }
                                    }
                                    // Keep the tap target on the final artwork layer:
                                    // the sleeve may be drawn from a captured Canvas
                                    // frame instead of the AsyncImage's own content.
                                    .clickable(
                                        enabled = p() < 0.01f && !queueOpen && !lyricsOpen,
                                        onClick = onOpenSongInfo,
                                    ),
                            )

                            // Cover sebelumnya, selalu ter-mount (alpha 0 saat tidak
                            // ada transisi) sehingga tidak pernah dimuat ulang dan
                            // tidak ada frame kosong. Saat transisi, cover lama
                            // tersapu keluar dari kiri ke kanan dengan tepi lembut
                            // sambil bergeser sedikit, memperlihatkan cover baru.
                            AsyncImage(
                                model = dissolve.held.request,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val sweeping = dissolve.outgoing != null
                                        val framed = dissolve.frame != null
                                        val t = dissolve.progress
                                        // framed: frame canvas menahan layar sampai lagu
                                        // pindah, lalu memudar (blur + zoom). Tanpa frame:
                                        // sapuan geser, kini dengan ekor memudar halus.
                                        alpha = when {
                                            framed && sweeping -> 1f - t
                                            framed -> 1f
                                            sweeping && dissolve.fluid -> 1f
                                            sweeping && dissolve.light -> 1f - smootherStep(t)
                                            sweeping -> 1f - smootherStep(((t - 0.62f) / 0.38f).coerceIn(0f, 1f))
                                            dissolve.cutHold -> 1f
                                            else -> 0f
                                        }
                                        // Cover lama ikut terbawa searah gerak (next ke
                                        // kiri, previous ke kanan), mengecil sedikit dan
                                        // miring seperti kartu yang dilepas.
                                        val move = dissolve.direction * dissolve.punch
                                        translationX = if (sweeping && !framed && !dissolve.fluid && !dissolve.light) -move * size.width * 0.30f * t else 0f
                                        val shrink = when {
                                            sweeping && framed -> 1f + 0.09f * dissolve.punch * t
                                            sweeping && dissolve.fluid -> 1f + 0.035f * dissolve.punch * smootherStep(t)
                                            sweeping && dissolve.light -> 1f - 0.02f * t
                                            sweeping -> 1f - 0.08f * dissolve.punch * t
                                            else -> 1f
                                        }
                                        scaleX = shrink
                                        scaleY = shrink
                                        rotationY = if (sweeping && !framed && !dissolve.fluid && !dissolve.light) move * 9f * t else 0f
                                        renderEffect = if (sweeping && !framed && dissolve.fluid) {
                                            dissolve.shaderOut.effect(
                                                incoming = false,
                                                progress = t,
                                                direction = dissolve.direction,
                                                punch = dissolve.punch,
                                                seed = dissolve.seed,
                                                width = size.width,
                                                height = size.height,
                                            )
                                        } else if (sweeping && !dissolve.light && renderEffectBlurSupported) {
                                            val radius = if (framed) {
                                                30f * dissolve.punch * smootherStep((t * 1.4f).coerceIn(0f, 1f))
                                            } else {
                                                12f * dissolve.punch * 4f * t * (1f - t)
                                            }
                                            if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
                                        } else {
                                            null
                                        }
                                        cameraDistance = 14f * this.density
                                        compositingStrategy = if (sweeping || framed) {
                                            CompositingStrategy.Offscreen
                                        } else {
                                            CompositingStrategy.Auto
                                        }
                                    }
                                    .drawWithContent {
                                        val grabbed = dissolve.frame
                                        if (grabbed != null) {
                                            // Klip portrait di hero tampil selebar player,
                                            // rata atas, setinggi aslinya. Frame-nya sudah
                                            // sebesar itu; di-crop ke kotak banner membuatnya
                                            // tampak ter-zoom dan bergeser dari canvas tadi.
                                            if (heroMode && grabbed.width < grabbed.height) {
                                                drawFrameTopAligned(grabbed)
                                            } else {
                                                drawCropped(grabbed)
                                            }
                                            return@drawWithContent
                                        }
                                        drawContent()
                                        if (dissolve.outgoing == null) return@drawWithContent
                                        // Efek cair memakai mask shader, bukan sapuan + kilau.
                                        if (dissolve.fluid || dissolve.light) return@drawWithContent
                                        val feather = size.width * 0.75f
                                        val forward = dissolve.direction >= 0f
                                        // Tepi sapuan: next menyapu dari kanan ke kiri,
                                        // previous dari kiri ke kanan. Tepi pudar sudah
                                        // masuk ke dalam cover sejak awal (lead), jadi sisi
                                        // yang disapu langsung terlihat memudar halus, bukan
                                        // datar dulu. Kekuatannya naik pelan (ramp) supaya
                                        // frame pertama tidak melompat.
                                        val lead = feather * 0.6f
                                        val ramp = smootherStep((dissolve.progress / 0.22f).coerceIn(0f, 1f))
                                        val startEdge = if (forward) size.width - lead else -feather + lead
                                        val endEdge = if (forward) -feather else size.width
                                        val start = startEdge + (endEdge - startEdge) * dissolve.progress
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                                                    val t = i / FADE_CURVE_STOPS.toFloat()
                                                    val base = if (forward) 1f - smootherStep(t) else smootherStep(t)
                                                    val keep = 1f - (1f - base) * ramp
                                                    t to Color.Black.copy(alpha = keep)
                                                },
                                                startX = start,
                                                endX = start + feather,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                        // Kilau cahaya yang ikut berjalan di tepi sapuan,
                                        // paling terang di tengah transisi.
                                        val glint = 4f * dissolve.progress * (1f - dissolve.progress) *
                                            0.35f * dissolve.punch
                                        if (glint > 0.01f) {
                                            val mid = start + feather * 0.5f
                                            val half = feather * 0.28f
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        Color.White.copy(alpha = glint),
                                                        Color.Transparent,
                                                    ),
                                                    startX = mid - half,
                                                    endX = mid + half,
                                                ),
                                                blendMode = BlendMode.Plus,
                                            )
                                        }
                                    },
                            )

                            // Where the clip plays when it can't have the banner:
                            // inside the same clip as the still art, taking the
                            // sleeve's corners, shadow and paused shrink for free.
                            if (!heroMode && canvas != null) {
                                WhileShown({ !collapsePastHalf }) {
                                    val stillStart = remember(canvas.url) { stillAtMount() }
                                    CanvasArtworkPlayer(
                                        canvas = canvas,
                                        isPlaying = isPlaying,
                                        // The panels first: a collapse the tap asked
                                        // for is paused from the tap, and then never
                                        // asks after its first frame of movement.
                                        pausedForTransition = lyricsOpen || queueOpen || queueDragging ||
                                            collapseStarted || dockMoving || overlayOpen.value,
                                        // The same stand-in as the banner's clip; here
                                        // the still is drawn by the sleeve around it.
                                        presentationAlpha = { if (stillTakesOver()) 0f else clipMixFade.value },
                                        startPositionMs = stillStart?.positionMs ?: 0L,
                                        revealInstantly = stillStart != null,
                                        captureStill = stillMoving,
                                        onStillCaptured = onStillCaptured,
                                        onResumed = onClipResumed,
                                        frameGrab = canvasFrameGrab,
                                        onRenderedChanged = { canvasRendered = it },
                                        frameCapturePx = if (legacyMesh) CANVAS_FRAME_CAPTURE_PX else 0,
                                        onFrameCaptured = {
                                            if (!tabletArtworkBackdrop && !lyricsOpen && !queueOpen) {
                                                canvasFrame = it
                                            }
                                        },
                                        refreshFrameEveryMs = if (
                                            tabletArtworkBackdrop || lyricsOpen || queueOpen || dockMoving
                                        ) null else meshRefreshMs,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }

                        // Ketuk dua kali pada cover = Like, dengan efek bintang.
                        val doubleTapLike = rememberDoubleTapLikeState()

                        // The card's slot: where the sleeve sits as a card, whether or
                        // not it is being drawn as one. Holds the stats line and takes
                        // the gestures, both of which belong to the card's place even
                        // while the artwork runs full bleed around it.
                        Box(
                            modifier = Modifier
                                // The lambda overload deliberately: the Dp one reads
                                // its arguments at composition, so an animated offset
                                // recomposes and re-measures this Box once per frame.
                                // Read at placement instead, the same movement costs a
                                // placement pass.
                                .offset {
                                    // In full bleed the sleeve is wider than this box, but
                                    // the node itself is clamped to the box, so it is moved
                                    // by the half it cannot hold: its centre stays the
                                    // sleeve's centre and the stats stay centred on screen.
                                    val side = artSize().roundToPx()
                                    val nodeWidth = side.coerceAtMost(boxWidthPx)
                                    IntOffset(
                                        artStart().roundToPx() + (side - nodeWidth) / 2,
                                        artTop().roundToPx(),
                                    )
                                }
                                // What `.size(artSize)` measured, asked at measure
                                // time instead of composition. Measured at the full side,
                                // not clamped to the box, so the content is centred on the
                                // sleeve's real width and overhangs the node evenly.
                                .layout { measurable, constraints ->
                                    val side = artSize().roundToPx()
                                    val placeable = measurable.measure(Constraints.fixed(side, side))
                                    val nodeWidth = side.coerceAtMost(constraints.maxWidth)
                                    layout(nodeWidth, side) {
                                        placeable.placeRelative(-(side - nodeWidth) / 2, 0)
                                    }
                                }
                                // Where the dismiss band starts. Read here, above the
                                // paused shrink below, so the band covers the sleeve's
                                // slot rather than the 86% of it that is drawn while
                                // paused — the ring of backdrop the shrink opens up is
                                // still the artwork as far as a finger is concerned, and
                                // a band that breathed with the shrink would hand it
                                // back and forth on every play and pause.
                                .onGloballyPositioned { dismissBandTop = it.boundsInRoot().top }
                                .graphicsLayer {
                                    // The paused shrink and the swipe nudge only make
                                    // sense on the full sleeve.
                                    val idle = cardScale()
                                    scaleX = idle
                                    scaleY = idle
                                    translationX = swipeSettle.value * (1f - p())
                                }
                                // Collapsed, the sleeve is the way back: tapping the
                                // thumbnail puts the queue or the lyrics away again.
                                .then(
                                    if (queueOpen || lyricsOpen) {
                                        Modifier.clickable {
                                            queueOpen = false
                                            closeLyrics()
                                        }
                                    } else {
                                        Modifier.doubleTapToLike(
                                            state = doubleTapLike,
                                            enabled = signedIn || song.localUri != null,
                                        ) {
                                            // Hanya menyukai: ketuk dua kali pada lagu yang
                                            // sudah disukai tidak membatalkannya.
                                            if (likeStatus != LikeStatus.LIKE) {
                                                haptics.play(Haptic.ToggleOn)
                                                onToggleLike()
                                            } else {
                                                haptics.play(Haptic.Tap)
                                            }
                                        }
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Measured stats stay on the sleeve's bottom centre. They
                            // fade away with Spotify's lower control deck rather than
                            // following the compact credits to the bottom edge.
                            WhileShown({ !collapsePastHalf }) {
                                SleeveNerdStats(
                                    song = song,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .graphicsLayer {
                                            // Tidak tampil selama cover terbang: cover digambar di
                                            // atas semuanya dan akan menutupi teks ini.
                                            val dockShown = ((dockT() - 0.85f) / 0.15f).coerceIn(0f, 1f)
                                            alpha = (1f - p() * 2f) * spotifyChromeAlpha * dockShown
                                        },
                                )
                            }
                            DoubleTapLikeBurst(
                                state = doubleTapLike,
                                reduceMotion = lyricsTranslation.reduceMotion,
                                modifier = Modifier.matchParentSize(),
                            )
                        }

                        // The music video, across the player's whole width — the
                        // same gutters as everything under it — at its own shape,
                        // centred where the sleeve's square sits. Not the sleeve's
                        // width: that square is bounded by the screen's height, so
                        // on a phone it is narrower than the screen. Nor its paused
                        // shrink: a video doesn't breathe. Put away for the
                        // collapse into the lyrics or the queue, where the thumbnail
                        // is the still sleeve, and for the trip to the mini player,
                        // which takes the picture over.
                        if (videoMode) {
                            WhileShown({ !collapsePastHalf && !docking() }) {
                                val videoAspect by PlayerPlatform.host.musicVideoAspect
                                    .collectAsStateWithLifecycle()
                                val aspect = videoAspect.coerceIn(1f, 2.4f)
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            if (squareVideo) {
                                                val side = artSize().roundToPx()
                                                return@offset IntOffset(
                                                    fromStart(artStart().roundToPx().toFloat(), side.toFloat()).roundToInt(),
                                                    artTop().roundToPx(),
                                                )
                                            }
                                            val height = (boxWidthPx / aspect).roundToInt()
                                            val centre = (artTop() + artSize() / 2).roundToPx()
                                            IntOffset(0, centre - height / 2)
                                        }
                                        .layout { measurable, _ ->
                                            val width = if (squareVideo) artSize().roundToPx() else boxWidthPx
                                            val height = if (squareVideo) width else (boxWidthPx / aspect).roundToInt()
                                            val placeable = measurable.measure(Constraints.fixed(width, height))
                                            layout(width, height) { placeable.placeRelative(0, 0) }
                                        }
                                        .graphicsLayer {
                                            alpha = (1f - p() * 2f).coerceIn(0f, 1f)
                                            translationX = swipeSettle.value * (1f - p())
                                        },
                                ) {
                                    // Black with a spinner under the picture until
                                    // its first frame lands.
                                    if (!videoRendered) {
                                        VideoLoadingBackdrop(
                                            Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(10.dp)),
                                        )
                                    }
                                    MusicVideoSurface(
                                        videoId = song.videoId,
                                        fit = !squareVideo,
                                        onRenderedChanged = { videoRendered = it },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                    VideoCornerControls(
                                        fullscreen = false,
                                        onToggleFullscreen = screenOrientation::landscape,
                                        onOpenQuality = { showVideoQuality = true },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp),
                                    )
                                }
                            }
                        }

                        // Sits in the gap under the sleeve, clear of its rounded
                        // corners and shadow — no box, no clip, nothing for the art
                        // itself to be cropped by. Just a glyph that fades in with
                        // the drag to hint which way a release would skip.
                        //
                        // Shown under the banner as well as under the card, and it is
                        // the only feedback the drag has there: a card can slide with
                        // the finger, but a full-bleed image sliding would open a strip
                        // of bare backdrop down one edge of the screen. It lands where
                        // the banner has all but dissolved, so it reads against the
                        // backdrop rather than against the artwork.
                        if (swipeHintShown) {
                            val showNext = swipeHintNext
                            val enabled = if (showNext) hasNext else hasPrevious
                            val hintAlpha = if (enabled) 0.85f else 0.3f
                            Icon(
                                imageVector = if (showNext) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset {
                                        IntOffset(0, (artTop() + artSize() + (ART_TITLE_GAP - 16.dp) / 2).roundToPx())
                                    }
                                    .size(16.dp)
                                    .graphicsLayer {
                                        alpha = (abs(swipeSettle.value) / swipeThreshold)
                                            .coerceIn(0f, 1f) * (1f - p()) * hintAlpha
                                    },
                            )
                        }

                        // ---- Title + menu ----
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                // Collapsed, this row shares the header with the sleeve
                                // rather than sitting under it, and the two are not the
                                // same height — centring the credits in the taller of
                                // the two boxes left them riding low against the
                                // artwork they belong to. Only as it collapses: opened
                                // out, the row is below the sleeve and owns its band.
                                // Read the animated value during placement. The Dp
                                // overload would recompose and remeasure this whole
                                // weighted player region on every animation frame.
                                .offset {
                                    IntOffset(
                                        x = 0,
                                        y = (
                                            currentTitleTop() -
                                                lerp(0.dp, (HEADER_HEIGHT - THUMB_SIZE) / 2, p())
                                        ).roundToPx(),
                                    )
                                }
                                // What `.padding(start = titleStart)` laid out, asked at
                                // measure time instead of composition.
                                .layout { measurable, constraints ->
                                    val start = titleStart().roundToPx()
                                    val placeable = measurable.measure(constraints.offset(horizontal = -start))
                                    layout(
                                        constraints.constrainWidth(placeable.width + start),
                                        constraints.constrainHeight(placeable.height),
                                    ) { placeable.placeRelative(start, 0) }
                                }
                                .height(HEADER_HEIGHT)
                                // Where the dismiss band ends — see its top on the
                                // artwork above. Taken from the row rather than added up
                                // from the sleeve so the gap between the two is inside
                                // the band as well: it is a gap in one block, not a seam
                                // between two, and a finger should not be able to find it.
                                .onGloballyPositioned { dismissBandBottom = it.boundsInRoot().bottom }
                                .onGloballyPositioned { dockFrame.titleRow = it }
                                // While docking, drawn by the player's own draw above
                                // the artwork rather than here beneath it.
                                .drawWithContent {
                                    if (docking()) {
                                        titleLayer.record { this@drawWithContent.drawContent() }
                                    } else {
                                        drawContent()
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // How far the title and artist may run out past the left of
                            // the row, to the screen's edge, where their fade is. Only
                            // while the credits are the screen: collapsed, that edge is
                            // the thumbnail.
                            val bleedNow = {
                                if (!(lyricsOpen || queueOpen || queueDragging) && !collapsePastSettling) {
                                    PLAYER_GUTTER
                                } else {
                                    0.dp
                                }
                            }
                            Column(
                                Modifier
                                    .weight(1f)
                                    // Scaling the already measured type is a draw-only
                                    // operation. Animating fontSize forced both marquee
                                    // texts through shaping and measurement every frame.
                                    .graphicsLayer {
                                        val scale = 1f - 0.2f * p()
                                        scaleX = scale
                                        scaleY = scale
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    }
                                    // Wider to the left by the bleed, reporting its old
                                    // width, so the buttons beside it stay where they were
                                    // while the clip and fade of the lines inside reach
                                    // the screen's edge.
                                    .layout { measurable, constraints ->
                                        val bleed = bleedNow().roundToPx()
                                        val placeable = measurable.measure(
                                            constraints.copy(
                                                minWidth = constraints.minWidth + bleed,
                                                maxWidth = if (constraints.hasBoundedWidth) {
                                                    constraints.maxWidth + bleed
                                                } else {
                                                    constraints.maxWidth
                                                },
                                            ),
                                        )
                                        layout((placeable.width - bleed).coerceAtLeast(0), placeable.height) {
                                            placeable.placeRelative(-bleed, 0)
                                        }
                                    },
                            ) {
                                // Only the title's own overflow gates the artist's stagger
                                // below — an artist line that's long on its own has no
                                // reason to wait on a title that already fits.
                                var titleOverflowing by remember { mutableStateOf(false) }
                                // Only while these credits are the screen. Collapsed into
                                // a header over the queue or the lyrics they are a label
                                // on a list, and a label that crawls pulls the eye off
                                // whatever is being read below it.
                                //
                                // Asked inside the crossfade's own content, so the
                                // switch recomposes the two lines and not the box
                                // round the whole sleeve — and asked of the panels
                                // first, so a collapse a tap asked for stops the crawl
                                // with the tap, instead of a frame into the movement.
                                val scrolls = {
                                    !(lyricsOpen || queueOpen || queueDragging) && !collapsePastSettling
                                }
                                // Targeted on the words rather than the videoId: two
                                // cuts that share a title cross-fade into the exact
                                // same text, which is nothing at all and leaves the
                                // marquee where it was; a cut that renames the song
                                // ("… (Live)") dissolves into the new one instead of
                                // snapping while the rest of the switch moves around
                                // it.
                                TrackTextSwitch(song, Modifier.fillMaxWidth()) { shown ->
                                    val scrolling = scrolls()
                                    val bleed = bleedNow()
                                    val artistColor = LocalPlayerTint.current.copy(alpha = 0.55f)
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                        MarqueeText(
                                            text = shown.title,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontSize = 20.sp,
                                            ),
                                            color = Color.White,
                                            enabled = scrolling,
                                            edgeBleed = bleed,
                                            leading = if (shown.isExplicit == true) {
                                                { ExplicitBadge(color = artistColor) }
                                            } else {
                                                null
                                            },
                                            onOverflowChange = { titleOverflowing = it },
                                            modifier = Modifier.weight(1f).opensPage(shown.albumId, onOpenAlbum),
                                        )
                                        }
                                        ArtistCreditsMarquee(
                                            text = shown.artist,
                                            credits = remember(shown.artist, shown.artists, shown.artistId) {
                                                artistCredits(shown.artist, shown.artists, shown.artistId)
                                            },
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = FontWeight.W500,
                                                fontSize = 20.sp,
                                            ),
                                            color = artistColor,
                                            enabled = scrolling,
                                            edgeBleed = bleed,
                                            startDelayMillis = if (titleOverflowing) MARQUEE_ARTIST_STAGGER_MS else 0L,
                                            onOpenArtist = onOpenArtist,
                                        )
                                        if (ambientXpLabel != null) {
                                            Text(
                                                text = ambientXpLabel,
                                                color = Color(0xFFB8B8BC),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 1.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            // Beside the credits rather than down in the toggle row:
                            // liking is about *this song*, and the row below is about
                            // how the queue plays. Guests get nothing to tap, since
                            // there's no account to record it against — except on a
                            // local file or a finished download, whose star is the
                            // device's own Liked playlist and needs no account.
                            if (signedIn || song.localUri != null) {
                                val liked = likeStatus == LikeStatus.LIKE
                                CircleGlyph(
                                    icon = if (liked) AudifyIcons.StarFilled else AudifyIcons.Star,
                                    contentDescription = stringResource(
                                        if (liked) Res.string.remove_from_liked else Res.string.like,
                                    ),
                                    onClick = onToggleLike,
                                    active = liked,
    haptic = if (liked) Haptic.ToggleOff else Haptic.ToggleOn,
    size = 28.dp,
    popOnActive = true,
)
Spacer(Modifier.width(12.dp))
                            }
                            // While the lyrics are up the menu glyph becomes the share
                            // entry: the same pick mode a long-press on a line opens,
                            // only on phones where a card can actually be made. While
                            // picking it is the way back out again — the bar below
                            // already holds Share.
                            // Only once the sleeve has fully collapsed: the moment it starts
                            // coming back the glyph is the menu again.
                            // And only while the half player under the lyrics is tucked
                            // away: with it up, the screen is the player again and the
                            // glyph is its menu. A pick in progress keeps its Close
                            // whichever way the controls are.
                            val lyricsShareGlyphVisible = lyricsOpen && collapseDone && lyricsShareEnabled &&
                                !lyrics.isNullOrEmpty() && (!lyricsControlsOpen || lyricPicker.picking)
                            CircleGlyph(
                                icon = when {
                                    showRevertCue -> Icons.AutoMirrored.Rounded.Undo
                                    lyricsShareGlyphVisible && lyricPicker.picking -> Icons.Rounded.Close
                                    lyricsShareGlyphVisible -> LocalShareIcon.current
                                    else -> Icons.Rounded.MoreHoriz
                                },
                                contentDescription = stringResource(
                                    when {
                                        showRevertCue -> Res.string.more
                                        lyricsShareGlyphVisible && lyricPicker.picking -> Res.string.cancel
                                        lyricsShareGlyphVisible -> Res.string.share
                                        else -> Res.string.more
                                    },
                                ),
                                onClick = when {
                                    showRevertCue -> onOpenMenu
                                    lyricsShareGlyphVisible && lyricPicker.picking -> lyricPicker.cancel
                                    lyricsShareGlyphVisible -> lyricPicker.beginPicking
                                    else -> onOpenMenu
                                },
                                haptic = if (lyricsShareGlyphVisible && !showRevertCue) {
                                    Haptic.Select
                                } else {
                                    Haptic.Tap
                                },
                                size = 28.dp,
                                modifier = Modifier.menuAnchor(),
                            )
                        }

                        // [lyricsOpen] asked first: a close has already hidden the
                        // panel, and doesn't then listen for the sleeve leaving the
                        // header — which is its first frame of moving.
                        val lyricsPanelVisible = lyricsOpen && collapseDone
                        val lyricsPanelShown = lyricsPanelVisible || (leavingLyrics && !lyricsOpen)
                        if (lyricsPanelShown) {
                                LyricsTranslationMotion(
                                    trigger = lyricsTranslation.transition,
                                    reduceMotion = lyricsTranslation.reduceMotion,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = HEADER_HEIGHT)
                                        // Keep the prepared list measured but completely
                                        // outside hit-testing/drawing until it is needed.
                                        .offset {
                                            if (lyricsPanelShown) IntOffset.Zero else IntOffset(100_000, 0)
                                        }
                                        // Arrives after the sleeve has finished collapsing
                                        // into the header rather than during — see
                                        // [collapseDone]. Fading lyrics in over a sleeve
                                        // still mid-collapse doubled the same movement in
                                        // two places on screen at once, and composing them
                                        // there was what made the collapse stutter.
                                        .graphicsLayer {
                                            val swap = paneSwap.floatValue
                                            val travel = 18.dp.toPx()
                                            if (lyricsPanelVisible) {
                                                alpha = panelFade.value * swap
                                                translationY = (1f - swap) * travel
                                                val s = 0.97f + 0.03f * swap
                                                scaleX = s
                                                scaleY = s
                                            } else if (lyricsPanelShown) {
                                                alpha = panelFade.value * (1f - swap)
                                                translationY = -swap * travel * 0.5f
                                                val s = 1f - 0.03f * swap
                                                scaleX = s
                                                scaleY = s
                                            } else {
                                                alpha = 0f
                                            }
                                        },
                                ) { particleProgress ->
                                    // Selama memudar keluar (atau satu frame saat lagu baru
                                    // tiba), panel memegang isi lagu lama, bukan skeleton baru.
                                    val lyricsLeaving = lyricsExit?.takeIf { !lyricsOpen }
                                        ?: lyricsHold
                                            .takeIf {
                                                lyricsOpen && lyricsExit == null &&
                                                    it.trackId != song.videoId
                                            }
                                            ?.let {
                                                LyricsExit(it.trackId, it.lines, it.subLines, it.looking)
                                            }
                                    LyricsPanel(
                                        lines = lyricsLeaving?.lines ?: lyrics.orEmpty(),
                                        subLines = if (lyricsLeaving != null) {
                                            lyricsLeaving.subLines
                                        } else {
                                            lyricsTranslation.subLines
                                        },
                                        artworkUrl = remoteArt,
                                        trackKey = lyricsLeaving?.trackId ?: song.videoId,
                                        playhead = lyricsPlayhead,
                                        looking = lyricsLeaving?.looking ?: !lyricsUnavailable,
                                        isPlaying = isPlaying && position.advancing,
                                        active = lyricsPanelVisible,
                                        onSeekToLine = seekToLyric,
                                        controlsOpen = lyricsControlsOpen,
                                        onRevealControls = { lyricsControlsOpen = true },
                                        onHideControls = { lyricsControlsOpen = false },
                                        translationProgress = particleProgress,
                                        onScrollingChange = { lyricsScrolling = it },
                                        canPick = lyricsShareEnabled,
                                        picking = lyricPicker.picking,
                                        picked = lyricPicker.picks,
                                        onPickLine = lyricPicker.pick,
                                        onTogglePick = lyricPicker.toggle,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                            // Floated over the foot of the lyrics rather than placed in
                            // the controls below them. In the controls it was a row of
                            // layout like any other, and the bottom block is measured at
                            // its natural height — so the button's 34dp came straight
                            // off the panel above it and the lyrics lost a line. Drawn
                            // here it costs the panel nothing and still reads as sitting
                            // on top of the half player, because that is where it is.
                            //
                            // Arrives and leaves on the controls' own fade: the panel is
                            // for reading, and a control parked over the words when
                            // nobody asked for the controls is one more thing between
                            // the reader and them.
                            val translateShown = lyricsPanelVisible && lyricsControlsOpen
                            val translateFade by animateFloatAsState(
                                targetValue = if (translateShown) 1f else 0f,
                                animationSpec = tween(if (translateShown) 220 else 160),
                                label = "translateFade",
                            )
                            if (translateFade > 0.01f && !lyricPicker.picking) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .graphicsLayer { alpha = translateFade },
                                ) {
                                    RomanizationToggleButton(
                                        state = lyricsTranslation.romanizationState,
                                        showingRomanization = lyricsTranslation.showingRomanization,
                                        enabled = translateShown && !lyrics.isNullOrEmpty(),
                                        onClick = lyricsTranslation.toggleRomanization,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .graphicsLayer { alpha = translateFade },
                                ) {
                                    TranslationToggleButton(
                                        state = lyricsTranslation.translationState,
                                        showingTranslation = lyricsTranslation.showingTranslation,
                                        // Not tappable on the way out: a disc at 20%
                                        // opacity is on its way to gone, not a target.
                                        enabled = translateShown && !lyrics.isNullOrEmpty(),
                                        onClick = lyricsTranslation.toggleTranslation,
                                    )
                                }
                            }
                            // The bar arrives and leaves without a transition of its own:
                            // it is an instruction over the words, and one that has to
                            // be legible the instant it is on. Anything that animated
                            // would be over the reader's first pick anyway.
                            if (lyricPicker.picking) {
                                LyricsPickBar(
                                    shareEnabled = lyricPicker.picks.isNotEmpty() &&
                                        !lyricPicker.overBudget,
                                    onCancel = lyricPicker.cancel,
                                    onShare = lyricPicker.share,
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                )
                            }
                        }

                        // Toggles and the queue arrive after the sleeve has finished
                        // travelling, and leave before it starts coming back.
                        // Held back until the sleeve has settled, exactly as the lyric
                        // sheet above is — except while a finger is actually dragging
                        // the queue in. A drag is direct manipulation: the queue has to
                        // be under the finger the whole way for the gesture to mean
                        // anything, and the person doing it is setting the pace, so
                        // there is no animation of ours for the composition to trip up.
                        //
                        // Gone with [queueOpen], as the lyrics are with theirs, rather
                        // than a frame later when the sleeve first moves: listening
                        // for that frame was a recomposition on it.
                        val queuePanelVisible = !lyricsOpen &&
                            (queueDragging || (queueOpen && queueShowing && collapseDone))
                        val queuePanelShown = queuePanelVisible || (leavingQueue && lyricsOpen)
                        if (queuePanelShown) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = HEADER_HEIGHT)
                                    .offset {
                                        if (queuePanelShown) IntOffset.Zero else IntOffset(100_000, 0)
                                    }
                                    .graphicsLayer {
                                        val swap = paneSwap.floatValue
                                        val travel = 18.dp.toPx()
                                        if (!queuePanelVisible) {
                                            // Keluar menuju lirik: memudar sambil naik tipis.
                                            alpha = if (queuePanelShown) panelFade.value * (1f - swap) else 0f
                                            translationY = if (queuePanelShown) -swap * travel * 0.5f else 0f
                                            val s = if (queuePanelShown) 1f - 0.03f * swap else 1f
                                            scaleX = s
                                            scaleY = s
                                        } else {
                                            alpha = if (queueDragging) {
                                                ((queueSlide.floatValue - 0.45f) / 0.55f).coerceIn(0f, 1f)
                                            } else {
                                                panelFade.value * swap
                                            }
                                            translationY = (1f - queueSlide.floatValue) * 26.dp.toPx() +
                                                (1f - swap) * travel
                                            val s = 0.97f + 0.03f * swap
                                            scaleX = s
                                            scaleY = s
                                        }
                                    },
                            ) {
                                InlineQueue(
                                    queue = queue,
                                    currentIndex = queueIndex,
                                    autoplayEnabled = autoplayEnabled,
                                    controlsLocked = controlsLocked,
                                    onJumpTo = onJumpTo,
                                    onRemove = onRemoveFromQueue,
                                    onMove = onMoveInQueue,
                                    onOpenSongMenu = onOpenQueueSongMenu,
                                    onClear = onClearQueue,
                                    onScrollingChange = { queueScrolling = it },
                                    onDragActiveChange = onQueueDragActiveChange,
                                    shuffleEnabled = shuffleEnabled,
                                    repeatMode = repeatMode,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onToggleAutoplay = onToggleAutoplay,
                                    collapsePlayerOnScroll = true,
                                    onRevealPlayer = { queueControlsOpen = true },
                                    onHidePlayer = { queueControlsOpen = false },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // ---- Bottom: lyric strip, scrubber, transport, volume, toggles ----
                    // One block, measured at its natural height and pinned to the foot
                    // of the player. Whatever is left over above it is the artwork's,
                    // which is what keeps this row of controls in the same place on
                    // every screen instead of being shoved off the bottom of a tall one.
                    SlidingPlayerDeck(
                        // A pick owns the screen: the transport is hidden for as long
                        // as it is on, and a scroll that would reveal it is refused
                        // (see [LyricsPanel]'s bottom-half tap), so nothing brings the
                        // player back under somebody choosing lines.
                        visible = !lyricPicker.picking &&
                            (!lyricsOpen || lyricsControlsOpen) &&
                            (!queueOpen || queueControlsOpen) &&
                            (!spotifyCanvasPresentation || spotifyCanvasControlsOpen || transitionHold),
                        reveal = playerDeckReveal,
                        // Back to the main player from lyrics or the queue with the
                        // deck stood down: the sleeve is about to come back out, so
                        // the deck has to hold its full height from the first frame.
                        // Asked when the deck is shown rather than read here — [p]
                        // read in this scope recomposes the whole player with it.
                        fadeIn = { !lyricsOpen && !queueOpen && p() > 0f },
                    ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.onSizeChanged { size ->
                            if (spotifyCanvasPresentation) {
                                val measuredHeight = with(density) { size.height.toDp() }
                                if (measuredHeight != spotifyCanvasDeckHeight) {
                                    spotifyCanvasDeckHeight = measuredHeight
                                }
                            }
                        },
                    ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = PLAYER_MAX_WIDTH)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                    // Current lyric, one line, directly above the scrubber. It stays in
                    // the layout — and stays fully visible — whether or not the queue
                    // is open: dropping it would shorten this block and the controls
                    // under it would jump the moment the queue started sliding in, and
                    // fading it away behind the queue left this the one place in the
                    // player where the current line simply vanished.
                    //
                    // Switched off in Settings it goes entirely, rather than sitting
                    // there saying no lyrics were found: none were looked for. It is
                    // accompanied by a dedicated lyrics button in the bottom row. Its
                    // one-line slot remains, invisibly, so opening lyrics cannot grow
                    // the half-player merely to make room for the source label.
                    if (!lyricsOpen && lyricStripEnabled) {
                        CurrentLyricStrip(
                            lines = lyricsTranslation.displayedLyrics,
                            trackKey = song.videoId,
                            playhead = lyricsPlayhead,
                            isPlaying = isPlaying && position.advancing,
                            durationMs = durationMs,
                            lyricsUnavailable = lyricsUnavailable,
                            loadingText = lyricsLoadingText,
                            // Still visible over the queue, so still a valid way in:
                            // opens the same full lyrics panel it always has, closing
                            // the queue behind it the same way the "Up next" glyph
                            // closes lyrics behind the queue.
                            onClick = openLyrics,
                        )
                    }
                    if (!lyricsOpen && !lyricStripEnabled) {
                        Text(
                            text = "\u00A0",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = 6.dp)
                                .padding(vertical = 4.dp),
                        )
                    }
                    if (lyricsOpen) {
                        LyricsStatusWithChange(
                            status = lyricsTranslation.status,
                            onStatusClick = { showLyricsProviders = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = 6.dp)
                                .padding(vertical = 4.dp),
                        )
                    }
                    val transitionWindow by PlayerSettings.smartTransitionWindow.collectAsStateWithLifecycle()
                    PlayerScrubber(
                        shown = shown,
                        durationMs = durationMs,
                        replayHeatmap = replayHeatmap,
                        loading = versionSwitching ||
                            (isLoading && !scrub.scrubbing && scrub.pendingSeek == null),
                        mixing = mixing && !scrub.scrubbing,
                        // Hidden while scrubbing: the planner is still describing
                        // where the transition *would* be, and a marker sitting under
                        // a finger that is moving the playhead invites reading it as
                        // a drag target.
                        transitionWindow = transitionWindow
                            ?.takeIf { !scrub.scrubbing && it.end > it.start }
                            ?.let { it.start..it.end },
                        onScrub = onScrub,
                        onScrubFinished = onScrubFinished,
                    ) {
                        PlaybackQualityLabel(
                            song = song,
                            isLoading = isLoading,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 8.dp),
                        )
                    }

                    // The transport rides midway between the two blocks it separates:
                    // the scrubber above it, and the volume bar and toggle row below,
                    // which sit close enough together to read as one. Both of its own
                    // gaps take half the spread, so on a tall screen it holds the
                    // centre rather than drifting up under the seek bar.
                    Spacer(Modifier.height(28.dp + (if (heroMode) controlSpread else 0.dp) / 2))

                    TransportRow(
                        isPlaying = isPlaying,
                        previousEnabled = !controlsLocked &&
                            (hasPrevious || pastRestartPoint),
                        nextEnabled = !controlsLocked && hasNext,
                        onPrevious = skipPrevious,
                        onPlayPause = onPlayPause,
                        onNext = skipNext,
                    )

                    // Keep the volume slot's full footprint when its contents are
                    // hidden. Removing the slot itself shortened the controls by 50dp
                    // and moved every control below it. A display preference should not
                    // change the half-player's geometry.
                    Spacer(Modifier.height(0.dp + (if (heroMode) controlSpread else 0.dp) / 2))

                    if (!hideVolumeBar) {
                        // Extra air only while the slider is shown, so it doesn't
                        // crowd the transport above or the icon row below. The
                        // hidden state keeps its old footprint. The deck is measured
                        // at natural height, so the lyric strip on or off changes
                        // nothing here: the artwork simply takes what is left.
                        Spacer(Modifier.height(8.dp))
                        VolumeRow(
                            value = { volume.level.value },
                            onValueChange = onVolumeChange,
                            onValueChangeFinished = onVolumeChangeFinished,
                        )
                        Spacer(Modifier.height(12.dp))
                    } else {
                        Spacer(Modifier.height(VOLUME_ROW_HEIGHT))
                    }

                    // The volume slider already has 13dp below its drawn track.
                    // Balance that invisible inset with the caption gap below the icons.
                    Spacer(Modifier.height(0.dp))

                    playerActions()
                    Spacer(Modifier.height(20.dp))
                    }
                    }
                    }
                    }
                }
            }
        }
    }
}

/**
 * The upward half of the sleeve's vertical gesture: dragged up, the artwork
 * block pulls the queue in behind it, following the finger the whole way and
 * settling to whichever end it was nearer on release.
 *
 * Downward is deliberately not ours. The sheet the player sits in is what closes
 * when the sleeve is dragged that way, and it can only read a drag it was
 * allowed to see — so a downward crossing of the touch slop is left entirely
 * alone and this returns having consumed nothing at all.
 *
 * Which of the two it is can only be known at the crossing, which is why the
 * decision is made there rather than at the press. A pointer event reaches a
 * child before its parent, so consuming the very event that crossed the slop is
 * enough to keep the sheet out of an upward drag, and letting that one event
 * through is enough to hand it a downward one — the sheet's own slop detector
 * gives up the moment it sees a change already spoken for.
 *
 * @param travel how far the sleeve has to be dragged for the queue to arrive.
 * @param slide the 0..1 the player's whole layout reads off.
 * @param onHold true while the finger owns [slide] and false when it hands it
 *   back; the settling animation is parked in between so the two never write the
 *   same value on alternate frames.
 * @param onSettle the state the release decided on, which that animation then
 *   finishes reaching from wherever the finger left off.
 */
private suspend fun AwaitPointerEventScope.dragQueueIn(
    down: PointerInputChange,
    travel: Float,
    slide: MutableFloatState,
    onHold: (Boolean) -> Unit,
    onSettle: (Boolean) -> Unit,
) {
    // A block with nowhere to travel — a player not yet measured — would divide
    // by nothing and snap the queue open on the first pixel of movement.
    if (travel < 1f) return

    var pulled = 0f
    val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
        if (overSlop < 0f) {
            pulled = -overSlop
            change.consume()
        }
    }
    if (drag == null || pulled <= 0f) return

    onHold(true)
    val velocity = VelocityTracker()
    velocity.addPointerInputChange(drag)
    slide.floatValue = (pulled / travel).coerceIn(0f, 1f)
    verticalDrag(drag.id) { change ->
        velocity.addPointerInputChange(change)
        pulled -= change.positionChange().y
        slide.floatValue = (pulled / travel).coerceIn(0f, 1f)
        change.consume()
    }

    // A flick decides on its own — it says "open" without asking the finger to
    // travel at all. Anything slower goes to whichever end it got nearer to.
    val flick = -velocity.calculateVelocity().y
    val open = when {
        flick >= QUEUE_FLICK_VELOCITY -> true
        flick <= -QUEUE_FLICK_VELOCITY -> false
        else -> slide.floatValue >= QUEUE_CARRY_FRACTION
    }
    onHold(false)
    onSettle(open)
}
