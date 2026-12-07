package com.music.audify.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import coil3.compose.LocalPlatformContext
import com.music.audify.ui.graphics.argbPixels
import com.music.audify.ui.graphics.forPixelAccess
import com.music.audify.ui.graphics.imageBitmapOf
import com.music.audify.ui.graphics.toImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.music.audify.ui.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.music.audify.data.model.CARD_ART_PX
import com.music.audify.data.model.PLAYER_ART_PX
import com.music.audify.data.model.artworkAt
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The artwork's own colours, upside down and reduced to a mesh, for the player
 * to stand on.
 *
 * [MeshGradientBackground] answers a different question: it asks the quantiser
 * what colours a sleeve is *about* and paints four blobs of them. That is why a
 * cover that is nine-tenths black with a red stripe came out as a red screen —
 * the quantiser reports red because red is the interesting answer, and nothing
 * downstream knows how little of the picture it was. It also has no idea *where*
 * in the frame that red was.
 *
 * This is the other approach: no quantiser at all. The sleeve is averaged into a
 * [MESH_GRID] square of means; the row against the seam is kept in place, and
 * everything below it is flipped and then rotated sideways — see
 * [rotatedBelowSeam]. What the backdrop holds is the cover's own colours,
 * roughly in the cover's own proportions (nine-tenths black stays nine-tenths
 * black) and with each cell's neighbours exactly what they were in the source,
 * but not lined up in the cover's own *position*: a flip on its own reads as a
 * reflection on any cover with real structure to it — a face, a horizon, a
 * logo — however coarse the grid, because the layout still lines up column for
 * column with what's on screen above it. The rotation is what actually breaks
 * that column-for-column match; the coarseness just keeps any one cell from
 * being recognisable on its own.
 *
 * Held as a tiny bitmap rather than a list of colours because that is exactly
 * what the hardware wants: one [DrawScope.drawImage] with bilinear filtering
 * interpolates the whole mesh in the sampler. The alternative — a blob per cell,
 * as the old backdrop draws — would be thirty-six full-screen radial gradients.
 */
@Immutable
class ArtworkMesh internal constructor(internal val image: ImageBitmap)

/**
 * One pre-blurred bitmap for the full-cover player backdrop.
 *
 * This deliberately does not use Compose's full-screen `Modifier.blur`: that is
 * a live RenderEffect and the first frame which makes it visible can pay for a
 * screen-sized blur while the player is already animating. Instead a 128px copy
 * is decoded from Coil's existing artwork request, blurred once on a worker
 * thread, and cached by URL. Drawing it thereafter is one bilinear image sample.
 * The small decode and CPU pass are staggered by the caller after a song change,
 * so they never land on the track hand-off itself.
 *
 * The last cover's blur is held until the new one is ready, so a skip never
 * drops the backdrop to its fallback grey in between.
 */
@Composable
fun rememberFullArtworkBlurImage(
    imageUrl: String?,
    artPx: Int = CARD_ART_PX,
    prepare: Boolean = true,
    /** A frame from the playing Canvas; when present, blur it instead of the still cover. */
    liveFrame: ImageBitmap? = null,
    /** Frozen transition frames may legitimately be dark; live refreshes reject black frames. */
    rejectBlackFrame: Boolean = true,
): ImageBitmap? {
    val context = LocalPlatformContext.current
    var image by remember { mutableStateOf(imageUrl?.let(::cachedFullBlur)) }

    LaunchedEffect(liveFrame) {
        val frame = liveFrame ?: return@LaunchedEffect
        val blurred = withContext(Dispatchers.Default) {
            val small = frame.downscaledTo(FULL_BLUR_SOURCE_PX)
            if (rejectBlackFrame && isLikelyBlackFrame(small)) null
            else small.boxBlurred(FULL_BLUR_PASSES)
        } ?: return@LaunchedEffect
        image = blurred
    }

    LaunchedEffect(imageUrl, artPx, prepare) {
        imageUrl?.let(::cachedFullBlur)?.let {
            image = it
            return@LaunchedEffect
        }
        if (!prepare || imageUrl == null) return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            // Same URL as the player's 1200px sleeve, so this is a small decode
            // from Coil's shared fetch/disk result rather than another download.
            .data(imageUrl.artworkAt(artPx))
            .size(FULL_BLUR_SOURCE_PX)
            .forPixelAccess()
            .build()
        val result = SingletonImageLoader.get(context).execute(request)
        val bitmap = (result as? SuccessResult)?.image?.toImageBitmap() ?: return@LaunchedEffect
        val blurred = withContext(Dispatchers.Default) { bitmap.boxBlurred(FULL_BLUR_PASSES) }
        val ready = blurred
        cacheFullBlur(imageUrl, ready)
        image = ready
    }
    return image
}

/**
 * Warm the incoming cover's player decode, mesh, blurred backdrop and palette.
 * Called when AutoMix arms the incoming track so the hand-off frame does not
 * have to decode or derive any of those assets for the first time.
 */
suspend fun prefetchAutoMixArtwork(context: PlatformContext, imageUrl: String) {
    val loader = SingletonImageLoader.get(context)
    val needsMesh = cachedMesh(imageUrl) == null
    val needsBlur = cachedFullBlur(imageUrl) == null
    val needsPalette = !hasCachedArtworkPalette(imageUrl)
    if (needsMesh || needsBlur || needsPalette) {
        // One thumbnail decode feeds all three CPU-derived assets. Previously
        // mesh, blur and palette each issued their own Coil request/decode for
        // the same incoming cover just before an AutoMix hand-off.
        val request = ImageRequest.Builder(context)
            .data(imageUrl.artworkAt(PLAYER_ART_PX))
            .size(FULL_BLUR_SOURCE_PX)
            .forPixelAccess()
            .build()
        val bitmap = (loader.execute(request) as? SuccessResult)?.image?.toImageBitmap()
        if (bitmap != null) {
            if (needsMesh) {
                withContext(Dispatchers.Default) { meshOf(bitmap, imageUrl.hashCode()) }
                    ?.let { cacheMesh(imageUrl, it) }
            }
            if (needsBlur) {
                cacheFullBlur(imageUrl, withContext(Dispatchers.Default) {
                    bitmap.boxBlurred(FULL_BLUR_PASSES)
                })
            }
            if (needsPalette) prefetchArtworkPalette(context, imageUrl, bitmap)
        }
    }
    // Match the player's Coil request so its sleeve can reuse the decoded image.
    loader.execute(
        ImageRequest.Builder(context)
            .data(imageUrl.artworkAt(PLAYER_ART_PX))
            .size(PLAYER_ART_PX)
            .crossfade(false)
            .build(),
    )
}

/**
 * The phone and tablet player's backdrop — main player, lyrics and queue alike,
 * unless the legacy mesh is switched on: one copy of the cover cropped across
 * the complete bounds and blurred in place, with the artwork above feathering
 * its own bottom edge into it.
 *
 * The blur is baked into [image] (see [rememberFullArtworkBlurImage]), so this
 * is a plain image draw: nothing here re-blurs while the player moves or a
 * clip plays over it. A new cover crossfades in over the last one.
 *
 * It looks the same in all three states and reads nothing that moves, so moving
 * between them never redraws it: only what sits on top of it changes.
 */
@Composable
fun FullArtworkBlurBackdrop(
    image: ImageBitmap?,
    modifier: Modifier = Modifier,
    /**
     * Blur cover yang sedang dipudarkan. Selama ada, ia tetap tergambar di
     * bawah [image] dan [image] masuk mengikuti [progress], jadi blur bawah
     * berganti dengan jam yang sama dengan cover di atasnya.
     */
    outgoing: ImageBitmap? = null,
    /** 0 = hanya [outgoing], 1 = hanya [image]. Dibaca di fase gambar. */
    progress: () -> Float = { 1f },
    /**
     * Where the sharp full-bleed banner ends, in this backdrop's pixels; 0 for none.
     * With a seam, the blur is cropped exactly as the banner crops the sleeve and its
     * bottom rows carry on below the seam, so the banner dissolves into its own
     * out-of-focus continuation instead of a differently cropped picture. Read in the
     * draw phase.
     */
    seam: () -> Float = { 0f },
) {
    Box(modifier = modifier.fillMaxSize().background(FallbackBackdrop)) {
        if (outgoing != null) {
            val outgoingPainter = remember(outgoing, seam) { SeamAlignedBlurPainter(outgoing, seam) }
            Image(
                painter = outgoingPainter,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (outgoing != null) progress().coerceIn(0f, 1f) else 1f
                },
        ) {
            // Blur baru yang baru selesai di tengah dissolve ikut dilebur di sini,
            // bukan ditukar mendadak di atas lapisan yang sedang naik.
            Crossfade(
                targetState = image,
                animationSpec = tween(320, easing = FastOutSlowInEasing),
                label = "preparedBackdropImage",
            ) { bitmap ->
                if (bitmap != null) {
                    val painter = remember(bitmap, seam) { SeamAlignedBlurPainter(bitmap, seam) }
                    Image(
                        painter = painter,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Keep the artwork's original colour. A full-panel black gradient here
        // made the lyrics/queue surface look like a separate dark rectangle
        // pasted over the blurred cover, especially on portrait phones.
    }
}

/**
 * The mesh for the artwork at [imageUrl], or null until one has been read.
 *
 * [canvasFrame] — a frame grabbed off a playing motion cover — takes over when
 * one arrives, for the reason [rememberArtworkColors] describes: a clip is
 * frequently graded nothing like the still sleeve it replaces. A caller that
 * keeps sending fresh ones gets a backdrop that follows the clip; see
 * [CanvasArtworkPlayer]'s `frameCapturePx` for what one of them costs.
 */
@Composable
fun rememberArtworkMesh(
    imageUrl: String?,
    canvasFrame: ImageBitmap? = null,
    /**
     * The artwork size to read, which should be the one the caller already has
     * on screen. Nothing here survives being averaged into thirty-six cells, so
     * resolution buys nothing and a shared disk-cache entry buys everything —
     * ask for a size no one is showing and the backdrop sits flat until a
     * second copy of the same cover comes over the wire.
     */
    artPx: Int = CARD_ART_PX,
): ArtworkMesh? {
    val context = LocalPlatformContext.current
    // The last mesh that was on screen, whatever it was read from. A cover
    // the cache has never seen decodes *over* this instead of blanking the
    // backdrop to nothing for the beat the decode takes — which is the
    // flicker a version switch showed every time its cut arrived carrying
    // its own thumbnail. Wrong colour for one decode is the trade; absent
    // colour was the flicker.
    val heldMesh = remember { mutableStateOf<ArtworkMesh?>(null) }
    // Seeded from the cache so a cover that has been seen before is on colour
    // in its first frame, with nothing to fade in from — and from
    // [heldMesh] otherwise, carried over for the reason above.
    var mesh by remember(imageUrl) {
        mutableStateOf(imageUrl?.let(::cachedMesh) ?: heldMesh.value)
    }
    // What the mesh on screen was actually read from: null while it is a
    // carry-over from the previous cover. Without this the guard below would
    // read the carried mesh as this cover's own answer and never decode the
    // new one.
    var meshUrl by remember(imageUrl) {
        mutableStateOf(if (imageUrl != null && cachedMesh(imageUrl) != null) imageUrl else null)
    }
    LaunchedEffect(mesh) { heldMesh.value = mesh }

    LaunchedEffect(imageUrl, artPx) {
        if (imageUrl == null || meshUrl == imageUrl) return@LaunchedEffect
        // AutoMix may have finished warming the mesh after this composable's
        // first composition. Re-check before decoding so that race does not
        // throw away the prefetch and repeat the same pixel work on the UI path.
        cachedMesh(imageUrl)?.let {
            mesh = it
            meshUrl = imageUrl
            return@LaunchedEffect
        }
        val request = ImageRequest.Builder(context)
            .data(imageUrl.artworkAt(artPx))
            .size(MESH_PX)
            .forPixelAccess() // the sleeve has to be read back pixel by pixel
            .build()
        // Tried more than once, because this effect is keyed on the artwork and
        // nothing else: a read that fails is not retried by Coil and cannot be
        // re-triggered from here, so one dropped connection used to leave the
        // backdrop flat — no colour behind the player at all — until the track
        // changed. The cover on top of it has the same guard for the same
        // reason; see [NowPlayingScreen]'s artAttempt.
        repeat(MESH_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(MESH_RETRY_DELAY_MS)
            val result = SingletonImageLoader.get(context).execute(request)
            val bitmap = (result as? SuccessResult)?.image?.toImageBitmap()
            if (bitmap != null) {
                val found = withContext(Dispatchers.Default) { meshOf(bitmap, imageUrl.hashCode()) }
                if (found != null) {
                    cacheMesh(imageUrl, found)
                    mesh = found
                }
                // A cover that decoded but had no mesh in it — see [meshOf] —
                // is an answer, not a failure. Asking again gets the same one.
                meshUrl = imageUrl
                return@LaunchedEffect
            }
        }
    }

    LaunchedEffect(canvasFrame) {
        val frame = canvasFrame ?: return@LaunchedEffect
        // Reject frames that are too dark or uniform — they are almost always
        // the first read after a surface recreation, before ExoPlayer has
        // decoded real content.  A frame whose mean luminance is below this
        // threshold is discarded; the last valid mesh is kept instead.
        if (isLikelyBlackFrame(frame)) return@LaunchedEffect
        mesh = withContext(Dispatchers.Default) { meshOf(frame, imageUrl?.hashCode() ?: 0) } ?: mesh
        meshUrl = imageUrl
    }
    return mesh
}

/**
 * The player's backdrop: [mesh] hung from where the artwork stops, and stretched
 * over everything below it.
 *
 * The mesh is anchored rather than centred. Its first row is the sleeve's own
 * bottom edge and it is drawn starting at [seam], so the colour immediately
 * under the artwork is the colour the artwork ended on and there is no join to
 * hide. Above [seam] that first row is simply held — that stretch is behind the
 * artwork, and holding it means the backdrop is continuous everywhere rather
 * than only below the sleeve.
 *
 * ### What this costs
 *
 * A full-screen [blur] is a `RenderEffect` over every pixel on screen, and it
 * is re-applied on every frame the backdrop is redrawn — so the bill is set by
 * how much of the time something is moving.
 *
 * A still sleeve is the cheap case and the usual one: the backdrop is drawn
 * once when the track changes and is then only composited, and the crossfade
 * costs its [MESH_FADE_MS] once per skip. A playing clip is the same case
 * repeated — one fade every few seconds, with the screen still in between; see
 * `MESH_REFRESH_MS` in `NowPlayingScreen` for the cadence.
 *
 * Each of those frames is made as cheap as it can be rather than merely rare.
 * The mesh is smoothed on the CPU before it is ever uploaded (see [MESH_TEX]),
 * so the blur is polish rather than the thing making the gradient smooth and
 * can stay narrow; and a fade frame redraws two stretched 32-texel quads and
 * nothing else — no decode, no readback, no sampling, all of which happen once
 * per read and off the main thread.
 *
 * The old backdrop paid a 60Hz blur permanently, for blobs orbiting behind a
 * screen nobody was looking at; see [MeshGradientBackground]'s note. This pays
 * it in bursts, and only while a clip is actually on screen and playing.
 */
@Composable
fun ArtworkMeshBackdrop(
    mesh: ArtworkMesh?,
    modifier: Modifier = Modifier,
    /**
     * How far down the surface the artwork's bottom edge sits. Zero for a
     * surface with no artwork over it, which puts the whole mesh on screen.
     */
    seam: Dp = 0.dp,
    /** What the surface is before any artwork has been read. */
    fallback: Color = FallbackBackdrop,
    /**
     * How far the mesh is smeared.
     *
     * Narrow on purpose, and not what makes the backdrop smooth: the grid is
     * already interpolated to [MESH_TEX] on the CPU with a curve that flattens
     * at every control point, so there are no creases left for this to remove.
     * It is here to take the last of the edge off, and a wider one would only
     * cost milliseconds — which matters, because a clip on screen asks for it
     * several times a second.
     */
    blurRadius: Dp = 32.dp,
    /** A moving Canvas already supplies detail; keep the mesh crisp beneath it. */
    blurEnabled: Boolean = true,
) {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val reduceDynamicBlur by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    // RenderEffect only; below API 31 `blur` is a no-op. It is not missed here —
    // the CPU-side interpolation is what carries the smoothness.
    val canBlur = blurEnabled && !reduceDynamicBlur && renderEffectBlurSupported

    // The mesh on screen, and the one fading in over it. Two states rather than
    // one animated value because what crossfades here is a pair of bitmaps, not
    // a pair of colours: the outgoing one has to stay drawable until the fade
    // has finished with it.
    var shown by remember { mutableStateOf(mesh) }
    var incoming by remember { mutableStateOf<ArtworkMesh?>(null) }
    val fade = remember { Animatable(0f) }

    LaunchedEffect(mesh) {
        val next = mesh ?: return@LaunchedEffect
        // A change arriving mid-fade. Whatever was fading in has been on screen
        // for a while and is what the new one should fade *from*; leaving it in
        // [incoming] would restart the fade from the mesh before it, and a clip
        // sending frames faster than the fade runs would never settle at all.
        incoming?.let { shown = it }
        incoming = null
        val current = shown
        if (next === current) return@LaunchedEffect

        // Nothing to fade *from* on the first read, and nothing to fade at all
        // when the user has asked for less motion.
        if (current == null || reduceAnimation) {
            shown = next
            return@LaunchedEffect
        }
        incoming = next
        fade.snapTo(0f)
        fade.animateTo(1f, tween(MESH_FADE_MS, easing = FastOutSlowInEasing))
        shown = next
        incoming = null
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            // Outside the blur, so it is a flat opaque floor rather than
            // something the blur can thin out. The player is a sheet with the
            // app's own pages behind it and every pixel here has to be opaque:
            // an earlier pass blurred with `BlurredEdgeTreatment.Unbounded`,
            // whose decal tiling fades alpha inwards from each edge over the
            // whole blur radius, and the library showed through down both sides
            // and along the bottom. The default treatment clamps instead, which
            // cannot lose alpha — this is only here so nothing downstream can
            // reintroduce the bug.
            .background(fallback)
            .then(if (canBlur) Modifier.blur(blurRadius) else Modifier),
    ) {
        val seamY = seam.toPx().coerceIn(0f, size.height)
        shown?.let { drawMesh(it, seamY, alpha = 1f) }
        // Read here rather than in composition: an Animatable read inside a
        // draw lambda invalidates the drawing and leaves composition out of it.
        incoming?.let { drawMesh(it, seamY, alpha = fade.value) }

        // Enough of a scrim to keep white text off a bright sleeve, and no
        // more. The old backdrop needed a heavier one because it lightened
        // every colour it drew to a fixed band; these are the sleeve's own,
        // and a sleeve that ends dark should leave a dark screen.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.06f),
                    Color.Black.copy(alpha = 0.30f),
                ),
            ),
        )
    }
}

/**
 * Paints [mesh] over the whole surface: the grid from [seamY] down, and its
 * first row held from there up. Two draws of one small texture, both stretched
 * by the sampler.
 */
private fun DrawScope.drawMesh(mesh: ArtworkMesh, seamY: Float, alpha: Float) {
    if (alpha <= 0.001f) return
    val image = mesh.image
    val width = size.width.roundToInt()

    // Above the seam: the sleeve's bottom edge, held. Skipped when the seam is
    // at the very top, where there is no such stretch to fill.
    if (seamY > 0.5f) {
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, 1),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(width, seamY.roundToInt()),
            alpha = alpha,
            filterQuality = FilterQuality.Low,
        )
    }

    // From the seam down: the mesh itself, stretched over whatever is left.
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(0, seamY.roundToInt()),
        dstSize = IntSize(width, (size.height - seamY).roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Low,
    )
}

/**
 * The blurred cover laid out the way the full-bleed banner lays out the sharp one.
 *
 * Above [seam] it is a centre crop to the banner's own width and height, so each
 * blurred pixel sits right behind the sharp pixel it was made from. Below, the
 * cover's last rows are stretched down to the foot, which carries the colours the
 * banner ended on instead of jumping to another part of the picture. With no seam
 * (0) it is the plain centre crop over the whole bounds, as before.
 */
private class SeamAlignedBlurPainter(
    private val image: ImageBitmap,
    private val seam: () -> Float,
) : androidx.compose.ui.graphics.painter.Painter() {
    override val intrinsicSize: androidx.compose.ui.geometry.Size =
        androidx.compose.ui.geometry.Size.Unspecified

    override fun DrawScope.onDraw() {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || image.width <= 0 || image.height <= 0) return
        val seamY = seam().coerceIn(0f, h)
        val coverH = if (seamY > 1f) seamY else h
        val scale = maxOf(w / image.width, coverH / image.height)
        val srcW = (w / scale).roundToInt().coerceIn(1, image.width)
        val srcH = (coverH / scale).roundToInt().coerceIn(1, image.height)
        val srcX = (image.width - srcW) / 2
        val srcY = (image.height - srcH) / 2
        drawImage(
            image = image,
            srcOffset = IntOffset(srcX, srcY),
            srcSize = IntSize(srcW, srcH),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(w.roundToInt(), coverH.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.Low,
        )
        if (seamY > 1f && seamY < h - 1f) {
            // Only the last row or two: the colour below the seam has to be the colour
            // the cover ended on, or the join shows as a line across the screen.
            val band = (srcH * 0.012f).roundToInt().coerceIn(1, srcH)
            drawImage(
                image = image,
                srcOffset = IntOffset(srcX, srcY + srcH - band),
                srcSize = IntSize(srcW, band),
                dstOffset = IntOffset(0, seamY.roundToInt()),
                dstSize = IntSize(w.roundToInt(), (h - seamY).roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.Low,
            )
        }
    }
}

/** Drawn only until an artwork has been read — never a colour anyone chose. */
private val FallbackBackdrop = Color(0xFF121212)

/** A screen cannot recover detail discarded here; small is the performance feature. */
private const val FULL_BLUR_SOURCE_PX = 128
private const val FULL_BLUR_PASSES = 3

/** A handful of recent covers; each entry is only 64 KiB at 128x128 ARGB. */
private val fullBlurCache = object : LinkedHashMap<String, ImageBitmap>(0, 0.75f, true) {
    override fun removeEldestEntry(eldest: Map.Entry<String, ImageBitmap>) = size > 8
}

// AutoMix prefetch writes these caches from Dispatchers.IO/Default while the
// composable readers access them on the UI thread. LinkedHashMap's access-order
// get mutates its linked list, so even a read must share the same monitor.
private fun cachedFullBlur(key: String): ImageBitmap? = synchronized(fullBlurCache) { fullBlurCache[key] }
private fun cacheFullBlur(key: String, image: ImageBitmap) {
    synchronized(fullBlurCache) { fullBlurCache[key] = image }
}

/** Downsample a captured video frame before blur; detail is intentionally discarded. */
private fun ImageBitmap.downscaledTo(maxSide: Int): ImageBitmap {
    val longest = maxOf(width, height)
    if (longest <= maxSide || width < 1 || height < 1) return this
    val outWidth = (width.toLong() * maxSide / longest).toInt().coerceAtLeast(1)
    val outHeight = (height.toLong() * maxSide / longest).toInt().coerceAtLeast(1)
    val src = argbPixels()
    val out = IntArray(outWidth * outHeight)
    for (y in 0 until outHeight) {
        val y0 = y * height / outHeight
        val y1 = ((y + 1) * height / outHeight).coerceIn(y0 + 1, height)
        for (x in 0 until outWidth) {
            val x0 = x * width / outWidth
            val x1 = ((x + 1) * width / outWidth).coerceIn(x0 + 1, width)
            var red = 0
            var green = 0
            var blue = 0
            var count = 0
            for (sy in y0 until y1) {
                val row = sy * width
                for (sx in x0 until x1) {
                    val color = src[row + sx]
                    red += color shr 16 and 0xFF
                    green += color shr 8 and 0xFF
                    blue += color and 0xFF
                    count++
                }
            }
            out[y * outWidth + x] = argb(red / count, green / count, blue / count)
        }
    }
    return imageBitmapOf(out, outWidth, outHeight)
}
/** Three small box passes approximate a broad Gaussian blur at thumbnail scale. */
private fun ImageBitmap.boxBlurred(passes: Int): ImageBitmap {
    val width = width
    val height = height
    if (width < 2 || height < 2) return this
    var source = argbPixels()
    var target = IntArray(source.size)
    val radius = (minOf(width, height) / 12).coerceAtLeast(2)

    repeat(passes) {
        boxBlurPass(source, target, width, height, radius, horizontal = true)
        boxBlurPass(target, source, width, height, radius, horizontal = false)
    }
    return imageBitmapOf(source, width, height)
}

private fun boxBlurPass(
    source: IntArray,
    target: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    horizontal: Boolean,
) {
    val major = if (horizontal) width else height
    val minor = if (horizontal) height else width
    val window = radius * 2 + 1
    repeat(minor) { fixed ->
        var red = 0
        var green = 0
        var blue = 0
        fun pixel(at: Int): Int {
            val position = at.coerceIn(0, major - 1)
            return if (horizontal) source[fixed * width + position]
            else source[position * width + fixed]
        }
        for (offset in -radius..radius) {
            val color = pixel(offset)
            red += color shr 16 and 0xFF
            green += color shr 8 and 0xFF
            blue += color and 0xFF
        }
        repeat(major) { moving ->
            val index = if (horizontal) fixed * width + moving else moving * width + fixed
            target[index] = argb(red / window, green / window, blue / window)
            val leaving = pixel(moving - radius)
            val entering = pixel(moving + radius + 1)
            red += (entering shr 16 and 0xFF) - (leaving shr 16 and 0xFF)
            green += (entering shr 8 and 0xFF) - (leaving shr 8 and 0xFF)
            blue += (entering and 0xFF) - (leaving and 0xFF)
        }
    }
}

/**
 * Meshes already read, keyed by artwork URL — the artwork at a URL cannot
 * change, so reading it twice buys a decode and a downsample for the same
 * answer. Touched from composition and from the resumption of
 * [rememberArtworkMesh]'s effect, both on the main thread, so it needs no lock.
 *
 * Clip frames never land here: the next one for the same URL is a different
 * picture, and there would be a new entry several times a second.
 */
private val meshCache = object : LinkedHashMap<String, ArtworkMesh>(0, 0.75f, true) {
    override fun removeEldestEntry(eldest: Map.Entry<String, ArtworkMesh>) = size > MESH_CACHE_ENTRIES
}

private fun cachedMesh(key: String): ArtworkMesh? = synchronized(meshCache) { meshCache[key] }
private fun cacheMesh(key: String, mesh: ArtworkMesh) {
    synchronized(meshCache) { meshCache[key] = mesh }
}

/** A session's worth of covers, at four kilobytes of texture each. */
private const val MESH_CACHE_ENTRIES = 64

/**
 * What a still sleeve is decoded at before it is averaged down. A whole
 * multiple of [MESH_GRID], so every cell is an equal number of source pixels
 * and no column comes out weighted differently from its neighbour.
 */
private const val MESH_PX = 120

/**
 * How many goes the backdrop's read gets before it is given up on, and how long
 * it waits between them.
 *
 * Matched to the cover's own retry in [NowPlayingScreen] rather than chosen
 * separately: the two read the same URL out of the same cache, so a run of
 * attempts that gave up at a different point from the cover's would be a way for
 * the backdrop and the artwork on top of it to disagree about whether this track
 * has a picture.
 */
private const val MESH_ATTEMPTS = 4

/** @see MESH_ATTEMPTS */
private const val MESH_RETRY_DELAY_MS = 1_500L

/**
 * How many cells across the mesh is.
 *
 * Coarse deliberately — see [ArtworkMesh]. Enough that a cover's layout
 * survives (where the bright part was, how much of the frame it took) and few
 * enough that nothing recognisable does.
 */
private const val MESH_GRID = 6

/**
 * How far the grid is interpolated on the CPU before the GPU stretches it.
 *
 * Bilinear filtering straight off a 6x6 texture is smooth but not *soft*: it is
 * piecewise-linear, and the eye finds the crease at every cell boundary when
 * they are a hundred and eighty pixels apart. Resampling to this first, with a
 * curve that flattens at each control point, leaves creases too small to see
 * before they are magnified — and it is what lets the GPU blur be narrow, which
 * is what makes following a clip affordable. It costs about a thousand lerps,
 * off the main thread, and the control points come through untouched, so the
 * artwork's proportions are exactly what they were.
 */
private const val MESH_TEX = 32

/**
 * How long the backdrop takes to change colour, whether that is a track skip or
 * the next frame of a clip playing over the sleeve.
 *
 * Long enough to read as the screen changing colour rather than cutting, and
 * comfortably inside the interval a clip's frames arrive on — see
 * `MESH_REFRESH_MS` in `NowPlayingScreen`. It has to finish before the next one
 * lands, or every fade is cut off partway and the backdrop never settles where
 * a frame actually put it.
 */
private const val MESH_FADE_MS = 900

/**
 * The most rows and columns of [source] that are actually looked at.
 *
 * A still sleeve is decoded at [MESH_PX] and falls well under this, but a clip
 * frame is whatever size the caller grabbed it at, and every pixel of it would
 * be read to produce thirty-six averages. Sampling on a stride instead bounds
 * the work at a fixed cost per frame however large the frame is, which is what
 * makes it safe to do this several times a second.
 */
private const val MESH_SAMPLE = 128

internal data class MeshSampleBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Detects uniform near-black borders in a small sampled frame. Real picture
 * content must remain inside the candidate crop; an all-black frame or a dark
 * scene without a visible interior is deliberately left untouched.
 */
internal fun detectMeshSampleBounds(
    samples: IntArray,
    width: Int,
    height: Int,
): MeshSampleBounds {
    val full = MeshSampleBounds(0, 0, width, height)
    if (width < 4 || height < 4 || samples.size < width * height) return full

    fun rowIsLetterbox(y: Int): Boolean = isUniformDarkSampleLine(width) { x -> samples[y * width + x] }
    fun columnIsLetterbox(x: Int): Boolean = isUniformDarkSampleLine(height) { y -> samples[y * width + x] }

    val maxVerticalTrim = (height * 0.25f).toInt()
    val maxHorizontalTrim = (width * 0.25f).toInt()
    var top = 0
    var bottom = height
    var left = 0
    var right = width
    while (top < maxVerticalTrim && rowIsLetterbox(top)) top++
    while (bottom > height - maxVerticalTrim && rowIsLetterbox(bottom - 1)) bottom--
    while (left < maxHorizontalTrim && columnIsLetterbox(left)) left++
    while (right > width - maxHorizontalTrim && columnIsLetterbox(right - 1)) right--

    val minVerticalRun = maxOf(2, (height * 0.025f).toInt())
    val minHorizontalRun = maxOf(2, (width * 0.025f).toInt())
    if (top < minVerticalRun) top = 0
    if (height - bottom < minVerticalRun) bottom = height
    if (left < minHorizontalRun) left = 0
    if (width - right < minHorizontalRun) right = width

    val candidate = MeshSampleBounds(left, top, right, bottom)
    if (candidate.width < width * 0.60f || candidate.height < height * 0.60f) return full
    if (!hasVisibleMeshContent(samples, width, candidate)) return full
    return candidate
}

private inline fun isUniformDarkSampleLine(length: Int, pixelAt: (Int) -> Int): Boolean {
    var luminanceSum = 0.0
    var luminanceSquareSum = 0.0
    var maximum = 0.0
    repeat(length) { index ->
        val pixel = pixelAt(index)
        val luminance = ((pixel shr 16 and 0xFF) * 0.2126) +
            ((pixel shr 8 and 0xFF) * 0.7152) +
            ((pixel and 0xFF) * 0.0722)
        luminanceSum += luminance
        luminanceSquareSum += luminance * luminance
        maximum = maxOf(maximum, luminance)
    }
    val mean = luminanceSum / length
    val variance = (luminanceSquareSum / length - mean * mean).coerceAtLeast(0.0)
    return mean <= 22.0 && maximum <= 48.0 && variance <= 32.0
}

private fun hasVisibleMeshContent(samples: IntArray, sampleWidth: Int, bounds: MeshSampleBounds): Boolean {
    var luminanceSum = 0.0
    var luminanceSquareSum = 0.0
    var maximum = 0.0
    var count = 0
    for (y in bounds.top until bounds.bottom) {
        for (x in bounds.left until bounds.right) {
            val pixel = samples[y * sampleWidth + x]
            val luminance = ((pixel shr 16 and 0xFF) * 0.2126) +
                ((pixel shr 8 and 0xFF) * 0.7152) +
                ((pixel and 0xFF) * 0.0722)
            luminanceSum += luminance
            luminanceSquareSum += luminance * luminance
            maximum = maxOf(maximum, luminance)
            count++
        }
    }
    if (count == 0) return false
    val mean = luminanceSum / count
    val variance = (luminanceSquareSum / count - mean * mean).coerceAtLeast(0.0)
    return mean > 22.0 || variance > 32.0 || maximum > 48.0
}

/**
 * Averages [source] into the mesh texture, flipped top to bottom and then
 * rotated sideways — see [rotatedBelowSeam] for why the flip alone isn't the
 * finish line.
 *
 * Row 0 of the grid is the sleeve's own bottom edge and later rows run back up
 * into it, which is the order [ArtworkMeshBackdrop] draws down the screen.
 *
 * A mean per cell, not a quantised swatch: what should sit under the artwork is
 * what a blur of the artwork would leave there, and a blur has no opinion about
 * which colour in the frame was the interesting one.
 */
private fun meshOf(source: ImageBitmap, seed: Int): ArtworkMesh? {
    val width = source.width
    val height = source.height
    if (width < 1 || height < 1) return null

    // Read one bounded sample rather than repeatedly walking a full-resolution
    // video frame. The same sample detects letterbox bars and feeds the grid.
    val sampleWidth = MESH_SAMPLE.coerceAtMost(width)
    val sampleHeight = MESH_SAMPLE.coerceAtMost(height)
    val line = IntArray(width)
    val samples = IntArray(sampleWidth * sampleHeight)
    for (sampleY in 0 until sampleHeight) {
        val y = sampleY * height / sampleHeight
        source.readPixels(line, startX = 0, startY = y, width = width, height = 1)
        for (sampleX in 0 until sampleWidth) {
            val x = sampleX * width / sampleWidth
            samples[sampleY * sampleWidth + sampleX] = line[x]
        }
    }
    val bounds = detectMeshSampleBounds(samples, sampleWidth, sampleHeight)

    // A cell nothing lands in would come out black, so the grid never asks for
    // more cells than the visible content has samples.
    val cols = MESH_GRID.coerceAtMost(bounds.width)
    val rows = MESH_GRID.coerceAtMost(bounds.height)
    val contentWidth = bounds.width
    val contentHeight = bounds.height

    val cells = rows * cols
    val red = LongArray(cells)
    val green = LongArray(cells)
    val blue = LongArray(cells)
    val count = IntArray(cells)

    for (sampleY in bounds.top until bounds.bottom) {
        // Flipped as it is read — see the note above.
        val rowBase = ((bounds.bottom - 1 - sampleY) * rows / contentHeight) * cols
        for (sampleX in bounds.left until bounds.right) {
            val cell = rowBase + (sampleX - bounds.left) * cols / contentWidth
            val pixel = samples[sampleY * sampleWidth + sampleX]
            red[cell] += (pixel shr 16) and 0xFF
            green[cell] += (pixel shr 8) and 0xFF
            blue[cell] += pixel and 0xFF
            count[cell]++
        }
    }

    val grid = IntArray(cells) { cell ->
        val n = count[cell].coerceAtLeast(1)
        argb((red[cell] / n).toInt(), (green[cell] / n).toInt(), (blue[cell] / n).toInt()).lifted()
    }
    val texels = grid.rotatedBelowSeam(cols, rows, seed).resampled(cols, rows, MESH_TEX)
    return ArtworkMesh(imageBitmapOf(texels, MESH_TEX, MESH_TEX))
}

/**
 * Every row but row 0 — the seam row [meshOf] keeps literal, for the
 * no-visible-join reason [ArtworkMeshBackdrop] documents — rotated sideways
 * by the same random amount, and mirrored left-to-right half the time.
 *
 * The flip alone reads as a mirror on a cover with any real layout to it: a
 * face, a logo, a horizon line reappears upside down in the same columns it
 * left off in, and that symmetry is what makes the backdrop look like a
 * reflection rather than a colour field. An earlier version broke that by
 * shuffling every cell below the seam independently, which also broke the
 * *mesh*: a photo's neighbouring regions are usually close in colour, and a
 * random per-cell permutation puts wildly different cells next to each other
 * far more often than the photo itself ever did, so the smooth blend between
 * them read as a patchwork of small blended islands — a mosaic — rather than
 * the two or three broad blobs a real mesh gradient has.
 *
 * A cyclic shift doesn't have that problem: every cell keeps the exact
 * neighbours it started with, just carried around the row, so whatever
 * gradient existed between them survives untouched. What moves is *where on
 * screen* that gradient sits — which is exactly enough to stop the column
 * directly under the artwork's face or logo from being the same column that
 * face or logo was in above it, without inventing a single new boundary
 * between colours that weren't adjacent in the source.
 *
 * Seeded rather than re-rolled on every call: the same artwork should land in
 * the same arrangement each time it's read, or a canvas clip refreshing this
 * once a second (see `MESH_REFRESH_MS`) would show its layout visibly turning
 * underneath its own colours instead of just changing hue.
 */
private fun IntArray.rotatedBelowSeam(cols: Int, rows: Int, seed: Int): IntArray {
    if (rows <= 1) return this
    val random = Random(seed)
    val mirror = random.nextBoolean()
    val shift = random.nextInt(cols)
    val out = copyOf()
    for (row in 1 until rows) {
        val base = row * cols
        for (x in 0 until cols) {
            val src = if (mirror) cols - 1 - x else x
            out[base + x] = this[base + (src + shift) % cols]
        }
    }
    return out
}

/**
 * Smoothly resamples a [cols] x [rows] grid of control points up to a
 * [size] x [size] texture — see [MESH_TEX] for why this happens at all.
 */
private fun IntArray.resampled(cols: Int, rows: Int, size: Int): IntArray {
    val out = IntArray(size * size)
    for (ty in 0 until size) {
        val fy = (ty + 0.5f) / size * rows - 0.5f
        val y0 = floor(fy).toInt().coerceIn(0, rows - 1)
        val y1 = (y0 + 1).coerceAtMost(rows - 1)
        val wy = smoothstep(fy - y0)
        for (tx in 0 until size) {
            val fx = (tx + 0.5f) / size * cols - 0.5f
            val x0 = floor(fx).toInt().coerceIn(0, cols - 1)
            val x1 = (x0 + 1).coerceAtMost(cols - 1)
            val wx = smoothstep(fx - x0)
            val top = lerpArgb(this[y0 * cols + x0], this[y0 * cols + x1], wx)
            val bottom = lerpArgb(this[y1 * cols + x0], this[y1 * cols + x1], wx)
            out[ty * size + tx] = lerpArgb(top, bottom, wy)
        }
    }
    return out
}

/** Flat at both ends, so no cell boundary shows up as a crease once magnified. */
private fun smoothstep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

private fun lerpArgb(from: Int, to: Int, t: Float): Int {
    if (t <= 0f) return from
    if (t >= 1f) return to
    fun channel(shift: Int): Int {
        val a = (from shr shift) and 0xFF
        val b = (to shr shift) and 0xFF
        return (a + ((b - a) * t)).roundToInt().coerceIn(0, 255)
    }
    return argb(channel(16), channel(8), channel(0))
}

private fun argb(red: Int, green: Int, blue: Int): Int =
    (0xFF shl 24) or (red shl 16) or (green shl 8) or blue

/**
 * The one liberty taken with the artwork's colours.
 *
 * Saturation is nudged because averaging a block of pixels greys it — the mean
 * of a red stripe and the black around it is a dull maroon, and this puts back
 * roughly what the averaging took, not more. Lightness is only floored, off
 * pure black, which is not so much a colour choice as somewhere for the blur to
 * find an edge. Neither touches the *proportions*, which is the whole point of
 * this backdrop: a sleeve that is mostly black stays mostly black.
 */
private fun Int.lifted(): Int {
    val hsl = FloatArray(3).also { ColorUtils.colorToHSL(this, it) }
    hsl[1] = (hsl[1] * MESH_VIBRANCE).coerceAtMost(1f)
    hsl[2] = hsl[2].coerceAtLeast(MESH_FLOOR)
    return ColorUtils.HSLToColor(hsl)
}

private const val MESH_VIBRANCE = 1.12f
private const val MESH_FLOOR = 0.045f
