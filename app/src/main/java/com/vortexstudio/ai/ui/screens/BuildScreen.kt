package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.JavaRuntime
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import com.vortexstudio.ai.model.WorkspaceGroup
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.GlassPillButton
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
    onSelectJavaRuntime: (JavaRuntime) -> Unit,
    onSelectMinecraftVersion: (String) -> Unit,
    onToggleUniversalMode: () -> Unit,
    onSelectScriptRuntime: (ScriptRuntime) -> Unit,
    onSelectGodotPreset: (GodotGamePreset) -> Unit,
    onSelectGodotGraphicsTier: (GodotGraphicsTier) -> Unit,
    onToggleGodotRealismPreset: (GodotRealismPreset) -> Unit,
    onApplyStarterPrompt: () -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onToggleFallback: () -> Unit,
    onRepoNameChange: (String) -> Unit,
    onPromptChange: (String) -> Unit,
    onClearEditingProject: () -> Unit,
    onStartBuild: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    val activeGroup = state.selectedMode.workspaceGroup
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accents.primary,
        unfocusedBorderColor = Color(0x38FFFFFF),
        focusedContainerColor = Color(0x800B1122),
        unfocusedContainerColor = Color(0x660B1122),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = accents.primary,
        focusedLabelColor = accents.primary,
        unfocusedLabelColor = VortexPalette.TextSecondary
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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
                            text = "AI ENGINE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accents.primary,
                            letterSpacing = 1.4.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Auto-Fallback",
                            fontSize = 11.sp,
                            color = VortexPalette.TextSecondary
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = state.fallbackEnabled,
                            onCheckedChange = { onToggleFallback() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF060A14),
                                checkedTrackColor = accents.primary,
                                uncheckedThumbColor = VortexPalette.TextSecondary,
                                uncheckedTrackColor = Color(0x33FFFFFF)
                            )
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x880B1122))
                            .border(1.dp, Color(0x36FFFFFF), RoundedCornerShape(12.dp))
                            .clickable { modelDropdownExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Active Gemini Model",
                                fontSize = 10.sp,
                                color = VortexPalette.TextSecondary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = state.activeModel,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Select model",
                            tint = accents.primary
                        )
                    }

                    DropdownMenu(
                        expanded = modelDropdownExpanded,
                        onDismissRequest = { modelDropdownExpanded = false },
                        modifier = Modifier
                            .background(Color(0xFF10182E))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    ) {
                        VortexDefaults.sanitizeModelOrder(state.modelPriorityOrder).forEach { model ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = model,
                                            color = if (model == state.activeModel) accents.primary else Color.White,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 13.sp,
                                            fontWeight = if (model == state.activeModel) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (model == state.activeModel) {
                                            Spacer(Modifier.width(8.dp))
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
            }
        }

        item(key = "workspace_selector") {
            GlassCard {
                Text(
                    text = "WORKSPACE TARGET",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = VortexPalette.TextSecondary,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkspaceGroup.entries.forEach { group ->
                        GlassPillButton(
                            text = group.label,
                            selected = activeGroup == group,
                            onClick = { onSelectWorkspaceGroup(group) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = activeGroup.subtitle,
                    fontSize = 12.sp,
                    color = accents.primary
                )
            }
        }

        if (state.selectedMode == BuildMode.PLUGIN || state.selectedMode == BuildMode.MOD) {
            item(key = "minecraft_config_card") {
                MinecraftVersionConfigCard(
                    mode = state.selectedMode,
                    config = state.workspaceConfig,
                    onSelectPluginPlatform = onSelectPluginPlatform,
                    onSelectModLoader = onSelectModLoader,
                    onSelectJavaRuntime = onSelectJavaRuntime,
                    onSelectMinecraftVersion = onSelectMinecraftVersion,
                    onToggleUniversalMode = onToggleUniversalMode
                )
            }
        }

        if (activeGroup == WorkspaceGroup.APP_GAME) {
            item(key = "app_game_config") {
                GlassCard {
                    Text(
                        text = "APP / GAME ENGINE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = VortexPalette.TextSecondary,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPillButton(
                            text = "Android App",
                            selected = state.selectedMode == BuildMode.ANDROID_APP,
                            onClick = { onSelectMode(BuildMode.ANDROID_APP) }
                        )
                        GlassPillButton(
                            text = "Godot 4 3D",
                            selected = state.selectedMode == BuildMode.GODOT_GAME,
                            onClick = { onSelectMode(BuildMode.GODOT_GAME) }
                        )
                    }

                    AnimatedVisibility(visible = state.selectedMode == BuildMode.GODOT_GAME) {
                        Column(modifier = Modifier.padding(top = 14.dp)) {
                            Text(
                                text = "GAME PRESET",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = VortexPalette.TextSecondary,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GodotGamePreset.entries.forEach { preset ->
                                    GlassPillButton(
                                        text = preset.label,
                                        selected = state.workspaceConfig.godotGamePreset == preset,
                                        onClick = { onSelectGodotPreset(preset) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "GRAPHICS TIER",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = VortexPalette.TextSecondary,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GodotGraphicsTier.entries.forEach { tier ->
                                    GlassPillButton(
                                        text = tier.label,
                                        selected = state.workspaceConfig.godotGraphicsTier == tier,
                                        onClick = { onSelectGodotGraphicsTier(tier) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "REALISM FX",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = VortexPalette.TextSecondary,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GodotRealismPreset.entries.forEach { fx ->
                                    GlassPillButton(
                                        text = fx.label,
                                        selected = fx in state.workspaceConfig.godotRealismPresets,
                                        onClick = { onToggleGodotRealismPreset(fx) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accents.primary.copy(alpha = 0.14f))
                                    .border(1.dp, accents.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .clickable(onClick = onApplyStarterPrompt)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = accents.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Insert ${state.workspaceConfig.godotGamePreset.label} Starter Prompt",
                                    color = accents.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.selectedMode == BuildMode.SCRIPT) {
            item(key = "script_config") {
                GlassCard {
                    Text(
                        text = "SCRIPT RUNTIME",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = VortexPalette.TextSecondary,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScriptRuntime.entries.forEach { runtime ->
                            GlassPillButton(
                                text = runtime.label,
                                selected = state.workspaceConfig.scriptRuntime == runtime,
                                onClick = { onSelectScriptRuntime(runtime) }
                            )
                        }
                    }
                }
            }
        }

        if (state.selectedMode == BuildMode.MY_EDITION) {
            item(key = "my_edition_banner") {
                GlassCard(highlighted = true) {
                    Text(
                        text = "MY EDITION • CUSTOM LAUNCHER MODE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accents.primary,
                        letterSpacing = 1.3.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Extended 30-minute AI timeout enabled with persistent signing keystore directives for seamless APK updates.",
                        fontSize = 12.sp,
                        color = VortexPalette.TextSecondary,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        item(key = "project_inputs") {
            GlassCard {
                if (state.editingProjectId != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accents.secondary.copy(alpha = 0.16f))
                            .border(1.dp, accents.secondary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Editing existing project • updates keep same repo",
                            fontSize = 11.5.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                        IconButton(
                            onClick = onClearEditingProject,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel edit",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "PROJECT SPECIFICATION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = VortexPalette.TextSecondary,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    label = { Text("Repository / Project Name") },
                    placeholder = { Text("e.g. VortexEconomyPlugin") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = textFieldColors
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    label = { Text("Build Prompt") },
                    placeholder = { Text(state.selectedMode.placeholderHint) },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = textFieldColors
                )

                Spacer(Modifier.height(16.dp))

                VortexGradientButton(
                    text = if (state.editingProjectId != null) "Update & Rebuild Project" else "Forge & Push to GitHub",
                    icon = Icons.Rounded.RocketLaunch,
                    isLoading = state.isBuilding,
                    enabled = !state.isBuilding,
                    onClick = onStartBuild
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinecraftVersionConfigCard(
    mode: BuildMode,
    config: WorkspaceBuildConfig,
    onSelectPluginPlatform: (PluginPlatform) -> Unit,
    onSelectModLoader: (ModLoader) -> Unit,
    onSelectJavaRuntime: (JavaRuntime) -> Unit,
    onSelectMinecraftVersion: (String) -> Unit,
    onToggleUniversalMode: () -> Unit
) {
    val accents = LocalVortexAccents.current
    var javaExpanded by remember { mutableStateOf(false) }
    var mcExpanded by remember { mutableStateOf(false) }

    val isUniversal = config.universalMode
    val controlsAlpha by animateFloatAsState(
        targetValue = if (isUniversal) 0.40f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "mc_controls_alpha"
    )
    val universalBorderColor by animateColorAsState(
        targetValue = if (isUniversal) accents.primary.copy(alpha = 0.72f) else Color(0x30FFFFFF),
        animationSpec = tween(durationMillis = 220),
        label = "universal_border"
    )
    val universalBgColor by animateColorAsState(
        targetValue = if (isUniversal) accents.primary.copy(alpha = 0.14f) else Color(0x550B1122),
        animationSpec = tween(durationMillis = 220),
        label = "universal_bg"
    )
    val javaChevronRotation by animateFloatAsState(
        targetValue = if (javaExpanded && !isUniversal) 180f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "java_chevron"
    )
    val mcChevronRotation by animateFloatAsState(
        targetValue = if (mcExpanded && !isUniversal) 180f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "mc_chevron"
    )

    val selectedJava = config.selectedJavaRuntime
    val filteredVersions = remember(selectedJava) {
        MinecraftJavaMapper.versionsForJava(selectedJava)
    }
    val resolvedMcVersion = remember(selectedJava, config.minecraftVersion) {
        MinecraftJavaMapper.coerceVersionForJava(selectedJava, config.minecraftVersion)
    }
    val toolchain = remember(resolvedMcVersion, selectedJava, isUniversal) {
        MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = resolvedMcVersion,
            javaRuntime = selectedJava,
            universalMode = isUniversal
        )
    }

    GlassCard(highlighted = isUniversal) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (mode == BuildMode.PLUGIN) "PLUGIN PLATFORM & VERSION" else "MOD LOADER & VERSION",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = VortexPalette.TextSecondary,
                letterSpacing = 1.4.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (isUniversal) accents.primary.copy(alpha = 0.18f) else Color(0x28FFFFFF)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (isUniversal) "ALL VERSIONS" else "JDK ${toolchain.javaVersion}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isUniversal) accents.primary else VortexPalette.TextSecondary,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (mode == BuildMode.PLUGIN) {
                PluginPlatform.entries.forEach { platform ->
                    GlassPillButton(
                        text = platform.label,
                        selected = config.pluginPlatform == platform,
                        onClick = { onSelectPluginPlatform(platform) }
                    )
                }
            } else {
                ModLoader.entries.forEach { loader ->
                    GlassPillButton(
                        text = loader.label,
                        selected = config.modLoader == loader,
                        onClick = { onSelectModLoader(loader) }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Two-Step Selector (Step A: Java Runtime, Step B: Minecraft Version)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(controlsAlpha),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // STEP A: Java Runtime Dropdown
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STEP A • JAVA RUNTIME",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = VortexPalette.TextSecondary,
                        letterSpacing = 1.1.sp
                    )
                    if (isUniversal) {
                        Text(
                            text = "AUTO",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accents.primary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x880B1122))
                            .border(1.dp, Color(0x36FFFFFF), RoundedCornerShape(12.dp))
                            .clickable(enabled = !isUniversal) { javaExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedJava.label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "MC ${selectedJava.rangeLabel}  •  Gradle ${selectedJava.gradleVersion}",
                                fontSize = 11.5.sp,
                                color = VortexPalette.TextSecondary,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Select Java Runtime",
                            tint = if (isUniversal) VortexPalette.TextMuted else accents.primary,
                            modifier = Modifier.rotate(javaChevronRotation)
                        )
                    }

                    DropdownMenu(
                        expanded = javaExpanded && !isUniversal,
                        onDismissRequest = { javaExpanded = false },
                        modifier = Modifier
                            .background(Color(0xFF10182E))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    ) {
                        MinecraftJavaMapper.javaRuntimes.forEach { runtime ->
                            val selected = runtime == selectedJava
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = runtime.label,
                                                color = if (selected) accents.primary else Color.White,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                text = "MC ${runtime.rangeLabel} • Gradle ${runtime.gradleVersion}",
                                                color = VortexPalette.TextSecondary,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                        if (selected) {
                                            Spacer(Modifier.width(12.dp))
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
                                    onSelectJavaRuntime(runtime)
                                    javaExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // STEP B: Minecraft Version Dropdown (filtered by selected Java)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STEP B • MINECRAFT VERSION (${filteredVersions.size} FOR ${selectedJava.label.uppercase()})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = VortexPalette.TextSecondary,
                        letterSpacing = 1.1.sp
                    )
                    if (isUniversal) {
                        Text(
                            text = "AUTO",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accents.primary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x880B1122))
                            .border(1.dp, Color(0x36FFFFFF), RoundedCornerShape(12.dp))
                            .clickable(enabled = !isUniversal) { mcExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Minecraft $resolvedMcVersion",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Compatible with ${selectedJava.label}",
                                fontSize = 11.5.sp,
                                color = VortexPalette.TextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Select Minecraft Version",
                            tint = if (isUniversal) VortexPalette.TextMuted else accents.primary,
                            modifier = Modifier.rotate(mcChevronRotation)
                        )
                    }

                    DropdownMenu(
                        expanded = mcExpanded && !isUniversal,
                        onDismissRequest = { mcExpanded = false },
                        modifier = Modifier
                            .heightIn(max = 320.dp)
                            .background(Color(0xFF10182E))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    ) {
                        filteredVersions.forEach { version ->
                            val selected = version == resolvedMcVersion
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Minecraft $version",
                                            color = if (selected) accents.primary else Color.White,
                                            fontSize = 13.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (selected) {
                                            Spacer(Modifier.width(12.dp))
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
                                    onSelectMinecraftVersion(version)
                                    mcExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Prominent Universal Mode Toggle directly below version selectors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(universalBgColor)
                .border(1.2.dp, universalBorderColor, RoundedCornerShape(14.dp))
                .clickable(onClick = onToggleUniversalMode)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isUniversal) accents.primary.copy(alpha = 0.24f) else Color(0x1FFFFFFF)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        tint = if (isUniversal) accents.primary else VortexPalette.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Universal Mode (All Versions)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isUniversal) {
                            "AI & CI generate broad multi-version compatible code (1.16.5 – 26.x)"
                        } else {
                            "Turn ON to target all Minecraft versions with broad compatibility"
                        },
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = if (isUniversal) accents.primary else VortexPalette.TextSecondary
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = isUniversal,
                onCheckedChange = { onToggleUniversalMode() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF060A14),
                    checkedTrackColor = accents.primary,
                    uncheckedThumbColor = VortexPalette.TextSecondary,
                    uncheckedTrackColor = Color(0x33FFFFFF)
                )
            )
        }

        Spacer(Modifier.height(10.dp))

        // Compact CI Toolchain summary pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x55060A14))
                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Code,
                contentDescription = null,
                tint = accents.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isUniversal) {
                    "CI Workflow: JDK ${toolchain.javaVersion} (bytecode ${toolchain.bytecodeTarget}+) • Gradle ${toolchain.gradleVersion} • Multi-Version"
                } else {
                    "CI Workflow: JDK ${toolchain.javaVersion} • Gradle ${toolchain.gradleVersion} • MC $resolvedMcVersion"
                },
                fontSize = 11.sp,
                color = VortexPalette.TextSecondary,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
