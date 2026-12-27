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
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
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
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(state.projects, key = { it.id }) { proj ->
            val cachedApk = getCachedApk(proj.repoName)
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(proj.repoName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(
                            text = "${proj.mode.shortLabel} • ${dateFmt.format(Date(proj.createdAt))}",
                            fontSize = 11.5.sp,
                            color = accents.primary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when (proj.status) {
                                    BuildStatus.SUCCESS -> VortexPalette.LogOk.copy(alpha = 0.2f)
                                    BuildStatus.BUILDING -> accents.primary.copy(alpha = 0.2f)
                                    BuildStatus.FAILED -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                    BuildStatus.IDLE -> Color.White.copy(alpha = 0.1f)
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = proj.status.name,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (proj.status) {
                                BuildStatus.SUCCESS -> VortexPalette.LogOk
                                BuildStatus.BUILDING -> accents.primary
                                BuildStatus.FAILED -> Color(0xFFEF4444)
                                BuildStatus.IDLE -> Color.White
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(proj.prompt, fontSize = 12.sp, color = VortexPalette.TextSecondary, maxLines = 2)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row {
                        IconButton(onClick = { onOpenInBuild(proj) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.rounded.Edit, contentDescription = "Edit in Build", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        IconButton(onClick = { onViewLogs(proj) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.rounded.Terminal, contentDescription = "View Logs", tint = accents.primary, modifier = Modifier.size(18.dp))
                        }
                        if (cachedApk != null) {
                            Spacer(Modifier.width(6.dp))
                            IconButton(onClick = { onInstallApk(cachedApk) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.rounded.InstallMobile, contentDescription = "Install APK", tint = VortexPalette.LogOk, modifier = Modifier.size(18.dp))
                            }
                        } else if (proj.mode.requiresPersistentKeystore) {
                            Spacer(Modifier.width(6.dp))
                            IconButton(onClick = { onDownloadApk(proj, false) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.rounded.Download, contentDescription = "Download APK", tint = accents.secondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    IconButton(onClick = { pendingDeleteId = proj.id }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.rounded.Delete, contentDescription = "Delete Project", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
