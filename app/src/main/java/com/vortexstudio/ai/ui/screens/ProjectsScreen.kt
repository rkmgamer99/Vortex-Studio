package com.vortexstudio.ai.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.StatusBadge
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(
    state: VortexUiState,
    onViewLogs: (VortexProject) -> Unit,
    onOpenInBuild: (VortexProject) -> Unit,
    onRebuildProject: (VortexProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var deleteCandidate by remember { mutableStateOf<VortexProject?>(null) }
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    if (state.projects.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No Projects Yet",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Create and launch your first autonomous build from the Build tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VortexPalette.TextSecondary
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "projects_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Workspace Projects",
                    style = MaterialTheme.typography.titleMedium
                )
                StatusBadge(
                    text = "${state.projects.size} TOTAL",
                    color = accents.primary
                )
            }
        }

        items(items = state.projects, key = { it.id }) { project ->
            ProjectCard(
                project = project,
                formattedDate = dateFormatter.format(Date(project.updatedAt)),
                onViewLogs = { onViewLogs(project) },
                onOpenInBuild = { onOpenInBuild(project) },
                onRebuild = { onRebuildProject(project) },
                onCopyRepo = {
                    clipboard.setText(AnnotatedString(project.repoName))
                    onNotify("Copied ${project.repoName}")
                },
                onOpenGitHub = {
                    val cleanRepo = project.repoName.trim().trim('/')
                    if (cleanRepo.contains('/')) {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/$cleanRepo")
                        )
                        runCatching { context.startActivity(intent) }
                            .onFailure { onNotify("Unable to open browser") }
                    } else {
                        onNotify("Enter owner/repo format to open on GitHub")
                    }
                },
                onRequestDelete = { deleteCandidate = project }
            )
        }
    }

    val targetDelete = deleteCandidate
    if (targetDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = VortexPalette.SurfaceDeep,
            title = {
                Text(
                    text = "Delete Project?",
                    color = VortexPalette.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Remove ${targetDelete.repoName} from your local workspace?",
                    color = VortexPalette.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProject(targetDelete.id)
                        deleteCandidate = null
                    }
                ) {
                    Text("Delete", color = VortexPalette.LogErr)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel", color = VortexPalette.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProjectCard(
    project: VortexProject,
    formattedDate: String,
    onViewLogs: () -> Unit,
    onOpenInBuild: () -> Unit,
    onRebuild: () -> Unit,
    onCopyRepo: () -> Unit,
    onOpenGitHub: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val accents = LocalVortexAccents.current
    var menuExpanded by remember { mutableStateOf(false) }
    val statusColor = statusColorFor(project.status)

    GlassCard(
        highlighted = project.status == BuildStatus.BUILDING,
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accents.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = modeIcon(project.mode),
                    contentDescription = project.mode.label,
                    tint = accents.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.repoName.ifBlank { "untitled-project" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${project.mode.label} • $formattedDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = VortexPalette.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            StatusBadge(
                text = project.status.label,
                color = statusColor
            )

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Project actions",
                        tint = VortexPalette.TextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(VortexPalette.SurfaceDeep)
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit in Build", color = VortexPalette.TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = accents.primary)
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenInBuild()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Copy Repo Name", color = VortexPalette.TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = VortexPalette.TextSecondary)
                        },
                        onClick = {
                            menuExpanded = false
                            onCopyRepo()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Open on GitHub", color = VortexPalette.TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = VortexPalette.TextSecondary)
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenGitHub()
                        }
                    )
                    HorizontalDivider(color = VortexPalette.GlassBorderSubtle)
                    DropdownMenuItem(
                        text = { Text("Delete", color = VortexPalette.LogErr) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = VortexPalette.LogErr)
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestDelete()
                        }
                    )
                }
            }
        }

        if (project.prompt.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = project.prompt,
                style = MaterialTheme.typography.bodyMedium,
                color = VortexPalette.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (project.lastError.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Error: ${project.lastError}",
                style = MaterialTheme.typography.bodySmall,
                color = VortexPalette.LogErr,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else if (project.lastSummary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = project.lastSummary,
                style = MaterialTheme.typography.bodySmall,
                color = VortexPalette.LogOk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = VortexPalette.GlassBorderSubtle)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProjectActionChip(
                label = "Logs",
                icon = Icons.Rounded.Terminal,
                tint = accents.primary,
                onClick = onViewLogs,
                modifier = Modifier.weight(1f)
            )
            ProjectActionChip(
                label = "Edit",
                icon = Icons.Rounded.Edit,
                tint = VortexPalette.TextPrimary,
                onClick = onOpenInBuild,
                modifier = Modifier.weight(1f)
            )
            ProjectActionChip(
                label = "Build",
                icon = Icons.Rounded.PlayArrow,
                tint = VortexPalette.LogOk,
                onClick = onRebuild,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProjectActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = Color(0x14FFFFFF),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1
            )
        }
    }
}

private fun modeIcon(mode: BuildMode): ImageVector = when (mode) {
    BuildMode.PLUGIN -> Icons.Rounded.Extension
    BuildMode.MOD -> Icons.Rounded.Memory
    BuildMode.APP_GAME -> Icons.Rounded.PhoneAndroid
    BuildMode.SCRIPT -> Icons.Rounded.Code
    BuildMode.MY_EDITION -> Icons.Rounded.Tune
}

private fun statusColorFor(status: BuildStatus): Color = when (status) {
    BuildStatus.READY -> VortexPalette.LogOk
    BuildStatus.BUILDING -> VortexPalette.LogBuild
    BuildStatus.FAILED -> VortexPalette.LogErr
    BuildStatus.NEEDS_KEY -> VortexPalette.LogWarn
    BuildStatus.DRAFT -> VortexPalette.TextSecondary
}
