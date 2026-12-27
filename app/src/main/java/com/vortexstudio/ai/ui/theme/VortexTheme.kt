package com.vortexstudio.ai.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.vortexstudio.ai.model.GradientThemeConfig

object VortexPalette {
    val VoidBg = Color(0xFF060913)
    val DeepBg = Color(0xFF0A0F1E)
    val SurfaceDark = Color(0xFF10172B)
    val CardBg = Color(0xCC141C32)
    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFFB3C0DF)
    val TextMuted = Color(0xFF7B87A6)
    val Success = Color(0xFF22E58A)
    val Warning = Color(0xFFFFB020)
    val Error = Color(0xFFFF4D6D)
}

@Immutable
data class VortexAccents(
    val primary: Color,
    val secondary: Color,
    val borderBrush: Brush,
    val buttonBrush: Brush,
    val ambientBgBrush: Brush,
    val horizontalBrush: Brush
)

private val DefaultPrimary = Color(0xFF00E5FF)
private val DefaultSecondary = Color(0xFF7C4DFF)

val LocalVortexAccents = compositionLocalOf {
    createVortexAccents(DefaultPrimary, DefaultSecondary)
}

private fun createVortexAccents(primary: Color, secondary: Color): VortexAccents {
    return VortexAccents(
        primary = primary,
        secondary = secondary,
        borderBrush = Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = 0.72f),
                secondary.copy(alpha = 0.72f)
            )
        ),
        buttonBrush = Brush.horizontalGradient(
            colors = listOf(primary, secondary)
        ),
        ambientBgBrush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.14f),
                VortexPalette.VoidBg,
                secondary.copy(alpha = 0.12f)
            )
        ),
        horizontalBrush = Brush.horizontalGradient(
            colors = listOf(primary, secondary)
        )
    )
}

fun parseHexColor(hex: String, fallback: Color): Color {
    val cleaned = hex.trim().removePrefix("#").uppercase()
    if (cleaned.length != 6 && cleaned.length != 8) return fallback
    return try {
        val value = cleaned.toLong(16)
        val argb = if (cleaned.length == 6) (0xFF000000L or value) else value
        Color(argb.toInt())
    } catch (_: Throwable) {
        fallback
    }
}

fun normalizeHexString(hex: String, fallback: String): String {
    val cleaned = hex.trim().removePrefix("#").uppercase()
    return if (cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }) {
        "#$cleaned"
    } else {
        fallback
    }
}

@Composable
fun VortexTheme(
    gradientTheme: GradientThemeConfig = GradientThemeConfig(),
    content: @Composable () -> Unit
) {
    val targetPrimary = remember(gradientTheme.startHex) {
        parseHexColor(gradientTheme.startHex, DefaultPrimary)
    }
    val targetSecondary = remember(gradientTheme.endHex) {
        parseHexColor(gradientTheme.endHex, DefaultSecondary)
    }

    val animatedPrimary by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = tween(durationMillis = 550),
        label = "vortex_theme_primary"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(durationMillis = 550),
        label = "vortex_theme_secondary"
    )

    val accents = remember(animatedPrimary, animatedSecondary) {
        createVortexAccents(animatedPrimary, animatedSecondary)
    }

    val colorScheme = remember(animatedPrimary, animatedSecondary) {
        darkColorScheme(
            primary = animatedPrimary,
            secondary = animatedSecondary,
            background = VortexPalette.VoidBg,
            surface = VortexPalette.SurfaceDark,
            onPrimary = Color(0xFF030712),
            onSecondary = Color.White,
            onBackground = VortexPalette.TextPrimary,
            onSurface = VortexPalette.TextPrimary,
            error = VortexPalette.Error
        )
    }

    CompositionLocalProvider(LocalVortexAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
