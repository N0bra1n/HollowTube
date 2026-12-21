package com.nobrain.hollowtube.ui.screens.search

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.ui.components.PlaceholderScreen

@Composable
fun SearchScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        icon = Icons.Rounded.Search,
        title = stringResource(R.string.action_search),
        subtitle = stringResource(R.string.search_placeholder_hint),
        contentPadding = contentPadding,
        modifier = modifier,
    )
}
