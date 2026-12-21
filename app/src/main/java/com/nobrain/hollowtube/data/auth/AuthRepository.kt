package com.nobrain.hollowtube.data.auth

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.core.content.edit
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Репозиторій авторизації у стилі Metrolist:
 * зберігає WebView cookie-сесію (`SAPISID`, `visitorData`, `dataSyncId`, `pageId`),
 * підтягує список профілів/каналів (Brand Accounts) через [InnerTubeClient]
 * та дозволяє перемикати активний профіль.
 */
class AuthRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _authState = MutableStateFlow<AuthState>(loadSavedSessionState())
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _availableProfiles = MutableStateFlow<List<YouTubeAccountProfile>>(emptyList())
    val availableProfiles: StateFlow<List<YouTubeAccountProfile>> = _availableProfiles.asStateFlow()

    val currentSession: YouTubeSession?
        get() = (_authState.value as? AuthState.SignedIn)?.session

    /**
     * Викликається з WebView після того, як користувач увійшов у Google / YouTube
     * і у CookieManager з'явився `SAPISID`.
     */
    suspend fun completeWebViewLogin(
        cookieHeader: String,
        visitorData: String?,
        dataSyncId: String?,
    ): Boolean {
        val sapisid = YouTubeSession.extractSapisid(cookieHeader) ?: return false
        _authState.value = AuthState.Loading

        val initialSession = YouTubeSession(
            cookie = cookieHeader,
            sapisid = sapisid,
            visitorData = visitorData?.takeIf { it.isNotBlank() },
            dataSyncId = dataSyncId?.takeIf { it.isNotBlank() },
        )

        val (enrichedSession, profiles) = withContext(Dispatchers.IO) {
            val info = InnerTubeClient.fetchAccountInfo(initialSession) ?: initialSession
            val list = InnerTubeClient.fetchAccountList(info)
            info to list
        }

        saveSession(enrichedSession)
        _availableProfiles.value = profiles
        _authState.value = AuthState.SignedIn(enrichedSession)
        return true
    }

    /**
     * Оновлює дані активного профілю та список доступних каналів (Brand Accounts).
     */
    suspend fun refreshAccountInfoAndProfiles() {
        val session = currentSession ?: return

        val (updatedSession, profiles) = withContext(Dispatchers.IO) {
            val info = if (session.avatarUrl.isNullOrBlank() || session.accountName == DEFAULT_ACCOUNT_NAME) {
                InnerTubeClient.fetchAccountInfo(session) ?: session
            } else {
                session
            }
            val list = InnerTubeClient.fetchAccountList(info)
            info to list
        }

        if (profiles.isNotEmpty()) {
            _availableProfiles.value = profiles.map { profile ->
                val active = isProfileActive(profile, updatedSession)
                profile.copy(isSelected = active)
            }
        }

        if (updatedSession != session) {
            saveSession(updatedSession)
            _authState.value = AuthState.SignedIn(updatedSession)
        }
    }

    /**
     * Перемикає активний профіль / канал (наприклад, між особистим і Brand Account).
     */
    suspend fun selectProfile(profile: YouTubeAccountProfile) {
        val current = currentSession ?: return
        val switched = current.copy(
            pageId = profile.pageId,
            dataSyncId = profile.dataSyncId ?: current.dataSyncId,
            accountName = profile.name,
            accountHandle = profile.handle ?: current.accountHandle,
            avatarUrl = profile.avatarUrl ?: current.avatarUrl,
        )

        saveSession(switched)
        _availableProfiles.value = _availableProfiles.value.map {
            it.copy(isSelected = it.id == profile.id)
        }
        _authState.value = AuthState.SignedIn(switched)
    }

    /**
     * Вихід з акаунта: очищає cookies у WebView, WebStorage та локальну сесію.
     */
    suspend fun signOut() {
        withContext(Dispatchers.Main) {
            runCatching {
                val cookieManager = CookieManager.getInstance()
                cookieManager.removeAllCookies(null)
                cookieManager.flush()
                WebStorage.getInstance().deleteAllData()
            }
        }
        clearSavedSession()
        _availableProfiles.value = emptyList()
        _authState.value = AuthState.SignedOut
    }

    private fun isProfileActive(profile: YouTubeAccountProfile, session: YouTubeSession): Boolean = when {
        !session.pageId.isNullOrBlank() -> profile.pageId == session.pageId
        !profile.pageId.isNullOrBlank() -> false
        else -> profile.isSelected || profile.name == session.accountName
    }

    private fun loadSavedSessionState(): AuthState {
        val cookie = prefs.getString(KEY_COOKIE, null) ?: return AuthState.SignedOut
        val sapisid = prefs.getString(KEY_SAPISID, null)
            ?: YouTubeSession.extractSapisid(cookie)
            ?: return AuthState.SignedOut

        return AuthState.SignedIn(
            YouTubeSession(
                cookie = cookie,
                sapisid = sapisid,
                visitorData = prefs.getString(KEY_VISITOR_DATA, null),
                dataSyncId = prefs.getString(KEY_DATA_SYNC_ID, null),
                pageId = prefs.getString(KEY_PAGE_ID, null),
                accountName = prefs.getString(KEY_NAME, null) ?: DEFAULT_ACCOUNT_NAME,
                accountEmail = prefs.getString(KEY_EMAIL, null),
                accountHandle = prefs.getString(KEY_HANDLE, null),
                avatarUrl = prefs.getString(KEY_AVATAR_URL, null),
            ),
        )
    }

    private fun saveSession(session: YouTubeSession) {
        prefs.edit {
            putString(KEY_COOKIE, session.cookie)
            putString(KEY_SAPISID, session.sapisid)
            putString(KEY_VISITOR_DATA, session.visitorData)
            putString(KEY_DATA_SYNC_ID, session.dataSyncId)
            putString(KEY_PAGE_ID, session.pageId)
            putString(KEY_NAME, session.accountName)
            putString(KEY_EMAIL, session.accountEmail)
            putString(KEY_HANDLE, session.accountHandle)
            putString(KEY_AVATAR_URL, session.avatarUrl)
        }
    }

    private fun clearSavedSession() {
        prefs.edit { clear() }
    }

    companion object {
        private const val PREFS_NAME = "hollowtube_metrolist_auth"
        private const val DEFAULT_ACCOUNT_NAME = "YouTube Account"
        private const val KEY_COOKIE = "inner_tube_cookie"
        private const val KEY_SAPISID = "sapisid"
        private const val KEY_VISITOR_DATA = "visitor_data"
        private const val KEY_DATA_SYNC_ID = "data_sync_id"
        private const val KEY_PAGE_ID = "page_id"
        private const val KEY_NAME = "account_name"
        private const val KEY_EMAIL = "account_email"
        private const val KEY_HANDLE = "account_handle"
        private const val KEY_AVATAR_URL = "avatar_url"
    }
}
