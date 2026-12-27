package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
    onCancelEdit: () -> Unit,
    onStartBuild: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val activeGroup = state.selectedMode.workspaceGroup
    val activeModel = VortexDefaults.sanitizeModel(state.activeModel)
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (modelDropdownExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "engine_chevron_rot"
    )
    val dropdownInteraction = remember { MutableInteractionSource() }
    val dropdownPressed by dropdownInteraction.collectIsPressedAsState()
    val dropdownScale by animateFloatAsState(
        targetValue = if (dropdownPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "engine_dropdown_scale"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AnimatedVisibility(
                visible = state.editingProjectId != null,
                enter = fadeIn(tween(220)) + expandVertically(),
                exit = fadeOut(tween(180)) + shrinkVertically()
            ) {
                GlassCard(
                    highlighted = true,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "EDITING PROJECT",
                                color = accents.primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = state.repoNameInput.ifBlank { "Untitled" },
                                color = VortexPalette.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onCancelEdit) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel Edit",
                                tint = VortexPalette.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard(highlighted = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(accents.softGlowBrush)
                                .border(1.dp, accents.borderBrush, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "AI ENGINE",
                                color = VortexPalette.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "Synced with Live terminal status",
                                color = VortexPalette.TextMuted,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accents.softGlowBrush)
                            .border(0.8.dp, accents.primary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = VortexDefaults.modelBadge(activeModel),
                            color = accents.primary,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    val borderColor by animateColorAsState(
                        targetValue = if (modelDropdownExpanded) accents.primary else Color.White.copy(alpha = 0.16f),
                        animationSpec = tween(220),
                        label = "dropdown_border"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = dropdownScale
                                scaleY = dropdownScale
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xDD10182D), Color(0xCC182341))
                                )
                            )
                            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = dropdownInteraction,
                                indication = null
                            ) { modelDropdownExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Selected Model",
                                color = VortexPalette.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = activeModel,
                                color = VortexPalette.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Choose AI Model",
                            tint = accents.primary,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(chevronRotation)
                        )
                    }

                    DropdownMenu(
                        expanded = modelDropdownExpanded,
                        onDismissRequest = { modelDropdownExpanded = false },
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .background(Color(0xF50E162B))
                            .border(1.dp, accents.borderBrush, RoundedCornerShape(12.dp))
                    ) {
                        VortexDefaults.availableModels.forEachIndexed { idx, model ->
                            val isSelected = model == activeModel
                            val rowBg by animateColorAsState(
                                targetValue = if (isSelected) accents.primary.copy(alpha = 0.16f) else Color.Transparent,
                                animationSpec = tween(180),
                                label = "model_row_bg"
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "#${idx + 1}",
                                                color = if (isSelected) accents.primary else VortexPalette.TextMuted,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.width(24.dp)
                                            )
                                            Text(
                                                text = model,
                                                color = if (isSelected) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (model == VortexDefaults.DEFAULT_MODEL) {
                                                Text(
                                                    text = "DEFAULT",
                                                    color = accents.primary,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(end = 6.dp)
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = accents.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.background(rowBg),
                                onClick = {
                                    onSelectActiveModel(model)
                                    modelDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Auto-Fallback (429 / 503 Skip)",
                            color = VortexPalette.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Auto-switches through the 6-model chain if rate-limited",
                            color = VortexPalette.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                    Switch(
                        checked = state.fallbackEnabled,
                        onCheckedChange = { onToggleFallback() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF060A14),
                            checkedTrackColor = accents.primary,
                            uncheckedThumbColor = VortexPalette.TextSecondary,
                            uncheckedTrackColor = Color(0xFF1E2942)
                        )
                    )
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = "WORKSPACE",
                    color = VortexPalette.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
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

                AnimatedVisibility(
                    visible = activeGroup == WorkspaceGroup.APP_GAME,
                    enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.96f),
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f)
                ) {
                    Column {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPillButton(
                                text = "Android App",
                                selected = state.selectedMode == BuildMode.ANDROID_APP,
                                onClick = { onSelectMode(BuildMode.ANDROID_APP) },
                                modifier = Modifier.weight(1f)
                            )
                            GlassPillButton(
                                text = "Godot 4 3D",
                                selected = state.selectedMode == BuildMode.GODOT_GAME,
                                onClick = { onSelectMode(BuildMode.GODOT_GAME) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode == BuildMode.PLUGIN || state.selectedMode == BuildMode.MOD,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(160)) + shrinkVertically()
                ) {
                    val cfg = state.workspaceConfig
                    val mcVersions = MinecraftJavaMapper.versionsForJava(cfg.selectedJavaRuntime)
                    Column {
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Spacer(Modifier.height(12.dp))
                        if (state.selectedMode == BuildMode.PLUGIN) {
                            Text(
                                text = "PLUGIN PLATFORM",
                                color = VortexPalette.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PluginPlatform.entries.forEach { platform ->
                                    GlassPillButton(
                                        text = platform.label,
                                        selected = cfg.pluginPlatform == platform,
                                        onClick = { onSelectPluginPlatform(platform) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "MOD LOADER",
                                color = VortexPalette.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ModLoader.entries.forEach { loader ->
                                    GlassPillButton(
                                        text = loader.label,
                                        selected = cfg.modLoader == loader,
                                        onClick = { onSelectModLoader(loader) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "JAVA RUNTIME",
                            color = VortexPalette.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            JavaRuntime.entries.forEach { rt ->
                                GlassPillButton(
                                    text = rt.label,
                                    selected = cfg.selectedJavaRuntime == rt,
                                    enabled = !cfg.universalMode,
                                    onClick = { onSelectJavaRuntime(rt) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (!cfg.universalMode) {
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                mcVersions.forEach { ver ->
                                    GlassPillButton(
                                        text = ver,
                                        selected = cfg.minecraftVersion == ver,
                                        onClick = { onSelectMinecraftVersion(ver) }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AllInclusive,
                                    contentDescription = null,
                                    tint = accents.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Universal Multi-Version Mode",
                                        color = VortexPalette.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "1.16.5 – 26.x bytecode compatibility",
                                        color = VortexPalette.TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Switch(
                                checked = cfg.universalMode,
                                onCheckedChange = { onToggleUniversalMode() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF060A14),
                                    checkedTrackColor = accents.primary
                                )
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode == BuildMode.SCRIPT,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(160)) + shrinkVertically()
                ) {
                    Column {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScriptRuntime.entries.forEach { runtime ->
                                GlassPillButton(
                                    text = runtime.label,
                                    icon = Icons.Rounded.Code,
                                    selected = state.workspaceConfig.scriptRuntime == runtime,
                                    onClick = { onSelectScriptRuntime(runtime) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedMode == BuildMode.GODOT_GAME,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(160)) + shrinkVertically()
                ) {
                    val cfg = state.workspaceConfig
                    Column {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "GAME PRESET",
                            color = VortexPalette.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GodotGamePreset.entries.forEach { preset ->
                                GlassPillButton(
                                    text = preset.label,
                                    selected = cfg.godotPreset == preset,
                                    onClick = { onSelectGodotPreset(preset) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GodotGraphicsTier.entries.forEach { tier ->
                                GlassPillButton(
                                    text = tier.label,
                                    selected = cfg.godotGraphicsTier == tier,
                                    onClick = { onSelectGodotGraphicsTier(tier) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GodotRealismPreset.entries.forEach { realism ->
                                GlassPillButton(
                                    text = realism.label,
                                    selected = realism in cfg.godotRealismPresets,
                                    onClick = { onToggleGodotRealismPreset(realism) }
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
                    text = "PROJECT BLUEPRINT",
                    color = VortexPalette.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    label = { Text("Project / Repo Name", fontSize = 12.sp) },
                    placeholder = { Text("e.g. CyberDash", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = VortexPalette.TextMuted,
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        cursorColor = accents.primary
                    )
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    label = { Text("Build Prompt", fontSize = 12.sp) },
                    placeholder = { Text(state.selectedMode.placeholderHint, fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 128.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = VortexPalette.TextMuted,
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        cursorColor = accents.primary
                    )
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPillButton(
                        text = "Insert Starter Prompt",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = onApplyStarterPrompt
                    )
                    Text(
                        text = state.selectedMode.targetTag,
                        color = VortexPalette.TextMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        item {
            VortexGradientButton(
                text = if (state.isBuilding) "BUILDING..." else "LAUNCH BUILD",
                icon = Icons.Rounded.RocketLaunch,
                isLoading = state.isBuilding,
                enabled = !state.isBuilding,
                onClick = onStartBuild
            )
        }
    }
}
