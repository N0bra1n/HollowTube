package com.nobrain.hollowtube.ui.screens.upload

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.ui.components.PlaceholderScreen

@Composable
fun UploadScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        icon = Icons.Rounded.AddCircleOutline,
        title = stringResource(R.string.action_upload),
        subtitle = stringResource(R.string.upload_placeholder_subtitle),
        contentPadding = contentPadding,
        modifier = modifier,
    )
}
