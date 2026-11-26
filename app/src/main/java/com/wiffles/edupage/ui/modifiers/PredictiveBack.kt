package com.wiffles.edupage.ui.modifiers

import android.os.Build
import android.view.animation.PathInterpolator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Live geometry of a system predictive-back gesture.
 *
 * Read [progressProvider] inside `graphicsLayer { }` so the gesture animates in the draw phase
 * without recomposing the screen behind it. The value is already run through the design spec's
 * preview interpolation, so visuals must not apply their own easing on top. [edgeProvider] is 0
 * for a left-edge swipe and 1 for a right-edge swipe, which lets the receding card follow the
 * finger toward that edge.
 */
class PredictiveBackVisualState internal constructor(
    internal val progress: Animatable<Float, AnimationVector1D>,
    private val edgeProvider: () -> Int?,
) {
    val progressProvider: () -> Float = { predictiveBackPreviewProgress(progress.value) }
    val swipeEdgeProvider: () -> Int? = edgeProvider
}

/**
 * Design spec's preview interpolation: `PathInterpolator(0, 0, 0, 1)` (standard decelerate).
 *
 * Raw gesture progress should not drive the pre-commit preview directly. The movement has to be
 * most apparent right at the start of the gesture, then decelerate toward the commit threshold
 * so the user can clearly see where the gesture is taking them.
 */
private val PreviewInterpolator = PathInterpolator(0f, 0f, 0f, 1f)

/** Maps linear back-gesture progress to the interpolated back-preview progress. */
fun predictiveBackPreviewProgress(linearProgress: Float): Float =
    PreviewInterpolator.getInterpolation(linearProgress.coerceIn(0f, 1f))

/**
 * Registers a predictive-back gesture and exposes its 0..1 progress for visuals.
 *
 * The card should follow the finger while dragging, spring back on cancel, and on commit slide
 * away with the screen's own exit animation. [holdOnCommitMs] keeps the drag geometry at its
 * release value while that exit runs (used when a panel closes over the tab pager), then snaps
 * back to rest. Pass 0 when the destination is swapped instantly (a pager page change).
 *
 * On Android 13 and older this degrades to a plain [BackHandler]: there is no gesture progress to
 * draw, so the animation is the screen's normal transit.
 */
@Composable
fun rememberPredictiveBackVisualState(
    enabled: Boolean,
    holdOnCommitMs: Long,
    onBack: () -> Unit,
): PredictiveBackVisualState {
    val progress = remember { Animatable(0f) }
    var swipeEdge by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val latestOnBack by rememberUpdatedState(onBack)
    val latestHold by rememberUpdatedState(holdOnCommitMs)
    val latestEdge by rememberUpdatedState(swipeEdge)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        PredictiveBackHandler(enabled = enabled) { events ->
            try {
                events.collect { event ->
                    swipeEdge = event.swipeEdge
                    progress.snapTo(event.progress)
                }
                scope.launch {
                    if (latestHold > 0L) {
                        // Carry the card the rest of the way out before the panel starts its own
                        // exit, then hold the shrunken geometry until that exit is done.
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 120),
                        )
                        latestOnBack()
                        delay(latestHold)
                        progress.snapTo(0f)
                    } else {
                        latestOnBack()
                        progress.snapTo(0f)
                    }
                    swipeEdge = null
                }
            } catch (_: CancellationException) {
                // Released before the threshold: spring the card back under the finger.
                scope.launch {
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                    )
                    swipeEdge = null
                }
            }
        }
    } else {
        BackHandler(enabled = enabled) { latestOnBack() }
    }

    return remember(progress) {
        PredictiveBackVisualState(progress) { latestEdge }
    }
}

/**
 * Predictive-back preview copied from PixelPlayerOSS's Settings navigation, with the fade and
 * blur left out.
 *
 * The exiting page slides toward the edge the gesture started from while scaling down to 92%,
 * pivoting on its centre. It never changes opacity, so the card stays solid all the way out. The
 * page behind it uses [coveredBackdrop] for PixelPlayerOSS' rounded, dimmed depth cue.
 *
 * [progress] must be the interpolated preview progress; see [predictiveBackPreviewProgress].
 */
fun Modifier.predictiveBackPlayer(
    progress: () -> Float,
    swipeEdge: () -> Int? = { null },
    maxScaleReduction: Float = 0.08f,
    slideFraction: Float = 0.5f,
): Modifier = composed {
    graphicsLayer {
        val p = progress().coerceIn(0f, 1f)
        val scale = 1f - maxScaleReduction * p
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin.Center

        // PixelPlayerOSS' pop slides the outgoing page to the right. Follow the gesture edge so a
        // right-edge swipe mirrors it, and fall back to the right when the edge is unknown.
        val direction = when (swipeEdge()) {
            1    -> -1f
            else -> 1f
        }
        translationX = direction * size.width * slideFraction * p
    }
}

/**
 * PixelPlayerOSS' depth cue for the page underneath a pushed screen: it becomes a 32 dp rounded
 * card and is dimmed while another page covers it. [reveal] is 0 when the page is current and 1
 * when it is fully covered.
 */
fun Modifier.coveredBackdrop(
    reveal: () -> Float,
    cornerRadius: Dp = 32.dp,
    dim: Float = 0.4f,
): Modifier = composed {
    graphicsLayer {
        val r = reveal().coerceIn(0f, 1f)
        shape = RoundedCornerShape(cornerRadius * r)
        clip = true
    }.drawWithContent {
        drawContent()
        val r = reveal().coerceIn(0f, 1f)
        if (r > 0.001f) {
            drawRect(Color.Black.copy(alpha = dim * r))
        }
    }
}
