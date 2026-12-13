package com.music.audify.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Grey stand-ins for content still on the wire, laid out to the same metrics as
 * the real rows and cards so nothing jumps when the data lands.
 */

/** How long one highlight sweep takes to cross a placeholder. */
private const val SHIMMER_PERIOD_MS = 1200

private val LocalSkeletonSweep = staticCompositionLocalOf<State<Float>?> { null }

/** One draw-phase shimmer clock for a loading screen, rather than one animation per bone. */
@Composable
fun SkeletonShimmerHost(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    if (enabled) {
        val phase = rememberInfiniteTransition(label = "skeleton-host").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(SHIMMER_PERIOD_MS, easing = LinearEasing)),
            label = "shared-sweep",
        )
        CompositionLocalProvider(LocalSkeletonSweep provides phase, content = content)
    } else {
        CompositionLocalProvider(LocalSkeletonSweep provides null, content = content)
    }
}

private val BlockShape = RoundedCornerShape(6.dp)
private val LineShape = RoundedCornerShape(4.dp)

// Ragged widths, so a run of rows reads as text rather than as a barcode.
private val TitleWidths = listOf(0.68f, 0.46f, 0.58f, 0.74f, 0.52f)
private val SubtitleWidths = listOf(0.34f, 0.44f, 0.27f, 0.38f, 0.31f)

/**
 * One placeholder block, with a highlight sweeping across it.
 *
 * The sweep is read inside the draw block rather than the composable body: a
 * screenful of these would otherwise recompose on every animation frame, and
 * all any of them needs per frame is a fresh gradient.
 */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = BlockShape) {
    val sharedSweep = LocalSkeletonSweep.current
    if (sharedSweep != null) {
        ShimmerBoxDraw(modifier, shape, sharedSweep)
    } else {
        ShimmerBoxWithOwnSweep(modifier, shape)
    }
}

@Composable
private fun ShimmerBoxWithOwnSweep(modifier: Modifier, shape: Shape) {
    val sweep = rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SHIMMER_PERIOD_MS, easing = LinearEasing)),
        label = "sweep",
    )
    ShimmerBoxDraw(modifier, shape, sweep)
}

@Composable
private fun ShimmerBoxDraw(modifier: Modifier, shape: Shape, sweep: State<Float>) {
    val scheme = MaterialTheme.colorScheme
    // A low-strength wash carries the active theme without turning every
    // loading state into a solid accent-coloured block. The moving highlight
    // stays a little brighter and narrower, especially on saturated palettes.
    val base = lerp(scheme.surfaceVariant, scheme.primary, 0.12f)
    val highlight = lerp(base, scheme.primary, 0.30f)
        .copy(alpha = 0.86f)
        .compositeOver(base)
    Box(
        modifier
            .clip(shape)
            .drawWithCache {
                // The band travels from fully off one edge to fully off the
                // other, which leaves a beat of flat grey between passes rather
                // than a highlight permanently parked somewhere on the block.
                // It runs on a slight slant: on a column of cards a level sweep
                // reads as a rolling shutter, while a slanted one reads as light.
                val band = (size.width * 0.42f).coerceAtLeast(36.dp.toPx())
                val startX = -band + sweep.value * (size.width + band * 2)
                val brush = Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(startX, 0f),
                    end = Offset(startX + band, size.height * 0.45f),
                )
                onDrawBehind { drawRect(brush) }
            },
    )
}

/** A placeholder for one line of text, sized as a fraction of its parent. */
@Composable
private fun SkeletonLine(fraction: Float, height: Dp, modifier: Modifier = Modifier) {
    ShimmerBox(
        modifier = modifier.fillMaxWidth(fraction).height(height),
        shape = LineShape,
    )
}

/**
 * Stands in for a section heading. Only the title line is drawn — most shelves
 * come back without a subtitle, and guessing wrong shifts everything under it.
 */
@Composable
fun SectionHeaderSkeleton(index: Int = 0) {
    Column(Modifier.padding(horizontal = PAGE_GUTTER, vertical = 10.dp)) {
        SkeletonLine(fraction = TitleWidths[index % TitleWidths.size] * 0.7f, height = 22.dp)
    }
}

/**
 * Stands in for one `SongRow`, down to the 52dp of artwork and the 20dp gutter.
 * [circular] matches the browse rows, where artists are drawn as circles.
 */
@Composable
fun SongRowSkeleton(index: Int = 0, circular: Boolean = false, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerBox(Modifier.size(52.dp), if (circular) CircleShape else RoundedCornerShape(8.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            SkeletonLine(fraction = TitleWidths[index % TitleWidths.size], height = 14.dp)
            Spacer(Modifier.height(7.dp))
            SkeletonLine(fraction = SubtitleWidths[index % SubtitleWidths.size], height = 11.dp)
        }
    }
}

/** A run of track-row placeholders, for search hits and release track lists. */
fun LazyListScope.songListSkeleton(
    count: Int = 8,
    keyPrefix: String = "skeleton:song",
    circular: Boolean = false,
    alpha: Float = 1f,
) {
    items(count, key = { "$keyPrefix:$it" }) { index ->
        Box(Modifier.graphicsLayer { this.alpha = alpha }) {
            SongRowSkeleton(index = index, circular = circular)
        }
    }
}

/**
 * The lead shelf on Home and Explore: near-page-width cards that page sideways.
 *
 * Both carousels below are built on a [LazyRow] with scrolling off rather than a
 * plain [Row], so a card running past the right edge is measured and clipped
 * exactly as the real shelf's is — which is the whole point of a skeleton.
 */
@Composable
private fun HeroShelfSkeleton() {
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeaderSkeleton()
        BoxWithConstraints {
            val cardWidth = heroCardWidth(maxWidth)
            LazyRow(
                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                userScrollEnabled = false,
            ) {
                items(2) {
                    ShimmerBox(
                        modifier = Modifier.width(cardWidth).aspectRatio(HERO_CARD_RATIO),
                        shape = RoundedCornerShape(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * The editorial shelf that leads Explore: a title and subtitle, then wide
 * 1.5-ratio cards under a two-line caption, the next card peeking in at the
 * edge. Mirrors the real shelf's metrics so the grid below does not jump.
 */
@Composable
fun EditorialShelfSkeleton() {
    Column(Modifier.padding(bottom = 26.dp)) {
        Column(Modifier.padding(horizontal = PAGE_GUTTER, vertical = 10.dp)) {
            SkeletonLine(fraction = 0.5f, height = 22.dp)
            Spacer(Modifier.height(8.dp))
            SkeletonLine(fraction = 0.66f, height = 14.dp)
        }
        BoxWithConstraints {
            val cardWidth = maxWidth - PAGE_GUTTER - 36.dp
            LazyRow(
                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                userScrollEnabled = false,
            ) {
                items(2) { card ->
                    Column(Modifier.width(cardWidth)) {
                        SkeletonLine(fraction = TitleWidths[card % TitleWidths.size], height = 16.dp)
                        Spacer(Modifier.height(4.dp))
                        SkeletonLine(fraction = SubtitleWidths[card % SubtitleWidths.size] + 0.3f, height = 14.dp)
                        Spacer(Modifier.height(8.dp))
                        ShimmerBox(
                            modifier = Modifier.fillMaxWidth().aspectRatio(1.5f),
                            shape = RoundedCornerShape(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Reserved at the top of Play while Recents loads. */
fun LazyListScope.recentlyPlayedSkeleton(key: String = "skeleton:recently-played") {
    item(key = key) {
        Column(Modifier.padding(bottom = 26.dp)) {
            RecentsHeaderSkeleton()
            BoxWithConstraints {
                val columnWidth = trackColumnWidth(maxWidth)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false,
                ) {
                    item {
                        Column(Modifier.width(columnWidth)) {
                            repeat(4) { index -> CompactSongRowSkeleton(index) }
                        }
                    }
                }
            }
        }
    }
}

/** Recents heading placeholder. */
@Composable
private fun RecentsHeaderSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            SkeletonLine(fraction = TitleWidths.first() * 0.7f, height = 18.dp)
        }
    }
}

/** The compact carousel of square cards used by every shelf below the first. */
@Composable
fun ShelfSkeleton(index: Int = 0, cardWidth: Dp = SHELF_CARD_WIDTH, cardCorner: Dp = 12.dp) {
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeaderSkeleton(index = index)
        LazyRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            userScrollEnabled = false,
        ) {
            items(3) { card ->
                Column(Modifier.width(cardWidth)) {
                    ShimmerBox(
                        modifier = Modifier.width(cardWidth).aspectRatio(1f),
                        shape = RoundedCornerShape(cardCorner),
                    )
                    Spacer(Modifier.height(12.dp))
                    SkeletonLine(fraction = TitleWidths[card % TitleWidths.size], height = 13.dp)
                    Spacer(Modifier.height(6.dp))
                    SkeletonLine(fraction = SubtitleWidths[card % SubtitleWidths.size], height = 11.dp)
                }
            }
        }
    }
}

/** Home and Explore while the first page of shelves is still loading. */
fun LazyListScope.feedSkeleton(shelves: Int = 3, firstIsHero: Boolean = true) {
    if (firstIsHero) {
        item(key = "skeleton:hero") { HeroShelfSkeleton() }
        items(shelves - 1, key = { "skeleton:shelf:$it" }) { index ->
            ShelfSkeleton(index = index + 1)
        }
    } else {
        items(shelves, key = { "skeleton:shelf:$it" }) { index ->
            ShelfSkeleton(index = index)
        }
    }
}

/** Appended to the feed while a further page of shelves is on its way. */
fun LazyListScope.feedMoreSkeleton() {
    item(key = "skeleton:more") { ShelfSkeleton() }
}

/**
 * A grid of square cards with two caption lines, drawn as rows so it can sit in
 * any `LazyColumn` without a second scroller. It stands in for every page that
 * lists covers in columns — an account's playlists, saved albums, downloads —
 * at the same column count and spacing the real grid uses.
 */
fun LazyListScope.cardGridSkeleton(
    columns: Int = 2,
    rows: Int = 3,
    keyPrefix: String = "skeleton:grid",
    gutter: Dp = PAGE_GUTTER,
    spacing: Dp = 14.dp,
    cardCorner: Dp = 14.dp,
) {
    items(rows, key = { "$keyPrefix:$it" }) { row ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            repeat(columns) { column ->
                val index = row * columns + column
                Column(Modifier.weight(1f)) {
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        shape = RoundedCornerShape(cardCorner),
                    )
                    Spacer(Modifier.height(10.dp))
                    SkeletonLine(fraction = TitleWidths[index % TitleWidths.size], height = 13.dp)
                    Spacer(Modifier.height(6.dp))
                    SkeletonLine(fraction = SubtitleWidths[index % SubtitleWidths.size], height = 11.dp)
                }
            }
        }
    }
}

/**
 * Settings-style rows on their own, for a page that is still reading saved
 * data: a leading glyph, a title line, a quieter subtitle line and the shape of
 * a switch or value on the right. Same 52dp row height as the real rows.
 */
fun LazyListScope.settingsRowsSkeleton(
    rows: Int = 6,
    keyPrefix: String = "skeleton:setting",
) {
    items(rows, key = { "$keyPrefix:$it" }) { index ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShimmerBox(Modifier.size(24.dp), RoundedCornerShape(7.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                SkeletonLine(fraction = TitleWidths[index % TitleWidths.size], height = 13.dp)
                Spacer(Modifier.height(7.dp))
                SkeletonLine(fraction = SubtitleWidths[index % SubtitleWidths.size] + 0.16f, height = 10.dp)
            }
            Spacer(Modifier.width(14.dp))
            ShimmerBox(Modifier.width(42.dp).height(24.dp), RoundedCornerShape(50))
        }
    }
}

/**
 * The Library page's row of Replay cards while the listening history is still
 * being read — two cards at the real ones' 300dp width, credit-card ratio and
 * corner, so the row lands in place rather than pushing the shelves down.
 */
@Composable
fun ReplayCardRowSkeleton(modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier.padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        items(2) {
            ShimmerBox(
                modifier = Modifier.width(190.dp).aspectRatio(1.35f),
                shape = RoundedCornerShape(16.dp),
            )
        }
    }
}

/** Mirrors the Library's two leading playlist actions before the real playlist covers. */
@Composable
private fun LibraryPlaylistShelfSkeleton() {
    Column(Modifier.padding(bottom = 26.dp)) {
        SectionHeaderSkeleton(index = 0)
        LazyRow(
            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
            horizontalArrangement = Arrangement.spacedBy(LIBRARY_GRID_SPACING),
            userScrollEnabled = false,
        ) {
            // New Playlist and Import Spotify are square action tiles in the
            // actual shelf, not generic artwork cards. Keep those first two
            // slots visually distinct while the account library is loading.
            items(2) { index ->
                Column(Modifier.width(SHELF_CARD_WIDTH)) {
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    SkeletonLine(fraction = if (index == 0) 0.78f else 0.86f, height = 14.dp)
                    Spacer(Modifier.height(6.dp))
                    SkeletonLine(fraction = if (index == 0) 0.58f else 0.72f, height = 11.dp)
                }
            }
            items(2) { index ->
                Column(Modifier.width(SHELF_CARD_WIDTH)) {
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    SkeletonLine(fraction = TitleWidths[(index + 1) % TitleWidths.size], height = 13.dp)
                    Spacer(Modifier.height(6.dp))
                    SkeletonLine(fraction = SubtitleWidths[index % SubtitleWidths.size], height = 11.dp)
                }
            }
        }
    }
}

/** The signed-in Library's saved-collection shelves; Replay has its own card skeleton above. */
fun LazyListScope.librarySkeleton() {
    item(key = "skeleton:library:playlists") { LibraryPlaylistShelfSkeleton() }
    item(key = "skeleton:library:albums") { ShelfSkeleton(index = 1) }
    item(key = "skeleton:library:artists") { ShelfSkeleton(index = 2) }
}

/** The Play / Shuffle pair, which only appears once there is something to play. */
@Composable
private fun DetailActionsSkeleton(isArtist: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Matches the real pair's inset, height and corner, so the header
            // above them doesn't shift when the track list lands.
            .padding(horizontal = PAGE_GUTTER + 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        ShimmerBox(Modifier.size(50.dp), CircleShape)
        ShimmerBox(Modifier.width(130.dp).height(50.dp), CircleShape)
        if (!isArtist) {
            ShimmerBox(Modifier.size(50.dp), CircleShape)
        }
    }
}

/**
 * An album, playlist or artist page below its header — the header itself is
 * drawn from what the row that was tapped already knew, so it never waits.
 */
/** The skeleton dissolves when the real rows land, rather than vanishing. */
private fun androidx.compose.foundation.lazy.LazyItemScope.skeletonLeave(): Modifier =
    Modifier.animateItem(
        fadeInSpec = null,
        placementSpec = null,
        fadeOutSpec = androidx.compose.animation.core.tween(durationMillis = 200),
    )

fun LazyListScope.detailSkeleton(isArtist: Boolean) {
    if (isArtist) {
        item(key = "skeleton:detail:actions") {
            Column(skeletonLeave().enterReveal(540).graphicsLayer { alpha = 0.4f }) {
                DetailActionsSkeleton(isArtist = true)
                Spacer(Modifier.height(22.dp))
            }
        }
        item(key = "skeleton:detail:top") {
            Column(skeletonLeave().enterReveal(600).graphicsLayer { alpha = 0.4f }) {
                SectionHeaderSkeleton()
                // Top songs page four at a time — see [trackColumnWidth] for how
                // wide a page lands.
                BoxWithConstraints {
                    val columnWidth = trackColumnWidth(maxWidth)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        userScrollEnabled = false,
                    ) {
                        item {
                            Column(Modifier.width(columnWidth)) {
                                repeat(4) { index -> CompactSongRowSkeleton(index) }
                            }
                        }
                    }
                }
            }
        }
        item(key = "skeleton:detail:sections") {
            Box(skeletonLeave().enterReveal(660).graphicsLayer { alpha = 0.4f }) {
                ShelfSkeleton(index = 2, cardCorner = 10.dp)
            }
        }
        return
    }
    item(key = "skeleton:detail:actions") {
        Column(Modifier.graphicsLayer { alpha = 0.4f }) {
            DetailActionsSkeleton(isArtist = false)
            Spacer(Modifier.height(20.dp))
        }
    }
    songListSkeleton(count = 8, keyPrefix = "skeleton:detail:song", alpha = 0.4f)
}

/** The tighter row used inside the artist page's top-songs pager. */
@Composable
private fun CompactSongRowSkeleton(index: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerBox(Modifier.size(48.dp), RoundedCornerShape(7.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            SkeletonLine(fraction = TitleWidths[index % TitleWidths.size], height = 14.dp)
            Spacer(Modifier.height(6.dp))
            SkeletonLine(fraction = SubtitleWidths[index % SubtitleWidths.size], height = 11.dp)
        }
    }
}
