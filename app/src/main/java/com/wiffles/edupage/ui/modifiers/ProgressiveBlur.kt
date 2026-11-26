package com.wiffles.edupage.ui.modifiers

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Progressive blur needs the API 33 shader path, and it is expensive enough that we skip it while
 * the device is in battery saver.
 */
@Composable
fun rememberProgressiveBlurAvailable(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isPowerSaveMode(context)
    }
}

private fun isPowerSaveMode(context: Context): Boolean {
    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    return power?.isPowerSaveMode == true
}

/**
 * Fades the content into a blur towards its bottom edge, the "content scrolling under a frosted
 * bar" look Essentials uses. The layer nearest the bottom is blurred the most and a translucent
 * surface gradient is painted on top so the floating bar blends into the content.
 *
 * Everything is a no-op on devices where the blur cannot run, so callers can enable it freely.
 */
fun Modifier.progressiveBottomBlur(
    enabled: Boolean = true,
    height: Dp = 150.dp,
    radius: Dp = 26.dp,
    overlay: Boolean = true,
): Modifier = composed {
    if (!enabled) return@composed this

    val overlayColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)

    val blurModifier = Modifier.blur {
        edgeTreatment = BlurredEdgeTreatment.Rectangle
        val layerHeight = size.height.value
        if (layerHeight > 0f) {
            // Stops are fractions of the layer height, so the blur only reaches `height` up from
            // the bottom instead of depending on the screen size. Clamp so even a short layer
            // keeps a visible transparent-to-blur ramp.
            val fraction = (height.value / layerHeight).coerceIn(0f, 0.85f)
            blurRadiusSpec = BlurRadiusSpec.verticalGradient(
                listOf(
                    BlurStop(0f, 0.dp),
                    BlurStop(1f - fraction, 0.dp),
                    BlurStop(1f, radius),
                ),
            )
        } else {
            blurRadiusSpec = BlurRadiusSpec.verticalGradient(startRadius = 0.dp, endRadius = radius)
        }
    }

    val overlayModifier = if (overlay) {
        Modifier.drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, overlayColor),
                    startY = (size.height - height.toPx()).coerceAtLeast(0f),
                ),
                size = Size(size.width, height.toPx().coerceAtMost(size.height)),
                topLeft = androidx.compose.ui.geometry.Offset(
                    x = 0f,
                    y = (size.height - height.toPx()).coerceAtLeast(0f),
                ),
            )
        }
    } else {
        Modifier
    }

    this.then(blurModifier).then(overlayModifier)
}

/**
 * Separate switch for the frost behind modal bottom sheets. The actual blur is applied to the
 * sheet's dialog window (see `AppBottomSheet`); the gate lets the Blur options page change it
 * without threading a preference through every sheet call site.
 */
object SheetBlurGate {
    @Volatile
    var enabled: Boolean = true

    /** Blur radius in dp applied behind the sheet window. */
    @Volatile
    var radiusDp: Float = 28f
}

/**
 * Frosts the surface *behind* a predictive-back gesture as the panel in front of it recedes.
 *
 * The caller supplies the gesture-driven amount, usually the preview progress multiplied by how
 * much of the panel is still covering the background. It honours the Predictive back blur toggle
 * in Blur options and is a no-op below Android 12.
 */
fun Modifier.backdropBlurDuringBack(
    progress: () -> Float,
    maxRadius: Dp = 22.dp,
): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@composed this
    graphicsLayer {
        if (!MotionBlurGate.forTransitions()) {
            renderEffect = null
            return@graphicsLayer
        }
        val p = progress().coerceIn(0f, 1f)
        val radius = (maxRadius * p).toPx()
        renderEffect = if (radius > 0.5f) {
            BlurEffect(radius, radius, TileMode.Decal)
        } else {
            null
        }
    }
}
