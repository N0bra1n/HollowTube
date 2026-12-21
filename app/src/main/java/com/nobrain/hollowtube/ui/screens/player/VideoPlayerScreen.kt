package com.nobrain.hollowtube.ui.screens.player

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.LayoutInflater
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import com.nobrain.hollowtube.data.innertube.VideoPlaybackStreams
import com.nobrain.hollowtube.data.innertube.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun VideoPlayerScreen(
    video: VideoItem,
    relatedVideos: List<VideoItem>,
    contentPadding: PaddingValues,
    activePlayer: ExoPlayer?,
    onVideoClick: (VideoItem) -> Unit,
    onBackClick: () -> Unit,
    onPlayerReady: (VideoItem, ExoPlayer) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackClick)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = contentPadding,
    ) {
        item(key = "player") {
            YouTubePlayerSurface(
                video = video,
                activePlayer = activePlayer,
                onBackClick = onBackClick,
                onPlayerReady = onPlayerReady,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "details") {
            VideoDetails(video = video)
        }
        item(key = "comments") {
            CommentsPreview()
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
}

@Composable
fun InAppMiniPlayer(
    video: VideoItem,
    player: ExoPlayer,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isPlaying by remember(player) { mutableStateOf(player.isPlaying) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    Surface(
        onClick = onExpand,
        modifier = modifier
            .width(260.dp)
            .aspectRatio(16f / 9f),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 10.dp,
    ) {
        Box {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    (LayoutInflater.from(context)
                        .inflate(R.layout.video_player_surface, null, false) as PlayerView).apply {
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        this.player = player
                    }
                },
                update = { it.player = player },
                onRelease = { it.player = null },
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MiniPlayerControl(
                    icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.video_pause else R.string.video_play,
                    ),
                    onClick = {
                        if (player.isPlaying) player.pause() else player.play()
                    },
                )
                MiniPlayerControl(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.video_close_mini_player),
                    onClick = onClose,
                )
            }
            Text(
                text = video.title,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun MiniPlayerControl(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.62f),
        contentColor = Color.White,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.padding(7.dp).size(20.dp),
        )
    }
}

@Composable
private fun VideoDetails(video: VideoItem) {
    var isSubscribed by remember(video.id) { mutableStateOf(false) }
    var reaction by remember(video.id) { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = video.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = listOfNotNull(video.channelName, video.metadataText)
                .filter(String::isNotBlank)
                .joinToString("  •  "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChannelAvatar(video = video, size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = video.channelName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Button(
                onClick = { isSubscribed = !isSubscribed },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp),
            ) {
                Text(
                    stringResource(
                        if (isSubscribed) R.string.video_subscribed else R.string.video_subscribe,
                    ),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ReactionButton(
                selected = reaction == 1,
                label = stringResource(R.string.video_like),
                icon = Icons.Rounded.ThumbUp,
                onClick = { reaction = if (reaction == 1) 0 else 1 },
                modifier = Modifier.weight(1f),
            )
            ReactionButton(
                selected = reaction == -1,
                label = stringResource(R.string.video_dislike),
                icon = Icons.Rounded.ThumbDown,
                onClick = { reaction = if (reaction == -1) 0 else -1 },
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(onClick = {}) {
                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.video_more))
            }
        }
    }
}

@Composable
private fun ReactionButton(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
        else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CommentsPreview() {
    Surface(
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
                Text(
                    text = stringResource(R.string.video_comments_preview_count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.video_comments_preview),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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
            .clip(MaterialTheme.shapes.large)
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

@Composable
private fun YouTubePlayerSurface(
    video: VideoItem,
    activePlayer: ExoPlayer?,
    onBackClick: () -> Unit,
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
    var duration by remember(video.id) { mutableFloatStateOf(1f) }
    var isSeeking by remember(video.id) { mutableStateOf(false) }
    var showControls by remember(video.id) { mutableStateOf(true) }
    val context = LocalContext.current

    LaunchedEffect(video.id, retry, activePlayer) {
        if (activePlayer != null) {
            isLoading = false
            loadError = null
            return@LaunchedEffect
        }
        isLoading = true
        loadError = null
        streams = null
        val result = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchVideoPlaybackStreams(video.id)
        }
        result.fold(
            onSuccess = { streams = it },
            onFailure = { loadError = it.message ?: "Unknown error" },
        )
        isLoading = false
    }

    val player = remember(video.id, streams, context, activePlayer) {
        activePlayer ?: streams?.let { createVideoPlayer(context, it) }
    }
    DisposableEffect(player) {
        val activePlayer = player
        if (activePlayer == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playerError = error.message ?: "Playback failed"
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                }
            }
            activePlayer.addListener(listener)
            onPlayerReady(video, activePlayer)
            onDispose {
                activePlayer.removeListener(listener)
            }
        }
    }
    LaunchedEffect(player) {
        val activePlayer = player ?: return@LaunchedEffect
        while (true) {
            if (!isSeeking) {
                currentPosition = activePlayer.currentPosition.coerceAtLeast(0L) / 1000f
            }
            duration = activePlayer.duration
                .takeIf { it > 0L }
                ?.div(1000f)
                ?: 1f
            isPlaying = activePlayer.isPlaying
            delay(400)
        }
    }
    LaunchedEffect(isPlaying, showControls) {
        if (isPlaying && showControls) {
            delay(3_000)
            showControls = false
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .background(Color.Black),
    ) {
        if (playerId == null) {
            Text(
                stringResource(R.string.video_invalid_id),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        } else {
            if (player != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        (LayoutInflater.from(viewContext)
                            .inflate(R.layout.video_player_surface, null, false) as PlayerView).apply {
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            this.player = player
                        }
                    },
                    update = { it.player = player },
                    onRelease = { it.player = null },
                )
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
                            Button(onClick = { retry++ }) {
                                Text(stringResource(R.string.action_retry))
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
                visible = showControls,
                enter = fadeIn() + scaleIn(initialScale = 0.96f),
                exit = fadeOut() + scaleOut(targetScale = 0.96f),
                modifier = Modifier.fillMaxSize().zIndex(1f),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.22f))
                        .clickable { showControls = true },
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                player?.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                            },
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = stringResource(R.string.video_rewind))
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (player?.isPlaying == true) player.pause() else player?.play()
                                showControls = true
                            },
                            modifier = Modifier.size(64.dp),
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
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }
                        FilledTonalIconButton(
                            onClick = {
                                player?.seekTo(
                                    (player.currentPosition + 10_000L)
                                        .coerceAtMost(player.duration.coerceAtLeast(0L)),
                                )
                            },
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = stringResource(R.string.video_forward))
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Slider(
                            value = currentPosition.coerceIn(0f, duration),
                            onValueChange = {
                                isSeeking = true
                                currentPosition = it
                            },
                            onValueChangeFinished = {
                                player?.seekTo((currentPosition * 1000).toLong())
                                isSeeking = false
                            },
                            valueRange = 0f..duration.coerceAtLeast(1f),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(formatTime(currentPosition), color = Color.White, style = MaterialTheme.typography.labelSmall)
                            Text(formatTime(duration), color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            if (!showControls) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { showControls = true },
                )
            }
        }
    }
}

@SuppressLint("UnsafeOptInUsageError")
private fun createVideoPlayer(
    context: android.content.Context,
    streams: VideoPlaybackStreams,
): ExoPlayer {
    val videoSource = ProgressiveMediaSource.Factory(
        FiniteRangeDataSource.Factory(VIDEO_RANGE_CHUNK_SIZE),
    ).createMediaSource(MediaItem.fromUri(streams.videoUrl))
    val audioSource = ProgressiveMediaSource.Factory(
        FiniteRangeDataSource.Factory(AUDIO_RANGE_CHUNK_SIZE),
    ).createMediaSource(MediaItem.fromUri(streams.audioUrl))
    val renderersFactory = DefaultRenderersFactory(context).apply {
        if (Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish") {
            setMediaCodecSelector(MediaCodecSelector.PREFER_SOFTWARE)
        }
    }

    return ExoPlayer.Builder(context, renderersFactory).build().apply {
        setMediaSource(MergingMediaSource(videoSource, audioSource))
        playWhenReady = true
        prepare()
    }
}

private fun formatTime(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

private class FiniteRangeDataSource(
    private val chunkSize: Long,
) : DataSource {
    private var connection: HttpURLConnection? = null
    private var inputStream: InputStream? = null
    private var originalSpec: DataSpec? = null
    private var position = 0L
    private var remainingBytes = 0L
    private var chunkRemaining = 0L
    private var resourceLength: Long? = null

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) = Unit

    override fun open(dataSpec: DataSpec): Long {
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
        while (chunkRemaining == 0L) {
            closeCurrentChunk()
            if (remainingBytes == 0L) return C.RESULT_END_OF_INPUT
            openNextChunk()
        }

        val requested = minOf(length.toLong(), chunkRemaining).toInt()
        val read = inputStream?.read(buffer, offset, requested) ?: -1
        if (read < 0) {
            closeCurrentChunk()
            throw IOException("YouTube media range ended before all declared bytes were received")
        }
        position += read
        chunkRemaining -= read
        if (remainingBytes != Long.MAX_VALUE) {
            remainingBytes -= read
        }
        return read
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
        val spec = checkNotNull(originalSpec)
        var requestedLength = minOf(chunkSize, remainingBytes)
        lateinit var request: HttpURLConnection
        var responseCode: Int
        while (true) {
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
                setRequestProperty(
                    "User-Agent",
                    "com.google.android.youtube/20.14.43 (Linux; U; Android 15; en_US; Mobile; Build/AP3A.241005.015)",
                )
                setRequestProperty("Origin", "https://www.youtube.com")
                setRequestProperty("Referer", "https://www.youtube.com/")
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
            }
            responseCode = request.responseCode
            if (responseCode != HttpURLConnection.HTTP_FORBIDDEN || requestedLength <= MIN_RANGE_CHUNK_SIZE) {
                break
            }
            request.disconnect()
            requestedLength = (requestedLength / 2L).coerceAtLeast(MIN_RANGE_CHUNK_SIZE)
        }
        if (responseCode != HttpURLConnection.HTTP_PARTIAL) {
            request.disconnect()
            throw IOException("YouTube media server returned HTTP $responseCode at byte $position")
        }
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
        if (request.getHeaderField("Content-Length")?.toLongOrNull() != returnedLength) {
            Log.w(TAG, "Media range length mismatch at byte $position")
        }
        if (spec.length == C.LENGTH_UNSET.toLong() && resourceLength != null) {
            remainingBytes = resourceLength!! - position
        }
    }

    private fun closeCurrentChunk() {
        inputStream?.close()
        inputStream = null
        connection?.disconnect()
        connection = null
        chunkRemaining = 0L
    }

    class Factory(
        private val chunkSize: Long,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = FiniteRangeDataSource(chunkSize)
    }

    private companion object {
        val CONTENT_RANGE_REGEX = Regex("bytes (\\d+)-(\\d+)/(\\d+)")
        const val TAG = "FiniteRangeDataSource"
    }
}

private const val VIDEO_RANGE_CHUNK_SIZE = 2L * 1024L * 1024L
private const val AUDIO_RANGE_CHUNK_SIZE = 64L * 1024L
private const val MIN_RANGE_CHUNK_SIZE = 64L * 1024L
