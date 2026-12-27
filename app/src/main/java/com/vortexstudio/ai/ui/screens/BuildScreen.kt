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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.StatusBadge
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette

@Composable
fun BuildScreen(
    state: VortexUiState,
    onSelectMode: (BuildMode) -> Unit,
    onRepoNameChange: (String) -> Unit,
    onPromptChange: (String) -> Unit,
    onClearForm: () -> Unit,
    onStartBuild: () -> Unit,
    onOpenLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                items(
                    items = BuildMode.entries,
                    key = { it.name }
                ) { mode ->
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.editingProjectId != null) "Editing Project" else "Repository & Blueprint",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (state.editingProjectId != null) {
                        StatusBadge(text = "REBUILD", color = accents.secondary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(text = "Repository Name") },
                    placeholder = { Text(text = "e.g. vortex-neon-engine") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = VortexPalette.GlassBorderSubtle,
                        focusedContainerColor = Color(0x66090D1A),
                        unfocusedContainerColor = Color(0x44090D1A),
                        cursorColor = accents.primary,
                        focusedLabelColor = accents.primary,
                        unfocusedLabelColor = VortexPalette.TextSecondary,
                        focusedPlaceholderColor = VortexPalette.TextMuted,
                        unfocusedPlaceholderColor = VortexPalette.TextMuted
                    )
                )
            }
        }

        item(key = "prompt_card") {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Build Prompt",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${state.promptInput.length} chars",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8,
                    placeholder = {
                        Text(
                            text = state.selectedMode.placeholderHint,
                            color = VortexPalette.TextMuted
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = VortexPalette.TextPrimary,
                        unfocusedTextColor = VortexPalette.TextPrimary,
                        focusedBorderColor = accents.primary,
                        unfocusedBorderColor = VortexPalette.GlassBorderSubtle,
                        focusedContainerColor = Color(0x66090D1A),
                        unfocusedContainerColor = Color(0x44090D1A),
                        cursorColor = accents.primary,
                        focusedPlaceholderColor = VortexPalette.TextMuted,
                        unfocusedPlaceholderColor = VortexPalette.TextMuted
                    )
                )
            }
        }

        item(key = "engine_status") {
            GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Model: ${state.activeModel}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Fallback: ${if (state.fallbackEnabled) state.fallbackModel else "OFF"} • ${state.timeoutMode.label}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusBadge(
                        text = if (state.geminiApiKey.isBlank()) "NO KEY" else "KEY READY",
                        color = if (state.geminiApiKey.isBlank()) VortexPalette.LogWarn else VortexPalette.LogOk
                    )
                }
            }
        }

        item(key = "build_cta") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VortexGradientButton(
                    text = when {
                        state.isBuilding -> "Generating Architecture..."
                        state.editingProjectId != null -> "Rebuild Project"
                        else -> "Launch Autonomous Build"
                    },
                    onClick = onStartBuild,
                    enabled = !state.isBuilding,
                    isLoading = state.isBuilding,
                    icon = Icons.Rounded.RocketLaunch
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryActionButton(
                        text = "Clear",
                        icon = Icons.Rounded.Refresh,
                        onClick = onClearForm,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionButton(
                        text = "Live Console",
                        icon = Icons.Rounded.Terminal,
                        onClick = onOpenLive,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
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
        BuildMode.MOD -> Icons.Rounded.Memory
        BuildMode.APP_GAME -> Icons.Rounded.PhoneAndroid
        BuildMode.SCRIPT -> Icons.Rounded.Code
        BuildMode.MY_EDITION -> Icons.Rounded.Tune
    }

    val bgModifier = if (selected) {
        Modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(
                    accents.primary.copy(alpha = 0.24f),
                    accents.secondary.copy(alpha = 0.24f)
                )
            )
        )
    } else {
        Modifier.background(color = Color(0x9912182B))
    }

    val borderModifier = if (selected) {
        Modifier.border(width = 1.2.dp, brush = accents.borderBrush, shape = shape)
    } else {
        Modifier.border(width = 1.dp, color = VortexPalette.GlassBorderSubtle, shape = shape)
    }

    Box(
        modifier = Modifier
            .clip(shape)
            .then(bgModifier)
            .then(borderModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = mode.label,
                tint = if (selected) accents.primary else VortexPalette.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = mode.shortLabel,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextSecondary
            )
        }
    }
}

@Composable
private fun SecondaryActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = Color(0x9912182B),
        border = BorderStroke(width = 1.dp, color = VortexPalette.GlassBorderSubtle)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = VortexPalette.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = VortexPalette.TextPrimary
            )
        }
    }
}
