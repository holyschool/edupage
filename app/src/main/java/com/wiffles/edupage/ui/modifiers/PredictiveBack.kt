package com.wiffles.edupage.ui.modifiers

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Live geometry of a system predictive-back gesture.
 *
 * Read [progressProvider] inside `graphicsLayer { }` so the gesture animates in the draw phase
 * without recomposing the screen behind it. [edgeProvider] is 0 for a left-edge swipe and 1 for a
 * right-edge swipe, which lets the receding card follow the finger toward that edge.
 */
class PredictiveBackVisualState internal constructor(
    internal val progress: Animatable<Float, AnimationVector1D>,
    private val edgeProvider: () -> Int?,
) {
    val progressProvider: () -> Float = { progress.value }
    val swipeEdgeProvider: () -> Int? = edgeProvider
}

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
 * The shared "3D rounded card" predictive-back movement.
 *
 * The card shrinks to 0.92, tilts a little around its vertical axis (with a shallow camera, so
 * it reads as depth rather than a flat skew), slides toward the edge the gesture came from and
 * grows 32 dp corners. Everything is read in the draw phase, so the gesture never recomposes the
 * screen. [edge] is 0 for a left-edge swipe and 1 for a right-edge swipe.
 */
fun Modifier.predictiveBackCard(
    progress: () -> Float,
    edge: () -> Int? = { 0 },
    maxSlideFraction: Float = 0.14f,
    maxScaleReduction: Float = 0.08f,
    maxRotationDegrees: Float = 10f,
    cornerRadiusDp: Float = 32f,
    maxAlphaReduction: Float = 0.35f,
): Modifier = composed {
    graphicsLayer {
        val p = progress().coerceIn(0f, 1f)
        if (p <= 0.001f) {
            clip = false
            alpha = 1f
            rotationX = 0f
            rotationY = 0f
            shadowElevation = 0f
            return@graphicsLayer
        }
        val direction = if (edge() == 1) -1f else 1f
        val scale = 1f - maxScaleReduction * p
        scaleX = scale
        scaleY = scale
        rotationY = direction * maxRotationDegrees * p
        rotationX = -3f * p
        cameraDistance = 24f * density
        translationX = direction * p * size.width * maxSlideFraction
        translationY = -size.height * 0.01f * p
        alpha = 1f - maxAlphaReduction * p
        clip = true
        shape = RoundedCornerShape((cornerRadiusDp * p).dp)
        shadowElevation = 18.dp.toPx() * p
        transformOrigin = TransformOrigin(
            pivotFractionX = if (direction > 0f) 0f else 1f,
            pivotFractionY = 0.5f,
        )
    }
}