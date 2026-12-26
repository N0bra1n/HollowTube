package com.nobrain.hollowtube.ui.screens.shorts

import android.view.LayoutInflater
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.blur
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
import com.nobrain.hollowtube.data.innertube.VideoComment
import com.nobrain.hollowtube.data.innertube.VideoItem
import com.nobrain.hollowtube.data.innertube.VideoMetadata
import com.nobrain.hollowtube.data.innertube.formatCompactCount
import com.nobrain.hollowtube.ui.components.YouTubeCommentsSheet
import com.nobrain.hollowtube.ui.screens.player.createVideoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShortsScreen(
    contentPadding: PaddingValues,
    session: YouTubeSession?,
    onVideoWatched: (VideoItem) -> Unit,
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
    var isHoldingAnyShort by remember { mutableStateOf(false) }
    var isCommentsOpen by remember { mutableStateOf(false) }
    val topChromeAlpha by animateFloatAsState(
        targetValue = if (isHoldingAnyShort || isCommentsOpen) 0f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "ShortsTopChromeAlpha",
    )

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
                                                    engagement.likeStatus != null ||
                                                !engagement.commentCount.isNullOrBlank() ||
                                                !engagement.savedCount.isNullOrBlank()
                                            )
                                    ) {
                                        val existingMeta = metadataCache[id] ?: VideoMetadata()
                                        metadataCache[id] = existingMeta.copy(
                                            likeCount = engagement.likeCount ?: existingMeta.likeCount,
                                            likeStatus = engagement.likeStatus ?: existingMeta.likeStatus,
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
                    userScrollEnabled = !isCommentsOpen,
                    beyondViewportPageCount = 1,
                ) { page ->
                    val item = shorts[page]
                    ShortPage(
                        video = item,
                        isActive = pagerState.currentPage == page,
                        topPadding = (contentPadding.calculateTopPadding() - 58.dp).coerceAtLeast(0.dp),
                        bottomPadding = contentPadding.calculateBottomPadding(),
                        session = session,
                        prefetchedMetadata = metadataCache[item.id],
                        onVideoWatched = onVideoWatched,
                        onMetadataLoaded = { loaded ->
                            if (loaded.title != null || loaded.author != null || loaded.viewCount != null) {
                                metadataCache[item.id] = loaded
                            }
                        },
                        onHoldingChanged = { holding ->
                            if (pagerState.currentPage == page) {
                                isHoldingAnyShort = holding
                            }
                        },
                        onCommentsVisibilityChanged = { visible ->
                            if (pagerState.currentPage == page) {
                                isCommentsOpen = visible
                            }
                        },
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = contentPadding.calculateTopPadding() - 58.dp, end = 14.dp)
                .graphicsLayer { alpha = topChromeAlpha },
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
    topPadding: Dp,
    bottomPadding: Dp,
    session: YouTubeSession?,
    prefetchedMetadata: VideoMetadata?,
    onVideoWatched: (VideoItem) -> Unit,
    onMetadataLoaded: (VideoMetadata) -> Unit,
    onHoldingChanged: (Boolean) -> Unit,
    onCommentsVisibilityChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val gestureScope = rememberCoroutineScope()
    var player by remember(video.id) { mutableStateOf<ExoPlayer?>(null) }
    var loading by remember(video.id) { mutableStateOf(false) }
    var liked by remember(video.id) {
        mutableStateOf(prefetchedMetadata?.likeStatus == "LIKE")
    }
    var isUpdatingLike by remember(video.id) { mutableStateOf(false) }
    var watchedDurationMs by remember(video.id) { mutableLongStateOf(0L) }
    var didRecordWatch by remember(video.id) { mutableStateOf(false) }
    var saved by remember(video.id) { mutableStateOf(false) }
    var isPausedByUser by remember(video.id) { mutableStateOf(false) }
    var isHoldingToPause by remember(video.id) { mutableStateOf(false) }
    var isSeeking by remember(video.id) { mutableStateOf(false) }
    var currentPosition by remember(video.id) { mutableFloatStateOf(0f) }
    var duration by remember(video.id) { mutableFloatStateOf(1f) }
    var didHoldOnCurrentPress by remember(video.id) { mutableStateOf(false) }
    var wasPlayingBeforeHold by remember(video.id) { mutableStateOf(false) }
    var wasPlayingBeforeSeek by remember(video.id) { mutableStateOf(false) }
    var showComments by remember(video.id) { mutableStateOf(false) }
    var comments by remember(video.id) { mutableStateOf<List<VideoComment>>(emptyList()) }
    var commentsContinuationToken by remember(video.id) { mutableStateOf<String?>(null) }
    var commentsDisabled by remember(video.id) { mutableStateOf(false) }
    var isLoadingComments by remember(video.id) { mutableStateOf(false) }
    var isLoadingMoreComments by remember(video.id) { mutableStateOf(false) }
    var loadedCommentCount by remember(video.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(showComments, isActive) {
        if (isActive) {
            onCommentsVisibilityChanged(showComments)
        }
    }

    LaunchedEffect(showComments, video.id, session) {
        if (showComments && comments.isEmpty() && !isLoadingComments && !commentsDisabled) {
            isLoadingComments = true
            val engagement = withContext(Dispatchers.IO) {
                InnerTubeClient.fetchVideoEngagement(video.id, session).getOrNull()
            }
            if (engagement != null) {
                loadedCommentCount = engagement.commentCount ?: prefetchedMetadata?.commentCount
                commentsDisabled = engagement.commentsDisabled
                if (engagement.comments.isNotEmpty()) {
                    comments = engagement.comments
                }
                val token = engagement.commentsContinuationToken
                if (!engagement.commentsDisabled && !token.isNullOrBlank()) {
                    val page = withContext(Dispatchers.IO) {
                        InnerTubeClient.fetchVideoCommentsPage(token, session).getOrNull()
                    }
                    if (page != null) {
                        if (page.comments.isNotEmpty()) {
                            comments = page.comments
                        }
                        commentsContinuationToken = page.continuationToken
                    }
                }
            }
            isLoadingComments = false
        }
    }

    BackHandler(enabled = showComments && isActive) {
        showComments = false
    }

    val displayTitle = prefetchedMetadata?.title?.takeIf { it.isNotBlank() } ?: video.title
    val displayChannel = prefetchedMetadata?.author?.takeIf { it.isNotBlank() } ?: video.channelName
    val displayMetadata = video.metadataText?.takeIf { it.isNotBlank() }
        ?: formatViewCount(prefetchedMetadata?.viewCount)

    LaunchedEffect(prefetchedMetadata?.likeStatus) {
        prefetchedMetadata?.likeStatus?.let { liked = it == "LIKE" }
    }

    LaunchedEffect(isActive, video.id) {
        if (!isActive) {
            isHoldingToPause = false
            isSeeking = false
            onHoldingChanged(false)
            player?.pause()
            return@LaunchedEffect
        }
        if (player != null) {
            if (!isPausedByUser && !isHoldingToPause && !isSeeking) {
                player?.play()
            }
            return@LaunchedEffect
        }
        loading = true
        val result = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchVideoPlaybackStreams(video.id, session = session)
                .recoverCatching {
                    InnerTubeClient.fetchVideoPlaybackStreams(
                        videoId = video.id,
                        forceIosProducerClient = true,
                        session = session,
                    ).getOrThrow()
                }
        }
        result.fold(
            onSuccess = { streams ->
                onMetadataLoaded(
                    VideoMetadata(
                        title = streams.title,
                        author = streams.author,
                        viewCount = streams.viewCount,
                        likeCount = prefetchedMetadata?.likeCount,
                        likeStatus = prefetchedMetadata?.likeStatus,
                        commentCount = prefetchedMetadata?.commentCount,
                        savedCount = prefetchedMetadata?.savedCount,
                    ),
                )
                player = createVideoPlayer(context, streams).apply {
                    repeatMode = Player.REPEAT_MODE_ALL
                    playWhenReady = !isPausedByUser && !isHoldingToPause && !isSeeking
                }
            },
            onFailure = { },
        )
        loading = false
    }

    LaunchedEffect(player, isActive) {
        val activePlayer = player ?: return@LaunchedEffect
        if (!isActive) return@LaunchedEffect
        while (true) {
            if (!isSeeking) {
                currentPosition = activePlayer.currentPosition.coerceAtLeast(0L) / 1000f
            }
            if (activePlayer.isPlaying && !isSeeking) {
                watchedDurationMs += 100L
                if (!didRecordWatch && watchedDurationMs >= 10_000L) {
                    didRecordWatch = true
                    onVideoWatched(video)
                }
            }
            duration = activePlayer.duration
                .takeIf { it > 0L }
                ?.div(1000f)
                ?: 1f
            delay(100L)
        }
    }

    DisposableEffect(video.id) {
        onDispose {
            onHoldingChanged(false)
            player?.release()
            player = null
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val totalHeight = maxHeight
        val videoAreaFraction by animateFloatAsState(
            targetValue = if (showComments) 0.31f else 1f,
            animationSpec = tween(durationMillis = 260),
            label = "ShortVideoAreaFraction",
        )
        val overlayAlpha by animateFloatAsState(
            targetValue = if (isHoldingToPause || showComments) 0f else 1f,
            animationSpec = tween(durationMillis = 150),
            label = "ShortOverlayAlpha",
        )

        if (showComments) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight * 0.38f)
                    .blur(48.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight * 0.38f)
                    .background(Color.Black.copy(alpha = 0.45f)),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight * videoAreaFraction)
                .padding(top = if (showComments) topPadding else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (player != null && isActive) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        (LayoutInflater.from(viewContext)
                            .inflate(R.layout.video_player_surface, null, false) as PlayerView).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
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
                    modifier = Modifier.fillMaxSize(),
                )
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (showComments) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { showComments = false })
                        },
                )
            }
        }

        // Шар жестів: клік — пауза/відтворення, затискання — TikTok-пауза без інтерфейсу
        if (!showComments) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(video.id, isActive) {
                    detectTapGestures(
                        onPress = {
                            didHoldOnCurrentPress = false
                            val holdJob = gestureScope.launch {
                                delay(220L)
                                didHoldOnCurrentPress = true
                                isHoldingToPause = true
                                wasPlayingBeforeHold = player?.isPlaying == true || !isPausedByUser
                                onHoldingChanged(true)
                                player?.pause()
                            }
                            try {
                                tryAwaitRelease()
                            } finally {
                                holdJob.cancel()
                                if (isHoldingToPause) {
                                    isHoldingToPause = false
                                    onHoldingChanged(false)
                                    if (wasPlayingBeforeHold && !isPausedByUser && !isSeeking) {
                                        player?.play()
                                    }
                                }
                            }
                        },
                        onTap = {
                            if (!didHoldOnCurrentPress) {
                                isPausedByUser = !isPausedByUser
                                if (isPausedByUser) {
                                    player?.pause()
                                } else {
                                    player?.play()
                                }
                            }
                            didHoldOnCurrentPress = false
                        },
                    )
                },
            )
        }

        // Індикатор паузи по центру (лише при звичайній паузі кліком)
        AnimatedVisibility(
            visible = isPausedByUser && !isHoldingToPause && !isSeeking && player != null,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.85f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Відтворити",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = bottomPadding + 14.dp)
                .graphicsLayer { alpha = overlayAlpha },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 76.dp, bottom = 10.dp),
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
                .padding(end = 10.dp, bottom = bottomPadding + 24.dp)
                .graphicsLayer { alpha = overlayAlpha },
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
                onClick = {
                    if (isUpdatingLike) {
                        return@ShortAction
                    }
                    if (session == null) {
                        Toast.makeText(context, R.string.action_requires_sign_in, Toast.LENGTH_SHORT).show()
                    } else {
                        val wasLiked = liked
                        val nextLiked = !wasLiked
                        liked = nextLiked
                        isUpdatingLike = true
                        gestureScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                InnerTubeClient.setVideoReaction(
                                    video.id,
                                    if (nextLiked) 1 else 0,
                                    session,
                                )
                            }
                            if (result.isFailure) {
                                liked = wasLiked
                                Toast.makeText(context, R.string.video_action_failed, Toast.LENGTH_SHORT).show()
                            }
                            isUpdatingLike = false
                        }
                    }
                },
            )
            ShortAction(
                icon = Icons.Rounded.ChatBubbleOutline,
                contentDescription = "Коментарі",
                count = formatCompactCount(loadedCommentCount ?: prefetchedMetadata?.commentCount),
                onClick = { showComments = true },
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
        }

        // Полоска прогресу Shorts із підтримкою перемотування (ставить на паузу при затисканні/пролистуванні)
        ShortProgressBar(
            position = currentPosition,
            duration = duration,
            isSeeking = isSeeking,
            onSeekStart = {
                if (!isSeeking) {
                    isSeeking = true
                    wasPlayingBeforeSeek = player?.isPlaying == true || !isPausedByUser
                    player?.pause()
                }
            },
            onSeekChange = { newPos ->
                currentPosition = newPos
            },
            onSeekEnd = {
                player?.seekTo((currentPosition * 1000).toLong())
                isSeeking = false
                if (wasPlayingBeforeSeek && !isPausedByUser && !isHoldingToPause) {
                    player?.play()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = bottomPadding)
                .graphicsLayer { alpha = overlayAlpha },
        )

        AnimatedVisibility(
            visible = showComments,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(totalHeight * 0.69f),
        ) {
            YouTubeCommentsSheet(
                commentCount = formatCompactCount(loadedCommentCount ?: prefetchedMetadata?.commentCount)
                    ?: loadedCommentCount
                    ?: prefetchedMetadata?.commentCount,
                comments = comments,
                isLoading = isLoadingComments,
                isLoadingMore = isLoadingMoreComments,
                hasMore = !commentsContinuationToken.isNullOrBlank(),
                commentsDisabled = commentsDisabled,
                session = session,
                bottomPadding = bottomPadding,
                onLoadMore = {
                    val nextToken = commentsContinuationToken
                    if (!nextToken.isNullOrBlank() && !isLoadingMoreComments) {
                        isLoadingMoreComments = true
                        gestureScope.launch {
                            val page = withContext(Dispatchers.IO) {
                                InnerTubeClient.fetchVideoCommentsPage(nextToken, session)
                                    .getOrNull()
                            }
                            if (page != null) {
                                comments = (comments + page.comments)
                                    .distinctBy { "${it.author}::${it.text}" }
                                commentsContinuationToken = page.continuationToken
                            } else {
                                commentsContinuationToken = null
                            }
                            isLoadingMoreComments = false
                        }
                    }
                },
                onClose = { showComments = false },
            )
        }
    }
}

@Composable
private fun ShortProgressBar(
    position: Float,
    duration: Float,
    isSeeking: Boolean,
    onSeekStart: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeDuration = duration.coerceAtLeast(1f)
    val fraction = (position / safeDuration).coerceIn(0f, 1f)
    var barWidthPx by remember { mutableIntStateOf(1) }
    val trackHeight by animateDpAsState(
        targetValue = if (isSeeking) 6.dp else 3.dp,
        animationSpec = tween(durationMillis = 120),
        label = "ShortTrackHeight",
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isSeeking) 12.dp else 0.dp,
        animationSpec = tween(durationMillis = 120),
        label = "ShortThumbSize",
    )

    Box(
        modifier = modifier
            .height(22.dp)
            .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(safeDuration) {
                detectTapGestures(
                    onPress = { offset ->
                        onSeekStart()
                        val target = (offset.x / barWidthPx).coerceIn(0f, 1f) * safeDuration
                        onSeekChange(target)
                        try {
                            tryAwaitRelease()
                        } finally {
                            onSeekEnd()
                        }
                    },
                )
            }
            .pointerInput(safeDuration) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onSeekStart()
                        val target = (offset.x / barWidthPx).coerceIn(0f, 1f) * safeDuration
                        onSeekChange(target)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val target = (change.position.x / barWidthPx).coerceIn(0f, 1f) * safeDuration
                        onSeekChange(target)
                    },
                    onDragEnd = { onSeekEnd() },
                    onDragCancel = { onSeekEnd() },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.28f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(Color.White),
            )
        }
        if (thumbSize > 0.dp) {
            Box(
                modifier = Modifier
                    .offset {
                        val x = (fraction * barWidthPx - thumbSize.toPx() / 2f)
                            .coerceIn(0f, (barWidthPx - thumbSize.toPx()).coerceAtLeast(0f))
                        IntOffset(x.toInt(), 0)
                    }
                    .size(thumbSize)
                    .background(Color.White, CircleShape),
            )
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
