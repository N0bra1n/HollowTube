package com.nobrain.hollowtube.ui.screens.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import android.view.LayoutInflater
import android.view.KeyEvent
import android.view.TextureView
import android.view.WindowManager
import androidx.compose.runtime.key
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.core.graphics.drawable.toBitmap
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import com.nobrain.hollowtube.data.innertube.SponsorSegment
import com.nobrain.hollowtube.data.innertube.VideoChapter
import com.nobrain.hollowtube.data.innertube.VideoComment
import com.nobrain.hollowtube.data.innertube.VideoEngagement
import com.nobrain.hollowtube.data.innertube.VideoPlaybackStreams
import com.nobrain.hollowtube.data.innertube.VideoItem
import com.nobrain.hollowtube.data.innertube.formatCompactCount
import com.nobrain.hollowtube.data.innertube.formatExactCount
import com.nobrain.hollowtube.data.auth.YouTubeSession
import com.nobrain.hollowtube.ui.components.YouTubeCommentsSheet
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class VideoSectionItem(
    val title: String,
    val startSeconds: Double,
    val endSeconds: Double?,
    val thumbnailUrl: String?,
    val isSponsor: Boolean,
)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnsafeOptInUsageError")
fun YouTubePlayerOverlay(
    video: VideoItem,
    relatedVideos: List<VideoItem>,
    isExpanded: Boolean,
    isInPipMode: Boolean = false,
    skipSponsorsAutomatically: Boolean = true,
    collapseProgress: Float,
    statusBarTopPadding: Dp,
    miniPlayerBottomOffset: Dp,
    activePlayer: ExoPlayer?,
    session: YouTubeSession?,
    onVideoClick: (VideoItem) -> Unit,
    onChannelClick: (String) -> Unit,
    onCollapse: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    onDragProgressChanged: (Float) -> Unit,
    onDragFinished: (Float) -> Unit,
    onPlayerReady: (VideoItem, ExoPlayer) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isFullscreen by remember(video.id) { mutableStateOf(false) }
    var showDescriptionSheet by remember(video.id) { mutableStateOf(false) }
    var showCommentsSheet by remember(video.id) { mutableStateOf(false) }
    var showSectionsSheet by remember(video.id) { mutableStateOf(false) }
    var showFullscreenSections by remember(video.id) { mutableStateOf(true) }
    var videoInfo by remember(video.id) { mutableStateOf<VideoPlaybackStreams?>(null) }
    var engagement by remember(video.id) { mutableStateOf(VideoEngagement()) }
    var sponsorSegments by remember(video.id) { mutableStateOf<List<SponsorSegment>>(emptyList()) }
    var comments by remember(video.id) { mutableStateOf<List<VideoComment>>(emptyList()) }
    var commentsContinuationToken by remember(video.id) { mutableStateOf<String?>(null) }
    var isLoadingComments by remember(video.id) { mutableStateOf(false) }
    var isLoadingMoreComments by remember(video.id) { mutableStateOf(false) }
    var videoAspectRatio by remember(video.id) { mutableFloatStateOf(16f / 9f) }
    var ambientBitmap by remember(video.id) { mutableStateOf<ImageBitmap?>(null) }
    var miniOffsetXPx by remember(video.id) { mutableFloatStateOf(0f) }
    var miniOffsetYPx by remember(video.id) { mutableFloatStateOf(0f) }
    var panelDragOffsetPx by remember(video.id) { mutableFloatStateOf(0f) }
    var isPanelDragging by remember(video.id) { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val latestRelatedVideos by rememberUpdatedState(relatedVideos)
    val latestOnVideoClick by rememberUpdatedState(onVideoClick)

    DisposableEffect(activePlayer, context) {
        val player = activePlayer
        if (player == null) {
            onDispose {}
        } else {
            val mediaSession = MediaSession.Builder(context, player)
                .setCallback(
                    object : MediaSession.Callback {
                        override fun onMediaButtonEvent(
                            session: MediaSession,
                            controllerInfo: MediaSession.ControllerInfo,
                            intent: Intent,
                        ): Boolean {
                            @Suppress("DEPRECATION")
                            val keyEvent = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                                ?: return false
                            when (keyEvent.keyCode) {
                                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                                KeyEvent.KEYCODE_HEADSETHOOK,
                                -> {
                                    if (keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) {
                                        if (player.isPlaying) player.pause() else player.play()
                                    }
                                    return true
                                }
                                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                    if (keyEvent.action == KeyEvent.ACTION_DOWN) player.play()
                                    return true
                                }
                                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                    if (keyEvent.action == KeyEvent.ACTION_DOWN) player.pause()
                                    return true
                                }
                                KeyEvent.KEYCODE_MEDIA_NEXT -> {
                                    if (
                                        keyEvent.action != KeyEvent.ACTION_DOWN ||
                                        keyEvent.repeatCount > 0
                                    ) {
                                        return true
                                    }
                                    val nextVideo = latestRelatedVideos.firstOrNull() ?: return false
                                    latestOnVideoClick(nextVideo)
                                    return true
                                }
                                else -> return false
                            }
                        }
                    },
                )
                .build()
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (
                        intent?.action == Intent.ACTION_SCREEN_OFF ||
                        intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY
                    ) {
                        player.pause()
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            onDispose {
                context.unregisterReceiver(receiver)
                mediaSession.release()
            }
        }
    }

    val likeCount = engagement.likeCount
    val sectionItems = remember(
        engagement.chapters,
        sponsorSegments,
        videoInfo?.durationSeconds,
    ) {
        val durationSeconds = videoInfo?.durationSeconds?.takeIf { it > 0L }
        val chapters = engagement.chapters
        buildList {
            chapters.forEachIndexed { index, chapter ->
                val endSeconds = chapters.getOrNull(index + 1)?.startSeconds
                    ?: durationSeconds
                add(
                    VideoSectionItem(
                        title = chapter.title,
                        startSeconds = chapter.startSeconds.toDouble(),
                        endSeconds = endSeconds?.toDouble(),
                        thumbnailUrl = chapter.thumbnailUrl ?: video.thumbnailUrl,
                        isSponsor = false,
                    ),
                )
            }
            sponsorSegments.forEach { segment ->
                add(
                    VideoSectionItem(
                        title = context.getString(R.string.video_sponsor_section),
                        startSeconds = segment.startSeconds,
                        endSeconds = segment.endSeconds,
                        thumbnailUrl = video.thumbnailUrl,
                        isSponsor = true,
                    ),
                )
            }
        }.sortedBy(VideoSectionItem::startSeconds)
    }

    LaunchedEffect(video.id, session) {
        isLoadingComments = true
        commentsContinuationToken = null
        val loaded = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchVideoEngagement(video.id, session).getOrNull()
        } ?: VideoEngagement()
        engagement = loaded
        if (loaded.comments.isNotEmpty()) {
            comments = loaded.comments
        }
        val token = loaded.commentsContinuationToken
        if (!loaded.commentsDisabled && !token.isNullOrBlank()) {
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
        isLoadingComments = false
    }

    LaunchedEffect(video.id) {
        sponsorSegments = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchSponsorSegments(video.id).getOrDefault(emptyList())
        }
    }

    LaunchedEffect(video.id, video.thumbnailUrl, context) {
        val extracted = withContext(Dispatchers.IO) {
            extractTopAmbientBitmap(context, video.thumbnailUrl)
        }
        if (extracted != null && ambientBitmap == null) {
            ambientBitmap = extracted
        }
    }

    LaunchedEffect(isExpanded) {
        if (!isExpanded && isFullscreen) {
            isFullscreen = false
        }
    }

    LaunchedEffect(isExpanded, isFullscreen) {
        if (!isExpanded || isFullscreen) {
            showSectionsSheet = false
            showDescriptionSheet = false
            panelDragOffsetPx = 0f
            isPanelDragging = false
        }
        if (!isFullscreen) {
            showFullscreenSections = true
        }
    }

    val isVerticalVideo = videoAspectRatio in 0.01f..0.95f
    DisposableEffect(isFullscreen, isExpanded, isVerticalVideo, context) {
        val activity = context.findActivity()
        val window = activity?.window
        if (activity != null && window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isExpanded && isFullscreen) {
                activity.requestedOrientation = if (isVerticalVideo) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null && window != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler(enabled = isExpanded) {
        when {
            isFullscreen -> isFullscreen = false
            showSectionsSheet -> showSectionsSheet = false
            showCommentsSheet -> showCommentsSheet = false
            showDescriptionSheet -> showDescriptionSheet = false
            else -> onCollapse()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val miniWidth = 260.dp
        val miniHeight = miniWidth * 9f / 16f

        val inFullscreen = isExpanded && isFullscreen
        val fillWholeWindow = inFullscreen || isInPipMode
        val fullscreenSectionPanelWidth =
            if (inFullscreen && screenWidth > screenHeight && showFullscreenSections && sectionItems.isNotEmpty()) {
            (screenWidth * 0.36f)
                .coerceAtMost(320.dp)
                .coerceAtLeast(220.dp)
                .coerceAtMost(screenWidth * 0.48f)
        } else {
            0.dp
        }
        val fullscreenVideoAreaWidth = (screenWidth - fullscreenSectionPanelWidth).coerceAtLeast(0.dp)
        val fullscreenVideoRatio = videoAspectRatio.takeIf { it > 0f } ?: (16f / 9f)
        val fullscreenVideoWidth = minOf(fullscreenVideoAreaWidth, screenHeight * fullscreenVideoRatio)
        val fullscreenVideoHeight = minOf(screenHeight, fullscreenVideoWidth / fullscreenVideoRatio)
        val fullscreenWithSections = inFullscreen && fullscreenSectionPanelWidth > 0.dp
        val isClassic16x9Device = (screenHeight / screenWidth) <= 1.82f
        val inlineAspectRatio = when {
            isClassic16x9Device -> 16f / 9f
            videoAspectRatio <= 1.15f -> videoAspectRatio.coerceAtLeast(9f / 16f)
            else -> 16f / 9f
        }
        val progress = collapseProgress.coerceIn(0f, 1f)
        val expandedVideoHeight = (screenWidth / inlineAspectRatio)
            .coerceAtMost((screenHeight - statusBarTopPadding - 96.dp).coerceAtLeast(miniHeight))
        val currentVideoWidth = when {
            fullscreenWithSections -> fullscreenVideoWidth
            fillWholeWindow -> screenWidth
            else -> lerp(screenWidth, miniWidth, progress)
        }
        val currentVideoHeight = when {
            fullscreenWithSections -> fullscreenVideoHeight
            fillWholeWindow -> screenHeight
            else -> lerp(expandedVideoHeight, miniHeight, progress)
        }
        val targetMiniX = (screenWidth - miniWidth - 16.dp).coerceAtLeast(0.dp)
        val targetMiniY = (screenHeight - miniPlayerBottomOffset - miniHeight).coerceAtLeast(0.dp)
        val currentVideoX = when {
            fullscreenWithSections -> (fullscreenVideoAreaWidth - currentVideoWidth) / 2
            fillWholeWindow -> 0.dp
            else -> lerp(0.dp, targetMiniX, progress)
        }
        val currentVideoY = when {
            fullscreenWithSections -> (screenHeight - currentVideoHeight) / 2
            fillWholeWindow -> 0.dp
            else -> lerp(statusBarTopPadding, targetMiniY, progress)
        }
        val currentCornerRadius = if (fillWholeWindow) 0.dp else lerp(0.dp, 16.dp, progress).coerceAtLeast(0.dp)
        val density = LocalDensity.current
        val minXOffsetPx = with(density) { (16.dp - targetMiniX).toPx() }.coerceAtMost(0f)
        val minYOffsetPx = with(density) { (statusBarTopPadding + 8.dp - targetMiniY).toPx() }.coerceAtMost(0f)
        val effectiveOffsetXPx = if (fillWholeWindow) 0f else miniOffsetXPx * progress
        val effectiveOffsetYPx = if (fillWholeWindow) 0f else miniOffsetYPx * progress

        val backgroundAlpha = if (fillWholeWindow) 1f else (1f - progress * 1.8f).coerceIn(0f, 1f)
        val detailsAlpha = if (fillWholeWindow) 0f else (1f - progress * 2.4f).coerceIn(0f, 1f)
        val fullControlsAlpha = when {
            isInPipMode -> 0f
            inFullscreen -> 1f
            else -> (1f - progress * 3.0f).coerceIn(0f, 1f)
        }
        val miniControlsAlpha = if (fillWholeWindow) 0f else ((progress - 0.65f) / 0.35f).coerceIn(0f, 1f)

        if (backgroundAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = backgroundAlpha }
                    .background(if (fillWholeWindow) Color.Black else MaterialTheme.colorScheme.background)
                    .then(
                        if (isExpanded) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                        } else {
                            Modifier
                        },
                    ),
            )
            if (!fillWholeWindow && statusBarTopPadding > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(statusBarTopPadding)
                        .graphicsLayer { alpha = backgroundAlpha }
                        .clipToBounds()
                        .background(Color.Black),
                ) {
                    ambientBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { scaleY = -1f }
                                .blur(20.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.52f),
                                        Color.Black.copy(alpha = 0.28f),
                                    ),
                                ),
                            ),
                    )
                }
            }
        }

        if (detailsAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = currentVideoY + currentVideoHeight)
                    .graphicsLayer {
                        alpha = detailsAlpha
                        translationY = progress * 96.dp.toPx()
                    },
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = miniPlayerBottomOffset),
                    userScrollEnabled = isExpanded && !showDescriptionSheet && !showCommentsSheet,
                ) {
                    item(key = "details") {
                        VideoDetails(
                            video = video,
                            likeCount = likeCount,
                            likeStatus = engagement.likeStatus,
                            isInitiallySubscribed = engagement.channelSubscribed,
                            isInitiallyNotificationsEnabled = engagement.channelNotificationsEnabled,
                            session = session,
                            onChannelClick = onChannelClick,
                            onExpandDetails = {
                                showSectionsSheet = false
                                panelDragOffsetPx = 0f
                                showDescriptionSheet = true
                            },
                        )
                    }
                    item(key = "comments") {
                        CommentsPreview(
                            commentCount = engagement.commentCount,
                            commentsDisabled = engagement.commentsDisabled,
                            isLoading = isLoadingComments,
                            topComment = comments.firstOrNull(),
                            onClick = {
                                if (!engagement.commentsDisabled) {
                                    showCommentsSheet = true
                                }
                            },
                        )
                    }
                    item(key = "related-title") {
                        Text(
                            text = stringResource(R.string.video_up_next),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 12.dp),
                        )
                    }
                    items(relatedVideos, key = { it.id }) { related ->
                        RelatedVideoCard(
                            video = related,
                            onClick = { onVideoClick(related) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showCommentsSheet && isExpanded && !inFullscreen,
                    enter = slideInVertically { it / 3 } + fadeIn(),
                    exit = slideOutVertically { it / 3 } + fadeOut(),
                ) {
                    YouTubeCommentsSheet(
                        commentCount = engagement.commentCount,
                        comments = comments,
                        isLoading = isLoadingComments,
                        isLoadingMore = isLoadingMoreComments,
                        hasMore = !commentsContinuationToken.isNullOrBlank(),
                        commentsDisabled = engagement.commentsDisabled,
                        session = session,
                        bottomPadding = miniPlayerBottomOffset,
                        onLoadMore = {
                            val nextToken = commentsContinuationToken
                            if (!nextToken.isNullOrBlank() && !isLoadingMoreComments) {
                                isLoadingMoreComments = true
                                coroutineScope.launch {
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
                        onClose = { showCommentsSheet = false },
                    )
                }
            }
        }

        val sectionSheetMaxHeight =
            (screenHeight - currentVideoY - currentVideoHeight).coerceAtLeast(0.dp)
        val maxPanelDragPx = with(LocalDensity.current) { sectionSheetMaxHeight.toPx() }
        val panelDismissThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }
        val panelDragTranslationPx by animateFloatAsState(
            targetValue = panelDragOffsetPx,
            animationSpec = tween(durationMillis = if (isPanelDragging) 1 else 180),
            label = "player-panel-drag",
        )
        fun beginPanelDrag() {
            panelDragOffsetPx = 0f
            isPanelDragging = true
        }
        fun dragPanelBy(delta: Float) {
            panelDragOffsetPx = (panelDragOffsetPx + delta).coerceIn(0f, maxPanelDragPx)
        }
        fun finishPanelDrag(onDismiss: () -> Unit) {
            isPanelDragging = false
            if (panelDragOffsetPx >= panelDismissThresholdPx) {
                onDismiss()
            }
            panelDragOffsetPx = 0f
        }
        fun cancelPanelDrag() {
            isPanelDragging = false
            panelDragOffsetPx = 0f
        }

        AnimatedVisibility(
            visible = showDescriptionSheet && isExpanded && !inFullscreen,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .offset(y = currentVideoY + currentVideoHeight)
                .fillMaxWidth()
                .height(sectionSheetMaxHeight)
                .graphicsLayer { translationY = panelDragTranslationPx }
                .zIndex(3f),
        ) {
            VideoDescriptionPanel(
                video = video,
                videoInfo = videoInfo,
                likeCount = likeCount,
                bottomPadding = miniPlayerBottomOffset,
                onClose = { showDescriptionSheet = false },
                onDragStart = ::beginPanelDrag,
                onDrag = ::dragPanelBy,
                onDragEnd = { finishPanelDrag { showDescriptionSheet = false } },
                onDragCancel = ::cancelPanelDrag,
            )
        }

        AnimatedVisibility(
            visible = showSectionsSheet && isExpanded && !inFullscreen,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .offset(y = currentVideoY + currentVideoHeight)
                .fillMaxWidth()
                .height(sectionSheetMaxHeight)
                .graphicsLayer { translationY = panelDragTranslationPx }
                .zIndex(3f),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 8.dp,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    PlayerPanelDragHandle(
                        onDragStart = ::beginPanelDrag,
                        onDrag = ::dragPanelBy,
                        onDragEnd = { finishPanelDrag { showSectionsSheet = false } },
                        onDragCancel = ::cancelPanelDrag,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 2.dp, bottom = 2.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.video_sections_title),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = { showSectionsSheet = false },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(
                            items = sectionItems,
                            key = { "section-${it.isSponsor}-${it.startSeconds}" },
                        ) { section ->
                            VideoSectionRow(
                                section = section,
                                onClick = {
                                    val targetSeconds = if (section.isSponsor) {
                                        section.endSeconds ?: section.startSeconds
                                    } else {
                                        section.startSeconds
                                    }
                                    activePlayer?.seekTo((targetSeconds * 1_000).toLong())
                                    showSectionsSheet = false
                                },
                            )
                        }
                    }
                }
            }
        }

        if (fullscreenWithSections) {
            Box(
                modifier = Modifier
                    .offset(x = fullscreenVideoAreaWidth)
                    .width(fullscreenSectionPanelWidth)
                    .height(screenHeight)
                    .background(MaterialTheme.colorScheme.surface)
                    .zIndex(1f),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.video_sections_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = { showFullscreenSections = false },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(
                            items = sectionItems,
                            key = { "fullscreen-section-${it.isSponsor}-${it.startSeconds}" },
                        ) { section ->
                            VideoSectionRow(
                                section = section,
                                onClick = {
                                    val targetSeconds = if (section.isSponsor) {
                                        section.endSeconds ?: section.startSeconds
                                    } else {
                                        section.startSeconds
                                    }
                                    activePlayer?.seekTo((targetSeconds * 1_000).toLong())
                                },
                            )
                        }
                    }
                }
            }
        }

        val playerShape = RoundedCornerShape(currentCornerRadius)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (currentVideoX.toPx() + effectiveOffsetXPx).roundToInt(),
                        (currentVideoY.toPx() + effectiveOffsetYPx).roundToInt(),
                    )
                }
                .size(width = currentVideoWidth, height = currentVideoHeight)
                .shadow(
                    elevation = if (fillWholeWindow) 0.dp else lerp(0.dp, 10.dp, progress).coerceAtLeast(0.dp),
                    shape = playerShape,
                )
                .clip(playerShape)
                .then(
                    if (!isExpanded && !isInPipMode) {
                        Modifier.pointerInput(video.id, minXOffsetPx, minYOffsetPx) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                miniOffsetXPx = (miniOffsetXPx + dragAmount.x).coerceIn(minXOffsetPx, 0f)
                                miniOffsetYPx = (miniOffsetYPx + dragAmount.y).coerceIn(minYOffsetPx, 0f)
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            YouTubePlayerSurface(
                video = video,
                session = session,
                chapters = engagement.chapters,
                sponsorSegments = sponsorSegments,
                skipSponsorsAutomatically = skipSponsorsAutomatically,
                activePlayer = activePlayer,
                isExpanded = isExpanded && !isInPipMode,
                isFullscreen = inFullscreen,
                fullControlsAlpha = fullControlsAlpha,
                miniControlsAlpha = miniControlsAlpha,
                onBackClick = {
                    if (isFullscreen) isFullscreen = false else onCollapse()
                },
                onToggleFullscreen = { isFullscreen = !isFullscreen },
                onExpandClick = onExpand,
                onCloseClick = onClose,
                onDragProgressChanged = onDragProgressChanged,
                onDragFinished = onDragFinished,
                onAmbientBitmapUpdated = { ambientBitmap = it },
                onStreamsLoaded = { videoInfo = it },
                onVideoAspectRatioChanged = { ratio -> videoAspectRatio = ratio },
                onOpenSections = {
                    if (inFullscreen) {
                        showFullscreenSections = true
                    } else {
                        showDescriptionSheet = false
                        panelDragOffsetPx = 0f
                        showSectionsSheet = true
                    }
                },
                onPlayerReady = onPlayerReady,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private suspend fun extractTopAmbientBitmap(
    context: Context,
    thumbnailUrl: String,
): ImageBitmap? = runCatching {
    if (thumbnailUrl.isBlank()) return null
    val loader = ImageLoader(context)
    val request = ImageRequest.Builder(context)
        .data(thumbnailUrl)
        .allowHardware(false)
        .size(24, 14)
        .build()
    val result = loader.execute(request) as? SuccessResult ?: return null
    val bitmap = result.drawable.toBitmap()
    val cropHeight = (bitmap.height / 3).coerceAtLeast(1)
    android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, cropHeight).asImageBitmap()
}.getOrNull()

@Composable
private fun FrostedPlayerControlButton(
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    content: @Composable () -> Unit,
) {
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val glassStyle = HazeStyle(
        backgroundColor = surfaceHigh,
        tint = HazeTint(surfaceHigh.copy(alpha = 0.45f)),
        blurRadius = 24.dp,
        noiseFactor = 0.08f,
        fallbackTint = HazeTint(surfaceHigh.copy(alpha = 0.68f)),
    )
    val glassBorder = BorderStroke(
        width = 0.75.dp,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.06f),
            ),
        ),
    )

    Surface(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .hazeEffect(state = hazeState, style = glassStyle)
            .clickable(role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = Color.White,
        border = glassBorder,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun VideoDetails(
    video: VideoItem,
    likeCount: String?,
    likeStatus: String?,
    isInitiallySubscribed: Boolean?,
    isInitiallyNotificationsEnabled: Boolean?,
    session: YouTubeSession?,
    onChannelClick: (String) -> Unit,
    onExpandDetails: () -> Unit,
) {
    var isSubscribed by remember(video.id) { mutableStateOf(false) }
    var reaction by remember(video.id) { mutableIntStateOf(0) }
    var isUpdatingReaction by remember(video.id) { mutableStateOf(false) }
    var isUpdatingSubscription by remember(video.id) { mutableStateOf(false) }
    var notificationsEnabled by remember(video.id) { mutableStateOf(false) }
    var isUpdatingNotifications by remember(video.id) { mutableStateOf(false) }
    var titleHasOverflow by remember(video.id) { mutableStateOf(false) }
    var metaHasOverflow by remember(video.id) { mutableStateOf(false) }
    val bgColor = MaterialTheme.colorScheme.background
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(video.id, likeStatus, isInitiallySubscribed, isInitiallyNotificationsEnabled) {
        reaction = when (likeStatus) {
            "LIKE" -> 1
            "DISLIKE" -> -1
            else -> 0
        }
        isSubscribed = isInitiallySubscribed == true
        notificationsEnabled = isSubscribed && (isInitiallyNotificationsEnabled ?: true)
    }

    fun submitReaction(nextReaction: Int) {
        val activeSession = session
        if (activeSession == null) {
            Toast.makeText(context, R.string.action_requires_sign_in, Toast.LENGTH_SHORT).show()
            return
        }
        val previousReaction = reaction
        reaction = nextReaction
        isUpdatingReaction = true
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                InnerTubeClient.setVideoReaction(video.id, nextReaction, activeSession)
            }
            if (result.isFailure) {
                reaction = previousReaction
                Toast.makeText(context, R.string.video_action_failed, Toast.LENGTH_SHORT).show()
            }
            isUpdatingReaction = false
        }
    }

    fun toggleSubscription() {
        val activeSession = session
        val channelId = video.channelId
        if (activeSession == null) {
            Toast.makeText(context, R.string.action_requires_sign_in, Toast.LENGTH_SHORT).show()
            return
        }
        if (channelId.isNullOrBlank()) return
        val wasSubscribed = isSubscribed
        val nextSubscription = !wasSubscribed
        isSubscribed = nextSubscription
        isUpdatingSubscription = true
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                InnerTubeClient.setChannelSubscription(channelId, nextSubscription, activeSession)
            }
            if (result.isFailure) {
                isSubscribed = wasSubscribed
                Toast.makeText(context, R.string.video_action_failed, Toast.LENGTH_SHORT).show()
            } else {
                notificationsEnabled = nextSubscription
            }
            isUpdatingSubscription = false
        }
    }

    fun toggleNotifications() {
        val activeSession = session
        val channelId = video.channelId
        if (activeSession == null) {
            Toast.makeText(context, R.string.action_requires_sign_in, Toast.LENGTH_SHORT).show()
            return
        }
        if (channelId.isNullOrBlank()) return
        val wasEnabled = notificationsEnabled
        val nextEnabled = !wasEnabled
        notificationsEnabled = nextEnabled
        isUpdatingNotifications = true
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                InnerTubeClient.setChannelNotificationPreference(channelId, nextEnabled, activeSession)
            }
            if (result.isFailure) {
                notificationsEnabled = wasEnabled
                Toast.makeText(context, R.string.video_action_failed, Toast.LENGTH_SHORT).show()
            }
            isUpdatingNotifications = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onExpandDetails),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Clip,
                    onTextLayout = { titleHasOverflow = it.hasVisualOverflow },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (titleHasOverflow) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .width(56.dp)
                            .height(30.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        bgColor.copy(alpha = 0.8f),
                                        bgColor,
                                    ),
                                ),
                            ),
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = listOfNotNull(video.channelName, video.metadataText)
                        .filter(String::isNotBlank)
                        .joinToString("  •  "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    onTextLayout = { metaHasOverflow = it.hasVisualOverflow },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (metaHasOverflow) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(56.dp)
                            .height(22.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        bgColor.copy(alpha = 0.8f),
                                        bgColor,
                                    ),
                                ),
                            ),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = video.channelId != null) {
                        video.channelId?.let(onChannelClick)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChannelAvatar(video = video, size = 38.dp)
            }
            if (isSubscribed) {
                Surface(
                    onClick = ::toggleNotifications,
                    enabled = video.channelId != null && !isUpdatingNotifications,
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (notificationsEnabled) {
                                Icons.Rounded.Notifications
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = stringResource(
                                if (notificationsEnabled) {
                                    R.string.video_notifications_enabled
                                } else {
                                    R.string.video_notifications_disabled
                                },
                            ),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                Surface(
                    onClick = ::toggleSubscription,
                    enabled = video.channelId != null && !isUpdatingSubscription,
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = stringResource(R.string.video_subscribe),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val baseLikeNumeric = likeCount?.toLongOrNull()
                val likeCountLabel = when {
                    baseLikeNumeric != null && reaction == 1 -> formatCompactCount((baseLikeNumeric + 1).toString())
                    else -> formatCompactCount(likeCount)
                }
                ReactionButton(
                    selected = reaction == 1,
                    isStart = true,
                    contentDescription = stringResource(R.string.video_like),
                    icon = if (reaction == 1) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                    label = likeCountLabel,
                    enabled = !isUpdatingReaction,
                    onClick = { submitReaction(if (reaction == 1) 0 else 1) },
                )
                ReactionButton(
                    selected = reaction == -1,
                    isStart = false,
                    contentDescription = stringResource(R.string.video_dislike),
                    icon = if (reaction == -1) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                    enabled = !isUpdatingReaction,
                    onClick = { submitReaction(if (reaction == -1) 0 else -1) },
                )
            }
            Surface(
                onClick = {},
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.video_more),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReactionButton(
    selected: Boolean,
    isStart: Boolean,
    contentDescription: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val innerCorner by animateDpAsState(
        targetValue = if (selected) 19.dp else 6.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "ReactionInnerCorner",
    )
    val shape = if (isStart) {
        RoundedCornerShape(
            topStart = 19.dp,
            bottomStart = 19.dp,
            topEnd = innerCorner,
            bottomEnd = innerCorner,
        )
    } else {
        RoundedCornerShape(
            topStart = innerCorner,
            bottomStart = innerCorner,
            topEnd = 19.dp,
            bottomEnd = 19.dp,
        )
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .widthIn(min = 42.dp)
            .height(38.dp),
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
        else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (label != null) 12.dp else 0.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp),
            )
            if (!label.isNullOrBlank()) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun VideoSectionRow(
    section: VideoSectionItem,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = section.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(112.dp)
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.small),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (section.isSponsor) Color(0xFFFFB74D)
                    else MaterialTheme.colorScheme.onSurface,
                )
                val timeRange = section.endSeconds
                    ?.takeIf { it > section.startSeconds }
                    ?.let { "${formatTime(section.startSeconds.toFloat())} – ${formatTime(it.toFloat())}" }
                    ?: formatTime(section.startSeconds.toFloat())
                Text(
                    text = timeRange,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlayerPanelDragHandle(
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { currentOnDragStart() },
                    onVerticalDrag = { change, dragAmount ->
                        currentOnDrag(dragAmount)
                        change.consume()
                    },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragCancel() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun VideoDescriptionPanel(
    video: VideoItem,
    videoInfo: VideoPlaybackStreams?,
    likeCount: String?,
    bottomPadding: Dp,
    onClose: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 8.dp,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 0.dp,
                bottom = bottomPadding + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "handle") {
                PlayerPanelDragHandle(
                    onDragStart = onDragStart,
                    onDrag = onDrag,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                )
            }
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_back),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            item(key = "channel") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ChannelAvatar(video = video, size = 32.dp)
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            val formattedViews = formatExactCount(videoInfo?.viewCount)
            val compactViews = formatCompactCount(videoInfo?.viewCount)
            val formattedLikes = formatExactCount(likeCount)
            val compactLikes = formatCompactCount(likeCount)
            if (compactLikes != null || compactViews != null || videoInfo?.publishDate != null) {
                item(key = "stats") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        if (compactLikes != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = compactLikes,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Подобається",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (compactViews != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = compactViews,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Перегляди",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        videoInfo?.publishDate?.let { date ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = date,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Дата",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            item(key = "description") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = videoInfo?.description
                            ?: video.metadataText
                            ?: "Опис відео завантажується...",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
            if (formattedViews != null || formattedLikes != null || videoInfo?.publishDate != null) {
                item(key = "info-section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Інформація про відео",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        videoInfo?.publishDate?.let { date ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Дата",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = date,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (formattedViews != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Перегляди",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formattedViews,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (formattedLikes != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ThumbUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Подобається",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formattedLikes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentsPreview(
    commentCount: String?,
    commentsDisabled: Boolean,
    isLoading: Boolean,
    topComment: VideoComment?,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = !commentsDisabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.video_comments),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                val formattedCount = formatCompactCount(commentCount)
                if (!commentsDisabled && !formattedCount.isNullOrBlank()) {
                    Text(
                        text = formattedCount,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when {
                commentsDisabled -> Text(
                    text = "Коментарі до цього відео вимкнено.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                topComment != null -> Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    if (!topComment.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = topComment.avatarUrl,
                            contentDescription = topComment.author,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(26.dp).clip(CircleShape),
                        )
                    }
                    Text(
                        text = topComment.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                isLoading -> Text(
                    text = "Завантаження коментарів...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> Text(
                    text = "Поки що немає коментарів.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VideoCommentsPanel(
    commentCount: String?,
    comments: List<VideoComment>,
    isLoading: Boolean,
    commentsDisabled: Boolean,
    bottomPadding: Dp,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = bottomPadding + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "comments-header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.video_comments),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    formatCompactCount(commentCount)?.let { count ->
                        Text(
                            text = count,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_back),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            when {
                commentsDisabled -> item(key = "comments-disabled") {
                    Text(
                        text = "Коментарі до цього відео вимкнено.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                isLoading && comments.isEmpty() -> item(key = "comments-loading") {
                    Text(
                        text = "Завантаження коментарів...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                comments.isEmpty() -> item(key = "comments-empty") {
                    Text(
                        text = "Поки що немає коментарів.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> items(comments) { comment ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        if (!comment.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = comment.avatarUrl,
                                contentDescription = comment.author,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(32.dp).clip(CircleShape),
                            )
                        } else {
                            Surface(
                                modifier = Modifier.size(32.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = comment.author.firstOrNull()?.uppercase() ?: "?",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val headerMeta = listOfNotNull(
                                comment.author.takeIf { it.isNotBlank() },
                                comment.publishedTime,
                            ).joinToString(" • ")
                            if (headerMeta.isNotBlank()) {
                                Text(
                                    text = headerMeta,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = comment.text,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            comment.likeCount?.let { likes ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ThumbUp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = likes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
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
private fun RelatedVideoCard(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
            if (!video.durationText.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        video.durationText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            ChannelAvatar(video, 36.dp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    video.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(video.channelName, video.metadataText)
                        .filter(String::isNotBlank)
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ChannelAvatar(video: VideoItem, size: Dp) {
    if (video.channelAvatarUrl.isNullOrBlank()) {
        Surface(
            modifier = Modifier.size(size),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(video.channelName.firstOrNull()?.uppercase() ?: "Y")
            }
        }
    } else {
        AsyncImage(
            model = video.channelAvatarUrl,
            contentDescription = video.channelName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YouTubePlayerSurface(
    video: VideoItem,
    session: YouTubeSession?,
    chapters: List<VideoChapter>,
    sponsorSegments: List<SponsorSegment>,
    skipSponsorsAutomatically: Boolean,
    activePlayer: ExoPlayer?,
    isExpanded: Boolean,
    isFullscreen: Boolean,
    fullControlsAlpha: Float,
    miniControlsAlpha: Float,
    onBackClick: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onExpandClick: () -> Unit,
    onCloseClick: () -> Unit,
    onDragProgressChanged: (Float) -> Unit,
    onDragFinished: (Float) -> Unit,
    onAmbientBitmapUpdated: (ImageBitmap) -> Unit,
    onStreamsLoaded: (VideoPlaybackStreams) -> Unit,
    onVideoAspectRatioChanged: (Float) -> Unit,
    onOpenSections: () -> Unit,
    onPlayerReady: (VideoItem, ExoPlayer) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerId = video.id.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }
    var streams by remember(video.id) { mutableStateOf<VideoPlaybackStreams?>(null) }
    var isLoading by remember(video.id) { mutableStateOf(true) }
    var loadError by remember(video.id) { mutableStateOf<String?>(null) }
    var retry by remember(video.id) { mutableIntStateOf(0) }
    var playerError by remember(video.id) { mutableStateOf<String?>(null) }
    var isPlaying by remember(video.id) { mutableStateOf(false) }
    var isBuffering by remember(video.id) { mutableStateOf(true) }
    var currentPosition by remember(video.id) { mutableFloatStateOf(0f) }
    var bufferedPosition by remember(video.id) { mutableFloatStateOf(0f) }
    var duration by remember(video.id) { mutableFloatStateOf(1f) }
    var isSeeking by remember(video.id) { mutableStateOf(false) }
    var autoRecoveryCount by remember(video.id) { mutableIntStateOf(0) }
    var showControls by remember(video.id) { mutableStateOf(true) }
    var showPlayerSettings by remember(video.id) { mutableStateOf(false) }
    var settingsPage by remember(video.id) { mutableStateOf("main") }
    var isPlayerLocked by remember(video.id) { mutableStateOf(false) }
    var isLoopEnabled by remember(video.id) { mutableStateOf(false) }
    var playbackSpeed by remember(video.id) { mutableFloatStateOf(1f) }
    var selectedQualityUrl by remember(video.id) { mutableStateOf<String?>(null) }
    var selectedAudioUrl by remember(video.id) { mutableStateOf<String?>(null) }
    var selectedCaptionUrl by remember(video.id) { mutableStateOf<String?>(null) }
    var playerInstanceKey by remember(video.id) { mutableIntStateOf(0) }
    var pendingResumePositionMs by remember(video.id) { mutableStateOf(0L) }
    var useProgressiveFallback by remember(video.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val playerHazeState = rememberHazeState()
    val collapseRangePx = with(LocalDensity.current) { 320.dp.toPx() }
    var playerViewRef by remember(video.id) { mutableStateOf<PlayerView?>(null) }
    val activeSponsorSegment = sponsorSegments.firstOrNull {
        currentPosition.toDouble() >= it.startSeconds &&
            currentPosition.toDouble() < it.endSeconds
    }
    val currentSectionTitle = when {
        activeSponsorSegment != null -> stringResource(R.string.video_sponsor_section)
        else -> chapters.lastOrNull {
            it.startSeconds.toDouble() <= currentPosition.toDouble()
        }?.title
    }

    LaunchedEffect(video.id, retry, playerInstanceKey, activePlayer, useProgressiveFallback) {
        if (activePlayer != null && playerInstanceKey == 0) {
            isLoading = false
            loadError = null
        }
        if (streams == null) {
            isLoading = true
            loadError = null
            val result = withContext(Dispatchers.IO) {
                if (useProgressiveFallback) {
                    if (autoRecoveryCount <= 1) {
                        Log.i("VideoPlayerScreen", "Trying IOS adaptive HD fallback after HTTP 403")
                        InnerTubeClient.fetchVideoPlaybackStreams(
                            videoId = video.id,
                            forceIosClient = true,
                            session = session,
                        ).recoverCatching {
                            InnerTubeClient.fetchVideoPlaybackStreams(
                                videoId = video.id,
                                forceIosProducerClient = true,
                                session = session,
                            ).getOrThrow()
                        }
                    } else {
                        Log.i("VideoPlayerScreen", "Requesting tokenless progressive fallback")
                        InnerTubeClient.fetchVideoPlaybackStreams(
                            videoId = video.id,
                            forceIosProducerClient = true,
                            session = session,
                        )
                    }
                } else {
                    InnerTubeClient.fetchVideoPlaybackStreams(
                        videoId = video.id,
                        session = session,
                    )
                }
            }
            result.fold(
                onSuccess = {
                    val supportsHdr = isDisplayHdrSupported(context)
                    val initialVideoUrl = if (supportsHdr) {
                        it.qualities.firstOrNull { q -> q.isHdr && q.height <= 1080 }?.url
                            ?: it.qualities.firstOrNull { q -> q.isHdr }?.url
                            ?: it.videoUrl
                    } else {
                        it.videoUrl
                    }
                    streams = it
                    selectedAudioUrl = it.audioUrl
                    selectedQualityUrl = initialVideoUrl
                    if (it.isMuxedProgressive) {
                        Log.i("VideoPlayerScreen", "Using tokenless progressive fallback after HTTP 403")
                    }
                    onStreamsLoaded(it)
                },
                onFailure = {
                    loadError = it.message ?: "Unknown error"
                    if (useProgressiveFallback) {
                        Log.e("VideoPlayerScreen", "Tokenless progressive fallback request failed", it)
                    }
                },
            )
            isLoading = false
        }
    }

    val reusablePlayer = if (playerInstanceKey == 0) activePlayer else null
    val player = remember(
        video.id,
        streams,
        context,
        reusablePlayer,
        playerInstanceKey,
        selectedQualityUrl,
        selectedAudioUrl,
        selectedCaptionUrl,
    ) {
        reusablePlayer ?: streams?.let {
            createVideoPlayer(
                context = context,
                streams = it,
                videoId = video.id,
                onHttp403 = {
                    Handler(Looper.getMainLooper()).post {
                        if (autoRecoveryCount == 0) {
                            Log.w(
                                "VideoPlayerScreen",
                                "Adaptive stream returned HTTP 403; refreshing stream URLs",
                            )
                            autoRecoveryCount++
                            pendingResumePositionMs =
                                (currentPosition * 1_000).toLong().coerceAtLeast(0L)
                            streams = null
                            playerInstanceKey++
                            playerError = null
                        } else if (!useProgressiveFallback) {
                            Log.w(
                                "VideoPlayerScreen",
                                "Adaptive stream returned HTTP 403; retrying with fallback client",
                            )
                            useProgressiveFallback = true
                            pendingResumePositionMs =
                                (currentPosition * 1_000).toLong().coerceAtLeast(0L)
                            streams = null
                            playerInstanceKey++
                            playerError = null
                        }
                    }
                },
                videoUrl = selectedQualityUrl ?: it.videoUrl,
                audioUrl = selectedAudioUrl ?: it.audioUrl,
                captionUrl = selectedCaptionUrl,
                startPositionMs = pendingResumePositionMs,
            )
        }
    }
    DisposableEffect(player) {
        val activePlayer = player
        if (activePlayer == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    Log.e("VideoPlayerScreen", "Playback error", error)
                    if (streams?.isMuxedProgressive == true) {
                        playerError = error.message ?: "Progressive playback failed"
                        return
                    }
                    if (error.hasHttpStatus(403)) {
                        if (autoRecoveryCount == 0) {
                            autoRecoveryCount++
                            pendingResumePositionMs = activePlayer.currentPosition.coerceAtLeast(0L)
                            streams = null
                            playerInstanceKey++
                            playerError = null
                            return
                        }
                        if (!useProgressiveFallback) {
                            Log.w(
                                "VideoPlayerScreen",
                                "Adaptive stream returned HTTP 403; retrying with fallback client",
                            )
                            useProgressiveFallback = true
                            pendingResumePositionMs = activePlayer.currentPosition.coerceAtLeast(0L)
                            streams = null
                            playerInstanceKey++
                            playerError = null
                            return
                        }
                    }
                    if (autoRecoveryCount < 2) {
                        autoRecoveryCount++
                        playerError = null
                        pendingResumePositionMs = activePlayer.currentPosition.coerceAtLeast(0L)
                        streams = null
                        playerInstanceKey++
                    } else {
                        playerError = error.message ?: "Playback failed"
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        playerError = null
                        autoRecoveryCount = 0
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height
                        if (ratio > 0f && ratio.isFinite()) {
                            onVideoAspectRatioChanged(ratio)
                        }
                    }
                }
            }
            val currentSize = activePlayer.videoSize
            if (currentSize.width > 0 && currentSize.height > 0) {
                val ratio = (currentSize.width * currentSize.pixelWidthHeightRatio) / currentSize.height
                if (ratio > 0f && ratio.isFinite()) {
                    onVideoAspectRatioChanged(ratio)
                }
            }
            activePlayer.addListener(listener)
            onPlayerReady(video, activePlayer)
            onDispose {
                activePlayer.removeListener(listener)
            }
        }
    }
    DisposableEffect(player, streams?.loudnessDb) {
        val activePlayer = player
        if (activePlayer == null) {
            onDispose { }
        } else {
            val targetGainMb = computeLoudnessGainMb(streams?.loudnessDb)
            val enhancer = if (targetGainMb > 0) {
                runCatching {
                    LoudnessEnhancer(activePlayer.audioSessionId).apply {
                        setTargetGain(targetGainMb)
                        enabled = true
                    }
                }.getOrNull()
            } else {
                null
            }
            onDispose {
                runCatching { enhancer?.release() }
            }
        }
    }
    LaunchedEffect(player, sponsorSegments, skipSponsorsAutomatically) {
        val activePlayer = player ?: return@LaunchedEffect
        while (true) {
            if (!isSeeking) {
                currentPosition = activePlayer.currentPosition.coerceAtLeast(0L) / 1000f
            }
            if (skipSponsorsAutomatically && activePlayer.isPlaying) {
                val playingPosition = activePlayer.currentPosition.coerceAtLeast(0L) / 1000.0
                sponsorSegments.firstOrNull {
                    playingPosition >= it.startSeconds && playingPosition < it.endSeconds
                }?.let { segment ->
                    activePlayer.seekTo((segment.endSeconds * 1_000.0).toLong())
                    currentPosition = segment.endSeconds.toFloat()
                }
            }
            bufferedPosition = activePlayer.bufferedPosition.coerceAtLeast(0L) / 1000f
            duration = activePlayer.duration
                .takeIf { it > 0L }
                ?.div(1000f)
                ?: 1f
            isPlaying = activePlayer.isPlaying
            val textureView = playerViewRef?.videoSurfaceView as? TextureView
            if (isExpanded && !isFullscreen && textureView != null && textureView.isAvailable) {
                runCatching {
                    val frameSample = textureView.getBitmap(24, 14)
                    if (frameSample != null) {
                        val cropHeight = (frameSample.height / 3).coerceAtLeast(1)
                        val topStrip = android.graphics.Bitmap.createBitmap(
                            frameSample,
                            0,
                            0,
                            frameSample.width,
                            cropHeight,
                        )
                        frameSample.recycle()
                        onAmbientBitmapUpdated(topStrip.asImageBitmap())
                    }
                }
            }
            delay(300)
        }
    }
    LaunchedEffect(isPlaying, showControls) {
        if (isPlaying && showControls) {
            delay(3_000)
            showControls = false
        }
    }
    LaunchedEffect(playbackSpeed, player) {
        player?.setPlaybackSpeed(playbackSpeed)
    }
    LaunchedEffect(isLoopEnabled, player) {
        player?.repeatMode = if (isLoopEnabled) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
    }

    Box(
        modifier = modifier
            .then(
                if (isExpanded) {
                    Modifier.pointerInput(video.id, isExpanded, isFullscreen) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val velocityTracker = VelocityTracker().apply {
                                addPosition(down.uptimeMillis, down.position)
                            }
                            var totalDownDistance = 0f
                            var dragDistance = 0f
                            var isDragging = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val deltaY = change.position.y - change.previousPosition.y

                                if (!isDragging) {
                                    totalDownDistance += deltaY
                                    if (totalDownDistance < -viewConfiguration.touchSlop) break
                                    if (totalDownDistance > viewConfiguration.touchSlop) {
                                        isDragging = true
                                        dragDistance = totalDownDistance - viewConfiguration.touchSlop
                                        if (!isFullscreen) {
                                            onDragProgressChanged((dragDistance / collapseRangePx).coerceIn(0f, 1f))
                                        }
                                        change.consume()
                                    }
                                } else {
                                    dragDistance = (dragDistance + deltaY).coerceAtLeast(0f)
                                    if (!isFullscreen) {
                                        onDragProgressChanged((dragDistance / collapseRangePx).coerceIn(0f, 1f))
                                    }
                                    change.consume()
                                }

                                if (!change.pressed) {
                                    if (isDragging) {
                                        val velocityY = velocityTracker.calculateVelocity().y
                                        if (isFullscreen) {
                                            if (dragDistance >= collapseRangePx * 0.22f || velocityY >= 1_000f) {
                                                onToggleFullscreen()
                                            }
                                        } else {
                                            onDragFinished(velocityY)
                                        }
                                    }
                                    break
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                },
            )
            .background(Color.Black),
    ) {
        if (playerId == null) {
            Text(
                stringResource(R.string.video_invalid_id),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(playerHazeState),
            ) {
                if (player != null) {
                    val isCurrentQualityHdr = streams?.qualities
                        ?.firstOrNull { it.url == (selectedQualityUrl ?: streams?.videoUrl) }
                        ?.isHdr == true
                    val surfaceLayout = if (isCurrentQualityHdr) {
                        R.layout.video_player_hdr_surface
                    } else {
                        R.layout.video_player_surface
                    }
                    key(isCurrentQualityHdr) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { viewContext ->
                                (LayoutInflater.from(viewContext)
                                    .inflate(surfaceLayout, null, false) as PlayerView).apply {
                                    useController = false
                                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                                    this.player = player
                                    playerViewRef = this
                                }
                            },
                            update = {
                                it.player = player
                                playerViewRef = it
                            },
                            onRelease = {
                                it.player = null
                                if (playerViewRef === it) playerViewRef = null
                            },
                        )
                    }
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            isLoading -> Text(
                                stringResource(R.string.video_loading),
                                color = Color.White,
                            )
                            loadError != null -> Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    stringResource(R.string.video_playback_error, loadError.orEmpty()),
                                    color = Color.White,
                                )
                                Button(onClick = {
                                    useProgressiveFallback = false
                                    autoRecoveryCount = 0
                                    loadError = null
                                    retry++
                                }) {
                                    Text(stringResource(R.string.action_retry))
                                }
                            }
                        }
                    }
                }
            }

            playerError?.let { error ->
                Text(
                    text = stringResource(R.string.video_playback_error, error),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center).padding(20.dp),
                )
            }
            if (isBuffering && player != null && playerError == null) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).size(36.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            AnimatedVisibility(
                visible = showControls && fullControlsAlpha > 0.01f,
                enter = fadeIn() + scaleIn(initialScale = 0.96f),
                exit = fadeOut() + scaleOut(targetScale = 0.96f),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .graphicsLayer { alpha = fullControlsAlpha },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.08f))
                        .clickable { showControls = !showControls },
                ) {
                    FrostedPlayerControlButton(
                        hazeState = playerHazeState,
                        onClick = onBackClick,
                        size = 40.dp,
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    FrostedPlayerControlButton(
                        hazeState = playerHazeState,
                        onClick = { showPlayerSettings = true },
                        size = 40.dp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Налаштування відео",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (!skipSponsorsAutomatically && activeSponsorSegment != null) {
                        Button(
                            onClick = {
                                player?.seekTo((activeSponsorSegment.endSeconds * 1_000.0).toLong())
                                showControls = true
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 62.dp),
                        ) {
                            Text(stringResource(R.string.video_skip_sponsor))
                        }
                    }
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FrostedPlayerControlButton(
                            hazeState = playerHazeState,
                            onClick = {
                                player?.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                            },
                            size = 48.dp,
                        ) {
                            Icon(
                                Icons.Rounded.Replay10,
                                contentDescription = stringResource(R.string.video_rewind),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        FrostedPlayerControlButton(
                            hazeState = playerHazeState,
                            onClick = {
                                if (player?.isPlaying == true) player.pause() else player?.play()
                                showControls = true
                            },
                            size = 64.dp,
                        ) {
                            AnimatedContent(
                                targetState = isPlaying,
                                transitionSpec = {
                                    (fadeIn() + scaleIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))) togetherWith
                                        (fadeOut() + scaleOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                                },
                                label = "play-pause",
                            ) { playing ->
                                Icon(
                                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(
                                        if (playing) R.string.video_pause else R.string.video_play,
                                    ),
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                        FrostedPlayerControlButton(
                            hazeState = playerHazeState,
                            onClick = {
                                player?.seekTo(
                                    (player.currentPosition + 10_000L)
                                        .coerceAtMost(player.duration.coerceAtLeast(0L)),
                                )
                            },
                            size = 48.dp,
                        ) {
                            Icon(
                                Icons.Rounded.Forward10,
                                contentDescription = stringResource(R.string.video_forward),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    if (!currentSectionTitle.isNullOrBlank()) {
                        Surface(
                            onClick = onOpenSections,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 12.dp, bottom = 38.dp)
                                .widthIn(max = 300.dp),
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.48f),
                        ) {
                            Text(
                                text = currentSectionTitle,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val safeDuration = duration.coerceAtLeast(1f)
                        val clampedPosition = currentPosition.coerceIn(0f, safeDuration)
                        val remainingSeconds = (safeDuration - clampedPosition).coerceAtLeast(0f)
                        val sliderState = remember(safeDuration) {
                            SliderState(
                                value = clampedPosition,
                                trackRange = 0f..safeDuration,
                            )
                        }
                        LaunchedEffect(clampedPosition, isSeeking) {
                            if (!isSeeking) {
                                sliderState.value = clampedPosition
                            }
                        }
                        Text(
                            text = formatTime(clampedPosition),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        val interactionSource = remember { MutableInteractionSource() }
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 28.dp) {
                            Slider(
                                state = sliderState,
                                interactionSource = interactionSource,
                                onValueChange = {
                                    isSeeking = true
                                    currentPosition = it
                                    sliderState.value = it
                                },
                                onValueChangeFinished = {
                                    autoRecoveryCount = 0
                                    playerError = null
                                    player?.let { p ->
                                        p.seekTo((currentPosition * 1000).toLong())
                                        if (p.playbackState == Player.STATE_IDLE) {
                                            p.prepare()
                                            p.playWhenReady = true
                                        }
                                    }
                                    isSeeking = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp),
                                thumb = {
                                    SliderDefaults.Thumb(
                                        interactionSource = interactionSource,
                                        thumbSize = DpSize(4.dp, 24.dp),
                                    )
                                },
                                track = { state ->
                                    val range = (state.trackRange.endInclusive - state.trackRange.start)
                                        .coerceAtLeast(0.0001f)
                                    val activeFraction = ((state.value - state.trackRange.start) / range)
                                        .coerceIn(0f, 1f)
                                    val bufferedFraction = ((bufferedPosition - state.trackRange.start) / range)
                                        .coerceIn(0f, 1f)
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        SliderDefaults.Track(
                                            sliderState = state,
                                            modifier = Modifier.height(8.dp),
                                        )
                                        if (bufferedFraction > activeFraction) {
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .clip(CircleShape),
                                            ) {
                                                val startX = (size.width * activeFraction + 8.dp.toPx())
                                                    .coerceAtMost(size.width)
                                                val endX = size.width * bufferedFraction
                                                if (endX > startX) {
                                                    drawRect(
                                                        color = Color.White.copy(alpha = 0.24f),
                                                        topLeft = Offset(startX, 0f),
                                                        size = Size(endX - startX, size.height),
                                                    )
                                                }
                                            }
                                        }
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(CircleShape),
                                        ) {
                                            val trackInset = 8.dp.toPx()
                                            val trackWidth = (size.width - trackInset * 2).coerceAtLeast(0f)
                                            sponsorSegments.forEach { segment ->
                                                val startFraction =
                                                    (segment.startSeconds / safeDuration).toFloat().coerceIn(0f, 1f)
                                                val endFraction =
                                                    (segment.endSeconds / safeDuration).toFloat().coerceIn(0f, 1f)
                                                if (endFraction > startFraction) {
                                                    drawRect(
                                                        color = Color(0xFFFF8F00),
                                                        topLeft = Offset(
                                                            trackInset + trackWidth * startFraction,
                                                            0f,
                                                        ),
                                                        size = Size(
                                                            trackWidth * (endFraction - startFraction),
                                                            size.height,
                                                        ),
                                                    )
                                                }
                                            }
                                            chapters.forEach { chapter ->
                                                val fraction =
                                                    (chapter.startSeconds / safeDuration).toFloat().coerceIn(0f, 1f)
                                                val x = trackInset + trackWidth * fraction
                                                drawLine(
                                                    color = Color.White.copy(alpha = 0.9f),
                                                    start = Offset(x, 0f),
                                                    end = Offset(x, size.height),
                                                    strokeWidth = 2.dp.toPx(),
                                                )
                                            }
                                        }
                                    }
                                },
                            )
                        }
                        Text(
                            text = "-${formatTime(remainingSeconds)}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        FrostedPlayerControlButton(
                            hazeState = playerHazeState,
                            onClick = onToggleFullscreen,
                            size = 34.dp,
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) {
                                    Icons.Rounded.FullscreenExit
                                } else {
                                    Icons.Rounded.Fullscreen
                                },
                                contentDescription = if (isFullscreen) {
                                    "Вийти з повноекранного режиму"
                                } else {
                                    "На весь екран"
                                },
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            if (showPlayerSettings) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = {
                        showPlayerSettings = false
                        settingsPage = "main"
                    },
                    sheetState = sheetState,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    when (settingsPage) {
                        "quality" -> {
                            Text(
                                text = "Якість",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            ListItem(
                                headlineContent = { Text("Авто") },
                                supportingContent = { Text("Найкраща доступна якість") },
                                trailingContent = {
                                    if (selectedQualityUrl == streams?.videoUrl) Text("✓")
                                },
                                modifier = Modifier.clickable {
                                    selectedQualityUrl = streams?.videoUrl
                                    settingsPage = "main"
                                },
                            )
                            val supportsHdr = remember(context) { isDisplayHdrSupported(context) }
                            streams?.qualities
                                ?.filter { supportsHdr || !it.isHdr }
                                ?.forEach { quality ->
                                ListItem(
                                    headlineContent = { Text(quality.label) },
                                    trailingContent = {
                                        if (selectedQualityUrl == quality.url) Text("✓")
                                    },
                                    modifier = Modifier.clickable {
                                        selectedQualityUrl = quality.url
                                        settingsPage = "main"
                                    },
                                )
                            }
                        }
                        "speed" -> {
                            Text(
                                text = "Швидкість відтворення",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { speed ->
                                ListItem(
                                    headlineContent = { Text(if (speed == 1f) "1× (Нормальна)" else "${speed}×") },
                                    trailingContent = {
                                        if (playbackSpeed == speed) Text("✓")
                                    },
                                    modifier = Modifier.clickable {
                                        playbackSpeed = speed
                                        player?.setPlaybackSpeed(speed)
                                        settingsPage = "main"
                                    },
                                )
                            }
                        }
                        "subtitles" -> {
                            Text(
                                text = "Субтитри",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            ListItem(
                                headlineContent = { Text("Вимкнути") },
                                trailingContent = {
                                    if (selectedCaptionUrl == null) Text("✓")
                                },
                                modifier = Modifier.clickable {
                                    selectedCaptionUrl = null
                                    settingsPage = "main"
                                },
                            )
                            streams?.captionTracks?.forEach { caption ->
                                ListItem(
                                    headlineContent = { Text(caption.label) },
                                    supportingContent = { Text(caption.languageCode) },
                                    trailingContent = {
                                        if (selectedCaptionUrl == caption.url) Text("✓")
                                    },
                                    modifier = Modifier.clickable {
                                        selectedCaptionUrl = caption.url
                                        settingsPage = "main"
                                    },
                                )
                            }
                        }
                        "audio" -> {
                            Text(
                                text = "Звукова доріжка",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            streams?.audioTracks?.forEach { track ->
                                ListItem(
                                    headlineContent = { Text(track.label) },
                                    supportingContent = { Text(track.languageCode) },
                                    trailingContent = {
                                        if (selectedAudioUrl == track.url) Text("✓")
                                    },
                                    modifier = Modifier.clickable {
                                        selectedAudioUrl = track.url
                                        settingsPage = "main"
                                    },
                                )
                            }
                        }
                        "more" -> {
                            Text(
                                text = "Більше",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            ListItem(
                                headlineContent = { Text("Повторювати відео") },
                                trailingContent = {
                                    Text(if (isLoopEnabled) "Увімкнено" else "Вимкнено")
                                },
                                modifier = Modifier.clickable {
                                    isLoopEnabled = !isLoopEnabled
                                },
                            )
                            ListItem(
                                headlineContent = { Text("Закрити налаштування") },
                                modifier = Modifier.clickable {
                                    showPlayerSettings = false
                                    settingsPage = "main"
                                },
                            )
                        }
                        else -> {
                            val qualityLabel = streams?.qualities
                                ?.firstOrNull { it.url == selectedQualityUrl }
                                ?.label
                                ?: "Авто"
                            val audioLabel = streams?.audioTracks
                                ?.firstOrNull { it.url == selectedAudioUrl }
                                ?.label
                                ?: "Автоматично"
                            val subtitleLabel = streams?.captionTracks
                                ?.firstOrNull { it.url == selectedCaptionUrl }
                                ?.label
                                ?: "Вимкнено"
                            ListItem(
                                headlineContent = { Text("Якість") },
                                trailingContent = { Text("$qualityLabel  ›") },
                                modifier = Modifier.clickable { settingsPage = "quality" },
                            )
                            ListItem(
                                headlineContent = { Text("Швидкість відтворення") },
                                trailingContent = { Text(if (playbackSpeed == 1f) "1×  ›" else "${playbackSpeed}×  ›") },
                                modifier = Modifier.clickable { settingsPage = "speed" },
                            )
                            ListItem(
                                headlineContent = { Text("Субтитри") },
                                trailingContent = { Text("$subtitleLabel  ›") },
                                modifier = Modifier.clickable { settingsPage = "subtitles" },
                            )
                            ListItem(
                                headlineContent = { Text("Звукова доріжка") },
                                trailingContent = { Text("$audioLabel  ›") },
                                modifier = Modifier.clickable { settingsPage = "audio" },
                            )
                            ListItem(
                                headlineContent = { Text("Заблокувати екран") },
                                modifier = Modifier.clickable {
                                    isPlayerLocked = true
                                    showControls = false
                                    showPlayerSettings = false
                                    settingsPage = "main"
                                },
                            )
                            ListItem(
                                headlineContent = { Text("Більше") },
                                trailingContent = { Text("›") },
                                modifier = Modifier.clickable { settingsPage = "more" },
                            )
                        }
                    }
                }
            }
            if (isExpanded && !showControls) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            showControls = true
                        },
                )
                if (isPlayerLocked) {
                    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
                    val unlockStyle = HazeStyle(
                        backgroundColor = surfaceHigh,
                        tint = HazeTint(surfaceHigh.copy(alpha = 0.45f)),
                        blurRadius = 24.dp,
                        noiseFactor = 0.08f,
                        fallbackTint = HazeTint(surfaceHigh.copy(alpha = 0.72f)),
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .hazeEffect(state = playerHazeState, style = unlockStyle),
                        shape = CircleShape,
                        color = Color.Transparent,
                        contentColor = Color.White,
                        border = BorderStroke(
                            width = 0.75.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.24f),
                                    Color.White.copy(alpha = 0.06f),
                                ),
                            ),
                        ),
                        shadowElevation = 0.dp,
                        onClick = {
                            isPlayerLocked = false
                            showControls = true
                        },
                    ) {
                        Text(
                            text = "Розблокувати",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            if (miniControlsAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f)
                        .graphicsLayer { alpha = miniControlsAlpha }
                        .clickable(enabled = !isExpanded, onClick = onExpandClick),
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FrostedPlayerControlButton(
                            hazeState = playerHazeState,
                            onClick = {
                                if (player?.isPlaying == true) player.pause() else player?.play()
                            },
                            size = 34.dp,
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(
                                    if (isPlaying) R.string.video_pause else R.string.video_play,
                                ),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        FrostedPlayerControlButton(
                            hazeState = playerHazeState,
                            onClick = onCloseClick,
                            size = 34.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.video_close_mini_player),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("UnsafeOptInUsageError")
internal fun createVideoPlayer(
    context: android.content.Context,
    streams: VideoPlaybackStreams,
    videoId: String? = null,
    onHttp403: () -> Unit = {},
    videoUrl: String = streams.videoUrl,
    audioUrl: String = streams.audioUrl,
    captionUrl: String? = null,
    startPositionMs: Long = 0L,
): ExoPlayer {
    val selectedQuality = streams.qualities.firstOrNull { it.url == videoUrl }
    val selectedVideoHeight = selectedQuality?.height
    val selectedVideoIsHdr = selectedQuality?.isHdr == true
    val selectedAudioTrack = streams.audioTracks.firstOrNull { it.url == audioUrl }
    val videoSource = ProgressiveMediaSource.Factory(
        FiniteRangeDataSource.Factory(
            chunkSize = VIDEO_RANGE_CHUNK_SIZE,
            userAgent = streams.playbackUserAgent.ifBlank { YOUTUBE_VR_USER_AGENT },
            onHttp403 = onHttp403,
            refreshUrl = {
                videoId?.let {
                    refreshPlaybackStreamUrl(
                        videoId = it,
                        currentUrl = videoUrl,
                        currentUserAgent = streams.playbackUserAgent,
                        videoHeight = selectedVideoHeight,
                        isHdr = selectedVideoIsHdr,
                        forceIosProducerClient = streams.isMuxedProgressive,
                    )
                }
            },
        ),
    )
        .setLoadErrorHandlingPolicy(playbackLoadErrorPolicy)
        .createMediaSource(MediaItem.fromUri(videoUrl))
    val audioSource = if (streams.isMuxedProgressive) {
        null
    } else {
        ProgressiveMediaSource.Factory(
            FiniteRangeDataSource.Factory(
                chunkSize = AUDIO_RANGE_CHUNK_SIZE,
                userAgent = streams.playbackUserAgent.ifBlank { YOUTUBE_VR_USER_AGENT },
                onHttp403 = onHttp403,
                refreshUrl = {
                    videoId?.let {
                        refreshPlaybackStreamUrl(
                            videoId = it,
                            currentUrl = audioUrl,
                            currentUserAgent = streams.playbackUserAgent,
                            isAudio = true,
                            audioTrackId = selectedAudioTrack?.id,
                            isOriginalAudio = selectedAudioTrack?.isOriginal,
                        )
                    }
                },
            ),
        )
            .setLoadErrorHandlingPolicy(playbackLoadErrorPolicy)
            .createMediaSource(MediaItem.fromUri(audioUrl))
    }
    val mediaSource = if (captionUrl.isNullOrBlank()) {
        audioSource?.let { MergingMediaSource(videoSource, it) } ?: videoSource
    } else {
        val subtitleSource = ProgressiveMediaSource.Factory(
            androidx.media3.datasource.DefaultHttpDataSource.Factory()
                .setUserAgent("com.google.android.apps.youtube.vr.oculus/1.60.19"),
        ).createMediaSource(
            MediaItem.Builder()
                .setUri(captionUrl)
                .setSubtitleConfigurations(
                    listOf(
                        MediaItem.SubtitleConfiguration.Builder(Uri.parse(captionUrl))
                            .setMimeType(MimeTypes.TEXT_VTT)
                            .setLanguage("uk")
                            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                            .build(),
                    ),
                )
                .build(),
        )
        audioSource?.let { MergingMediaSource(videoSource, it, subtitleSource) }
            ?: MergingMediaSource(videoSource, subtitleSource)
    }
    val renderersFactory = DefaultRenderersFactory(context).apply {
        setEnableDecoderFallback(true)
        if (Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish") {
            setMediaCodecSelector(MediaCodecSelector.PREFER_SOFTWARE)
        }
    }

    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(15_000, 60_000, 1_500, 3_000)
        .build()

    return ExoPlayer.Builder(context, renderersFactory)
        .setLoadControl(loadControl)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true,
        )
        .build()
        .apply {
            setMediaSource(mediaSource)
            if (startPositionMs > 0L) {
                seekTo(startPositionMs)
            }
            playWhenReady = true
            prepare()
        }
}

private data class RefreshedPlaybackStream(
    val url: String,
    val userAgent: String,
)

private class HttpStatusIOException(
    val statusCode: Int,
    message: String,
) : IOException(message)

private fun Throwable.hasHttpStatus(statusCode: Int): Boolean {
    var cause: Throwable? = this
    while (cause != null) {
        if (cause is HttpStatusIOException && cause.statusCode == statusCode) return true
        cause = cause.cause
    }
    return false
}

private val playbackLoadErrorPolicy = object : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long =
        if (loadErrorInfo.exception.hasHttpStatus(HttpURLConnection.HTTP_FORBIDDEN)) {
            C.TIME_UNSET
        } else {
            super.getRetryDelayMsFor(loadErrorInfo)
        }
}

private fun isDisplayHdrSupported(context: Context): Boolean {
    val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
    }
    val hdrTypes = display?.hdrCapabilities?.supportedHdrTypes
    return hdrTypes != null && hdrTypes.isNotEmpty()
}

internal fun computeLoudnessGainMb(loudnessDb: Double?): Int {
    if (loudnessDb == null || !loudnessDb.isFinite()) return 300
    return if (loudnessDb < 0.0) {
        ((-loudnessDb) * 100.0).roundToInt().coerceIn(0, 1_200)
    } else {
        0
    }
}

private fun refreshPlaybackStreamUrl(
    videoId: String,
    currentUrl: String,
    currentUserAgent: String,
    videoHeight: Int? = null,
    isHdr: Boolean = false,
    isAudio: Boolean = false,
    audioTrackId: String? = null,
    isOriginalAudio: Boolean? = null,
    forceIosProducerClient: Boolean = false,
): RefreshedPlaybackStream? {
    val refreshedStreams = InnerTubeClient.fetchVideoPlaybackStreams(
        videoId = videoId,
        forceAndroidClient = false,
        forceIosProducerClient = forceIosProducerClient,
    ).getOrElse {
        throw IOException("Failed to refresh YouTube playback stream", it)
    }
    val refreshedUrl = (
        if (isAudio && audioTrackId != null) {
            refreshedStreams.audioTracks.firstOrNull {
                it.id == audioTrackId && it.isOriginal == isOriginalAudio
            }?.url
        } else if (isAudio) {
            refreshedStreams.audioUrl
        } else if (videoHeight != null) {
            refreshedStreams.qualities.firstOrNull { it.height == videoHeight && it.isHdr == isHdr }?.url
                ?: refreshedStreams.qualities.firstOrNull { it.height == videoHeight }?.url
        } else {
            refreshedStreams.videoUrl
        }
    ) ?: return null

    val refreshedUserAgent = refreshedStreams.playbackUserAgent
    return if (refreshedUrl != currentUrl || refreshedUserAgent != currentUserAgent) {
        RefreshedPlaybackStream(refreshedUrl, refreshedUserAgent)
    } else {
        null
    }
}

private fun formatTime(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val secs = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, secs)
    } else {
        "%d:%02d".format(minutes, secs)
    }
}

private class FiniteRangeDataSource(
    private val chunkSize: Long,
    private var userAgent: String,
    private val refreshUrl: (() -> RefreshedPlaybackStream?)?,
    private val onHttp403: () -> Unit,
) : DataSource {
    private var connection: HttpURLConnection? = null
    private var inputStream: InputStream? = null
    private var originalSpec: DataSpec? = null
    private var position = 0L
    private var remainingBytes = 0L
    private var chunkRemaining = 0L
    private var resourceLength: Long? = null
    private var fullResponseMayEndAtEof = false
    private var urlRenewalsRemaining = MAX_URL_RENEWALS

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) = Unit

    override fun open(dataSpec: DataSpec): Long {
        closeCurrentChunk()
        if (originalSpec?.uri != dataSpec.uri) {
            resourceLength = null
            urlRenewalsRemaining = MAX_URL_RENEWALS
        }
        originalSpec = dataSpec
        position = dataSpec.position
        remainingBytes = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            Long.MAX_VALUE
        } else {
            dataSpec.length
        }
        openNextChunk()
        if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            remainingBytes = resourceLength?.minus(position)?.coerceAtLeast(0L) ?: Long.MAX_VALUE
            return resourceLength?.minus(position)?.coerceAtLeast(0L) ?: C.LENGTH_UNSET.toLong()
        }
        return dataSpec.length
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        var consecutiveRetries = 0
        while (true) {
            while (chunkRemaining == 0L) {
                closeCurrentChunk()
                if (remainingBytes == 0L) return C.RESULT_END_OF_INPUT
                openNextChunk()
            }

            val requested = minOf(length.toLong(), chunkRemaining).toInt()
            val read = try {
                inputStream?.read(buffer, offset, requested) ?: -1
            } catch (error: IOException) {
                if (error is java.io.InterruptedIOException || Thread.currentThread().isInterrupted) {
                    throw error
                }
                if (consecutiveRetries < MAX_CHUNK_RETRIES) {
                    consecutiveRetries++
                    Log.w(TAG, "Read interrupted at byte $position, retrying ($consecutiveRetries/$MAX_CHUNK_RETRIES)", error)
                    closeCurrentChunk()
                    openNextChunk()
                    continue
                }
                throw error
            }
            if (read < 0) {
                if (fullResponseMayEndAtEof) {
                    closeCurrentChunk()
                    remainingBytes = 0L
                    return C.RESULT_END_OF_INPUT
                }
                closeCurrentChunk()
                if (consecutiveRetries < MAX_CHUNK_RETRIES) {
                    consecutiveRetries++
                    Log.w(TAG, "Range ended early at byte $position, retrying ($consecutiveRetries/$MAX_CHUNK_RETRIES)")
                    openNextChunk()
                    continue
                }
                throw IOException("YouTube media range ended before all declared bytes were received")
            }
            position += read
            chunkRemaining -= read
            if (remainingBytes != Long.MAX_VALUE) {
                remainingBytes -= read
            }
            return read
        }
    }

    override fun getUri(): Uri? = connection?.url?.toString()?.let(Uri::parse)
        ?: originalSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        connection?.headerFields
            ?.filterKeys { it != null }
            ?.mapKeys { it.key.orEmpty() }
            ?: emptyMap()

    override fun close() {
        closeCurrentChunk()
        originalSpec = null
        resourceLength = null
        remainingBytes = 0L
    }

    private fun openNextChunk() {
        var spec = checkNotNull(originalSpec)
        var requestedLength = minOf(chunkSize, remainingBytes)
        if (resourceLength != null) {
            val bytesToEnd = (resourceLength!! - position).coerceAtLeast(0L)
            if (bytesToEnd == 0L) {
                remainingBytes = 0L
                chunkRemaining = 0L
                return
            }
            requestedLength = minOf(requestedLength, bytesToEnd)
        }
        var attempt = 0
        var lastError: IOException? = null
        while (attempt <= MAX_CHUNK_RETRIES) {
            var request: HttpURLConnection? = null
            try {
                val chunkSpec = spec.buildUpon()
                    .setPosition(position)
                    .setLength(requestedLength)
                    .build()
                request = (URL(chunkSpec.uri.toString()).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 25_000
                    instanceFollowRedirects = true
                    setRequestProperty("Range", "bytes=$position-${position + requestedLength - 1}")
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept", "*/*")
                    setRequestProperty("Accept-Encoding", "identity")
                }
                val responseCode = request.responseCode
                if (responseCode == HttpURLConnection.HTTP_FORBIDDEN) {
                    request.disconnect()
                    if (requestedLength > MIN_RANGE_CHUNK_SIZE) {
                        requestedLength = (requestedLength / 2L).coerceAtLeast(MIN_RANGE_CHUNK_SIZE)
                        continue
                    }
                    if (attempt < MAX_CHUNK_RETRIES) {
                        attempt++
                        Thread.sleep(250L * attempt)
                        continue
                    }
                    if (urlRenewalsRemaining > 0) {
                        val refreshedStream = refreshUrl?.invoke()
                            ?.takeIf { it.url != spec.uri.toString() || it.userAgent != userAgent }
                        if (refreshedStream != null) {
                            urlRenewalsRemaining--
                            spec = spec.buildUpon().setUri(Uri.parse(refreshedStream.url)).build()
                            originalSpec = spec
                            userAgent = refreshedStream.userAgent
                            requestedLength = minOf(chunkSize, remainingBytes)
                            attempt = 0
                            Log.w(TAG, "Refreshed YouTube stream URL after HTTP 403 at byte $position")
                            continue
                        }
                    }
                }
                if (responseCode == 416) {
                    request.disconnect()
                    remainingBytes = 0L
                    chunkRemaining = 0L
                    return
                }
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val contentLength = request.getHeaderField("Content-Length")?.toLongOrNull()
                    val responseRange = resolveFullResponseRange(
                        position = position,
                        remainingBytes = remainingBytes,
                        contentLength = contentLength,
                        requestedLength = requestedLength,
                    )
                    val responseStream = request.inputStream
                    skipFully(responseStream, responseRange.bytesToSkip)
                    connection = request
                    inputStream = responseStream
                    chunkRemaining = responseRange.bytesToRead
                    fullResponseMayEndAtEof =
                        contentLength == null && remainingBytes == Long.MAX_VALUE
                    if (contentLength != null) {
                        resourceLength = contentLength
                    }
                    if (spec.length == C.LENGTH_UNSET.toLong() && resourceLength != null) {
                        remainingBytes = (resourceLength!! - position).coerceAtLeast(0L)
                    }
                    return
                }
                if (responseCode == HttpURLConnection.HTTP_PARTIAL) {
                    val contentRange = request.getHeaderField("Content-Range")
                        ?.let(CONTENT_RANGE_REGEX::matchEntire)
                        ?: run {
                            request.disconnect()
                            throw IOException("YouTube media server returned an invalid Content-Range")
                        }
                    val rangeStart = contentRange.groupValues[1].toLongOrNull()
                    val rangeEnd = contentRange.groupValues[2].toLongOrNull()
                    val rangeTotal = contentRange.groupValues[3].toLongOrNull()
                    if (rangeStart != position || rangeEnd == null || rangeEnd < position) {
                        request.disconnect()
                        throw IOException("YouTube media server returned a discontinuous byte range")
                    }
                    val returnedLength = rangeEnd - position + 1L
                    if (returnedLength > requestedLength) {
                        request.disconnect()
                        throw IOException("YouTube media server returned more bytes than requested")
                    }
                    connection = request
                    inputStream = request.inputStream
                    chunkRemaining = returnedLength
                    resourceLength = rangeTotal ?: resourceLength
                    if (spec.length == C.LENGTH_UNSET.toLong() && resourceLength != null) {
                        remainingBytes = (resourceLength!! - position).coerceAtLeast(0L)
                    }
                    return
                }
                request.disconnect()
                if (responseCode == HttpURLConnection.HTTP_FORBIDDEN) {
                    Log.w(TAG, "YouTube media server denied byte range at $position")
                    onHttp403()
                }
                if (responseCode in TRANSIENT_HTTP_CODES && attempt < MAX_CHUNK_RETRIES) {
                    attempt++
                    Thread.sleep(250L * attempt)
                    continue
                }
                throw HttpStatusIOException(
                    responseCode,
                    "YouTube media server returned HTTP $responseCode at byte $position",
                )
            } catch (error: IOException) {
                request?.disconnect()
                if (error is java.io.InterruptedIOException || Thread.currentThread().isInterrupted) {
                    throw error
                }
                lastError = error
                if (attempt < MAX_CHUNK_RETRIES) {
                    attempt++
                    Log.w(TAG, "Chunk request failed at byte $position, retrying ($attempt/$MAX_CHUNK_RETRIES)", error)
                    try {
                        Thread.sleep(250L * attempt)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw error
                    }
                    continue
                }
                throw error
            }
        }
        throw lastError ?: IOException("Failed to open YouTube media chunk at byte $position")
    }

    private fun closeCurrentChunk() {
        inputStream?.close()
        inputStream = null
        connection?.disconnect()
        connection = null
        chunkRemaining = 0L
        fullResponseMayEndAtEof = false
    }

    class Factory(
        private val chunkSize: Long,
        private val userAgent: String = YOUTUBE_VR_USER_AGENT,
        private val refreshUrl: (() -> RefreshedPlaybackStream?)? = null,
        private val onHttp403: () -> Unit = {},
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            FiniteRangeDataSource(chunkSize, userAgent, refreshUrl, onHttp403)
    }

    private companion object {
        val CONTENT_RANGE_REGEX = Regex("bytes (\\d+)-(\\d+)/(\\d+)")
        val TRANSIENT_HTTP_CODES = setOf(429, 500, 502, 503, 504)
        const val MAX_CHUNK_RETRIES = 3
        const val MAX_URL_RENEWALS = 2
        const val TAG = "FiniteRangeDataSource"
    }
}

private const val VIDEO_RANGE_CHUNK_SIZE = 2L * 1024L * 1024L
private const val AUDIO_RANGE_CHUNK_SIZE = 512L * 1024L
private const val MIN_RANGE_CHUNK_SIZE = 64L * 1024L
private const val YOUTUBE_VR_USER_AGENT =
    "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

internal data class FullResponseRange(
    val bytesToSkip: Long,
    val bytesToRead: Long,
)

internal fun resolveFullResponseRange(
    position: Long,
    remainingBytes: Long,
    contentLength: Long?,
    requestedLength: Long,
): FullResponseRange {
    val readableBytes = contentLength?.let { length ->
        if (position > length) {
            throw IOException("YouTube media resource ended before byte $position")
        }
        length - position
    } ?: if (remainingBytes == Long.MAX_VALUE) Long.MAX_VALUE else requestedLength
    return FullResponseRange(
        bytesToSkip = position,
        bytesToRead = minOf(readableBytes, remainingBytes),
    )
}

internal fun skipFully(input: InputStream, bytesToSkip: Long) {
    var remaining = bytesToSkip
    val buffer = ByteArray(32 * 1024)
    while (remaining > 0L) {
        val skipped = input.skip(remaining)
        if (skipped > 0L) {
            remaining -= skipped
            continue
        }
        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
        if (read < 0) {
            throw IOException("YouTube media response ended before byte $bytesToSkip")
        }
        remaining -= read
    }
}
