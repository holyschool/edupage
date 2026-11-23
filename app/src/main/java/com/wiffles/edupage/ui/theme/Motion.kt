package com.wiffles.edupage.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

/**
 * The small set of springs the expressive surfaces share, borrowed from the
 * reference apps' motion languages: quick, slightly springy selection, a softer
 * settle for content, and a low-bouncy accent for playful press feedback.
 *
 * Keeping them here means every surface moves at the same tempo instead of
 * each screen inventing its own durations.
 */
object AppMotion {
    /** Selection changes: tab switches, date steps, chip toggles. */
    fun <T> select(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessMedium,
    )

    /** Content settling after a layout change. */
    fun <T> settle(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.9f,
        stiffness = Spring.StiffnessLow,
    )

    /** A touch of overshoot for presses and small accents. */
    fun <T> bounce(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow,
    )
}