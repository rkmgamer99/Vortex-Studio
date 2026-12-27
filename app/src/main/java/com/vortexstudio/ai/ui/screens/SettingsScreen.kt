package com.vortexstudio.ai.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: VortexUiState,
    onSaveCredentials: (openRouterKey: String, githubToken: String, githubOwner: String) -> Unit,
    onTestOpenRouter: (String) -> Unit,
    onTestGitHub: (String, String) -> Unit,
    onSelectModel: (String) -> Unit,
    onToggleFallback: (Boolean) -> Unit,
    onMoveModel: (String, Boolean) -> Unit,
    onResetModelOrder: () -> Unit,
    onToggleAutoFix: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onSelectTimeoutMode: (TimeoutMode) -> Unit,
    onSelectTheme: (GradientThemeConfig) -> Unit
) {
    val accents = LocalVortexAccents.current
    var openRouterKey by remember(state.openRouterApiKey) { mutableStateOf(state.openRouterApiKey) }
    var githubToken by remember(state.githubToken) { mutableStateOf(state.githubToken) }
    var githubOwner by remember(state.githubOwner) { mutableStateOf(state.githubOwner) }
    var showOpenRouterKey by remember { mutableStateOf(false) }
    var showGitHubToken by remember { mutableStateOf(false) }
    val orderedModels = remember(state.modelPriorityOrder) {
        VortexDefaults.sanitizeModelOrder(state.modelPriorityOrder)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = accents.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "OPENROUTER & GITHUB CREDENTIALS",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = openRouterKey,
                    onValueChange = { openRouterKey = it },
                    label = { Text("OpenRouter API Key") },
                    placeholder = { Text("sk-or-v1-...") },
                    singleLine = true,
                    visualTransformation = if (showOpenRouterKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showOpenRouterKey = !showOpenRouterKey }) {
                            Icon(
                                imageVector = if (showOpenRouterKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle key visibility",
                                tint = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onTestOpenRouter(openRouterKey) },
                        enabled = !state.isTestingOpenRouter,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = accents.primary.copy(alpha = 0.25f))
                    ) {
                        if (state.isTestingOpenRouter) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Test OpenRouter", color = Color.White, fontSize = 12.sp)
                    }
                }
                state.openRouterTestResult?.let { result ->
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (result.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (result.ok) Color(0xFF00E676) else Color(0xFFFF5252),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${result.message} (${result.latencyMs}ms)",
                            color = if (result.ok) Color(0xFF00E676) else Color(0xFFFF5252),
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = githubToken,
                    onValueChange = { githubToken = it },
                    label = { Text("GitHub Personal Access Token") },
                    placeholder = { Text("ghp_...") },
                    singleLine = true,
                    visualTransformation = if (showGitHubToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGitHubToken = !showGitHubToken }) {
                            Icon(
                                imageVector = if (showGitHubToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle token visibility",
                                tint = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = githubOwner,
                    onValueChange = { githubOwner = it },
                    label = { Text("GitHub Username / Owner") },
                    placeholder = { Text("your-username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onTestGitHub(githubToken, githubOwner) },
                        enabled = !state.isTestingGitHub,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f))
                    ) {
                        if (state.isTestingGitHub) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Test GitHub", color = Color.White, fontSize = 12.sp)
                    }
                }
                state.githubTestResult?.let { result ->
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (result.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (result.ok) Color(0xFF00E676) else Color(0xFFFF5252),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${result.message} (${result.latencyMs}ms)",
                            color = if (result.ok) Color(0xFF00E676) else Color(0xFFFF5252),
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                VortexGradientButton(
                    text = "SAVE CREDENTIALS",
                    onClick = { onSaveCredentials(openRouterKey, githubToken, githubOwner) },
                    icon = Icons.Rounded.Save
                )
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = accents.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "OPENROUTER 19 FREE MODELS",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Auto-Fallback on HTTP 429, 503, 404, or timeout",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 10.sp
                            )
                        }
                    }
                    IconButton(onClick = onResetModelOrder) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset order", tint = accents.primary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    label = "Auto-Fallback Chain",
                    subtitle = "Automatically try next model in exact priority order",
                    checked = state.fallbackEnabled,
                    onCheckedChange = onToggleFallback
                )
                Spacer(Modifier.height(8.dp))
                orderedModels.forEachIndexed { index, modelId ->
                    val spec = VortexDefaults.getModelSpec(modelId)
                    val isSelected = modelId == state.activeModel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) accents.primary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                            .border(
                                1.dp,
                                if (isSelected) accents.primary.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.09f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectModel(modelId) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = accents.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.displayName,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = spec.role + if (spec.apiModelId != spec.id) " → ${spec.apiModelId}" else "",
                                color = Color.White.copy(alpha = 0.56f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onMoveModel(modelId, true) },
                            enabled = index > 0,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                tint = if (index > 0) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveModel(modelId, false) },
                            enabled = index < orderedModels.lastIndex,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ArrowDownward,
                                contentDescription = "Move down",
                                tint = if (index < orderedModels.lastIndex) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = "RUNTIME & THEME",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    label = "Auto-Fix CI Failures",
                    subtitle = "Diagnose and patch build errors via OpenRouter",
                    checked = state.autoFixEnabled,
                    onCheckedChange = onToggleAutoFix
                )
                ToggleRow(
                    label = "UI Sound Effects",
                    subtitle = "Subtle tactile feedback tones",
                    checked = state.sfxEnabled,
                    onCheckedChange = onToggleSfx
                )
                Spacer(Modifier.height(8.dp))
                Text("Timeout Mode", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeoutMode.entries.forEach { mode ->
                        val selected = state.timeoutMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accents.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                .border(1.dp, if (selected) accents.primary else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .clickable { onSelectTimeoutMode(mode) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${mode.label} (${mode.shortLabel})",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Accent Theme", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientThemeConfig.presets.forEach { theme ->
                        val selected = state.gradientTheme.presetId == theme.presetId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accents.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                .border(1.dp, if (selected) accents.primary else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .clickable { onSelectTheme(theme) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = theme.label,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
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
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 10.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accents.primary.copy(alpha = 0.72f),
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalVortexAccents.current.primary,
    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = LocalVortexAccents.current.primary,
    unfocusedLabelColor = Color.White.copy(alpha = 0.55f),
    cursorColor = LocalVortexAccents.current.primary
)
