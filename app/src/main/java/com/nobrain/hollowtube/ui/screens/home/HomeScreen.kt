package com.nobrain.hollowtube.ui.screens.home

import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.data.innertube.HomeFeedState
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import com.nobrain.hollowtube.data.innertube.VideoItem
import com.nobrain.hollowtube.ui.screens.player.createVideoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Головний екран HollowTube зі стрічкою рекомендацій YouTube InnerTube.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    feedState: HomeFeedState,
    isRefreshing: Boolean,
    isPreviewEnabled: Boolean = true,
    scrollToTopTrigger: Int = 0,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit = {},
    onVideoClick: (VideoItem) -> Unit,
    onChannelClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pullToRefreshState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = contentPadding.calculateTopPadding() - 8.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
    ) {
        when (feedState) {
            is HomeFeedState.Loading -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    items(count = 5) {
                        VideoFeedPlaceholderCard(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            is HomeFeedState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_feed_error_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = feedState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onRefresh,
                            shape = CircleShape,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.action_retry))
                        }
                    }
                }
            }

            is HomeFeedState.Success -> {
                if (feedState.videos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = stringResource(R.string.home_feed_empty),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            if (!feedState.isPersonalized) {
                                Text(
                                    text = stringResource(R.string.home_feed_sign_in_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Button(
                                onClick = onRefresh,
                                shape = CircleShape,
                            ) {
                                Text(text = stringResource(R.string.action_retry))
                            }
                        }
                    }
                } else {
                    val feedRows = remember(feedState.videos, feedState.shorts) {
                        buildHomeFeedRows(feedState.videos, feedState.shorts)
                    }
                    val listState = rememberLazyListState()
                    val centeredVideoId by remember(feedRows) {
                        derivedStateOf {
                            val layoutInfo = listState.layoutInfo
                            val viewportCenter =
                                (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                            val centerThreshold =
                                (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) * 0.18f
                            layoutInfo.visibleItemsInfo
                                .mapNotNull { item ->
                                    val row = feedRows.getOrNull(item.index) as? HomeFeedRow.Video
                                    if (row == null || row.video.isMix) {
                                        null
                                    } else {
                                        row.video.id to abs(item.offset + item.size / 2 - viewportCenter)
                                    }
                                }
                                .filter { (_, distance) -> distance <= centerThreshold }
                                .minByOrNull { (_, distance) -> distance }
                                ?.first
                        }
                    }
                    var lastHandledScrollTrigger by rememberSaveable {
                        mutableIntStateOf(scrollToTopTrigger)
                    }
                    LaunchedEffect(scrollToTopTrigger) {
                        if (scrollToTopTrigger != lastHandledScrollTrigger) {
                            lastHandledScrollTrigger = scrollToTopTrigger
                            listState.animateScrollToItem(0)
                        }
                    }
                    val shouldLoadMore by remember(feedRows.size, feedState.continuationToken, feedState.isLoadingMore) {
                        derivedStateOf {
                            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                            feedState.continuationToken != null &&
                                !feedState.isLoadingMore &&
                                lastVisible >= (feedRows.size - 3).coerceAtLeast(0)
                        }
                    }
                    LaunchedEffect(shouldLoadMore) {
                        if (shouldLoadMore) {
                            onLoadMore()
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        items(
                            items = feedRows,
                            key = { it.key },
                        ) { row ->
                            when (row) {
                                is HomeFeedRow.Video -> VideoFeedCard(
                                    video = row.video,
                                    isCentered = centeredVideoId == row.video.id,
                                    isPreviewEnabled = isPreviewEnabled,
                                    onClick = { onVideoClick(row.video) },
                                    onChannelClick = onChannelClick,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                is HomeFeedRow.ShortsGrid -> ShortsHomeGrid(
                                    shorts = row.shorts,
                                    onShortClick = onVideoClick,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (feedState.isLoadingMore) {
                            item(key = "home-loading-more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoFeedCard(
    video: VideoItem,
    isCentered: Boolean,
    isPreviewEnabled: Boolean,
    onClick: () -> Unit,
    onChannelClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var suppressPreview by remember(video.id) { mutableStateOf(false) }
    var previewPlayer by remember(video.id) { mutableStateOf<ExoPlayer?>(null) }

    LaunchedEffect(video.id, isCentered, suppressPreview, isPreviewEnabled) {
        if (!isCentered) {
            suppressPreview = false
            return@LaunchedEffect
        }
        if (!isPreviewEnabled || suppressPreview || video.isMix) return@LaunchedEffect
        delay(2_000)
        val streams = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchVideoPlaybackStreams(video.id)
        }.getOrElse { return@LaunchedEffect }
        val player = createVideoPlayer(context, streams).apply { volume = 0f }
        previewPlayer = player
        try {
            awaitCancellation()
        } finally {
            if (previewPlayer === player) previewPlayer = null
            player.release()
        }
    }

    Column(
        modifier = modifier
            .clickable {
                suppressPreview = true
                onClick()
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            previewPlayer?.let { player ->
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        (LayoutInflater.from(viewContext)
                            .inflate(R.layout.video_player_surface, null, false) as PlayerView).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            isClickable = false
                            isFocusable = false
                            this.player = player
                        }
                    },
                    update = { it.player = player },
                    onRelease = { it.player = null },
                )
            }

            if (video.isMix) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Podcasts,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.home_mix_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            } else if (previewPlayer == null && !video.durationText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                ) {
                    Text(
                        text = video.durationText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .clickable(enabled = video.channelId != null) {
                    video.channelId?.let(onChannelClick)
                },
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (video.isMix && video.channelAvatarUrl.isNullOrBlank()) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (!video.channelAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = video.channelAvatarUrl,
                        contentDescription = video.channelName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape),
                    )
                } else if (video.isMix) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = video.channelName.firstOrNull()?.uppercaseChar()?.toString() ?: "Y",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(video.channelName, video.metadataText)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (video.isMix) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private sealed interface HomeFeedRow {
    val key: String

    data class Video(val video: VideoItem) : HomeFeedRow {
        override val key: String = "video-${video.id}"
    }

    data class ShortsGrid(
        override val key: String,
        val shorts: List<VideoItem>,
    ) : HomeFeedRow
}

private fun buildHomeFeedRows(
    videos: List<VideoItem>,
    shorts: List<VideoItem>,
): List<HomeFeedRow> {
    if (videos.isEmpty()) return emptyList()
    val orderedVideos = spaceOutMixes(videos)
    val rows = mutableListOf<HomeFeedRow>()
    var shortsOffset = 0
    orderedVideos.forEachIndexed { index, video ->
        rows.add(HomeFeedRow.Video(video))
        val isSectionBoundary = (index + 1) % 4 == 0
        if (isSectionBoundary && shortsOffset + 4 <= shorts.size) {
            val batch = shorts.subList(shortsOffset, shortsOffset + 4)
            rows.add(
                HomeFeedRow.ShortsGrid(
                    key = "shorts-grid-$shortsOffset",
                    shorts = batch,
                ),
            )
            shortsOffset += 4
        }
    }
    return rows
}

private fun spaceOutMixes(videos: List<VideoItem>): List<VideoItem> {
    val result = mutableListOf<VideoItem>()
    val deferredMixes = ArrayDeque<VideoItem>()
    var lastWasMix = false
    for (video in videos) {
        if (video.isMix) {
            if (lastWasMix) {
                deferredMixes.addLast(video)
            } else {
                result.add(video)
                lastWasMix = true
            }
        } else {
            result.add(video)
            lastWasMix = false
            if (deferredMixes.isNotEmpty()) {
                result.add(deferredMixes.removeFirst())
                lastWasMix = true
            }
        }
    }
    while (deferredMixes.isNotEmpty()) {
        val nextMix = deferredMixes.removeFirst()
        if (!lastWasMix) {
            result.add(nextMix)
            lastWasMix = true
        }
    }
    return result
}

@Composable
private fun ShortsHomeGrid(
    shorts: List<VideoItem>,
    onShortClick: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        shorts.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { short ->
                    ShortGridCard(
                        short = short,
                        onClick = { onShortClick(short) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ShortGridCard(
    short: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(9f / 14f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = short.thumbnailUrl,
            contentDescription = short.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.55f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.78f),
                    ),
                ),
        )
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(18.dp),
        )
        Text(
            text = short.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
        )
    }
}

@Composable
private fun VideoFeedPlaceholderCard(
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                )
            }
        }
    }
}
