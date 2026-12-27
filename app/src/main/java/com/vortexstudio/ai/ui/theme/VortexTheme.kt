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
        borderBrush = Brush.linearGradient(
            listOf(
                p.copy(alpha = 0.78f),
                Color.White.copy(alpha = 0.28f),
                s.copy(alpha = 0.78f)
            )
        ),
        softGlowBrush = Brush.linearGradient(
            listOf(
                p.copy(alpha = 0.22f),
                s.copy(alpha = 0.18f)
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
            borderBrush = Brush.linearGradient(
                listOf(
                    primary.copy(alpha = 0.78f),
                    Color.White.copy(alpha = 0.28f),
                    secondary.copy(alpha = 0.78f)
                )
            ),
            softGlowBrush = Brush.linearGradient(
                listOf(
                    primary.copy(alpha = 0.22f),
                    secondary.copy(alpha = 0.18f)
                )
            )
        )
    }

    val colorScheme = remember(accents.primary, accents.secondary) {
        darkColorScheme(
            primary = accents.primary,
            secondary = accents.secondary,
            tertiary = Color(0xFF7DD3FC),
            background = VortexPalette.VoidBg,
            surface = VortexPalette.GlassCardStrong,
            surfaceVariant = VortexPalette.GlassCard,
            onPrimary = Color(0xFF050812),
            onSecondary = Color(0xFF050812),
            onBackground = VortexPalette.TextPrimary,
            onSurface = VortexPalette.TextPrimary,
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

fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        val normalized = if (hex.startsWith("#")) hex else "#$hex"
        Color(AndroidColor.parseColor(normalized))
    } catch (_: IllegalArgumentException) {
        fallback
    }
}
