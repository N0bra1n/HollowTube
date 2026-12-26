package com.nobrain.hollowtube.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.nobrain.hollowtube.data.auth.AuthState
import com.nobrain.hollowtube.data.auth.YouTubeAccountProfile
import com.nobrain.hollowtube.data.innertube.HomeFeedState
import com.nobrain.hollowtube.data.innertube.LibraryPlaylist
import com.nobrain.hollowtube.data.innertube.LibraryState
import com.nobrain.hollowtube.data.innertube.PlaylistState
import com.nobrain.hollowtube.data.innertube.VideoItem
import com.nobrain.hollowtube.data.settings.AppThemeMode
import com.nobrain.hollowtube.ui.screens.home.HomeScreen
import com.nobrain.hollowtube.ui.screens.library.LibraryScreen
import com.nobrain.hollowtube.ui.screens.login.LoginScreen
import com.nobrain.hollowtube.ui.screens.notifications.NotificationsScreen
import com.nobrain.hollowtube.ui.screens.profile.ChannelProfileScreen
import com.nobrain.hollowtube.ui.screens.profile.ProfileScreen
import com.nobrain.hollowtube.ui.screens.search.SearchScreen
import com.nobrain.hollowtube.ui.screens.settings.AppSettingsScreen
import com.nobrain.hollowtube.ui.screens.shorts.ShortsScreen
import com.nobrain.hollowtube.ui.screens.upload.UploadScreen

@Composable
fun HollowTubeNavHost(
    navController: NavHostController,
    contentPadding: PaddingValues,
    playerContentPadding: PaddingValues,
    authState: AuthState,
    themeMode: AppThemeMode,
    skipSponsorsAutomatically: Boolean,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onSkipSponsorsAutomaticallyChanged: (Boolean) -> Unit,
    availableProfiles: List<YouTubeAccountProfile>,
    isRefreshingProfiles: Boolean,
    homeFeedState: HomeFeedState,
    watchHistory: List<VideoItem>,
    libraryState: LibraryState,
    playlistState: PlaylistState?,
    isHomeFeedRefreshing: Boolean,
    isFeedPreviewEnabled: Boolean = true,
    homeScrollToTopTrigger: Int = 0,
    onRefreshHomeFeed: () -> Unit,
    onLoadMoreHomeFeed: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenProfileClick: () -> Unit,
    onLibraryDetailVisibilityChanged: (Boolean) -> Unit,
    onPlaylistClick: (LibraryPlaylist) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onVideoWatched: (VideoItem) -> Unit,
    onChannelClick: (String) -> Unit,
    onOpenLoginClick: () -> Unit,
    onLoginCaptured: (cookie: String, visitorData: String?, dataSyncId: String?) -> Unit,
    onSignOutClick: () -> Unit,
    onProfileSelected: (YouTubeAccountProfile) -> Unit,
    onRefreshProfiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = (authState as? AuthState.SignedIn)?.session
    val ownChannelId = session?.pageId?.takeIf { it.startsWith("UC") }
        ?: availableProfiles.firstOrNull { it.isSelected }?.pageId?.takeIf { it.startsWith("UC") }

    NavHost(
        navController = navController,
        startDestination = HollowTubeDestination.Home.route,
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = tween(220)) },
        exitTransition = { fadeOut(animationSpec = tween(180)) },
    ) {
        composable(HollowTubeDestination.Home.route) {
            HomeScreen(
                contentPadding = contentPadding,
                feedState = homeFeedState,
                isRefreshing = isHomeFeedRefreshing,
                isPreviewEnabled = isFeedPreviewEnabled,
                scrollToTopTrigger = homeScrollToTopTrigger,
                onRefresh = onRefreshHomeFeed,
                onLoadMore = onLoadMoreHomeFeed,
                onVideoClick = onVideoClick,
                onChannelClick = onChannelClick,
            )
        }
        composable(HollowTubeDestination.Shorts.route) {
            ShortsScreen(
                contentPadding = contentPadding,
                session = (authState as? AuthState.SignedIn)?.session,
                onVideoWatched = onVideoWatched,
            )
        }
        composable(HollowTubeDestination.Library.route) {
            LibraryScreen(
                contentPadding = contentPadding,
                detailContentPadding = playerContentPadding,
                session = session,
                ownChannelId = ownChannelId,
                watchHistory = watchHistory,
                libraryState = libraryState,
                playlistState = playlistState,
                onRefresh = onRefreshLibrary,
                onPlaylistClick = onPlaylistClick,
                onVideoClick = onVideoClick,
                onViewOwnChannel = onChannelClick,
                onDetailVisibilityChanged = onLibraryDetailVisibilityChanged,
            )
        }
        composable(HollowTubeDestination.Upload.route) {
            UploadScreen(contentPadding = contentPadding)
        }
        composable(HollowTubeDestination.Notifications.route) {
            NotificationsScreen(contentPadding = contentPadding)
        }
        composable(HollowTubeDestination.Search.route) {
            SearchScreen(
                contentPadding = contentPadding,
                session = (authState as? AuthState.SignedIn)?.session,
                onVideoClick = onVideoClick,
            )
        }
        composable(HollowTubeDestination.Profile.route) {
            ProfileScreen(
                contentPadding = contentPadding,
                authState = authState,
                availableProfiles = availableProfiles,
                isRefreshingProfiles = isRefreshingProfiles,
                onSignInClick = onOpenLoginClick,
                onSignOutClick = onSignOutClick,
                onProfileSelected = onProfileSelected,
                onRefreshProfiles = onRefreshProfiles,
                onOpenSettingsClick = {
                    navController.navigate(HollowTubeDestination.Settings.route)
                },
            )
        }
        composable(HollowTubeDestination.Settings.route) {
            AppSettingsScreen(
                contentPadding = contentPadding,
                themeMode = themeMode,
                skipSponsorsAutomatically = skipSponsorsAutomatically,
                onThemeModeChanged = onThemeModeChanged,
                onSkipSponsorsAutomaticallyChanged = onSkipSponsorsAutomaticallyChanged,
            )
        }
        composable(
            route = HollowTubeDestination.ChannelProfile.route,
            arguments = listOf(navArgument("channelId") { type = NavType.StringType }),
        ) { backStackEntry ->
            ChannelProfileScreen(
                channelId = requireNotNull(backStackEntry.arguments?.getString("channelId")),
                session = (authState as? AuthState.SignedIn)?.session,
                statusBarTopPadding = playerContentPadding.calculateTopPadding(),
                navBarBottomPadding = playerContentPadding.calculateBottomPadding(),
                onBackClick = { navController.popBackStack() },
                onVideoClick = onVideoClick,
            )
        }
        composable(HollowTubeDestination.Login.route) {
            LoginScreen(
                onLoginCaptured = onLoginCaptured,
                onBackClick = { navController.popBackStack() },
            )
        }
    }
}
