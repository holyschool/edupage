package com.wiffles.edupage.ui.core.buttons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** One segment of an [ExpressiveToggleButtonGroup]. */
data class ExpressiveToggleOption<T>(
    val value: T,
    val icon: ImageVector,
    val contentDescription: String,
    /** Optional visible label; when null the segment stays icon-only. */
    val label: String? = null,
)

/**
 * A connected group of the real Material 3 Expressive [ToggleButton]s, using the
 * official connected button-group shapes so neighbouring buttons merge into one
 * control while the checked segment springs into its pill indicator.
 */
@Composable
fun <T> ExpressiveToggleButtonGroup(
    options: List<ExpressiveToggleOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return

    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, option ->
            val shapes: ToggleButtonShapes = when {
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = option.value == selected,
                onCheckedChange = { checked -> if (checked) onSelect(option.value) },
                shapes = shapes,
                // The M3 default checked colours are `primary` on `onPrimary`, which in a dark
                // dynamic theme leaves a very light pill with a dark icon. Container tone reads
                // better and keeps the selected segment tied to the app accent.
                colors = ToggleButtonDefaults.colors(
                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                content = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = option.contentDescription,
                        )
                        if (option.label != null) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                    }
                },
            )
        }
    }
}
