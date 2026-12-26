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
    val isMix: Boolean = false,
    val mixPlaylistId: String? = null,
    val channelId: String? = null,
)

data class ChannelProfile(
    val id: String,
    val name: String,
    val handle: String? = null,
    val description: String? = null,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val subscriberCount: String? = null,
    val videoCount: String? = null,
    val isArtist: Boolean = false,
    val isSubscribed: Boolean? = null,
    val videos: List<VideoItem> = emptyList(),
)

sealed interface ChannelProfileState {
    data object Loading : ChannelProfileState
    data class Success(val profile: ChannelProfile) : ChannelProfileState
    data class Error(val message: String) : ChannelProfileState
}

data class VideoPlaybackStreams(
    val videoUrl: String,
    val audioUrl: String,
    val qualities: List<VideoQualityTrack> = emptyList(),
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val captionTracks: List<CaptionTrackOption> = emptyList(),
    val title: String? = null,
    val author: String? = null,
    val description: String? = null,
    val viewCount: String? = null,
    val publishDate: String? = null,
    val durationSeconds: Long? = null,
    val playbackUserAgent: String = "",
    val isMuxedProgressive: Boolean = false,
    val loudnessDb: Double? = null,
)

data class VideoChapter(
    val title: String,
    val startSeconds: Long,
    val thumbnailUrl: String? = null,
)

data class SponsorSegment(
    val startSeconds: Double,
    val endSeconds: Double,
)

data class VideoMetadata(
    val title: String? = null,
    val author: String? = null,
    val viewCount: String? = null,
    val likeCount: String? = null,
    val likeStatus: String? = null,
    val commentCount: String? = null,
    val savedCount: String? = null,
)

data class VideoComment(
    val author: String,
    val text: String,
    val publishedTime: String? = null,
    val likeCount: String? = null,
    val avatarUrl: String? = null,
    val isPinned: Boolean = false,
    val pinnedText: String? = null,
    val isCreator: Boolean = false,
    val isHearted: Boolean = false,
    val creatorAvatarUrl: String? = null,
    val replyCountText: String? = null,
    val repliesContinuationToken: String? = null,
)

data class CommentsPage(
    val comments: List<VideoComment> = emptyList(),
    val continuationToken: String? = null,
)

data class VideoEngagement(
    val likeCount: String? = null,
    val likeStatus: String? = null,
    val channelSubscribed: Boolean? = null,
    val channelNotificationsEnabled: Boolean? = null,
    val commentCount: String? = null,
    val savedCount: String? = null,
    val commentsDisabled: Boolean = false,
    val commentsContinuationToken: String? = null,
    val comments: List<VideoComment> = emptyList(),
    val chapters: List<VideoChapter> = emptyList(),
)

data class ShortsPage(
    val videos: List<VideoItem>,
    val continuationToken: String? = null,
    val sequenceParams: String? = null,
)

data class VideoQualityTrack(
    val height: Int,
    val label: String,
    val url: String,
    val isHdr: Boolean = false,
)

data class AudioTrackOption(
    val id: String,
    val label: String,
    val languageCode: String,
    val url: String,
    val isOriginal: Boolean = false,
    val bitrate: Int = 0,
    val isStereo: Boolean = true,
    val isDrc: Boolean = false,
)

internal fun selectBestAudioTracks(candidates: List<AudioTrackOption>): List<AudioTrackOption> =
    candidates
        .sortedWith(
            compareByDescending<AudioTrackOption> { it.isStereo }
                .thenByDescending { !it.isDrc }
                .thenByDescending { it.bitrate },
        )
        .distinctBy { "${it.id}:${it.isOriginal}" }

internal fun selectInitialAudioTrack(tracks: List<AudioTrackOption>): AudioTrackOption? =
    tracks.firstOrNull(AudioTrackOption::isOriginal) ?: tracks.firstOrNull()

data class CaptionTrackOption(
    val id: String,
    val label: String,
    val languageCode: String,
    val url: String,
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

data class HomeFeedPage(
    val videos: List<VideoItem>,
    val shorts: List<VideoItem> = emptyList(),
    val continuationToken: String? = null,
)

/**
 * Стан головної стрічки рекомендацій.
 */
sealed interface HomeFeedState {
    data object Loading : HomeFeedState
    data class Success(
        val videos: List<VideoItem>,
        val shorts: List<VideoItem> = emptyList(),
        val isPersonalized: Boolean,
        val continuationToken: String? = null,
        val isLoadingMore: Boolean = false,
    ) : HomeFeedState
    data class Error(val message: String) : HomeFeedState
}

fun formatCompactCount(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val numeric = raw.toLongOrNull() ?: return raw
    return when {
        numeric >= 1_000_000_000L -> "${"%.1f".format(numeric / 1_000_000_000.0).replace(".0", "").replace('.', ',')} млрд"
        numeric >= 1_000_000L -> "${"%.1f".format(numeric / 1_000_000.0).replace(".0", "").replace('.', ',')} млн"
        numeric >= 1_000L -> "${numeric / 1_000L} тис."
        else -> numeric.toString()
    }
}

fun formatExactCount(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val numeric = raw.toLongOrNull() ?: return raw
    return "%,d".format(numeric).replace(',', ' ')
}
