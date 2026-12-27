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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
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
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = Color(0xFF10182E),
            titleContentColor = VortexPalette.TextPrimary,
            textContentColor = VortexPalette.TextSecondary,
            title = { Text("Delete Project?") },
            text = { Text("This removes the project card from Vortex Studio history. Your GitHub repo stays untouched.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteId?.let(onDeleteProject)
                    pendingDeleteId = null
                }) {
                    Text("Delete", color = VortexPalette.LogErr)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text("Cancel", color = accents.primary)
                }
            }
        )
    }

    val dl = state.apkDownloadState
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (dl.isDownloading || dl.isPaused || dl.downloadedFilePath != null || dl.errorMessage != null) {
            item(key = "apk_download_banner") {
                GlassCard(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dl.fileName.ifBlank { dl.repoName.ifBlank { "APK Download" } },
                            color = VortexPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                        TextButton(onClick = onDismissDownload) {
                            Text("Dismiss", color = VortexPalette.TextMuted, fontSize = 11.5.sp)
                        }
                    }
                    if (dl.isDownloading && dl.totalBytes > 0L) {
                        val progress = (dl.bytesDownloaded.toFloat() / dl.totalBytes.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)),
                            color = accents.primary,
                            trackColor = Color.White.copy(alpha = 0.12f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${formatBytes(dl.bytesDownloaded)} / ${formatBytes(dl.totalBytes)} • ${dl.statusMessage}",
                            color = VortexPalette.TextSecondary,
                            fontSize = 11.sp
                        )
                    } else if (dl.isDownloading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)),
                            color = accents.primary,
                            trackColor = Color.White.copy(alpha = 0.12f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(dl.statusMessage, color = VortexPalette.TextSecondary, fontSize = 11.sp)
                    } else if (dl.errorMessage != null) {
                        Text(dl.errorMessage, color = VortexPalette.LogErr, fontSize = 11.5.sp)
                    } else if (dl.downloadedFilePath != null) {
                        val file = remember(dl.downloadedFilePath) { File(dl.downloadedFilePath) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = VortexPalette.LogOk, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ready (${dl.releaseTag})", color = VortexPalette.LogOk, fontSize = 12.sp)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = accents.primary.copy(alpha = 0.20f),
                                modifier = Modifier.clickable { if (file.exists()) onInstallApk(file) }
                            ) {
                                Text(
                                    text = "Install",
                                    color = accents.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    if (dl.isDownloading) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = onPauseDownload) {
                            Icon(Icons.Rounded.Pause, null, tint = accents.secondary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pause", color = accents.secondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (state.projects.isEmpty()) {
            item(key = "empty_projects") {
                GlassCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "No Projects Yet",
                            color = VortexPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        )
                        Text(
                            text = "Generate your first project in the Build tab to track builds and download APKs here.",
                            color = VortexPalette.TextSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        } else {
            items(state.projects, key = { it.id }) { project ->
                val fullRepo = resolveFullRepo(project)
                val cachedApk = remember(project.repoName, dl.downloadedFilePath) { getCachedApk(project.repoName) }
                val partialBytes = remember(project.repoName, dl.isPaused) { getPartialBytes(project.repoName) }
                val statusColor = when (project.status) {
                    BuildStatus.SUCCESS -> VortexPalette.LogOk
                    BuildStatus.FAILED -> VortexPalette.LogErr
                    BuildStatus.GENERATING, BuildStatus.PUSHING, BuildStatus.BUILDING -> accents.primary
                    BuildStatus.QUEUED -> VortexPalette.TextMuted
                }

                GlassCard(highlighted = project.status == BuildStatus.SUCCESS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.repoName,
                                color = VortexPalette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${project.mode.shortLabel} • ${dateFmt.format(Date(project.updatedAt))}",
                                color = VortexPalette.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = statusColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = project.status.label,
                                color = statusColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Model: ${project.modelUsed}",
                        color = accents.primary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                    if (project.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = project.summary,
                            color = VortexPalette.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ActionChip("Edit", Icons.Rounded.Edit) { onOpenInBuild(project) }
                        ActionChip("Logs", Icons.Rounded.Terminal) { onViewLogs(project) }
                        ActionChip("Rebuild", Icons.Rounded.Refresh) { onRebuildProject(project) }
                        if (project.githubUrl.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(project.githubUrl))
                                    onNotify("Copied $fullRepo URL")
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, "Copy", tint = VortexPalette.TextSecondary, modifier = Modifier.size(15.dp))
                            }
                            IconButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(project.githubUrl)))
                                    }
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.OpenInNew, "Open", tint = accents.primary, modifier = Modifier.size(15.dp))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = { pendingDeleteId = project.id },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, "Delete", tint = VortexPalette.LogErr.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                        }
                    }

                    if (project.mode.requiresPersistentKeystore && project.githubUrl.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = accents.primary.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, accents.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable { onDownloadApk(project, false) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Download, null, tint = accents.primary, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (partialBytes > 0L) "Resume (${formatBytes(partialBytes)})" else "Download APK",
                                        color = accents.primary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (cachedApk != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = accents.secondary.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, accents.secondary.copy(alpha = 0.50f)),
                                    modifier = Modifier.clickable { onInstallApk(cachedApk) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.InstallMobile, null, tint = accents.secondary, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Install APK",
                                            color = accents.secondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ActionChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color(0x660B1224),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = VortexPalette.TextSecondary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, color = VortexPalette.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}
