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
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"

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
            Log.e(TAG, "POST $endpoint returned HTTP $code: $errBody")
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
                node.optJSONObject("lockupViewModel")?.let { lvm ->
                    parseLockupViewModel(lvm)?.let { out.putIfAbsent(it.id, it) }
                }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "videoRenderer" || key == "compactVideoRenderer" || key == "lockupViewModel") continue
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
