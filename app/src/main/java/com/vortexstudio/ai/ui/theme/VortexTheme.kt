package com.vortexstudio.ai.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.vortexstudio.ai.model.GradientThemeConfig

object VortexPalette {
    val VoidBg = Color(0xFF070A12)
    val SurfaceDark = Color(0xFF0D1220)
    val CardDark = Color(0xFF12182B)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val Cyan = Color(0xFF00E5FF)
    val Violet = Color(0xFF8B5CF6)
    val Success = Color(0xFF10B981)
    val Warning = Color(0xFFF59E0B)
    val Error = Color(0xFFEF4444)
}

@Immutable
data class VortexAccents(
    val primary: Color = VortexPalette.Cyan,
    val secondary: Color = VortexPalette.Violet,
    val borderBrush: Brush = Brush.linearGradient(listOf(VortexPalette.Cyan, VortexPalette.Violet)),
    val ambientBgBrush: Brush = Brush.verticalGradient(
        listOf(
            VortexPalette.Cyan.copy(alpha = 0.14f),
            VortexPalette.VoidBg,
            VortexPalette.Violet.copy(alpha = 0.12f)
        )
    ),
    val buttonBrush: Brush = Brush.horizontalGradient(listOf(VortexPalette.Cyan, VortexPalette.Violet)),
    val gradientBrush: Brush = Brush.horizontalGradient(listOf(VortexPalette.Cyan, VortexPalette.Violet)),
    val softGlowBrush: Brush = Brush.linearGradient(
        listOf(
            VortexPalette.Cyan.copy(alpha = 0.22f),
            VortexPalette.Violet.copy(alpha = 0.16f)
        )
    )
)

val LocalVortexAccents = staticCompositionLocalOf { VortexAccents() }

private val HEX_PATTERN = Regex("#[0-9A-Fa-f]{6,8}")

private fun isValidHex(hex: String): Boolean {
    val trimmed = hex.trim()
    return trimmed.matches(Regex("^#?[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$"))
}

private fun parseHexColor(hex: String, fallback: Color): Color {
    if (!isValidHex(hex)) return fallback
    val normalized = if (hex.trim().startsWith("#")) hex.trim() else "#${hex.trim()}"
    return runCatching { Color(AndroidColor.parseColor(normalized)) }.getOrDefault(fallback)
}

private fun extractThemeColors(gradientTheme: GradientThemeConfig): Pair<Color, Color> {
    val hexMatches = HEX_PATTERN.findAll(gradientTheme.toString()).map { it.value }.toList()
    val primary = if (hexMatches.isNotEmpty()) {
        parseHexColor(hexMatches[0], VortexPalette.Cyan)
    } else {
        VortexPalette.Cyan
    }
    val secondary = if (hexMatches.size >= 2) {
        parseHexColor(hexMatches[1], VortexPalette.Violet)
    } else {
        VortexPalette.Violet
    }
    return primary to secondary
}

@Composable
fun VortexTheme(
    gradientTheme: GradientThemeConfig = GradientThemeConfig(),
    content: @Composable () -> Unit
) {
    val (primary, secondary) = remember(gradientTheme) { extractThemeColors(gradientTheme) }
    val accents = remember(primary, secondary) {
        VortexAccents(
            primary = primary,
            secondary = secondary,
            borderBrush = Brush.linearGradient(
                listOf(
                    primary.copy(alpha = 0.72f),
                    secondary.copy(alpha = 0.72f)
                )
            ),
            ambientBgBrush = Brush.verticalGradient(
                listOf(
                    primary.copy(alpha = 0.16f),
                    VortexPalette.VoidBg,
                    secondary.copy(alpha = 0.14f)
                )
            ),
            buttonBrush = Brush.horizontalGradient(listOf(primary, secondary)),
            gradientBrush = Brush.horizontalGradient(listOf(primary, secondary)),
            softGlowBrush = Brush.linearGradient(
                listOf(
                    primary.copy(alpha = 0.22f),
                    secondary.copy(alpha = 0.16f)
                )
            )
        )
    }
    val colorScheme = remember(primary, secondary) {
        darkColorScheme(
            primary = primary,
            secondary = secondary,
            background = VortexPalette.VoidBg,
            surface = VortexPalette.SurfaceDark,
            surfaceVariant = VortexPalette.CardDark,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = VortexPalette.TextPrimary,
            onSurface = VortexPalette.TextPrimary,
            onSurfaceVariant = VortexPalette.TextSecondary,
            error = VortexPalette.Error,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalVortexAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
