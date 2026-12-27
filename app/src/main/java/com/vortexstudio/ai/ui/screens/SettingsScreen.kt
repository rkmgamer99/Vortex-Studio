package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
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

    // Local state for dual gradient editing
    var leftHexInput by remember { mutableStateOf(state.gradientTheme.primaryHex) }
    var rightHexInput by remember { mutableStateOf(state.gradientTheme.secondaryHex) }

    // Credentials edit state
    var geminiKeyInput by remember { mutableStateOf(state.geminiApiKey) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var gitHubTokenInput by remember { mutableStateOf(state.githubToken) }
    var showGitHubToken by remember { mutableStateOf(false) }
    var gitHubOwnerInput by remember { mutableStateOf(state.githubOwner) }

    LaunchedEffect(state.gradientTheme) {
        leftHexInput = state.gradientTheme.primaryHex
        rightHexInput = state.gradientTheme.secondaryHex
    }

    LaunchedEffect(state.geminiApiKey, state.githubToken, state.githubOwner) {
        geminiKeyInput = state.geminiApiKey
        gitHubTokenInput = state.githubToken
        gitHubOwnerInput = state.githubOwner
    }

    val liveLeftColor = parseHexColor(leftHexInput, accents.primary)
    val liveRightColor = parseHexColor(rightHexInput, accents.secondary)
    val livePreviewBrush = remember(liveLeftColor, liveRightColor) {
        Brush.horizontalGradient(listOf(liveLeftColor, liveRightColor))
    }

    val colorPresets = remember {
        listOf(
            "#00D4FF", "#9D4EDD", "#10B981", "#06B6D4", "#F59E0B",
            "#EF4444", "#EC4899", "#8B5CF6", "#3B82F6", "#14B8A6"
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. DUAL LEFT/RIGHT GRADIENT ACCENT THEME CARD
        item(key = "gradient_theme_card") {
            GlassCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.rounded.Palette, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gradient Accent Theme", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Spacer(Modifier.height(12.dp))

                Text("Gradient Preview (Left to Right)", fontSize = 12.sp, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(livePreviewBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                )

                Spacer(Modifier.height(14.dp))

                // Side-by-side color cards: Left Glow & Right Glow
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left Glow Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x3310182E))
                            .border(1.dp, liveLeftColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Left Glow", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(leftHexInput))
                                        onNotify("Copied left hex")
                                    },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(Icons.rounded.ContentCopy, contentDescription = "Copy Hex", tint = VortexPalette.TextSecondary, modifier = Modifier.size(14.dp))
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            OutlinedTextField(
                                value = leftHexInput,
                                onValueChange = { leftHexInput = it.take(9) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = liveLeftColor,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp)
                            )

                            Spacer(Modifier.height(8.dp))

                            // Preset swatches for left
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                colorPresets.take(5).forEach { hex ->
                                    val c = parseHexColor(hex, Color.Cyan)
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                            .clickable { leftHexInput = hex }
                                    )
                                }
                            }
                        }
                    }

                    // Right Glow Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x3310182E))
                            .border(1.dp, liveRightColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Right Glow", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(rightHexInput))
                                        onNotify("Copied right hex")
                                    },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(Icons.rounded.ContentCopy, contentDescription = "Copy Hex", tint = VortexPalette.TextSecondary, modifier = Modifier.size(14.dp))
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            OutlinedTextField(
                                value = rightHexInput,
                                onValueChange = { rightHexInput = it.take(9) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = liveRightColor,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp)
                            )

                            Spacer(Modifier.height(8.dp))

                            // Preset swatches for right
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                colorPresets.takeLast(5).forEach { hex ->
                                    val c = parseHexColor(hex, Color.Magenta)
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                            .clickable { rightHexInput = hex }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text("Quick Presets", fontSize = 12.sp, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VortexDefaults.presetThemes.forEach { preset ->
                        GlassPillButton(
                            text = preset.name,
                            selected = leftHexInput.equals(preset.primaryHex, ignoreCase = true) && rightHexInput.equals(preset.secondaryHex, ignoreCase = true),
                            onClick = {
                                leftHexInput = preset.primaryHex
                                rightHexInput = preset.secondaryHex
                                onApplyGradientTheme(preset.primaryHex, preset.secondaryHex)
                            }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                VortexGradientButton(
                    text = "Apply Gradient Theme",
                    onClick = {
                        onApplyGradientTheme(leftHexInput, rightHexInput)
                    },
                    icon = Icons.rounded.Palette
                )
            }
        }

        // 2. AI MODEL PRIORITY ORDER & SELECTOR + AUTO-FALLBACK CARD
        item(key = "model_priority_card") {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.rounded.Memory, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI Model Priority Ranking", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    IconButton(
                        onClick = onResetModelOrder,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.rounded.Refresh, contentDescription = "Reset Order", tint = accents.primary, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Auto-Fallback cascades down this exact order if a model returns 429 / 503:", fontSize = 11.5.sp, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(12.dp))

                state.modelPriorityOrder.forEachIndexed { index, modelName ->
                    val isActive = modelName == state.activeModel
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isActive) accents.primary.copy(alpha = 0.18f) else Color(0x2B151F33))
                            .border(
                                1.dp,
                                if (isActive) accents.primary.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectActiveModel(modelName) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "#${index + 1}",
                                    color = if (isActive) accents.primary else VortexPalette.TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = modelName,
                                    color = if (isActive) Color.White else Color(0xFFCBD5E1),
                                    fontSize = 13.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (index > 0) onMoveModelOrder(index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.rounded.ArrowUpward, contentDescription = "Move Up", tint = if (index > 0) Color.White else Color(0xFF475569), modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { if (index < state.modelPriorityOrder.lastIndex) onMoveModelOrder(index, index + 1) },
                                    enabled = index < state.modelPriorityOrder.lastIndex,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.rounded.ArrowDownward, contentDescription = "Move Down", tint = if (index < state.modelPriorityOrder.lastIndex) Color.White else Color(0xFF475569), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto-Fallback Toggle", fontSize = 13.sp, color = Color.White)
                    Switch(
                        checked = state.fallbackEnabled,
                        onCheckedChange = { onToggleFallback() },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accents.primary)
                    )
                }
            }
        }

        // 3. RELIABLE API KEY & GITHUB TOKEN HANDLING CARD
        item(key = "credentials_card") {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.rounded.Key, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("API Credentials & Token Management", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Spacer(Modifier.height(12.dp))

                // Gemini API Key Input
                OutlinedTextField(
                    value = geminiKeyInput,
                    onValueChange = { geminiKeyInput = it },
                    label = { Text("Gemini API Key (Generative Language)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                            Icon(
                                imageVector = if (showGeminiKey) Icons.rounded.VisibilityOff else Icons.rounded.Visibility,
                                contentDescription = "Toggle Visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(Modifier.height(8.dp))

                // Test Gemini Button + Status Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    GlassPillButton(
                        text = if (state.isTestingGemini) "Testing..." else "Test Gemini",
                        selected = false,
                        onClick = { onTestGemini(geminiKeyInput.trim()) }
                    )
                    StatusBadge(result = state.geminiTestResult, isLoading = state.isTestingGemini)
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(14.dp))

                // GitHub Token Input
                OutlinedTextField(
                    value = gitHubTokenInput,
                    onValueChange = { gitHubTokenInput = it },
                    label = { Text("GitHub Personal Access Token (repo, workflow)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (showGitHubToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGitHubToken = !showGitHubToken }) {
                            Icon(
                                imageVector = if (showGitHubToken) Icons.rounded.VisibilityOff else Icons.rounded.Visibility,
                                contentDescription = "Toggle Visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(Modifier.height(8.dp))

                // GitHub Owner Input
                OutlinedTextField(
                    value = gitHubOwnerInput,
                    onValueChange = { gitHubOwnerInput = it },
                    label = { Text("GitHub Owner / Username") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(Modifier.height(8.dp))

                // Test GitHub Button + Status Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    GlassPillButton(
                        text = if (state.isTestingGitHub) "Testing..." else "Test GitHub",
                        selected = false,
                        onClick = { onTestGitHub(gitHubTokenInput.trim()) }
                    )
                    StatusBadge(result = state.githubTestResult, isLoading = state.isTestingGitHub)
                }

                Spacer(Modifier.height(16.dp))

                VortexGradientButton(
                    text = "Save Credentials (Auto-Trim)",
                    onClick = {
                        onSaveCredentials(geminiKeyInput.trim(), gitHubTokenInput.trim(), gitHubOwnerInput.trim())
                    },
                    icon = Icons.rounded.Save
                )
            }
        }

        // 4. TIMEOUT & SFX PREFERENCES
        item(key = "preferences_card") {
            GlassCard {
                Text("Engine Timing & SFX", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.rounded.Speed, contentDescription = null, tint = accents.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Timeout Strategy", fontSize = 13.sp, color = Color.White)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TimeoutMode.entries.forEach { mode ->
                            GlassPillButton(
                                text = mode.name.take(4),
                                selected = state.timeoutMode == mode,
                                onClick = { onSelectTimeoutMode(mode) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.rounded.GraphicEq, contentDescription = null, tint = accents.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sound Effects & Haptics", fontSize = 13.sp, color = Color.White)
                    }
                    Switch(
                        checked = state.sfxEnabled,
                        onCheckedChange = { onToggleSfx() },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accents.secondary)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(result: CredentialTestResult?, isLoading: Boolean) {
    if (isLoading) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF00D4FF))
        return
    }
    if (result == null) return

    val bgColor = if (result.ok) Color(0x2E10B981) else Color(0x2EEF4444)
    val textColor = if (result.ok) Color(0xFF34D399) else Color(0xFFF87171)
    val icon = if (result.ok) Icons.rounded.CheckCircle else Icons.rounded.ErrorOutline

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, textColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (result.ok) "Valid (${result.latencyMs}ms)" else result.message.take(28),
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
