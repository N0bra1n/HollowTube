package com.nobrain.hollowtube.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector
import com.nobrain.hollowtube.R

/**
 * Усі маршрути навігації додатку HollowTube.
 */
sealed class HollowTubeDestination(
    val route: String,
    @param:StringRes val titleRes: Int,
) {
    data object Home : HollowTubeDestination(
        route = "home",
        titleRes = R.string.nav_home,
    )

    data object Shorts : HollowTubeDestination(
        route = "shorts",
        titleRes = R.string.nav_shorts,
    )

    data object Library : HollowTubeDestination(
        route = "library",
        titleRes = R.string.nav_library,
    )

    data object Upload : HollowTubeDestination(
        route = "upload",
        titleRes = R.string.action_upload,
    )

    data object Notifications : HollowTubeDestination(
        route = "notifications",
        titleRes = R.string.action_notifications,
    )

    data object Search : HollowTubeDestination(
        route = "search",
        titleRes = R.string.action_search,
    )

    data object Profile : HollowTubeDestination(
        route = "profile",
        titleRes = R.string.action_profile,
    )

    data object Settings : HollowTubeDestination(
        route = "settings",
        titleRes = R.string.settings_title,
    )

    data object ChannelProfile : HollowTubeDestination(
        route = "channel/{channelId}",
        titleRes = R.string.action_profile,
    ) {
        fun routeFor(channelId: String): String = "channel/$channelId"
    }

    data object Login : HollowTubeDestination(
        route = "login",
        titleRes = R.string.auth_login_screen_title,
    )

    data object Player : HollowTubeDestination(
        route = "player",
        titleRes = R.string.video_player_title,
    )

    companion object {
        val topLevelDestinations: List<HollowTubeDestination> = listOf(Home, Shorts, Library)

        fun fromRoute(route: String?): HollowTubeDestination = when (route) {
            Home.route -> Home
            Shorts.route -> Shorts
            Library.route -> Library
            Upload.route -> Upload
            Notifications.route -> Notifications
            Search.route -> Search
            Profile.route -> Profile
            Settings.route -> Settings
            ChannelProfile.route -> ChannelProfile
            Login.route -> Login
            Player.route -> Player
            else -> if (route?.startsWith("channel/") == true) ChannelProfile else Home
        }
    }
}

/**
 * Пункти нижньої плаваючої панелі навігації (всередині основної пілюлі).
 */
enum class BottomNavTab(
    val destination: HollowTubeDestination,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(
        destination = HollowTubeDestination.Home,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    SHORTS(
        destination = HollowTubeDestination.Shorts,
        labelRes = R.string.nav_shorts,
        selectedIcon = Icons.Rounded.SlowMotionVideo,
        unselectedIcon = Icons.Outlined.SlowMotionVideo,
    ),
    LIBRARY(
        destination = HollowTubeDestination.Library,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
    ),
}
