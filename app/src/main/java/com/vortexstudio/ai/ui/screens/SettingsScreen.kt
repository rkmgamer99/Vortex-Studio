package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.vortexstudio.ai.model.GradientPreset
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
    onToggleSfx: () -> Unit,
    onPlaySfx: (SfxType) -> Unit = {},
    onSaveCredentials: (String, String, String) -> Unit,
    onTestGemini: (String) -> Unit,
    onTestGitHub: (String, String) -> Unit
) {
    val accents = LocalVortexAccents.current
    val clipboard = LocalClipboardManager.current

    var leftHexInput by remember { mutableStateOf(state.gradientTheme.primaryHex) }
    var rightHexInput by remember { mutableStateOf(state.gradientTheme.secondaryHex) }

    LaunchedEffect(state.gradientTheme.primaryHex, state.gradientTheme.secondaryHex) {
        leftHexInput = state.gradientTheme.primaryHex
        rightHexInput = state.gradientTheme.secondaryHex
    }

    var geminiKeyInput by remember { mutableStateOf(state.geminiApiKey) }
    var githubTokenInput by remember { mutableStateOf(state.githubToken) }
    var githubOwnerInput by remember { mutableStateOf(state.githubOwner) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showGithubToken by remember { mutableStateOf(false) }

    val leftColorTarget = remember(leftHexInput) {
        parseHexColor(leftHexInput, accents.primary)
    }
    val rightColorTarget = remember(rightHexInput) {
        parseHexColor(rightHexInput, accents.secondary)
    }
    val previewLeft by animateColorAsState(
        targetValue = leftColorTarget,
        animationSpec = tween(360),
        label = "preview_left"
    )
    val previewRight by animateColorAsState(
        targetValue = rightColorTarget,
        animationSpec = tween(360),
        label = "preview_right"
    )
    val previewBrush = remember(previewLeft, previewRight) {
        Brush.horizontalGradient(listOf(previewLeft, previewRight))
    }
    val isLeftValid = VortexDefaults.isValidHex(leftHexInput)
    val isRightValid = VortexDefaults.isValidHex(rightHexInput)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(highlighted = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accents.softGlowBrush)
                            .border(1.dp, accents.borderBrush, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "NEON GRADIENT THEME",
                            color = VortexPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Dual left/right glow animated app-wide",
                            color = VortexPalette.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gradient Preview (Left to Right)",
                        color = VortexPalette.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${VortexDefaults.normalizeHex(leftHexInput, state.gradientTheme.primaryHex)} → ${VortexDefaults.normalizeHex(rightHexInput, state.gradientTheme.secondaryHex)}",
                        color = VortexPalette.TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(previewBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GradientGlowEditorCard(
                        title = "Left Glow",
                        subtitle = "Start Color",
                        hexInput = leftHexInput,
                        resolvedColor = previewLeft,
                        isValid = isLeftValid,
                        onHexChange = { leftHexInput = it.uppercase().take(7) },
                        onSelectSwatch = { hex ->
                            onPlaySfx(SfxType.BUTTON_TAP)
                            leftHexInput = hex
                        },
                        onCopyHex = {
                            val clean = VortexDefaults.normalizeHex(leftHexInput, state.gradientTheme.primaryHex)
                            clipboard.setText(AnnotatedString(clean))
                            onPlaySfx(SfxType.BUTTON_TAP)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GradientGlowEditorCard(
                        title = "Right Glow",
                        subtitle = "End Color",
                        hexInput = rightHexInput,
                        resolvedColor = previewRight,
                        isValid = isRightValid,
                        onHexChange = { rightHexInput = it.uppercase().take(7) },
                        onSelectSwatch = { hex ->
                            onPlaySfx(SfxType.BUTTON_TAP)
                            rightHexInput = hex
                        },
                        onCopyHex = {
                            val clean = VortexDefaults.normalizeHex(rightHexInput, state.gradientTheme.secondaryHex)
                            clipboard.setText(AnnotatedString(clean))
                            onPlaySfx(SfxType.BUTTON_TAP)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "QUICK PRESETS",
                    color = VortexPalette.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VortexDefaults.gradientPresets.forEach { preset ->
                        val isActive =
                            VortexDefaults.normalizeHex(leftHexInput, "") == preset.primaryHex &&
                                VortexDefaults.normalizeHex(rightHexInput, "") == preset.secondaryHex
                        GradientPresetPill(
                            preset = preset,
                            selected = isActive,
                            onClick = {
                                onPlaySfx(SfxType.BUTTON_TAP)
                                leftHexInput = preset.primaryHex
                                rightHexInput = preset.secondaryHex
                            }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                VortexGradientButton(
                    text = "Apply Gradient Theme",
                    icon = Icons.Rounded.Palette,
                    enabled = isLeftValid && isRightValid,
                    onClick = {
                        onApplyGradientTheme(
                            VortexDefaults.normalizeHex(leftHexInput, VortexDefaults.DEFAULT_LEFT_HEX),
                            VortexDefaults.normalizeHex(rightHexInput, VortexDefaults.DEFAULT_RIGHT_HEX)
                        )
                    }
                )
            }
        }

        item {
            GlassCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accents.softGlowBrush)
                            .border(1.dp, accents.borderBrush, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "FEEDBACK & BUILD",
                            color = VortexPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Audio cues, auto-repair & timeout window",
                            color = VortexPalette.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "UI Sound Effects",
                            color = VortexPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Crisp ToneGenerator sounds on taps, tabs & builds",
                            color = VortexPalette.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = state.sfxEnabled,
                        onCheckedChange = { onToggleSfx() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF060A14),
                            checkedTrackColor = accents.primary,
                            uncheckedThumbColor = VortexPalette.TextSecondary,
                            uncheckedTrackColor = Color(0xFF1E2942)
                        )
                    )
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Auto-Fix Build Errors",
                            color = VortexPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Automatically invoke AI repair on CI failure logs",
                            color = VortexPalette.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = state.autoFixEnabled,
                        onCheckedChange = { onToggleAutoFix() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF060A14),
                            checkedTrackColor = accents.primary,
                            uncheckedThumbColor = VortexPalette.TextSecondary,
                            uncheckedTrackColor = Color(0xFF1E2942)
                        )
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "REQUEST TIMEOUT",
                        color = VortexPalette.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeoutMode.entries.forEach { mode ->
                        GlassPillButton(
                            text = mode.label,
                            selected = state.timeoutMode == mode,
                            onClick = { onSelectTimeoutMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accents.softGlowBrush)
                            .border(1.dp, accents.borderBrush, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "API CREDENTIALS",
                            color = VortexPalette.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Stored locally in private SharedPreferences",
                            color = VortexPalette.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = geminiKeyInput,
                    onValueChange = { geminiKeyInput = it },
                    label = { Text("Gemini API Key", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = {
                            onPlaySfx(SfxType.BUTTON_TAP)
                            showGeminiKey = !showGeminiKey
                        }) {
                            Icon(
                                imageVector = if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle Gemini Key",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = VortexPalette.TextMuted,
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        cursorColor = accents.primary
                    )
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPillButton(
                        text = if (state.isTestingGemini) "Testing..." else "Test Gemini",
                        enabled = !state.isTestingGemini,
                        onClick = { onTestGemini(geminiKeyInput) }
                    )
                    if (state.isTestingGemini) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = accents.primary
                        )
                    }
                }
                TestResultBanner(result = state.geminiTestResult)

                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = githubTokenInput,
                    onValueChange = { githubTokenInput = it },
                    label = { Text("GitHub Token", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (showGithubToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = {
                            onPlaySfx(SfxType.BUTTON_TAP)
                            showGithubToken = !showGithubToken
                        }) {
                            Icon(
                                imageVector = if (showGithubToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle GitHub Token",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = VortexPalette.TextMuted,
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        cursorColor = accents.primary
                    )
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = githubOwnerInput,
                    onValueChange = { githubOwnerInput = it },
                    label = { Text("GitHub Owner / Username", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = VortexPalette.TextMuted,
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        cursorColor = accents.primary
                    )
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPillButton(
                        text = if (state.isTestingGitHub) "Testing..." else "Test GitHub",
                        enabled = !state.isTestingGitHub,
                        onClick = { onTestGitHub(githubTokenInput, githubOwnerInput) }
                    )
                    if (state.isTestingGitHub) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = accents.secondary
                        )
                    }
                }
                TestResultBanner(result = state.githubTestResult)

                Spacer(Modifier.height(16.dp))
                VortexGradientButton(
                    text = "Save Credentials",
                    icon = Icons.Rounded.Save,
                    onClick = {
                        onSaveCredentials(geminiKeyInput, githubTokenInput, githubOwnerInput)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradientGlowEditorCard(
    title: String,
    subtitle: String,
    hexInput: String,
    resolvedColor: Color,
    isValid: Boolean,
    onHexChange: (String) -> Unit,
    onSelectSwatch: (String) -> Unit,
    onCopyHex: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val borderColor by animateColorAsState(
        targetValue = if (isValid) resolvedColor.copy(alpha = 0.55f) else VortexPalette.LogErr.copy(alpha = 0.65f),
        animationSpec = tween(260),
        label = "glow_card_border"
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        resolvedColor.copy(alpha = 0.14f),
                        Color(0xC80F172D)
                    )
                )
            )
            .border(1.dp, borderColor, shape)
            .padding(11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = VortexPalette.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = VortexPalette.TextMuted,
                    fontSize = 9.5.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x660B1020))
                    .clickable(onClick = onCopyHex),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy Hex",
                    tint = VortexPalette.TextSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VortexDefaults.swatchHexPalette.forEach { swatchHex ->
                val swatchColor = remember(swatchHex) { parseHexColor(swatchHex, Color.Cyan) }
                val selected = VortexDefaults.normalizeHex(hexInput, "") == swatchHex
                val swatchScale by animateFloatAsState(
                    targetValue = if (selected) 1.14f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "swatch_scale"
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = swatchScale
                            scaleY = swatchScale
                        }
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (selected) 2.dp else 0.7.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                            shape = CircleShape
                        )
                        .clickable { onSelectSwatch(swatchHex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color(0xFF060A14),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = hexInput,
            onValueChange = onHexChange,
            placeholder = { Text("#RRGGBB", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
            singleLine = true,
            isError = !isValid,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = VortexPalette.TextPrimary
            ),
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(resolvedColor)
                        .border(0.6.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = resolvedColor,
                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                errorBorderColor = VortexPalette.LogErr,
                cursorColor = resolvedColor
            )
        )
    }
}

@Composable
private fun GradientPresetPill(
    preset: GradientPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val leftColor = remember(preset.primaryHex) { parseHexColor(preset.primaryHex, Color.Cyan) }
    val rightColor = remember(preset.secondaryHex) { parseHexColor(preset.secondaryHex, Color.Magenta) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "preset_pill_scale"
    )
    val borderBrush = if (selected) {
        Brush.horizontalGradient(listOf(leftColor, rightColor))
    } else {
        Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.10f)))
    }

    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) {
                    Brush.horizontalGradient(listOf(leftColor.copy(alpha = 0.24f), rightColor.copy(alpha = 0.22f)))
                } else {
                    Brush.horizontalGradient(listOf(Color(0x99121B32), Color(0x990D1426)))
                }
            )
            .border(width = if (selected) 1.3.dp else 0.9.dp, brush = borderBrush, shape = RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.horizontalGradient(listOf(leftColor, rightColor)))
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

@Composable
private fun TestResultBanner(result: CredentialTestResult?) {
    AnimatedVisibility(
        visible = result != null,
        enter = fadeIn(tween(200)) + expandVertically(),
        exit = fadeOut(tween(150)) + shrinkVertically()
    ) {
        if (result != null) {
            val tint = if (result.ok) VortexPalette.LogOk else VortexPalette.LogErr
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.12f))
                    .border(0.8.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (result.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${result.message} (${result.latencyMs}ms)",
                    color = VortexPalette.TextPrimary,
                    fontSize = 11.5.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
