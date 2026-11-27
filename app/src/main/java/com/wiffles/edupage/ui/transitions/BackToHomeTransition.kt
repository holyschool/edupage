package com.wiffles.edupage.ui.transitions

import android.view.animation.PathInterpolator
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException

/**
 * Raw predictive-back gesture state. Kept separate from the transition so a single gesture can be
 * shared by multiple visible overlays (only the topmost should commit).
 */
class BackToHomeState internal constructor(
    val progress: State<Float>,
    val active: State<Boolean>,
    val touchY: State<Float>,
    val swipeEdge: State<Int>,
    internal val _visualProgress: androidx.compose.runtime.MutableFloatState,
) {
    /** 0 when idle, 0..1 during gesture preview, 1..2 while committing off screen. */
    val visualProgress: State<Float> = _visualProgress
}

/**
 * Registers the system predictive back gesture. [onBack] is invoked only when the gesture commits.
 * A cancelled gesture leaves the page in place.
 */
@Composable
fun rememberBackToHomeState(
    enabled: Boolean,
    onBack: () -> Unit,
): BackToHomeState {
    val progress = remember { mutableFloatStateOf(0f) }
    val active = remember { mutableStateOf(false) }
    val touchY = remember { mutableFloatStateOf(0f) }
    val swipeEdge = remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val visualProgress = remember { mutableFloatStateOf(0f) }
    val latestOnBack = rememberUpdatedState(onBack)

    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { event ->
                active.value = true
                progress.value = event.progress
                touchY.value = event.touchY
                swipeEdge.value = event.swipeEdge
            }
            active.value = false
            latestOnBack.value()
        } catch (_: CancellationException) {
            active.value = false
        } finally {
            progress.value = 0f
        }
    }

    return remember { BackToHomeState(progress, active, touchY, swipeEdge, visualProgress) }
}

// Matches Android design guidance for predictive back (standard decelerate).
private val GestureDecelerate = PathInterpolator(0f, 0f, 0f, 1f)

private fun decelerate(progress: Float): Float = GestureDecelerate.getInterpolation(progress.coerceIn(0f, 1f))

/**
 * Keeps the last non-null [value] so a page wrapped in [BackToHomeTransition] keeps rendering its
 * content while it slides out, even after the caller's state has already been cleared.
 */
@Composable
fun <T : Any> rememberLastNonNull(value: T?): T? {
    val retained = remember { mutableStateOf<T?>(null) }
    if (value != null && value != retained.value) retained.value = value
    return retained.value
}

/**
 * Stock back-to-home style transition for a full-screen page/overlay.
 *
 * During the gesture the page shrinks to 90%, moves toward the swipe edge, and shifts vertically
 * toward the touch point, revealing the page behind it - the same motion the system uses for
 * back-to-home. Commit animates the card fully away; cancel snaps it back.
 */
@Composable
fun BackToHomeTransition(
    visible: Boolean,
    back: BackToHomeState,
    /** Plays a short fade/scale/rise the first time the page appears (not on back-cancel). */
    animateAppear: Boolean = false,
    content: @Composable () -> Unit,
) {
    var rendered by remember { mutableStateOf(visible) }
    if (visible) rendered = true

    // 0f = fully shown, 1f = full gesture preview, >1f = continuing off screen on commit.
    val dismiss = remember { Animatable(if (visible) 0f else 2f) }

    // Lives outside the `rendered` branch and starts at 0, so the first frame of an appearing
    // page never flashes at full opacity and a later re-open animates again from scratch.
    val appear by animateFloatAsState(
        targetValue = if (!animateAppear || rendered) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "overlayAppear",
    )

    // Follow the finger during a predictive gesture.
    LaunchedEffect(back.active.value, back.progress.value) {
        if (back.active.value) {
            val target = decelerate(back.progress.value)
            if (dismiss.value != target) dismiss.snapTo(target)
        }
    }

    // Animate cancel/commit/appear once the gesture ends or visibility changes.
    LaunchedEffect(visible, back.active.value) {
        if (back.active.value) return@LaunchedEffect
        if (visible) {
            if (dismiss.value >= 1.99f) {
                dismiss.snapTo(0f)
            } else if (dismiss.value != 0f) {
                dismiss.animateTo(0f, animationSpec = tween(220))
            }
        } else {
            if (dismiss.value < 2f) {
                dismiss.animateTo(2f, animationSpec = tween(220))
            }
            rendered = false
        }
    }

    val progress by remember { derivedStateOf { dismiss.value } }

    LaunchedEffect(rendered) {
        if (rendered) {
            snapshotFlow { dismiss.value }.collect { back._visualProgress.floatValue = it }
        } else {
            back._visualProgress.floatValue = 0f
        }
    }

    if (rendered) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Minimal appear: gently fade in while rising a few dp and settling
                    // from 98% scale. Reads as a soft page arrival, not a full zoom.
                    val appearProgress = appear
                    alpha = appearProgress
                    val appearScale = 0.98f + 0.02f * appearProgress
                    val appearY = (1f - appearProgress) * 12.dp.toPx()

                    val raw = if (visible && progress >= 1.99f) 0f else progress.coerceIn(0f, 2f)
                    if (raw <= 0f) {
                        clip = false
                        scaleX = appearScale
                        scaleY = appearScale
                        translationY = appearY
                        return@graphicsLayer
                    }

                    val width = size.width
                    val height = size.height
                    val maxXShift = (width / 20f - 8.dp.toPx()).coerceAtLeast(0f)
                    val maxYShift = (height / 20f - 8.dp.toPx()).coerceAtLeast(0f)
                    val direction = if (back.swipeEdge.value == BackEventCompat.EDGE_RIGHT) -1f else 1f

                    // 0..1 follows the predictive gesture; 1..2 continues the card fully off screen on commit.
                    val preview = raw.coerceAtMost(1f)
                    val commit = ((raw - 1f) / 1f).coerceIn(0f, 1f)

                    translationX = direction * (maxXShift * preview + width * commit)

                    val touchY = back.touchY.value.takeIf { it > 0f } ?: (height / 2f)
                    val yRatio = ((touchY / height) - 0.5f).coerceIn(-0.5f, 0.5f)
                    val previewY = if (maxYShift == 0f) 0f
                    else (maxYShift * yRatio * 2f * preview).coerceIn(-maxYShift, maxYShift)
                    // Keep vertical position stable as the card exits; don't fling it to a corner.
                    translationY = previewY + appearY

                    val scale = (1f - 0.1f * preview - 0.05f * commit) * appearScale
                    scaleX = scale
                    scaleY = scale

                    compositingStrategy = CompositingStrategy.Offscreen
                    shape = RoundedCornerShape(28.dp * preview)
                    clip = true
                },
        ) {
            content()
        }
    }
}
