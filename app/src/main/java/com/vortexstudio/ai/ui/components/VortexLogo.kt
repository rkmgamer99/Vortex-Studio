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
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vortex_angle"
        )
        angle
    } else {
        0f
    }

    val arcColorsPrimary = remember(primary, secondary) { listOf(primary, secondary) }
    val arcColorsSecondary = remember(primary, secondary) { listOf(secondary, primary) }
    val glowBrush = remember(primary, secondary) {
        Brush.radialGradient(listOf(primary.copy(alpha = 0.34f), secondary.copy(alpha = 0.16f), Color.Transparent))
    }

    Canvas(modifier = modifier.size(size)) {
        val minDim = this.size.minDimension
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        drawCircle(
            brush = glowBrush,
            radius = minDim * 0.5f,
            center = center
        )

        rotate(degrees = rotation, pivot = center) {
            val outerR = minDim * 0.39f
            val midR = minDim * 0.275f
            val innerR = minDim * 0.165f

            val strokeOuter = Stroke(width = minDim * 0.082f, cap = StrokeCap.Round)
            val strokeMid = Stroke(width = minDim * 0.068f, cap = StrokeCap.Round)
            val strokeInner = Stroke(width = minDim * 0.055f, cap = StrokeCap.Round)

            drawArc(
                brush = Brush.linearGradient(arcColorsPrimary),
                startAngle = -15f,
                sweepAngle = 148f,
                useCenter = false,
                topLeft = Offset(center.x - outerR, center.y - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = strokeOuter
            )
            drawArc(
                brush = Brush.linearGradient(arcColorsSecondary),
                startAngle = 165f,
                sweepAngle = 148f,
                useCenter = false,
                topLeft = Offset(center.x - outerR, center.y - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = strokeOuter
            )

            drawArc(
                brush = Brush.linearGradient(arcColorsSecondary),
                startAngle = 32f,
                sweepAngle = 132f,
                useCenter = false,
                topLeft = Offset(center.x - midR, center.y - midR),
                size = Size(midR * 2f, midR * 2f),
                style = strokeMid
            )
            drawArc(
                brush = Brush.linearGradient(arcColorsPrimary),
                startAngle = 212f,
                sweepAngle = 132f,
                useCenter = false,
                topLeft = Offset(center.x - midR, center.y - midR),
                size = Size(midR * 2f, midR * 2f),
                style = strokeMid
            )

            drawArc(
                color = Color.White.copy(alpha = 0.92f),
                startAngle = 78f,
                sweepAngle = 112f,
                useCenter = false,
                topLeft = Offset(center.x - innerR, center.y - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = strokeInner
            )
            drawArc(
                color = primary.copy(alpha = 0.95f),
                startAngle = 258f,
                sweepAngle = 112f,
                useCenter = false,
                topLeft = Offset(center.x - innerR, center.y - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = strokeInner
            )

            drawCircle(
                color = Color.White,
                radius = minDim * 0.06f,
                center = center
            )
        }
    }
}
