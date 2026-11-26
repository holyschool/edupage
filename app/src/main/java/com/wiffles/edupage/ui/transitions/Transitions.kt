package com.wiffles.edupage.ui.transitions

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut

/** SystemUI's interpolator for the back-to-home motion. */
private val SystemBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/** Standard decelerate, used to map raw gesture progress to the pre-commit preview. */
val BackPreviewEasing = CubicBezierEasing(0f, 0f, 0f, 1f)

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

/** A pushed page comes forward from 90% and fades in after the old page has gone. */
fun enterTransition() = scaleIn(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    initialScale = 0.9f,
) + fadeIn(animationSpec = enterFade())

/** The pushed-from page grows to 110% and fades out by the 35% threshold. */
fun exitTransition() = scaleOut(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    targetScale = 1.1f,
) + fadeOut(animationSpec = exitFade())

/** Back reveals the previous page from 110% down to full size. */
fun popEnterTransition() = scaleIn(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    initialScale = 1.1f,
) + fadeIn(animationSpec = enterFade())

/** Stock back-to-home: the current page shrinks to 90% and fades out by 35%. */
fun popExitTransition() = scaleOut(
    animationSpec = tween(TRANSITION_DURATION, easing = SystemBackEasing),
    targetScale = 0.9f,
) + fadeOut(animationSpec = exitFade())
