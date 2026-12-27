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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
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
    val activeGroup = state.selectedMode.workspaceGroup
    val cfg = state.workspaceConfig
    val toolchain = remember(cfg.minecraftVersion) {
        MinecraftJavaMapper.resolveToolchain(cfg.minecraftVersion)
    }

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
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AI Model & Engine",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = VortexPalette.TextPrimary
                        )
                    }

                    Box {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF141B30),
                            border = BorderStroke(1.dp, accents.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.clickable { modelMenuExpanded = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.activeModel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accents.primary
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Choose model",
                                    tint = accents.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = modelMenuExpanded,
                            onDismissRequest = { modelMenuExpanded = false }
                        ) {
                            VortexDefaults.availableModels.forEach { model ->
                                DropdownMenuItem(
                                    text = { Text(model, fontSize = 13.sp) },
                                    trailingIcon = {
                                        if (model == state.activeModel) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = accents.primary)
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
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToggleRowCompact(
                        label = "Smart Fallback",
                        checked = state.fallbackEnabled,
                        onCheckedChange = { onToggleFallback() }
                    )
                    ToggleRowCompact(
                        label = "Auto-Fix CI",
                        checked = state.autoFixEnabled,
                        onCheckedChange = { onToggleAutoFix() }
                    )
                }
            }
        }

        item(key = "workspace_mode_card") {
            GlassCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Workspace Mode",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = VortexPalette.TextPrimary
                    )
                    Text(
                        text = state.selectedMode.targetTag,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accents.primary
                    )
                }

                Spacer(Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WorkspaceGroup.entries, key = { it.name }) { group ->
                        val selected = group == activeGroup
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) accents.primary.copy(alpha = 0.18f) else Color(0xFF10172A),
                            border = BorderStroke(
                                1.dp,
                                if (selected) accents.primary else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.clickable { onSelectWorkspaceGroup(group) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = groupIcon(group),
                                    contentDescription = null,
                                    tint = if (selected) accents.primary else VortexPalette.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                Column {
                                    Text(
                                        text = group.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextSecondary
                                    )
                                    Text(
                                        text = group.subtitle,
                                        fontSize = 10.sp,
                                        color = VortexPalette.TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "dynamic_workspace_config") {
            GlassCard(cornerRadius = 20.dp) {
                when (activeGroup) {
                    WorkspaceGroup.MINECRAFT_PLUGIN -> {
                        SectionHeader("Plugin Platform & MC-Java Toolchain")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PluginPlatform.entries.forEach { platform ->
                                SelectableChip(
                                    text = platform.label,
                                    selected = cfg.pluginPlatform == platform,
                                    onClick = { onSelectPluginPlatform(platform) }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        MinecraftVersionSelector(
                            selectedVersion = cfg.minecraftVersion,
                            toolchainLabel = toolchain.label,
                            compatibilityNote = toolchain.compatibilityNote,
                            onSelectVersion = onSelectMinecraftVersion
                        )
                    }

                    WorkspaceGroup.MINECRAFT_MOD -> {
                        SectionHeader("Mod Loader & MC-Java Toolchain")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModLoader.entries.forEach { loader ->
                                SelectableChip(
                                    text = loader.label,
                                    selected = cfg.modLoader == loader,
                                    onClick = { onSelectModLoader(loader) }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        MinecraftVersionSelector(
                            selectedVersion = cfg.minecraftVersion,
                            toolchainLabel = toolchain.label,
                            compatibilityNote = toolchain.compatibilityNote,
                            onSelectVersion = onSelectMinecraftVersion
                        )
                    }

                    WorkspaceGroup.APP_GAME -> {
                        SectionHeader("App / 3D Game Target")
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TargetSubToggle(
                                label = "Android App",
                                subtitle = "Jetpack Compose",
                                icon = Icons.Rounded.PhoneAndroid,
                                selected = state.selectedMode == BuildMode.ANDROID_APP,
                                onClick = { onSelectMode(BuildMode.ANDROID_APP) },
                                modifier = Modifier.weight(1f)
                            )
                            TargetSubToggle(
                                label = "Godot 4 Game",
                                subtitle = "3D / 2D Export APK",
                                icon = Icons.Rounded.Gamepad,
                                selected = state.selectedMode == BuildMode.GODOT_GAME,
                                onClick = { onSelectMode(BuildMode.GODOT_GAME) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (state.selectedMode == BuildMode.GODOT_GAME) {
                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Spacer(Modifier.height(12.dp))

                            SectionHeader("Godot 4 Game Preset")
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GodotGamePreset.entries.forEach { preset ->
                                    SelectableChip(
                                        text = preset.label,
                                        selected = cfg.godotPreset == preset,
                                        onClick = { onSelectGodotPreset(preset) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            SectionHeader("Graphics Quality (Low-End Phone Optimization)")
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                GodotGraphicsTier.entries.forEach { tier ->
                                    SelectableChip(
                                        text = tier.shortLabel,
                                        selected = cfg.godotGraphicsTier == tier,
                                        onClick = { onSelectGodotGraphicsTier(tier) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = cfg.godotGraphicsTier.description,
                                fontSize = 11.sp,
                                color = VortexPalette.TextMuted
                            )

                            Spacer(Modifier.height(12.dp))
                            SectionHeader("Realism Presets (Procedural Shaders & FX)")
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GodotRealismPreset.entries.forEach { preset ->
                                    SelectableChip(
                                        text = preset.label,
                                        selected = preset in cfg.godotRealismPresets,
                                        onClick = { onToggleGodotRealismPreset(preset) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            InfoPillBanner(
                                text = "Headless Godot 4.3 Android Export + Procedural 3D Meshes + Touch Controls + Offline Bots"
                            )
                        } else {
                            Spacer(Modifier.height(10.dp))
                            InfoPillBanner(
                                text = "JDK 17 • Gradle 8.9 • Persistent Release Keystore Signing"
                            )
                        }
                    }

                    WorkspaceGroup.SCRIPT_AUTOMATION -> {
                        SectionHeader("Automation Runtime")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScriptRuntime.entries.forEach { runtime ->
                                SelectableChip(
                                    text = runtime.label,
                                    selected = cfg.scriptRuntime == runtime,
                                    onClick = { onSelectScriptRuntime(runtime) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        InfoPillBanner(
                            text = "CI syntax validation + unit tests + release tarball artifact"
                        )
                    }

                    WorkspaceGroup.MY_EDITION -> {
                        SectionHeader("My Edition (Custom MC Java Launcher)")
                        Spacer(Modifier.height(8.dp))
                        MinecraftVersionSelector(
                            selectedVersion = cfg.minecraftVersion,
                            toolchainLabel = "Launcher APK • Target MC Java ${toolchain.javaVersion}",
                            compatibilityNote = "30m extended AI timeout + persistent release keystore",
                            onSelectVersion = onSelectMinecraftVersion
                        )
                    }
                }
            }
        }

        item(key = "project_spec_card") {
            GlassCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Project Specification",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = VortexPalette.TextPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accents.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accents.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.clickable { onApplyStarterPrompt() }
                        ) {
                            Text(
                                text = "Load Preset",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accents.primary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = onClearForm, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Clear form",
                                tint = VortexPalette.TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    label = { Text("GitHub Repository Name") },
                    placeholder = { Text("e.g. NeonDrift3D or owner/repo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = vortexFieldColors()
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    label = { Text("Build Prompt") },
                    placeholder = { Text(state.selectedMode.placeholderHint) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                    colors = vortexFieldColors()
                )

                Spacer(Modifier.height(14.dp))

                VortexGradientButton(
                    text = if (state.isBuilding) "Building & Pushing..." else "Generate & Push to GitHub",
                    onClick = onStartBuild,
                    enabled = !state.isBuilding,
                    isLoading = state.isBuilding,
                    icon = Icons.Rounded.RocketLaunch
                )
            }
        }

        state.buildSuccessBadge?.let { badge ->
            item(key = "build_success_banner") {
                GlassCard(highlighted = true, cornerRadius = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = VortexPalette.LogOk,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = badge,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = VortexPalette.TextPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Tap to open Live CI console",
                                fontSize = 11.sp,
                                color = accents.primary,
                                modifier = Modifier.clickable { onOpenLive() }
                            )
                        }
                        IconButton(onClick = onDismissSuccess, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = VortexPalette.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinecraftVersionSelector(
    selectedVersion: String,
    toolchainLabel: String,
    compatibilityNote: String,
    onSelectVersion: (String) -> Unit
) {
    val accents = LocalVortexAccents.current
    SectionHeader("Minecraft Version (Auto Java Mapping)")
    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        MinecraftJavaMapper.supportedVersions.forEach { ver ->
            SelectableChip(
                text = ver,
                selected = selectedVersion == ver,
                onClick = { onSelectVersion(ver) }
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accents.primary.copy(alpha = 0.1f))
            .border(1.dp, accents.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Column {
            Text(
                text = "Auto Toolchain: $toolchainLabel",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = accents.primary
            )
            Text(
                text = compatibilityNote,
                fontSize = 10.5.sp,
                color = VortexPalette.TextSecondary
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = VortexPalette.TextSecondary
    )
}

@Composable
private fun SelectableChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accents.primary.copy(alpha = 0.18f) else Color(0xFF10172A),
        border = BorderStroke(1.dp, if (selected) accents.primary else Color.White.copy(alpha = 0.12f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) accents.primary else VortexPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TargetSubToggle(
    label: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accents.primary.copy(alpha = 0.18f) else Color(0xFF10172A),
        border = BorderStroke(1.dp, if (selected) accents.primary else Color.White.copy(alpha = 0.12f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accents.primary else VortexPalette.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextSecondary
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = VortexPalette.TextMuted
                )
            }
        }
    }
}

@Composable
private fun InfoPillBanner(text: String) {
    val accents = LocalVortexAccents.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(accents.secondary.copy(alpha = 0.10f))
            .border(1.dp, accents.secondary.copy(alpha = 0.30f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            color = VortexPalette.TextSecondary
        )
    }
}

@Composable
private fun ToggleRowCompact(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accents = LocalVortexAccents.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = VortexPalette.TextSecondary
        )
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF060A14),
                checkedTrackColor = accents.primary
            )
        )
    }
}

@Composable
private fun vortexFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalVortexAccents.current.primary,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
    focusedLabelColor = LocalVortexAccents.current.primary,
    unfocusedLabelColor = VortexPalette.TextSecondary,
    focusedTextColor = VortexPalette.TextPrimary,
    unfocusedTextColor = VortexPalette.TextPrimary,
    cursorColor = LocalVortexAccents.current.primary,
    focusedContainerColor = Color(0xFF0B1020),
    unfocusedContainerColor = Color(0xFF0B1020)
)

private fun groupIcon(group: WorkspaceGroup): ImageVector {
    return when (group) {
        WorkspaceGroup.MINECRAFT_PLUGIN -> Icons.Rounded.Extension
        WorkspaceGroup.MINECRAFT_MOD -> Icons.Rounded.Memory
        WorkspaceGroup.APP_GAME -> Icons.Rounded.Gamepad
        WorkspaceGroup.SCRIPT_AUTOMATION -> Icons.Rounded.Code
        WorkspaceGroup.MY_EDITION -> Icons.Rounded.Security
    }
}
