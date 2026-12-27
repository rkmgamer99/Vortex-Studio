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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.GlassPillButton
import com.vortexstudio.ai.ui.components.StatusBadge
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette

@Composable
fun BuildScreen(
    state: VortexUiState,
    onSelectMode: (BuildMode) -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onToggleFallback: () -> Unit,
    onToggleAutoFix: () -> Unit,
    onRepoNameChange: (String) -> Unit,
    onPromptChange: (String) -> Unit,
    onClearForm: () -> Unit,
    onDismissSuccess: () -> Unit,
    onStartBuild: () -> Unit,
    onOpenLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    var modelMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "ai_model_card") {
            GlassCard(highlighted = true, cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AI Model & Auto-Fallback",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    StatusBadge(
                        text = state.selectedMode.timeoutShortLabel,
                        color = if (state.selectedMode == BuildMode.MY_EDITION) VortexPalette.LogWarn else accents.primary,
                        icon = Icons.Rounded.Timer
                    )
                }

                Spacer(Modifier.height(12.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(Color(0xFF0A1020))
                            .border(1.dp, accents.primary.copy(alpha = 0.45f), shape)
                            .clickable { modelMenuExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ACTIVE MODEL (MANUAL PICKER)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = VortexPalette.TextMuted,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = state.activeModel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = VortexPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Select model",
                            tint = accents.primary
                        )
                    }

                    DropdownMenu(
                        expanded = modelMenuExpanded,
                        onDismissRequest = { modelMenuExpanded = false },
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .background(Color(0xFF10172B))
                    ) {
                        VortexDefaults.availableModels.forEachIndexed { index, model ->
                            val selected = model == state.activeModel
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${index + 1}. $model",
                                            color = if (selected) accents.primary else VortexPalette.TextPrimary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = accents.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    modelMenuExpanded = false
                                    onSelectActiveModel(model)
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(8.dp))

                EngineToggleRow(
                    title = "Auto-Fallback Models",
                    subtitle = "Auto-switch on timeout, HTTP 429, 503, or 409",
                    checked = state.fallbackEnabled,
                    onCheckedChange = { onToggleFallback() }
                )

                Spacer(Modifier.height(6.dp))

                EngineToggleRow(
                    title = "Auto-Fix on Build Error",
                    subtitle = "Automatically retry with AI repair patch",
                    checked = state.autoFixEnabled,
                    onCheckedChange = { onToggleAutoFix() }
                )
            }
        }

        if (state.buildSuccessBadge != null) {
            item(key = "success_badge") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VortexPalette.LogOk.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VortexPalette.LogOk.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = VortexPalette.LogOk,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = state.buildSuccessBadge,
                                color = VortexPalette.LogOk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = onDismissSuccess, modifier = Modifier.size(24.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = VortexPalette.LogOk,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "modes_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Build Modes",
                    style = MaterialTheme.typography.titleMedium
                )
                StatusBadge(
                    text = state.selectedMode.targetTag,
                    color = accents.primary
                )
            }
        }

        item(key = "modes_row") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(items = BuildMode.entries, key = { it.name }) { mode ->
                    BuildModeChip(
                        mode = mode,
                        selected = mode == state.selectedMode,
                        onClick = { onSelectMode(mode) }
                    )
                }
            }
        }

        item(key = "repo_card") {
            GlassCard(highlighted = state.editingProjectId != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (state.editingProjectId != null) "Editing Project" else "Project Specification",
                        style = MaterialTheme.typography.titleMedium
                    )
                    GlassPillButton(
                        text = "Clear",
                        onClick = onClearForm,
                        icon = Icons.Rounded.Refresh
                    )
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("GitHub Repository Name") },
                    placeholder = { Text("e.g. my-android-app or owner/repo") },
                    singleLine = true,
                    colors = vortexTextFieldColors(accents.primary)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    label = { Text("Build Prompt") },
                    placeholder = { Text(state.selectedMode.placeholderHint) },
                    colors = vortexTextFieldColors(accents.primary)
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(
                        text = "Timeout: ${state.selectedMode.timeoutLabel}",
                        color = if (state.selectedMode == BuildMode.MY_EDITION) VortexPalette.LogWarn else accents.secondary,
                        icon = Icons.Rounded.Timer
                    )
                    if (state.selectedMode.requiresPersistentKeystore) {
                        StatusBadge(
                            text = "Persistent Keystore CI",
                            color = VortexPalette.LogOk,
                            icon = Icons.Rounded.Security
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                VortexGradientButton(
                    text = if (state.isBuilding) "Building with ${state.activeModel}..." else "Start AI Build",
                    onClick = onStartBuild,
                    isLoading = state.isBuilding,
                    enabled = !state.isBuilding,
                    icon = Icons.Rounded.RocketLaunch
                )

                Spacer(Modifier.height(8.dp))

                GlassPillButton(
                    text = "Open Live Console",
                    onClick = onOpenLive,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.Terminal,
                    tint = accents.primary
                )
            }
        }
    }
}

@Composable
private fun EngineToggleRow(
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
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = VortexPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = VortexPalette.TextSecondary,
                fontSize = 11.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF060A14),
                checkedTrackColor = accents.primary,
                uncheckedThumbColor = VortexPalette.TextSecondary,
                uncheckedTrackColor = Color(0xFF1E263D)
            )
        )
    }
}

@Composable
private fun BuildModeChip(
    mode: BuildMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(14.dp)
    val icon: ImageVector = when (mode) {
        BuildMode.PLUGIN -> Icons.Rounded.Extension
        BuildMode.MOD -> Icons.Rounded.Tune
        BuildMode.ANDROID_APP -> Icons.Rounded.PhoneAndroid
        BuildMode.GODOT_GAME -> Icons.Rounded.Memory
        BuildMode.SCRIPT -> Icons.Rounded.Code
        BuildMode.MY_EDITION -> Icons.Rounded.Tune
    }

    Surface(
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) accents.primary.copy(alpha = 0.18f) else Color(0xAA12192D),
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) accents.primary else Color.White.copy(alpha = 0.14f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accents.primary else VortexPalette.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(7.dp))
            Column {
                Text(
                    text = mode.shortLabel,
                    color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
                Text(
                    text = mode.timeoutShortLabel,
                    color = if (mode == BuildMode.MY_EDITION) VortexPalette.LogWarn else VortexPalette.TextMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun vortexTextFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
    focusedLabelColor = accent,
    unfocusedLabelColor = VortexPalette.TextSecondary,
    focusedTextColor = VortexPalette.TextPrimary,
    unfocusedTextColor = VortexPalette.TextPrimary,
    cursorColor = accent
)
