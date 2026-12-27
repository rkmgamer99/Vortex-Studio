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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.audio.SfxType
import com.vortexstudio.ai.model.CredentialTestResult
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.GlassPillButton
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import com.vortexstudio.ai.ui.theme.parseHexColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: VortexUiState,
    onApplyGradientTheme: (String, String) -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onMoveModelOrder: (Int, Int) -> Unit,
    onResetModelOrder: () -> Unit,
    onToggleFallback: () -> Unit,
    onToggleAutoFix: () -> Unit,
    onSelectTimeoutMode: (TimeoutMode) -> Unit,
    onSaveCredentials: (String, String, String) -> Unit,
    onTestGemini: (String) -> Unit,
    onTestGitHub: (String) -> Unit,
    onToggleSfx: () -> Unit,
    onPreviewSfx: (SfxType) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    val clipboard = LocalClipboardManager.current

    var geminiInput by remember { mutableStateOf(state.geminiApiKey) }
    var githubInput by remember { mutableStateOf(state.githubToken) }
    var ownerInput by remember { mutableStateOf(state.githubOwner) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showGitHubToken by remember { mutableStateOf(false) }

    var primaryHexInput by remember { mutableStateOf(state.gradientTheme.primaryHex) }
    var secondaryHexInput by remember { mutableStateOf(state.gradientTheme.secondaryHex) }

    LaunchedEffect(state.geminiApiKey) {
        if (state.geminiApiKey != geminiInput.trim()) {
            geminiInput = state.geminiApiKey
        }
    }
    LaunchedEffect(state.githubToken) {
        if (state.githubToken != githubInput.trim()) {
            githubInput = state.githubToken
        }
    }
    LaunchedEffect(state.githubOwner) {
        if (state.githubOwner != ownerInput.trim().removePrefix("@")) {
            ownerInput = state.githubOwner
        }
    }
    LaunchedEffect(state.gradientTheme) {
        primaryHexInput = state.gradientTheme.primaryHex
        secondaryHexInput = state.gradientTheme.secondaryHex
    }

    val hasUnsavedCredentials = remember(geminiInput, githubInput, ownerInput, state.geminiApiKey, state.githubToken, state.githubOwner) {
        geminiInput.trim() != state.geminiApiKey ||
            githubInput.trim() != state.githubToken ||
            ownerInput.trim().removePrefix("@") != state.githubOwner
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accents.primary,
        unfocusedBorderColor = Color(0x38FFFFFF),
        focusedContainerColor = Color(0x800B1122),
        unfocusedContainerColor = Color(0x660B1122),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = accents.primary,
        focusedLabelColor = accents.primary,
        unfocusedLabelColor = VortexPalette.TextSecondary
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Reliable API Keys & GitHub PAT Card
        item(key = "credentials_card") {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "API KEYS & GITHUB PAT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accents.primary,
                            letterSpacing = 1.4.sp
                        )
                    }
                    if (hasUnsavedCredentials) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0x33FBBF24))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "UNSAVED",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFBBF24)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Gemini API Key Input
                OutlinedTextField(
                    value = geminiInput,
                    onValueChange = { geminiInput = it },
                    label = { Text("Gemini API Key") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (geminiInput.isNotEmpty()) {
                                IconButton(onClick = { geminiInput = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear Gemini key",
                                        tint = VortexPalette.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                Icon(
                                    imageVector = if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showGeminiKey) "Hide Gemini key" else "Show Gemini key",
                                    tint = accents.primary
                                )
                            }
                        }
                    },
                    supportingText = {
                        val hasWhitespace = geminiInput != geminiInput.trim()
                        if (hasWhitespace) {
                            Text(
                                text = "Leading/trailing whitespace will be trimmed automatically on save.",
                                color = Color(0xFFFBBF24),
                                fontSize = 10.5.sp
                            )
                        } else if (state.geminiApiKey.isNotBlank()) {
                            Text(
                                text = "Saved securely (${state.geminiApiKey.length} chars)",
                                color = Color(0xFF34D399),
                                fontSize = 10.5.sp
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = textFieldColors
                )

                Spacer(Modifier.height(8.dp))

                TestCredentialButton(
                    label = "Test Gemini",
                    isLoading = state.isTestingGemini,
                    result = state.geminiTestResult,
                    onClick = {
                        val trimmed = geminiInput.trim()
                        geminiInput = trimmed
                        onTestGemini(trimmed)
                    }
                )

                AnimatedCredentialStatusBadge(
                    title = "Gemini",
                    isTesting = state.isTestingGemini,
                    result = state.geminiTestResult,
                    onCopyError = { msg ->
                        clipboard.setText(AnnotatedString(msg))
                        onNotify("Error message copied")
                    }
                )

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = Color(0x22FFFFFF))
                Spacer(Modifier.height(14.dp))

                // GitHub Personal Access Token (PAT) Input
                OutlinedTextField(
                    value = githubInput,
                    onValueChange = { githubInput = it },
                    label = { Text("GitHub Personal Access Token (PAT)") },
                    placeholder = { Text("ghp_... or github_pat_...") },
                    singleLine = true,
                    visualTransformation = if (showGitHubToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (githubInput.isNotEmpty()) {
                                IconButton(onClick = { githubInput = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear GitHub token",
                                        tint = VortexPalette.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { showGitHubToken = !showGitHubToken }) {
                                Icon(
                                    imageVector = if (showGitHubToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showGitHubToken) "Hide GitHub token" else "Show GitHub token",
                                    tint = accents.primary
                                )
                            }
                        }
                    },
                    supportingText = {
                        val hasWhitespace = githubInput != githubInput.trim()
                        if (hasWhitespace) {
                            Text(
                                text = "Leading/trailing whitespace will be trimmed automatically on save.",
                                color = Color(0xFFFBBF24),
                                fontSize = 10.5.sp
                            )
                        } else if (state.githubToken.isNotBlank()) {
                            Text(
                                text = "Saved securely (${state.githubToken.length} chars)",
                                color = Color(0xFF34D399),
                                fontSize = 10.sp
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = textFieldColors
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = ownerInput,
                    onValueChange = { ownerInput = it },
                    label = { Text("GitHub Username / Owner (Optional)") },
                    placeholder = { Text("auto-detected on test") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = textFieldColors
                )

                Spacer(Modifier.height(8.dp))

                TestCredentialButton(
                    label = "Test GitHub",
                    isLoading = state.isTestingGitHub,
                    result = state.githubTestResult,
                    onClick = {
                        val trimmed = githubInput.trim()
                        githubInput = trimmed
                        onTestGitHub(trimmed)
                    }
                )

                AnimatedCredentialStatusBadge(
                    title = "GitHub",
                    isTesting = state.isTestingGitHub,
                    result = state.githubTestResult,
                    onCopyError = { msg ->
                        clipboard.setText(AnnotatedString(msg))
                        onNotify("Error message copied")
                    }
                )

                Spacer(Modifier.height(16.dp))

                VortexGradientButton(
                    text = "Save Credentials",
                    icon = Icons.Rounded.Save,
                    onClick = {
                        val trimmedGemini = geminiInput.trim()
                        val trimmedGitHub = githubInput.trim()
                        val trimmedOwner = ownerInput.trim().removePrefix("@")
                        geminiInput = trimmedGemini
                        githubInput = trimmedGitHub
                        ownerInput = trimmedOwner
                        onSaveCredentials(trimmedGemini, trimmedGitHub, trimmedOwner)
                    }
                )
            }
        }

        // AI Model Priority & Fallback Order
        item(key = "models_card") {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AI MODEL PRIORITY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = VortexPalette.TextSecondary,
                            letterSpacing = 1.4.sp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onResetModelOrder)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset order",
                            tint = accents.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", fontSize = 11.sp, color = accents.primary, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(10.dp))

                state.modelPriorityOrder.forEachIndexed { index, model ->
                    val isActive = model == state.activeModel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isActive) accents.primary.copy(alpha = 0.14f) else Color(0x550B1122))
                            .border(
                                1.dp,
                                if (isActive) accents.primary.copy(alpha = 0.6f) else Color(0x22FFFFFF),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectActiveModel(model) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${index + 1}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = accents.primary,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = model,
                                fontSize = 12.5.sp,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { if (index > 0) onMoveModelOrder(index, index - 1) },
                                enabled = index > 0,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Move up",
                                    tint = if (index > 0) Color.White else VortexPalette.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { if (index < state.modelPriorityOrder.lastIndex) onMoveModelOrder(index, index + 1) },
                                enabled = index < state.modelPriorityOrder.lastIndex,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Move down",
                                    tint = if (index < state.modelPriorityOrder.lastIndex) Color.White else VortexPalette.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Auto-Fallback Across Models",
                    subtitle = "Automatically try next priority model on HTTP 429/503/timeout",
                    checked = state.fallbackEnabled,
                    onCheckedChange = { onToggleFallback() }
                )
            }
        }

        // Timeout & Auto-Fix Card
        item(key = "timeout_card") {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "TIMEOUT & AUTO-FIX",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = VortexPalette.TextSecondary,
                        letterSpacing = 1.4.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeoutMode.entries.forEach { mode ->
                        GlassPillButton(
                            text = mode.label,
                            selected = state.timeoutMode == mode,
                            onClick = { onSelectTimeoutMode(mode) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Auto-Fix Failing Builds",
                    subtitle = "Use Gemini to repair compilation errors automatically",
                    checked = state.autoFixEnabled,
                    onCheckedChange = { onToggleAutoFix() }
                )
            }
        }

        // Gradient Theme Customizer
        item(key = "theme_card") {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "NEON GRADIENT THEME",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = VortexPalette.TextSecondary,
                        letterSpacing = 1.4.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VortexDefaults.themePresets.forEach { preset ->
                        val p = parseHexColor(preset.primaryHex, accents.primary)
                        val s = parseHexColor(preset.secondaryHex, accents.secondary)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0x660B1122))
                                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(999.dp))
                                .clickable {
                                    primaryHexInput = preset.primaryHex
                                    secondaryHexInput = preset.secondaryHex
                                    onApplyGradientTheme(preset.primaryHex, preset.secondaryHex)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(p, s)))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(preset.name, fontSize = 11.5.sp, color = Color.White)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = primaryHexInput,
                        onValueChange = { primaryHexInput = it },
                        label = { Text("Primary Hex") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = textFieldColors
                    )
                    OutlinedTextField(
                        value = secondaryHexInput,
                        onValueChange = { secondaryHexInput = it },
                        label = { Text("Secondary Hex") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = textFieldColors
                    )
                }
                Spacer(Modifier.height(10.dp))
                VortexGradientButton(
                    text = "Apply Gradient Theme",
                    onClick = { onApplyGradientTheme(primaryHexInput, secondaryHexInput) }
                )
            }
        }

        // Sound Effects & Haptics
        item(key = "sfx_card") {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "AUDIO & HAPTICS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = VortexPalette.TextSecondary,
                        letterSpacing = 1.4.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "UI Sound Effects & Haptics",
                    subtitle = "Subtle tactile feedback on taps and build events",
                    checked = state.sfxEnabled,
                    onCheckedChange = { onToggleSfx() }
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(
                        text = "Preview Success",
                        selected = false,
                        onClick = { onPreviewSfx(SfxType.BUILD_SUCCESS) }
                    )
                    GlassPillButton(
                        text = "Preview Alert",
                        selected = false,
                        onClick = { onPreviewSfx(SfxType.WARNING_ERROR) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TestCredentialButton(
    label: String,
    isLoading: Boolean,
    result: CredentialTestResult?,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val borderColor by animateColorAsState(
        targetValue = when {
            result == null -> accents.primary.copy(alpha = 0.50f)
            result.ok -> Color(0xFF10B981)
            else -> Color(0xFFEF4444)
        },
        animationSpec = tween(250),
        label = "test_btn_border"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            result == null -> accents.primary.copy(alpha = 0.14f)
            result.ok -> Color(0x2610B981)
            else -> Color(0x26EF4444)
        },
        animationSpec = tween(250),
        label = "test_btn_bg"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            result == null -> accents.primary
            result.ok -> Color(0xFF34D399)
            else -> Color(0xFFF87171)
        },
        animationSpec = tween(250),
        label = "test_btn_text"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = accents.primary
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Testing...",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = accents.primary
            )
        } else {
            if (result != null) {
                Icon(
                    imageVector = if (result.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

@Composable
private fun AnimatedCredentialStatusBadge(
    title: String,
    isTesting: Boolean,
    result: CredentialTestResult?,
    onCopyError: (String) -> Unit
) {
    val accents = LocalVortexAccents.current
    val visible = isTesting || result != null

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240)) + expandVertically(tween(240)),
        exit = fadeOut(tween(180)) + shrinkVertically(tween(180))
    ) {
        val ok = result?.ok == true
        val accentColor by animateColorAsState(
            targetValue = when {
                isTesting -> accents.primary
                ok -> Color(0xFF10B981)
                else -> Color(0xFFEF4444)
            },
            animationSpec = tween(250),
            label = "badge_accent"
        )
        val bgColor by animateColorAsState(
            targetValue = when {
                isTesting -> accents.primary.copy(alpha = 0.12f)
                ok -> Color(0x1F10B981)
                else -> Color(0x24EF4444)
            },
            animationSpec = tween(250),
            label = "badge_bg"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
                .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                        strokeWidth = 2.dp,
                        color = accentColor
                    )
                } else {
                    Icon(
                        imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(17.dp)
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column {
                    val headerText = when {
                        isTesting -> "VERIFYING $title..."
                        ok -> "$title CONNECTED  •  ${result?.latencyMs ?: 0}ms"
                        else -> {
                            val codeText = if ((result?.statusCode ?: 0) > 0) "HTTP ${result?.statusCode}" else "CONNECTION ERROR"
                            "$title INVALID  •  $codeText"
                        }
                    }
                    Text(
                        text = headerText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        letterSpacing = 0.6.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            isTesting -> "Checking credentials against live API endpoint..."
                            else -> result?.message.orEmpty()
                        },
                        fontSize = 11.5.sp,
                        lineHeight = 15.5.sp,
                        color = Color.White.copy(alpha = 0.92f),
                        fontFamily = if (!isTesting && !ok) FontFamily.Monospace else FontFamily.Default
                    )
                }
            }

            if (!isTesting && result != null && !result.ok && result.message.isNotBlank()) {
                IconButton(
                    onClick = { onCopyError("HTTP ${result.statusCode}: ${result.message}") },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy exact error",
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accents = LocalVortexAccents.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(text = subtitle, fontSize = 11.sp, color = VortexPalette.TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF060A14),
                checkedTrackColor = accents.primary,
                uncheckedThumbColor = VortexPalette.TextSecondary,
                uncheckedTrackColor = Color(0x33FFFFFF)
            )
        )
    }
}
