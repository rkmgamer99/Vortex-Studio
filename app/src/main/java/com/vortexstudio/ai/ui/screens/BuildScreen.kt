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
    onRepoNameChange: (String) -> Unit,
    onPromptChange: (String) -> Unit,
    onStartBuild: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var versionMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ========================================== //
        // 1. WORKSPACE / TARGET SELECTOR
        // ========================================== //
        item(key = "card_workspace") {
            GlassCard(highlighted = true) {
                Text("Workspace Target", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = VortexPalette.TextPrimary)
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(WorkspaceGroup.entries.toTypedArray(), key = { it.name }) { group ->
                        val isSelected = state.selectedMode.workspaceGroup == group
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectWorkspaceGroup(group) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) accents.primary.copy(alpha = 0.20f) else Color(0x330C1224),
                            border = BorderStroke(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.10f))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(group.label, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = if (isSelected) Color.White else VortexPalette.TextPrimary)
                                Text(group.subtitle, fontSize = 10.sp, color = VortexPalette.TextSecondary)
                            }
                        }
                    }
                }

                // Sub-mode pills for App/Game
                if (state.selectedMode.workspaceGroup == WorkspaceGroup.APP_GAME) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModeChip(
                            label = "Android App (Compose)",
                            icon = Icons.rounded.PhoneAndroid,
                            isSelected = state.selectedMode == BuildMode.ANDROID_APP,
                            onClick = { onSelectMode(BuildMode.ANDROID_APP) }
                        )
                        ModeChip(
                            label = "Godot 4 3D Game",
                            icon = Icons.rounded.Gamepad,
                            isSelected = state.selectedMode == BuildMode.GODOT_GAME,
                            onClick = { onSelectMode(BuildMode.GODOT_GAME) }
                        )
                    }
                }
            }
        }

        // ========================================== //
        // 2. AI ENGINE & PRIORITY SELECTOR CARD
        // ========================================== //
        item(key = "card_ai_engine") {
            GlassCard(highlighted = false) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.rounded.AutoAwesome, contentDescription = null, tint = accents.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI Engine & Priority", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = VortexPalette.TextPrimary)
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accents.primary.copy(alpha = 0.16f),
                        border = BorderStroke(0.5.dp, accents.primary.copy(alpha = 0.4f))
                    ) {
                        Text("Auto-Fallback Ready", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accents.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Sleek glass dropdown selector matching the Java toolchain selector style
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { modelMenuExpanded = true },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x380C142A),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("ACTIVE MODEL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = VortexPalette.TextMuted)
                                Text(state.activeModel, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Icon(Icons.rounded.ExpandMore, contentDescription = "Select model", tint = accents.primary)
                        }
                    }

                    DropdownMenu(
                        expanded = modelMenuExpanded,
                        onDismissRequest = { modelMenuExpanded = false },
                        modifier = Modifier
                            .background(Color(0xF00B1020))
                            .border(1.dp, accents.primary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    ) {
                        state.modelPriorityOrder.forEachIndexed { idx, model ->
                            val isSelected = model == state.activeModel
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("#${idx + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accents.primary, modifier = Modifier.width(28.dp))
                                        Text(model, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, color = if (isSelected) accents.primary else VortexPalette.TextPrimary)
                                    }
                                },
                                trailingIcon = if (isSelected) {
                                    { Icon(Icons.rounded.Check, contentDescription = null, tint = accents.primary, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    onSelectActiveModel(model)
                                    modelMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Auto-Fallback Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x220A1020))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Fallback (429 / 503 Skip)", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = VortexPalette.TextPrimary)
                        Text("Auto switches through priority order on quota / outage errors", fontSize = 10.5.sp, color = VortexPalette.TextSecondary)
                    }
                    Switch(
                        checked = state.fallbackEnabled,
                        onCheckedChange = { onToggleFallback() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accents.primary,
                            uncheckedTrackColor = Color(0xFF1E283E),
                            uncheckedThumbColor = VortexPalette.TextMuted
                        )
                    )
                }
            }
        }

        // ========================================== //
        // 3. TARGET-SPECIFIC WORKSPACE CONFIGURATOR
        // ========================================== //
        when (state.selectedMode) {
            BuildMode.PLUGIN -> {
                item(key = "cfg_plugin") {
                    GlassCard(highlighted = false) {
                        Text("Minecraft Plugin Platform & Java Version", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = VortexPalette.TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PluginPlatform.entries.forEach { platform ->
                                ModeChip(
                                    label = platform.label,
                                    icon = Icons.rounded.Extension,
                                    isSelected = state.workspaceConfig.pluginPlatform == platform,
                                    onClick = { onSelectPluginPlatform(platform) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        MinecraftVersionDropdown(
                            selectedVersion = state.workspaceConfig.minecraftVersion,
                            expanded = versionMenuExpanded,
                            onExpandChange = { versionMenuExpanded = it },
                            onSelectVersion = onSelectMinecraftVersion
                        )
                    }
                }
            }
            BuildMode.MOD -> {
                item(key = "cfg_mod") {
                    GlassCard(highlighted = false) {
                        Text("Minecraft ModLoader & Java Toolchain", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = VortexPalette.TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModLoader.entries.forEach { loader ->
                                ModeChip(
                                    label = loader.label,
                                    icon = Icons.rounded.Memory,
                                    isSelected = state.workspaceConfig.modLoader == loader,
                                    onClick = { onSelectModLoader(loader) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        MinecraftVersionDropdown(
                            selectedVersion = state.workspaceConfig.minecraftVersion,
                            expanded = versionMenuExpanded,
                            onExpandChange = { versionMenuExpanded = it },
                            onSelectVersion = onSelectMinecraftVersion
                        )
                    }
                }
            }
            BuildMode.GODOT_GAME -> {
                item(key = "cfg_godot") {
                    GlassCard(highlighted = false) {
                        Text("Godot 4 3D Game Presets", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = VortexPalette.TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GodotGamePreset.entries.toTypedArray(), key = { it.name }) { preset ->
                                val isSelected = state.workspaceConfig.godotPreset == preset
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectGodotPreset(preset) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) accents.primary.copy(alpha = 0.20f) else Color(0x330C1224),
                                    border = BorderStroke(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.10f))
                                ) {
                                    Text(preset.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (isSelected) Color.White else VortexPalette.TextSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        VortexGradientButton(
                            text = "Apply Starter Prompt for ${state.workspaceConfig.godotPreset.label}",
                            icon = Icons.rounded.AutoAwesome,
                            onClick = onApplyStarterPrompt
                        )
                    }
                }
            }
            BuildMode.SCRIPT -> {
                item(key = "cfg_script") {
                    GlassCard(highlighted = false) {
                        Text("Automation Runtime", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = VortexPalette.TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScriptRuntime.entries.forEach { runtime ->
                                ModeChip(
                                    label = runtime.label,
                                    icon = Icons.rounded.Terminal,
                                    isSelected = state.workspaceConfig.scriptRuntime == runtime,
                                    onClick = { onSelectScriptRuntime(runtime) }
                                )
                            }
                        }
                    }
                }
            }
            BuildMode.ANDROID_APP, BuildMode.MY_EDITION -> {
                item(key = "cfg_app") {
                    GlassCard(highlighted = false) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.rounded.Security, contentDescription = null, tint = accents.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Persistent Keystore In-Place Updates", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = VortexPalette.TextPrimary)
                        }
                        Text(
                            "CI pipeline automatically restores persistent release keystore so subsequent builds install directly without uninstalling.",
                            fontSize = 11.5.sp,
                            color = VortexPalette.TextSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // ========================================== //
        // 4. PROJECT NAME & PROMPT INPUT
        // ========================================== //
        item(key = "card_inputs") {
            GlassCard(highlighted = false) {
                Text("Repository / Project Name", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = VortexPalette.TextPrimary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("MyAwesomeProject", color = VortexPalette.TextMuted, fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedContainerColor = Color(0x66080D1A),
                        unfocusedContainerColor = Color(0x44080D1A)
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(14.dp))

                Text("Architecture & Feature Prompt", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = VortexPalette.TextPrimary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    placeholder = { Text(state.selectedMode.placeholderHint, color = VortexPalette.TextMuted, fontSize = 12.5.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        focusedBorderColor = accents.secondary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedContainerColor = Color(0x66080D1A),
                        unfocusedContainerColor = Color(0x44080D1A)
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(16.dp))

                VortexGradientButton(
                    text = if (state.isBuilding) "Building Architecture..." else "Generate & Build Project",
                    icon = Icons.rounded.RocketLaunch,
                    isLoading = state.isBuilding,
                    enabled = !state.isBuilding && state.promptInput.isNotBlank(),
                    onClick = onStartBuild
                )
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) accents.primary.copy(alpha = 0.22f) else Color(0x33090F1E),
        border = BorderStroke(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.10f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (isSelected) accents.primary else VortexPalette.TextMuted, modifier = Modifier.size(15.dp))
            Text(label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, color = if (isSelected) Color.White else VortexPalette.TextSecondary)
        }
    }
}

@Composable
private fun MinecraftVersionDropdown(
    selectedVersion: String,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onSelectVersion: (String) -> Unit
) {
    val accents = LocalVortexAccents.current
    val toolchain = MinecraftJavaMapper.resolveToolchain(selectedVersion)

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onExpandChange(true) },
            shape = RoundedCornerShape(10.dp),
            color = Color(0x380C142A),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("MINECRAFT VERSION & TOOLCHAIN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = VortexPalette.TextMuted)
                    Text("MC $selectedVersion ➔ Java ${toolchain.javaVersion} (Gradle ${toolchain.gradleVersion})", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Icon(Icons.rounded.ExpandMore, contentDescription = null, tint = accents.primary)
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandChange(false) },
            modifier = Modifier
                .background(Color(0xF00B1020))
                .border(1.dp, accents.primary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
        ) {
            MinecraftJavaMapper.supportedMinecraftVersions.forEach { ver ->
                val tc = MinecraftJavaMapper.resolveToolchain(ver)
                DropdownMenuItem(
                    text = {
                        Column {
                            Text("Minecraft $ver", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (ver == selectedVersion) accents.primary else VortexPalette.TextPrimary)
                            Text("Java ${tc.javaVersion} | Gradle ${tc.gradleVersion}", fontSize = 10.5.sp, color = VortexPalette.TextMuted)
                        }
                    },
                    trailingIcon = if (ver == selectedVersion) {
                        { Icon(Icons.rounded.Check, contentDescription = null, tint = accents.primary, modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = {
                        onSelectVersion(ver)
                        onExpandChange(false)
                    }
                )
            }
        }
    }
}
