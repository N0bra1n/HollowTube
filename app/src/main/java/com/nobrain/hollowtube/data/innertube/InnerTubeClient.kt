package com.nobrain.hollowtube.data.innertube

import android.util.Log
import com.nobrain.hollowtube.data.auth.YouTubeAccountProfile
import com.nobrain.hollowtube.data.auth.YouTubeSession
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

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

    fun fetchSearchResults(
        session: YouTubeSession?,
        query: String,
    ): Result<List<VideoItem>> = runCatching {
        val response = post(
            endpoint = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false",
            body = JSONObject()
                .put("context", buildWebContext(session))
                .put("query", query),
            session = session,
        ) ?: throw IllegalStateException("YouTube did not return search results")
        val videos = LinkedHashMap<String, VideoItem>()
        collectVideos(response, videos)
        videos.values.toList()
    }.onFailure {
        Log.e(TAG, "fetchSearchResults failed", it)
    }

    fun fetchShorts(
        session: YouTubeSession?,
    ): Result<List<VideoItem>> = fetchShortsPage(session).map { it.videos }

    fun fetchShortsPage(
        session: YouTubeSession?,
        continuationToken: String? = null,
        sequenceParams: String? = null,
        fallbackQueryIndex: Int = 0,
    ): Result<ShortsPage> = runCatching {
        val videos = LinkedHashMap<String, VideoItem>()
        var nextContinuation: String? = null
        var nextSequenceParams: String? = null

        if (continuationToken == null && sequenceParams == null && fallbackQueryIndex == 0) {
            val shortsPage = fetchShortsInitialData(session)
            if (shortsPage != null) {
                collectShortsVideos(shortsPage, videos)
                collectVideos(shortsPage, videos)
                nextContinuation = findStringByKey(shortsPage, "token")
                    ?: findStringByKey(shortsPage, "continuation")
                nextSequenceParams = findStringByKey(shortsPage, "sequenceParams")
                val pageText = shortsPage.toString()
                Log.d(
                    TAG,
                    "fetchShorts page collected=${videos.size} cont=${nextContinuation != null} seq=${nextSequenceParams != null} reelItem=${occurrences(pageText, "reelItemRenderer")} shortsLockup=${occurrences(pageText, "shortsLockupViewModel")}",
                )
            }
        }

        if ((continuationToken != null || sequenceParams != null) || (videos.size < 5 && (nextContinuation != null || nextSequenceParams != null))) {
            val seqBody = JSONObject().put("context", buildWebContext(session))
            val tokenToUse = continuationToken ?: nextContinuation
            val seqToUse = sequenceParams ?: nextSequenceParams
            if (!seqToUse.isNullOrBlank()) {
                seqBody.put("sequenceParams", seqToUse)
            }
            if (!tokenToUse.isNullOrBlank()) {
                seqBody.put("continuation", tokenToUse)
            }
            val seqResponse = post(
                endpoint = "https://www.youtube.com/youtubei/v1/reel/reel_watch_sequence?prettyPrint=false",
                body = seqBody,
                session = session,
            )
            if (seqResponse != null) {
                collectShortsVideos(seqResponse, videos)
                collectVideos(seqResponse, videos)
                nextContinuation = findStringByKey(seqResponse, "token")
                    ?: findStringByKey(seqResponse, "continuation")
                nextSequenceParams = findStringByKey(seqResponse, "sequenceParams")
            }
        }

        if (videos.size < 5) {
            val queries = listOf(
                "#shorts",
                "Shorts",
                "youtube shorts",
                "funny shorts",
                "trending shorts",
                "gaming shorts",
                "music shorts",
            )
            val query = queries[fallbackQueryIndex.mod(queries.size)]
            val searchBody = JSONObject()
                .put("context", buildWebContext(session))
                .put("query", query)
            if (!continuationToken.isNullOrBlank() && fallbackQueryIndex > 0) {
                searchBody.put("continuation", continuationToken)
            }
            val searchResponse = post(
                endpoint = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false",
                body = searchBody,
                session = session,
            )
            if (searchResponse != null) {
                collectShortsVideos(searchResponse, videos)
                collectVideos(searchResponse, videos)
                if (nextContinuation == null) {
                    nextContinuation = findStringByKey(searchResponse, "token")
                }
            }
        }

        ShortsPage(
            videos = videos.values.take(100).toList(),
            continuationToken = nextContinuation,
            sequenceParams = nextSequenceParams,
        )
    }.onFailure {
        Log.e(TAG, "fetchShortsPage failed", it)
    }

    fun fetchSearchSuggestions(query: String): Result<List<String>> = runCatching {
        val url = URL(
            "https://suggestqueries.google.com/complete/search" +
                "?client=firefox&ds=yt&hl=uk&gl=UA&q=${java.net.URLEncoder.encode(query, Charsets.UTF_8.name())}",
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
        }
        val code = connection.responseCode
        if (code !in 200..299) {
            throw IllegalStateException("Search suggestions request failed with HTTP $code")
        }
        val payload = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        val suggestions = payload.optJSONArray(1)
        (0 until (suggestions?.length() ?: 0))
            .mapNotNull { suggestions?.optString(it)?.takeIf(String::isNotBlank) }
            .distinct()
            .take(8)
    }.onFailure {
        Log.e(TAG, "fetchSearchSuggestions failed", it)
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

    private fun fetchPlayerResponse(videoId: String): JSONObject {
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
        return try {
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
    }

    fun fetchVideoMetadata(
        videoId: String,
    ): Result<VideoMetadata> = runCatching {
        val response = fetchPlayerResponse(videoId)
        val videoDetailsJson = response.optJSONObject("videoDetails")
        val microformat = response.optJSONObject("microformat")
            ?.optJSONObject("playerMicroformatRenderer")
        VideoMetadata(
            title = videoDetailsJson?.optString("title")?.takeIf { it.isNotBlank() },
            author = videoDetailsJson?.optString("author")?.takeIf { it.isNotBlank() }
                ?: microformat?.optString("ownerChannelName")?.takeIf { it.isNotBlank() },
            viewCount = videoDetailsJson?.optString("viewCount")?.takeIf { it.isNotBlank() }
                ?: microformat?.optString("viewCount")?.takeIf { it.isNotBlank() },
        )
    }.onFailure {
        Log.w(TAG, "fetchVideoMetadata failed for videoId=$videoId", it)
    }

    fun fetchVideoLikeCount(
        videoId: String,
        session: YouTubeSession? = null,
    ): Result<String?> = fetchVideoEngagement(videoId, session).map { it.likeCount }

    fun fetchVideoEngagement(
        videoId: String,
        session: YouTubeSession? = null,
    ): Result<VideoEngagement> = runCatching {
        require(videoId.matches(Regex("[A-Za-z0-9_-]{11}"))) { "Invalid YouTube video ID" }
        val body = JSONObject()
            .put("context", buildWebContext(session))
            .put("videoId", videoId)
        val response = post(
            endpoint = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false",
            body = body,
            session = session,
        ) ?: return@runCatching VideoEngagement()

        val likeCount = extractLikeCount(response)
        val commentsPanel = findCommentsEngagementPanel(response)
        val commentCount = extractCommentCount(response, commentsPanel)
        val continuationToken = extractCommentsContinuationToken(response, commentsPanel)
        val commentsDisabled = detectCommentsDisabled(response, commentsPanel)
        val teaserComments = extractTeaserComments(response)

        VideoEngagement(
            likeCount = likeCount,
            commentCount = commentCount,
            commentsDisabled = commentsDisabled,
            commentsContinuationToken = continuationToken,
            comments = teaserComments,
        )
    }.onFailure {
        Log.w(TAG, "fetchVideoEngagement failed for videoId=$videoId", it)
    }

    fun fetchVideoComments(
        continuationToken: String,
        session: YouTubeSession? = null,
    ): Result<List<VideoComment>> = runCatching {
        val body = JSONObject()
            .put("context", buildWebContext(session))
            .put("continuation", continuationToken)
        val response = post(
            endpoint = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false",
            body = body,
            session = session,
        ) ?: return@runCatching emptyList()
        extractCommentsFromResponse(response)
    }.onFailure {
        Log.w(TAG, "fetchVideoComments failed", it)
    }

    private fun findCommentsEngagementPanel(root: JSONObject): JSONObject? {
        val panels = root.optJSONArray("engagementPanels") ?: return null
        for (i in 0 until panels.length()) {
            val renderer = panels.optJSONObject(i)
                ?.optJSONObject("engagementPanelSectionListRenderer")
                ?: continue
            val panelId = renderer.optString("panelIdentifier")
            val targetId = renderer.optString("targetId")
            if (panelId == "engagement-panel-comments-section" ||
                targetId == "engagement-panel-comments-section"
            ) {
                return renderer
            }
        }
        return null
    }

    private fun extractCommentCount(root: JSONObject, commentsPanel: JSONObject?): String? {
        commentsPanel
            ?.optJSONObject("header")
            ?.optJSONObject("engagementPanelTitleHeaderRenderer")
            ?.optJSONObject("contextualInfo")
            ?.let(::extractText)
            ?.takeIf { it.isNotBlank() && it.any(Char::isDigit) }
            ?.let { return it }

        findObjectByKey(root, "commentsEntryPointHeaderRenderer")
            ?.optJSONObject("commentCount")
            ?.let(::extractText)
            ?.takeIf { it.isNotBlank() && it.any(Char::isDigit) }
            ?.let { return it }

        return null
    }

    private fun extractCommentsContinuationToken(
        root: JSONObject,
        commentsPanel: JSONObject?,
    ): String? {
        commentsPanel?.let { panel ->
            findObjectByKey(panel, "continuationCommand")
                ?.optString("token")
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
            findStringByKey(panel, "token")
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        findCommentItemSection(root)?.let { section ->
            findObjectByKey(section, "continuationCommand")
                ?.optString("token")
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        return null
    }

    private fun findCommentItemSection(node: Any?): JSONObject? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("itemSectionRenderer")?.let { section ->
                    val id = section.optString("sectionIdentifier")
                    if (id == "comment-item-section") return section
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findCommentItemSection(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findCommentItemSection(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    private fun detectCommentsDisabled(root: JSONObject, commentsPanel: JSONObject?): Boolean {
        val searchRoot = findCommentItemSection(root) ?: commentsPanel ?: return false
        val messageRenderer = findObjectByKey(searchRoot, "messageRenderer") ?: return false
        val message = extractText(messageRenderer.optJSONObject("text"))
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        return message.contains("вимкнено") ||
            message.contains("відключено") ||
            message.contains("отключены") ||
            message.contains("turned off") ||
            message.contains("disabled")
    }

    private fun extractTeaserComments(root: JSONObject): List<VideoComment> {
        val teaser = findObjectByKey(root, "commentsEntryPointTeaserRenderer") ?: return emptyList()
        val text = extractText(teaser.optJSONObject("teaserContent"))?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        val avatar = normalizeUrl(findThumbnailUrl(teaser.optJSONObject("teaserAvatar")))
        return listOf(
            VideoComment(
                author = "",
                text = text,
                avatarUrl = avatar,
            ),
        )
    }

    private fun extractCommentsFromResponse(root: JSONObject): List<VideoComment> {
        val out = mutableListOf<VideoComment>()
        val seen = mutableSetOf<String>()

        fun collectModern(node: Any?) {
            when (node) {
                is JSONObject -> {
                    node.optJSONObject("commentEntityPayload")?.let { payload ->
                        val props = payload.optJSONObject("properties")
                        val authorObj = payload.optJSONObject("author")
                        val toolbar = payload.optJSONObject("toolbar")
                        val text = props?.optJSONObject("content")
                            ?.optString("content")
                            ?.takeIf { it.isNotBlank() }
                        val author = authorObj?.optString("displayName")
                            ?.takeIf { it.isNotBlank() }
                            ?: "YouTube"
                        val publishedTime = props?.optString("publishedTime")?.takeIf { it.isNotBlank() }
                        val likeCount = toolbar?.optString("likeCountNotliked")
                            ?.takeIf { it.isNotBlank() && it.any(Char::isDigit) }
                        val avatarUrl = normalizeUrl(authorObj?.optString("avatarThumbnailUrl"))
                        if (text != null && seen.add("$author::$text")) {
                            out.add(
                                VideoComment(
                                    author = author,
                                    text = text,
                                    publishedTime = publishedTime,
                                    likeCount = likeCount,
                                    avatarUrl = avatarUrl,
                                ),
                            )
                        }
                    }
                    node.optJSONObject("commentRenderer")?.let { renderer ->
                        val text = extractText(renderer.optJSONObject("contentText"))
                            ?.takeIf { it.isNotBlank() }
                        val author = extractText(renderer.optJSONObject("authorText"))
                            ?.takeIf { it.isNotBlank() }
                            ?: "YouTube"
                        val publishedTime = extractText(renderer.optJSONObject("publishedTimeText"))
                            ?.takeIf { it.isNotBlank() }
                        val likeCount = extractText(renderer.optJSONObject("voteCount"))
                            ?.takeIf { it.isNotBlank() && it.any(Char::isDigit) }
                        val avatarUrl = normalizeUrl(findThumbnailUrl(renderer.optJSONObject("authorThumbnail")))
                        if (text != null && seen.add("$author::$text")) {
                            out.add(
                                VideoComment(
                                    author = author,
                                    text = text,
                                    publishedTime = publishedTime,
                                    likeCount = likeCount,
                                    avatarUrl = avatarUrl,
                                ),
                            )
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        collectModern(node.opt(keys.next()))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        collectModern(node.opt(i))
                    }
                }
            }
        }

        collectModern(root)
        return out
    }

    private fun extractLikeCount(root: JSONObject): String? {
        findObjectByKey(root, "likeCountEntity")
            ?.optString("likeCountIfIndifferentNumber")
            ?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
            ?.let { return it }

        findObjectByKey(root, "segmentedLikeDislikeButtonViewModel")
            ?.optJSONObject("likeButtonViewModel")
            ?.optJSONObject("likeButtonViewModel")
            ?.optJSONObject("toggleButtonViewModel")
            ?.optJSONObject("toggleButtonViewModel")
            ?.optJSONObject("defaultButtonViewModel")
            ?.optJSONObject("buttonViewModel")
            ?.optString("title")
            ?.takeIf { it.isNotBlank() && it.any(Char::isDigit) }
            ?.let { return it }

        val factoidResult = findFactoidLikeCount(root)
        if (!factoidResult.isNullOrBlank()) return factoidResult

        return null
    }

    private fun findFactoidLikeCount(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("factoidRenderer")?.let { factoid ->
                    val label = extractText(factoid.optJSONObject("label"))
                        ?.lowercase(Locale.ROOT)
                        .orEmpty()
                    if (label.contains("подоба") || label.contains("like")) {
                        extractText(factoid.optJSONObject("value"))
                            ?.takeIf { it.isNotBlank() && it.any(Char::isDigit) }
                            ?.let { return it }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findFactoidLikeCount(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findFactoidLikeCount(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    fun fetchVideoPlaybackStreams(
        videoId: String,
    ): Result<VideoPlaybackStreams> = runCatching {
        val response = fetchPlayerResponse(videoId)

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
        val qualityTracks = entries
            .filter { it.optString("mimeType").startsWith("video/mp4") }
            .distinctBy { it.optInt("height", 0) }
            .filter { it.optInt("height", 0) > 0 }
            .sortedByDescending { it.optInt("height", 0) }
            .map {
                val height = it.optInt("height")
                VideoQualityTrack(height, "${height}p", it.getString("url"))
            }
        val preferredHeight = 720
        val prioritizedVideoCandidates = qualityTracks.filter { it.height <= preferredHeight } +
            qualityTracks.filter { it.height > preferredHeight }
        val videoFormat = prioritizedVideoCandidates
            .firstOrNull { isPlaybackStreamAvailable(it.url, "video", it.label) }
            ?: prioritizedVideoCandidates.firstOrNull()
        checkNotNull(videoFormat) { "YouTube returned no reachable compatible video stream" }

        val regionLanguage = Locale.getDefault().language.lowercase(Locale.ROOT)
        val regionCountry = Locale.getDefault().country.uppercase(Locale.ROOT)
        val audioTracks = entries
            .filter { it.optString("mimeType").startsWith("audio/mp4") }
            .mapIndexed { index, format ->
                val track = format.optJSONObject("audioTrack")
                val languageCode = track?.optString("languageCode")
                    ?.takeIf { it.isNotBlank() }
                    ?: format.optString("language")
                    ?: regionLanguage
                val label = track?.optString("displayName")
                    ?.takeIf { it.isNotBlank() }
                    ?: localeTrackLabel(languageCode)
                AudioTrackOption(
                    id = track?.optString("id")?.takeIf { it.isNotBlank() }
                        ?: "audio-$index",
                    label = label,
                    languageCode = languageCode,
                    url = format.getString("url"),
                )
            }
            .distinctBy { "${it.languageCode}:${it.label}" }
        val preferredAudio = selectRegionalAudioTrack(audioTracks, regionLanguage, regionCountry)
        val prioritizedAudioCandidates = listOfNotNull(preferredAudio) +
            audioTracks.filterNot { it == preferredAudio }
        val audioFormat = prioritizedAudioCandidates
            .firstOrNull { isPlaybackStreamAvailable(it.url, "audio", it.label) }
            ?: preferredAudio
        checkNotNull(audioFormat) { "YouTube returned no reachable compatible audio stream" }

        val captionTracks = response
            .optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")
            ?.optJSONArray("captionTracks")
            ?.let { tracks ->
                (0 until tracks.length()).mapNotNull { index ->
                    val track = tracks.optJSONObject(index) ?: return@mapNotNull null
                    val languageCode = track.optString("languageCode")
                    val name = track.optJSONObject("name")
                        ?.optString("simpleText")
                        ?.takeIf { it.isNotBlank() }
                        ?: localeTrackLabel(languageCode)
                    val baseUrl = track.optString("baseUrl")
                        ?: return@mapNotNull null
                    CaptionTrackOption(
                        id = track.optString("vssId").ifBlank { "caption-$index" },
                        label = name,
                        languageCode = languageCode,
                        url = "$baseUrl&fmt=vtt",
                    )
                }
            }
            .orEmpty()

        val videoDetailsJson = response.optJSONObject("videoDetails")
        val microformat = response.optJSONObject("microformat")
            ?.optJSONObject("playerMicroformatRenderer")
        val title = videoDetailsJson?.optString("title")?.takeIf { it.isNotBlank() }
        val author = videoDetailsJson?.optString("author")?.takeIf { it.isNotBlank() }
        val description = videoDetailsJson?.optString("shortDescription")?.takeIf { it.isNotBlank() }
        val viewCount = videoDetailsJson?.optString("viewCount")?.takeIf { it.isNotBlank() }
        val publishDate = microformat?.optString("publishDate")?.takeIf { it.isNotBlank() }

        VideoPlaybackStreams(
            videoUrl = videoFormat.url,
            audioUrl = audioFormat.url,
            qualities = qualityTracks,
            audioTracks = audioTracks,
            captionTracks = captionTracks,
            title = title,
            author = author,
            description = description,
            viewCount = viewCount,
            publishDate = publishDate,
        )
    }.onFailure {
        Log.e(TAG, "fetchVideoPlaybackStreams failed for videoId=$videoId", it)
    }

    private fun isPlaybackStreamAvailable(url: String, type: String, label: String): Boolean {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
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
                Log.w(TAG, "$type stream ($label) unavailable: HTTP $status")
            }
            available
        } catch (error: Exception) {
            Log.w(TAG, "$type stream ($label) probe failed", error)
            false
        } finally {
            connection.disconnect()
        }
    }

    private fun selectRegionalAudioTrack(
        tracks: List<AudioTrackOption>,
        regionLanguage: String,
        regionCountry: String,
    ): AudioTrackOption? {
        if (tracks.isEmpty()) return null
        val exactRegion = tracks.firstOrNull { track ->
            track.languageCode.lowercase(Locale.ROOT).startsWith("${regionLanguage}-${regionCountry.lowercase(Locale.ROOT)}")
        }
        val regionalLanguage = tracks.firstOrNull { track ->
            track.languageCode.lowercase(Locale.ROOT).startsWith(regionLanguage)
        }
        val original = tracks.firstOrNull { track ->
            track.languageCode.lowercase(Locale.ROOT).startsWith("en")
        }
        return exactRegion ?: regionalLanguage ?: original ?: tracks.firstOrNull()
    }

    private fun parseDurationForShorts(duration: String): Int? {
        val parts = duration.split(":").mapNotNull { it.trim().toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }

    private fun localeTrackLabel(languageCode: String): String =
        when (languageCode.lowercase(Locale.ROOT).substringBefore('-')) {
            "uk" -> "Українська"
            "en" -> "English"
            "pl" -> "Polski"
            "de" -> "Deutsch"
            "fr" -> "Français"
            "es" -> "Español"
            "it" -> "Italiano"
            "pt" -> "Português"
            "tr" -> "Türkçe"
            "ja" -> "日本語"
            "ko" -> "한국어"
            "zh" -> "中文"
            else -> languageCode.uppercase(Locale.ROOT).ifBlank { "Unknown" }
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

    private fun fetchShortsInitialData(session: YouTubeSession?): JSONObject? {
        val connection = (URL("https://www.youtube.com/shorts").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept-Language", "uk-UA,uk;q=0.9,en-US;q=0.8")
            setRequestProperty("X-Goog-AuthUser", "0")
            if (session != null) {
                setRequestProperty("Cookie", session.cookie)
                setRequestProperty("Authorization", session.buildSapisidHashHeader())
                if (!session.pageId.isNullOrBlank()) {
                    setRequestProperty("X-Goog-PageId", session.pageId)
                }
            }
        }
        val code = connection.responseCode
        if (code !in 200..299) {
            connection.disconnect()
            Log.w(TAG, "GET /shorts returned HTTP $code")
            return null
        }
        val html = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()
        val markers = listOf("var ytInitialData = ", "ytInitialData = ")
        for (marker in markers) {
            val startIndex = html.indexOf(marker)
            if (startIndex < 0) continue
            val jsonStart = html.indexOf('{', startIndex + marker.length)
            if (jsonStart < 0) continue
            val jsonEnd = findBalancedJsonEnd(html, jsonStart) ?: continue
            return runCatching {
                JSONObject(html.substring(jsonStart, jsonEnd + 1))
            }.getOrNull()
        }
        return null
    }

    private fun findBalancedJsonEnd(text: String, start: Int): Int? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val char = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (char == '\\') {
                    escaped = true
                } else if (char == '"') {
                    inString = false
                }
            } else {
                when (char) {
                    '"' -> inString = true
                    '{', '[' -> depth++
                    '}', ']' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return null
    }

    private fun postAndroid(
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
            setRequestProperty("User-Agent", ANDROID_USER_AGENT)
            setRequestProperty("Origin", YouTubeSession.YOUTUBE_ORIGIN)
            setRequestProperty("Referer", "${YouTubeSession.YOUTUBE_ORIGIN}/")
            setRequestProperty("X-Origin", YouTubeSession.YOUTUBE_ORIGIN)
            setRequestProperty("X-Youtube-Client-Name", "3")
            setRequestProperty("X-Youtube-Client-Version", ANDROID_CLIENT_VERSION)
            setRequestProperty("X-Goog-AuthUser", "0")
            if (session != null) {
                setRequestProperty("Cookie", session.cookie)
                setRequestProperty("Authorization", session.buildSapisidHashHeader())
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
            val detail = conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(300)
            Log.e(TAG, "POST Android $endpoint returned HTTP $code: $detail")
            return null
        }
        return JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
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

    private fun collectShortsVideos(
        node: Any?,
        out: MutableMap<String, VideoItem>,
    ) {
        when (node) {
            is JSONObject -> {
                parseModernShortCard(node)?.let { out.putIfAbsent(it.id, it) }
                node.optJSONObject("reelItemRenderer")?.let { reel ->
                    parseReelItemRenderer(reel)?.let { out.putIfAbsent(it.id, it) }
                }
                node.optJSONObject("shortsLockupViewModel")?.let { lockup ->
                    parseShortsLockupViewModel(lockup)?.let { out.putIfAbsent(it.id, it) }
                }
                node.optJSONObject("reelWatchSequenceItem")?.let { sequence ->
                    parseReelSequenceItem(sequence)?.let { out.putIfAbsent(it.id, it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectShortsVideos(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectShortsVideos(node.opt(i), out)
                }
            }
        }
    }

    private fun parseModernShortCard(obj: JSONObject): VideoItem? {
        val directId = obj.optString("videoId").takeIf { it.length == 11 }
            ?: obj.optString("contentId").takeIf { it.length == 11 }
            ?: findObjectByKey(obj, "reelWatchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.length == 11 }
            ?: findObjectByKey(obj, "watchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.length == 11 }
            ?: return null
        val rawTitle = obj.optJSONObject("title")?.let(::extractModernText)
            ?: obj.optJSONObject("title")?.let(::extractText)
            ?: obj.optJSONObject("headline")?.let(::extractText)
            ?: obj.optJSONObject("overlayMetadata")?.let(::extractText)
            ?: obj.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
                ?.optJSONObject("title")
                ?.optString("content")
            ?: obj.optString("title").takeIf { it.isNotBlank() }
            ?: return null
        val title = cleanModernTitle(rawTitle)
        val thumbnail = normalizeUrl(findThumbnailUrl(obj))
            ?: "https://i.ytimg.com/vi/$directId/hq720.jpg"
        val channelName = obj.optJSONObject("shortBylineText")?.let(::extractText)
            ?: obj.optJSONObject("longBylineText")?.let(::extractText)
            ?: obj.optJSONObject("ownerText")?.let(::extractText)
            ?: "YouTube"
        val metadata = obj.optJSONObject("viewCountText")?.let(::extractText)
            ?: obj.optJSONObject("shortViewCountText")?.let(::extractText)
        return VideoItem(
            id = directId,
            title = title,
            channelName = channelName,
            thumbnailUrl = thumbnail,
            metadataText = metadata,
        )
    }

    private fun parseReelItemRenderer(obj: JSONObject): VideoItem? {
        val videoId = obj.optString("videoId").takeIf { it.length == 11 }
            ?: obj.optJSONObject("navigationEndpoint")
                ?.optJSONObject("reelWatchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.length == 11 }
            ?: return null
        val title = extractText(obj.optJSONObject("headline"))
            ?: extractText(obj.optJSONObject("overlayMetadata"))
            ?: "YouTube Short"
        val channelName = obj.optJSONObject("byline")
            ?.let(::extractText)
            ?: "YouTube"
        val thumbnail = normalizeUrl(findThumbnailUrl(obj))
            ?: "https://i.ytimg.com/vi/$videoId/hq720.jpg"
        val avatar = normalizeUrl(
            findThumbnailUrl(
                obj.optJSONObject("channelThumbnail"),
            ),
        )
        val views = extractText(obj.optJSONObject("viewCountText"))
        return VideoItem(
            id = videoId,
            title = title,
            channelName = channelName,
            thumbnailUrl = thumbnail,
            channelAvatarUrl = avatar,
            metadataText = views,
        )
    }

    private fun parseShortsLockupViewModel(obj: JSONObject): VideoItem? {
        val videoId = obj.optString("contentId").takeIf { it.length == 11 }
            ?: obj.optString("videoId").takeIf { it.length == 11 }
            ?: findObjectByKey(obj, "reelWatchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.length == 11 }
            ?: return null
        val rawTitle = obj.optJSONObject("title")?.let(::extractModernText)
            ?: obj.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: obj.optJSONObject("overlayMetadata")?.let(::extractText)
        val title = rawTitle?.let(::cleanModernTitle) ?: "YouTube Short"
        val channelName = obj.optJSONObject("shortsLockupMetadata")
            ?.optJSONObject("channelName")
            ?.optString("content")
            ?.takeIf { it.isNotBlank() }
            ?: "YouTube"
        val thumbnail = normalizeUrl(findThumbnailUrl(obj))
            ?: "https://i.ytimg.com/vi/$videoId/hq720.jpg"
        val avatar = normalizeUrl(
            findThumbnailUrl(
                obj.optJSONObject("shortsLockupMetadata")
                    ?.optJSONObject("avatar"),
            ),
        )
        return VideoItem(
            id = videoId,
            title = title,
            channelName = channelName,
            thumbnailUrl = thumbnail,
            channelAvatarUrl = avatar,
        )
    }

    private fun parseReelSequenceItem(obj: JSONObject): VideoItem? {
        val videoId = obj.optString("videoId").takeIf { it.length == 11 } ?: return null
        val title = extractText(obj.optJSONObject("title"))
            ?: obj.optString("title").takeIf { it.isNotBlank() }
            ?: "YouTube Short"
        val thumbnail = normalizeUrl(findThumbnailUrl(obj))
            ?: "https://i.ytimg.com/vi/$videoId/hq720.jpg"
        val channelName = extractText(obj.optJSONObject("channelName"))
            ?: "YouTube"
        return VideoItem(
            id = videoId,
            title = title,
            channelName = channelName,
            thumbnailUrl = thumbnail,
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
        val rawTitle = extractModernText(metadataView.optJSONObject("title"))
            ?: metadataView.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: return null
        val title = cleanModernTitle(rawTitle)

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
                    val textPart = parts.optJSONObject(p)?.optJSONObject("text")
                    val content = extractModernText(textPart)
                        ?: textPart?.optString("content")?.takeIf { it.isNotBlank() }
                        ?: continue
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

    private fun cleanModernTitle(raw: String): String {
        val trimmed = raw.trim()
        if (
            trimmed.startsWith("{") ||
            trimmed.contains("\"dynamicTextViewModel\"") ||
            trimmed.contains("\"text\"") ||
            trimmed.contains("dynamicTextViewModel")
        ) {
            val nested = runCatching {
                JSONObject(trimmed)
            }.getOrNull()
            if (nested != null) {
                extractModernText(nested)?.let { value ->
                    if (
                        value.isNotBlank() &&
                        !value.contains("dynamicTextViewModel") &&
                        !value.trimStart().startsWith("{")
                    ) return value
                }
            }
            return "YouTube Short"
        }
        return trimmed
    }

    private fun extractModernText(obj: JSONObject?): String? {
        if (obj == null) return null
        val direct = obj.optString("content").takeIf { it.isNotBlank() }
            ?: obj.optString("text").takeIf { it.isNotBlank() }
        if (direct != null && direct.trimStart().startsWith("{")) {
            val nested = runCatching { JSONObject(direct) }.getOrNull()
            if (nested != null) {
                extractModernText(nested)?.let { return it }
            }
        }
        if (direct != null && !direct.trimStart().startsWith("{") && !direct.trimStart().startsWith("[")) {
            return direct
        }
        for (key in listOf("text", "title", "content", "runs")) {
            val value = obj.opt(key)
            val extracted = when (value) {
                is JSONObject -> extractModernText(value)
                is JSONArray -> {
                    val parts = mutableListOf<String>()
                    for (i in 0 until value.length()) {
                        extractModernText(value.optJSONObject(i))?.let(parts::add)
                    }
                    parts.joinToString("").takeIf { it.isNotBlank() }
                }
                else -> null
            }
            if (extracted != null) return extracted
        }
        return direct?.takeIf { it.isNotBlank() }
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

    private fun occurrences(text: String, needle: String): Int =
        text.windowedSequence(needle.length) { it }.count { it == needle }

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

    private fun findStringByKey(node: Any?, targetKey: String): String? {
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey)) {
                    node.optString(targetKey).takeIf { it.isNotBlank() }?.let { return it }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findStringByKey(node.opt(keys.next()), targetKey)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findStringByKey(node.opt(i), targetKey)?.let { return it }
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
