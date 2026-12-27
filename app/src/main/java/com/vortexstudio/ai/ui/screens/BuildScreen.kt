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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceGroup
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildScreen(
    state: VortexUiState,
    onSelectWorkspaceGroup: (WorkspaceGroup) -> Unit,
    onSelectMode: (BuildMode) -> Unit,
    onSelectPluginPlatform: (PluginPlatform) -> Unit,
    onSelectModLoader: (ModLoader) -> Unit,
    onSelectMinecraftVersion: (String) -> Unit,
    onSelectScriptRuntime: (ScriptRuntime) -> Unit,
    onSelectGodotPreset: (GodotGamePreset) -> Unit,
    onSelectGodotGraphicsTier: (GodotGraphicsTier) -> Unit,
    onToggleGodotRealismPreset: (GodotRealismPreset) -> Unit,
    onApplyStarterPrompt: () -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onToggleFallback: () -> Unit,
    onRepoNameChange: (String) -> Unit,
    onPromptChange: (String) -> Unit,
    onClearEdit: () -> Unit,
    onStartBuild: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    val activeGroup = state.selectedMode.workspaceGroup
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    val orderedModels = remember(state.modelPriorityOrder) {
        VortexDefaults.sanitizeModelOrder(state.modelPriorityOrder)
    }
    val fallbackQueue = remember(state.activeModel, orderedModels) {
        VortexDefaults.buildFallbackOrder(state.activeModel, orderedModels)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "workspace_selector") {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Workspace Target",
                            color = VortexPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accents.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accents.primary.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = state.selectedMode.timeoutShortLabel + " limit",
                            color = accents.primary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WorkspaceGroup.entries) { group ->
                        val selected = group == activeGroup
                        WorkspaceGroupChip(
                            group = group,
                            selected = selected,
                            icon = workspaceIcon(group),
                            onClick = { onSelectWorkspaceGroup(group) }
                        )
                    }
                }

                if (activeGroup == WorkspaceGroup.APP_GAME) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectablePill(
                            text = "Android App",
                            selected = state.selectedMode == BuildMode.ANDROID_APP,
                            icon = Icons.Rounded.PhoneAndroid,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMode(BuildMode.ANDROID_APP) }
                        )
                        SelectablePill(
                            text = "Godot 4 Game",
                            selected = state.selectedMode == BuildMode.GODOT_GAME,
                            icon = Icons.Rounded.Gamepad,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMode(BuildMode.GODOT_GAME) }
                        )
                    }
                }

                when (state.selectedMode) {
                    BuildMode.PLUGIN -> {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PluginPlatform.entries.forEach { platform ->
                                SmallOptionChip(
                                    label = platform.label,
                                    selected = state.workspaceConfig.pluginPlatform == platform,
                                    onClick = { onSelectPluginPlatform(platform) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        MinecraftVersionRow(
                            selectedVersion = state.workspaceConfig.minecraftVersion,
                            onSelectVersion = onSelectMinecraftVersion
                        )
                    }

                    BuildMode.MOD -> {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModLoader.entries.forEach { loader ->
                                SmallOptionChip(
                                    label = loader.label,
                                    selected = state.workspaceConfig.modLoader == loader,
                                    onClick = { onSelectModLoader(loader) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        MinecraftVersionRow(
                            selectedVersion = state.workspaceConfig.minecraftVersion,
                            onSelectVersion = onSelectMinecraftVersion
                        )
                    }

                    BuildMode.SCRIPT -> {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScriptRuntime.entries.forEach { runtime ->
                                SmallOptionChip(
                                    label = runtime.label,
                                    selected = state.workspaceConfig.scriptRuntime == runtime,
                                    onClick = { onSelectScriptRuntime(runtime) }
                                )
                            }
                        }
                    }

                    BuildMode.GODOT_GAME -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Game Preset",
                            color = VortexPalette.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GodotGamePreset.entries.forEach { preset ->
                                SmallOptionChip(
                                    label = preset.label,
                                    selected = state.workspaceConfig.godotPreset == preset,
                                    onClick = { onSelectGodotPreset(preset) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Graphics Tier",
                            color = VortexPalette.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GodotGraphicsTier.entries.forEach { tier ->
                                SmallOptionChip(
                                    label = tier.label,
                                    selected = state.workspaceConfig.godotGraphicsTier == tier,
                                    onClick = { onSelectGodotGraphicsTier(tier) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GodotRealismPreset.entries.forEach { preset ->
                                SmallOptionChip(
                                    label = preset.label,
                                    selected = preset in state.workspaceConfig.godotRealismPresets,
                                    onClick = { onToggleGodotRealismPreset(preset) }
                                )
                            }
                        }
                    }

                    BuildMode.ANDROID_APP, BuildMode.MY_EDITION -> Unit
                }
            }
        }

        item(key = "ai_engine_card") {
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
                            text = "AI Engine",
                            color = VortexPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (state.fallbackEnabled) accents.secondary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(
                            1.dp,
                            if (state.fallbackEnabled) accents.secondary.copy(alpha = 0.55f) else VortexPalette.GlassBorderSubtle
                        )
                    ) {
                        Text(
                            text = if (state.fallbackEnabled) "FALLBACK ON" else "SINGLE MODEL",
                            color = if (state.fallbackEnabled) accents.secondary else VortexPalette.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    val dropdownShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(dropdownShape)
                            .background(Color(0x990D1428))
                            .border(1.dp, accents.borderBrush, dropdownShape)
                            .clickable { modelDropdownExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            val rank = orderedModels.indexOf(state.activeModel).takeIf { it >= 0 }?.plus(1) ?: 1
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(accents.gradientBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#$rank",
                                    color = Color(0xFF050812),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Active Model",
                                    color = VortexPalette.TextMuted,
                                    fontSize = 10.5.sp
                                )
                                Text(
                                    text = state.activeModel,
                                    color = VortexPalette.TextPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Select AI model",
                            tint = accents.primary
                        )
                    }

                    DropdownMenu(
                        expanded = modelDropdownExpanded,
                        onDismissRequest = { modelDropdownExpanded = false },
                        modifier = Modifier
                            .background(Color(0xF511182E))
                            .border(1.dp, accents.borderBrush, RoundedCornerShape(12.dp))
                    ) {
                        orderedModels.forEachIndexed { index, model ->
                            val isSelected = model == state.activeModel
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "#${index + 1}",
                                            color = if (isSelected) accents.primary else VortexPalette.TextMuted,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            modifier = Modifier.width(24.dp)
                                        )
                                        Text(
                                            text = model,
                                            color = if (isSelected) accents.primary else VortexPalette.TextPrimary,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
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
                                    onSelectActiveModel(model)
                                    modelDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Fallback (429 / 503 Skip)",
                            color = VortexPalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        val nextFallback = fallbackQueue.getOrNull(1)
                        Text(
                            text = if (state.fallbackEnabled && nextFallback != null) {
                                "Next: $nextFallback"
                            } else {
                                "Stops immediately on model error"
                            },
                            color = VortexPalette.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = state.fallbackEnabled,
                        onCheckedChange = { onToggleFallback() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF050812),
                            checkedTrackColor = accents.primary,
                            uncheckedThumbColor = VortexPalette.TextSecondary,
                            uncheckedTrackColor = Color(0xFF1F2840)
                        )
                    )
                }
            }
        }

        item(key = "prompt_card") {
            GlassCard {
                if (state.editingProjectId != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accents.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accents.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Editing saved project",
                                color = accents.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(onClick = onClearEdit, modifier = Modifier.size(24.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel edit",
                                    tint = accents.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    label = { Text("Repository / Project Name") },
                    placeholder = { Text("e.g. vortex-neon-runner") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = vortexFieldColors(accents.primary)
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Build Prompt",
                        color = VortexPalette.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accents.secondary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accents.secondary.copy(alpha = 0.50f)),
                        modifier = Modifier.clickable { onApplyStarterPrompt() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = accents.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Starter Prompt",
                                color = accents.secondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    placeholder = { Text(state.selectedMode.placeholderHint, fontSize = 12.5.sp) },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth(),
                    colors = vortexFieldColors(accents.primary)
                )

                Spacer(Modifier.height(14.dp))

                VortexGradientButton(
                    text = if (state.isBuilding) "Building with ${state.activeModel}..." else "Generate & Push Build",
                    icon = Icons.Rounded.RocketLaunch,
                    isLoading = state.isBuilding,
                    enabled = !state.isBuilding,
                    onClick = onStartBuild
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun WorkspaceGroupChip(
    group: WorkspaceGroup,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (selected) accents.primary.copy(alpha = 0.16f) else Color(0x8810182E),
        border = if (selected) BorderStroke(1.2.dp, accents.borderBrush) else BorderStroke(1.dp, VortexPalette.GlassBorderSubtle),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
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
                    text = group.label,
                    color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1
                )
                Text(
                    text = group.subtitle,
                    color = VortexPalette.TextMuted,
                    fontSize = 9.5.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SelectablePill(
    text: String,
    selected: Boolean,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accents.primary.copy(alpha = 0.16f) else Color(0x660E162B),
        border = if (selected) BorderStroke(1.dp, accents.primary) else BorderStroke(1.dp, VortexPalette.GlassBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accents.primary else VortexPalette.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun SmallOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accents.primary.copy(alpha = 0.18f) else Color(0x660D1528),
        border = BorderStroke(
            1.dp,
            if (selected) accents.primary.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.14f)
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) accents.primary else VortexPalette.TextSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun MinecraftVersionRow(
    selectedVersion: String,
    onSelectVersion: (String) -> Unit
) {
    val accents = LocalVortexAccents.current
    val toolchain = remember(selectedVersion) { MinecraftJavaMapper.resolveToolchain(selectedVersion) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MinecraftJavaMapper.supportedVersions) { version ->
                SmallOptionChip(
                    label = "MC $version",
                    selected = version == selectedVersion,
                    onClick = { onSelectVersion(version) }
                )
            }
        }
        Text(
            text = "${toolchain.compatibilityNote} • Gradle ${toolchain.gradleVersion}",
            color = accents.primary.copy(alpha = 0.9f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun workspaceIcon(group: WorkspaceGroup): ImageVector {
    return when (group) {
        WorkspaceGroup.MINECRAFT_PLUGIN -> Icons.Rounded.Extension
        WorkspaceGroup.MINECRAFT_MOD -> Icons.Rounded.Code
        WorkspaceGroup.APP_GAME -> Icons.Rounded.PhoneAndroid
        WorkspaceGroup.SCRIPT_AUTOMATION -> Icons.Rounded.Terminal
        WorkspaceGroup.MY_EDITION -> Icons.Rounded.Security
    }
}

@Composable
private fun vortexFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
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
