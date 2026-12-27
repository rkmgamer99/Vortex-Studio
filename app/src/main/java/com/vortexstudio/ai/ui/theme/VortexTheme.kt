package com.vortexstudio.ai.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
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
    val softGlowBrush: Brush
)

val LocalVortexAccents = staticCompositionLocalOf {
    val p = Color(0xFF00D4FF)
    val s = Color(0xFF9D4EDD)
    VortexAccentColors(
        primary = p,
        secondary = s,
        gradientBrush = Brush.linearGradient(listOf(p, s)),
        borderBrush = Brush.linearGradient(listOf(p.copy(alpha = 0.65f), s.copy(alpha = 0.65f))),
        softGlowBrush = Brush.linearGradient(listOf(p.copy(alpha = 0.16f), s.copy(alpha = 0.16f)))
    )
}

object VortexPalette {
    val VoidBg = Color(0xFF070914)
    val SurfaceDeep = Color(0xFF0D1120)
    val GlassCard = Color(0xB812182B)
    val GlassCardStrong = Color(0xDC101627)
    val GlassBorderSubtle = Color(0x28FFFFFF)
    val TextPrimary = Color(0xFFF1F5FF)
    val TextSecondary = Color(0xFFA6B2CC)
    val TextMuted = Color(0xFF6B7894)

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
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = (-0.2).sp,
        color = VortexPalette.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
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
        lineHeight = 16.sp,
        color = VortexPalette.TextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.3.sp,
        color = VortexPalette.TextPrimary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        letterSpacing = 0.4.sp,
        color = VortexPalette.TextSecondary
    )
)

@Composable
fun VortexTheme(
    gradientTheme: GradientThemeConfig,
    content: @Composable () -> Unit
) {
    val accents = remember(gradientTheme.primaryHex, gradientTheme.secondaryHex) {
        val primary = parseHexColor(gradientTheme.primaryHex, Color(0xFF00D4FF))
        val secondary = parseHexColor(gradientTheme.secondaryHex, Color(0xFF9D4EDD))
        VortexAccentColors(
            primary = primary,
            secondary = secondary,
            gradientBrush = Brush.linearGradient(listOf(primary, secondary)),
            borderBrush = Brush.linearGradient(listOf(primary.copy(alpha = 0.65f), secondary.copy(alpha = 0.65f))),
            softGlowBrush = Brush.linearGradient(listOf(primary.copy(alpha = 0.16f), secondary.copy(alpha = 0.16f)))
        )
    }

    val colorScheme = remember(accents.primary, accents.secondary) {
        darkColorScheme(
            primary = accents.primary,
            secondary = accents.secondary,
            background = VortexPalette.VoidBg,
            surface = VortexPalette.SurfaceDeep,
            onPrimary = Color(0xFF060A14),
            onSecondary = Color(0xFF060A14),
            onBackground = VortexPalette.TextPrimary,
            onSurface = VortexPalette.TextPrimary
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

private fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        val normalized = VortexDefaults.normalizeHex(hex)
        Color(AndroidColor.parseColor(normalized))
    } catch (_: Exception) {
        fallback
    }
}
