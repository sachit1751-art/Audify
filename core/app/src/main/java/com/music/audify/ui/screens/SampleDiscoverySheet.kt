package com.music.audify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.audify.R
import com.music.audify.data.CreditKind
import com.music.audify.data.SongInfo
import com.music.audify.data.SongInfoRepository
import com.music.audify.data.model.Song
import com.music.audify.ui.components.ShimmerBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private data class SampleCreditTrack(val song: Song, val sampledCredits: List<String>)

/** Sample-credit discovery is grounded in catalogue credits for tracks the listener saved or played. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SampleDiscoverySheet(
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val candidates = remember(songs) {
        songs.asSequence()
            .filter { it.localUri == null && Regex("[A-Za-z0-9_-]{11}").matches(it.videoId) }
            .distinctBy { it.videoId }
            .toList()
    }
    val samples = remember { mutableStateListOf<SampleCreditTrack>() }
    var visibleCount by remember { mutableIntStateOf(20) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var failedCount by remember { mutableIntStateOf(0) }
    var retryGeneration by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(candidates, retryGeneration) {
        samples.clear()
        scannedCount = 0
        failedCount = 0
        visibleCount = minOf(20, candidates.size)
    }
    LaunchedEffect(candidates, visibleCount, retryGeneration) {
        val batch = candidates.drop(scannedCount).take((visibleCount - scannedCount).coerceAtLeast(0))
        if (batch.isEmpty()) return@LaunchedEffect
        loading = true
        try {
            val semaphore = Semaphore(3)
            val results = coroutineScope {
                batch.map { song ->
                    async {
                        semaphore.withPermit {
                            val info = try {
                                SongInfoRepository.load(song)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                SongInfo(failed = true)
                            }
                            song to info
                        }
                    }
                }.awaitAll()
            }
            results.forEach { (song, info) ->
                val names = info.credits
                    .filter { it.kind == CreditKind.SAMPLE }
                    .flatMap { it.names }
                    .distinct()
                if (names.isNotEmpty()) samples += SampleCreditTrack(song, names)
                else if (info.failed) failedCount++
            }
            scannedCount += batch.size
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(
                text = stringResource(R.string.music_samples),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.music_samples_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            when {
                candidates.isEmpty() -> Text(
                    text = stringResource(R.string.music_samples_need_library),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 28.dp),
                )
                samples.isEmpty() && loading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth().height(230.dp),
                        shape = RoundedCornerShape(18.dp),
                    )
                    ShimmerBox(Modifier.fillMaxWidth(0.68f).height(18.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.42f).height(13.dp))
                    Text(
                        text = stringResource(R.string.music_samples_scanning),
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                samples.isEmpty() && scannedCount >= candidates.size -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(
                            if (failedCount > 0) R.string.music_samples_load_error else R.string.music_samples_empty,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (failedCount > 0) {
                        TextButton(onClick = { retryGeneration++ }) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
                else -> {
                    val pagerState = rememberPagerState(pageCount = { samples.size })
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(0.58f).heightIn(min = 280.dp, max = 500.dp),
                        pageSpacing = 12.dp,
                    ) { page ->
                        val item = samples[page]
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AsyncImage(
                                model = item.song.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp)),
                            )
                            Text(
                                text = item.song.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.song.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.music_samples_credit, item.sampledCredits.joinToString("; ")),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(
                                onClick = { onPlay(item.song) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.play))
                            }
                            Text(
                                text = "${page + 1} / ${samples.size} · Swipe up for more",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            )
                        }
                    }
                    if (loading) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
                    }
                    if (!loading && scannedCount < candidates.size) {
                        TextButton(
                            onClick = { visibleCount = minOf(candidates.size, visibleCount + 20) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.music_samples_load_more)) }
                    }
                    if (!loading && failedCount > 0) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Text(
                                text = stringResource(R.string.music_samples_partial_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            TextButton(onClick = { retryGeneration++ }) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
