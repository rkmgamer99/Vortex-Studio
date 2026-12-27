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
    val CardDark = Color(0xCC141C32)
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
    val horizontalBrush: Brush,
    val softGlowBrush: Brush
)

internal const val DefaultPrimaryHex = "#00E5FF"
internal const val DefaultSecondaryHex = "#7C4DFF"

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
        ),
        softGlowBrush = Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = 0.24f),
                secondary.copy(alpha = 0.20f)
            )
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

internal fun readStringGetter(target: Any?, getterNames: List<String>, fallback: String): String {
    if (target == null) return fallback
    val methods = target.javaClass.methods
    for (name in getterNames) {
        val method = methods.firstOrNull { it.name == name && it.parameterCount == 0 } ?: continue
        val value = runCatching { method.invoke(target) as? String }.getOrNull()
        if (!value.isNullOrBlank()) return value
    }
    return fallback
}

internal fun resolveThemeStartHex(theme: GradientThemeConfig): String {
    val raw = readStringGetter(
        target = theme,
        getterNames = listOf(
            "getStartHex",
            "getPrimaryHex",
            "getStartColorHex",
            "getPrimaryColorHex",
            "getHexStart",
            "getFromHex",
            "getStartColor",
            "getColorStart",
            "getStart"
        ),
        fallback = DefaultPrimaryHex
    )
    return normalizeHexString(raw, DefaultPrimaryHex)
}

internal fun resolveThemeEndHex(theme: GradientThemeConfig): String {
    val raw = readStringGetter(
        target = theme,
        getterNames = listOf(
            "getEndHex",
            "getSecondaryHex",
            "getEndColorHex",
            "getSecondaryColorHex",
            "getHexEnd",
            "getToHex",
            "getEndColor",
            "getColorEnd",
            "getEnd"
        ),
        fallback = DefaultSecondaryHex
    )
    return normalizeHexString(raw, DefaultSecondaryHex)
}

internal fun resolveThemeName(theme: GradientThemeConfig): String {
    return readStringGetter(
        target = theme,
        getterNames = listOf("getName", "getLabel", "getTitle", "getPresetName", "getId"),
        fallback = "Custom"
    )
}

internal fun buildGradientThemeConfig(
    current: GradientThemeConfig,
    name: String,
    startHex: String,
    endHex: String
): GradientThemeConfig {
    val normalizedStart = normalizeHexString(startHex, DefaultPrimaryHex)
    val normalizedEnd = normalizeHexString(endHex, DefaultSecondaryHex)
    val clazz = current.javaClass
    val ctor = clazz.declaredConstructors
        .filter { c -> c.parameterTypes.all { it == String::class.java || it == Boolean::class.javaPrimitiveType || it == Int::class.javaPrimitiveType || it == Float::class.javaPrimitiveType } }
        .maxByOrNull { it.parameterCount }
        ?: return current

    return runCatching {
        ctor.isAccessible = true
        val params = ctor.parameterTypes
        val stringIndices = params.withIndex().filter { it.value == String::class.java }.map { it.index }
        val args = arrayOfNulls<Any>(params.size)

        for (i in params.indices) {
            args[i] = when (params[i]) {
                String::class.java -> ""
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Float::class.javaPrimitiveType -> 0f
                else -> null
            }
        }

        when (stringIndices.size) {
            2 -> {
                args[stringIndices[0]] = normalizedStart
                args[stringIndices[1]] = normalizedEnd
            }
            3 -> {
                args[stringIndices[0]] = name
                args[stringIndices[1]] = normalizedStart
                args[stringIndices[2]] = normalizedEnd
            }
            else -> {
                if (stringIndices.isNotEmpty()) {
                    args[stringIndices[0]] = name
                }
                if (stringIndices.size >= 2) {
                    args[stringIndices[1]] = normalizedStart
                }
                if (stringIndices.size >= 3) {
                    args[stringIndices[2]] = normalizedEnd
                }
            }
        }
        ctor.newInstance(*args) as GradientThemeConfig
    }.getOrDefault(current)
}

@Composable
fun VortexTheme(
    gradientTheme: GradientThemeConfig = GradientThemeConfig(),
    content: @Composable () -> Unit
) {
    val resolvedStartHex = remember(gradientTheme) { resolveThemeStartHex(gradientTheme) }
    val resolvedEndHex = remember(gradientTheme) { resolveThemeEndHex(gradientTheme) }

    val targetPrimary = remember(resolvedStartHex) {
        parseHexColor(resolvedStartHex, DefaultPrimary)
    }
    val targetSecondary = remember(resolvedEndHex) {
        parseHexColor(resolvedEndHex, DefaultSecondary)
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
            surfaceVariant = VortexPalette.CardBg,
            onPrimary = VortexPalette.VoidBg,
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
