package com.vortexstudio.ai.ui.screens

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
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

    var leftHexDraft by remember { mutableStateOf(state.gradientTheme.primaryHex) }
    var rightHexDraft by remember { mutableStateOf(state.gradientTheme.secondaryHex) }

    LaunchedEffect(state.gradientTheme.primaryHex, state.gradientTheme.secondaryHex) {
        leftHexDraft = state.gradientTheme.primaryHex
        rightHexDraft = state.gradientTheme.secondaryHex
    }

    val leftColor = remember(leftHexDraft) {
        parseHexColor(leftHexDraft, Color(0xFF00D4FF))
    }
    val rightColor = remember(rightHexDraft) {
        parseHexColor(rightHexDraft, Color(0xFF9D4EDD))
    }
    val previewBrush = remember(leftColor, rightColor) {
        Brush.horizontalGradient(listOf(leftColor, rightColor))
    }

    var geminiKeyDraft by remember { mutableStateOf(state.geminiApiKey) }
    var githubTokenDraft by remember { mutableStateOf(state.githubToken) }
    var githubOwnerDraft by remember { mutableStateOf(state.githubOwner) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showGitHubToken by remember { mutableStateOf(false) }

    LaunchedEffect(state.githubOwner) {
        if (githubOwnerDraft.isBlank() && state.githubOwner.isNotBlank()) {
            githubOwnerDraft = state.githubOwner
        }
    }

    val orderedModels = remember(state.modelPriorityOrder) {
        VortexDefaults.sanitizeModelOrder(state.modelPriorityOrder)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "gradient_theme_card") {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Gradient Accent Theme",
                            color = VortexPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        )
                    }
                    Text(
                        text = "GLOBAL",
                        color = accents.secondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Gradient Preview (Left to Right)",
                    color = VortexPalette.TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = leftColor,
                            spotColor = rightColor
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(previewBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (VortexDefaults.isValidHex(leftHexDraft)) VortexDefaults.normalizeHex(leftHexDraft) else "INVALID",
                            color = Color(0xFF050812),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "LIVE PREVIEW",
                            color = Color(0xFF050812).copy(alpha = 0.85f),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (VortexDefaults.isValidHex(rightHexDraft)) VortexDefaults.normalizeHex(rightHexDraft) else "INVALID",
                            color = Color(0xFF050812),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ColorEditorSubCard(
                        title = "Left Glow",
                        subtitle = "Start Color",
                        hexValue = leftHexDraft,
                        parsedColor = leftColor,
                        modifier = Modifier.weight(1f),
                        onHexChange = { leftHexDraft = it.uppercase().take(7) },
                        onSelectSwatch = { leftHexDraft = it },
                        onCopy = {
                            clipboard.setText(AnnotatedString(leftHexDraft))
                            onNotify("Copied Left Glow: $leftHexDraft")
                        }
                    )
                    ColorEditorSubCard(
                        title = "Right Glow",
                        subtitle = "End Color",
                        hexValue = rightHexDraft,
                        parsedColor = rightColor,
                        modifier = Modifier.weight(1f),
                        onHexChange = { rightHexDraft = it.uppercase().take(7) },
                        onSelectSwatch = { rightHexDraft = it },
                        onCopy = {
                            clipboard.setText(AnnotatedString(rightHexDraft))
                            onNotify("Copied Right Glow: $rightHexDraft")
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Quick Presets",
                    color = VortexPalette.TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VortexDefaults.presetThemes.forEach { preset ->
                        val isSelected = leftHexDraft.equals(preset.primaryHex, ignoreCase = true) &&
                            rightHexDraft.equals(preset.secondaryHex, ignoreCase = true)
                        PresetThemePill(
                            preset = preset,
                            selected = isSelected,
                            onClick = {
                                leftHexDraft = preset.primaryHex
                                rightHexDraft = preset.secondaryHex
                            }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                val bothValid = VortexDefaults.isValidHex(leftHexDraft) && VortexDefaults.isValidHex(rightHexDraft)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .shadow(
                            elevation = if (bothValid) 12.dp else 0.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = leftColor,
                            spotColor = rightColor
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (bothValid) previewBrush else Brush.horizontalGradient(
                                listOf(Color(0xFF283046), Color(0xFF21283B))
                            )
                        )
                        .border(
                            1.dp,
                            Color.White.copy(alpha = if (bothValid) 0.30f else 0.08f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(enabled = bothValid) {
                            onApplyGradientTheme(leftHexDraft, rightHexDraft)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color(0xFF050812),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Apply Gradient Theme",
                            color = Color(0xFF050812),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        item(key = "model_priority_card") {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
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
                            text = "AI Model Priority Order",
                            color = VortexPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, VortexPalette.GlassBorderSubtle),
                        modifier = Modifier.clickable { onResetModelOrder() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reset order",
                                tint = accents.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Reset",
                                color = accents.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Reorder fallback queue with arrows or tap any model to set it active. Synced with Build screen.",
                    color = VortexPalette.TextMuted,
                    fontSize = 11.5.sp
                )
                Spacer(Modifier.height(10.dp))

                orderedModels.forEachIndexed { index, model ->
                    val isActive = model == state.activeModel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isActive) accents.primary.copy(alpha = 0.14f) else Color(0x660B1224)
                            )
                            .border(
                                1.dp,
                                if (isActive) accents.primary.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.09f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectActiveModel(model) }
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isActive) accents.gradientBrush else Brush.linearGradient(listOf(Color(0xFF1F2840), Color(0xFF182035)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = if (isActive) Color(0xFF050812) else VortexPalette.TextSecondary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = model,
                                color = if (isActive) accents.primary else VortexPalette.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isActive) {
                                Text(
                                    text = "ACTIVE",
                                    color = accents.primary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = { onMoveModelOrder(index, index - 1) },
                            enabled = index > 0,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                tint = if (index > 0) VortexPalette.TextPrimary else VortexPalette.TextMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveModelOrder(index, index + 1) },
                            enabled = index < orderedModels.lastIndex,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move down",
                                tint = if (index < orderedModels.lastIndex) VortexPalette.TextPrimary else VortexPalette.TextMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "engine_behavior_card") {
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
                        text = "Engine Behavior",
                        color = VortexPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                Spacer(Modifier.height(10.dp))

                SettingsSwitchRow(
                    title = "Auto-Fallback (429 / 503 Skip)",
                    subtitle = "Automatically advance down the priority list on rate limit or overload",
                    checked = state.fallbackEnabled,
                    onCheckedChange = { onToggleFallback() }
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 6.dp))
                SettingsSwitchRow(
                    title = "Auto-Fix CI Repair",
                    subtitle = "Prepare repair prompts from failing GitHub Actions logs",
                    checked = state.autoFixEnabled,
                    onCheckedChange = { onToggleAutoFix() }
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = "Request Timeout",
                    color = VortexPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeoutMode.entries.forEach { mode ->
                        val selected = state.timeoutMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectTimeoutMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accents.primary.copy(alpha = 0.16f) else Color(0x660B1224),
                            border = BorderStroke(
                                1.dp,
                                if (selected) accents.primary else Color.White.copy(alpha = 0.12f)
                            )
                        ) {
                            Text(
                                text = mode.shortLabel,
                                color = if (selected) accents.primary else VortexPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "credentials_card") {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "API Credentials",
                        color = VortexPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = geminiKeyDraft,
                    onValueChange = { geminiKeyDraft = it },
                    label = { Text("Gemini API Key") },
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                            Icon(
                                imageVector = if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = settingsFieldColors(accents.primary)
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TestResultBadge(result = state.geminiTestResult)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accents.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accents.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable(enabled = !state.isTestingGemini) {
                            onTestGemini(geminiKeyDraft)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isTestingGemini) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = accents.primary
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = "Test Gemini",
                                color = accents.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = githubTokenDraft,
                    onValueChange = { githubTokenDraft = it },
                    label = { Text("GitHub Personal Access Token") },
                    singleLine = true,
                    visualTransformation = if (showGitHubToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGitHubToken = !showGitHubToken }) {
                            Icon(
                                imageVector = if (showGitHubToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = settingsFieldColors(accents.primary)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = githubOwnerDraft,
                    onValueChange = { githubOwnerDraft = it },
                    label = { Text("GitHub Owner / Username") },
                    placeholder = { Text("auto-detected on test") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = settingsFieldColors(accents.primary)
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TestResultBadge(result = state.githubTestResult)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accents.secondary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accents.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable(enabled = !state.isTestingGitHub) {
                            onTestGitHub(githubTokenDraft)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isTestingGitHub) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = accents.secondary
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = "Test GitHub",
                                color = accents.secondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accents.gradientBrush)
                        .clickable { onSaveCredentials(geminiKeyDraft, githubTokenDraft, githubOwnerDraft) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            tint = Color(0xFF050812),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Save Credentials",
                            color = Color(0xFF050812),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }
        }

        item(key = "audio_card") {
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
                        text = "Haptics & UI Sound",
                        color = VortexPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                SettingsSwitchRow(
                    title = "Interactive SFX & Haptics",
                    subtitle = "Subtle tactile feedback on taps, switches & build alerts",
                    checked = state.sfxEnabled,
                    onCheckedChange = { onToggleSfx() }
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x660B1224),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.clickable { onPreviewSfx(SfxType.BUTTON_TAP) }
                    ) {
                        Text(
                            text = "Preview Tap",
                            color = VortexPalette.TextPrimary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x660B1224),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.clickable { onPreviewSfx(SfxType.BUILD_SUCCESS) }
                    ) {
                        Text(
                            text = "Preview Success",
                            color = VortexPalette.TextPrimary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorEditorSubCard(
    title: String,
    subtitle: String,
    hexValue: String,
    parsedColor: Color,
    modifier: Modifier = Modifier,
    onHexChange: (String) -> Unit,
    onSelectSwatch: (String) -> Unit,
    onCopy: () -> Unit
) {
    val isValid = VortexDefaults.isValidHex(hexValue)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x880C1326))
            .border(
                width = 1.dp,
                color = if (isValid) parsedColor.copy(alpha = 0.55f) else VortexPalette.LogErr,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(parsedColor)
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = title,
                        color = VortexPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                    Text(
                        text = subtitle,
                        color = VortexPalette.TextMuted,
                        fontSize = 9.5.sp,
                        maxLines = 1
                    )
                }
            }
            IconButton(onClick = onCopy, modifier = Modifier.size(26.dp)) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy hex",
                    tint = VortexPalette.TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VortexDefaults.swatchPalette.forEach { swatchHex ->
                val swatchColor = remember(swatchHex) { parseHexColor(swatchHex, parsedColor) }
                val selected = hexValue.equals(swatchHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable { onSelectSwatch(swatchHex) }
                )
            }
        }

        OutlinedTextField(
            value = hexValue,
            onValueChange = onHexChange,
            singleLine = true,
            isError = !isValid,
            placeholder = { Text("#RRGGBB", fontSize = 11.5.sp) },
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = VortexPalette.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth(),
            colors = settingsFieldColors(parsedColor)
        )
    }
}

@Composable
private fun PresetThemePill(
    preset: PresetTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val pColor = remember(preset.primaryHex) { parseHexColor(preset.primaryHex, Color(0xFF00D4FF)) }
    val sColor = remember(preset.secondaryHex) { parseHexColor(preset.secondaryHex, Color(0xFF9D4EDD)) }
    val brush = remember(pColor, sColor) { Brush.horizontalGradient(listOf(pColor, sColor)) }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) Color(0xCC18233E) else Color(0x770C1326),
        border = if (selected) BorderStroke(1.2.dp, brush) else BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(brush)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = preset.name,
                color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accents = LocalVortexAccents.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                color = VortexPalette.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Text(
                text = subtitle,
                color = VortexPalette.TextMuted,
                fontSize = 11.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF050812),
                checkedTrackColor = accents.primary,
                uncheckedThumbColor = VortexPalette.TextSecondary,
                uncheckedTrackColor = Color(0xFF1F2840)
            )
        )
    }
}

@Composable
private fun TestResultBadge(result: CredentialTestResult?) {
    if (result == null) {
        Spacer(Modifier.width(4.dp))
        return
    }
    val tint = if (result.ok) VortexPalette.LogOk else VortexPalette.LogErr
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
        Icon(
            imageVector = if (result.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = result.message,
            color = tint,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun settingsFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
    errorBorderColor = VortexPalette.LogErr,
    focusedTextColor = VortexPalette.TextPrimary,
    unfocusedTextColor = VortexPalette.TextPrimary,
    focusedContainerColor = Color(0x880B1224),
    unfocusedContainerColor = Color(0x660B1224),
    cursorColor = accent,
    focusedLabelColor = accent,
    unfocusedLabelColor = VortexPalette.TextSecondary,
    focusedPlaceholderColor = VortexPalette.TextMuted,
    unfocusedPlaceholderColor = VortexPalette.TextMuted
)
