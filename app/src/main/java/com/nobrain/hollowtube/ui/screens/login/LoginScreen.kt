package com.nobrain.hollowtube.ui.screens.login

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.data.auth.YouTubeSession

private const val YOUTUBE_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fm.youtube.com%2F"

/**
 * Екран авторизації через Google / YouTube у стилі Metrolist:
 * вбудований WebView відкриває офіційну сторінку входу Google,
 * після успішного входу зчитує cookies (`SAPISID`), `visitorData` і `dataSyncId`.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(
    onLoginCaptured: (cookie: String, visitorData: String?, dataSyncId: String?) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var hasCapturedSession by remember { mutableStateOf(false) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBackClick()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        // Компактна верхня панель із кнопкою назад
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.auth_login_screen_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isLoading && loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { context ->
                WebView(context).apply {
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(this, true)

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        setSupportZoom(true)
                        builtInZoomControls = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            loadProgress = newProgress
                            isLoading = newProgress < 100
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean = false

                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: Bitmap?,
                        ) {
                            isLoading = true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isLoading = false
                            if (hasCapturedSession || url.isNullOrBlank()) return

                            val isYouTubeHost = url.contains("youtube.com")
                            if (!isYouTubeHost) return

                            val mergedCookie = listOfNotNull(
                                cookieManager.getCookie(url),
                                cookieManager.getCookie("https://www.youtube.com"),
                                cookieManager.getCookie("https://m.youtube.com"),
                            )
                                .flatMap { it.split(";") }
                                .mapNotNull { part ->
                                    val idx = part.indexOf('=')
                                    if (idx <= 0) return@mapNotNull null
                                    part.substring(0, idx).trim() to part.substring(idx + 1).trim()
                                }
                                .toMap()
                                .entries
                                .joinToString("; ") { "${it.key}=${it.value}" }

                            if (YouTubeSession.extractSapisid(mergedCookie) != null) {
                                hasCapturedSession = true
                                cookieManager.flush()

                                val cookie = mergedCookie

                                val js = """
                                    (function() {
                                        var vd = '';
                                        var dsi = '';
                                        try {
                                            if (window.ytcfg && typeof window.ytcfg.get === 'function') {
                                                vd = window.ytcfg.get('VISITOR_DATA') || '';
                                                dsi = window.ytcfg.get('DATASYNC_ID') || '';
                                            }
                                        } catch (e) {}
                                        return JSON.stringify({ visitorData: vd, dataSyncId: dsi });
                                    })();
                                """.trimIndent()

                                view?.evaluateJavascript(js) { rawResult ->
                                    var visitorData: String? = null
                                    var dataSyncId: String? = null
                                    runCatching {
                                        val unquoted = rawResult
                                            ?.removePrefix("\"")
                                            ?.removeSuffix("\"")
                                            ?.replace("\\\"", "\"")
                                            ?.replace("\\\\", "\\")
                                        if (!unquoted.isNullOrBlank() && unquoted != "null") {
                                            val json = org.json.JSONObject(unquoted)
                                            visitorData = json.optString("visitorData").takeIf { it.isNotBlank() }
                                            dataSyncId = json.optString("dataSyncId").takeIf { it.isNotBlank() }
                                        }
                                    }
                                    onLoginCaptured(cookie, visitorData, dataSyncId)
                                }
                            }
                        }
                    }

                    loadUrl(YOUTUBE_LOGIN_URL)
                    webViewRef = this
                }
            },
        )
    }
}
