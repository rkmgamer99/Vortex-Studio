package com.vortexstudio.ai.ui.screens

import android.graphics.Color as AndroidColor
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.vortexstudio.ai.ui.components.VortexLogo
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: VortexUiState,
    onSaveCredentials: (String, String) -> Unit,
    onTestGemini: (String) -> Unit,
    onTestGitHub: (String) -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onSelectFallbackModel: (String) -> Unit,
    onToggleFallback: () -> Unit,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Key, null, tint = accents.primary, modifier = Modifier.size(19.dp))
                    Text("API Credentials & Vault", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Stored locally in private SharedPreferences. Never logged in plain text.",
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(Modifier.height(14.dp))
                Text("Gemini API Key", style = MaterialTheme.typography.labelMedium, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = geminiInput,
                    onValueChange = { geminiInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("AIza...", color = VortexPalette.TextMuted) },
                    visualTransformation = if (showGemini) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGemini = !showGemini }) {
                            Icon(
                                imageVector = if (showGemini) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle Gemini key visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = settingsTextFieldColors()
                )

                Spacer(Modifier.height(12.dp))
                Text("GitHub Token", style = MaterialTheme.typography.labelMedium, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = githubInput,
                    onValueChange = { githubInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("ghp_... / github_pat_...", color = VortexPalette.TextMuted) },
                    visualTransformation = if (showGithub) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGithub = !showGithub }) {
                            Icon(
                                imageVector = if (showGithub) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle GitHub token visibility",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = settingsTextFieldColors()
                )

                Spacer(Modifier.height(14.dp))
                VortexGradientButton(
                    text = "Save Credentials",
                    icon = Icons.Rounded.Shield,
                    onClick = { onSaveCredentials(geminiInput, githubInput) }
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassPillButton(
                        text = "Test Gemini",
                        onClick = { onTestGemini(geminiInput) },
                        isLoading = state.isTestingGemini,
                        tint = accents.primary,
                        borderColor = accents.primary.copy(alpha = 0.45f),
                        modifier = Modifier.weight(1f)
                    )
                    GlassPillButton(
                        text = "Test GitHub",
                        onClick = { onTestGitHub(githubInput) },
                        isLoading = state.isTestingGitHub,
                        tint = accents.secondary,
                        borderColor = accents.secondary.copy(alpha = 0.45f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "gradient_mixer") {
            GlassCard(highlighted = true, cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Palette, null, tint = accents.secondary, modifier = Modifier.size(19.dp))
                        Text("Dual-Color Gradient Mixer", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Applied dynamically across buttons, borders, tabs, and the Vortex logo.",
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(accents.gradientBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color(0xD8080B16)),
                            contentAlignment = Alignment.Center
                        ) {
                            VortexLogo(size = 34.dp, animate = false)
                        }
                        Column {
                            Text(
                                text = "Vortex Studio",
                                color = Color(0xFF060A14),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "${state.gradientTheme.primaryHex}  →  ${state.gradientTheme.secondaryHex}",
                                color = Color(0xCC060A14),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Quick Presets", style = MaterialTheme.typography.labelMedium, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = VortexDefaults.gradientPresets,
                        key = { it.name }
                    ) { preset ->
                        val pColor = Color(VortexDefaults.parseHexColorOrDefault(preset.primaryHex, 0xFF00D4FFL))
                        val sColor = Color(VortexDefaults.parseHexColorOrDefault(preset.secondaryHex, 0xFF9D4EDDL))
                        val active = preset.primaryHex.equals(state.gradientTheme.primaryHex, true) &&
                            preset.secondaryHex.equals(state.gradientTheme.secondaryHex, true)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onUpdateGradient(preset.primaryHex, preset.secondaryHex) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xB811172A),
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.14f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(pColor, sColor)))
                                )
                                Text(
                                    text = preset.name,
                                    fontSize = 11.5.sp,
                                    color = VortexPalette.TextPrimary
                                )
                                if (active) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                ColorChannelPicker(
                    title = "Primary / Left Color",
                    hexValue = state.gradientTheme.primaryHex,
                    onHexSelected = { newPrimary ->
                        onUpdateGradient(newPrimary, state.gradientTheme.secondaryHex)
                    }
                )
                Spacer(Modifier.height(12.dp))
                ColorChannelPicker(
                    title = "Secondary / Right Color",
                    hexValue = state.gradientTheme.secondaryHex,
                    onHexSelected = { newSecondary ->
                        onUpdateGradient(state.gradientTheme.primaryHex, newSecondary)
                    }
                )
            }
        }

        item(key = "engine_settings") {
            GlassCard(cornerRadius = 18.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Speed, null, tint = accents.primary, modifier = Modifier.size(18.dp))
                    Text("Model & Timeout Engine", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))

                Text("Active Model", style = MaterialTheme.typography.labelMedium, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items = VortexDefaults.availableModels, key = { it }) { model ->
                        val selected = model == state.activeModel
                        SelectionChip(
                            label = model,
                            selected = selected,
                            accent = accents.primary,
                            onClick = { onSelectActiveModel(model) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Fallback Model", style = MaterialTheme.typography.labelMedium, color = VortexPalette.TextSecondary)
                    StatusBadge(
                        text = if (state.fallbackEnabled) "ENABLED" else "OFF",
                        color = if (state.fallbackEnabled) VortexPalette.LogOk else VortexPalette.TextMuted
                    )
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items = VortexDefaults.availableModels, key = { "fb_$it" }) { model ->
                        val selected = model == state.fallbackModel
                        SelectionChip(
                            label = model,
                            selected = selected,
                            accent = accents.secondary,
                            onClick = { onSelectFallbackModel(model) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                GlassPillButton(
                    text = if (state.fallbackEnabled) "Disable Fallback" else "Enable Fallback",
                    onClick = onToggleFallback,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
                Text("Timeout Mode", style = MaterialTheme.typography.labelMedium, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeoutMode.entries.forEach { mode ->
                        SelectionChip(
                            label = mode.label,
                            selected = mode == state.timeoutMode,
                            accent = accents.primary,
                            onClick = { onSelectTimeout(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorChannelPicker(
    title: String,
    hexValue: String,
    onHexSelected: (String) -> Unit
) {
    var hexText by remember(hexValue) { mutableStateOf(hexValue) }
    val argb = VortexDefaults.parseHexColorOrDefault(hexValue, 0xFF00D4FFL).toInt()
    val initialHsv = remember(hexValue) {
        FloatArray(3).also { AndroidColor.colorToHSV(argb, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }

    LaunchedEffect(hexValue) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb, hsv)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        if (!hexText.equals(hexValue, ignoreCase = true)) {
            hexText = hexValue
        }
    }

    fun pushHsv(h: Float, s: Float, v: Float) {
        val colorInt = AndroidColor.HSVToColor(floatArrayOf(h, s, v))
        val outHex = String.format(Locale.US, "#%06X", 0xFFFFFF and colorInt)
        hexText = outHex
        onHexSelected(outHex)
    }

    val previewColor = Color(argb)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xA60A0E1B))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(previewColor)
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = hexText,
                onValueChange = { raw ->
                    val sanitized = raw.take(7)
                    hexText = sanitized
                    if (VortexDefaults.isValidHex(sanitized)) {
                        onHexSelected(VortexDefaults.normalizeHex(sanitized))
                    }
                },
                modifier = Modifier.width(106.dp),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                textStyle = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                ),
                colors = settingsTextFieldColors()
            )
        }

        Spacer(Modifier.height(6.dp))
        Text("Hue", fontSize = 10.5.sp, color = VortexPalette.TextMuted)
        Slider(
            value = hue,
            onValueChange = {
                hue = it
                pushHsv(it, sat, value)
            },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(
                thumbColor = previewColor,
                activeTrackColor = previewColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Saturation", fontSize = 10.5.sp, color = VortexPalette.TextMuted)
                Slider(
                    value = sat,
                    onValueChange = {
                        sat = it
                        pushHsv(hue, it, value)
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = previewColor,
                        activeTrackColor = previewColor,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    )
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Brightness", fontSize = 10.5.sp, color = VortexPalette.TextMuted)
                Slider(
                    value = value,
                    onValueChange = {
                        value = it
                        pushHsv(hue, sat, it)
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = previewColor,
                        activeTrackColor = previewColor,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    )
                )
            }
        }
    }
}

@Composable
private fun SelectionChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else Color(0xA6101628),
        border = BorderStroke(
            1.dp,
            if (selected) accent.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.14f)
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) accent else VortexPalette.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun settingsTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalVortexAccents.current.primary,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
    focusedContainerColor = Color(0xB80A0E1B),
    unfocusedContainerColor = Color(0xA00A0E1B),
    focusedTextColor = VortexPalette.TextPrimary,
    unfocusedTextColor = VortexPalette.TextPrimary,
    cursorColor = LocalVortexAccents.current.primary
)
