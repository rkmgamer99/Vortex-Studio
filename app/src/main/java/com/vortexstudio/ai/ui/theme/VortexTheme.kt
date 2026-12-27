package com.vortexstudio.ai.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.VortexDefaults

@Immutable
data class VortexAccentColors(
    val primary: Color,
    val secondary: Color,
    val gradientBrush: Brush,
    val borderBrush: Brush,
    val softGlowBrush: Brush,
    val ambientBgBrush: Brush
)

val LocalVortexAccents = staticCompositionLocalOf {
    val p = Color(0xFF00D4FF)
    val s = Color(0xFF9D4EDD)
    VortexAccentColors(
        primary = p,
        secondary = s,
        gradientBrush = Brush.horizontalGradient(listOf(p, s)),
        borderBrush = Brush.linearGradient(
            listOf(
                p.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.28f),
                s.copy(alpha = 0.85f)
            )
        ),
        softGlowBrush = Brush.horizontalGradient(
            listOf(
                p.copy(alpha = 0.24f),
                s.copy(alpha = 0.20f)
            )
        ),
        ambientBgBrush = Brush.verticalGradient(
            listOf(
                p.copy(alpha = 0.14f),
                Color(0xFF050812),
                s.copy(alpha = 0.12f)
            )
        )
    )
}

object VortexPalette {
    val VoidBg = Color(0xFF050812)
    val SurfaceDeep = Color(0xFF0A1020)
    val GlassCard = Color(0xC210182E)
    val GlassCardStrong = Color(0xE60C1224)
    val GlassBorderSubtle = Color(0x36FFFFFF)
    val GlassSurfaceTop = Color(0xCC17213B)
    val GlassSurfaceBottom = Color(0xC20B1122)
    val TextPrimary = Color(0xFFF4F8FF)
    val TextSecondary = Color(0xFFAEBBD6)
    val TextMuted = Color(0xFF7281A0)

    val LogOk = Color(0xFF34D399)
    val LogInfo = Color(0xFF60A5FA)
    val LogApi = Color(0xFFA78BFA)
    val LogWarn = Color(0xFFFBBF24)
    val LogErr = Color(0xFFF87171)
    val LogBuild = Color(0xFF22D3EE)
}

private val VortexTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        letterSpacing = (-0.25).sp,
        color = VortexPalette.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        letterSpacing = 0.1.sp,
        color = VortexPalette.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = VortexPalette.TextPrimary
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.5.sp,
        color = VortexPalette.TextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.35.sp,
        color = VortexPalette.TextPrimary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        letterSpacing = 0.45.sp,
        color = VortexPalette.TextSecondary
    )
)

fun parseHexColor(hex: String, fallback: Color): Color {
    if (!VortexDefaults.isValidHex(hex)) return fallback
    return try {
        val clean = hex.trim().removePrefix("#").uppercase()
        val colorLong = if (clean.length == 6) {
            "FF$clean".toLong(16)
        } else {
            clean.toLong(16)
        }
        Color(colorLong)
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun VortexTheme(
    gradientTheme: GradientThemeConfig,
    content: @Composable () -> Unit
) {
    val targetPrimary = remember(gradientTheme.primaryHex) {
        parseHexColor(gradientTheme.primaryHex, Color(0xFF00D4FF))
    }
    val targetSecondary = remember(gradientTheme.secondaryHex) {
        parseHexColor(gradientTheme.secondaryHex, Color(0xFF9D4EDD))
    }

    val animSpec = tween<Color>(durationMillis = 520, easing = FastOutSlowInEasing)
    val animatedPrimary by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = animSpec,
        label = "vortex_primary_accent"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = animSpec,
        label = "vortex_secondary_accent"
    )

    val accents = remember(animatedPrimary, animatedSecondary) {
        VortexAccentColors(
            primary = animatedPrimary,
            secondary = animatedSecondary,
            gradientBrush = Brush.horizontalGradient(listOf(animatedPrimary, animatedSecondary)),
            borderBrush = Brush.linearGradient(
                listOf(
                    animatedPrimary.copy(alpha = 0.85f),
                    Color.White.copy(alpha = 0.30f),
                    animatedSecondary.copy(alpha = 0.85f)
                )
            ),
            softGlowBrush = Brush.horizontalGradient(
                listOf(
                    animatedPrimary.copy(alpha = 0.24f),
                    animatedSecondary.copy(alpha = 0.20f)
                )
            ),
            ambientBgBrush = Brush.verticalGradient(
                listOf(
                    animatedPrimary.copy(alpha = 0.14f),
                    VortexPalette.VoidBg,
                    animatedSecondary.copy(alpha = 0.12f)
                )
            )
        )
    }

    val colorScheme = remember(animatedPrimary, animatedSecondary) {
        darkColorScheme(
            primary = animatedPrimary,
            secondary = animatedSecondary,
            tertiary = animatedPrimary.copy(alpha = 0.85f),
            background = VortexPalette.VoidBg,
            surface = VortexPalette.SurfaceDeep,
            surfaceVariant = Color(0xFF141D35),
            onPrimary = Color(0xFF060A14),
            onSecondary = Color(0xFFFFFFFF),
            onBackground = VortexPalette.TextPrimary,
            onSurface = VortexPalette.TextPrimary,
            onSurfaceVariant = VortexPalette.TextSecondary,
            outline = animatedPrimary.copy(alpha = 0.45f)
        )
    }

    CompositionLocalProvider(LocalVortexAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VortexTypography,
            content = content
        )
    }
}
