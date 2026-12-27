package com.vortexstudio.ai.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.GlassPillButton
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
    var selectedActionProject by remember { mutableStateOf<VortexProject?>(null) }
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
                        modifier = Modifier.size(36.dp)
                    )
                    Text("No projects yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Create a project from the Build tab to track status, logs, and APK actions here.",
                        style = MaterialTheme.typography.bodySmall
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
                Text("Projects", style = MaterialTheme.typography.titleMedium)
                StatusBadge(text = "${state.projects.size} TOTAL", color = accents.primary)
            }
        }

        items(
            items = state.projects,
            key = { it.id }
        ) { project ->
            ProjectGlassCard(
                project = project,
                updatedLabel = dateFormatter.format(Date(project.updatedAt)),
                onViewLogs = { onViewLogs(project) },
                onOpenInBuild = { onOpenInBuild(project) },
                onRepoApkActions = { selectedActionProject = project }
            )
        }
    }

    selectedActionProject?.let { project ->
        RepoApkActionsDialog(
            project = project,
            onDismiss = { selectedActionProject = null },
            onRebuild = {
                selectedActionProject = null
                onRebuildProject(project)
            },
            onDelete = {
                selectedActionProject = null
                onDeleteProject(project.id)
            },
            onNotify = onNotify
        )
    }
}

@Composable
private fun ProjectGlassCard(
    project: VortexProject,
    updatedLabel: String,
    onViewLogs: () -> Unit,
    onOpenInBuild: () -> Unit,
    onRepoApkActions: () -> Unit
) {
    val accents = LocalVortexAccents.current
    var menuExpanded by remember { mutableStateOf(false) }
    val statusColor = statusColorFor(project.status)

    GlassCard(
        highlighted = project.status == BuildStatus.BUILDING,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accents.softGlowBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = modeIcon(project.mode),
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.repoName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(text = project.mode.shortLabel.uppercase(), color = accents.secondary)
                        StatusBadge(text = project.status.label, color = statusColor)
                    }
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Project options",
                        tint = VortexPalette.TextPrimary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(Color(0xFF141B30))
                ) {
                    DropdownMenuItem(
                        text = { Text("View Logs/Errors", color = VortexPalette.TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Terminal, null, tint = VortexPalette.LogBuild)
                        },
                        onClick = {
                            menuExpanded = false
                            onViewLogs()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Open in Build Tab", color = VortexPalette.TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Edit, null, tint = accents.primary)
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenInBuild()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Repo/APK Actions", color = VortexPalette.TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.OpenInNew, null, tint = accents.secondary)
                        },
                        onClick = {
                            menuExpanded = false
                            onRepoApkActions()
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = project.prompt,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (project.lastError.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = project.lastError,
                color = VortexPalette.LogErr,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (project.lastSummary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = project.lastSummary,
                color = VortexPalette.TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Model: ${project.lastModel}",
                fontSize = 11.sp,
                color = VortexPalette.TextMuted
            )
            Text(
                text = updatedLabel,
                fontSize = 11.sp,
                color = VortexPalette.TextMuted
            )
        }
    }
}

@Composable
private fun RepoApkActionsDialog(
    project: VortexProject,
    onDismiss: () -> Unit,
    onRebuild: () -> Unit,
    onDelete: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val accents = LocalVortexAccents.current
    val repoUrl = "https://github.com/search?q=${Uri.encode(project.repoName)}"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF12182B),
        titleContentColor = VortexPalette.TextPrimary,
        textContentColor = VortexPalette.TextSecondary,
        title = {
            Column {
                Text("Repo / APK Actions", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(project.repoName, color = accents.primary, fontSize = 12.5.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Manage repository references, rerun the AI build plan, or clean up this project entry.",
                    style = MaterialTheme.typography.bodySmall
                )
                GlassPillButton(
                    text = "Copy Repo Name",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        clipboard.setText(AnnotatedString(project.repoName))
                        onNotify("Copied ${project.repoName}")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                GlassPillButton(
                    text = "Copy Build Prompt",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        clipboard.setText(AnnotatedString(project.prompt))
                        onNotify("Copied AI Build Prompt")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                GlassPillButton(
                    text = "Open GitHub Search",
                    icon = Icons.Rounded.OpenInNew,
                    tint = accents.primary,
                    borderColor = accents.primary.copy(alpha = 0.45f),
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                        } catch (_: Exception) {
                            onNotify("Unable to open browser")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                GlassPillButton(
                    text = "Trigger Rebuild",
                    icon = Icons.Rounded.PlayArrow,
                    tint = VortexPalette.LogOk,
                    borderColor = VortexPalette.LogOk.copy(alpha = 0.45f),
                    onClick = onRebuild,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(2.dp))
                GlassPillButton(
                    text = "Delete Project",
                    icon = Icons.Rounded.Delete,
                    tint = VortexPalette.LogErr,
                    borderColor = VortexPalette.LogErr.copy(alpha = 0.45f),
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = accents.primary)
            }
        }
    )
}

private fun statusColorFor(status: BuildStatus): Color = when (status) {
    BuildStatus.READY -> VortexPalette.LogOk
    BuildStatus.BUILDING -> VortexPalette.LogBuild
    BuildStatus.FAILED -> VortexPalette.LogErr
    BuildStatus.DRAFT -> VortexPalette.TextSecondary
    BuildStatus.NEEDS_KEY -> VortexPalette.LogWarn
}
