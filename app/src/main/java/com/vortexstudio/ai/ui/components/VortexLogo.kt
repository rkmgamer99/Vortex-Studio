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
    val arcHalo = remember(primary, secondary) {
        Brush.radialGradient(
            listOf(
                primary.copy(alpha = 0.42f),
                secondary.copy(alpha = 0.22f),
                Color.Transparent
            )
        )
    }
    val coreGlow = remember(primary, secondary) {
        Brush.radialGradient(
            listOf(
                Color.White.copy(alpha = 0.96f),
                primary.copy(alpha = 0.85f),
                secondary.copy(alpha = 0.15f),
                Color.Transparent
            )
        )
    }

    Canvas(modifier = modifier.size(size)) {
        val minDim = this.size.minDimension.coerceAtLeast(1f)
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        drawCircle(
            brush = arcHalo,
            radius = minDim * 0.50f,
            center = center
        )

        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = minDim * 0.44f,
            center = center,
            style = Stroke(width = minDim * 0.018f)
        )

        rotate(degrees = rotation, pivot = center) {
            val outerR = minDim * 0.38f
            val midR = minDim * 0.265f
            val innerR = minDim * 0.155f

            val strokeOuter = Stroke(width = minDim * 0.082f, cap = StrokeCap.Round)
            val strokeMid = Stroke(width = minDim * 0.068f, cap = StrokeCap.Round)
            val strokeInner = Stroke(width = minDim * 0.052f, cap = StrokeCap.Round)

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

            drawArc(
                brush = arcSecondary,
                startAngle = 32f,
                sweepAngle = 132f,
                useCenter = false,
                topLeft = Offset(center.x - midR, center.y - midR),
                size = Size(midR * 2f, midR * 2f),
                style = strokeMid
            )
            drawArc(
                brush = arcPrimary,
                startAngle = 212f,
                sweepAngle = 132f,
                useCenter = false,
                topLeft = Offset(center.x - midR, center.y - midR),
                size = Size(midR * 2f, midR * 2f),
                style = strokeMid
            )

            drawArc(
                color = Color.White.copy(alpha = 0.88f),
                startAngle = -55f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - innerR, center.y - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = strokeInner
            )
        }

        rotate(degrees = -rotation * 0.6f, pivot = center) {
            val innerAccentR = minDim * 0.155f
            drawArc(
                color = primary.copy(alpha = 0.72f),
                startAngle = 125f,
                sweepAngle = 92f,
                useCenter = false,
                topLeft = Offset(center.x - innerAccentR, center.y - innerAccentR),
                size = Size(innerAccentR * 2f, innerAccentR * 2f),
                style = Stroke(width = minDim * 0.040f, cap = StrokeCap.Round)
            )
        }

        drawCircle(
            brush = coreGlow,
            radius = minDim * 0.135f,
            center = center
        )
        drawCircle(
            color = Color.White,
            radius = minDim * 0.052f,
            center = center
        )
    }
}
