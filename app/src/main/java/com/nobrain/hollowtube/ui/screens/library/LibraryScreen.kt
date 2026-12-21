package com.nobrain.hollowtube.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.data.auth.YouTubeSession
import com.nobrain.hollowtube.data.innertube.LibraryPlaylist
import com.nobrain.hollowtube.data.innertube.LibraryState
import com.nobrain.hollowtube.data.innertube.PlaylistState
import com.nobrain.hollowtube.data.innertube.VideoItem

@Composable
fun LibraryScreen(
    contentPadding: PaddingValues,
    detailContentPadding: PaddingValues,
    session: YouTubeSession?,
    libraryState: LibraryState,
    playlistState: PlaylistState?,
    onRefresh: () -> Unit,
    onProfileClick: () -> Unit,
    onPlaylistClick: (LibraryPlaylist) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onDetailVisibilityChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedPlaylist by remember { mutableStateOf<LibraryPlaylist?>(null) }
    LaunchedEffect(selectedPlaylist != null) {
        onDetailVisibilityChanged(selectedPlaylist != null)
    }
    BackHandler(enabled = selectedPlaylist != null) {
        selectedPlaylist = null
    }

    AnimatedContent(
        targetState = selectedPlaylist,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "LibraryContent",
        modifier = modifier.fillMaxSize(),
    ) { playlist ->
        if (playlist == null) {
            LibraryOverview(
                contentPadding = contentPadding,
                session = session,
                libraryState = libraryState,
                onRefresh = onRefresh,
                onProfileClick = onProfileClick,
                onPlaylistClick = {
                    selectedPlaylist = it
                    onPlaylistClick(it)
                },
                onVideoClick = onVideoClick,
            )
        } else {
            PlaylistDetails(
                contentPadding = detailContentPadding,
                playlist = playlist,
                state = playlistState,
                session = session,
                onBack = { selectedPlaylist = null },
                onRetry = { onPlaylistClick(playlist) },
                onVideoClick = onVideoClick,
            )
        }
    }
}

private enum class LibraryCategory {
    Recent,
    Downloads,
    Playlists,
}

@Composable
private fun LibraryOverview(
    contentPadding: PaddingValues,
    session: YouTubeSession?,
    libraryState: LibraryState,
    onRefresh: () -> Unit,
    onProfileClick: () -> Unit,
    onPlaylistClick: (LibraryPlaylist) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(LibraryCategory.Recent) }
    val library = (libraryState as? LibraryState.Success)?.library

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            AccountHeader(
                session = session,
                onProfileClick = onProfileClick,
                onRefresh = onRefresh,
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(
                    title = stringResource(R.string.library_history),
                    onClick = onRefresh,
                )
                when (libraryState) {
                    LibraryState.Loading -> LoadingRow()
                    is LibraryState.Error -> InlineError(
                        message = libraryState.message,
                        onRetry = onRefresh,
                    )
                    is LibraryState.Success -> {
                        if (libraryState.library.history.isEmpty()) {
                            Text(
                                text = stringResource(R.string.library_history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                            ) {
                                items(
                                    items = libraryState.library.history,
                                    key = { it.id },
                                ) { video ->
                                    HistoryVideoCard(
                                        video = video,
                                        onClick = { onVideoClick(video) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == LibraryCategory.Recent,
                            onClick = { selectedCategory = LibraryCategory.Recent },
                            label = { Text(stringResource(R.string.library_recent)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedCategory == LibraryCategory.Downloads,
                            onClick = { selectedCategory = LibraryCategory.Downloads },
                            label = { Text(stringResource(R.string.library_downloads)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedCategory == LibraryCategory.Playlists,
                            onClick = { selectedCategory = LibraryCategory.Playlists },
                            label = { Text(stringResource(R.string.library_playlists)) },
                        )
                    }
                }
            }
        }

        when (selectedCategory) {
            LibraryCategory.Downloads -> {
                item {
                    EmptyLibraryState(
                        icon = Icons.Rounded.Download,
                        message = stringResource(R.string.library_downloads_empty),
                    )
                }
            }

            LibraryCategory.Recent,
            LibraryCategory.Playlists,
            -> when (libraryState) {
                LibraryState.Loading -> item { LoadingRow() }
                is LibraryState.Error -> item {
                    InlineError(libraryState.message, onRefresh)
                }
                is LibraryState.Success -> {
                    if (library?.playlists.isNullOrEmpty()) {
                        item {
                            EmptyLibraryState(
                                icon = Icons.Rounded.VideoLibrary,
                                message = stringResource(R.string.library_playlists_empty),
                            )
                        }
                    } else {
                        val playlists = if (selectedCategory == LibraryCategory.Recent) {
                            library!!.playlists.take(5)
                        } else {
                            library!!.playlists
                        }
                        items(
                            items = playlists,
                            key = { it.id },
                        ) { playlist ->
                            PlaylistRow(
                                playlist = playlist,
                                onClick = { onPlaylistClick(playlist) },
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun AccountHeader(
    session: YouTubeSession?,
    onProfileClick: () -> Unit,
    onRefresh: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onProfileClick)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.library_account),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = session?.accountName ?: stringResource(R.string.library_sign_in),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_retry),
                )
            }
            IconButton(onClick = onProfileClick) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.action_profile),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccountAvatar(session = session, size = 72.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = session?.accountName ?: stringResource(R.string.library_sign_in),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val handle = session?.accountHandle ?: session?.accountEmail
                if (!handle.isNullOrBlank()) {
                    Text(
                        text = handle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onProfileClick,
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.library_manage_profile),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onRefresh,
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.library_refresh),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AccountAvatar(
    session: YouTubeSession?,
    size: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (!session?.avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = session?.avatarUrl,
                contentDescription = session?.accountName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = session?.initials ?: "Y",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun SectionTitle(
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "›",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryVideoCard(
    video: VideoItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(190.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.55f)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (!video.durationText.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                ) {
                    Text(
                        text = video.durationText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Text(
            text = video.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = video.channelName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: LibraryPlaylist,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(148.dp)
                .aspectRatio(1.45f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (!playlist.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = playlist.thumbnailUrl,
                    contentDescription = playlist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .padding(5.dp)
                        .size(18.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = playlist.subtitle ?: stringResource(R.string.library_playlist_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = stringResource(R.string.library_playlist_options),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlaylistDetails(
    contentPadding: PaddingValues,
    playlist: LibraryPlaylist,
    state: PlaylistState?,
    session: YouTubeSession?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
) {
    var videoFilter by remember(playlist.id) { mutableStateOf(PlaylistVideoFilter.All) }
    val success = state as? PlaylistState.Success
    val videos = success?.videos.orEmpty().filter { video ->
        when (videoFilter) {
            PlaylistVideoFilter.All, PlaylistVideoFilter.Videos -> true
            PlaylistVideoFilter.Shorts -> video.durationText?.let(::durationSeconds)?.let { it <= 60 } == true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.library_playlist_options),
                    )
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.55f)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (!playlist.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = playlist.thumbnailUrl,
                        contentDescription = playlist.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(64.dp),
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = success?.playlist?.title ?: playlist.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AccountAvatar(session = session, size = 34.dp)
                    Text(
                        text = session?.accountName ?: stringResource(R.string.library_owner),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = listOfNotNull(
                        stringResource(R.string.library_playlist_label),
                        playlist.subtitle,
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Button(
                onClick = { videos.firstOrNull()?.let(onVideoClick) },
                enabled = videos.isNotEmpty(),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.library_play_all))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaylistVideoFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = videoFilter == filter,
                        onClick = { videoFilter = filter },
                        label = {
                            Text(
                                stringResource(
                                    when (filter) {
                                        PlaylistVideoFilter.All -> R.string.library_filter_all
                                        PlaylistVideoFilter.Videos -> R.string.library_filter_videos
                                        PlaylistVideoFilter.Shorts -> R.string.library_filter_shorts
                                    },
                                ),
                            )
                        },
                        trailingIcon = if (videoFilter == filter) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
        when (state) {
            null, PlaylistState.Loading -> item { LoadingRow() }
            is PlaylistState.Error -> item { InlineError(state.message, onRetry) }
            is PlaylistState.Success -> {
                if (videos.isEmpty()) {
                    item {
                        EmptyLibraryState(
                            icon = Icons.Rounded.VideoLibrary,
                            message = stringResource(R.string.library_playlist_empty),
                        )
                    }
                } else {
                    items(videos, key = { it.id }) { video ->
                        PlaylistVideoRow(video = video, onClick = { onVideoClick(video) })
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

private enum class PlaylistVideoFilter {
    All,
    Videos,
    Shorts,
}

@Composable
private fun PlaylistVideoRow(
    video: VideoItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(142.dp)
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (!video.durationText.isNullOrBlank()) {
                Text(
                    text = video.durationText,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = video.channelName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            video.metadataText?.let { metadata ->
                Text(
                    text = metadata,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = stringResource(R.string.library_playlist_options),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun InlineError(
    message: String,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            OutlinedButton(onClick = onRetry, shape = CircleShape) {
                Text(text = stringResource(R.string.action_retry))
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(38.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun durationSeconds(duration: String): Int? =
    duration.split(":")
        .mapNotNull(String::toIntOrNull)
        .takeIf { it.size == duration.count { character -> character == ':' } + 1 }
        ?.fold(0) { total, part -> total * 60 + part }
