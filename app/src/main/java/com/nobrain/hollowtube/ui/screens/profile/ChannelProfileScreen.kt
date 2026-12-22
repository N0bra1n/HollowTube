package com.nobrain.hollowtube.ui.screens.profile

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.data.auth.YouTubeSession
import com.nobrain.hollowtube.data.innertube.ChannelProfile
import com.nobrain.hollowtube.data.innertube.ChannelProfileState
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import com.nobrain.hollowtube.data.innertube.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChannelProfileScreen(
    channelId: String,
    session: YouTubeSession?,
    statusBarTopPadding: Dp,
    navBarBottomPadding: Dp,
    onBackClick: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
) {
    val context = LocalContext.current
    var requestAttempt by remember(channelId) { mutableIntStateOf(0) }
    var state by remember(channelId) {
        mutableStateOf<ChannelProfileState>(ChannelProfileState.Loading)
    }
    var isSubscribed by remember(channelId) { mutableStateOf(false) }
    var isUpdatingSubscription by remember(channelId) { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    BackHandler(onBack = onBackClick)
    LaunchedEffect(channelId, session, requestAttempt) {
        state = ChannelProfileState.Loading
        val result = withContext(Dispatchers.IO) {
            InnerTubeClient.fetchChannelProfile(channelId, session)
        }
        state = result.fold(
            onSuccess = {
                isSubscribed = it.isSubscribed == true
                ChannelProfileState.Success(it)
            },
            onFailure = {
                ChannelProfileState.Error(
                    it.message ?: context.getString(R.string.channel_profile_error),
                )
            },
        )
    }

    fun toggleSubscription() {
        val activeSession = session
        if (activeSession == null) {
            Toast.makeText(context, R.string.action_requires_sign_in, Toast.LENGTH_SHORT).show()
            return
        }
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
            }
            isUpdatingSubscription = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        when (val current = state) {
            ChannelProfileState.Loading -> CircularProgressIndicator()
            is ChannelProfileState.Error -> Column(
                modifier = Modifier.padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = current.message,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Button(onClick = { requestAttempt++ }, shape = CircleShape) {
                    Text(stringResource(R.string.action_retry))
                }
            }
            is ChannelProfileState.Success -> ChannelProfileContent(
                profile = current.profile,
                statusBarTopPadding = statusBarTopPadding,
                navBarBottomPadding = navBarBottomPadding,
                onBackClick = onBackClick,
                onVideoClick = onVideoClick,
                isSubscribed = isSubscribed,
                isUpdatingSubscription = isUpdatingSubscription,
                onSubscriptionClick = ::toggleSubscription,
            )
        }
        if (state !is ChannelProfileState.Success) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = statusBarTopPadding + 8.dp, start = 12.dp)
                    .size(48.dp)
                    .background(Color.Black.copy(alpha = 0.38f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun ChannelProfileContent(
    profile: ChannelProfile,
    statusBarTopPadding: Dp,
    navBarBottomPadding: Dp,
    onBackClick: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    isSubscribed: Boolean,
    isUpdatingSubscription: Boolean,
    onSubscriptionClick: () -> Unit,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = navBarBottomPadding),
    ) {
        ChannelHero(
            profile = profile,
            statusBarTopPadding = statusBarTopPadding,
            onBackClick = onBackClick,
            onVideoClick = onVideoClick,
            isSubscribed = isSubscribed,
            isUpdatingSubscription = isUpdatingSubscription,
            onSubscriptionClick = onSubscriptionClick,
        )
        if (profile.isArtist) {
            ArtistSections(profile, onVideoClick)
        } else {
            ChannelVideos(profile, onVideoClick)
        }
    }
}

@Composable
private fun ChannelHero(
    profile: ChannelProfile,
    statusBarTopPadding: Dp,
    onBackClick: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    isSubscribed: Boolean,
    isUpdatingSubscription: Boolean,
    onSubscriptionClick: () -> Unit,
) {
    val firstVideo = profile.videos.firstOrNull()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (profile.isArtist) 470.dp else 410.dp)
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            ),
    ) {
        if (!profile.bannerUrl.isNullOrBlank()) {
            AsyncImage(
                model = profile.bannerUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.88f)),
                    ),
                ),
        )
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = statusBarTopPadding + 8.dp, start = 12.dp)
                .size(48.dp)
                .background(Color.Black.copy(alpha = 0.38f), CircleShape),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = Color.White,
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!profile.isArtist) {
                if (!profile.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = profile.avatarUrl,
                        contentDescription = profile.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape),
                    )
                }
            }
            Text(
                text = profile.name,
                style = if (profile.isArtist) {
                    MaterialTheme.typography.headlineLarge
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val details = listOfNotNull(
                profile.handle,
                profile.subscriberCount,
                profile.videoCount?.takeIf { profile.subscriberCount.isNullOrBlank() },
            ).joinToString("  •  ")
            if (details.isNotBlank()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!profile.description.isNullOrBlank() && !profile.isArtist) {
                Text(
                    text = profile.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onSubscriptionClick,
                    enabled = !isUpdatingSubscription,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(
                            if (isSubscribed) R.string.video_subscribed else R.string.video_subscribe,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = { firstVideo?.let(onVideoClick) },
                    enabled = firstVideo != null,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.video_play),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (profile.isArtist) {
                    Surface(
                        onClick = {
                            profile.videos.randomOrNull()?.let(onVideoClick)
                        },
                        enabled = profile.videos.isNotEmpty(),
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                        contentColor = Color.White,
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = stringResource(R.string.channel_profile_shuffle),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistSections(
    profile: ChannelProfile,
    onVideoClick: (VideoItem) -> Unit,
) {
    val latestRelease = profile.videos.firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (latestRelease != null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.channel_profile_latest_release),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    onClick = { onVideoClick(latestRelease) },
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = latestRelease.thumbnailUrl,
                            contentDescription = latestRelease.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(122.dp)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(20.dp)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = latestRelease.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = latestRelease.metadataText.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Button(
                                onClick = { onVideoClick(latestRelease) },
                                shape = CircleShape,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.video_play))
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.channel_profile_popular_tracks),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            val tracks = profile.videos.drop(1).ifEmpty { profile.videos }
            if (tracks.isEmpty()) {
                EmptyChannelVideos()
            } else {
                tracks.take(20).forEach { video ->
                    ChannelVideoRow(video = video, onClick = { onVideoClick(video) })
                }
            }
        }
    }
}

@Composable
private fun ChannelVideos(
    profile: ChannelProfile,
    onVideoClick: (VideoItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.channel_profile_videos),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (profile.videos.isEmpty()) {
            EmptyChannelVideos()
        } else {
            profile.videos.take(30).forEach { video ->
                ChannelVideoRow(video = video, onClick = { onVideoClick(video) })
            }
        }
    }
}

@Composable
private fun ChannelVideoRow(
    video: VideoItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(148.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp)),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(video.metadataText, video.durationText)
                    .filter(String::isNotBlank)
                    .joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyChannelVideos() {
    Text(
        text = stringResource(R.string.channel_profile_no_videos),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 20.dp),
    )
}
