package com.nobrain.hollowtube.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.ui.theme.HollowTubeTheme

private val TopBarHeight = 46.dp
private val TopBarButtonSize = 46.dp

/**
 * Плаваюча верхня панель HollowTube у стилі Material 3 Expressive:
 * зліва — пілюля з назвою екрану, справа — 3 окремі круглі кнопки
 * (сповіщення, пошук, профіль).
 */
@Composable
fun FloatingTopBar(
    title: String,
    isNotificationsActive: Boolean,
    isSearchActive: Boolean,
    isProfileActive: Boolean,
    onNotificationsClick: () -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    userInitials: String? = null,
    userAvatarUrl: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Пілюля із заголовком
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(TopBarHeight),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 4.dp,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                AnimatedContent(
                    targetState = title,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "TopBarTitleTransition",
                ) { targetTitle ->
                    Text(
                        text = targetTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Кнопка сповіщень
        FloatingCircleIconButton(
            icon = if (isNotificationsActive) Icons.Rounded.Notifications else Icons.Outlined.Notifications,
            contentDescription = stringResource(R.string.action_notifications),
            isActive = isNotificationsActive,
            onClick = onNotificationsClick,
        )

        // Кнопка пошуку
        FloatingCircleIconButton(
            icon = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.action_search),
            isActive = isSearchActive,
            onClick = onSearchClick,
        )

        // Кнопка профілю з круглою областю для аватара або ініціалів
        Surface(
            modifier = Modifier
                .size(TopBarButtonSize)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onProfileClick),
            shape = CircleShape,
            color = if (isProfileActive) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shadowElevation = 4.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (userInitials != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!userAvatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = userAvatarUrl,
                            contentDescription = stringResource(R.string.action_profile),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape),
                        )
                    } else if (userInitials != null) {
                        Text(
                            text = userInitials,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = stringResource(R.string.action_profile),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    containerColor: Color = if (isActive) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    },
    contentColor: Color = if (isActive) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    },
) {
    Surface(
        modifier = Modifier
            .size(TopBarButtonSize)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        shadowElevation = 4.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Preview(name = "Floating Top Bar (Dark)")
@Composable
private fun FloatingTopBarDarkPreview() {
    HollowTubeTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(vertical = 12.dp),
        ) {
            FloatingTopBar(
                title = stringResource(R.string.nav_home),
                isNotificationsActive = false,
                isSearchActive = false,
                isProfileActive = false,
                onNotificationsClick = {},
                onSearchClick = {},
                onProfileClick = {},
            )
        }
    }
}
