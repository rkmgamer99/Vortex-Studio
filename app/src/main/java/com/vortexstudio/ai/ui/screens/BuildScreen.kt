package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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

    var javaDropdownExpanded by remember { mutableStateOf(false) }
    var mcDropdownExpanded by remember { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }

    val isMinecraftMode = state.selectedMode == BuildMode.PLUGIN || state.selectedMode == BuildMode.MOD

    val toolchain = remember(
        state.workspaceConfig.minecraftVersion,
        state.workspaceConfig.selectedJavaRuntime,
        state.workspaceConfig.universalMode
    ) {
        MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = state.workspaceConfig.minecraftVersion,
            javaRuntime = state.workspaceConfig.selectedJavaRuntime,
            universalMode = state.workspaceConfig.universalMode
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Workspace Category Selector
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "WORKSPACE ARCHITECTURE",
                    color = accents.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(WorkspaceGroup.entries) { group ->
                        val isSelected = state.selectedMode.workspaceGroup == group
                        val chipShape = RoundedCornerShape(12.dp)

                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(
                                    if (isSelected) accents.primary.copy(alpha = 0.22f)
                                    else VortexPalette.CardBg
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) accents.primary else Color.White.copy(alpha = 0.12f),
                                    shape = chipShape
                                )
                                .clickable {
                                    onSelectWorkspaceGroup(group)
                                    when (group) {
                                        WorkspaceGroup.MINECRAFT_PLUGIN -> onSelectMode(BuildMode.PLUGIN)
                                        WorkspaceGroup.MINECRAFT_MOD -> onSelectMode(BuildMode.MOD)
                                        WorkspaceGroup.APP_GAME -> if (state.selectedMode != BuildMode.GODOT_GAME) onSelectMode(BuildMode.ANDROID_APP)
                                        WorkspaceGroup.SCRIPT_AUTOMATION -> onSelectMode(BuildMode.SCRIPT)
                                        WorkspaceGroup.MY_EDITION -> onSelectMode(BuildMode.MY_EDITION)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column {
                                Text(
                                    text = group.label,
                                    color = if (isSelected) Color.White else VortexPalette.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = group.subtitle,
                                    color = if (isSelected) accents.secondary else VortexPalette.TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Sub-mode Selector for APP_GAME (Android App vs Godot 4)
        if (state.selectedMode.workspaceGroup == WorkspaceGroup.APP_GAME) {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Target Engine",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(BuildMode.ANDROID_APP, BuildMode.GODOT_GAME).forEach { m ->
                                val isSelected = state.selectedMode == m
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) accents.primary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                        .clickable { onSelectMode(m) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = m.shortLabel,
                                        color = if (isSelected) Color.White else VortexPalette.TextMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Minecraft Configuration (Universal Mode + Two-Step Java & MC Version Selector)
        if (isMinecraftMode) {
            item {
                GlassCard(highlighted = true) {
                    // Platform or ModLoader Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.selectedMode == BuildMode.PLUGIN) Icons.Rounded.Layers else Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.selectedMode == BuildMode.PLUGIN) "Plugin Platform" else "Mod Loader",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.selectedMode == BuildMode.PLUGIN) {
                                PluginPlatform.entries.forEach { platform ->
                                    val isSelected = state.workspaceConfig.pluginPlatform == platform
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) accents.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                                            .border(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                            .clickable { onUpdatePluginPlatform(platform) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = platform.label,
                                            color = if (isSelected) Color.White else VortexPalette.TextMuted,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else {
                                ModLoader.entries.forEach { loader ->
                                    val isSelected = state.workspaceConfig.modLoader == loader
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) accents.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                                            .border(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                            .clickable { onUpdateModLoader(loader) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = loader.label,
                                            color = if (isSelected) Color.White else VortexPalette.TextMuted,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.08f))

                    // PROMINENT UNIVERSAL MODE TOGGLE
                    val universalMode = state.workspaceConfig.universalMode
                    val toggleCardShape = RoundedCornerShape(14.dp)
                    val toggleBgBrush = if (universalMode) {
                        Brush.horizontalGradient(
                            listOf(
                                accents.primary.copy(alpha = 0.22f),
                                accents.secondary.copy(alpha = 0.18f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.04f),
                                Color.White.copy(alpha = 0.02f)
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(toggleCardShape)
                            .background(toggleBgBrush)
                            .border(
                                width = if (universalMode) 1.5.dp else 1.dp,
                                color = if (universalMode) accents.primary else Color.White.copy(alpha = 0.10f),
                                shape = toggleCardShape
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (universalMode) accents.primary else VortexPalette.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Universal Mode (All Versions)",
                                        color = if (universalMode) Color.White else VortexPalette.TextSecondary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (universalMode) {
                                        "Broad multi-version compatibility (1.16.5 – 1.21.11 / 26.x). AI injects safe reflection adapters and universal CI toolchain."
                                    } else {
                                        "Target a specific Minecraft release with calibrated Java toolchain."
                                    },
                                    color = if (universalMode) VortexPalette.TextSecondary else VortexPalette.TextMuted,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }

                            Switch(
                                checked = universalMode,
                                onCheckedChange = { onUpdateUniversalMode(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = accents.primary,
                                    uncheckedThumbColor = VortexPalette.TextMuted,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // TWO-STEP DROPDOWNS: JAVA RUNTIME (STEP A) & MINECRAFT VERSION (STEP B)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (universalMode) 0.42f else 1f)
                    ) {
                        // Step A: Java Runtime Dropdown
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Step A: Java Runtime",
                                color = VortexPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (universalMode) {
                                Text(
                                    text = "Auto (Universal)",
                                    color = accents.primary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        Box(modifier = Modifier.fillMaxWidth()) {
                            val selectedRuntime = state.workspaceConfig.selectedJavaRuntime
                            val dropdownShape = RoundedCornerShape(10.dp)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(dropdownShape)
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), dropdownShape)
                                    .clickable(enabled = !universalMode) {
                                        javaDropdownExpanded = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = selectedRuntime.label,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Supports MC ${selectedRuntime.rangeLabel} · Gradle ${selectedRuntime.gradleVersion}",
                                            color = VortexPalette.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = if (universalMode) Color.Transparent else VortexPalette.TextMuted
                                )
                            }

                            DropdownMenu(
                                expanded = javaDropdownExpanded && !universalMode,
                                onDismissRequest = { javaDropdownExpanded = false },
                                modifier = Modifier
                                    .background(VortexPalette.CardBg)
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            ) {
                                JavaRuntime.entries.forEach { runtime ->
                                    val isCurrent = runtime == selectedRuntime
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
                                                        color = if (isCurrent) accents.primary else Color.White,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                        fontSize = 13.sp
                                                    )
                                                    Text(
                                                        text = "MC ${runtime.rangeLabel} (Gradle ${runtime.gradleVersion})",
                                                        color = VortexPalette.TextMuted,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                                if (isCurrent) {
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
                                            javaDropdownExpanded = false
                                            onUpdateJavaRuntime(runtime)
                                            if (!runtime.minecraftVersions.contains(state.workspaceConfig.minecraftVersion)) {
                                                onUpdateMinecraftVersion(runtime.minecraftVersions.first())
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Step B: Minecraft Version Dropdown (Filtered strictly by selected Java Runtime)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Step B: Minecraft Version (${state.workspaceConfig.selectedJavaRuntime.label})",
                                color = VortexPalette.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${state.workspaceConfig.selectedJavaRuntime.minecraftVersions.size} releases",
                                color = VortexPalette.TextMuted,
                                fontSize = 10.sp
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Box(modifier = Modifier.fillMaxWidth()) {
                            val selectedVersion = state.workspaceConfig.minecraftVersion
                            val dropdownShape = RoundedCornerShape(10.dp)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(dropdownShape)
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), dropdownShape)
                                    .clickable(enabled = !universalMode) {
                                        mcDropdownExpanded = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Code,
                                        contentDescription = null,
                                        tint = accents.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = if (universalMode) "Universal (1.16.5 – 1.21.11 / 26.x)" else "Minecraft $selectedVersion",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (universalMode) "Multi-version target" else "Toolchain: JDK ${toolchain.javaVersion} · Gradle ${toolchain.gradleVersion}",
                                            color = VortexPalette.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = if (universalMode) Color.Transparent else VortexPalette.TextMuted
                                )
                            }

                            DropdownMenu(
                                expanded = mcDropdownExpanded && !universalMode,
                                onDismissRequest = { mcDropdownExpanded = false },
                                modifier = Modifier
                                    .background(VortexPalette.CardBg)
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    .heightIn(max = 280.dp)
                            ) {
                                state.workspaceConfig.selectedJavaRuntime.minecraftVersions.forEach { version ->
                                    val isCurrent = version == selectedVersion
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Minecraft $version",
                                                    color = if (isCurrent) accents.primary else Color.White,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    fontSize = 13.sp
                                                )
                                                if (isCurrent) {
                                                    Spacer(Modifier.width(16.dp))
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
                                            mcDropdownExpanded = false
                                            onUpdateMinecraftVersion(version)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Toolchain Summary Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (universalMode) {
                                    "Universal CI: JDK 17 (bytecode 17 target) + Gradle 8.8 with runtime compatibility reflection."
                                } else {
                                    "GitHub Actions Toolchain: JDK ${toolchain.javaVersion} (bytecode ${toolchain.bytecodeTarget}) + Gradle ${toolchain.gradleVersion}"
                                },
                                color = VortexPalette.TextMuted,
                                fontSize = 10.sp,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }

        // 4. Godot 4 Customization (When in Godot mode)
        if (state.selectedMode == BuildMode.GODOT_GAME) {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Rounded.SportsEsports, contentDescription = null, tint = accents.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(text = "Godot 4 3D Preset", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GodotGamePreset.entries) { preset ->
                            val isSelected = state.workspaceConfig.godotGamePreset == preset
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) accents.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .clickable { onUpdateGodotGamePreset(preset) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    color = if (isSelected) Color.White else VortexPalette.TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Script Runtime Selector (When in Script mode)
        if (state.selectedMode == BuildMode.SCRIPT) {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Rounded.Terminal, contentDescription = null, tint = accents.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(text = "Scripting Engine", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScriptRuntime.entries.forEach { runtime ->
                            val isSelected = state.workspaceConfig.scriptRuntime == runtime
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) accents.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, if (isSelected) accents.primary else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .clickable { onUpdateScriptRuntime(runtime) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = runtime.label,
                                    color = if (isSelected) Color.White else VortexPalette.TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Project Specification (Repo Name & Prompt)
        item {
            GlassCard {
                AnimatedVisibility(
                    visible = state.editingProjectId != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(accents.primary.copy(alpha = 0.15f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Updating existing project",
                                color = accents.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = onCancelEdit, modifier = Modifier.size(24.dp)) {
                                Icon(imageVector = Icons.Rounded.Close, contentDescription = "Cancel", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }

                Text(
                    text = "Repository Name",
                    color = VortexPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onUpdateRepoName,
                    placeholder = { Text("e.g. MyVortexMod", color = VortexPalette.TextMuted, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                        focusedContainerColor = Color.White.copy(alpha = 0.04f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.03f)
                    )
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "AI Forge Instructions",
                    color = VortexPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onUpdatePrompt,
                    placeholder = { Text(state.selectedMode.placeholderHint, color = VortexPalette.TextMuted, fontSize = 12.sp) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                        focusedContainerColor = Color.White.copy(alpha = 0.04f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.03f)
                    )
                )
            }
        }

        // 7. AI Model & Fallback Selection
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI Engine",
                        color = VortexPalette.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Fallback",
                            color = VortexPalette.TextMuted,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = state.fallbackEnabled,
                            onCheckedChange = onToggleFallback,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accents.primary,
                                uncheckedThumbColor = VortexPalette.TextMuted,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.size(36.dp, 24.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    val dropdownShape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(dropdownShape)
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), dropdownShape)
                            .clickable { modelDropdownExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.activeModel,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(imageVector = Icons.Rounded.ExpandMore, contentDescription = null, tint = VortexPalette.TextMuted)
                    }

                    DropdownMenu(
                        expanded = modelDropdownExpanded,
                        onDismissRequest = { modelDropdownExpanded = false },
                        modifier = Modifier
                            .background(VortexPalette.CardBg)
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    ) {
                        state.modelPriorityOrder.forEach { model ->
                            val isSelected = model == state.activeModel
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = model,
                                        color = if (isSelected) accents.primary else Color.White,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                },
                                onClick = {
                                    modelDropdownExpanded = false
                                    onSelectModel(model)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 8. Build Button
        item {
            val canBuild = !state.isBuilding && state.repoNameInput.isNotBlank() && state.promptInput.isNotBlank()
            VortexGradientButton(
                text = when {
                    state.isBuilding -> "Forging & Deploying..."
                    state.editingProjectId != null -> "Update & Rebuild Project"
                    state.selectedMode.requiresPersistentKeystore -> "Forge Signed APK & Deploy"
                    else -> "Forge Project & Deploy on GitHub"
                },
                icon = Icons.Rounded.RocketLaunch,
                enabled = canBuild,
                isLoading = state.isBuilding,
                onClick = onStartBuild,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            )
        }
    }
}
