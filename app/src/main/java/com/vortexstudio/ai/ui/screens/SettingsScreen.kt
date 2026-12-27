package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.audio.SfxType
import com.vortexstudio.ai.model.CredentialTestResult
import com.vortexstudio.ai.model.PresetTheme
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import com.vortexstudio.ai.ui.theme.parseHexColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: VortexUiState,
    onSaveCredentials: (String, String) -> Unit,
    onTestGemini: (String) -> Unit,
    onTestGitHub: (String) -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onMoveModelUp: (String) -> Unit,
    onMoveModelDown: (String) -> Unit,
    onResetModelOrder: () -> Unit,
    onToggleFallback: () -> Unit,
    onToggleAutoFix: () -> Unit,
    onToggleSfx: () -> Unit,
    onTestSfx: () -> Unit,
    onTestSfxType: (SfxType) -> Unit = { onTestSfx() },
    onSelectTimeout: (TimeoutMode) -> Unit,
    onUpdateGradient: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    val clipboard = LocalClipboardManager.current

    var geminiInput by remember(state.geminiApiKey) { mutableStateOf(state.geminiApiKey) }
    var githubInput by remember(state.githubToken) { mutableStateOf(state.githubToken) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showGitHubToken by remember { mutableStateOf(false) }

    // Editable Left/Right gradient hex inputs
    var leftGlowHex by remember(state.gradientTheme.primaryHex) { mutableStateOf(state.gradientTheme.primaryHex) }
    var rightGlowHex by remember(state.gradientTheme.secondaryHex) { mutableStateOf(state.gradientTheme.secondaryHex) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ========================================== //
        // 1. DUAL LEFT/RIGHT GRADIENT ACCENT THEME CARD
        // ========================================== //
        item(key = "card_gradient_accent_theme") {
            GlassCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.rounded.Palette, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gradient Accent Theme", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = VortexPalette.TextPrimary)
                }
                Text(
                    "Configure dual Left & Right glow accents. Changes smoothly animate app-wide across buttons, cards, borders, navigation, and shimmer.",
                    fontSize = 12.sp,
                    color = VortexPalette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )

                // Live horizontal Left-to-Right gradient preview bar
                val previewStart = parseHexColor(leftGlowHex, accents.primary)
                val previewEnd = parseHexColor(rightGlowHex, accents.secondary)
                val livePreviewBrush = remember(previewStart, previewEnd) {
                    Brush.horizontalGradient(listOf(previewStart, previewEnd))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF070B16))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Gradient Preview (Left to Right)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = VortexPalette.TextSecondary)
                        Text("$leftGlowHex ➔ $rightGlowHex", fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = accents.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(livePreviewBrush)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Side-by-side: Left Glow & Right Glow Color Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ColorPickerCard(
                        modifier = Modifier.weight(1f),
                        title = "Left Glow (Start)",
                        hexValue = leftGlowHex,
                        onHexChange = { leftGlowHex = it },
                        onSwatchSelect = { leftGlowHex = it },
                        onCopy = {
                            clipboard.setText(AnnotatedString(leftGlowHex))
                        }
                    )
                    ColorPickerCard(
                        modifier = Modifier.weight(1f),
                        title = "Right Glow (End)",
                        hexValue = rightGlowHex,
                        onHexChange = { rightGlowHex = it },
                        onSwatchSelect = { rightGlowHex = it },
                        onCopy = {
                            clipboard.setText(AnnotatedString(rightGlowHex))
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Quick Preset Pills
                Text("Quick Presets", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VortexDefaults.presetThemes.forEach { preset ->
                        PresetPill(
                            preset = preset,
                            isSelected = leftGlowHex.equals(preset.primaryHex, ignoreCase = true) && rightGlowHex.equals(preset.secondaryHex, ignoreCase = true),
                            onClick = {
                                leftGlowHex = preset.primaryHex
                                rightGlowHex = preset.secondaryHex
                            }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Apply Gradient Theme Button
                VortexGradientButton(
                    text = "Apply Gradient Theme",
                    icon = Icons.rounded.Palette,
                    onClick = {
                        onUpdateGradient(leftGlowHex, rightGlowHex)
                    }
                )
            }
        }

        // ========================================== //
        // 2. RELIABLE CREDENTIALS CARD (API KEYS & TOKENS)
        // ========================================== //
        item(key = "card_credentials") {
            GlassCard(highlighted = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.rounded.Key, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("API & Token Credentials", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = VortexPalette.TextPrimary)
                }
                Text(
                    "Keys are auto-trimmed, safely stored locally, and tested in real-time.",
                    fontSize = 12.sp,
                    color = VortexPalette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )

                // Gemini API Key
                Text("Google Gemini API Key", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = geminiInput,
                    onValueChange = { geminiInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("AIzaSy...", color = VortexPalette.TextMuted, fontSize = 13.sp) },
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                            Icon(
                                if (showGeminiKey) Icons.rounded.VisibilityOff else Icons.rounded.Visibility,
                                contentDescription = if (showGeminiKey) "Hide key" else "Show key",
                                tint = VortexPalette.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedContainerColor = Color(0x66080D1A),
                        unfocusedContainerColor = Color(0x44080D1A)
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniActionButton(
                        text = "Test Gemini Key",
                        icon = Icons.rounded.AutoAwesome,
                        isLoading = state.isTestingGemini,
                        onClick = { onTestGemini(geminiInput) },
                        modifier = Modifier.weight(1f)
                    )
                    MiniActionButton(
                        text = "Save Key",
                        icon = Icons.rounded.Save,
                        isLoading = false,
                        onClick = { onSaveCredentials(geminiInput, githubInput) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Animated Gemini Test Result Badge
                AnimatedVisibility(
                    visible = state.geminiTestResult != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    state.geminiTestResult?.let {
                        Spacer(Modifier.height(8.dp))
                        CredentialStatusBadge(result = it)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = Color.White.copy(alpha = 0.08f))

                // GitHub Personal Access Token
                Text("GitHub Personal Access Token (PAT)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = githubInput,
                    onValueChange = { githubInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("ghp_... or github_pat_...", color = VortexPalette.TextMuted, fontSize = 13.sp) },
                    singleLine = true,
                    visualTransformation = if (showGitHubToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGitHubToken = !showGitHubToken }) {
                            Icon(
                                if (showGitHubToken) Icons.rounded.VisibilityOff else Icons.rounded.Visibility,
                                contentDescription = if (showGitHubToken) "Hide token" else "Show token",
                                tint = VortexPalette.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        focusedBorderColor = accents.secondary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedContainerColor = Color(0x66080D1A),
                        unfocusedContainerColor = Color(0x44080D1A)
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniActionButton(
                        text = "Test GitHub PAT",
                        icon = Icons.rounded.Shield,
                        isLoading = state.isTestingGitHub,
                        onClick = { onTestGitHub(githubInput) },
                        modifier = Modifier.weight(1f)
                    )
                    MiniActionButton(
                        text = "Save PAT",
                        icon = Icons.rounded.Save,
                        isLoading = false,
                        onClick = { onSaveCredentials(geminiInput, githubInput) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Animated GitHub Test Result Badge
                AnimatedVisibility(
                    visible = state.githubTestResult != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    state.githubTestResult?.let {
                        Spacer(Modifier.height(8.dp))
                        CredentialStatusBadge(result = it)
                    }
                }
            }
        }

        // ========================================== //
        // 3. AI MODEL PRIORITY ORDER & FALLBACK CARD
        // ========================================== //
        item(key = "card_model_priority_order") {
            GlassCard(highlighted = false) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.rounded.AutoAwesome, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI Model Priority Order", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = VortexPalette.TextPrimary)
                    }
                    IconButton(onClick = onResetModelOrder, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.rounded.Refresh, contentDescription = "Reset default order", tint = VortexPalette.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    "Models are queried in sequence. If a 429 quota or 503 outage occurs, Vortex automatically skips to the next priority model.",
                    fontSize = 12.sp,
                    color = VortexPalette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.modelPriorityOrder.forEachIndexed { index, modelName ->
                        val isActive = modelName == state.activeModel
                        ModelPriorityRow(
                            index = index + 1,
                            modelName = modelName,
                            isActive = isActive,
                            isFirst = index == 0,
                            isLast = index == state.modelPriorityOrder.lastIndex,
                            onSelectActive = { onSelectActiveModel(modelName) },
                            onMoveUp = { onMoveModelUp(modelName) },
                            onMoveDown = { onMoveModelDown(modelName) }
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.08f))

                // Toggle switches
                SettingsToggleRow(
                    icon = Icons.rounded.Speed,
                    title = "AI Auto-Fallback",
                    subtitle = "Skip immediately to next model on HTTP 429/503 quota errors",
                    checked = state.fallbackEnabled,
                    onCheckedChange = { onToggleFallback() }
                )
                Spacer(Modifier.height(8.dp))
                SettingsToggleRow(
                    icon = Icons.rounded.Check,
                    title = "AI Remote Auto-Fix",
                    subtitle = "Inspect and correct GitHub workflow errors automatically",
                    checked = state.autoFixEnabled,
                    onCheckedChange = { onToggleAutoFix() }
                )
            }
        }

        // ========================================== //
        // 4. SFX & AUDIO HAPTICS CARD
        // ========================================== //
        item(key = "card_audio_haptics") {
            GlassCard(highlighted = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (state.sfxEnabled) Icons.rounded.VolumeUp else Icons.rounded.VolumeOff, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Haptics & Sound Effects", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = VortexPalette.TextPrimary)
                }
                Text(
                    "Soft physical feedback on buttons, tabs, build starts, and completions.",
                    fontSize = 12.sp,
                    color = VortexPalette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )

                SettingsToggleRow(
                    icon = Icons.rounded.GraphicEq,
                    title = "Enable Sound & Haptics",
                    subtitle = "Play soft tactile feedback on interactions",
                    checked = state.sfxEnabled,
                    onCheckedChange = { onToggleSfx() }
                )

                if (state.sfxEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniActionButton(
                            text = "Test Tap SFX",
                            icon = Icons.rounded.PlayArrow,
                            isLoading = false,
                            onClick = { onTestSfxType(SfxType.BUTTON_TAP) },
                            modifier = Modifier.weight(1f)
                        )
                        MiniActionButton(
                            text = "Test Success SFX",
                            icon = Icons.rounded.Check,
                            isLoading = false,
                            onClick = { onTestSfxType(SfxType.BUILD_SUCCESS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // ========================================== //
        // 5. TIMEOUT PROFILES CARD
        // ========================================== //
        item(key = "card_timeouts") {
            GlassCard(highlighted = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.rounded.Timer, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Network Timeout Configuration", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = VortexPalette.TextPrimary)
                }
                Spacer(Modifier.height(10.dp))

                TimeoutMode.entries.forEach { mode ->
                    val isSelected = state.timeoutMode == mode
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTimeout(mode) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) accents.primary.copy(alpha = 0.14f) else Color(0x330C1224),
                        border = BorderStroke(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.08f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(mode.label, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, color = if (isSelected) Color.White else VortexPalette.TextSecondary)
                            if (isSelected) {
                                Icon(Icons.rounded.CheckCircle, contentDescription = null, tint = accents.primary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerCard(
    modifier: Modifier = Modifier,
    title: String,
    hexValue: String,
    onHexChange: (String) -> Unit,
    onSwatchSelect: (String) -> Unit,
    onCopy: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val resolvedColor = parseHexColor(hexValue, accents.primary)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF090E1A))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = VortexPalette.TextSecondary)
            IconButton(onClick = onCopy, modifier = Modifier.size(22.dp)) {
                Icon(Icons.rounded.ContentCopy, contentDescription = "Copy Hex", tint = VortexPalette.TextMuted, modifier = Modifier.size(13.dp))
            }
        }

        Spacer(Modifier.height(6.dp))

        // Color Preview Chip + Hex Input
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(resolvedColor)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                value = hexValue,
                onValueChange = { if (it.length <= 9) onHexChange(it) },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accents.primary,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                    focusedContainerColor = Color(0x66080D1A),
                    unfocusedContainerColor = Color(0x44080D1A)
                ),
                shape = RoundedCornerShape(8.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        // Circular Swatches
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            VortexDefaults.quickHexSwatches.take(8).forEach { swatchHex ->
                val swatchColor = parseHexColor(swatchHex, Color.Gray)
                val isSelected = hexValue.equals(swatchHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.2f), CircleShape)
                        .clickable { onSwatchSelect(swatchHex) }
                )
            }
        }
    }
}

@Composable
private fun PresetPill(
    preset: PresetTheme,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val start = parseHexColor(preset.primaryHex, Color.Cyan)
    val end = parseHexColor(preset.secondaryHex, Color.Magenta)
    val brush = remember(start, end) { Brush.horizontalGradient(listOf(start, end)) }

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) Color(0x33FFFFFF) else Color(0x1AFFFFFF),
        border = BorderStroke(1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(brush)
            )
            Text(
                text = preset.name,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) Color.White else VortexPalette.TextSecondary
            )
        }
    }
}

@Composable
private fun CredentialStatusBadge(result: CredentialTestResult) {
    val bgColor = if (result.success) Color(0x2210B981) else Color(0x26EF4444)
    val borderColor = if (result.success) Color(0xFF10B981) else Color(0xFFEF4444)
    val icon = if (result.success) Icons.rounded.CheckCircle else Icons.rounded.ErrorOutline
    val textColor = if (result.success) Color(0xFF34D399) else Color(0xFFF87171)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(16.dp))
            Column {
                Text(result.message, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = textColor)
                if (result.latencyMs > 0) {
                    Text("Latency: ${result.latencyMs}ms", fontSize = 10.sp, color = textColor.copy(alpha = 0.8f))
                }
            }
        }
    }
}

@Composable
private fun ModelPriorityRow(
    index: Int,
    modelName: String,
    isActive: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    onSelectActive: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(10.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onSelectActive),
        shape = shape,
        color = if (isActive) accents.primary.copy(alpha = 0.14f) else Color(0x33090F1E),
        border = BorderStroke(1.dp, if (isActive) accents.primary.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = "#$index",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (isActive) accents.primary else VortexPalette.TextMuted,
                    modifier = Modifier.width(28.dp)
                )
                Text(
                    text = modelName,
                    fontSize = 12.5.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) Color.White else VortexPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isActive) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = accents.primary.copy(alpha = 0.2f),
                        border = BorderStroke(0.5.dp, accents.primary)
                    ) {
                        Text(
                            "ACTIVE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = accents.primary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = !isFirst,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.rounded.ArrowUpward,
                        contentDescription = "Move Up",
                        tint = if (isFirst) VortexPalette.TextMuted.copy(alpha = 0.25f) else VortexPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = !isLast,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.rounded.ArrowDownward,
                        contentDescription = "Move Down",
                        tint = if (isLast) VortexPalette.TextMuted.copy(alpha = 0.25f) else VortexPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accents = LocalVortexAccents.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accents.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = VortexPalette.TextPrimary)
                Text(subtitle, fontSize = 11.sp, color = VortexPalette.TextSecondary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accents.primary,
                uncheckedTrackColor = Color(0xFF1E283E),
                uncheckedThumbColor = VortexPalette.TextMuted
            )
        )
    }
}

@Composable
private fun MiniActionButton(
    text: String,
    icon: ImageVector,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = !isLoading, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = Color(0x2E1E2C4D),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = accents.primary)
            } else {
                Icon(icon, contentDescription = null, tint = accents.primary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}
