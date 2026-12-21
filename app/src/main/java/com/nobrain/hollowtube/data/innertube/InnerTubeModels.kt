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
