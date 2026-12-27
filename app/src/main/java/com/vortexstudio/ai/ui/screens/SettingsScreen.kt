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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.ui.draw.shadow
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
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import com.vortexstudio.ai.ui.theme.normalizeHexString
import com.vortexstudio.ai.ui.theme.parseHexColor

private data class GradientPresetOption(
    val name: String,
    val startHex: String,
    val endHex: String
)

private val GradientPresets = listOf(
    GradientPresetOption("Cyber Cyan", "#00E5FF", "#7C4DFF"),
    GradientPresetOption("Emerald Matrix", "#00F5A0", "#00D9F5"),
    GradientPresetOption("Solar Flare", "#FF8A00", "#FF2E63"),
    GradientPresetOption("Plasma Violet", "#B5179E", "#4CC9F0"),
    GradientPresetOption("Crimson Pulse", "#FF2A5F", "#FF7B00"),
    GradientPresetOption("Arctic Ice", "#72EFDD", "#48BFE3")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: VortexUiState,
    onSaveCredentials: (openRouterKey: String, githubToken: String, githubOwner: String) -> Unit,
    onTestOpenRouter: (String) -> Unit,
    onTestGitHub: (String, String) -> Unit,
    onSelectTimeoutMode: (TimeoutMode) -> Unit,
    onToggleFallback: (Boolean) -> Unit,
    onToggleAutoFix: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onApplyGradientTheme: (startHex: String, endHex: String) -> Unit,
    onPlayTap: () -> Unit = {}
) {
    val accents = LocalVortexAccents.current
    val clipboard = LocalClipboardManager.current

    var openRouterKeyInput by remember { mutableStateOf(state.openRouterApiKey) }
    var showOpenRouterKey by remember { mutableStateOf(false) }
    var githubTokenInput by remember { mutableStateOf(state.githubToken) }
    var showGitHubToken by remember { mutableStateOf(false) }
    var githubOwnerInput by remember { mutableStateOf(state.githubOwner) }

    var leftHexInput by remember { mutableStateOf(state.gradientTheme.startHex) }
    var rightHexInput by remember { mutableStateOf(state.gradientTheme.endHex) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.openRouterApiKey) {
        if (openRouterKeyInput.isBlank() && state.openRouterApiKey.isNotBlank()) {
            openRouterKeyInput = state.openRouterApiKey
        }
    }
    LaunchedEffect(state.githubToken) {
        if (githubTokenInput.isBlank() && state.githubToken.isNotBlank()) {
            githubTokenInput = state.githubToken
        }
    }
    LaunchedEffect(state.githubOwner) {
        if (githubOwnerInput.isBlank() && state.githubOwner.isNotBlank()) {
            githubOwnerInput = state.githubOwner
        }
    }
    LaunchedEffect(state.gradientTheme.startHex, state.gradientTheme.endHex) {
        leftHexInput = state.gradientTheme.startHex
        rightHexInput = state.gradientTheme.endHex
    }

    val previewLeftTarget = remember(leftHexInput) {
        parseHexColor(leftHexInput, accents.primary)
    }
    val previewRightTarget = remember(rightHexInput) {
        parseHexColor(rightHexInput, accents.secondary)
    }
    val previewLeftColor by animateColorAsState(
        targetValue = previewLeftTarget,
        animationSpec = tween(durationMillis = 320),
        label = "preview_left_glow"
    )
    val previewRightColor by animateColorAsState(
        targetValue = previewRightTarget,
        animationSpec = tween(durationMillis = 320),
        label = "preview_right_glow"
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accents.primary,
        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
        focusedTextColor = VortexPalette.TextPrimary,
        unfocusedTextColor = VortexPalette.TextPrimary,
        cursorColor = accents.primary,
        focusedLabelColor = accents.primary,
        unfocusedLabelColor = VortexPalette.TextMuted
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
                        text = "API & GITHUB CREDENTIALS",
                        color = accents.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                }

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = openRouterKeyInput,
                    onValueChange = { openRouterKeyInput = it },
                    label = { Text("OpenRouter API Key") },
                    placeholder = { Text("sk-or-v1-...", color = VortexPalette.TextMuted) },
                    singleLine = true,
                    visualTransformation = if (showOpenRouterKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = {
                            onPlayTap()
                            showOpenRouterKey = !showOpenRouterKey
                        }) {
                            Icon(
                                imageVector = if (showOpenRouterKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showOpenRouterKey) "Hide OpenRouter key" else "Show OpenRouter key",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryActionPill(
                        text = if (state.isTestingOpenRouter) "Testing..." else "Test OpenRouter",
                        isLoading = state.isTestingOpenRouter,
                        accentColor = accents.primary,
                        onClick = {
                            onPlayTap()
                            val trimmed = openRouterKeyInput.trim()
                            openRouterKeyInput = trimmed
                            onSaveCredentials(
                                trimmed,
                                githubTokenInput.trim(),
                                githubOwnerInput.trim().removePrefix("@")
                            )
                            onTestOpenRouter(trimmed)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                CredentialStatusBadge(
                    result = state.openRouterTestResult,
                    modifier = Modifier.padding(top = 10.dp)
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                OutlinedTextField(
                    value = githubTokenInput,
                    onValueChange = { githubTokenInput = it },
                    label = { Text("GitHub Personal Access Token (PAT)") },
                    placeholder = { Text("ghp_... or github_pat_...", color = VortexPalette.TextMuted) },
                    singleLine = true,
                    visualTransformation = if (showGitHubToken) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = {
                            onPlayTap()
                            showGitHubToken = !showGitHubToken
                        }) {
                            Icon(
                                imageVector = if (showGitHubToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showGitHubToken) "Hide GitHub token" else "Show GitHub token",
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
                    value = githubOwnerInput,
                    onValueChange = { githubOwnerInput = it },
                    label = { Text("GitHub Username (Optional)") },
                    placeholder = { Text("Auto-detected from PAT if blank", color = VortexPalette.TextMuted) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryActionPill(
                        text = if (state.isTestingGitHub) "Testing..." else "Test GitHub",
                        isLoading = state.isTestingGitHub,
                        accentColor = accents.secondary,
                        onClick = {
                            onPlayTap()
                            val cleanToken = githubTokenInput.trim()
                            val cleanOwner = githubOwnerInput.trim().removePrefix("@")
                            githubTokenInput = cleanToken
                            githubOwnerInput = cleanOwner
                            onSaveCredentials(openRouterKeyInput.trim(), cleanToken, cleanOwner)
                            onTestGitHub(cleanToken, cleanOwner)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                CredentialStatusBadge(
                    result = state.githubTestResult,
                    modifier = Modifier.padding(top = 10.dp)
                )

                Spacer(Modifier.height(14.dp))

                VortexGradientButton(
                    text = "Save Credentials",
                    icon = Icons.Rounded.Save,
                    onClick = {
                        onPlayTap()
                        val cleanOpenRouter = openRouterKeyInput.trim()
                        val cleanToken = githubTokenInput.trim()
                        val cleanOwner = githubOwnerInput.trim().removePrefix("@")
                        openRouterKeyInput = cleanOpenRouter
                        githubTokenInput = cleanToken
                        githubOwnerInput = cleanOwner
                        onSaveCredentials(cleanOpenRouter, cleanToken, cleanOwner)
                    }
                )
            }
        }

        item {
            GlassCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "NEON GRADIENT THEME",
                        color = accents.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Gradient Preview (Left to Right)",
                    color = VortexPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = previewLeftColor,
                            spotColor = previewRightColor
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.horizontalGradient(listOf(previewLeftColor, previewRightColor))
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp)
                        )
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlowColorInputCard(
                        title = "Left Glow (Start Color)",
                        hexValue = leftHexInput,
                        previewColor = previewLeftColor,
                        onHexChange = { leftHexInput = it.uppercase() },
                        onCopyHex = {
                            onPlayTap()
                            val normalized = normalizeHexString(leftHexInput, state.gradientTheme.startHex)
                            clipboard.setText(AnnotatedString(normalized))
                            copiedNotice = "Copied $normalized"
                        },
                        modifier = Modifier.weight(1f)
                    )

                    GlowColorInputCard(
                        title = "Right Glow (End Color)",
                        hexValue = rightHexInput,
                        previewColor = previewRightColor,
                        onHexChange = { rightHexInput = it.uppercase() },
                        onCopyHex = {
                            onPlayTap()
                            val normalized = normalizeHexString(rightHexInput, state.gradientTheme.endHex)
                            clipboard.setText(AnnotatedString(normalized))
                            copiedNotice = "Copied $normalized"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = copiedNotice != null) {
                    Text(
                        text = copiedNotice.orEmpty(),
                        color = VortexPalette.Success,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Quick Presets",
                    color = VortexPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GradientPresets.forEach { preset ->
                        val selected = leftHexInput.equals(preset.startHex, ignoreCase = true) &&
                            rightHexInput.equals(preset.endHex, ignoreCase = true)
                        val presetStart = parseHexColor(preset.startHex, accents.primary)
                        val presetEnd = parseHexColor(preset.endHex, accents.secondary)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f)
                                )
                                .border(
                                    width = if (selected) 1.2.dp else 1.dp,
                                    brush = if (selected) {
                                        Brush.horizontalGradient(listOf(presetStart, presetEnd))
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.14f),
                                                Color.White.copy(alpha = 0.14f)
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(50)
                                )
                                .clickable {
                                    onPlayTap()
                                    copiedNotice = null
                                    leftHexInput = preset.startHex
                                    rightHexInput = preset.endHex
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Brush.horizontalGradient(listOf(presetStart, presetEnd)))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = preset.name,
                                color = if (selected) Color.White else VortexPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = previewLeftColor,
                            spotColor = previewRightColor
                        )
                ) {
                    VortexGradientButton(
                        text = "Apply Gradient Theme",
                        icon = Icons.Rounded.Palette,
                        onClick = {
                            onPlayTap()
                            val cleanLeft = normalizeHexString(leftHexInput, state.gradientTheme.startHex)
                            val cleanRight = normalizeHexString(rightHexInput, state.gradientTheme.endHex)
                            leftHexInput = cleanLeft
                            rightHexInput = cleanRight
                            copiedNotice = null
                            onApplyGradientTheme(cleanLeft, cleanRight)
                        }
                    )
                }
            }
        }

        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ENGINE & SOUND PREFERENCES",
                        color = accents.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                }

                Spacer(Modifier.height(12.dp))

                PreferenceSwitchRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = "UI Sound Effects & Chimes",
                    subtitle = "Subtle tap, tab switch, build start, and success/error tones",
                    checked = state.sfxEnabled,
                    accentColor = accents.primary,
                    onCheckedChange = onToggleSfx
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                PreferenceSwitchRow(
                    icon = Icons.Rounded.VerifiedUser,
                    title = "Auto Model Fallback",
                    subtitle = "Automatically switch OpenRouter models if a provider fails or rate-limits",
                    checked = state.fallbackEnabled,
                    accentColor = accents.primary,
                    onCheckedChange = {
                        onPlayTap()
                        onToggleFallback(it)
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                PreferenceSwitchRow(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "Auto-Fix CI Build Errors",
                    subtitle = "Automatically ask AI to patch failing GitHub Actions workflows",
                    checked = state.autoFixEnabled,
                    accentColor = accents.secondary,
                    onCheckedChange = {
                        onPlayTap()
                        onToggleAutoFix(it)
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = VortexPalette.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "AI Generation Timeout",
                        color = VortexPalette.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeoutMode.entries.forEach { mode ->
                        val selected = state.timeoutMode == mode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) accents.primary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) accents.primary else Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onPlayTap()
                                    onSelectTimeoutMode(mode)
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) Color.White else VortexPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun GlowColorInputCard(
    title: String,
    hexValue: String,
    previewColor: Color,
    onHexChange: (String) -> Unit,
    onCopyHex: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(previewColor)
                    .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
            )
            IconButton(
                onClick = onCopyHex,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy Hex",
                    tint = VortexPalette.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = title,
            color = VortexPalette.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = hexValue,
            onValueChange = { input ->
                if (input.length <= 7) onHexChange(input)
            },
            singleLine = true,
            placeholder = { Text("#00E5FF", color = VortexPalette.TextMuted, fontSize = 12.sp) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = previewColor,
                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                focusedTextColor = VortexPalette.TextPrimary,
                unfocusedTextColor = VortexPalette.TextPrimary,
                cursorColor = previewColor
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CredentialStatusBadge(
    result: CredentialTestResult?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = result != null,
        enter = fadeIn(tween(220)) + expandVertically(tween(220)),
        exit = fadeOut(tween(180)) + shrinkVertically(tween(180)),
        modifier = modifier
    ) {
        val current = result ?: return@AnimatedVisibility
        val targetAccent = if (current.ok) VortexPalette.Success else VortexPalette.Error
        val animatedAccent by animateColorAsState(
            targetValue = targetAccent,
            animationSpec = tween(durationMillis = 280),
            label = "credential_badge_accent"
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(animatedAccent.copy(alpha = 0.12f))
                .border(1.dp, animatedAccent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = if (current.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = animatedAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (current.ok) "CONNECTED" else "INVALID / FAILED",
                    color = animatedAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = current.message,
                    color = VortexPalette.TextPrimary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun SecondaryActionPill(
    text: String,
    isLoading: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = 0.48f), RoundedCornerShape(12.dp))
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(horizontal = 14.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = accentColor
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PreferenceSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = VortexPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = VortexPalette.TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor.copy(alpha = 0.72f),
                uncheckedThumbColor = VortexPalette.TextSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}
