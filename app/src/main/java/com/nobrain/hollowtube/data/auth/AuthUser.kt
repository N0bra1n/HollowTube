package com.nobrain.hollowtube.data.auth

import java.security.MessageDigest

/**
 * Окремий профіль / канал (основний або Brand Account) у межах одного Google акаунта.
 */
data class YouTubeAccountProfile(
    val id: String,
    val name: String,
    val handle: String? = null,
    val byline: String? = null,
    val avatarUrl: String? = null,
    val pageId: String? = null,
    val dataSyncId: String? = null,
    val isSelected: Boolean = false,
) {
    val initials: String
        get() = name
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank {
                handle?.removePrefix("@")?.firstOrNull()?.uppercaseChar()?.toString() ?: "Y"
            }
}

/**
 * Сесія YouTube / Google у стилі Metrolist (InnerTube cookie auth).
 * Зберігає cookie-заголовок, SAPISID, visitorData, dataSyncId та активний Brand Account (`pageId`).
 */
data class YouTubeSession(
    val cookie: String,
    val sapisid: String,
    val visitorData: String? = null,
    val dataSyncId: String? = null,
    val pageId: String? = null,
    val accountName: String = "YouTube Account",
    val accountEmail: String? = null,
    val accountHandle: String? = null,
    val avatarUrl: String? = null,
) {
    val initials: String
        get() = accountName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank {
                accountEmail?.firstOrNull()?.uppercaseChar()?.toString()
                    ?: accountHandle?.removePrefix("@")?.firstOrNull()?.uppercaseChar()?.toString()
                    ?: "Y"
            }

    /**
     * Генерує заголовок `Authorization: SAPISIDHASH <timestamp>_<sha1>` для запитів до InnerTube API.
     */
    fun buildSapisidHashHeader(
        origin: String = YOUTUBE_ORIGIN,
        timestampSeconds: Long = System.currentTimeMillis() / 1000L,
    ): String {
        val raw = "$timestampSeconds $sapisid $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${timestampSeconds}_$hex"
    }

    companion object {
        const val YOUTUBE_ORIGIN = "https://www.youtube.com"

        /**
         * Витягує значення cookie `SAPISID` (або `__Secure-3PAPISID`) із рядка `Cookie` header.
         */
        fun extractSapisid(cookieHeader: String): String? {
            val map = parseCookieString(cookieHeader)
            return map["SAPISID"] ?: map["__Secure-3PAPISID"] ?: map["__Secure-1PAPISID"]
        }

        fun parseCookieString(cookieHeader: String): Map<String, String> =
            cookieHeader.split(";")
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0) return@mapNotNull null
                    val key = part.substring(0, idx).trim()
                    val value = part.substring(idx + 1).trim()
                    if (key.isEmpty()) null else key to value
                }
                .toMap()
    }
}

/**
 * Стан авторизації додатку HollowTube.
 */
sealed interface AuthState {
    data object SignedOut : AuthState
    data object Loading : AuthState
    data class SignedIn(val session: YouTubeSession) : AuthState
    data class Error(val message: String) : AuthState
}
