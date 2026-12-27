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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.vortexstudio.ai.model.ApkDownloadState
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.GlassPillButton
import com.vortexstudio.ai.ui.components.StatusBadge
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import java.io.File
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
    onDownloadApk: (VortexProject, Boolean) -> Unit,
    onPauseDownload: () -> Unit,
    onDismissDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
    getCachedApk: (String) -> File?,
    getPartialBytes: (String) -> Long,
    resolveFullRepo: (VortexProject) -> String,
    formatBytes: (Long) -> String,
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
                        modifier = Modifier.size(38.dp)
                    )
                    Text("No projects yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Create a project in the Build tab to generate code, persistent keystore CI, and signed releases.",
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
        if (state.apkDownloadState.isVisible) {
            item(key = "apk_download_card") {
                ApkDownloadProgressCard(
                    dl = state.apkDownloadState,
                    projects = state.projects,
                    onPause = onPauseDownload,
                    onRetry = { project, reset -> onDownloadApk(project, reset) },
                    onInstall = onInstallApk,
                    onDismiss = onDismissDownload,
                    formatBytes = formatBytes
                )
            }
        }

        items(items = state.projects, key = { it.id }) { project ->
            val fullRepo = resolveFullRepo(project)
            val cachedApk = getCachedApk(fullRepo)
            val partialBytes = getPartialBytes(fullRepo)
            val modeIcon: ImageVector = when (project.mode) {
                BuildMode.PLUGIN -> Icons.Rounded.Extension
                BuildMode.MOD -> Icons.Rounded.Tune
                BuildMode.ANDROID_APP -> Icons.Rounded.PhoneAndroid
                BuildMode.GODOT_GAME -> Icons.Rounded.Memory
                BuildMode.SCRIPT -> Icons.Rounded.Code
                BuildMode.MY_EDITION -> Icons.Rounded.Tune
            }
            val statusColor = when (project.status) {
                BuildStatus.READY -> VortexPalette.LogOk
                BuildStatus.BUILDING -> accents.primary
                BuildStatus.FAILED -> VortexPalette.LogErr
                BuildStatus.DRAFT -> VortexPalette.TextSecondary
                BuildStatus.NEEDS_KEY -> VortexPalette.LogWarn
            }
            var menuExpanded by remember { mutableStateOf(false) }

            GlassCard(cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accents.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accents.primary.copy(alpha = 0.32f))
                        ) {
                            Icon(
                                imageVector = modeIcon,
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.padding(8.dp).size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.repoName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${project.mode.label} • ${dateFormatter.format(Date(project.updatedAt))}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusBadge(text = project.status.label, color = statusColor)
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Project actions",
                                    tint = VortexPalette.TextPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                modifier = Modifier.background(Color(0xFF10172B))
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Download / Resume Latest APK", color = accents.primary, fontWeight = FontWeight.SemiBold) },
                                    leadingIcon = { Icon(Icons.Rounded.Download, null, tint = accents.primary) },
                                    onClick = {
                                        menuExpanded = false
                                        onDownloadApk(project, false)
                                    }
                                )
                                if (partialBytes > 0L) {
                                    DropdownMenuItem(
                                        text = { Text("Restart APK Download", color = VortexPalette.LogWarn) },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = VortexPalette.LogWarn) },
                                        onClick = {
                                            menuExpanded = false
                                            onDownloadApk(project, true)
                                        }
                                    )
                                }
                                if (cachedApk != null) {
                                    DropdownMenuItem(
                                        text = { Text("Install Cached APK", color = VortexPalette.LogOk) },
                                        leadingIcon = { Icon(Icons.Rounded.InstallMobile, null, tint = VortexPalette.LogOk) },
                                        onClick = {
                                            menuExpanded = false
                                            onInstallApk(cachedApk)
                                        }
                                    )
                                }
                                if (fullRepo.contains("/")) {
                                    DropdownMenuItem(
                                        text = { Text("Open Repo on GitHub", color = VortexPalette.TextPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.OpenInNew, null, tint = VortexPalette.TextSecondary) },
                                        onClick = {
                                            menuExpanded = false
                                            openUrl(context, "https://github.com/$fullRepo", onNotify)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open Releases Page", color = VortexPalette.TextPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.OpenInNew, null, tint = VortexPalette.TextSecondary) },
                                        onClick = {
                                            menuExpanded = false
                                            openUrl(context, "https://github.com/$fullRepo/releases", onNotify)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Copy Repo URL", color = VortexPalette.TextPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = VortexPalette.TextSecondary) },
                                        onClick = {
                                            menuExpanded = false
                                            clipboard.setText(AnnotatedString("https://github.com/$fullRepo"))
                                            onNotify("Copied repository URL")
                                        }
                                    )
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                DropdownMenuItem(
                                    text = { Text("View Live Logs", color = VortexPalette.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Terminal, null, tint = VortexPalette.TextSecondary) },
                                    onClick = {
                                        menuExpanded = false
                                        onViewLogs(project)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Open in Build", color = VortexPalette.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = VortexPalette.TextSecondary) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenInBuild(project)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rebuild Project", color = VortexPalette.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = VortexPalette.TextSecondary) },
                                    onClick = {
                                        menuExpanded = false
                                        onRebuildProject(project)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Project", color = VortexPalette.LogErr) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = VortexPalette.LogErr) },
                                    onClick = {
                                        menuExpanded = false
                                        deleteCandidate = project
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = project.lastSummary.ifBlank { project.prompt },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(text = project.lastModel, color = accents.secondary)
                    if (project.mode.requiresPersistentKeystore) {
                        StatusBadge(
                            text = "Signed CI",
                            color = VortexPalette.LogOk,
                            icon = Icons.Rounded.Security
                        )
                    }
                    if (cachedApk != null) {
                        StatusBadge(
                            text = "APK Ready",
                            color = VortexPalette.LogOk,
                            icon = Icons.Rounded.CheckCircle
                        )
                    } else if (partialBytes > 0L) {
                        StatusBadge(
                            text = "Resume ${formatBytes(partialBytes)}",
                            color = VortexPalette.LogWarn
                        )
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = Color(0xFF10172B),
            title = { Text("Delete ${target.repoName}?", color = VortexPalette.TextPrimary) },
            text = { Text("This removes the project record from Vortex Studio. Your GitHub repo is untouched.", color = VortexPalette.TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProject(target.id)
                    deleteCandidate = null
                }) {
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
private fun ApkDownloadProgressCard(
    dl: ApkDownloadState,
    projects: List<VortexProject>,
    onPause: () -> Unit,
    onRetry: (VortexProject, Boolean) -> Unit,
    onInstall: (File) -> Unit,
    onDismiss: () -> Unit,
    formatBytes: (Long) -> String
) {
    val accents = LocalVortexAccents.current
    val project = projects.firstOrNull { it.id == dl.projectId }

    GlassCard(highlighted = true, cornerRadius = 18.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = dl.fileName.ifBlank { "APK Download" },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (dl.attempt > 0) {
                StatusBadge(
                    text = "Try ${dl.attempt}/${dl.maxAttempts}",
                    color = if (dl.errorMessage != null) VortexPalette.LogWarn else accents.primary
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = dl.statusMessage,
            style = MaterialTheme.typography.bodySmall,
            color = if (dl.errorMessage != null) VortexPalette.LogWarn else VortexPalette.TextSecondary
        )

        if (dl.isDownloading) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { dl.progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                color = accents.primary,
                trackColor = Color.White.copy(alpha = 0.1f)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatBytes(dl.bytesDownloaded)} / ${if (dl.totalBytes > 0) formatBytes(dl.totalBytes) else "?"}",
                fontSize = 11.sp,
                color = VortexPalette.TextMuted
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (dl.isDownloading) {
                GlassPillButton(
                    text = "Pause",
                    onClick = onPause,
                    icon = Icons.Rounded.Pause,
                    tint = VortexPalette.LogWarn
                )
            } else if (dl.completedFilePath != null) {
                GlassPillButton(
                    text = "Install APK",
                    onClick = { onInstall(File(dl.completedFilePath)) },
                    icon = Icons.Rounded.InstallMobile,
                    tint = VortexPalette.LogOk
                )
            } else if (project != null) {
                GlassPillButton(
                    text = "Resume / Retry",
                    onClick = { onRetry(project, false) },
                    icon = Icons.Rounded.Download,
                    tint = accents.primary
                )
                GlassPillButton(
                    text = "Restart",
                    onClick = { onRetry(project, true) },
                    icon = Icons.Rounded.Refresh,
                    tint = VortexPalette.LogWarn
                )
            }
            GlassPillButton(
                text = "Dismiss",
                onClick = onDismiss,
                tint = VortexPalette.TextSecondary
            )
        }
    }
}

private fun openUrl(context: android.content.Context, url: String, onNotify: (String) -> Unit) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        onNotify("Could not open browser")
    }
}
