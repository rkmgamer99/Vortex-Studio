package com.vortexstudio.ai.ui

import androidx.compose.runtime.Composable
import com.vortexstudio.ai.model.GradientThemeConfig

@Composable
fun VortexTheme(
    gradientTheme: GradientThemeConfig = GradientThemeConfig(),
    content: @Composable () -> Unit
) {
    com.vortexstudio.ai.ui.theme.VortexTheme(
        gradientTheme = gradientTheme,
        content = content
    )
}
