package com.nobrain.hollowtube.data.innertube

import android.net.Uri
import android.util.Base64
import android.util.Log
import com.nobrain.hollowtube.data.auth.YouTubeAccountProfile
import com.nobrain.hollowtube.data.auth.YouTubeSession
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.random.Random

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
    private const val IOS_CLIENT_VERSION = "20.10.4"
    private const val IOS_USER_AGENT =
        "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    private const val IOS_PRODUCER_CLIENT_VERSION = "0.10"
    private const val IOS_PRODUCER_USER_AGENT =
        "com.google.ios.youtubeproducer/0.10 (iPhone16,2; U; CPU iOS 18_6_2 like Mac OS X;)"
    private const val ANDROID_VR_CLIENT_VERSION = "1.60.19"
    private const val ANDROID_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
    private const val LIBRARY_HISTORY_LIMIT = 20

    @Volatile
    private var cachedVisitorData: String? = null
    private val visitorDataLock = Any()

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
    fun fetchHomeFeed(session: YouTubeSession?): Result<List<VideoItem>> =
        fetchHomeFeedPage(session).map { it.videos }

    fun fetchHomeFeedPage(
        session: YouTubeSession?,
        continuationToken: String? = null,
    ): Result<HomeFeedPage> = runCatching {
        val collected = LinkedHashMap<String, VideoItem>()

        if (!continuationToken.isNullOrBlank()) {
            val contResponse = post(
                endpoint = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
                body = JSONObject().apply {
                    put("context", buildWebContext(session))
                    put("continuation", continuationToken)
                },
                session = session,
            )
            if (contResponse != null) {
                collectVideos(contResponse, collected, includeMixes = true)
                val shortsMap = LinkedHashMap<String, VideoItem>()
                collectHomeShorts(contResponse, shortsMap)
                collected.keys.forEach { shortsMap.remove(it) }
                val nextToken = extractBrowseContinuationToken(contResponse)
                Log.d(
                    TAG,
                    "fetchHomeFeedPage continuation: ${collected.size} videos, ${shortsMap.size} shorts, next=${nextToken != null}",
                )
                return@runCatching HomeFeedPage(
                    videos = collected.values.toList(),
                    shorts = shortsMap.values.toList(),
                    continuationToken = nextToken,
                )
            }
            return@runCatching HomeFeedPage(videos = emptyList(), continuationToken = null)
        }

        // 1. Персональна / головна стрічка
        val homeResponse = post(
            endpoint = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
            body = JSONObject().apply {
                put("context", buildWebContext(session))
                put("browseId", "FEwhat_to_watch")
            },
            session = session,
        )
        val homeShorts = LinkedHashMap<String, VideoItem>()
        if (homeResponse != null) {
            collectVideos(homeResponse, collected, includeMixes = true)
            collectHomeShorts(homeResponse, homeShorts)
            collected.keys.forEach { homeShorts.remove(it) }
        }
        if (collected.isNotEmpty()) {
            val nextToken = homeResponse?.let(::extractBrowseContinuationToken)
            Log.d(
                TAG,
                "fetchHomeFeed: ${collected.size} videos, ${homeShorts.size} shorts from FEwhat_to_watch (personalized=${session != null}, pageId=${session?.pageId}, cont=${nextToken != null})",
            )
            return@runCatching HomeFeedPage(
                videos = collected.values.toList(),
                shorts = homeShorts.values.toList(),
                continuationToken = nextToken,
            )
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
        HomeFeedPage(
            videos = collected.values.toList(),
            continuationToken = searchResponse?.let(::extractBrowseContinuationToken),
        )
    }.onFailure {
        Log.e(TAG, "fetchHomeFeed failed", it)
    }

    private fun extractBrowseContinuationToken(root: JSONObject): String? {
        val renderer = findObjectByKey(root, "continuationItemRenderer")
        val fromRenderer = renderer
            ?.optJSONObject("continuationEndpoint")
            ?.optJSONObject("continuationCommand")
            ?.optString("token")
            ?.takeIf { it.isNotBlank() }
        if (fromRenderer != null) return fromRenderer
        return findObjectByKey(root, "continuationCommand")
            ?.optString("token")
            ?.takeIf { it.isNotBlank() }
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
        val browseId = if (playlist.id.startsWith("VL")) {
            playlist.id
        } else {
            "VL${playlist.id}"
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

    fun fetchChannelProfile(
        channelId: String,
        session: YouTubeSession? = null,
    ): Result<ChannelProfile> = runCatching {
        require(channelId.startsWith("UC") && channelId.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
            "Invalid YouTube channel ID"
        }
        val response = post(
            endpoint = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
            body = JSONObject()
                .put("context", buildWebContext(session))
                .put("browseId", channelId),
            session = session,
        ) ?: throw IllegalStateException("YouTube did not return this channel")

        val header = findObjectByKey(response, "c4TabbedHeaderRenderer")
            ?: findObjectByKey(response, "pageHeaderRenderer")
            ?: findObjectByKey(response, "pageHeaderViewModel")
        val metadata = findObjectByKey(response, "channelMetadataRenderer")
        val name = extractText(header?.optJSONObject("title"))
            ?: header?.optString("title")?.takeIf { it.isNotBlank() }
            ?: metadata?.optString("title")?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("YouTube returned a channel without a name")
        val handle = extractText(header?.optJSONObject("channelHandleText"))
            ?: extractText(header?.optJSONObject("vanityChannelUrl"))
            ?: metadata?.optString("vanityChannelUrl")
                ?.substringAfterLast('/')
                ?.takeIf { it.startsWith("@") }
        val avatar = normalizeUrl(
            findThumbnailUrl(header?.optJSONObject("avatar"))
                ?: findThumbnailUrl(metadata?.optJSONObject("avatar")),
        )
        val banner = normalizeUrl(
            findThumbnailUrl(header?.optJSONObject("banner"))
                ?: findThumbnailUrl(header?.optJSONObject("mobileBanner"))
                ?: findThumbnailUrl(findObjectByKey(response, "imageBannerViewModel")),
        )
        val videos = LinkedHashMap<String, VideoItem>()
        collectVideos(response, videos)
        val subscribeButton = findObjectByKey(response, "subscribeButtonRenderer")
            ?: findObjectByKey(response, "subscribeButtonViewModel")

        ChannelProfile(
            id = channelId,
            name = name,
            handle = handle,
            description = extractText(header?.optJSONObject("description"))
                ?: metadata?.optString("description")?.takeIf { it.isNotBlank() },
            avatarUrl = avatar,
            bannerUrl = banner,
            subscriberCount = extractText(header?.optJSONObject("subscriberCountText"))
                ?: header?.optString("subscriberCountText")?.takeIf { it.isNotBlank() },
            videoCount = extractText(header?.optJSONObject("videosCountText"))
                ?: header?.optString("videosCountText")?.takeIf { it.isNotBlank() },
            isArtist = metadata?.optBoolean("isOfficialArtistChannel") == true ||
                header?.optBoolean("isOfficialArtistChannel") == true ||
                findObjectByKey(response, "musicImmersiveHeaderRenderer") != null ||
                findObjectByKey(response, "musicDetailHeaderRenderer") != null,
            isSubscribed = if (subscribeButton?.has("subscribed") == true) {
                subscribeButton.optBoolean("subscribed")
            } else {
                findBooleanByKey(subscribeButton, "isSubscribed")
                    ?: findBooleanByKey(subscribeButton, "subscribed")
            },
            videos = videos.values.toList(),
        )
    }.onFailure {
        Log.e(TAG, "fetchChannelProfile failed for channelId=$channelId", it)
    }

    private fun getOrFetchVisitorData(forceRefresh: Boolean = false): String? {
        if (!forceRefresh) {
            cachedVisitorData?.let { return it }
        }
        return synchronized(visitorDataLock) {
            if (!forceRefresh) {
                cachedVisitorData?.let { return@synchronized it }
            }
            val fetched = runCatching {
                val connection = (URL("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "*/*")
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                try {
                    val body = JSONObject().put(
                        "context",
                        JSONObject().put(
                            "client",
                            JSONObject()
                                .put("clientName", WEB_CLIENT_NAME)
                                .put("clientVersion", WEB_CLIENT_VERSION)
                                .put("hl", "uk")
                                .put("gl", "UA"),
                        ),
                    )
                    connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    if (connection.responseCode !in 200..299) return@runCatching null
                    val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    json.optJSONObject("responseContext")
                        ?.optString("visitorData")
                        ?.takeIf { it.isNotBlank() }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
            if (fetched != null) {
                cachedVisitorData = fetched
            }
            fetched ?: cachedVisitorData
        }
    }

    private fun JSONObject.hasPlayableStreams(): Boolean {
        if (optJSONObject("playabilityStatus")?.optString("status") != "OK") return false
        val streaming = optJSONObject("streamingData") ?: return false
        return (streaming.optJSONArray("adaptiveFormats")?.length() ?: 0) > 0 ||
            (streaming.optJSONArray("formats")?.length() ?: 0) > 0
    }

    private fun fetchPlayerResponse(
        videoId: String,
        forceAndroidClient: Boolean = false,
        forceIosClient: Boolean = false,
        forceIosProducerClient: Boolean = false,
        @Suppress("UNUSED_PARAMETER") session: YouTubeSession? = null,
    ): Pair<JSONObject, String> {
        require(videoId.matches(Regex("[A-Za-z0-9_-]{11}"))) { "Invalid YouTube video ID" }
        val visitorData = getOrFetchVisitorData()

        if (forceIosProducerClient) {
            return requestPlayerResponse(
                videoId = videoId,
                context = buildIosProducerContext(visitorData),
                clientNameHeader = "92",
                clientVersion = IOS_PRODUCER_CLIENT_VERSION,
                userAgent = IOS_PRODUCER_USER_AGENT,
                visitorData = visitorData,
            ) to IOS_PRODUCER_USER_AGENT
        }
        if (forceIosClient) {
            return requestPlayerResponse(
                videoId = videoId,
                context = buildIosContext(visitorData),
                clientNameHeader = "5",
                clientVersion = IOS_CLIENT_VERSION,
                userAgent = IOS_USER_AGENT,
                visitorData = visitorData,
            ) to IOS_USER_AGENT
        }
        if (forceAndroidClient) {
            return requestPlayerResponse(
                videoId = videoId,
                context = buildAndroidContext(visitorData),
                clientNameHeader = "3",
                clientVersion = ANDROID_CLIENT_VERSION,
                userAgent = ANDROID_USER_AGENT,
                visitorData = visitorData,
            ) to ANDROID_USER_AGENT
        }

        val vrResult = runCatching {
            requestPlayerResponse(
                videoId = videoId,
                context = buildAndroidVrContext(visitorData),
                clientNameHeader = "28",
                clientVersion = ANDROID_VR_CLIENT_VERSION,
                userAgent = ANDROID_VR_USER_AGENT,
                visitorData = visitorData,
            )
        }.onFailure {
            Log.w(TAG, "ANDROID_VR player request failed for $videoId, falling back", it)
        }.getOrNull()

        if (vrResult != null && vrResult.hasPlayableStreams()) {
            return vrResult to ANDROID_VR_USER_AGENT
        }

        // Refresh visitorData if the initial client was rejected (e.g. bot check / rate limit)
        val freshVisitorData = getOrFetchVisitorData(forceRefresh = true) ?: visitorData
        if (freshVisitorData != null && freshVisitorData != visitorData) {
            val freshVrResult = runCatching {
                requestPlayerResponse(
                    videoId = videoId,
                    context = buildAndroidVrContext(freshVisitorData),
                    clientNameHeader = "28",
                    clientVersion = ANDROID_VR_CLIENT_VERSION,
                    userAgent = ANDROID_VR_USER_AGENT,
                    visitorData = freshVisitorData,
                )
            }.getOrNull()
            if (freshVrResult != null && freshVrResult.hasPlayableStreams()) {
                return freshVrResult to ANDROID_VR_USER_AGENT
            }
        }

        val iosResult = runCatching {
            requestPlayerResponse(
                videoId = videoId,
                context = buildIosContext(freshVisitorData),
                clientNameHeader = "5",
                clientVersion = IOS_CLIENT_VERSION,
                userAgent = IOS_USER_AGENT,
                visitorData = freshVisitorData,
            )
        }.getOrNull()
        if (iosResult != null && iosResult.hasPlayableStreams()) {
            return iosResult to IOS_USER_AGENT
        }

        val iosProducerResult = runCatching {
            requestPlayerResponse(
                videoId = videoId,
                context = buildIosProducerContext(freshVisitorData),
                clientNameHeader = "92",
                clientVersion = IOS_PRODUCER_CLIENT_VERSION,
                userAgent = IOS_PRODUCER_USER_AGENT,
                visitorData = freshVisitorData,
            )
        }.getOrNull()
        if (iosProducerResult != null && iosProducerResult.hasPlayableStreams()) {
            return iosProducerResult to IOS_PRODUCER_USER_AGENT
        }

        val fallbackResponse = vrResult ?: requestPlayerResponse(
            videoId = videoId,
            context = buildAndroidContext(freshVisitorData),
            clientNameHeader = "3",
            clientVersion = ANDROID_CLIENT_VERSION,
            userAgent = ANDROID_USER_AGENT,
            visitorData = freshVisitorData,
        )
        return fallbackResponse to ANDROID_USER_AGENT
    }

    private fun requestPlayerResponse(
        videoId: String,
        context: JSONObject,
        clientNameHeader: String,
        clientVersion: String,
        userAgent: String,
        visitorData: String? = null,
    ): JSONObject {
        val body = JSONObject()
            .put("context", context)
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
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("X-Youtube-Client-Name", clientNameHeader)
            setRequestProperty("X-Youtube-Client-Version", clientVersion)
            if (!visitorData.isNullOrBlank()) {
                setRequestProperty("X-Goog-Visitor-Id", visitorData)
            }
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
        val (response, _) = fetchPlayerResponse(videoId)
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
        val likeStatus = extractLikeStatus(response)
        val channelSubscribed = extractChannelSubscribed(response)
        val channelNotificationsEnabled = extractChannelNotificationsEnabled(response)
        val commentsPanel = findCommentsEngagementPanel(response)
        val commentCount = extractCommentCount(response, commentsPanel)
        val continuationToken = extractCommentsContinuationToken(response, commentsPanel)
        val commentsDisabled = detectCommentsDisabled(response, commentsPanel)
        val teaserComments = extractTeaserComments(response)
        val chapters = extractVideoChapters(response)

        VideoEngagement(
            likeCount = likeCount,
            likeStatus = likeStatus,
            channelSubscribed = channelSubscribed,
            channelNotificationsEnabled = channelNotificationsEnabled,
            commentCount = commentCount,
            commentsDisabled = commentsDisabled,
            commentsContinuationToken = continuationToken,
            comments = teaserComments,
            chapters = chapters,
        )
    }.onFailure {
        Log.w(TAG, "fetchVideoEngagement failed for videoId=$videoId", it)
    }

    fun setVideoReaction(
        videoId: String,
        reaction: Int,
        session: YouTubeSession,
    ): Result<Unit> = runCatching {
        require(videoId.matches(Regex("[A-Za-z0-9_-]{11}"))) { "Invalid YouTube video ID" }
        require(reaction in -1..1) { "Invalid reaction" }
        val endpoint = when (reaction) {
            1 -> "like/like"
            -1 -> "like/dislike"
            else -> "like/removelike"
        }
        checkNotNull(post(
            endpoint = "https://www.youtube.com/youtubei/v1/$endpoint?prettyPrint=false",
            body = JSONObject()
                .put("context", buildWebContext(session))
                .put("target", JSONObject().put("videoId", videoId)),
            session = session,
        )) { "YouTube did not update the video reaction" }
        Unit
    }.onFailure {
        Log.e(TAG, "setVideoReaction failed for videoId=$videoId", it)
    }

    fun setChannelSubscription(
        channelId: String,
        subscribed: Boolean,
        session: YouTubeSession,
    ): Result<Unit> = runCatching {
        require(channelId.startsWith("UC") && channelId.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
            "Invalid YouTube channel ID"
        }
        val endpoint = if (subscribed) "subscription/subscribe" else "subscription/unsubscribe"
        val params = if (subscribed) "EgIIAhgA" else "CgIQAQ=="
        checkNotNull(post(
            endpoint = "https://www.youtube.com/youtubei/v1/$endpoint?prettyPrint=false",
            body = JSONObject()
                .put("context", buildWebContext(session))
                .put("channelIds", JSONArray().put(channelId))
                .put("params", params),
            session = session,
        )) { "YouTube did not update the channel subscription" }
        Unit
    }.onFailure {
        Log.e(TAG, "setChannelSubscription failed for channelId=$channelId", it)
    }

    fun setChannelNotificationPreference(
        channelId: String,
        enabled: Boolean,
        session: YouTubeSession,
    ): Result<Unit> = runCatching {
        require(channelId.startsWith("UC") && channelId.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
            "Invalid YouTube channel ID"
        }
        val channelBytes = channelId.toByteArray(Charsets.UTF_8)
        val preferenceIndex = if (enabled) 2 else 3
        val encodedParams = ByteArrayOutputStream().apply {
            write(0x0A)
            write(channelBytes.size)
            write(channelBytes)
            write(0x12)
            write(0x02)
            write(0x08)
            write(preferenceIndex)
            write(0x18)
            write(0)
            write(0x20)
            write(4)
        }.toByteArray()
        val params = Uri.encode(Base64.encodeToString(encodedParams, Base64.NO_WRAP))
        checkNotNull(post(
            endpoint = "https://www.youtube.com/youtubei/v1/notification/modify_channel_preference?prettyPrint=false",
            body = JSONObject()
                .put("context", buildWebContext(session))
                .put("params", params),
            session = session,
        )) { "YouTube did not update channel notification preferences" }
        Unit
    }.onFailure {
        Log.e(TAG, "setChannelNotificationPreference failed for channelId=$channelId", it)
    }

    fun fetchVideoComments(
        continuationToken: String,
        session: YouTubeSession? = null,
    ): Result<List<VideoComment>> =
        fetchVideoCommentsPage(continuationToken, session).map { it.comments }

    fun fetchVideoCommentsPage(
        continuationToken: String,
        session: YouTubeSession? = null,
    ): Result<CommentsPage> = runCatching {
        val body = JSONObject()
            .put("context", buildWebContext(session))
            .put("continuation", continuationToken)
        val response = post(
            endpoint = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false",
            body = body,
            session = session,
        ) ?: return@runCatching CommentsPage()
        val comments = extractCommentsFromResponse(response)
        val nextToken = extractCommentsContinuationToken(response, findCommentsEngagementPanel(response))
        CommentsPage(
            comments = comments,
            continuationToken = nextToken?.takeIf { it != continuationToken },
        )
    }.onFailure {
        Log.w(TAG, "fetchVideoCommentsPage failed", it)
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

    private fun extractVideoChapters(root: JSONObject): List<VideoChapter> {
        val panels = root.optJSONArray("engagementPanels") ?: return emptyList()
        val chapterContents = (0 until panels.length())
            .asSequence()
            .mapNotNull { panels.optJSONObject(it)?.optJSONObject("engagementPanelSectionListRenderer") }
            .firstOrNull {
                it.optString("panelIdentifier") == "engagement-panel-macro-markers-description-chapters"
            }
            ?.optJSONObject("content")
            ?.optJSONObject("macroMarkersListRenderer")
            ?.optJSONArray("contents")
            ?: return emptyList()

        return (0 until chapterContents.length())
            .mapNotNull { index ->
                val renderer = chapterContents.optJSONObject(index)
                    ?.optJSONObject("macroMarkersListItemRenderer")
                    ?: return@mapNotNull null
                val startSeconds = renderer
                    .optJSONObject("onTap")
                    ?.optJSONObject("watchEndpoint")
                    ?.let { endpoint ->
                        endpoint.optLong("startTimeSeconds", -1L)
                            .takeIf { it >= 0L }
                    }
                    ?: return@mapNotNull null
                val title = extractText(renderer.optJSONObject("title"))
                    ?.takeIf(String::isNotBlank)
                    ?: return@mapNotNull null
                VideoChapter(
                    title = title,
                    startSeconds = startSeconds,
                    thumbnailUrl = extractBestThumbnail(renderer.optJSONObject("thumbnail")),
                )
            }
            .distinctBy(VideoChapter::startSeconds)
            .sortedBy(VideoChapter::startSeconds)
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
        val endpoints = root.optJSONArray("onResponseReceivedEndpoints")
        if (endpoints != null) {
            for (i in 0 until endpoints.length()) {
                val ep = endpoints.optJSONObject(i) ?: continue
                val items = ep.optJSONObject("appendContinuationItemsAction")?.optJSONArray("continuationItems")
                    ?: ep.optJSONObject("reloadContinuationItemsCommand")?.optJSONArray("continuationItems")
                    ?: continue
                for (j in items.length() - 1 downTo 0) {
                    val item = items.optJSONObject(j) ?: continue
                    val token = item.optJSONObject("continuationItemRenderer")
                        ?.optJSONObject("continuationEndpoint")
                        ?.optJSONObject("continuationCommand")
                        ?.optString("token")
                        ?.takeIf { it.isNotBlank() }
                    if (token != null) return token
                }
            }
        }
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

        // Collect heart states & thread metadata (pinned, replies) keyed by commentKey / toolbarStateKey
        val heartedToolbarKeys = mutableSetOf<String>()
        val pinnedByCommentKey = mutableMapOf<String, String?>()
        val repliesByCommentKey = mutableMapOf<String, Pair<String?, String?>>()

        fun collectMetadata(node: Any?) {
            when (node) {
                is JSONObject -> {
                    node.optJSONObject("engagementToolbarStateEntityPayload")?.let { state ->
                        if (state.optString("heartState") == "TOOLBAR_HEART_STATE_HEARTED") {
                            state.optString("key").takeIf { it.isNotBlank() }?.let(heartedToolbarKeys::add)
                        }
                    }
                    node.optJSONObject("commentThreadRenderer")?.let { thread ->
                        val vm = thread.optJSONObject("commentViewModel")
                            ?.optJSONObject("commentViewModel")
                        val commentKey = vm?.optString("commentKey")?.takeIf { it.isNotBlank() }
                        val pinnedText = vm?.optString("pinnedText")?.takeIf { it.isNotBlank() }
                        if (commentKey != null && pinnedText != null) {
                            pinnedByCommentKey[commentKey] = pinnedText
                        }
                        val repliesRenderer = thread.optJSONObject("replies")
                            ?.optJSONObject("commentRepliesRenderer")
                        if (commentKey != null && repliesRenderer != null) {
                            val replyLabel = extractText(
                                repliesRenderer.optJSONObject("viewReplies")
                                    ?.optJSONObject("buttonRenderer")
                                    ?.optJSONObject("text"),
                            )
                            val replyToken = findObjectByKey(repliesRenderer, "continuationCommand")
                                ?.optString("token")
                                ?.takeIf { it.isNotBlank() }
                            if (replyLabel != null || replyToken != null) {
                                repliesByCommentKey[commentKey] = replyLabel to replyToken
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        collectMetadata(node.opt(keys.next()))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        collectMetadata(node.opt(i))
                    }
                }
            }
        }
        collectMetadata(root)

        fun collectModern(node: Any?) {
            when (node) {
                is JSONObject -> {
                    node.optJSONObject("commentEntityPayload")?.let { payload ->
                        val key = payload.optString("key").takeIf { it.isNotBlank() }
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
                        val isCreator = authorObj?.optBoolean("isCreator", false) == true
                        val toolbarKey = props?.optString("toolbarStateKey")
                        val isHearted = (toolbarKey != null && toolbarKey in heartedToolbarKeys) ||
                            !toolbar?.optString("heartActiveTooltip").isNullOrBlank()
                        val creatorAvatarUrl = normalizeUrl(toolbar?.optString("creatorThumbnailUrl"))
                        val pinnedText = key?.let { pinnedByCommentKey[it] }
                        val (replyLabel, replyToken) = key?.let { repliesByCommentKey[it] } ?: (null to null)
                        val fallbackReplyCount = toolbar?.optString("replyCount")
                            ?.takeIf { it.isNotBlank() && it != "0" }
                            ?.let { "$it відповід." }
                        if (text != null && seen.add("$author::$text")) {
                            out.add(
                                VideoComment(
                                    author = author,
                                    text = text,
                                    publishedTime = publishedTime,
                                    likeCount = likeCount,
                                    avatarUrl = avatarUrl,
                                    isPinned = pinnedText != null,
                                    pinnedText = pinnedText,
                                    isCreator = isCreator,
                                    isHearted = isHearted,
                                    creatorAvatarUrl = creatorAvatarUrl,
                                    replyCountText = replyLabel ?: fallbackReplyCount,
                                    repliesContinuationToken = replyToken,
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
                        val isCreator = renderer.optBoolean("authorIsChannelOwner", false)
                        val pinnedText = extractText(
                            renderer.optJSONObject("pinnedCommentBadge")
                                ?.optJSONObject("pinnedCommentBadgeRenderer")
                                ?.optJSONObject("label"),
                        )
                        val creatorHeart = findObjectByKey(renderer, "creatorHeartRenderer")
                        val isHearted = creatorHeart?.optBoolean("isHearted", false) == true
                        val creatorAvatarUrl = normalizeUrl(
                            findThumbnailUrl(creatorHeart?.optJSONObject("creatorThumbnail")),
                        )
                        if (text != null && seen.add("$author::$text")) {
                            out.add(
                                VideoComment(
                                    author = author,
                                    text = text,
                                    publishedTime = publishedTime,
                                    likeCount = likeCount,
                                    avatarUrl = avatarUrl,
                                    isPinned = pinnedText != null,
                                    pinnedText = pinnedText,
                                    isCreator = isCreator,
                                    isHearted = isHearted,
                                    creatorAvatarUrl = creatorAvatarUrl,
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

    private fun extractLikeStatus(root: JSONObject): String? {
        findStringByKey(root, "likeStatus")
            ?.uppercase(Locale.ROOT)
            ?.takeIf { it == "LIKE" || it == "DISLIKE" || it == "INDIFFERENT" }
            ?.let { return it }

        val segmented = findObjectByKey(root, "segmentedLikeDislikeButtonViewModel")
        val liked = findBooleanByKey(
            segmented?.optJSONObject("likeButtonViewModel"),
            "isToggled",
        )
        if (liked == true) return "LIKE"
        val disliked = findBooleanByKey(
            segmented?.optJSONObject("dislikeButtonViewModel"),
            "isToggled",
        )
        if (disliked == true) return "DISLIKE"

        val legacyLike = findObjectByKey(root, "likeButtonRenderer")
            ?.optJSONObject("toggleButtonRenderer")
            ?.optBoolean("isToggled")
        if (legacyLike == true) return "LIKE"
        val legacyDislike = findObjectByKey(root, "dislikeButtonRenderer")
            ?.optJSONObject("toggleButtonRenderer")
            ?.optBoolean("isToggled")
        if (legacyDislike == true) return "DISLIKE"
        return null
    }

    private fun extractChannelSubscribed(root: JSONObject): Boolean? {
        val renderer = findObjectByKey(root, "subscribeButtonRenderer")
        if (renderer?.has("subscribed") == true) return renderer.optBoolean("subscribed")
        return findBooleanByKey(
            findObjectByKey(root, "subscribeButtonViewModel"),
            "isSubscribed",
        )
    }

    private fun extractChannelNotificationsEnabled(root: JSONObject): Boolean? {
        val subscribeButton = findObjectByKey(root, "subscribeButtonRenderer")
            ?: findObjectByKey(root, "subscribeButtonViewModel")
            ?: return null
        val preferenceButton = subscribeButton.optJSONObject("notificationPreferenceButton") ?: return null
        val currentStateId = preferenceButton.optString("currentStateId").takeIf(String::isNotBlank)
            ?: return null
        val states = preferenceButton.optJSONArray("states") ?: return null
        val currentState = (0 until states.length())
            .asSequence()
            .mapNotNull(states::optJSONObject)
            .firstOrNull { it.optString("stateId") == currentStateId }
            ?.optJSONObject("state")
            ?: return null
        return when (findStringByKey(currentState, "notificationPreference")?.uppercase(Locale.ROOT)) {
            "ALL", "PERSONALIZED" -> true
            "NONE" -> false
            else -> null
        }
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
        forceAndroidClient: Boolean = false,
        forceIosClient: Boolean = false,
        forceIosProducerClient: Boolean = false,
        session: YouTubeSession? = null,
    ): Result<VideoPlaybackStreams> = runCatching {
        val (response, playbackUserAgent) = fetchPlayerResponse(
            videoId = videoId,
            forceAndroidClient = forceAndroidClient,
            forceIosClient = forceIosClient,
            forceIosProducerClient = forceIosProducerClient,
            session = session,
        )

        val playability = response.optJSONObject("playabilityStatus")
        val status = playability?.optString("status")
        check(status == "OK") {
            playability?.optString("reason")?.takeIf(String::isNotBlank)
                ?: "YouTube cannot play this video"
        }
        val streamingData = response.optJSONObject("streamingData")
        val adaptiveArray = streamingData?.optJSONArray("adaptiveFormats")
        val progressiveArray = streamingData?.optJSONArray("formats")
        val useAdaptive = (adaptiveArray?.length() ?: 0) > 0
        val formats = (if (useAdaptive) adaptiveArray else progressiveArray)
            ?: throw IllegalStateException("YouTube returned no playback formats")
        val isMuxedProgressive = !useAdaptive

        val entries = (0 until formats.length())
            .mapNotNull { formats.optJSONObject(it) }
            .filter { !it.optString("url").isNullOrBlank() }

        val videoCandidates = entries
            .filter { format ->
                val mime = format.optString("mimeType")
                (mime.startsWith("video/mp4") || mime.startsWith("video/webm")) &&
                    format.optInt("height", 0) > 0
            }

        val qualityTracks = videoCandidates
            .groupBy { it.optInt("height", 0) to isHdrVideoFormat(it) }
            .map { (key, group) ->
                val (height, isHdr) = key
                val bestFormat = group.maxWithOrNull(
                    compareBy<JSONObject> { videoCodecRank(it.optString("mimeType")) }
                        .thenBy { it.optInt("fps", 30) }
                        .thenBy { it.optInt("bitrate", 0) },
                ) ?: group.first()
                val label = if (isHdr) "${height}p HDR" else "${height}p"
                VideoQualityTrack(
                    height = height,
                    label = label,
                    url = bestFormat.getString("url"),
                    isHdr = isHdr,
                )
            }
            .sortedWith(
                compareByDescending<VideoQualityTrack> { it.height }
                    .thenBy { it.isHdr },
            )

        val preferredHeight = 1080
        val sdrQualities = qualityTracks.filterNot { it.isHdr }
        val hdrQualities = qualityTracks.filter { it.isHdr }
        val orderedSdr = sdrQualities.filter { it.height <= preferredHeight } +
            sdrQualities.filter { it.height > preferredHeight }
        val prioritizedVideoCandidates = orderedSdr + hdrQualities

        val reachableVideoFormat = prioritizedVideoCandidates
            .firstOrNull { isPlaybackStreamAvailable(it.url, "video", it.label, playbackUserAgent) }
        val videoFormat = reachableVideoFormat ?: prioritizedVideoCandidates.firstOrNull()
        checkNotNull(videoFormat) { "YouTube returned no reachable compatible video stream" }

        val rawAudioTracks = if (isMuxedProgressive) {
            emptyList()
        } else {
            entries
                .filter { format ->
                    val mime = format.optString("mimeType")
                    mime.startsWith("audio/mp4") || mime.startsWith("audio/webm")
                }
                .map { format ->
                    val track = format.optJSONObject("audioTrack")
                    val languageCode = track?.optString("languageCode")
                        ?.takeIf { it.isNotBlank() }
                        ?: format.optString("language").takeIf { it.isNotBlank() }
                        ?: Locale.getDefault().language.lowercase(Locale.ROOT)
                    val label = track?.optString("displayName")
                        ?.takeIf { it.isNotBlank() }
                        ?: localeTrackLabel(languageCode)
                    val trackType = extractAudioTrackType(format.optString("xtags"))
                    val xtags = format.optString("xtags")
                    val channels = format.optInt("audioChannels", 2)
                    val bitrate = format.optInt("averageBitrate", format.optInt("bitrate", 0))
                    val isDrc = format.optBoolean("isDrc", false) ||
                        xtags.contains("drc=1", ignoreCase = true)
                    AudioTrackOption(
                        id = track?.optString("id")?.takeIf { it.isNotBlank() }
                            ?: "$languageCode:${trackType ?: "unknown"}",
                        label = label,
                        languageCode = languageCode,
                        url = format.getString("url"),
                        isOriginal = trackType == "original" ||
                            label.contains("original", ignoreCase = true),
                        bitrate = bitrate,
                        isStereo = channels <= 2,
                        isDrc = isDrc,
                    )
                }
        }
        val audioTracks = selectBestAudioTracks(rawAudioTracks)
        val preferredAudio = selectInitialAudioTrack(audioTracks)
        val prioritizedAudioCandidates = listOfNotNull(preferredAudio) +
            audioTracks.filterNot { it == preferredAudio }
        val reachableAudioFormat = if (isMuxedProgressive) {
            null
        } else {
            prioritizedAudioCandidates
                .firstOrNull { isPlaybackStreamAvailable(it.url, "audio", it.label, playbackUserAgent) }
        }
        val audioFormat = if (isMuxedProgressive) {
            null
        } else {
            reachableAudioFormat ?: preferredAudio
        }
        if (!isMuxedProgressive) {
            checkNotNull(audioFormat) { "YouTube returned no reachable compatible audio stream" }
        }

        // If adaptive streams from the default client returned 403/unavailable on probe,
        // try IOS adaptive client (up to 4K/HDR) first, then IOS_PRODUCER as last resort.
        if (!isMuxedProgressive && !forceIosClient && !forceIosProducerClient &&
            (reachableVideoFormat == null || reachableAudioFormat == null)
        ) {
            val iosAdaptiveResult = fetchVideoPlaybackStreams(
                videoId = videoId,
                forceIosClient = true,
                session = session,
            ).getOrNull()
            if (iosAdaptiveResult != null && !iosAdaptiveResult.isMuxedProgressive) {
                return@runCatching iosAdaptiveResult
            }
        }
        if (!isMuxedProgressive && !forceIosProducerClient &&
            (reachableVideoFormat == null || reachableAudioFormat == null)
        ) {
            val fallbackResult = fetchVideoPlaybackStreams(
                videoId = videoId,
                forceAndroidClient = false,
                forceIosProducerClient = true,
                session = session,
            ).getOrNull()
            if (fallbackResult != null && !fallbackResult.isMuxedProgressive) {
                return@runCatching fallbackResult
            }
            if (fallbackResult != null && reachableVideoFormat == null) {
                return@runCatching fallbackResult
            }
        }

        val loudnessDb = response.optJSONObject("playerConfig")
            ?.optJSONObject("audioConfig")
            ?.optDouble("loudnessDb", Double.NaN)
            ?.takeIf { !it.isNaN() && it.isFinite() }
            ?: entries.firstOrNull { it.optString("url") == audioFormat?.url }
                ?.optDouble("loudnessDb", Double.NaN)
                ?.takeIf { !it.isNaN() && it.isFinite() }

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
        val durationSeconds = videoDetailsJson
            ?.optString("lengthSeconds")
            ?.toLongOrNull()

        VideoPlaybackStreams(
            videoUrl = videoFormat.url,
            audioUrl = audioFormat?.url ?: videoFormat.url,
            qualities = qualityTracks,
            audioTracks = audioTracks,
            captionTracks = captionTracks,
            title = title,
            author = author,
            description = description,
            viewCount = viewCount,
            publishDate = publishDate,
            durationSeconds = durationSeconds,
            playbackUserAgent = playbackUserAgent,
            isMuxedProgressive = isMuxedProgressive,
            loudnessDb = loudnessDb,
        )
    }.onFailure {
        Log.e(TAG, "fetchVideoPlaybackStreams failed for videoId=$videoId", it)
    }

    private fun isHdrVideoFormat(format: JSONObject): Boolean {
        val colorInfo = format.optJSONObject("colorInfo")
        val transfer = colorInfo?.optString("transferCharacteristics").orEmpty()
        if (transfer == "COLOR_TRANSFER_CHARACTERISTICS_SMPTEST2084" ||
            transfer == "COLOR_TRANSFER_CHARACTERISTICS_ARIB_STD_B67"
        ) {
            return true
        }
        val mime = format.optString("mimeType").lowercase(Locale.ROOT)
        return mime.contains("vp09.02") || mime.contains("vp09.03")
    }

    private fun videoCodecRank(mimeType: String): Int {
        val lower = mimeType.lowercase(Locale.ROOT)
        return when {
            lower.contains("vp9") || lower.contains("vp09") -> 4
            lower.contains("avc1") -> 3
            lower.contains("av01") -> 2
            lower.contains("vp8") -> 1
            else -> 0
        }
    }

    fun fetchSponsorSegments(videoId: String): Result<List<SponsorSegment>> = runCatching {
        require(videoId.matches(Regex("[A-Za-z0-9_-]{11}"))) { "Invalid YouTube video ID" }
        val hashPrefix = MessageDigest.getInstance("SHA-256")
            .digest(videoId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(5)
        val connection = (URL("https://sponsor.ajay.app/api/skipSegments/$hashPrefix")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "HollowTube")
        }
        try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return@runCatching emptyList()
            check(status in 200..299) {
                "SponsorBlock returned HTTP $status"
            }
            val response = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            buildList {
                for (i in 0 until response.length()) {
                    val video = response.optJSONObject(i) ?: continue
                    if (video.optString("videoID") != videoId) continue
                    val segments = video.optJSONArray("segments") ?: continue
                    for (j in 0 until segments.length()) {
                        val segment = segments.optJSONObject(j) ?: continue
                        if (segment.optString("category") != "sponsor" ||
                            segment.optString("actionType", "skip") != "skip"
                        ) {
                            continue
                        }
                        val bounds = segment.optJSONArray("segment") ?: continue
                        if (bounds.length() < 2) continue
                        val start = bounds.optDouble(0, Double.NaN)
                        val end = bounds.optDouble(1, Double.NaN)
                        if (start.isFinite() && end.isFinite() && start >= 0.0 && end > start) {
                            add(SponsorSegment(start, end))
                        }
                    }
                }
            }.sortedBy(SponsorSegment::startSeconds)
        } finally {
            connection.disconnect()
        }
    }.onFailure {
        Log.w(TAG, "fetchSponsorSegments failed for videoId=$videoId", it)
    }

    fun markVideoWatched(
        videoId: String,
        session: YouTubeSession,
    ): Result<Unit> = runCatching {
        require(videoId.matches(Regex("[A-Za-z0-9_-]{11}"))) { "Invalid YouTube video ID" }
        val (response, _) = fetchPlayerResponse(videoId)
        val playbackTracking = response.optJSONObject("playbackTracking")
            ?: throw IllegalStateException("YouTube returned no playback tracking data")
        val cpnAlphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"
        val cpn = buildString(16) {
            repeat(16) { append(cpnAlphabet[Random.nextInt(cpnAlphabet.length)]) }
        }

        listOf(
            "videostatsPlaybackUrl" to false,
            "videostatsWatchtimeUrl" to true,
        ).forEach { (key, isWatchtime) ->
            val baseUrl = playbackTracking.optJSONObject(key)
                ?.optString("baseUrl")
                ?.takeIf(String::isNotBlank)
                ?: throw IllegalStateException("YouTube returned no $key URL")
            val uri = Uri.parse(baseUrl)
            val videoLength = (uri.getQueryParameter("len")?.toDoubleOrNull() ?: 1.5)
                .minus(1.0)
                .coerceAtLeast(0.5)
                .toString()
            val updatedParameters = buildMap {
                put("ver", "2")
                put("cpn", cpn)
                put("cmt", videoLength)
                put("el", "detailpage")
                if (isWatchtime) {
                    put("st", "0")
                    put("et", videoLength)
                }
            }
            val updatedUri = uri.buildUpon()
                .clearQuery()
                .apply {
                    uri.queryParameterNames
                        .filterNot(updatedParameters::containsKey)
                        .forEach { name ->
                            uri.getQueryParameters(name).forEach { value ->
                                appendQueryParameter(name, value)
                            }
                        }
                    updatedParameters.forEach { (name, value) ->
                        appendQueryParameter(name, value)
                    }
                }
                .build()
            sendPlaybackTrackingRequest(updatedUri.toString(), session)
        }
    }.onFailure {
        Log.e(TAG, "markVideoWatched failed for videoId=$videoId", it)
    }

    private fun sendPlaybackTrackingRequest(url: String, session: YouTubeSession) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", ANDROID_USER_AGENT)
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Origin", YouTubeSession.YOUTUBE_ORIGIN)
            setRequestProperty("Referer", "${YouTubeSession.YOUTUBE_ORIGIN}/")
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
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }?.take(300)
                throw IllegalStateException("YouTube playback tracking failed with HTTP $status: $detail")
            }
            connection.inputStream?.close()
        } finally {
            connection.disconnect()
        }
    }

    private fun isPlaybackStreamAvailable(
        url: String,
        type: String,
        label: String,
        userAgent: String,
    ): Boolean {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Range", "bytes=0-65535")
            setRequestProperty("User-Agent", userAgent)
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

    private fun extractAudioTrackType(encodedXtags: String?): String? {
        if (encodedXtags.isNullOrBlank()) return null
        val decoded = runCatching {
            String(
                Base64.decode(
                    encodedXtags,
                    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
                ),
                Charsets.UTF_8,
            )
        }.getOrNull() ?: return null
        val tags = decoded.split(Regex("[^A-Za-z0-9_-]+"))
        val typeIndex = tags.indexOf("acont")
        if (typeIndex < 0) return null
        return tags.getOrNull(typeIndex + 1)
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

    private fun buildAndroidVrContext(visitorData: String? = null): JSONObject {
        val client = JSONObject()
            .put("clientName", "ANDROID_VR")
            .put("clientVersion", ANDROID_VR_CLIENT_VERSION)
            .put("hl", "uk")
            .put("gl", "UA")
            .put("deviceMake", "Oculus")
            .put("deviceModel", "Quest 3")
            .put("osName", "Android")
            .put("osVersion", "12L")
            .put("androidSdkVersion", 32)
            .put("userAgent", ANDROID_VR_USER_AGENT)
            .apply {
                if (!visitorData.isNullOrBlank()) put("visitorData", visitorData)
            }
        return JSONObject().put("client", client)
    }

    private fun buildAndroidContext(visitorData: String? = null): JSONObject {
        val client = JSONObject()
            .put("clientName", "ANDROID")
            .put("clientVersion", ANDROID_CLIENT_VERSION)
            .put("hl", "uk")
            .put("gl", "UA")
            .put("androidSdkVersion", 35)
            .put("osName", "Android")
            .put("osVersion", "15")
            .put("platform", "MOBILE")
            .apply {
                if (!visitorData.isNullOrBlank()) put("visitorData", visitorData)
            }
        return JSONObject().put("client", client)
    }

    private fun buildIosContext(visitorData: String? = null): JSONObject {
        val client = JSONObject()
            .put("clientName", "IOS")
            .put("clientVersion", IOS_CLIENT_VERSION)
            .put("hl", "uk")
            .put("gl", "UA")
            .put("deviceMake", "Apple")
            .put("deviceModel", "iPhone16,2")
            .put("userAgent", IOS_USER_AGENT)
            .put("osName", "iPhone")
            .put("osVersion", "18.3.2.22D82")
            .put("platform", "MOBILE")
            .apply {
                if (!visitorData.isNullOrBlank()) put("visitorData", visitorData)
            }
        return JSONObject().put("client", client)
    }

    private fun buildIosProducerContext(visitorData: String? = null): JSONObject {
        val client = JSONObject()
            .put("clientName", "IOS_PRODUCER")
            .put("clientVersion", IOS_PRODUCER_CLIENT_VERSION)
            .put("hl", "uk")
            .put("gl", "UA")
            .put("deviceMake", "Apple")
            .put("deviceModel", "iPhone16,2")
            .put("userAgent", IOS_PRODUCER_USER_AGENT)
            .put("osName", "iPhone")
            .put("osVersion", "18.6.2.22G100")
            .put("platform", "MOBILE")
            .apply {
                if (!visitorData.isNullOrBlank()) put("visitorData", visitorData)
            }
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
            useCaches = false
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

    private fun collectHomeShorts(
        node: Any?,
        out: MutableMap<String, VideoItem>,
    ) {
        when (node) {
            is JSONObject -> {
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
                    val key = keys.next()
                    if (
                        key == "reelItemRenderer" ||
                        key == "shortsLockupViewModel" ||
                        key == "reelWatchSequenceItem"
                    ) continue
                    collectHomeShorts(node.opt(key), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectHomeShorts(node.opt(i), out)
                }
            }
        }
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
        val rawTitle = obj.optJSONObject("overlayMetadata")
            ?.optJSONObject("primaryText")
            ?.let(::extractModernText)
            ?: obj.optJSONObject("title")?.let(::extractModernText)
            ?: obj.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: obj.optJSONObject("overlayMetadata")?.let(::extractText)
            ?: obj.optJSONObject("accessibilityText")?.optString("content")?.takeIf { it.isNotBlank() }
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
        includeMixes: Boolean = false,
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
                node.optJSONObject("gridVideoRenderer")?.let { gvr ->
                    parseVideoRenderer(gvr)?.let { out.putIfAbsent(it.id, it) }
                }
                node.optJSONObject("lockupViewModel")?.let { lvm ->
                    val parsed = parseLockupViewModel(lvm)
                        ?: if (includeMixes) parseMixLockupViewModel(lvm) else null
                    parsed?.let { out.putIfAbsent(it.id, it) }
                }
                if (includeMixes) {
                    listOf("radioRenderer", "compactRadioRenderer").forEach { key ->
                        node.optJSONObject(key)?.let(::parseRadioRenderer)?.let { mix ->
                            out.putIfAbsent(mix.id, mix)
                        }
                    }
                }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (
                        key == "videoRenderer" ||
                        key == "compactVideoRenderer" ||
                        key == "playlistVideoRenderer" ||
                        key == "gridVideoRenderer" ||
                        key == "lockupViewModel" ||
                        key == "radioRenderer" ||
                        key == "compactRadioRenderer"
                    ) continue
                    collectVideos(node.opt(key), out, includeMixes)
                }
            }

            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectVideos(node.opt(i), out, includeMixes)
                }
            }
        }
    }

    private fun parseMixLockupViewModel(obj: JSONObject): VideoItem? {
        val contentType = obj.optString("contentType")
        val contentId = obj.optString("contentId")
        val watchEndpoint = findObjectByKey(obj, "watchEndpoint")
        val playlistId = watchEndpoint?.optString("playlistId")?.takeIf { it.isNotBlank() }
            ?: contentId.takeIf { it.isNotBlank() }
            ?: return null
        val isMix = contentType == "LOCKUP_CONTENT_TYPE_MIX" || playlistId.startsWith("RD")
        if (!isMix) return null

        val videoId = watchEndpoint?.optString("videoId")?.takeIf { it.length == 11 }
            ?: findStringByKey(obj, "videoId")?.takeIf { it.length == 11 }
            ?: return null

        val metadataView = obj.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
            ?: return null
        val rawTitle = extractModernText(metadataView.optJSONObject("title"))
            ?: metadataView.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: return null
        val title = cleanModernTitle(rawTitle)

        val subtitleParts = mutableListOf<String>()
        val metadataRows = metadataView
            .optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
        if (metadataRows != null) {
            for (r in 0 until metadataRows.length()) {
                val parts = metadataRows.optJSONObject(r)?.optJSONArray("metadataParts") ?: continue
                for (p in 0 until parts.length()) {
                    val textPart = parts.optJSONObject(p)?.optJSONObject("text")
                    val content = extractModernText(textPart)
                        ?: textPart?.optString("content")?.takeIf { it.isNotBlank() }
                        ?: continue
                    subtitleParts.add(content)
                }
            }
        }

        val imageObj = obj.optJSONObject("contentImage")
            ?.let { it.optJSONObject("collectionThumbnailViewModel") ?: it }
            ?.let { it.optJSONObject("primaryThumbnail") ?: it }
            ?.optJSONObject("thumbnailViewModel")
        val thumbnail = normalizeUrl(
            extractBestThumbnailFromSources(
                imageObj?.optJSONObject("image")?.optJSONArray("sources"),
            ) ?: findThumbnailUrl(obj),
        ) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        return VideoItem(
            id = videoId,
            title = title,
            channelName = subtitleParts.firstOrNull() ?: "YouTube Mix",
            thumbnailUrl = thumbnail,
            metadataText = subtitleParts.drop(1).joinToString(" • ").takeIf { it.isNotBlank() },
            isMix = true,
            mixPlaylistId = playlistId,
        )
    }

    private fun parseRadioRenderer(obj: JSONObject): VideoItem? {
        val playlistId = obj.optString("playlistId").takeIf { it.isNotBlank() } ?: return null
        val videoId = obj.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.length == 11 }
            ?: findStringByKey(obj, "videoId")?.takeIf { it.length == 11 }
            ?: return null
        val title = extractText(obj.optJSONObject("title"))?.takeIf { it.isNotBlank() } ?: return null
        val subtitle = extractText(obj.optJSONObject("shortBylineText"))
            ?: extractText(obj.optJSONObject("longBylineText"))
            ?: extractText(obj.optJSONObject("videoCountText"))
            ?: "YouTube Mix"
        val thumbnail = normalizeUrl(
            extractBestThumbnail(obj.optJSONObject("thumbnail")) ?: findThumbnailUrl(obj),
        ) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        return VideoItem(
            id = videoId,
            title = title,
            channelName = subtitle,
            thumbnailUrl = thumbnail,
            isMix = true,
            mixPlaylistId = playlistId,
        )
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
        val channelId = extractChannelId(
            obj.optJSONObject("ownerText")
                ?: obj.optJSONObject("longBylineText")
                ?: obj.optJSONObject("shortBylineText"),
        ) ?: extractChannelId(obj.optJSONObject("channelThumbnailSupportedRenderers"))
            ?: extractChannelId(obj)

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
            channelId = channelId,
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
            channelId = extractChannelId(obj),
        )
    }

    private fun extractChannelId(node: Any?): String? {
        val directId = (node as? JSONObject)
            ?.optString("channelId")
            ?.takeIf { it.startsWith("UC") }
        return directId ?: findObjectByKey(node, "browseEndpoint")
            ?.optString("browseId")
            ?.takeIf { it.startsWith("UC") }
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

    private fun findBooleanByKey(node: Any?, targetKey: String): Boolean? {
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey) && node.opt(targetKey) is Boolean) {
                    return node.optBoolean(targetKey)
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findBooleanByKey(node.opt(keys.next()), targetKey)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findBooleanByKey(node.opt(i), targetKey)?.let { return it }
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
