package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.JavaRuntime
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceGroup
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildScreen(
    state: VortexUiState,
    onSelectWorkspaceGroup: (WorkspaceGroup) -> Unit,
    onSelectMode: (BuildMode) -> Unit,
    onUpdatePluginPlatform: (PluginPlatform) -> Unit,
    onUpdateModLoader: (ModLoader) -> Unit,
    onUpdateScriptRuntime: (ScriptRuntime) -> Unit,
    onUpdateMinecraftVersion: (String) -> Unit,
    onUpdateJavaRuntime: (JavaRuntime) -> Unit,
    onUpdateUniversalMode: (Boolean) -> Unit,
    onUpdateGodotGamePreset: (GodotGamePreset) -> Unit,
    onUpdateGodotGraphicsTier: (GodotGraphicsTier) -> Unit,
    onUpdateGodotRealismPreset: (GodotRealismPreset) -> Unit,
    onUpdateRepoName: (String) -> Unit,
    onUpdatePrompt: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onToggleFallback: (Boolean) -> Unit,
    onStartBuild: () -> Unit,
    onCancelEdit: () -> Unit
) {
    val accents = LocalVortexAccents.current
    var engineMenuExpanded by remember { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (engineMenuExpanded) 180f else 0f,
        animationSpec = tween(180),
        label = "engine_arrow"
    )
    val orderedModels = remember(state.modelPriorityOrder) {
        VortexDefaults.sanitizeModelOrder(state.modelPriorityOrder)
    }
    val activeSpec = remember(state.activeModel) {
        VortexDefaults.getModelSpec(state.activeModel)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.editingProjectId != null) {
            item {
                GlassCard(highlighted = true, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Editing project: ${state.repoNameInput}",
                            color = accents.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = onCancelEdit, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel Edit", tint = Color.White)
                        }
                    }
                }
            }
        }

        item {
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
                        Column {
                            Text(
                                text = "OPENROUTER AI ENGINE",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "${orderedModels.size} Free Models · Auto-Fallback ${if (state.fallbackEnabled) "ON" else "OFF"}",
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 10.sp
                            )
                        }
                    }
                    Switch(
                        checked = state.fallbackEnabled,
                        onCheckedChange = onToggleFallback,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accents.primary.copy(alpha = 0.7f),
                            uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                            uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                        )
                    )
                }

                Spacer(Modifier.height(10.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, accents.primary.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                            .clickable { engineMenuExpanded = true }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = activeSpec.displayName,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(accents.primary.copy(alpha = 0.22f))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = activeSpec.tierTag,
                                        color = accents.primary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Text(
                                text = activeSpec.role + if (activeSpec.apiModelId != activeSpec.id) " (${activeSpec.apiModelId})" else "",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Choose AI model",
                            tint = accents.primary,
                            modifier = Modifier.rotate(arrowRotation)
                        )
                    }

                    DropdownMenu(
                        expanded = engineMenuExpanded,
                        onDismissRequest = { engineMenuExpanded = false },
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .heightIn(max = 360.dp)
                            .background(Color(0xFF121A2E))
                    ) {
                        orderedModels.forEachIndexed { index, modelId ->
                            val spec = VortexDefaults.getModelSpec(modelId)
                            val selected = modelId == state.activeModel
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${index + 1}.",
                                                color = accents.primary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                            Text(
                                                text = spec.displayName,
                                                color = if (selected) accents.primary else Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontFamily = FontFamily.Monospace,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color.White.copy(alpha = 0.1f))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = spec.tierTag,
                                                    color = Color.White.copy(alpha = 0.8f),
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Text(
                                            text = spec.role + if (spec.apiModelId != spec.id) " → ${spec.apiModelId}" else "",
                                            color = Color.White.copy(alpha = 0.58f),
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = accents.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onSelectModel(modelId)
                                    engineMenuExpanded = false
                                }
                            )
                            if (index < orderedModels.lastIndex) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = "WORKSPACE",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkspaceGroup.entries.forEach { group ->
                        val selected = state.selectedMode.workspaceGroup == group
                        SelectableChip(
                            text = group.label,
                            selected = selected,
                            onClick = { onSelectWorkspaceGroup(group) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode.workspaceGroup == WorkspaceGroup.APP_GAME,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectableChip(
                                text = "Android App",
                                selected = state.selectedMode == BuildMode.ANDROID_APP,
                                onClick = { onSelectMode(BuildMode.ANDROID_APP) }
                            )
                            SelectableChip(
                                text = "Godot 4 3D",
                                selected = state.selectedMode == BuildMode.GODOT_GAME,
                                onClick = { onSelectMode(BuildMode.GODOT_GAME) }
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode == BuildMode.PLUGIN,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PluginPlatform.entries.forEach { platform ->
                                SelectableChip(
                                    text = platform.label,
                                    selected = state.workspaceConfig.pluginPlatform == platform,
                                    onClick = { onUpdatePluginPlatform(platform) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Universal Mode (MC 1.16.5 – 26.x)",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp
                            )
                            Switch(
                                checked = state.workspaceConfig.universalMode,
                                onCheckedChange = onUpdateUniversalMode
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode == BuildMode.MOD,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModLoader.entries.forEach { loader ->
                                SelectableChip(
                                    text = loader.label,
                                    selected = state.workspaceConfig.modLoader == loader,
                                    onClick = { onUpdateModLoader(loader) }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode == BuildMode.PLUGIN || state.selectedMode == BuildMode.MOD,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            JavaRuntime.entries.forEach { rt ->
                                SelectableChip(
                                    text = rt.label,
                                    selected = state.workspaceConfig.selectedJavaRuntime == rt,
                                    onClick = { onUpdateJavaRuntime(rt) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.workspaceConfig.selectedJavaRuntime.minecraftVersions.forEach { ver ->
                                SelectableChip(
                                    text = ver,
                                    selected = state.workspaceConfig.minecraftVersion == ver,
                                    onClick = { onUpdateMinecraftVersion(ver) }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode == BuildMode.GODOT_GAME,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GodotGamePreset.entries.forEach { preset ->
                                SelectableChip(
                                    text = preset.label,
                                    selected = state.workspaceConfig.godotGamePreset == preset,
                                    onClick = { onUpdateGodotGamePreset(preset) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GodotGraphicsTier.entries.forEach { tier ->
                                SelectableChip(
                                    text = tier.label,
                                    selected = state.workspaceConfig.godotGraphicsTier == tier,
                                    onClick = { onUpdateGodotGraphicsTier(tier) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GodotRealismPreset.entries.forEach { style ->
                                SelectableChip(
                                    text = style.label,
                                    selected = state.workspaceConfig.godotRealismPreset == style,
                                    onClick = { onUpdateGodotRealismPreset(style) }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode == BuildMode.SCRIPT,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScriptRuntime.entries.forEach { rt ->
                                SelectableChip(
                                    text = rt.label,
                                    selected = state.workspaceConfig.scriptRuntime == rt,
                                    onClick = { onUpdateScriptRuntime(rt) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = "PROJECT & PROMPT",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onUpdateRepoName,
                    label = { Text("Repository / Project Name") },
                    placeholder = { Text("my-awesome-app") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.55f),
                        cursorColor = accents.primary
                    )
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onUpdatePrompt,
                    label = { Text("Describe what to build") },
                    placeholder = { Text(state.selectedMode.placeholderHint) },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.55f),
                        cursorColor = accents.primary
                    )
                )
                Spacer(Modifier.height(12.dp))
                VortexGradientButton(
                    text = if (state.isBuilding) "Generating via ${state.activeModel}..." else "BUILD WITH OPENROUTER",
                    onClick = onStartBuild,
                    enabled = !state.isBuilding,
                    isLoading = state.isBuilding,
                    icon = if (state.isBuilding) Icons.Rounded.AutoAwesome else Icons.Rounded.RocketLaunch
                )
            }
        }
    }
}

@Composable
private fun SelectableChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) accents.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (selected) accents.primary else Color.White.copy(alpha = 0.14f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
