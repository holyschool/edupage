package com.wiffles.edupage.ui.core.navigation

import androidx.annotation.StringRes
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow

/** One destination in the [ExpressiveNavigationBar]. */
data class ExpressiveNavItem(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val badgeCount: Int = 0,
)

/**
 * The app's bottom navigation, backed by the real Material 3 Expressive
 * [ShortNavigationBar]. Material handles the equal-weight item layout, the
 * active indicator and the label/icon transitions; the app only supplies the
 * destinations and the unread-message badge.
 */
@Composable
fun ExpressiveNavigationBar(
    items: List<ExpressiveNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    ShortNavigationBar(modifier = modifier) {
        items.forEachIndexed { index, item ->
            ShortNavigationBarItem(
                selected = index == selectedIndex,
                onClick = { if (index != selectedIndex) onSelect(index) },
                icon = {
                    BadgedBox(
                        badge = {
                            if (item.badgeCount > 0) {
                                Badge {
                                    Text(
                                        text = if (item.badgeCount > 99) {
                                            "99+"
                                        } else {
                                            item.badgeCount.toString()
                                        },
                                    )
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                        )
                    }
                },
                label = {
                    Text(
                        text = stringResource(item.labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}
