package com.vortexstudio.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ScatterVector(
    val offsetXDp: Float,
    val offsetYDp: Float,
    val rotationDeg: Float,
    val startScale: Float
)

private const val SPLASH_TITLE = "VORTEX STUDIO"

@Composable
fun SplashOverlay(onFinished: () -> Unit) {
    val accents = LocalVortexAccents.current
    val density = LocalDensity.current

    var visible by remember { mutableStateOf(true) }

    val logoScale = remember { Animatable(0.42f) }
    val logoAlpha = remember { Animatable(0f) }
    val ring1Progress = remember { Animatable(0f) }
    val ring2Progress = remember { Animatable(0f) }
    val pulseGlow = remember { Animatable(0.25f) }
    val shimmerProgress = remember { Animatable(-0.45f) }
    val dividerProgress = remember { Animatable(0f) }
    val subtitleProgress = remember { Animatable(0f) }

    val scatterVectors = remember {
        listOf(
            ScatterVector(-240f, -150f, -38f, 1.35f), // V
            ScatterVector(-180f, 210f, 32f, 1.28f),   // O
            ScatterVector(-110f, -260f, -26f, 1.32f), // R
            ScatterVector(-55f, 250f, 22f, 1.24f),    // T
            ScatterVector(-210f, -45f, -42f, 1.38f),  // E
            ScatterVector(65f, -240f, 36f, 1.30f),    // X
            ScatterVector(0f, 0f, 0f, 1f),            // (space)
            ScatterVector(190f, 185f, -30f, 1.34f),   // S
            ScatterVector(135f, -225f, 28f, 1.26f),   // T
            ScatterVector(255f, -95f, -40f, 1.36f),   // U
            ScatterVector(80f, 265f, 34f, 1.30f),     // D
            ScatterVector(230f, 120f, -24f, 1.32f),   // I
            ScatterVector(270f, -190f, 44f, 1.40f)    // O
        )
    }

    val letterProgress = remember { List(SPLASH_TITLE.length) { Animatable(0f) } }
    val letterAlpha = remember { List(SPLASH_TITLE.length) { Animatable(0f) } }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                logoAlpha.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            launch {
                ring1Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(220L)
                ring2Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing)
                )
            }
            launch {
                pulseGlow.animateTo(0.88f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
                pulseGlow.animateTo(0.45f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
            }

            SPLASH_TITLE.forEachIndexed { index, ch ->
                if (ch != ' ') {
                    launch {
                        delay(90L + index * 34L)
                        launch {
                            letterAlpha[index].animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                            )
                        }
                        letterProgress[index].animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.64f,
                                stiffness = 210f
                            )
                        )
                    }
                }
            }
        }

        coroutineScope {
            launch {
                shimmerProgress.animateTo(
                    targetValue = 1.45f,
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
                )
            }
            launch {
                dividerProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(60L)
                subtitleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
        }

        delay(180L)
        visible = false
        delay(340L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(durationMillis = 320, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.045f, animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VortexPalette.VoidBg)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accents.primary.copy(alpha = 0.16f),
                            Color(0xF0050812),
                            accents.secondary.copy(alpha = 0.18f)
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f - with(density) { 18.dp.toPx() })
                val maxAuraRadius = (size.minDimension * 0.62f).coerceAtLeast(1f)
                val glowStrength = pulseGlow.value

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accents.primary.copy(alpha = 0.28f * glowStrength),
                            accents.secondary.copy(alpha = 0.20f * glowStrength),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxAuraRadius
                    ),
                    radius = maxAuraRadius,
                    center = center
                )

                val r1 = (ring1Progress.value * size.minDimension * 0.44f).coerceAtLeast(1f)
                if (ring1Progress.value > 0.01f) {
                    val a1 = (1f - ring1Progress.value).coerceIn(0f, 1f) * 0.52f
                    drawCircle(
                        color = accents.primary.copy(alpha = a1),
                        radius = r1,
                        center = center,
                        style = Stroke(width = (3.dp.toPx()) * (1.2f - ring1Progress.value * 0.6f))
                    )
                }

                val r2 = (ring2Progress.value * size.minDimension * 0.52f).coerceAtLeast(1f)
                if (ring2Progress.value > 0.01f) {
                    val a2 = (1f - ring2Progress.value).coerceIn(0f, 1f) * 0.46f
                    drawCircle(
                        color = accents.secondary.copy(alpha = a2),
                        radius = r2,
                        center = center,
                        style = Stroke(width = (2.5.dp.toPx()) * (1.2f - ring2Progress.value * 0.6f))
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x88040710)
                            ),
                            radius = 900f
                        )
                    )
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .size(134.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0x99162038),
                                    Color(0x880B1020)
                                )
                            )
                        )
                        .border(
                            width = 1.4.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    accents.primary.copy(alpha = 0.8f),
                                    Color.White.copy(alpha = 0.35f),
                                    accents.secondary.copy(alpha = 0.8f)
                                )
                            ),
                            shape = CircleShape
                        )
                ) {
                    VortexLogo(size = 104.dp, animate = true)
                }

                Spacer(Modifier.height(28.dp))

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            val sweep = shimmerProgress.value
                            if (sweep in -0.35f..1.35f && size.width > 1f) {
                                val bandWidth = size.width * 0.34f
                                val startX = sweep * size.width - bandWidth
                                val endX = startX + bandWidth
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            accents.primary.copy(alpha = 0.45f),
                                            Color.White.copy(alpha = 0.92f),
                                            accents.secondary.copy(alpha = 0.48f),
                                            Color.Transparent
                                        ),
                                        start = Offset(startX, 0f),
                                        end = Offset(endX, size.height.coerceAtLeast(1f))
                                    ),
                                    blendMode = BlendMode.SrcAtop
                                )
                            }
                        }
                ) {
                    val studioTint = remember(accents.primary) {
                        lerp(accents.primary, Color.White, 0.46f)
                    }

                    SPLASH_TITLE.forEachIndexed { index, ch ->
                        if (ch == ' ') {
                            Spacer(Modifier.width(11.dp))
                        } else {
                            val scatter = scatterVectors[index]
                            val progress = letterProgress[index].value
                            val alpha = letterAlpha[index].value
                            val inv = 1f - progress
                            val letterColor = if (index < 6) VortexPalette.TextPrimary else studioTint

                            Text(
                                text = ch.toString(),
                                fontSize = 27.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = letterColor,
                                modifier = Modifier
                                    .padding(horizontal = 1.1.dp)
                                    .graphicsLayer {
                                        translationX = with(density) { (scatter.offsetXDp * inv).dp.toPx() }
                                        translationY = with(density) { (scatter.offsetYDp * inv).dp.toPx() }
                                        rotationZ = scatter.rotationDeg * inv
                                        val s = 1f + (scatter.startScale - 1f) * inv
                                        scaleX = s
                                        scaleY = s
                                        this.alpha = alpha
                                    }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .width(148.dp)
                        .height(1.5.dp)
                        .graphicsLayer {
                            scaleX = dividerProgress.value
                            alpha = dividerProgress.value
                        }
                        .clip(RoundedCornerShape(100))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    accents.primary.copy(alpha = 0.9f),
                                    Color.White.copy(alpha = 0.7f),
                                    accents.secondary.copy(alpha = 0.9f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = subtitleProgress.value
                            translationY = with(density) { ((1f - subtitleProgress.value) * 10f).dp.toPx() }
                        }
                        .clip(RoundedCornerShape(100))
                        .background(Color(0x66121A30))
                        .border(
                            width = 0.8.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    accents.primary.copy(alpha = 0.35f),
                                    accents.secondary.copy(alpha = 0.35f)
                                )
                            ),
                            shape = RoundedCornerShape(100)
                        )
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "AUTONOMOUS BUILD ENGINE",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = VortexPalette.TextPrimary.copy(alpha = 0.82f),
                        letterSpacing = 1.6.sp
                    )
                }
            }
        }
    }
}
