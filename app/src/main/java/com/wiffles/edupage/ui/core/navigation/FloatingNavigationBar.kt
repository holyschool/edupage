package com.wiffles.edupage.ui.core.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wiffles.edupage.ui.theme.PillShape

/** One destination in the [FloatingNavigationBar]. */
data class FloatingNavItem(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val badgeCount: Int = 0,
)

/**
 * The Essentials-inspired floating bottom bar: an M3 [HorizontalFloatingToolbar] in the vibrant
 * primary colour that floats above the content. The active destination becomes an inverted pill
 * that unfolds its label, while every other destination stays a plain icon.
 *
 * It is deliberately compact and centres its items, so it reads as one floating control instead of
 * a full-width slab at the bottom of the screen.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavigationBar(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.Center,
    ) {
        // Scale the whole bar with the window so narrow phones get tighter icons/padding and
        // tablets get a slightly larger control, while never stretching past a comfortable width.
        val scale = (maxWidth.value / 420f).coerceIn(0.92f, 1.12f)

        HorizontalFloatingToolbar(
            expanded = true,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            shape = PillShape,
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.primary,
                toolbarContentColor = MaterialTheme.colorScheme.onSurface,
            ),
            contentPadding = PaddingValues(
                horizontal = (4 * scale).dp,
                vertical = (2 * scale).dp,
            ),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy((3 * scale).dp),
                modifier = Modifier.selectableGroup(),
            ) {
                items.forEachIndexed { index, item ->
                    FloatingNavDestination(
                        item = item,
                        selected = index == selectedIndex,
                        scale = scale,
                        onClick = { if (index != selectedIndex) onSelect(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingNavDestination(
    item: FloatingNavItem,
    selected: Boolean,
    scale: Float,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    // Crossfade the pill instead of swapping it, and let the selected pill grow with the same
    // slightly bouncy spring Essentials uses for its toolbar items.
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.background else colors.primary,
        animationSpec = tween(durationMillis = 280),
        label = "navContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.onPrimary,
        animationSpec = tween(durationMillis = 280),
        label = "navContent",
    )
    val horizontalPadding by animateDpAsState(
        targetValue = (if (selected) 14.dp else 10.dp) * scale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "navPadding",
    )

    Surface(
        modifier = Modifier
            .height((44 * scale).dp)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = ripple(color = contentColor),
                role = Role.Tab,
                onClick = onClick,
            ),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            BadgedBox(
                badge = {
                    if (item.badgeCount > 0) {
                        Badge {
                            Text(
                                text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                            )
                        }
                    }
                },
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    modifier = Modifier.size((22 * scale).dp),
                )
            }
            AnimatedVisibility(
                visible = selected,
                enter = expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow,
                    ),
                ) + fadeIn(tween(durationMillis = 160)),
                exit = shrinkHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                ) + fadeOut(tween(durationMillis = 120)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width((6 * scale).dp))
                    Text(
                        text = stringResource(item.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}