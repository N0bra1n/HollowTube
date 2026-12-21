package com.nobrain.hollowtube.ui.screens.shorts

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.ui.components.PlaceholderScreen

@Composable
fun ShortsScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        icon = Icons.Rounded.SlowMotionVideo,
        title = stringResource(R.string.nav_shorts),
        subtitle = stringResource(R.string.shorts_placeholder_subtitle),
        contentPadding = contentPadding,
        modifier = modifier,
    )
}
