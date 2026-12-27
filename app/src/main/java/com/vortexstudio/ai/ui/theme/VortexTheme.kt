package com.vortexstudio.ai.ui.theme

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
    val primaryColor = remember(gradientTheme.primaryHex) {
        Color(VortexDefaults.parseHexColorOrDefault(gradientTheme.primaryHex, 0xFF00D4FFL))
    }
    val secondaryColor = remember(gradientTheme.secondaryHex) {
        Color(VortexDefaults.parseHexColorOrDefault(gradientTheme.secondaryHex, 0xFF9D4EDDL))
    }

    val accents = remember(primaryColor, secondaryColor) {
        VortexAccentColors(
            primary = primaryColor,
            secondary = secondaryColor,
            gradientBrush = Brush.linearGradient(listOf(primaryColor, secondaryColor)),
            borderBrush = Brush.linearGradient(
                listOf(primaryColor.copy(alpha = 0.62f), secondaryColor.copy(alpha = 0.55f))
            ),
            softGlowBrush = Brush.linearGradient(
                listOf(primaryColor.copy(alpha = 0.16f), secondaryColor.copy(alpha = 0.16f))
            )
        )
    }

    val colorScheme = remember(primaryColor, secondaryColor) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = Color(0xFF04070F),
            secondary = secondaryColor,
            onSecondary = Color(0xFFFFFFFF),
            background = VortexPalette.VoidBg,
            onBackground = VortexPalette.TextPrimary,
            surface = VortexPalette.SurfaceDeep,
            onSurface = VortexPalette.TextPrimary,
            surfaceVariant = VortexPalette.GlassCard,
            onSurfaceVariant = VortexPalette.TextSecondary,
            outline = VortexPalette.GlassBorderSubtle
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
