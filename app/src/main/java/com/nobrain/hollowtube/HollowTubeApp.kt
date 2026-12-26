package com.nobrain.hollowtube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nobrain.hollowtube.data.auth.AuthRepository
import com.nobrain.hollowtube.data.auth.AuthState
import com.nobrain.hollowtube.data.auth.YouTubeAccountProfile
import com.nobrain.hollowtube.data.history.WatchHistoryRepository
import com.nobrain.hollowtube.data.innertube.HomeFeedState
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import com.nobrain.hollowtube.data.innertube.LibraryPlaylist
import com.nobrain.hollowtube.data.innertube.LibraryState
import com.nobrain.hollowtube.data.innertube.PlaylistState
import com.nobrain.hollowtube.data.innertube.YouTubeLibrary
import com.nobrain.hollowtube.data.innertube.VideoItem
import com.nobrain.hollowtube.data.settings.AppThemeMode
import com.nobrain.hollowtube.ui.screens.player.YouTubePlayerOverlay
import androidx.media3.exoplayer.ExoPlayer
import com.nobrain.hollowtube.ui.components.FloatingBottomBar
import com.nobrain.hollowtube.ui.components.FloatingTopBar
import com.nobrain.hollowtube.ui.navigation.HollowTubeDestination
import com.nobrain.hollowtube.ui.navigation.HollowTubeNavHost
import com.nobrain.hollowtube.ui.theme.HollowTubeTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FloatingTopBarTotalHeight = 58.dp
private val FloatingBottomBarTotalHeight = 76.dp

/**
 * Кореневий Composable додатку HollowTube.
 * Використовує edge-to-edge Box із плаваючими верхньою та нижньою панелями
 * поверх контенту навігаційного графу.
 */
@Composable
fun HollowTubeApp(
    isInPipMode: Boolean = false,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    skipSponsorsAutomatically: Boolean = true,
    onThemeModeChanged: (AppThemeMode) -> Unit = {},
    onSkipSponsorsAutomaticallyChanged: (Boolean) -> Unit = {},
    onPipEligibilityChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val authRepository = remember(context) { AuthRepository(context) }
    val authState by authRepository.authState.collectAsState()
    val availableProfiles by authRepository.availableProfiles.collectAsState()
    val currentSession = (authState as? AuthState.SignedIn)?.session
    val watchHistoryRepository = remember(context) { WatchHistoryRepository(context) }
    var watchHistory by remember(watchHistoryRepository) {
        mutableStateOf(watchHistoryRepository.getHistory())
    }
    val recordWatchedVideo: (VideoItem) -> Unit = { video ->
        watchHistory = watchHistoryRepository.record(video)
        currentSession?.let { session ->
            coroutineScope.launch(Dispatchers.IO) {
                InnerTubeClient.markVideoWatched(video.id, session)
            }
        }
    }

    var homeFeedState by remember { mutableStateOf<HomeFeedState>(HomeFeedState.Loading) }
    var libraryState by remember { mutableStateOf<LibraryState>(LibraryState.Loading) }
    var playlistState by remember { mutableStateOf<PlaylistState?>(null) }
    var isHomeFeedRefreshing by remember { mutableStateOf(false) }
    var isRefreshingProfiles by remember { mutableStateOf(false) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var activePlaybackVideo by remember { mutableStateOf<VideoItem?>(null) }
    var activePlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var isLibraryDetailOpen by remember { mutableStateOf(false) }
    var homeFeedRequestId by remember { mutableIntStateOf(0) }
    var homeScrollToTopTrigger by remember { mutableIntStateOf(0) }
    var libraryRequestId by remember { mutableIntStateOf(0) }
    var playlistRequestId by remember { mutableIntStateOf(0) }
    val collapseProgress = remember {
        Animatable(0f).apply { updateBounds(0f, 1f) }
    }
    val hazeState = rememberHazeState()

    LaunchedEffect(selectedVideo, activePlayer) {
        onPipEligibilityChanged(selectedVideo != null && activePlayer != null)
    }

    LaunchedEffect(activePlaybackVideo?.id, activePlayer, currentSession) {
        val video = activePlaybackVideo ?: return@LaunchedEffect
        val player = activePlayer ?: return@LaunchedEffect
        var playedDurationMs = 0L
        while (true) {
            delay(1_000)
            if (player.isPlaying) playedDurationMs += 1_000
            if (playedDurationMs >= 10_000 || player.playbackState == Player.STATE_ENDED) {
                recordWatchedVideo(video)
                return@LaunchedEffect
            }
        }
    }

    LaunchedEffect(isPlayerExpanded, selectedVideo?.id) {
        if (selectedVideo != null) {
            collapseProgress.animateTo(
                targetValue = if (isPlayerExpanded) 0f else 1f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 360f,
                ),
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose { activePlayer?.release() }
    }

    val feedPrefs = remember(context) {
        context.getSharedPreferences("hollowtube_feed", Context.MODE_PRIVATE)
    }

    val loadHomeFeed: (Boolean) -> Unit = { pullToRefresh ->
        val requestId = ++homeFeedRequestId
        val previousSuccess = homeFeedState as? HomeFeedState.Success
        val sessionPreviousIds = previousSuccess?.videos?.map { it.id }?.toSet().orEmpty()
        val persistedPreviousIds = feedPrefs.getStringSet("last_home_ids", emptySet()).orEmpty()
        val previousIds = sessionPreviousIds + persistedPreviousIds
        coroutineScope.launch {
            if (pullToRefresh) {
                isHomeFeedRefreshing = true
            } else {
                homeFeedState = HomeFeedState.Loading
            }

            val result = withContext(Dispatchers.IO) {
                val page1Result = InnerTubeClient.fetchHomeFeedPage(currentSession)
                page1Result.map { page1 ->
                    val page2 = if (page1.continuationToken != null) {
                        InnerTubeClient.fetchHomeFeedPage(currentSession, page1.continuationToken).getOrNull()
                    } else {
                        null
                    }
                    val combinedVideos = (page1.videos + page2?.videos.orEmpty()).distinctBy { it.id }
                    val fresh = combinedVideos.filterNot { it.id in previousIds }.shuffled()
                    val seen = combinedVideos.filter { it.id in previousIds }.shuffled()
                    val finalVideos = fresh + seen
                    feedPrefs.edit()
                        .putStringSet("last_home_ids", finalVideos.take(40).map { it.id }.toSet())
                        .apply()
                    val homeShorts = (page1.shorts + page2?.shorts.orEmpty()).distinctBy { it.id }
                    val extraShorts = if (homeShorts.size < 8) {
                        InnerTubeClient.fetchShortsPage(currentSession).getOrNull()?.videos.orEmpty()
                    } else {
                        emptyList()
                    }
                    val allShorts = (homeShorts + extraShorts).distinctBy { it.id }.shuffled()
                    page1.copy(
                        videos = finalVideos,
                        shorts = allShorts,
                        continuationToken = page2?.continuationToken ?: page1.continuationToken,
                    )
                }
            }
            if (requestId == homeFeedRequestId) {
                homeFeedState = result.fold(
                    onSuccess = { page ->
                        HomeFeedState.Success(
                            videos = page.videos,
                            shorts = page.shorts,
                            isPersonalized = currentSession != null,
                            continuationToken = page.continuationToken,
                        )
                    },
                    onFailure = { error ->
                        HomeFeedState.Error(error.message ?: "Unknown error")
                    },
                )
                isHomeFeedRefreshing = false
            }
        }
    }

    val loadMoreHomeFeed: () -> Unit = {
        val current = homeFeedState as? HomeFeedState.Success
        val token = current?.continuationToken
        if (current != null && !current.isLoadingMore && !token.isNullOrBlank()) {
            val requestId = homeFeedRequestId
            homeFeedState = current.copy(isLoadingMore = true)
            coroutineScope.launch {
                val result = withContext(Dispatchers.IO) {
                    InnerTubeClient.fetchHomeFeedPage(currentSession, token)
                }
                if (requestId == homeFeedRequestId) {
                    homeFeedState = result.fold(
                        onSuccess = { page ->
                            val mergedVideos = (current.videos + page.videos).distinctBy { it.id }
                            val mergedShorts = (current.shorts + page.shorts).distinctBy { it.id }
                            current.copy(
                                videos = mergedVideos,
                                shorts = mergedShorts,
                                continuationToken = page.continuationToken,
                                isLoadingMore = false,
                            )
                        },
                        onFailure = {
                            current.copy(isLoadingMore = false)
                        },
                    )
                }
            }
        }
    }

    val loadLibrary: () -> Unit = {
        val requestId = ++libraryRequestId
        coroutineScope.launch {
            val session = currentSession
            if (session == null) {
                if (requestId == libraryRequestId) {
                    libraryState = LibraryState.Success(YouTubeLibrary())
                }
            } else {
                libraryState = LibraryState.Loading
                val result = withContext(Dispatchers.IO) {
                    InnerTubeClient.fetchLibrary(session)
                }
                if (requestId == libraryRequestId) {
                    libraryState = result.fold(
                        onSuccess = { LibraryState.Success(it) },
                        onFailure = { LibraryState.Error(it.message ?: "Unknown error") },
                    )
                }
            }
        }
    }

    LaunchedEffect(currentSession?.sapisid, currentSession?.pageId, currentSession?.dataSyncId) {
        isRefreshingProfiles = currentSession != null
        try {
            authRepository.refreshAccountInfoAndProfiles()
        } finally {
            isRefreshingProfiles = false
        }
        loadHomeFeed(false)
        loadLibrary()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var wasStopped by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> wasStopped = true
                Lifecycle.Event.ON_START -> {
                    if (wasStopped) {
                        wasStopped = false
                        if (homeFeedState is HomeFeedState.Success && !isHomeFeedRefreshing) {
                            loadHomeFeed(true)
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = HollowTubeDestination.fromRoute(backStackEntry?.destination?.route)
    val showChrome = currentDestination != HollowTubeDestination.Login &&
        currentDestination != HollowTubeDestination.ChannelProfile
    val showTopChrome = showChrome &&
        currentDestination != HollowTubeDestination.Shorts &&
        !(currentDestination == HollowTubeDestination.Library && isLibraryDetailOpen)

    val navigateSingleTop: (HollowTubeDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openVideo: (VideoItem) -> Unit = { video ->
        val wasEmpty = selectedVideo == null
        if (activePlaybackVideo?.id != video.id && selectedVideo?.id != video.id) {
            activePlayer?.release()
            activePlayer = null
            activePlaybackVideo = null
        }
        selectedVideo = video
        isPlayerExpanded = true
        if (wasEmpty) {
            coroutineScope.launch { collapseProgress.snapTo(0f) }
        }
    }
    val minimizePlayer: () -> Unit = {
        isPlayerExpanded = false
    }
    val expandMiniPlayer: () -> Unit = {
        isPlayerExpanded = true
    }
    val closeMiniPlayer: () -> Unit = {
        isPlayerExpanded = false
        selectedVideo = null
        activePlaybackVideo = null
        activePlayer?.release()
        activePlayer = null
    }

    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val screenContentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = statusBarTopPadding + FloatingTopBarTotalHeight + 8.dp,
        bottom = navBarBottomPadding + FloatingBottomBarTotalHeight + 8.dp,
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .hazeSource(hazeState),
            ) {
                HollowTubeNavHost(
                navController = navController,
                contentPadding = screenContentPadding,
                playerContentPadding = PaddingValues(
                    top = statusBarTopPadding,
                    bottom = navBarBottomPadding,
                ),
                authState = authState,
                themeMode = themeMode,
                skipSponsorsAutomatically = skipSponsorsAutomatically,
                onThemeModeChanged = onThemeModeChanged,
                onSkipSponsorsAutomaticallyChanged = onSkipSponsorsAutomaticallyChanged,
                availableProfiles = availableProfiles,
                isRefreshingProfiles = isRefreshingProfiles,
                homeFeedState = homeFeedState,
                watchHistory = watchHistory,
                libraryState = libraryState,
                playlistState = playlistState,
                isHomeFeedRefreshing = isHomeFeedRefreshing,
                isFeedPreviewEnabled = selectedVideo == null,
                homeScrollToTopTrigger = homeScrollToTopTrigger,
                onRefreshHomeFeed = { loadHomeFeed(true) },
                onLoadMoreHomeFeed = loadMoreHomeFeed,
                onRefreshLibrary = loadLibrary,
                onOpenProfileClick = { navigateSingleTop(HollowTubeDestination.Profile) },
                onLibraryDetailVisibilityChanged = { isLibraryDetailOpen = it },
                onPlaylistClick = { playlist: LibraryPlaylist ->
                    val requestId = ++playlistRequestId
                    val session = currentSession
                    if (session == null) {
                        playlistState = PlaylistState.Error(context.getString(R.string.library_auth_required))
                    } else {
                        playlistState = PlaylistState.Loading
                        coroutineScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                InnerTubeClient.fetchPlaylist(session, playlist)
                            }
                            if (requestId == playlistRequestId) {
                                playlistState = result.fold(
                                    onSuccess = { it },
                                    onFailure = { PlaylistState.Error(it.message ?: "Unknown error") },
                                )
                            }
                        }
                    }
                },
                onVideoClick = openVideo,
                onVideoWatched = { video ->
                    recordWatchedVideo(video)
                },
                onChannelClick = { channelId ->
                    isPlayerExpanded = false
                    navController.navigate(HollowTubeDestination.ChannelProfile.routeFor(channelId)) {
                        launchSingleTop = true
                    }
                },
                onOpenLoginClick = {
                    navController.navigate(HollowTubeDestination.Login.route)
                },
                onLoginCaptured = { cookie, visitorData, dataSyncId ->
                    navController.popBackStack()
                    coroutineScope.launch {
                        authRepository.completeWebViewLogin(
                            cookieHeader = cookie,
                            visitorData = visitorData,
                            dataSyncId = dataSyncId,
                        )
                    }
                },
                onSignOutClick = {
                    coroutineScope.launch {
                        authRepository.signOut()
                    }
                },
                onProfileSelected = { profile: YouTubeAccountProfile ->
                    coroutineScope.launch {
                        authRepository.selectProfile(profile)
                    }
                },
                onRefreshProfiles = {
                    coroutineScope.launch {
                        isRefreshingProfiles = true
                        try {
                            authRepository.refreshAccountInfoAndProfiles()
                        } finally {
                            isRefreshingProfiles = false
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
                )
            }

            val chromeAlpha = if (selectedVideo == null) 1f else collapseProgress.value.coerceIn(0f, 1f)

            if (showTopChrome && chromeAlpha > 0.01f) {
                FloatingTopBar(
                    title = stringResource(currentDestination.titleRes),
                    isNotificationsActive = currentDestination == HollowTubeDestination.Notifications,
                    isSearchActive = currentDestination == HollowTubeDestination.Search,
                    isProfileActive = currentDestination == HollowTubeDestination.Profile,
                    userInitials = currentSession?.initials,
                    userAvatarUrl = currentSession?.avatarUrl,
                    onNotificationsClick = { navigateSingleTop(HollowTubeDestination.Notifications) },
                    onSearchClick = { navigateSingleTop(HollowTubeDestination.Search) },
                    onProfileClick = { navigateSingleTop(HollowTubeDestination.Profile) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { alpha = chromeAlpha },
                )
            }

            if (showChrome && chromeAlpha > 0.01f) {
                FloatingBottomBar(
                    currentDestination = currentDestination,
                    hazeState = hazeState,
                    onTabSelected = { tab ->
                        if (tab.destination == HollowTubeDestination.Home &&
                            currentDestination == HollowTubeDestination.Home
                        ) {
                            homeScrollToTopTrigger++
                        } else {
                            navigateSingleTop(tab.destination)
                        }
                    },
                    onUploadClick = { navigateSingleTop(HollowTubeDestination.Upload) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer { alpha = chromeAlpha },
                )
            }

            val video = selectedVideo
            if (video != null && currentDestination != HollowTubeDestination.Login) {
                val relatedVideos = (homeFeedState as? HomeFeedState.Success)
                    ?.videos
                    .orEmpty()
                    .filterNot { it.id == video.id }
                YouTubePlayerOverlay(
                    video = video,
                    relatedVideos = relatedVideos,
                    isExpanded = isPlayerExpanded,
                    isInPipMode = isInPipMode,
                    skipSponsorsAutomatically = skipSponsorsAutomatically,
                    collapseProgress = collapseProgress.value,
                    statusBarTopPadding = statusBarTopPadding,
                    miniPlayerBottomOffset = navBarBottomPadding + FloatingBottomBarTotalHeight + 12.dp,
                    activePlayer = activePlayer,
                    session = currentSession,
                    onVideoClick = openVideo,
                    onChannelClick = { channelId ->
                        isPlayerExpanded = false
                        navController.navigate(HollowTubeDestination.ChannelProfile.routeFor(channelId)) {
                            launchSingleTop = true
                        }
                    },
                    onCollapse = minimizePlayer,
                    onExpand = expandMiniPlayer,
                    onClose = closeMiniPlayer,
                    onDragProgressChanged = { progress ->
                        coroutineScope.launch { collapseProgress.snapTo(progress.coerceIn(0f, 1f)) }
                    },
                    onDragFinished = { velocityY ->
                        if (collapseProgress.value > 0.25f || velocityY > 1_200f) {
                            isPlayerExpanded = false
                        } else {
                            coroutineScope.launch {
                                collapseProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.88f,
                                        stiffness = 360f,
                                    ),
                                )
                            }
                        }
                    },
                    onPlayerReady = { readyVideo, player ->
                        if (selectedVideo?.id == readyVideo.id) {
                            if (activePlayer !== player) {
                                activePlayer?.release()
                                activePlayer = player
                            }
                            activePlaybackVideo = readyVideo
                        } else {
                            player.release()
                        }
                    },
                )
            }
        }
    }
}

@Preview(name = "HollowTube App (Dark)", showSystemUi = true)
@Composable
private fun HollowTubeAppDarkPreview() {
    HollowTubeTheme(darkTheme = true) {
        HollowTubeApp()
    }
}

@Preview(name = "HollowTube App (Light)", showSystemUi = true)
@Composable
private fun HollowTubeAppLightPreview() {
    HollowTubeTheme(darkTheme = false) {
        HollowTubeApp()
    }
}
