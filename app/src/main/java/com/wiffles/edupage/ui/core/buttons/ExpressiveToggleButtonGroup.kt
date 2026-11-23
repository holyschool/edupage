package com.wiffles.edupage.ui.core.buttons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.wiffles.edupage.ui.theme.AppMotion
import com.wiffles.edupage.ui.theme.PillShape

/** One segment of an [ExpressiveToggleButtonGroup]. */
data class ExpressiveToggleOption<T>(
    val value: T,
    val icon: ImageVector,
    val contentDescription: String,
)

/**
 * Material 3 Expressive style segmented toggle: a floating pill of connected
 * icon buttons where the active segment is an animated primary capsule that
 * springs in with a small overshoot. This mirrors the public `ToggleButtonGroup`
 * from the expressive library while staying on the current stable Compose build.
 */
@Composable
fun <T> ExpressiveToggleButtonGroup(
    options: List<ExpressiveToggleOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier,
        shape = PillShape,
        color = colors.surfaceContainerHighest,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .padding(3.dp)
                .height(40.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val isSelected = option.value == selected
                val interaction = remember(option) { MutableInteractionSource() }

                val container by animateColorAsState(
                    targetValue = if (isSelected) colors.primary else Color.Transparent,
                    animationSpec = AppMotion.select(),
                    label = "toggleContainer",
                )
                val content by animateColorAsState(
                    targetValue = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                    animationSpec = AppMotion.select(),
                    label = "toggleContent",
                )
                // A tiny overshoot on the selected capsule is what makes the
                // expressive variant feel alive compared with a plain segmented button.
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0.92f,
                    animationSpec = AppMotion.bounce(),
                    label = "toggleScale",
                )

                Box(
                    modifier = Modifier
                        .clip(PillShape)
                        .background(container)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .selectable(
                            selected = isSelected,
                            interactionSource = interaction,
                            indication = ripple(bounded = true, color = colors.onPrimary),
                            role = Role.Tab,
                            onClick = { if (!isSelected) onSelect(option.value) },
                        )
                        .padding(horizontal = 14.dp)
                        .height(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = option.contentDescription,
                        tint = content,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}