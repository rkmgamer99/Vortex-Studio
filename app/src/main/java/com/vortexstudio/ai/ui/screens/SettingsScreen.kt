package com.vortexstudio.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.audio.SfxType
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette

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

    var geminiInput by remember(state.geminiApiKey) { mutableStateOf(state.geminiApiKey) }
    var githubInput by remember(state.githubToken) { mutableStateOf(state.githubToken) }
    var showGemini by remember { mutableStateOf(false) }
    var showGithub by remember { mutableStateOf(false) }

    var primaryHexInput by remember(state.gradientTheme.primaryHex) {
        mutableStateOf(state.gradientTheme.primaryHex)
    }
    var secondaryHexInput by remember(state.gradientTheme.secondaryHex) {
        mutableStateOf(state.gradientTheme.secondaryHex)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "credentials_card") {
            GlassCard(highlighted = true, cornerRadius = 20.dp) {
                SectionHeader(
                    icon = Icons.Rounded.Key,
                    title = "API Credentials",
                    subtitle = "Stored locally on device",
                    accent = accents.primary
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = geminiInput,
                    onValueChange = { geminiInput = it },
                    label = { Text("Gemini API Key", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (showGemini) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGemini = !showGemini }) {
                            Icon(
                                imageVector = if (showGemini) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle Gemini Key Visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    colors = settingsTextFieldColors(accents.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = githubInput,
                    onValueChange = { githubInput = it },
                    label = { Text("GitHub Personal Access Token (PAT)", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (showGithub) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGithub = !showGithub }) {
                            Icon(
                                imageVector = if (showGithub) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle GitHub Token Visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    colors = settingsTextFieldColors(accents.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                VortexGradientButton(
                    text = "Save Credentials",
                    onClick = { onSaveCredentials(geminiInput, githubInput) },
                    icon = Icons.Rounded.Check
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsActionPill(
                        text = if (state.isTestingGemini) "Testing..." else "Test Gemini",
                        enabled = !state.isTestingGemini,
                        accent = accents.primary,
                        onClick = { onTestGemini(geminiInput) },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsActionPill(
                        text = if (state.isTestingGitHub) "Testing..." else "Test GitHub",
                        enabled = !state.isTestingGitHub,
                        accent = accents.secondary,
                        onClick = { onTestGitHub(githubInput) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "model_priority_card") {
            GlassCard(highlighted = true, cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionHeader(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "AI Model Selector & Fallback",
                        subtitle = "Tap to set primary • Reorder on 429/503",
                        accent = accents.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onResetModelOrder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reset Model Order",
                                tint = VortexPalette.TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Reset",
                                color = VortexPalette.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                val orderedModels = state.modelPriorityOrder.ifEmpty { VortexDefaults.availableModels }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    orderedModels.forEachIndexed { index, modelName ->
                        val isPrimary = modelName == state.activeModel
                        ModelPriorityRow(
                            rank = index + 1,
                            modelName = modelName,
                            isPrimary = isPrimary,
                            canMoveUp = index > 0,
                            canMoveDown = index < orderedModels.lastIndex,
                            accent = accents.primary,
                            secondary = accents.secondary,
                            onSelectPrimary = { onSelectActiveModel(modelName) },
                            onMoveUp = { onMoveModelUp(modelName) },
                            onMoveDown = { onMoveModelDown(modelName) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Smart Fallback (429 / 503 Instant Skip)",
                    subtitle = "Immediately advances down priority list without retry delay",
                    checked = state.fallbackEnabled,
                    accent = accents.primary,
                    onCheckedChange = { onToggleFallback() }
                )

                Spacer(Modifier.height(8.dp))

                SettingsToggleRow(
                    title = "Autonomous Auto-Fix",
                    subtitle = "Retries failed builds with error diagnostics",
                    checked = state.autoFixEnabled,
                    accent = accents.secondary,
                    onCheckedChange = { onToggleAutoFix() }
                )
            }
        }

        item(key = "timeouts_card") {
            GlassCard(cornerRadius = 20.dp) {
                SectionHeader(
                    icon = Icons.Rounded.Timer,
                    title = "Mode-Based Long Timeouts",
                    subtitle = "Dynamic API & build deadlines per target mode",
                    accent = accents.primary
                )
                Spacer(Modifier.height(12.dp))

                TimeoutPolicyRow(
                    title = "My Edition (Launcher Mode)",
                    duration = "30 minutes (1800s)",
                    highlighted = true,
                    accent = accents.secondary
                )
                Spacer(Modifier.height(8.dp))
                TimeoutPolicyRow(
                    title = "All Other Modes (Plugin, Mod, App/Game, Script)",
                    duration = "10 minutes (600s)",
                    highlighted = false,
                    accent = accents.primary
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Active Mode: ${state.selectedMode.label} (${state.selectedMode.timeoutLabel})",
                    color = VortexPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeoutMode.entries.forEach { mode ->
                        val active = state.timeoutMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) accents.primary.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f),
                            border = BorderStroke(
                                1.dp,
                                if (active) accents.primary.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectTimeout(mode) }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = if (active) accents.primary else VortexPalette.TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = mode.label,
                                    color = if (active) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "sfx_card") {
            GlassCard(cornerRadius = 20.dp) {
                SectionHeader(
                    icon = if (state.sfxEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    title = "UI Sound Effects (SFX)",
                    subtitle = "Lightweight SoundPool & ToneGenerator cues",
                    accent = accents.primary
                )
                Spacer(Modifier.height(10.dp))

                SettingsToggleRow(
                    title = "Enable UI Sound Effects",
                    subtitle = "Button clicks, build start, success chime & error tone",
                    checked = state.sfxEnabled,
                    accent = accents.primary,
                    onCheckedChange = { onToggleSfx() }
                )

                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val cues = listOf(
                        "Click" to SfxType.BUTTON_TAP,
                        "Build Start" to SfxType.BUILD_START,
                        "Success Chime" to SfxType.BUILD_SUCCESS,
                        "Error Tone" to SfxType.WARNING_ERROR
                    )
                    items(cues, key = { it.first }) { (label, cueType) ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accents.primary.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, accents.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onTestSfxType(cueType) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = accents.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = label,
                                    color = VortexPalette.TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "signing_info_card") {
            GlassCard(cornerRadius = 20.dp) {
                SectionHeader(
                    icon = Icons.Rounded.Shield,
                    title = "Persistent Keystore Signing",
                    subtitle = "Updates install over existing app without uninstall",
                    accent = accents.secondary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Application ID: com.vortexstudio.ai • GitHub Actions CI uses KEYSTORE_BASE64 secret or cached persistent keystore (.ci-signing/vortex-persistent.keystore) so APK updates preserve all user data.",
                    color = VortexPalette.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }

        item(key = "theme_card") {
            GlassCard(cornerRadius = 20.dp) {
                SectionHeader(
                    icon = Icons.Rounded.Palette,
                    title = "Gradient Accent Theme",
                    subtitle = "Customize primary & secondary glow",
                    accent = accents.primary
                )
                Spacer(Modifier.height(12.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(VortexDefaults.gradientPresets, key = { it.name }) { preset ->
                        val pColor = parseColorSafe(preset.primaryHex, accents.primary)
                        val sColor = parseColorSafe(preset.secondaryHex, accents.secondary)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    primaryHexInput = preset.primaryHex
                                    secondaryHexInput = preset.secondaryHex
                                    onUpdateGradient(preset.primaryHex, preset.secondaryHex)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(pColor, sColor)))
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = preset.name,
                                    color = VortexPalette.TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = primaryHexInput,
                        onValueChange = { primaryHexInput = it },
                        label = { Text("Primary Hex", fontSize = 11.sp) },
                        singleLine = true,
                        colors = settingsTextFieldColors(accents.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = secondaryHexInput,
                        onValueChange = { secondaryHexInput = it },
                        label = { Text("Secondary Hex", fontSize = 11.sp) },
                        singleLine = true,
                        colors = settingsTextFieldColors(accents.secondary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                SettingsActionPill(
                    text = "Apply Gradient Theme",
                    enabled = true,
                    accent = accents.primary,
                    onClick = { onUpdateGradient(primaryHexInput, secondaryHexInput) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ModelPriorityRow(
    rank: Int,
    modelName: String,
    isPrimary: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    accent: Color,
    secondary: Color,
    onSelectPrimary: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val bg = if (isPrimary) accent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f)
    val borderBrush = if (isPrimary) {
        Brush.linearGradient(listOf(accent.copy(alpha = 0.7f), secondary.copy(alpha = 0.7f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.12f)))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .clickable(onClick = onSelectPrimary)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isPrimary) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f)
            ) {
                Text(
                    text = "#$rank",
                    color = if (isPrimary) accent else VortexPalette.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = modelName,
                    color = VortexPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isPrimary) {
                    Text(
                        text = "PRIMARY MODEL",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Move $modelName up",
                    tint = if (canMoveUp) VortexPalette.TextPrimary else VortexPalette.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = "Move $modelName down",
                    tint = if (canMoveDown) VortexPalette.TextPrimary else VortexPalette.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun TimeoutPolicyRow(
    title: String,
    duration: String,
    highlighted: Boolean,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) accent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f),
        border = BorderStroke(
            1.dp,
            if (highlighted) accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = VortexPalette.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = duration,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                color = VortexPalette.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = VortexPalette.TextSecondary,
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = VortexPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = VortexPalette.TextSecondary,
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF060A14),
                checkedTrackColor = accent
            )
        )
    }
}

@Composable
private fun SettingsActionPill(
    text: String,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = if (enabled) 0.14f else 0.06f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (enabled) 0.45f else 0.15f)),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = if (enabled) VortexPalette.TextPrimary else VortexPalette.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun settingsTextFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
    focusedLabelColor = accent,
    unfocusedLabelColor = VortexPalette.TextSecondary,
    focusedTextColor = VortexPalette.TextPrimary,
    unfocusedTextColor = VortexPalette.TextPrimary,
    cursorColor = accent
)

private fun parseColorSafe(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(VortexDefaults.normalizeHex(hex)))
    } catch (_: Exception) {
        fallback
    }
}
