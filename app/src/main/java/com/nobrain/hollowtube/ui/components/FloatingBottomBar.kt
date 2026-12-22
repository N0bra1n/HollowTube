package com.nobrain.hollowtube.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nobrain.hollowtube.R
import com.nobrain.hollowtube.ui.navigation.BottomNavTab
import com.nobrain.hollowtube.ui.navigation.HollowTubeDestination
import com.nobrain.hollowtube.ui.theme.HollowTubeTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private val BottomBarHeight = 52.dp
private val TabPillHeight = 42.dp

/**
 * Плаваюча нижня панель навігації HollowTube у стилі Material 3 Expressive:
 * основна пілюля з табами (Головна, Shorts, Бібліотека) та окрема кругла кнопка
 * для завантаження відео (+).
 */
@Composable
fun FloatingBottomBar(
    currentDestination: HollowTubeDestination,
    hazeState: HazeState? = null,
    onTabSelected: (BottomNavTab) -> Unit,
    onUploadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUploadSelected = currentDestination == HollowTubeDestination.Upload
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val glassFallbackColor = surfaceHigh.copy(alpha = 0.72f)
    val glassTintColor = surfaceHigh.copy(alpha = 0.52f)
    val glassBorder = BorderStroke(
        width = 0.75.dp,
        brush = Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f),
            ),
        ),
    )
    val glassHazeStyle = HazeStyle(
        backgroundColor = surfaceHigh,
        tint = HazeTint(glassTintColor),
        blurRadius = 28.dp,
        noiseFactor = 0.08f,
        fallbackTint = HazeTint(glassFallbackColor),
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Основна пілюля з вкладками навігації
        Surface(
            modifier = Modifier
                .height(BottomBarHeight)
                .clip(CircleShape)
                .then(
                    if (hazeState != null) {
                        Modifier.hazeEffect(state = hazeState, style = glassHazeStyle)
                    } else {
                        Modifier
                    },
                ),
            shape = CircleShape,
            color = if (hazeState != null) Color.Transparent else glassFallbackColor,
            border = glassBorder,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 5.dp)
                    .animateContentSize(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                BottomNavTab.entries.forEach { tab ->
                    val isSelected = currentDestination == tab.destination
                    FloatingNavTabItem(
                        tab = tab,
                        isSelected = isSelected,
                        onClick = { onTabSelected(tab) },
                    )
                }
            }
        }

        // Окрема кругла кнопка "Завантажити відео"
        val uploadBgColor by animateColorAsState(
            targetValue = if (isUploadSelected) {
                MaterialTheme.colorScheme.primary
            } else if (hazeState != null) {
                Color.Transparent
            } else {
                glassFallbackColor
            },
            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
            label = "UploadButtonBgColor",
        )
        val uploadIconColor by animateColorAsState(
            targetValue = if (isUploadSelected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
            label = "UploadButtonIconColor",
        )

        Surface(
            modifier = Modifier
                .size(BottomBarHeight)
                .clip(CircleShape)
                .then(
                    if (hazeState != null && !isUploadSelected) {
                        Modifier.hazeEffect(state = hazeState, style = glassHazeStyle)
                    } else {
                        Modifier
                    },
                )
                .clickable(role = Role.Button, onClick = onUploadClick),
            shape = CircleShape,
            color = uploadBgColor,
            border = if (isUploadSelected) null else glassBorder,
            shadowElevation = 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.action_upload),
                    tint = uploadIconColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun FloatingNavTabItem(
    tab: BottomNavTab,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "NavTabContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "NavTabContentColor",
    )

    val label = stringResource(tab.labelRes)

    Box(
        modifier = Modifier
            .height(TabPillHeight)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (isSelected) 16.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(name = "Floating Bottom Bar (Home)")
@Composable
private fun FloatingBottomBarHomePreview() {
    HollowTubeTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(vertical = 12.dp),
        ) {
            FloatingBottomBar(
                currentDestination = HollowTubeDestination.Home,
                onTabSelected = {},
                onUploadClick = {},
            )
        }
    }
}

@Preview(name = "Floating Bottom Bar (Shorts)")
@Composable
private fun FloatingBottomBarShortsPreview() {
    HollowTubeTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(vertical = 12.dp),
        ) {
            FloatingBottomBar(
                currentDestination = HollowTubeDestination.Shorts,
                onTabSelected = {},
                onUploadClick = {},
            )
        }
    }
}
