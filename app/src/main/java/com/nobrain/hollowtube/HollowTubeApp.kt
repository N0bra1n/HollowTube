package com.nobrain.hollowtube

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import androidx.core.net.toUri
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nobrain.hollowtube.data.auth.AuthRepository
import com.nobrain.hollowtube.data.auth.AuthState
import com.nobrain.hollowtube.data.innertube.HomeFeedState
import com.nobrain.hollowtube.data.innertube.InnerTubeClient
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
    val currentSession = (authState as? AuthState.SignedIn)?.session

    var homeFeedState by remember { mutableStateOf<HomeFeedState>(HomeFeedState.Loading) }
    var isHomeFeedRefreshing by remember { mutableStateOf(false) }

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

    // Оновлюємо дані профілю, якщо в збереженій сесії ще немає імені або аватара
    LaunchedEffect(currentSession?.sapisid) {
        authRepository.refreshAccountInfoIfNeeded()
        loadHomeFeed(false)
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = HollowTubeDestination.fromRoute(backStackEntry?.destination?.route)
    val showChrome = currentDestination != HollowTubeDestination.Login

    val navigateSingleTop: (HollowTubeDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val screenContentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = statusBarTopPadding + FloatingTopBarTotalHeight + 8.dp,
        bottom = navBarBottomPadding + FloatingBottomBarTotalHeight + 8.dp,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        HollowTubeNavHost(
            navController = navController,
            contentPadding = screenContentPadding,
            authState = authState,
            homeFeedState = homeFeedState,
            isHomeFeedRefreshing = isHomeFeedRefreshing,
            onRefreshHomeFeed = { loadHomeFeed(true) },
            onVideoClick = { video ->
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    "https://www.youtube.com/watch?v=${video.id}".toUri(),
                )
                runCatching { context.startActivity(intent) }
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
