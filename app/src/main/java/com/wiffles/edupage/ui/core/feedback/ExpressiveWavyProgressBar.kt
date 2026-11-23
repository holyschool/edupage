package com.wiffles.edupage.ui.core.feedback

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * An indeterminate "wavy" progress line, the look Material 3 Expressive gives its
 * wavy progress indicators. A flat [androidx.compose.material3.LinearProgressIndicator]
 * sits under the app bar like a ruler; this one travels and tapers at the screen
 * edges so it reads as motion rather than a hard bar.
 *
 * Only composed while something is refreshing, so the animation costs nothing
 * once loading finishes.
 */
@Composable
fun ExpressiveWavyProgressBar(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val transition = rememberInfiniteTransition(label = "wavyProgress")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
        ),
        label = "wavyPhase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        val centerY = size.height / 2f
        val amplitude = 2.4.dp.toPx()
        val wavelength = 34.dp.toPx()
        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)

        drawLine(
            color = trackColor,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        val path = Path()
        val step = 3f
        var x = 0f
        while (x <= size.width) {
            // Taper the wave to zero at both ends so it blends into the screen
            // instead of being chopped off by the viewport.
            val envelope = sin(PI * (x / size.width).toDouble()).toFloat()
            val y = centerY + sin((x / wavelength) * 2f * PI.toFloat() + phase) * amplitude * envelope
            if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
            x += step
        }
        drawPath(path = path, color = color, style = stroke)
    }
}