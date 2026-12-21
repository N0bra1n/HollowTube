package com.nobrain.hollowtube

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nobrain.hollowtube.data.auth.AuthRepository
import com.nobrain.hollowtube.data.auth.AuthState
import com.nobrain.hollowtube.data.auth.YouTubeAccountProfile
import com.nobrain.hollowtube.data.innertube.HomeFeedState
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
import com.nobrain.hollowtube.data.innertube.LibraryPlaylist
import com.nobrain.hollowtube.data.innertube.LibraryState
import com.nobrain.hollowtube.data.innertube.PlaylistState
import com.nobrain.hollowtube.data.innertube.YouTubeLibrary
import com.nobrain.hollowtube.data.innertube.VideoItem
import com.nobrain.hollowtube.ui.screens.player.InAppMiniPlayer
import androidx.media3.exoplayer.ExoPlayer
import com.nobrain.hollowtube.ui.components.FloatingBottomBar
import com.nobrain.hollowtube.ui.components.FloatingTopBar
import com.nobrain.hollowtube.ui.navigation.HollowTubeDestination
import com.nobrain.hollowtube.ui.navigation.HollowTubeNavHost
import com.nobrain.hollowtube.ui.theme.HollowTubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FloatingTopBarTotalHeight = 58.dp
private val FloatingBottomBarTotalHeight = 68.dp

/**
 * Кореневий Composable додатку HollowTube.
 * Використовує edge-to-edge Box із плаваючими верхньою та нижньою панелями
 * поверх контенту навігаційного графу.
 */
@Composable
fun HollowTubeApp(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val authRepository = remember(context) { AuthRepository(context) }
    val authState by authRepository.authState.collectAsState()
    val availableProfiles by authRepository.availableProfiles.collectAsState()
    val currentSession = (authState as? AuthState.SignedIn)?.session

    var homeFeedState by remember { mutableStateOf<HomeFeedState>(HomeFeedState.Loading) }
    var libraryState by remember { mutableStateOf<LibraryState>(LibraryState.Loading) }
    var playlistState by remember { mutableStateOf<PlaylistState?>(null) }
    var isHomeFeedRefreshing by remember { mutableStateOf(false) }
    var isRefreshingProfiles by remember { mutableStateOf(false) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var activePlaybackVideo by remember { mutableStateOf<VideoItem?>(null) }
    var activePlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var isMiniPlayerVisible by remember { mutableStateOf(false) }
    var isLibraryDetailOpen by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { activePlayer?.release() }
    }

    val loadHomeFeed: (Boolean) -> Unit = { pullToRefresh ->
        coroutineScope.launch {
            if (pullToRefresh) {
                isHomeFeedRefreshing = true
            } else {
                homeFeedState = HomeFeedState.Loading
            }

            val result = withContext(Dispatchers.IO) {
                InnerTubeClient.fetchHomeFeed(currentSession)
            }
            homeFeedState = result.fold(
                onSuccess = { videos ->
                    HomeFeedState.Success(
                        videos = videos,
                        isPersonalized = currentSession != null,
                    )
                },
                onFailure = { error ->
                    HomeFeedState.Error(error.message ?: "Unknown error")
                },
            )
            isHomeFeedRefreshing = false
        }
    }

    val loadLibrary: () -> Unit = {
        coroutineScope.launch {
            val session = currentSession
            if (session == null) {
                libraryState = LibraryState.Success(YouTubeLibrary())
            } else {
                libraryState = LibraryState.Loading
                val result = withContext(Dispatchers.IO) {
                    InnerTubeClient.fetchLibrary(session)
                }
                libraryState = result.fold(
                    onSuccess = { LibraryState.Success(it) },
                    onFailure = { LibraryState.Error(it.message ?: "Unknown error") },
                )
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

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = HollowTubeDestination.fromRoute(backStackEntry?.destination?.route)
    val showChrome = currentDestination != HollowTubeDestination.Login &&
        currentDestination != HollowTubeDestination.Player &&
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
        if (activePlaybackVideo?.id != video.id) {
            activePlayer?.release()
            activePlayer = null
            activePlaybackVideo = null
        }
        selectedVideo = video
        isMiniPlayerVisible = false
        if (currentDestination != HollowTubeDestination.Player) {
            navController.navigate(HollowTubeDestination.Player.route)
        }
    }
    val minimizePlayer: () -> Unit = {
        if (activePlayer != null) {
            isMiniPlayerVisible = true
        } else {
            selectedVideo = null
            activePlaybackVideo = null
        }
        navController.popBackStack()
    }
    val expandMiniPlayer: () -> Unit = {
        activePlaybackVideo?.let { video ->
            selectedVideo = video
            isMiniPlayerVisible = false
            navController.navigate(HollowTubeDestination.Player.route) {
                launchSingleTop = true
            }
        }
    }
    val closeMiniPlayer: () -> Unit = {
        isMiniPlayerVisible = false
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
            HollowTubeNavHost(
                navController = navController,
                contentPadding = screenContentPadding,
                playerContentPadding = PaddingValues(
                    top = statusBarTopPadding,
                    bottom = navBarBottomPadding,
                ),
                authState = authState,
                availableProfiles = availableProfiles,
                isRefreshingProfiles = isRefreshingProfiles,
                homeFeedState = homeFeedState,
                libraryState = libraryState,
                playlistState = playlistState,
                selectedVideo = selectedVideo,
                activePlayer = activePlayer,
                isHomeFeedRefreshing = isHomeFeedRefreshing,
                onRefreshHomeFeed = { loadHomeFeed(true) },
                onRefreshLibrary = loadLibrary,
                onOpenProfileClick = { navigateSingleTop(HollowTubeDestination.Profile) },
                onLibraryDetailVisibilityChanged = { isLibraryDetailOpen = it },
                onPlaylistClick = { playlist: LibraryPlaylist ->
                    val session = currentSession
                    if (session == null) {
                        playlistState = PlaylistState.Error(context.getString(R.string.library_auth_required))
                    } else {
                        playlistState = PlaylistState.Loading
                        coroutineScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                InnerTubeClient.fetchPlaylist(session, playlist)
                            }
                            playlistState = result.fold(
                                onSuccess = { it },
                                onFailure = { PlaylistState.Error(it.message ?: "Unknown error") },
                            )
                        }
                    }
                },
                onPlayerReady = { video, player ->
                    if (selectedVideo?.id == video.id) {
                        if (activePlayer !== player) {
                            activePlayer?.release()
                            activePlayer = player
                        }
                        activePlaybackVideo = video
                    }
                },
                onVideoClick = openVideo,
                onPlayerBackClick = minimizePlayer,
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

            if (showChrome) {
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
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                FloatingBottomBar(
                    currentDestination = currentDestination,
                    onTabSelected = { tab -> navigateSingleTop(tab.destination) },
                    onUploadClick = { navigateSingleTop(HollowTubeDestination.Upload) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            if (
                isMiniPlayerVisible &&
                currentDestination != HollowTubeDestination.Player &&
                currentDestination != HollowTubeDestination.Login
            ) {
                val video = activePlaybackVideo
                val player = activePlayer
                if (video != null && player != null) {
                    InAppMiniPlayer(
                        video = video,
                        player = player,
                        onExpand = expandMiniPlayer,
                        onClose = closeMiniPlayer,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = 16.dp,
                                bottom = navBarBottomPadding + FloatingBottomBarTotalHeight + 12.dp,
                            ),
                    )
                }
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
