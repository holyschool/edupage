package com.wiffles.edupage.ui.transitions

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

/** SystemUI's predictive back-to-home interpolator. */
private val SystemBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/** Standard decelerate, used to map raw gesture progress to the pre-commit preview. */
val PredictiveBackPreviewEasing = CubicBezierEasing(0f, 0f, 0f, 1f)

const val TRANSITION_DURATION = 450

private const val FADE_THRESHOLD = 0.35f

private fun exitFade() = keyframes<Float> {
    durationMillis = TRANSITION_DURATION
    1f at 0
    0f at (TRANSITION_DURATION * FADE_THRESHOLD).toInt() using SystemBackEasing
    0f at TRANSITION_DURATION
}

private fun enterFade() = keyframes<Float> {
    durationMillis = TRANSITION_DURATION
    0f at 0
    0f at (TRANSITION_DURATION * FADE_THRESHOLD).toInt()
    1f at TRANSITION_DURATION using SystemBackEasing
}

/** A pushed page comes forward from 90% and fades in once the old page has gone. */
fun enterTransition() = scaleIn(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    initialScale = 0.9f,
) + fadeIn(animationSpec = enterFade())

/** The pushed-from page grows slightly and slides toward the gesture edge as it fades away. */
fun exitTransition(swipeEdge: Int? = null, marginPx: Float = 0f) = scaleOut(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    targetScale = 1.1f,
) + slideOutHorizontally(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    targetOffsetX = { width ->
        val direction = if (swipeEdge == 1) -1 else 1
        direction * (width / 20f - marginPx).toInt()
    },
) + fadeOut(animationSpec = exitFade())

/** Back reveals the previous page from 110% down to full size, fading in after the threshold. */
fun popEnterTransition() = scaleIn(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    initialScale = 1.1f,
) + fadeIn(animationSpec = enterFade())

/** Stock back-to-home: the current page shrinks to 90%, shifts back and fades by 35%. */
fun popExitTransition(swipeEdge: Int? = null, marginPx: Float = 0f) = scaleOut(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    targetScale = 0.9f,
) + slideOutHorizontally(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    targetOffsetX = { width ->
        val direction = if (swipeEdge == 1) -1 else 1
        direction * (width / 20f - marginPx).toInt()
    },
) + fadeOut(animationSpec = exitFade())
