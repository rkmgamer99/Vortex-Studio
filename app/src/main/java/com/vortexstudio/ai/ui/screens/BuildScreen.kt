package com.vortexstudio.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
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
                    ModePlaceholderCard(
                        mode = mode,
                        icon = modeIcon(mode),
                        selected = mode == state.selectedMode,
                        onClick = { onSelectMode(mode) }
                    )
                }
            }
        }

        item(key = "mode_banner") {
            GlassCard(
                highlighted = false,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accents.softGlowBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = modeIcon(state.selectedMode),
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${state.selectedMode.label} Workspace",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ready for Step 1 blueprint • Target: ${state.selectedMode.targetTag}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item(key = "project_identity") {
            GlassCard(
                highlighted = true,
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Project Identity & Instructions",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (state.editingProjectId != null) {
                        StatusBadge(text = "UPDATE", color = accents.secondary)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Repository Name",
                    style = MaterialTheme.typography.labelMedium,
                    color = VortexPalette.TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onRepoNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "e.g. vortex-aura-app",
                            color = VortexPalette.TextMuted
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = vortexTextFieldColors()
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "AI Build Prompt",
                    style = MaterialTheme.typography.labelMedium,
                    color = VortexPalette.TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp),
                    placeholder = {
                        Text(
                            text = state.selectedMode.placeholderHint,
                            color = VortexPalette.TextMuted
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = vortexTextFieldColors()
                )

                Spacer(Modifier.height(16.dp))

                VortexGradientButton(
                    text = if (state.isBuilding) "Generating Build Plan..." else if (state.editingProjectId != null) "Update & Build" else "Launch Build",
                    onClick = onStartBuild,
                    isLoading = state.isBuilding,
                    icon = Icons.Rounded.RocketLaunch
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassPillButton(
                        text = "Clear Form",
                        onClick = onClearForm,
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.weight(1f)
                    )
                    GlassPillButton(
                        text = "Live Terminal",
                        onClick = onOpenLive,
                        tint = accents.primary,
                        borderColor = accents.primary.copy(alpha = 0.4f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "engine_summary") {
            GlassCard(
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "Active Pipeline",
                    style = MaterialTheme.typography.labelMedium,
                    color = VortexPalette.TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(text = state.activeModel, color = accents.primary)
                    StatusBadge(
                        text = if (state.fallbackEnabled) "FALLBACK ON" else "FALLBACK OFF",
                        color = if (state.fallbackEnabled) VortexPalette.LogOk else VortexPalette.TextMuted
                    )
                    StatusBadge(text = state.timeoutMode.label, color = accents.secondary)
                }
            }
        }
    }
}

@Composable
private fun ModePlaceholderCard(
    mode: BuildMode,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(16.dp)
    val bgColor = if (selected) Color(0xD81B2542) else Color(0xA6101628)
    val border = if (selected) {
        BorderStroke(1.3.dp, accents.gradientBrush)
    } else {
        BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    }

    Surface(
        modifier = Modifier
            .width(114.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = bgColor,
        border = border
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) accents.softGlowBrush else Color.White.copy(alpha = 0.06f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = mode.label,
                    tint = if (selected) accents.primary else VortexPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = mode.shortLabel,
                color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun vortexTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalVortexAccents.current.primary,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
    focusedContainerColor = Color(0xB80A0E1B),
    unfocusedContainerColor = Color(0xA00A0E1B),
    focusedTextColor = VortexPalette.TextPrimary,
    unfocusedTextColor = VortexPalette.TextPrimary,
    cursorColor = LocalVortexAccents.current.primary
)

fun modeIcon(mode: BuildMode): ImageVector = when (mode) {
    BuildMode.PLUGIN -> Icons.Rounded.Extension
    BuildMode.MOD -> Icons.Rounded.Memory
    BuildMode.APP_GAME -> Icons.Rounded.PhoneAndroid
    BuildMode.SCRIPT -> Icons.Rounded.Code
    BuildMode.MY_EDITION -> Icons.Rounded.Tune
}
