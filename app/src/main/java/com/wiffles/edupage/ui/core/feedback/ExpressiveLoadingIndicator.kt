package com.wiffles.edupage.ui.core.feedback

import android.graphics.Path as AndroidPath
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

/**
 * A Material 3 Expressive style loading indicator: instead of spinning one static
 * glyph it continuously morphs a circle into a rounded nonagon while rotating,
 * which is what `LoadingIndicator` does on the expressive builds.
 *
 * The two animations live in their own composable on purpose. The old pattern in
 * this app created a `rememberInfiniteTransition` in each screen's body and read
 * its value in the top bar, so the whole screen recomposed every frame forever,
 * even when nothing was loading. Here the transition only exists while an
 * indicator is actually visible.
 */
@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    indicatorSize: Dp = 24.dp,
) {
    val transition = rememberInfiniteTransition(label = "expressiveLoading")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
        ),
        label = "loadingRotation",
    )
    val morph by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "loadingMorph",
    )

    val shapes = remember {
        // Both polygons use nine vertices so the morph matches feature-for-feature
        // and the outline never twists or collapses during the transition.
        val circle = RoundedPolygon.circle(9)
        val bloom = RoundedPolygon(
            numVertices = 9,
            rounding = CornerRounding(radius = 0.12f),
        )
        Morph(circle, bloom)
    }
    val nativePath = remember { AndroidPath() }

    Canvas(modifier = modifier.size(indicatorSize)) {
        val scale = size.minDimension / 2f * 0.94f
        val path = shapes.toPath(morph, nativePath).asComposePath()
        withTransform({
            translate(size.width / 2f, size.height / 2f)
            rotate(rotation, pivot = Offset.Zero)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawPath(path = path, color = color)
        }
    }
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
    idleTint: Color = Color.Unspecified,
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