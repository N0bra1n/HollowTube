package com.nobrain.hollowtube.ui.screens.shorts

import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.data.auth.YouTubeSession
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import com.nobrain.hollowtube.data.innertube.VideoItem
import com.nobrain.hollowtube.data.innertube.VideoMetadata
import com.nobrain.hollowtube.data.innertube.formatCompactCount
import com.nobrain.hollowtube.ui.screens.player.createVideoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShortsScreen(
    contentPadding: PaddingValues,
    session: YouTubeSession?,
    modifier: Modifier = Modifier,
) {
    var shorts by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var continuationToken by remember { mutableStateOf<String?>(null) }
    var sequenceParams by remember { mutableStateOf<String?>(null) }
    var fallbackQueryIndex by remember { mutableIntStateOf(0) }
    val metadataCache = remember { mutableStateMapOf<String, VideoMetadata>() }
    val inFlightMetadataIds = remember { mutableSetOf<String>() }
    val prefetchScope = rememberCoroutineScope()

    LaunchedEffect(session?.pageId, retry) {
        isLoading = true
        loadError = null
        continuationToken = null
        sequenceParams = null
        fallbackQueryIndex = 0
        val result = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchShortsPage(session)
        }
        result.fold(
            onSuccess = { page ->
                shorts = page.videos
                continuationToken = page.continuationToken
                sequenceParams = page.sequenceParams
            },
            onFailure = { loadError = it.message },
        )
        isLoading = false
    }

    Box(
        modifier = modifier.fillMaxSize().background(Color.Black),
    ) {
        when {
            isLoading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary,
            )
            loadError != null || shorts.isEmpty() -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(loadError ?: "Немає доступних Shorts", color = Color.White)
                Button(onClick = { retry++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Спробувати знову")
                }
            }
            else -> {
                val pagerState = rememberPagerState(pageCount = { shorts.size })
                LaunchedEffect(pagerState.currentPage, shorts.size) {
                    val endIndex = (pagerState.currentPage + 3).coerceAtMost(shorts.lastIndex)
                    for (index in pagerState.currentPage..endIndex) {
                        val id = shorts[index].id
                        if (id !in metadataCache && inFlightMetadataIds.add(id)) {
                            prefetchScope.launch {
                                try {
                                    val metadata = withContext(Dispatchers.IO) {
                                        InnerTubeClient.fetchVideoMetadata(id).getOrNull()
                                    }
                                    if (
                                        metadata != null &&
                                        (metadata.title != null || metadata.author != null || metadata.viewCount != null)
                                    ) {
                                        metadataCache[id] = metadata
                                    }
                                    val engagement = withContext(Dispatchers.IO) {
                                        InnerTubeClient.fetchVideoEngagement(id, session).getOrNull()
                                    }
                                    if (engagement != null && (
                                            !engagement.likeCount.isNullOrBlank() ||
                                                !engagement.commentCount.isNullOrBlank() ||
                                                !engagement.savedCount.isNullOrBlank()
                                            )
                                    ) {
                                        val existingMeta = metadataCache[id] ?: VideoMetadata()
                                        metadataCache[id] = existingMeta.copy(
                                            likeCount = engagement.likeCount ?: existingMeta.likeCount,
                                            commentCount = engagement.commentCount ?: existingMeta.commentCount,
                                            savedCount = engagement.savedCount ?: existingMeta.savedCount,
                                        )
                                    }
                                } finally {
                                    inFlightMetadataIds.remove(id)
                                }
                            }
                        }
                    }

                    if (!isLoadingMore && pagerState.currentPage >= shorts.size - 4) {
                        isLoadingMore = true
                        val existing = shorts.mapTo(mutableSetOf()) { it.id }
                        var page = withContext(Dispatchers.IO) {
                            InnerTubeClient.fetchShortsPage(
                                session = session,
                                continuationToken = continuationToken,
                                sequenceParams = sequenceParams,
                                fallbackQueryIndex = fallbackQueryIndex,
                            ).getOrNull()
                        }
                        var unique = page?.videos.orEmpty().filterNot { existing.contains(it.id) }
                        if (unique.isEmpty()) {
                            fallbackQueryIndex++
                            page = withContext(Dispatchers.IO) {
                                InnerTubeClient.fetchShortsPage(
                                    session = session,
                                    continuationToken = null,
                                    sequenceParams = null,
                                    fallbackQueryIndex = fallbackQueryIndex,
                                ).getOrNull()
                            }
                            unique = page?.videos.orEmpty().filterNot { existing.contains(it.id) }
                        }
                        continuationToken = page?.continuationToken
                        sequenceParams = page?.sequenceParams
                        if (unique.isNotEmpty()) {
                            shorts = shorts + unique
                        } else if (shorts.size > 1) {
                            shorts = shorts + shorts.shuffled()
                        }
                        isLoadingMore = false
                    }
                }
                VerticalPager(
                    state = pagerState,
                    key = { index -> "${shorts[index].id}-$index" },
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    val item = shorts[page]
                    ShortPage(
                        video = item,
                        isActive = pagerState.currentPage == page,
                        bottomPadding = contentPadding.calculateBottomPadding(),
                        prefetchedMetadata = metadataCache[item.id],
                        onMetadataLoaded = { loaded ->
                            if (loaded.title != null || loaded.author != null || loaded.viewCount != null) {
                                metadataCache[item.id] = loaded
                            }
                        },
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = contentPadding.calculateTopPadding() - 58.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShortTopAction(Icons.Rounded.SlowMotionVideo, "Shorts")
            ShortTopAction(Icons.Rounded.Search, "Пошук")
        }
    }
}

@Composable
private fun ShortPage(
    video: VideoItem,
    isActive: Boolean,
    bottomPadding: Dp,
    prefetchedMetadata: VideoMetadata?,
    onMetadataLoaded: (VideoMetadata) -> Unit,
) {
    val context = LocalContext.current
    var player by remember(video.id) { mutableStateOf<ExoPlayer?>(null) }
    var loading by remember(video.id) { mutableStateOf(false) }
    var liked by remember(video.id) { mutableStateOf(false) }
    var saved by remember(video.id) { mutableStateOf(false) }
    val displayTitle = prefetchedMetadata?.title?.takeIf { it.isNotBlank() } ?: video.title
    val displayChannel = prefetchedMetadata?.author?.takeIf { it.isNotBlank() } ?: video.channelName
    val displayMetadata = video.metadataText?.takeIf { it.isNotBlank() }
        ?: formatViewCount(prefetchedMetadata?.viewCount)

    LaunchedEffect(isActive, video.id) {
        if (!isActive) {
            player?.pause()
            return@LaunchedEffect
        }
        if (player != null) {
            player?.play()
            return@LaunchedEffect
        }
        loading = true
        val result = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchVideoPlaybackStreams(video.id)
        }
        result.fold(
            onSuccess = { streams ->
                onMetadataLoaded(
                    VideoMetadata(
                        title = streams.title,
                        author = streams.author,
                        viewCount = streams.viewCount,
                        likeCount = prefetchedMetadata?.likeCount,
                        commentCount = prefetchedMetadata?.commentCount,
                        savedCount = prefetchedMetadata?.savedCount,
                    ),
                )
                player = createVideoPlayer(context, streams)
                player?.repeatMode = Player.REPEAT_MODE_ALL
                player?.play()
            },
            onFailure = { },
        )
        loading = false
    }

    DisposableEffect(video.id) {
        onDispose {
            player?.release()
            player = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (player != null && isActive) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    (LayoutInflater.from(viewContext)
                        .inflate(R.layout.video_player_surface, null, false) as PlayerView).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        this.player = player
                    }
                },
                update = { it.player = player },
                onRelease = { it.player = null },
            )
        } else {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            )
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = bottomPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 82.dp, bottom = 16.dp)
            ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    displayChannel.firstOrNull()?.uppercase() ?: "Y",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Text(
                            "@$displayChannel",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Button(
                            onClick = {},
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                            ),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) { Text("Підписатися", fontWeight = FontWeight.Bold) }
                    }
                    Spacer(Modifier.size(10.dp))
                    Text(
                        displayTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!displayMetadata.isNullOrBlank()) {
                        Spacer(Modifier.size(4.dp))
                        Text(
                            displayMetadata.orEmpty(),
                            color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = bottomPadding + 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val baseLikeNumeric = prefetchedMetadata?.likeCount?.toLongOrNull()
            val likeCountLabel = when {
                baseLikeNumeric != null && liked -> formatCompactCount((baseLikeNumeric + 1).toString())
                else -> formatCompactCount(prefetchedMetadata?.likeCount)
            }
            ShortAction(
                icon = if (liked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                contentDescription = "Подобається",
                count = likeCountLabel,
                onClick = { liked = !liked },
            )
            ShortAction(
                icon = Icons.Rounded.ChatBubbleOutline,
                contentDescription = "Коментарі",
                count = formatCompactCount(prefetchedMetadata?.commentCount),
                onClick = {},
            )
            ShortAction(
                icon = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = if (saved) "Збережено" else "Зберегти",
                count = formatCompactCount(prefetchedMetadata?.savedCount),
                onClick = { saved = !saved },
            )
            ShortAction(
                icon = Icons.Rounded.Share,
                contentDescription = "Поділитися",
                onClick = {},
            )
            ShortAction(
                icon = Icons.Rounded.Replay,
                contentDescription = "Ремікс",
                onClick = {},
            )
            Surface(
                onClick = {
                    if (player?.isPlaying == true) player?.pause() else player?.play()
                },
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Відтворити",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(9.dp),
                )
            }
        }
    }
}

@Composable
private fun ShortTopAction(icon: ImageVector, contentDescription: String) {
    IconButton(onClick = {}) {
        Icon(icon, contentDescription, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun ShortAction(
    icon: ImageVector,
    contentDescription: String,
    count: String? = null,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
        if (!count.isNullOrBlank()) {
            Text(
                text = count,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

private fun formatViewCount(rawViewCount: String?): String? =
    rawViewCount?.toLongOrNull()?.let { count ->
        "${"%,d".format(count).replace(',', ' ')} переглядів"
    }
