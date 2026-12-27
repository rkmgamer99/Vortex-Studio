package com.vortexstudio.ai.ui.screens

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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
                TextButton(
                    onClick = {
                        pendingDeleteId?.let { onDeleteProject(it) }
                        pendingDeleteId = null
                    }
                ) {
                    Text("Delete", color = Color(0xFFEF4444))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }

    if (state.projects.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No projects forged yet. Create one in Build!", color = VortexPalette.TextSecondary, fontSize = 14.sp)
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(state.projects, key = { it.id }) { project ->
            val cachedApk = getCachedApk(project.repoName)
            val partialBytes = getPartialBytes(project.repoName)
            val dlState = state.apkDownloadState
            val isDownloadingThis = dlState.isDownloading && dlState.projectId == project.id

            val statusColor = when (project.status) {
                BuildStatus.SUCCESS -> Color(0xFF34D399)
                BuildStatus.FAILED -> Color(0xFFF87171)
                BuildStatus.BUILDING, BuildStatus.GENERATING, BuildStatus.PUSHING -> accents.primary
                BuildStatus.QUEUED -> VortexPalette.TextSecondary
            }

            GlassCard(highlighted = isDownloadingThis) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = resolveFullRepo(project),
                            fontSize = 11.sp,
                            color = VortexPalette.TextSecondary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusColor.copy(alpha = 0.16f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = project.status.label.uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = project.targetSummary.ifBlank { project.mode.targetTag },
                    fontSize = 11.5.sp,
                    color = accents.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = project.prompt,
                    fontSize = 12.sp,
                    color = VortexPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Updated ${dateFmt.format(Date(project.updatedAt))}" +
                        if (project.modelUsed.isNotBlank()) " • ${project.modelUsed}" else "",
                    fontSize = 10.5.sp,
                    color = VortexPalette.TextMuted
                )

                if (project.errorSummary.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = project.errorSummary,
                        fontSize = 11.sp,
                        color = Color(0xFFF87171),
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isDownloadingThis) {
                    Spacer(Modifier.height(10.dp))
                    val progress = if (dlState.totalBytes > 0L) {
                        (dlState.bytesDownloaded.toFloat() / dlState.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else null
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = accents.primary,
                            trackColor = Color(0x28FFFFFF)
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = accents.primary,
                            trackColor = Color(0x28FFFFFF)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatBytes(dlState.bytesDownloaded)} / ${formatBytes(dlState.totalBytes)}",
                            fontSize = 11.sp,
                            color = VortexPalette.TextSecondary,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Pause",
                            fontSize = 11.sp,
                            color = Color(0xFFFBBF24),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable(onClick = onPauseDownload)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onViewLogs(project) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Terminal, contentDescription = "Logs", tint = accents.primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onOpenInBuild(project) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onRebuildProject(project) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rebuild", tint = accents.secondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { pendingDeleteId = project.id }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
                        }
                    }

                    if (project.mode.requiresPersistentKeystore) {
                        if (cachedApk != null && !isDownloadingThis) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x2810B981))
                                    .clickable { onInstallApk(cachedApk) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Install", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF34D399))
                            }
                        } else if (!isDownloadingThis) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accents.primary.copy(alpha = 0.16f))
                                    .clickable {
                                        onDownloadApk(project, partialBytes == 0L)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, tint = accents.primary,
                                    modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (partialBytes > 0L) "Resume" else "APK",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accents.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
