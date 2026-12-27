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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.GlassPillButton
import com.vortexstudio.ai.ui.components.StatusBadge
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
    onToggleFallback: () -> Unit,
    onToggleAutoFix: () -> Unit,
    onToggleSfx: () -> Unit,
    onTestSfx: () -> Unit,
    onSelectTimeout: (TimeoutMode) -> Unit,
    onUpdateGradient: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current

    var geminiInput by remember(state.geminiApiKey) { mutableStateOf(state.geminiApiKey) }
    var githubInput by remember(state.githubToken) { mutableStateOf(state.githubToken) }
    var showGemini by remember { mutableStateOf(false) }
    var showGithub by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "credentials_card") {
            GlassCard(highlighted = true, cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, null, tint = accents.primary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("API Credentials", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = geminiInput,
                    onValueChange = { geminiInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Gemini API Key") },
                    singleLine = true,
                    visualTransformation = if (showGemini) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGemini = !showGemini }) {
                            Icon(
                                imageVector = if (showGemini) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    colors = settingsFieldColors(accents.primary)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = githubInput,
                    onValueChange = { githubInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("GitHub Personal Access Token") },
                    singleLine = true,
                    visualTransformation = if (showGithub) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGithub = !showGithub }) {
                            Icon(
                                imageVector = if (showGithub) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    colors = settingsFieldColors(accents.primary)
                )

                Spacer(Modifier.height(12.dp))

                VortexGradientButton(
                    text = "Save Credentials",
                    onClick = { onSaveCredentials(geminiInput, githubInput) }
                )

                Spacer(Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(
                        text = "Test Gemini",
                        onClick = { onTestGemini(geminiInput) },
                        modifier = Modifier.weight(1f),
                        tint = accents.primary,
                        isLoading = state.isTestingGemini
                    )
                    GlassPillButton(
                        text = "Test GitHub",
                        onClick = { onTestGitHub(githubInput) },
                        modifier = Modifier.weight(1f),
                        tint = accents.secondary,
                        isLoading = state.isTestingGitHub
                    )
                }
            }
        }

        item(key = "sfx_card") {
            GlassCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (state.sfxEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("UI Sound Effects (SFX)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Procedural audio for taps, tabs, launch & builds",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Switch(
                        checked = state.sfxEnabled,
                        onCheckedChange = { onToggleSfx() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF060A14),
                            checkedTrackColor = accents.primary,
                            uncheckedThumbColor = VortexPalette.TextSecondary,
                            uncheckedTrackColor = Color(0xFF1E263D)
                        )
                    )
                }
                Spacer(Modifier.height(10.dp))
                GlassPillButton(
                    text = "Test Sound",
                    onClick = onTestSfx,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.GraphicEq,
                    tint = VortexPalette.LogOk
                )
            }
        }

        item(key = "ai_engine_card") {
            GlassCard(cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = accents.primary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("AI Engine & Fallback Order", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Auto-switch triggers immediately on timeout, HTTP 429, 503, or 409. Every switch is logged in Live.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))

                VortexDefaults.availableModels.forEachIndexed { index, model ->
                    val active = model == state.activeModel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) accents.primary.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable { onSelectActiveModel(model) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${index + 1}. $model",
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (active) accents.primary else VortexPalette.TextPrimary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                        if (active) {
                            Icon(Icons.Rounded.Check, null, tint = accents.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(
                        text = "Fallback: ${if (state.fallbackEnabled) "ON" else "OFF"}",
                        onClick = onToggleFallback,
                        modifier = Modifier.weight(1f),
                        tint = if (state.fallbackEnabled) VortexPalette.LogOk else VortexPalette.LogWarn
                    )
                    GlassPillButton(
                        text = "Auto-Fix: ${if (state.autoFixEnabled) "ON" else "OFF"}",
                        onClick = onToggleAutoFix,
                        modifier = Modifier.weight(1f),
                        tint = if (state.autoFixEnabled) VortexPalette.LogOk else VortexPalette.LogWarn
                    )
                }
            }
        }

        item(key = "timeout_card") {
            GlassCard(cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Speed, null, tint = accents.secondary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Mode-Based Timeouts", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• My Edition (Launcher Mode): 30 min (1800s)\n• All Other Modes (Plugin, Mod, Android App, Godot 4 Game, Script): 10 min (600s)",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeoutMode.entries.forEach { mode ->
                        val selected = mode == state.timeoutMode
                        GlassPillButton(
                            text = mode.label,
                            onClick = { onSelectTimeout(mode) },
                            modifier = Modifier.weight(1f),
                            tint = if (selected) accents.primary else VortexPalette.TextSecondary
                        )
                    }
                }
            }
        }

        item(key = "signing_card") {
            GlassCard(cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, null, tint = VortexPalette.LogOk, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Persistent Signing Keystore", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "All generated Android App, My Edition, and Godot 4 Game repos configure a persistent signing keystore in GitHub Actions and publish APKs to both Artifacts and GitHub Releases for seamless in-place updates.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                StatusBadge(text = "com.vortexstudio.ai • Dual Artifact + Release", color = VortexPalette.LogOk)
            }
        }

        item(key = "theme_card") {
            GlassCard(cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, null, tint = accents.primary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gradient Theme", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(items = VortexDefaults.gradientPresets, key = { it.name }) { preset ->
                        val active = preset.primaryHex.equals(state.gradientTheme.primaryHex, ignoreCase = true) &&
                            preset.secondaryHex.equals(state.gradientTheme.secondaryHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            parsePresetColor(preset.primaryHex),
                                            parsePresetColor(preset.secondaryHex)
                                        )
                                    )
                                )
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { onUpdateGradient(preset.primaryHex, preset.secondaryHex) }
                        )
                    }
                }
            }
        }
    }
}

private fun parsePresetColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF00D4FF)
    }
}

private fun settingsFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
    focusedLabelColor = accent,
    unfocusedLabelColor = VortexPalette.TextSecondary,
    focusedTextColor = VortexPalette.TextPrimary,
    unfocusedTextColor = VortexPalette.TextPrimary,
    cursorColor = accent
)
