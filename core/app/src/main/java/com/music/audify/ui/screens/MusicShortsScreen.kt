/* 
 * Copyright (c) 2026 Sachit. All rights reserved.
 * Project: AUDIFY
 */
package com.music.audify.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.audify.R
import com.music.audify.data.canvas.CanvasRepository
import com.music.audify.data.model.LikeStatus
import com.music.audify.data.model.Song
import com.music.audify.data.settings.AppSettings
import com.music.audify.ui.icons.BrokenHeart
import com.music.audify.ui.player.CanvasArtworkPlayer
import com.music.audify.shortsBottomInset
import com.music.audify.shortsFollowPage
import com.music.audify.shortsPageToPlay
import com.music.audify.shortsStartPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
fun MusicShortsScreen(
    songs: List<Song>,
    playingVideoId: String?,
    isPlaying: Boolean,
    likeStatusOf: (String) -> LikeStatus,
    onPlay: (List<Song>, Int) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onToggleDislike: (Song) -> Unit,
    onSave: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit,
    onShare: (Song) -> Unit = {},
    onDownload: (Song) -> Unit = {},
    onOpenFullTrack: (Song) -> Unit = {},
    onViewArtist: (Song) -> Unit = {},
    onContextAction: (Song) -> Unit = {},
    onInfo: (Song) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBarClearance: Dp = 0.dp,
    initialPage: Int = 0,
) {
    BackHandler(onBack = onExit)

    if (songs.isEmpty()) {
        ShortsEmptyState(
            onExit = onExit,
            bottomBarClearance = bottomBarClearance,
            modifier = modifier,
        )
        return
    }

    val pager = rememberPagerState(
        pageCount = { songs.size },
        initialPage = shortsStartPage(songs, playingVideoId, initialPage),
    )

    val latestSongs by rememberUpdatedState(songs)
    val latestPlayingId by rememberUpdatedState(playingVideoId)

    // A swipe plays the page it lands on. The effect ignores the page a flow
    // opens on, so coming from Home never swaps the song that is playing.
    LaunchedEffect(pager) {
        launch {
            snapshotFlow { pager.settledPage }
                .drop(1)
                .collect { page ->
                    val index = shortsPageToPlay(latestSongs, page, latestPlayingId)
                    if (index >= 0) onPlay(latestSongs, index)
                }
        }
        launch {
            // A song the player moved to on its own (track end, mini player next)
            // pulls the page with it, so the flow never shows a stale track.
            snapshotFlow { latestPlayingId }.collect { id ->
                val target = shortsFollowPage(
                    songs = latestSongs,
                    playingVideoId = id,
                    currentPage = pager.currentPage,
                    scrollInProgress = pager.isScrollInProgress,
                )
                if (target >= 0) pager.scrollToPage(target)
            }
        }
    }

    VerticalPager(
        state = pager,
        modifier = modifier.fillMaxSize(),
        beyondViewportPageCount = 1,
        key = { index -> songs.getOrNull(index)?.videoId ?: "page-$index" },
    ) { page ->
        val song = songs.getOrNull(page) ?: return@VerticalPager
        val active = page == pager.currentPage
        ShortsPage(
            song = song,
            active = active,
            isPlaying = isPlaying && song.videoId == playingVideoId,
            likeStatus = likeStatusOf(song.videoId),
            onTogglePlay = {
                // The play button plays the page song when the player holds another one.
                val index = shortsPageToPlay(latestSongs, page, latestPlayingId)
                if (index >= 0) onPlay(latestSongs, index) else onTogglePlay()
            },
            bottomBarClearance = bottomBarClearance,
            onToggleLike = { onToggleLike(song) },
            onToggleDislike = { onToggleDislike(song) },
            onSave = { onSave(song) },
            onAddToPlaylist = { onAddToPlaylist(song) },
            onShare = { onShare(song) },
            onDownload = { onDownload(song) },
            onOpenFullTrack = { onOpenFullTrack(song) },
            onViewArtist = { onViewArtist(song) },
            onContextAction = { onContextAction(song) },
            onInfo = { onInfo(song) },
            onExit = onExit,
            preload = {
                val next = pager.currentPage + 1
                if (next < songs.size) {
                    val ahead = songs[next]
                    CanvasRepository.cached(ahead)?.also { CoroutineScope(Dispatchers.IO).launch { runCatching { CanvasRepository.canvasFor(ahead) } } }
                }
            },
        )
    }
}

@Composable
private fun ShortsPage(
    song: Song,
    active: Boolean,
    isPlaying: Boolean,
    likeStatus: LikeStatus,
    onTogglePlay: () -> Unit,
    bottomBarClearance: Dp,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onSave: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit,
    onOpenFullTrack: () -> Unit,
    onViewArtist: () -> Unit,
    onContextAction: () -> Unit,
    onInfo: () -> Unit,
    onExit: () -> Unit,
    preload: () -> Unit,
) {
    var canvas by remember(song.videoId) { mutableStateOf(CanvasRepository.cached(song)) }
    LaunchedEffect(song.videoId, active) {
        if (!active || canvas != null) return@LaunchedEffect
        canvas = runCatching { CanvasRepository.canvasFor(song) }.getOrNull()
    }
    LaunchedEffect(active) {
        if (active) preload()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val navBarsInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val clearance = shortsBottomInset(bottomBarClearance, navBarsInset)
        val clip = canvas
        if (clip != null) {
            CanvasArtworkPlayer(
                canvas = clip,
                isPlaying = active && isPlaying,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.35f to Color.Transparent,
                        0.65f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.9f),
                    ),
                ),
        )

        // Central play/pause button
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(140.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.shorts_play),
                tint = Color.White,
                modifier = Modifier.size(56.dp),
            )
        }

        // Top navigation row
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                        .clickable(onClick = onExit),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Text(
                    text = "Music Flow",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                        .clickable(onClick = onInfo),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = song.artist,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Track info and View artist
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = clearance + 104.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = song.artist,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                    .clickable(onClick = onViewArtist)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "View artist",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Bottom action toolbar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp)
                .padding(bottom = clearance),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShortsAction(
                icon = if (likeStatus == LikeStatus.LIKE) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = stringResource(R.string.shorts_like),
                tint = if (likeStatus == LikeStatus.LIKE) Color(0xFFFF4D6D) else Color.White,
                onClick = onToggleLike,
            )
            ShortsAction(
                icon = Icons.Rounded.QueueMusic,
                label = stringResource(R.string.shorts_dislike),
                onClick = onContextAction,
            )
            ShortsAction(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.shorts_add_to_playlist),
                onClick = onAddToPlaylist,
            )
            ShortsAction(
                icon = Icons.Rounded.Download,
                label = stringResource(R.string.shorts_save),
                onClick = onDownload,
            )
            ShortsAction(
                icon = Icons.Rounded.Share,
                label = stringResource(R.string.shorts_share),
                onClick = onShare,
            )
            ShortsAction(
                icon = Icons.Rounded.MoreVert,
                label = stringResource(R.string.shorts_more),
                onClick = onInfo,
            )
        }
    }
}

@Composable
private fun ShortsAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
    size: Dp = 60.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = tween(140),
        label = "shortsAction",
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.34f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@Composable
private fun ShortsEmptyState(
    onExit: () -> Unit,
    bottomBarClearance: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = bottomBarClearance)
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.shorts_empty_title),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.shorts_empty_body),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.shorts_go_home),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onExit)
                    .padding(horizontal = 22.dp, vertical = 12.dp),
            )
        }
    }
}
