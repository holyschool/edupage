package com.wiffles.edupage.ui.transitions

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.wiffles.edupage.ui.modifiers.transitionMotionBlur
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** Raw system predictive-back progress, mirroring NavHost's own back-event state. */
class PixelBackState internal constructor(
    val progress: State<Float>,
    val active: State<Boolean>,
    val swipeEdge: State<Int?>,
)

/**
 * Registers one system predictive-back gesture for the current page. [onBack] runs only when the
 * gesture is committed; a cancelled gesture leaves the page where it is.
 */
@Composable
fun rememberPixelBackState(
    enabled: Boolean,
    onBack: () -> Unit,
): PixelBackState {
    val progress = remember { mutableFloatStateOf(0f) }
    val active = remember { mutableStateOf(false) }
    val swipeEdge = remember { mutableStateOf<Int?>(null) }
    val latestOnBack = rememberUpdatedState(onBack)

    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { event ->
                active.value = true
                progress.value = event.progress
                swipeEdge.value = event.swipeEdge
            }
            active.value = false
            latestOnBack.value()
        } catch (_: CancellationException) {
            active.value = false
        }
        swipeEdge.value = null
    }

    return remember {
        PixelBackState(progress, active, swipeEdge)
    }
}

/**
 * PixelPlayerOSS-style page transition. The [SeekableTransitionState] is seeked directly from the
 * gesture progress, so the exact [enterTransition]/[popExitTransition] specs follow the finger
 * instead of running as a separate animation on top of a preview.
 */
@OptIn(ExperimentalTransitionApi::class)
@Composable
fun PixelBackTransition(
    visible: Boolean,
    back: PixelBackState,
    motionBlur: Boolean = true,
    content: @Composable () -> Unit,
) {
    val transitionState = remember { SeekableTransitionState(visible) }
    val transition = rememberTransition(transitionState, label = "pixelBackPage")

    LaunchedEffect(visible) {
        if (!back.active.value && transitionState.currentState != visible) {
            transitionState.animateTo(visible)
        }
    }

    LaunchedEffect(back.progress.value) {
        if (back.active.value) {
            transitionState.seekTo(back.progress.value, false)
        }
    }

    // A cancelled gesture leaves the transition seeked part way to the popped state. Animate the
    // fraction back to zero, then snap to the still-current page, exactly as NavHost does.
    LaunchedEffect(back.active.value, visible) {
        if (!back.active.value && transitionState.currentState == visible &&
            transitionState.fraction != 0f
        ) {
            val fraction = transitionState.fraction
            val totalDuration = transition.totalDurationNanos / 1_000_000
            animate(
                initialValue = fraction,
                targetValue = 0f,
                animationSpec = tween((fraction * totalDuration).toInt()),
            ) { value, _ ->
                launch {
                    if (value > 0f) {
                        transitionState.seekTo(value)
                    } else {
                        transitionState.snapTo(visible)
                    }
                }
            }
        }
    }

    transition.AnimatedContent(
        transitionSpec = {
            if (targetState) {
                enterTransition() togetherWith exitTransition()
            } else {
                popEnterTransition() togetherWith popExitTransition()
            }
        },
    ) { showing ->
        if (showing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (motionBlur) {
                            Modifier.transitionMotionBlur(progress01 = transitionState.fraction)
                        } else {
                            Modifier
                        }
                    ),
            ) {
                content()
            }
        }
    }
}
