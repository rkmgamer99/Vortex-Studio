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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.font.FontWeight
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
    var modelDropdownExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // AI Engine Card with Priority Model Selector & Auto-Fallback Toggle
        item(key = "ai_engine_card") {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.rounded.Memory, contentDescription = null, tint = accents.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI Architecture Engine", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accents.primary.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("Part 1 Active", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accents.primary)
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text("Active Model", fontSize = 12.sp, color = VortexPalette.TextSecondary)
                Spacer(Modifier.height(6.dp))

                // Dropdown trigger button
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x40151C30))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                            .clickable { modelDropdownExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.activeModel,
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(Icons.rounded.ExpandMore, contentDescription = "Select model", tint = accents.primary)
                    }

                    DropdownMenu(
                        expanded = modelDropdownExpanded,
                        onDismissRequest = { modelDropdownExpanded = false },
                        modifier = Modifier
                            .background(Color(0xFF0F172A))
                            .border(1.dp, accents.primary.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                    ) {
                        state.modelPriorityOrder.forEachIndexed { index, modelName ->
                            val isSelected = modelName == state.activeModel
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "#${index + 1} ",
                                            color = accents.primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = modelName,
                                            color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectActiveModel(modelName)
                                    modelDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Auto-fallback toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Auto-Fallback (429 / 503 Skip)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Text("Automatically tries the next model in priority order", fontSize = 11.sp, color = VortexPalette.TextSecondary)
                    }
                    Switch(
                        checked = state.fallbackEnabled,
                        onCheckedChange = { onToggleFallback() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accents.primary,
                            uncheckedThumbColor = Color(0xFF64748B),
                            uncheckedTrackColor = Color(0xFF1E293B)
                        )
                    )
                }
            }
        }

        // Workspace / Mode Selector
        item(key = "workspace_mode_card") {
            GlassCard {
                Text("Workspace Target", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkspaceGroup.entries.forEach { group ->
                        val selected = state.selectedMode.workspaceGroup == group
                        GlassPillButton(
                            text = group.label,
                            selected = selected,
                            onClick = { onSelectWorkspaceGroup(group) }
                        )
                    }
                }
            }
        }

        // Repository and Prompt inputs
        item(key = "inputs_card") {
            GlassCard {
                Text("Repository & Prompt", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    label = { Text("Repository Name (e.g. cyber-racing-3d)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = VortexPalette.TextSecondary,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    label = { Text("Architecture Prompt") },
                    placeholder = { Text(state.selectedMode.placeholderHint, fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = VortexPalette.TextSecondary,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(Modifier.height(14.dp))

                VortexGradientButton(
                    text = if (state.isBuilding) "Forging Architecture..." else "Start Build Engine",
                    onClick = onStartBuild,
                    isLoading = state.isBuilding,
                    icon = Icons.rounded.RocketLaunch
                )
            }
        }
    }
}
