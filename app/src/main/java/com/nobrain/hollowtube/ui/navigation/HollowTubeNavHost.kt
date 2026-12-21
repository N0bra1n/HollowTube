package com.nobrain.hollowtube.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.nobrain.hollowtube.data.auth.AuthState
import com.nobrain.hollowtube.data.innertube.HomeFeedState
import com.nobrain.hollowtube.data.innertube.VideoItem
import com.nobrain.hollowtube.ui.screens.home.HomeScreen
import com.nobrain.hollowtube.ui.screens.library.LibraryScreen
import com.nobrain.hollowtube.ui.screens.login.LoginScreen
import com.nobrain.hollowtube.ui.screens.notifications.NotificationsScreen
import com.nobrain.hollowtube.ui.screens.profile.ProfileScreen
import com.nobrain.hollowtube.ui.screens.search.SearchScreen
import com.nobrain.hollowtube.ui.screens.shorts.ShortsScreen
import com.nobrain.hollowtube.ui.screens.upload.UploadScreen

@Composable
fun HollowTubeNavHost(
    navController: NavHostController,
    contentPadding: PaddingValues,
    authState: AuthState,
    homeFeedState: HomeFeedState,
    isHomeFeedRefreshing: Boolean,
    onRefreshHomeFeed: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onOpenLoginClick: () -> Unit,
    onLoginCaptured: (cookie: String, visitorData: String?, dataSyncId: String?) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                onRefresh = onRefreshHomeFeed,
                onVideoClick = onVideoClick,
            )
        }
        composable(HollowTubeDestination.Shorts.route) {
            ShortsScreen(contentPadding = contentPadding)
        }
        composable(HollowTubeDestination.Library.route) {
            LibraryScreen(contentPadding = contentPadding)
        }
        composable(HollowTubeDestination.Upload.route) {
            UploadScreen(contentPadding = contentPadding)
        }
        composable(HollowTubeDestination.Notifications.route) {
            NotificationsScreen(contentPadding = contentPadding)
        }
        composable(HollowTubeDestination.Search.route) {
            SearchScreen(contentPadding = contentPadding)
        }
        composable(HollowTubeDestination.Profile.route) {
            ProfileScreen(
                contentPadding = contentPadding,
                authState = authState,
                onSignInClick = onOpenLoginClick,
                onSignOutClick = onSignOutClick,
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
