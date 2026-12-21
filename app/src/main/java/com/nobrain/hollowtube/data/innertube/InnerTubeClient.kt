package com.nobrain.hollowtube.data.innertube

import android.util.Log
import com.nobrain.hollowtube.data.auth.YouTubeAccountProfile
import com.nobrain.hollowtube.data.auth.YouTubeSession
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Легкий клієнт YouTube InnerTube API для отримання даних акаунта,
 * списку доступних профілів/каналів (Brand Accounts)
 * та головної стрічки рекомендацій (`FEwhat_to_watch`).
 */
object InnerTubeClient {
    private const val TAG = "InnerTubeClient"
    private const val WEB_CLIENT_NAME = "WEB"
    private const val WEB_CLIENT_NAME_HEADER = "1"
    private const val WEB_CLIENT_VERSION = "2.20250312.04.00"
    private const val ANDROID_CLIENT_VERSION = "20.14.43"
    private const val ANDROID_USER_AGENT =
        "com.google.android.youtube/20.14.43 (Linux; U; Android 15; en_US; Mobile; Build/AP3A.241005.015)"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
    private const val LIBRARY_HISTORY_LIMIT = 20

    /**
     * Завантажує ім'я, handle, email та аватар активного YouTube акаунта.
     */
    fun fetchAccountInfo(session: YouTubeSession): YouTubeSession? = runCatching {
        val body = JSONObject().apply {
            put("context", buildWebContext(session))
        }
        val response = post(
            endpoint = "https://www.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false",
            body = body,
            session = session,
        ) ?: return@runCatching null

        val header = response
            .optJSONArray("actions")
            ?.optJSONObject(0)
            ?.optJSONObject("openPopupAction")
            ?.optJSONObject("popup")
            ?.optJSONObject("multiPageMenuRenderer")
            ?.optJSONObject("header")
            ?.optJSONObject("activeAccountHeaderRenderer")
            ?: findObjectByKey(response, "activeAccountHeaderRenderer")
            ?: findObjectByKey(response, "googleAccountHeaderRenderer")

        if (header == null) {
            Log.w(TAG, "account_menu: header not found")
            return@runCatching null
        }

        val name = extractText(header.optJSONObject("accountName"))
            ?: extractText(header.optJSONObject("name"))
        val handle = extractText(header.optJSONObject("channelHandle"))
        val email = extractText(header.optJSONObject("email"))
        val avatar = extractBestThumbnail(header.optJSONObject("accountPhoto"))

        Log.d(TAG, "account_menu success: name=$name handle=$handle hasAvatar=${!avatar.isNullOrBlank()}")

        session.copy(
            accountName = name ?: session.accountName,
            accountEmail = email ?: session.accountEmail,
            accountHandle = handle ?: session.accountHandle,
            avatarUrl = normalizeUrl(avatar) ?: session.avatarUrl,
        )
    }.onFailure {
        Log.e(TAG, "fetchAccountInfo failed", it)
    }.getOrNull()

    /**
     * Завантажує список усіх профілів/каналів (основний + Brand Accounts),
     * прив'язаних до поточного Google акаунта.
     */
    fun fetchAccountList(session: YouTubeSession): List<YouTubeAccountProfile> = runCatching {
        val body = JSONObject().apply {
            put("context", buildWebContext(session))
        }
        val response = post(
            endpoint = "https://www.youtube.com/youtubei/v1/account/accounts_list?prettyPrint=false",
            body = body,
            session = session,
        ) ?: return@runCatching emptyList()

        val result = mutableListOf<YouTubeAccountProfile>()
        val seenIds = mutableSetOf<String>()
        collectAccountItems(response, result, seenIds)
        Log.d(TAG, "fetchAccountList found ${result.size} profiles")
        result
    }.onFailure {
        Log.e(TAG, "fetchAccountList failed", it)
    }.getOrDefault(emptyList())

    /**
     * Завантажує стрічку рекомендацій `FEwhat_to_watch`.
     * Якщо `FEwhat_to_watch` повертає порожній екран (наприклад, без входу або без історії переглядів),
     * автоматично переходить на `FEtrending` або популярний пошуковий запит.
     */
    fun fetchHomeFeed(session: YouTubeSession?): Result<List<VideoItem>> = runCatching {
        val collected = LinkedHashMap<String, VideoItem>()

        // 1. Персональна / головна стрічка
        val homeResponse = post(
            endpoint = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
            body = JSONObject().apply {
                put("context", buildWebContext(session))
                put("browseId", "FEwhat_to_watch")
            },
            session = session,
        )
        if (homeResponse != null) {
            collectVideos(homeResponse, collected)
        }
        if (collected.isNotEmpty()) {
            Log.d(TAG, "fetchHomeFeed: ${collected.size} videos from FEwhat_to_watch (personalized=${session != null}, pageId=${session?.pageId})")
            return@runCatching collected.values.toList()
        }

        // 2. Fallback: пошук актуальних відео для стартової стрічки
        val searchResponse = post(
            endpoint = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false",
            body = JSONObject().apply {
                put("context", buildWebContext(session))
                put("query", "музика кліпи 2026")
            },
            session = session,
        )
        if (searchResponse != null) {
            collectVideos(searchResponse, collected)
        }
        Log.d(TAG, "fetchHomeFeed: ${collected.size} videos from search fallback")
        collected.values.toList()
    }.onFailure {
        Log.e(TAG, "fetchHomeFeed failed", it)
    }

    fun fetchLibrary(session: YouTubeSession): Result<YouTubeLibrary> = runCatching {
        val libraryResponse = post(
            endpoint = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
            body = JSONObject()
                .put("context", buildWebContext(session))
                .put("browseId", "FElibrary"),
            session = session,
        ) ?: throw IllegalStateException("YouTube did not return the library")

        val historyResponse = post(
            endpoint = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
            body = JSONObject()
                .put("context", buildWebContext(session))
                .put("browseId", "FEhistory"),
            session = session,
        )
        val history = LinkedHashMap<String, VideoItem>()
        collectVideos(historyResponse, history)
        val playlists = LinkedHashMap<String, LibraryPlaylist>()
        collectLibraryPlaylists(libraryResponse, playlists)
        YouTubeLibrary(
            history = history.values.take(LIBRARY_HISTORY_LIMIT),
            playlists = playlists.values.toList(),
        )
    }.onFailure {
        Log.e(TAG, "fetchLibrary failed", it)
    }

    fun fetchPlaylist(
        session: YouTubeSession,
        playlist: LibraryPlaylist,
    ): Result<PlaylistState.Success> = runCatching {
        val browseId = when {
            playlist.id == "LL" || playlist.id == "WL" -> playlist.id
            playlist.id.startsWith("VL") -> playlist.id
            else -> "VL${playlist.id}"
        }
        val response = post(
            endpoint = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
            body = JSONObject()
                .put("context", buildWebContext(session))
                .put("browseId", browseId),
            session = session,
        ) ?: throw IllegalStateException("YouTube did not return this playlist")

        val videos = LinkedHashMap<String, VideoItem>()
        collectVideos(response, videos)
        val metadata = findObjectByKey(response, "playlistMetadataRenderer")
        val title = metadata?.optString("title")?.takeIf { it.isNotBlank() } ?: playlist.title
        PlaylistState.Success(
            playlist = playlist.copy(title = title),
            videos = videos.values.toList(),
        )
    }.onFailure {
        Log.e(TAG, "fetchPlaylist failed", it)
    }

    fun fetchVideoPlaybackStreams(
        videoId: String,
    ): Result<VideoPlaybackStreams> = runCatching {
        require(videoId.matches(Regex("[A-Za-z0-9_-]{11}"))) { "Invalid YouTube video ID" }
        val body = JSONObject()
            .put("context", buildAndroidContext())
            .put("videoId", videoId)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
        val connection = (URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "*/*")
            setRequestProperty("User-Agent", ANDROID_USER_AGENT)
            setRequestProperty("Origin", YouTubeSession.YOUTUBE_ORIGIN)
            setRequestProperty("Referer", "${YouTubeSession.YOUTUBE_ORIGIN}/")
            setRequestProperty("X-Youtube-Client-Name", "3")
            setRequestProperty("X-Youtube-Client-Version", ANDROID_CLIENT_VERSION)
        }
        val response = try {
            connection.outputStream.use { output ->
                output.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { reader -> reader.readText() }
                    ?.take(300)
                throw IllegalStateException("YouTube player request failed with HTTP $code: $detail")
            }
            JSONObject(connection.inputStream.bufferedReader().use { reader -> reader.readText() })
        } finally {
            connection.disconnect()
        }

        val playability = response.optJSONObject("playabilityStatus")
        val status = playability?.optString("status")
        check(status == "OK") {
            playability?.optString("reason")?.takeIf(String::isNotBlank)
                ?: "YouTube cannot play this video"
        }
        val formats = response.optJSONObject("streamingData")
            ?.optJSONArray("adaptiveFormats")
            ?: throw IllegalStateException("YouTube returned no playback formats")
        val entries = (0 until formats.length())
            .mapNotNull { formats.optJSONObject(it) }
            .filter { !it.optString("url").isNullOrBlank() }
        val videoCandidates = entries
            .filter { it.optString("mimeType").startsWith("video/mp4") }
            .distinctBy { it.optString("url") }
            .sortedByDescending { it.optInt("height", 0) }
            .let { formats ->
                formats.filter { it.optInt("height", 0) <= 360 }.ifEmpty { formats }
            }
        val videoFormat = videoCandidates.firstOrNull {
            isPlaybackStreamAvailable(it, "video")
        } ?: throw IllegalStateException("YouTube returned no reachable compatible video stream")
        val audioCandidates = entries
            .filter { it.optString("mimeType").startsWith("audio/mp4") }
            .distinctBy { it.optString("url") }
            .sortedByDescending { it.optInt("audioBitrate", 0) }
        val audioFormat = audioCandidates.firstOrNull {
            isPlaybackStreamAvailable(it, "audio")
        } ?: throw IllegalStateException("YouTube returned no reachable compatible audio stream")

        val videoUrl = videoFormat.getString("url")
        val audioUrl = audioFormat.getString("url")
        VideoPlaybackStreams(videoUrl = videoUrl, audioUrl = audioUrl)
    }.onFailure {
        Log.e(TAG, "fetchVideoPlaybackStreams failed for videoId=$videoId", it)
    }

    private fun isPlaybackStreamAvailable(format: JSONObject, type: String): Boolean {
        val itag = format.optInt("itag", -1)
        val connection = (URL(format.getString("url")).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Range", "bytes=0-65535")
            setRequestProperty("User-Agent", ANDROID_USER_AGENT)
            setRequestProperty("Origin", YouTubeSession.YOUTUBE_ORIGIN)
            setRequestProperty("Referer", "${YouTubeSession.YOUTUBE_ORIGIN}/")
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Encoding", "identity")
        }
        return try {
            val status = connection.responseCode
            val available = status in 200..299
            if (!available) {
                Log.w(TAG, "$type stream itag=$itag unavailable: HTTP $status")
            }
            available
        } catch (error: Exception) {
            Log.w(TAG, "$type stream itag=$itag probe failed", error)
            false
        } finally {
            connection.disconnect()
        }
    }

    private fun buildAndroidContext(): JSONObject {
        val client = JSONObject()
            .put("clientName", "ANDROID")
            .put("clientVersion", ANDROID_CLIENT_VERSION)
            .put("hl", "uk")
            .put("gl", "UA")
            .put("androidSdkVersion", 35)
            .put("osName", "Android")
            .put("osVersion", "15")
            .put("platform", "MOBILE")
        return JSONObject().put("client", client)
    }

    private fun buildWebContext(session: YouTubeSession?): JSONObject {
        val client = JSONObject()
            .put("clientName", WEB_CLIENT_NAME)
            .put("clientVersion", WEB_CLIENT_VERSION)
            .put("hl", "uk")
            .put("gl", "UA")
            .put("platform", "DESKTOP")
            .put("userAgent", USER_AGENT)
            .apply {
                if (!session?.visitorData.isNullOrBlank()) {
                    put("visitorData", session.visitorData)
                }
            }

        return JSONObject().put("client", client).apply {
            if (!session?.pageId.isNullOrBlank()) {
                put("user", JSONObject().put("onBehalfOfUser", session.pageId))
            }
        }
    }

    private fun post(
        endpoint: String,
        body: JSONObject,
        session: YouTubeSession?,
    ): JSONObject? {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "*/*")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Origin", YouTubeSession.YOUTUBE_ORIGIN)
            setRequestProperty("Referer", "${YouTubeSession.YOUTUBE_ORIGIN}/")
            setRequestProperty("X-Origin", YouTubeSession.YOUTUBE_ORIGIN)
            setRequestProperty("X-Youtube-Client-Name", WEB_CLIENT_NAME_HEADER)
            setRequestProperty("X-Youtube-Client-Version", WEB_CLIENT_VERSION)
            if (session != null) {
                setRequestProperty("Cookie", session.cookie)
                setRequestProperty("Authorization", session.buildSapisidHashHeader())
                setRequestProperty("X-Goog-AuthUser", "0")
                if (!session.pageId.isNullOrBlank()) {
                    setRequestProperty("X-Goog-PageId", session.pageId)
                }
                if (!session.visitorData.isNullOrBlank()) {
                    setRequestProperty("X-Goog-Visitor-Id", session.visitorData)
                }
            }
        }

        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        if (code !in 200..299) {
            val errBody = conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(300)
            val browseId = body.optString("browseId").takeIf { it.isNotBlank() }
            Log.e(TAG, "POST $endpoint browseId=$browseId returned HTTP $code: $errBody")
            return null
        }
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        return JSONObject(text)
    }

    private fun collectAccountItems(
        node: Any?,
        out: MutableList<YouTubeAccountProfile>,
        seenIds: MutableSet<String>,
    ) {
        when (node) {
            is JSONObject -> {
                val item = node.optJSONObject("accountItem")
                if (item != null) {
                    parseAccountItem(item)?.let { profile ->
                        if (seenIds.add(profile.id)) {
                            out.add(profile)
                        }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "accountItem") continue
                    collectAccountItems(node.opt(key), out, seenIds)
                }
            }

            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectAccountItems(node.opt(i), out, seenIds)
                }
            }
        }
    }

    private fun parseAccountItem(obj: JSONObject): YouTubeAccountProfile? {
        val name = extractText(obj.optJSONObject("accountName"))?.takeIf { it.isNotBlank() }
            ?: return null
        val handle = extractText(obj.optJSONObject("channelHandle"))
        val byline = extractText(obj.optJSONObject("accountByline"))
        val avatar = normalizeUrl(extractBestThumbnail(obj.optJSONObject("accountPhoto")))
        val isSelected = obj.optBoolean("isSelected", false)

        var pageId: String? = null
        var dataSyncId: String? = null

        val tokens = obj
            .optJSONObject("serviceEndpoint")
            ?.optJSONObject("selectActiveIdentityEndpoint")
            ?.optJSONArray("supportedTokens")

        if (tokens != null) {
            for (i in 0 until tokens.length()) {
                val token = tokens.optJSONObject(i) ?: continue
                token.optJSONObject("pageIdToken")?.optString("pageId")?.takeIf { it.isNotBlank() }?.let {
                    pageId = it
                }
                token.optJSONObject("datasyncIdToken")?.optString("datasyncIdToken")?.takeIf { it.isNotBlank() }?.let {
                    dataSyncId = it
                }
            }
        }

        val uniqueId = pageId ?: dataSyncId ?: handle ?: name
        return YouTubeAccountProfile(
            id = uniqueId,
            name = name,
            handle = handle,
            byline = byline,
            avatarUrl = avatar,
            pageId = pageId,
            dataSyncId = dataSyncId,
            isSelected = isSelected,
        )
    }

    private fun collectVideos(
        node: Any?,
        out: MutableMap<String, VideoItem>,
    ) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("videoRenderer")?.let { vr ->
                    parseVideoRenderer(vr)?.let { out.putIfAbsent(it.id, it) }
                }
                node.optJSONObject("compactVideoRenderer")?.let { cvr ->
                    parseVideoRenderer(cvr)?.let { out.putIfAbsent(it.id, it) }
                }
                node.optJSONObject("playlistVideoRenderer")?.let { pvr ->
                    parseVideoRenderer(pvr)?.let { out.putIfAbsent(it.id, it) }
                }
                node.optJSONObject("lockupViewModel")?.let { lvm ->
                    parseLockupViewModel(lvm)?.let { out.putIfAbsent(it.id, it) }
                }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (
                        key == "videoRenderer" ||
                        key == "compactVideoRenderer" ||
                        key == "playlistVideoRenderer" ||
                        key == "lockupViewModel"
                    ) continue
                    collectVideos(node.opt(key), out)
                }
            }

            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectVideos(node.opt(i), out)
                }
            }
        }
    }

    private fun collectLibraryPlaylists(
        node: Any?,
        out: MutableMap<String, LibraryPlaylist>,
    ) {
        when (node) {
            is JSONObject -> {
                listOf("playlistRenderer", "gridPlaylistRenderer", "compactPlaylistRenderer")
                    .forEach { key ->
                        node.optJSONObject(key)?.let(::parsePlaylistRenderer)?.let { playlist ->
                            out.putIfAbsent(playlist.id, playlist)
                        }
                    }
                node.optJSONObject("lockupViewModel")
                    ?.let(::parsePlaylistLockup)
                    ?.let { out.putIfAbsent(it.id, it) }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (
                        key == "playlistRenderer" ||
                        key == "gridPlaylistRenderer" ||
                        key == "compactPlaylistRenderer" ||
                        key == "lockupViewModel"
                    ) continue
                    collectLibraryPlaylists(node.opt(key), out)
                }
            }

            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectLibraryPlaylists(node.opt(i), out)
                }
            }
        }
    }

    private fun parsePlaylistRenderer(obj: JSONObject): LibraryPlaylist? {
        val id = obj.optString("playlistId").takeIf { it.isNotBlank() } ?: return null
        val title = extractText(obj.optJSONObject("title"))?.takeIf { it.isNotBlank() } ?: return null
        val thumbnail = normalizeUrl(findThumbnailUrl(obj))
        val subtitle = extractText(obj.optJSONObject("videoCountText"))
            ?: extractText(obj.optJSONObject("shortBylineText"))
        return LibraryPlaylist(id, title, thumbnail, subtitle)
    }

    private fun parsePlaylistLockup(obj: JSONObject): LibraryPlaylist? {
        val contentType = obj.optString("contentType")
        if (contentType.isNotBlank() && contentType != "LOCKUP_CONTENT_TYPE_PLAYLIST") return null
        val id = obj.optString("contentId").takeIf { it.isNotBlank() } ?: return null
        val metadata = obj.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
            ?: return null
        val title = metadata.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: return null
        val subtitle = metadata.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
            ?.optJSONObject(0)
            ?.optJSONArray("metadataParts")
            ?.optJSONObject(0)
            ?.optJSONObject("text")
            ?.optString("content")
            ?.takeIf { it.isNotBlank() }
        val thumbnail = normalizeUrl(findThumbnailUrl(obj))
        return LibraryPlaylist(id, title, thumbnail, subtitle)
    }

    private fun findThumbnailUrl(node: Any?): String? {
        if (node !is JSONObject) return null
        val direct = extractBestThumbnailFromSources(node.optJSONArray("thumbnails"))
            ?: extractBestThumbnailFromSources(node.optJSONArray("sources"))
            ?: extractBestThumbnail(node.optJSONObject("thumbnail"))
        if (direct != null) return direct

        val preferredKeys = listOf(
            "thumbnailRenderer",
            "thumbnail",
            "thumbnailViewModel",
            "contentImage",
            "image",
        )
        for (key in preferredKeys) {
            findThumbnailUrl(node.opt(key))?.let { return it }
        }
        val keys = node.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key in preferredKeys) continue
            findThumbnailUrl(node.opt(key))?.let { return it }
        }
        return null
    }

    private fun parseVideoRenderer(obj: JSONObject): VideoItem? {
        val videoId = obj.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = extractText(obj.optJSONObject("title"))?.takeIf { it.isNotBlank() } ?: return null
        val channelName = extractText(obj.optJSONObject("ownerText"))
            ?: extractText(obj.optJSONObject("longBylineText"))
            ?: extractText(obj.optJSONObject("shortBylineText"))
            ?: "YouTube"

        val thumbnail = normalizeUrl(extractBestThumbnail(obj.optJSONObject("thumbnail")))
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val avatar = normalizeUrl(
            extractBestThumbnail(
                obj.optJSONObject("channelThumbnailSupportedRenderers")
                    ?.optJSONObject("channelThumbnailWithLinkRenderer")
                    ?.optJSONObject("thumbnail"),
            ),
        )

        val views = extractText(obj.optJSONObject("shortViewCountText"))
            ?: extractText(obj.optJSONObject("viewCountText"))
        val published = extractText(obj.optJSONObject("publishedTimeText"))
        val metadata = listOfNotNull(views, published)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
            .takeIf { it.isNotBlank() }

        val duration = extractText(obj.optJSONObject("lengthText"))

        return VideoItem(
            id = videoId,
            title = title,
            channelName = channelName,
            thumbnailUrl = thumbnail,
            channelAvatarUrl = avatar,
            metadataText = metadata,
            durationText = duration,
        )
    }

    private fun parseLockupViewModel(obj: JSONObject): VideoItem? {
        val videoId = obj.optString("contentId").takeIf { it.length == 11 } ?: return null
        val contentType = obj.optString("contentType")
        if (contentType.isNotBlank() && contentType != "LOCKUP_CONTENT_TYPE_VIDEO") {
            return null
        }

        val metadataView = obj.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
            ?: return null
        val title = metadataView.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: return null

        val metadataRows = metadataView
            .optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")

        var channelName = "YouTube"
        val extraParts = mutableListOf<String>()
        if (metadataRows != null) {
            for (r in 0 until metadataRows.length()) {
                val parts = metadataRows.optJSONObject(r)?.optJSONArray("metadataParts") ?: continue
                for (p in 0 until parts.length()) {
                    val content = parts.optJSONObject(p)?.optJSONObject("text")?.optString("content")
                        ?.takeIf { it.isNotBlank() } ?: continue
                    if (r == 0 && p == 0) {
                        channelName = content
                    } else {
                        extraParts.add(content)
                    }
                }
            }
        }

        val imageObj = obj.optJSONObject("contentImage")?.optJSONObject("thumbnailViewModel")
        val thumbnail = normalizeUrl(
            extractBestThumbnailFromSources(
                imageObj?.optJSONObject("image")?.optJSONArray("sources"),
            ),
        ) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val duration = findObjectByKey(imageObj, "thumbnailBadgeViewModel")
            ?.optString("text")
            ?.takeIf { it.isNotBlank() }

        val avatar = normalizeUrl(
            extractBestThumbnailFromSources(
                metadataView.optJSONObject("image")
                    ?.optJSONObject("decoratedAvatarViewModel")
                    ?.optJSONObject("avatar")
                    ?.optJSONObject("avatarViewModel")
                    ?.optJSONObject("image")
                    ?.optJSONArray("sources"),
            ),
        )

        return VideoItem(
            id = videoId,
            title = title,
            channelName = channelName,
            thumbnailUrl = thumbnail,
            channelAvatarUrl = avatar,
            metadataText = extraParts.joinToString(" • ").takeIf { it.isNotBlank() },
            durationText = duration,
        )
    }

    private fun extractText(obj: JSONObject?): String? {
        if (obj == null) return null
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return null
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text") ?: "")
            }
        }.takeIf { it.isNotBlank() }
    }

    private fun extractBestThumbnail(obj: JSONObject?): String? =
        extractBestThumbnailFromSources(obj?.optJSONArray("thumbnails"))

    private fun extractBestThumbnailFromSources(arr: JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val url = item.optString("url").takeIf { it.isNotBlank() } ?: continue
            val width = item.optInt("width", 0)
            if (width >= bestWidth) {
                bestWidth = width
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun findObjectByKey(node: Any?, targetKey: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey)) {
                    node.optJSONObject(targetKey)?.let { return it }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findObjectByKey(node.opt(keys.next()), targetKey)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findObjectByKey(node.opt(i), targetKey)?.let { return it }
                }
            }
        }
        return null
    }

    private fun normalizeUrl(url: String?): String? = when {
        url.isNullOrBlank() -> null
        url.startsWith("//") -> "https:$url"
        else -> url
    }
}
