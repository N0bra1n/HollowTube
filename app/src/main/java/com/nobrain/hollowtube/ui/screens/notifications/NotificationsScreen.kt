package com.nobrain.hollowtube.ui.screens.notifications

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.ui.components.PlaceholderScreen

@Composable
fun NotificationsScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        icon = Icons.Rounded.Notifications,
        title = stringResource(R.string.action_notifications),
        subtitle = stringResource(R.string.notifications_placeholder_subtitle),
        contentPadding = contentPadding,
        modifier = modifier,
    )
}
