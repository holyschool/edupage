package com.wiffles.edupage.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive shape scale: softer, rounder corners than the baseline
 * Material 3 scale, with a larger jump between surface levels. Cards lean on
 * [large]/[extraLarge], while chips and buttons take the pill shapes below.
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Fully rounded containers for navigation bars, chips and primary actions. */
val PillShape = RoundedCornerShape(percent = 50)

/** The radius used by the app's card surfaces (timetable, overview, settings). */
val ExpressiveCardShape = RoundedCornerShape(28.dp)

/** Large sheet corners, matching the expressive bottom-sheet style. */
val ExpressiveSheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
