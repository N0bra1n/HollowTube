package com.nobrain.hollowtube.ui.screens.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.ui.components.PlaceholderScreen

@Composable
fun LibraryScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        icon = Icons.Rounded.VideoLibrary,
        title = stringResource(R.string.nav_library),
        subtitle = stringResource(R.string.library_placeholder_subtitle),
        contentPadding = contentPadding,
        modifier = modifier,
    )
}
