package com.wiffles.edupage.ui.core.buttons

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shape for one item of a vertical Material 3 Expressive button group: only the
 * ends of the group keep the large outer radius, while neighbouring items get a
 * small inner radius so the separate rows read as one connected control.
 */
fun buttonGroupShape(
    index: Int,
    count: Int,
    outerRadius: Dp = 26.dp,
    innerRadius: Dp = 10.dp,
): Shape {
    if (count <= 1) return RoundedCornerShape(outerRadius)
    val top = if (index <= 0) outerRadius else innerRadius
    val bottom = if (index >= count - 1) outerRadius else innerRadius
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomEnd = bottom,
        bottomStart = bottom,
    )
}