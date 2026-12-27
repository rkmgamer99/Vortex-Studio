package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.CredentialTestResult
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.DefaultPrimaryHex
import com.vortexstudio.ai.ui.theme.DefaultSecondaryHex
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import com.vortexstudio.ai.ui.theme.buildGradientThemeConfig
import com.vortexstudio.ai.ui.theme.normalizeHexString
import com.vortexstudio.ai.ui.theme.parseHexColor
import com.vortexstudio.ai.ui.theme.resolveThemeEndHex
import com.vortexstudio.ai.ui.theme.resolveThemeStartHex

private data class ThemePresetItem(
    val name: String,
    val startHex: String,
    val endHex: String
)

private val VortexThemePresets = listOf(
    ThemePresetItem("Cyber Cyan", "#00E5FF", "#7C4DFF"),
    ThemePresetItem("Emerald Flux", "#22E58A", "#00B8D4"),
    ThemePresetItem("Solar Flare", "#FF9100", "#FF4D6D"),
    ThemePresetItem("Neon Orchid", "#FF4DFF", "#6C63FF"),
    ThemePresetItem("Arctic Pulse", "#38BDF8", "#818CF8"),
    ThemePresetItem("Crimson Core", "#FF4D6D", "#F59E0B")
)

private fun readResultOk(result: CredentialTestResult): Boolean {
    val methods = result.javaClass.methods
    for (name in listOf("isSuccess", "getSuccess", "getOk", "isOk")) {
        val m = methods.firstOrNull { it.name == name && it.parameterCount == 0 } ?: continue
        val v = runCatching { m.invoke(result) as? Boolean }.getOrNull()
        if (v != null) return v
    }
    return false
}

private fun readResultMessage(result: CredentialTestResult): String {
    val methods = result.javaClass.methods
    for (name in listOf("getMessage", "getDetail", "getSummary")) {
        val m = methods.firstOrNull { it.name == name && it.parameterCount == 0 } ?: continue
        val v = runCatching { m.invoke(result) as? String }.getOrNull()
        if (!v.isNullOrBlank()) return v
    }
    return if (readResultOk(result)) "Connection verified." else "Connection failed."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: VortexUiState,
    onSaveCredentials: (String, String, String) -> Unit = { _, _, _ -> },
    onTestOpenRouter: (String) -> Unit = {},
    onTestGitHub: (String, String) -> Unit = { _, _ -> },
    onSelectModel: (String) -> Unit = {},
    onToggleFallback: (Boolean) -> Unit = {},
    onMoveModel: (String, Int) -> Unit = { _, _ -> },
    onResetModelOrder: () -> Unit = {},
    onToggleAutoFix: (Boolean) -> Unit = {},
    onToggleSfx: (Boolean) -> Unit = {},
    onSelectTimeoutMode: (TimeoutMode) -> Unit = {},
    onSelectTheme: (GradientThemeConfig) -> Unit = {},
    onApplyGradientTheme: (String, String) -> Unit = { _, _ -> }
) {
    val accents = LocalVortexAccents.current
    val clipboard = LocalClipboardManager.current

    var openRouterKey by remember(state.openRouterApiKey) { mutableStateOf(state.openRouterApiKey) }
    var githubToken by remember(state.githubToken) { mutableStateOf(state.githubToken) }
    var githubOwner by remember(state.githubOwner) { mutableStateOf(state.githubOwner) }

    var showOpenRouterKey by remember { mutableStateOf(false) }
    var showGitHubToken by remember { mutableStateOf(false) }

    val currentStartHex = remember(state.gradientTheme) { resolveThemeStartHex(state.gradientTheme) }
    val currentEndHex = remember(state.gradientTheme) { resolveThemeEndHex(state.gradientTheme) }

    var startHexInput by remember { mutableStateOf(currentStartHex) }
    var endHexInput by remember { mutableStateOf(currentEndHex) }

    LaunchedEffect(currentStartHex, currentEndHex) {
        startHexInput = currentStartHex
        endHexInput = currentEndHex
    }

    val orderedModels = remember(state.modelPriorityOrder) {
        VortexDefaults.sanitizeModelOrder(state.modelPriorityOrder)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accents.primary,
        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
        focusedTextColor = VortexPalette.TextPrimary,
        unfocusedTextColor = VortexPalette.TextPrimary,
        cursorColor = accents.primary,
        focusedContainerColor = Color(0x660A0F1E),
        unfocusedContainerColor = Color(0x440A0F1E),
        focusedLabelColor = accents.primary,
        unfocusedLabelColor = VortexPalette.TextMuted
    )

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = VortexPalette.VoidBg,
        checkedTrackColor = accents.primary,
        uncheckedThumbColor = VortexPalette.TextSecondary,
        uncheckedTrackColor = VortexPalette.SurfaceDark,
        uncheckedBorderColor = Color.White.copy(alpha = 0.18f)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "API & GitHub Credentials",
                        color = VortexPalette.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = openRouterKey,
                    onValueChange = { openRouterKey = it },
                    label = { Text("OpenRouter API Key") },
                    placeholder = { Text("sk-or-v1-...", color = VortexPalette.TextMuted) },
                    singleLine = true,
                    visualTransformation = if (showOpenRouterKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showOpenRouterKey = !showOpenRouterKey }) {
                                Icon(
                                    imageVector = if (showOpenRouterKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle visibility",
                                    tint = VortexPalette.TextSecondary
                                )
                            }
                            if (openRouterKey.isNotBlank()) {
                                IconButton(onClick = { clipboard.setText(AnnotatedString(openRouterKey)) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy key",
                                        tint = VortexPalette.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = githubToken,
                    onValueChange = { githubToken = it },
                    label = { Text("GitHub Personal Access Token") },
                    placeholder = { Text("ghp_...", color = VortexPalette.TextMuted) },
                    singleLine = true,
                    visualTransformation = if (showGitHubToken) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showGitHubToken = !showGitHubToken }) {
                            Icon(
                                imageVector = if (showGitHubToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = githubOwner,
                    onValueChange = { githubOwner = it },
                    label = { Text("GitHub Owner / Username") },
                    placeholder = { Text("your-username", color = VortexPalette.TextMuted) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                VortexGradientButton(
                    text = "Save Credentials",
                    onClick = { onSaveCredentials(openRouterKey, githubToken, githubOwner) },
                    icon = Icons.Rounded.Save
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConnectionTestButton(
                        label = "Test OpenRouter",
                        isTesting = state.isTestingOpenRouter,
                        onClick = { onTestOpenRouter(openRouterKey) },
                        modifier = Modifier.weight(1f)
                    )
                    ConnectionTestButton(
                        label = "Test GitHub",
                        isTesting = state.isTestingGitHub,
                        onClick = { onTestGitHub(githubToken, githubOwner) },
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(
                    visible = state.openRouterTestResult != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    state.openRouterTestResult?.let { result ->
                        Spacer(Modifier.height(10.dp))
                        CredentialStatusRow(title = "OpenRouter", result = result)
                    }
                }

                AnimatedVisibility(
                    visible = state.githubTestResult != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    state.githubTestResult?.let { result ->
                        Spacer(Modifier.height(8.dp))
                        CredentialStatusRow(title = "GitHub", result = result)
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AI Model Priority",
                            color = VortexPalette.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onResetModelOrder() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset order",
                            tint = VortexPalette.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Reset",
                            color = VortexPalette.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                orderedModels.forEachIndexed { index, modelId ->
                    val isSelected = modelId == state.activeModel
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) accents.primary else Color.White.copy(alpha = 0.08f),
                        animationSpec = tween(220),
                        label = "model_border"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) accents.primary.copy(alpha = 0.12f) else Color(0x440A0F1E))
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .clickable { onSelectModel(modelId) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${index + 1}",
                            color = if (isSelected) accents.primary else VortexPalette.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = modelId.substringAfterLast('/'),
                            color = VortexPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onMoveModel(modelId, -1) },
                            enabled = index > 0,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                tint = if (index > 0) VortexPalette.TextSecondary else VortexPalette.TextMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveModel(modelId, 1) },
                            enabled = index < orderedModels.lastIndex,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move down",
                                tint = if (index < orderedModels.lastIndex) VortexPalette.TextSecondary else VortexPalette.TextMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Engine Preferences",
                        color = VortexPalette.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(10.dp))

                PreferenceToggleRow(
                    icon = Icons.Rounded.Tune,
                    title = "Auto Model Fallback",
                    subtitle = "Switch to next priority model on errors or timeouts",
                    checked = state.fallbackEnabled,
                    onCheckedChange = onToggleFallback,
                    switchColors = switchColors
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                PreferenceToggleRow(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "Auto-Fix CI Errors",
                    subtitle = "Automatically diagnose and patch failed builds",
                    checked = state.autoFixEnabled,
                    onCheckedChange = onToggleAutoFix,
                    switchColors = switchColors
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                PreferenceToggleRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = "UI Sound Effects",
                    subtitle = "Subtle audio and haptic feedback",
                    checked = state.sfxEnabled,
                    onCheckedChange = onToggleSfx,
                    switchColors = switchColors
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                Text(
                    text = "Request Timeout Mode",
                    color = VortexPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeoutMode.entries.forEach { mode ->
                        val selected = mode == state.timeoutMode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accents.primary.copy(alpha = 0.18f) else Color(0x440A0F1E))
                                .border(
                                    width = 1.dp,
                                    color = if (selected) accents.primary else Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectTimeoutMode(mode) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = mode.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                color = if (selected) accents.primary else VortexPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Accent Gradient Theme",
                        color = VortexPalette.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VortexThemePresets.forEach { preset ->
                        val isSelected = currentStartHex.equals(preset.startHex, ignoreCase = true) &&
                            currentEndHex.equals(preset.endHex, ignoreCase = true)
                        val presetStart = parseHexColor(preset.startHex, accents.primary)
                        val presetEnd = parseHexColor(preset.endHex, accents.secondary)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) presetStart.copy(alpha = 0.16f) else Color(0x440A0F1E))
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    brush = if (isSelected) {
                                        Brush.horizontalGradient(listOf(presetStart, presetEnd))
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.12f)))
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    startHexInput = preset.startHex
                                    endHexInput = preset.endHex
                                    val updated = buildGradientThemeConfig(
                                        current = state.gradientTheme,
                                        name = preset.name,
                                        startHex = preset.startHex,
                                        endHex = preset.endHex
                                    )
                                    onSelectTheme(updated)
                                    onApplyGradientTheme(preset.startHex, preset.endHex)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(presetStart, presetEnd)))
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = preset.name,
                                color = if (isSelected) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startHexInput,
                        onValueChange = { startHexInput = it },
                        label = { Text("Start Hex") },
                        placeholder = { Text(DefaultPrimaryHex, color = VortexPalette.TextMuted) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHexInput,
                        onValueChange = { endHexInput = it },
                        label = { Text("End Hex") },
                        placeholder = { Text(DefaultSecondaryHex, color = VortexPalette.TextMuted) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                val previewStart = parseHexColor(startHexInput, accents.primary)
                val previewEnd = parseHexColor(endHexInput, accents.secondary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(previewStart, previewEnd)))
                )

                Spacer(Modifier.height(10.dp))

                VortexGradientButton(
                    text = "Apply Gradient Theme",
                    onClick = {
                        val safeStart = normalizeHexString(startHexInput, DefaultPrimaryHex)
                        val safeEnd = normalizeHexString(endHexInput, DefaultSecondaryHex)
                        val updated = buildGradientThemeConfig(
                            current = state.gradientTheme,
                            name = "Custom",
                            startHex = safeStart,
                            endHex = safeEnd
                        )
                        onSelectTheme(updated)
                        onApplyGradientTheme(safeStart, safeEnd)
                    },
                    icon = Icons.Rounded.Palette
                )
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ConnectionTestButton(
    label: String,
    isTesting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x550A0F1E))
            .border(1.dp, accents.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(enabled = !isTesting) { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isTesting) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = accents.primary
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = accents.primary,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = VortexPalette.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CredentialStatusRow(
    title: String,
    result: CredentialTestResult
) {
    val ok = remember(result) { readResultOk(result) }
    val message = remember(result) { readResultMessage(result) }
    val statusColor = if (ok) VortexPalette.Success else VortexPalette.Error
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(statusColor.copy(alpha = 0.10f))
            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$title: $message",
            color = VortexPalette.TextPrimary,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun PreferenceToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchColors: androidx.compose.material3.SwitchColors
) {
    val accents = LocalVortexAccents.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accents.primary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = VortexPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = VortexPalette.TextMuted,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = switchColors
        )
    }
}
