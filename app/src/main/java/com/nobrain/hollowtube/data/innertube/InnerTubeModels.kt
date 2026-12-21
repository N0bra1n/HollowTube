package com.nobrain.hollowtube.data.innertube

/**
 * Елемент відео зі стрічки рекомендацій YouTube InnerTube.
 */
data class VideoItem(
    val id: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val channelAvatarUrl: String? = null,
    val metadataText: String? = null,
    val durationText: String? = null,
)

data class VideoPlaybackStreams(
    val videoUrl: String,
    val audioUrl: String,
)

data class LibraryPlaylist(
    val id: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val subtitle: String? = null,
)

data class YouTubeLibrary(
    val history: List<VideoItem> = emptyList(),
    val playlists: List<LibraryPlaylist> = emptyList(),
)

sealed interface LibraryState {
    data object Loading : LibraryState
    data class Success(val library: YouTubeLibrary) : LibraryState
    data class Error(val message: String) : LibraryState
}

sealed interface PlaylistState {
    data object Loading : PlaylistState
    data class Success(
        val playlist: LibraryPlaylist,
        val videos: List<VideoItem>,
    ) : PlaylistState
    data class Error(val message: String) : PlaylistState
}

/**
 * Стан головної стрічки рекомендацій.
 */
sealed interface HomeFeedState {
    data object Loading : HomeFeedState
    data class Success(
        val videos: List<VideoItem>,
        val isPersonalized: Boolean,
    ) : HomeFeedState
    data class Error(val message: String) : HomeFeedState
}
