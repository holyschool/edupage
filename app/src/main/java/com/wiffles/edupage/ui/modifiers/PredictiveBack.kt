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
 * Predictive-back preview: the back-preview showcase's floating card, with the tilt turned almost
 * all the way down.
 *
 * The exiting surface is the pre-commit state. It is pushed toward the edge the gesture started
 * from, never closer than 8 dp to that screen edge (`((width / 20) - 8dp)` at full progress),
 * shrinks a little and gains a small rounded card shape plus a soft shadow. The 3D rotation is
 * kept at [maxRotationY] (a couple of degrees) so the depth cue comes from the pivot, corners and
 * shadow rather than a strong tilt. [progress] must be the interpolated preview progress; see
 * [predictiveBackPreviewProgress].
 *
 * [blurEnabled] is disabled for overlay panels, which are not meant to keep a frosted bottom edge
 * while they sit open; the pager underneath already provides that look. The content *behind* the
 * gesture is handled separately by [backdropBlurDuringBack].
 */
fun Modifier.predictiveBackEssentials(
    progress: () -> Float,
    swipeEdge: () -> Int? = { null },
    blurEnabled: Boolean = true,
    blurHeight: Dp = 130.dp,
    blurRadius: Dp = 40.dp,
    maxScaleReduction: Float = 0.10f,
    maxAlphaReduction: Float = 0.3f,
    maxRotationY: Float = 2.5f,
    cameraDistanceFactor: Float = 16f,
    cornerRadius: Dp = 28.dp,
    shadowElevation: Dp = 18.dp,
): Modifier = composed {
    val blurAvailable = rememberProgressiveBlurAvailable()
    val scaled = graphicsLayer {
        val p = progress().coerceIn(0f, 1f)
        val scale = 1f - maxScaleReduction * p
        scaleX = scale
        scaleY = scale
        alpha = 1f - maxAlphaReduction * p

        // Near-flat 3D card. The pivot sits on the edge the gesture came from, so the far side
        // of the surface tips very slightly in depth instead of the whole screen rotating.
        cameraDistance = cameraDistanceFactor * density
        val edge = swipeEdge()
        val direction = when (edge) {
            0    -> 1f
            1    -> -1f
            else -> 0f
        }
        if (direction != 0f) {
            transformOrigin = TransformOrigin(
                pivotFractionX = if (edge == 0) 1f else 0f,
                pivotFractionY = 0.5f,
            )
            rotationY = direction * maxRotationY * p
        }

        // The furthest the surface can travel toward the gesture edge while keeping the spec's
        // 8 dp gap. Left-edge swipes carry it right, right-edge swipes carry it left.
        val maxShift = (size.width / 20f - 8.dp.toPx()).coerceAtLeast(0f)
        translationX = direction * maxShift * p

        // The card treatment only exists while the gesture is in flight.
        shape = RoundedCornerShape(cornerRadius * p)
        clip = true
        this.shadowElevation = shadowElevation.toPx() * p
    }

    if (blurEnabled && blurAvailable) {
        scaled.progressiveBottomBlur(
            enabled = true,
            height = blurHeight,
            radius = blurRadius,
            overlay = true,
        )
    } else {
        scaled
    }
}
