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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** Raw system predictive-back progress for a single page. */
class BackToHomeState internal constructor(
    val progress: State<Float>,
    val active: State<Boolean>,
)

/**
 * Registers one system back gesture. [onBack] runs only when the gesture is committed; a cancelled
 * gesture leaves the page untouched.
 */
@Composable
fun rememberBackToHomeState(
    enabled: Boolean,
    onBack: () -> Unit,
): BackToHomeState {
    val progress = remember { mutableFloatStateOf(0f) }
    val active = remember { mutableStateOf(false) }
    val latestOnBack = rememberUpdatedState(onBack)

    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { event ->
                active.value = true
                progress.value = event.progress
            }
            active.value = false
            latestOnBack.value()
        } catch (_: CancellationException) {
            active.value = false
        }
    }

    return remember { BackToHomeState(progress, active) }
}

/**
 * The stock full-screen predictive-back motion: the outgoing page shrinks into a rounded card and
 * fades through by the commit threshold while the incoming page scales down into place. The
 * transition is seeked straight from the gesture, so it follows the finger instead of replaying a
 * separate animation on release.
 */
@OptIn(ExperimentalTransitionApi::class)
@Composable
fun BackToHomeTransition(
    visible: Boolean,
    back: BackToHomeState,
    content: @Composable () -> Unit,
) {
    val transitionState = remember { SeekableTransitionState(visible) }
    val transition = rememberTransition(transitionState, label = "backToHomePage")

    LaunchedEffect(visible) {
        if (!back.active.value && transitionState.currentState != visible) {
            transitionState.animateTo(visible)
        }
    }

    LaunchedEffect(back.progress.value) {
        if (back.active.value) {
            // Standard decelerate: most of the movement happens at the start of the gesture.
            transitionState.seekTo(BackPreviewEasing.transform(back.progress.value), false)
        }
    }

    // A cancelled gesture leaves the transition seeked part way. Return the fraction to zero,
    // then snap back to the page that was never dismissed.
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
                    .graphicsLayer {
                        val receding = transitionState.currentState && !transitionState.targetState
                        val appearing = !transitionState.currentState && transitionState.targetState
                        val progress = when {
                            receding -> transitionState.fraction
                            appearing -> 1f - transitionState.fraction
                            else -> 0f
                        }
                        if (progress > 0f) {
                            compositingStrategy = CompositingStrategy.Offscreen
                            shape = RoundedCornerShape(32.dp * progress)
                            clip = true
                        } else {
                            clip = false
                        }
                    },
            ) {
                content()
            }
        }
    }
}
