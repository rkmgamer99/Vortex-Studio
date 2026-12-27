package com.vortexstudio.ai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vortexstudio.ai.ui.theme.LocalVortexAccents

@Composable
fun VortexLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    animate: Boolean = false,
    primaryOverride: Color? = null,
    secondaryOverride: Color? = null
) {
    val accents = LocalVortexAccents.current
    val primary = primaryOverride ?: accents.primary
    val secondary = secondaryOverride ?: accents.secondary

    val rotation = if (animate) {
        val transition = rememberInfiniteTransition(label = "vortex_spin")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vortex_angle"
        )
        angle
    } else {
        0f
    }

    val arcPrimary = remember(primary, secondary) { Brush.linearGradient(listOf(primary, secondary)) }
    val arcSecondary = remember(primary, secondary) { Brush.linearGradient(listOf(secondary, primary)) }

    Canvas(modifier = modifier.size(size)) {
        val minDim = this.size.minDimension.coerceAtLeast(1f)
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        rotate(degrees = rotation, pivot = center) {
            val outerR = minDim * 0.38f
            val strokeOuter = Stroke(width = minDim * 0.082f, cap = StrokeCap.Round)

            drawArc(
                brush = arcPrimary,
                startAngle = -15f,
                sweepAngle = 148f,
                useCenter = false,
                topLeft = Offset(center.x - outerR, center.y - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = strokeOuter
            )
            drawArc(
                brush = arcSecondary,
                startAngle = 165f,
                sweepAngle = 148f,
                useCenter = false,
                topLeft = Offset(center.x - outerR, center.y - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = strokeOuter
            )
        }

        drawCircle(
            color = primary,
            radius = minDim * 0.12f,
            center = center
        )
    }
}
