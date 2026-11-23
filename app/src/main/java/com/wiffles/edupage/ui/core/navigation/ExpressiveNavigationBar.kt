package com.wiffles.edupage.ui.core.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wiffles.edupage.ui.theme.AppMotion
import com.wiffles.edupage.ui.theme.PillShape

/** One destination in the floating [ExpressiveNavigationBar]. */
data class ExpressiveNavItem(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val badgeCount: Int = 0,
)

/**
 * The app's bottom navigation, styled after the expressive bars in Leafit and
 * Zenith: a floating pill instead of a full-width slab, a spring-animated
 * selection capsule, and a label that unfolds only for the active tab.
 *
 * It stays a single row of equal-weight destinations so it measures in one pass
 * and never costs an extra layout during a tab switch.
 */
@Composable
fun ExpressiveNavigationBar(
    items: List<ExpressiveNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PillShape,
            color = colors.surfaceContainerHigh,
            tonalElevation = 3.dp,
            shadowElevation = 10.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val label = stringResource(item.labelRes)
                    val interaction = remember(item) { MutableInteractionSource() }
                    val weight by animateFloatAsState(
                        targetValue = if (selected) 2.2f else 1f,
                        animationSpec = AppMotion.select(),
                        label = "navWeight$index",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1f else 0.92f,
                        animationSpec = AppMotion.select(),
                        label = "navIconScale$index",
                    )
                    val tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant

                    Row(
                        modifier = Modifier
                            .weight(weight)
                            .height(52.dp)
                            .clip(PillShape)
                            .background(
                                if (selected) colors.primaryContainer else Color.Transparent,
                            )
                            .selectable(
                                selected = selected,
                                interactionSource = interaction,
                                indication = ripple(color = colors.primary),
                                role = Role.Tab,
                                onClick = { if (!selected) onSelect(index) },
                            )
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BadgedBox(
                            badge = {
                                if (item.badgeCount > 0) {
                                    Badge(
                                        containerColor = colors.error,
                                        contentColor = colors.onError,
                                    ) {
                                        Text(
                                            text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = if (selected) null else label,
                                tint = tint,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                        }
                        AnimatedVisibility(
                            visible = selected,
                            enter = expandHorizontally(AppMotion.select(), expandFrom = Alignment.Start) + fadeIn(),
                            exit = shrinkHorizontally(AppMotion.settle(), shrinkTowards = Alignment.Start) + fadeOut(),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}