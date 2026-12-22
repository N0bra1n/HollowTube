package com.nobrain.hollowtube.data.history

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import com.nobrain.hollowtube.data.innertube.VideoItem

class WatchHistoryRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "hollowtube_watch_history",
        Context.MODE_PRIVATE,
    )

    fun getHistory(): List<VideoItem> =
        decode(preferences.getString(HISTORY_KEY, null))

    fun record(video: VideoItem): List<VideoItem> {
        val history = (listOf(video) + getHistory().filterNot { it.id == video.id })
            .take(MAX_HISTORY_ITEMS)
        val serialized = JSONArray().apply {
            history.forEach { item -> put(item.toJson()) }
        }
        preferences.edit().putString(HISTORY_KEY, serialized.toString()).apply()
        return history
    }

    private fun decode(serialized: String?): List<VideoItem> {
        if (serialized.isNullOrBlank()) return emptyList()
        val array = JSONArray(serialized)
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            VideoItem(
                id = id,
                title = item.optString("title"),
                channelName = item.optString("channelName"),
                thumbnailUrl = item.optString("thumbnailUrl"),
                channelAvatarUrl = item.optNullableString("channelAvatarUrl"),
                metadataText = item.optNullableString("metadataText"),
                durationText = item.optNullableString("durationText"),
                isMix = item.optBoolean("isMix"),
                mixPlaylistId = item.optNullableString("mixPlaylistId"),
                channelId = item.optNullableString("channelId"),
            )
        }
    }

    private fun VideoItem.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("channelName", channelName)
        .put("thumbnailUrl", thumbnailUrl)
        .putNullable("channelAvatarUrl", channelAvatarUrl)
        .putNullable("metadataText", metadataText)
        .putNullable("durationText", durationText)
        .put("isMix", isMix)
        .putNullable("mixPlaylistId", mixPlaylistId)
        .putNullable("channelId", channelId)

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    private fun JSONObject.putNullable(key: String, value: String?): JSONObject =
        put(key, value ?: JSONObject.NULL)

    private companion object {
        const val HISTORY_KEY = "videos"
        const val MAX_HISTORY_ITEMS = 100
    }
}
