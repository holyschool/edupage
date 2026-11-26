@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.wiffles.edupage.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.graphics.shapes.RoundedPolygon

/**
 * A grab bag of Material 3 expressive silhouettes. Every caller picks one by index so icons stay
 * stable from session to session instead of shuffling on recomposition.
 */
private val expressivePolygons: List<RoundedPolygon> = listOf(
    MaterialShapes.Cookie4Sided,
    MaterialShapes.Gem,
    MaterialShapes.Sunny,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Arch,
    MaterialShapes.Diamond,
    MaterialShapes.PuffyDiamond,
    MaterialShapes.Pentagon,
    MaterialShapes.Pill,
    MaterialShapes.Flower,
    MaterialShapes.Heart,
    MaterialShapes.SoftBurst,
    MaterialShapes.ClamShell,
    MaterialShapes.Cookie7Sided,
    MaterialShapes.Bun,
    MaterialShapes.VerySunny,
    MaterialShapes.Clover8Leaf,
    MaterialShapes.SoftBoom,
    MaterialShapes.Fan,
    MaterialShapes.Triangle,
)

/** A distinct expressive shape for [index]; wraps around when there are more icons than shapes. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun expressiveShapeFor(index: Int): Shape {
    val size = expressivePolygons.size
    val safeIndex = ((index % size) + size) % size
    return expressivePolygons[safeIndex].toShape()
}