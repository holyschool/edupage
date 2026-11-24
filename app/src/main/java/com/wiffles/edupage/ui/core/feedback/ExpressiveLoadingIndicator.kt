package com.wiffles.edupage.ui.core.feedback

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive loading indicator, provided by the real [LoadingIndicator]
 * component. It morphs its own shape sequence and rotation internally, so there is
 * no app-side animation state to keep alive when the indicator is not visible.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    indicatorSize: Dp = 24.dp,
) {
    LoadingIndicator(
        modifier = modifier.size(indicatorSize),
        color = color,
    )
}

/**
 * Top-bar refresh affordance. Idle it is a plain icon (zero animation cost); while
 * refreshing it becomes the morphing [ExpressiveLoadingIndicator].
 */
@Composable
fun ExpressiveRefreshIcon(
    isRefreshing: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Refresh,
    // `Color.Unspecified` disables tinting entirely, which let the icon's baked-in black show
    // through. Default to the ambient content colour so it follows the top bar in both themes.
    idleTint: Color = LocalContentColor.current,
) {
    if (isRefreshing) {
        val label = contentDescription
        ExpressiveLoadingIndicator(
            modifier = modifier.semantics {
                if (label != null) this.contentDescription = label
            },
            color = MaterialTheme.colorScheme.primary,
        )
    } else {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = modifier,
            tint = idleTint,
        )
    }
}
