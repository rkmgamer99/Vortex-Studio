package com.vortexstudio.ai.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents

@Composable
fun ProjectsScreen(
    state: VortexUiState,
    onDeleteProject: (String) -> Unit = {},
    onEditProject: (VortexProject) -> Unit = {},
    onOpenLogs: (String) -> Unit = {},
    onDownloadApk: (VortexProject) -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onInstallApk: (String) -> Unit = {}
) {
    val accents = LocalVortexAccents.current
    val context = LocalContext.current
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteTitle by remember { mutableStateOf("") }

    val dlState = state.apkDownloadState
    val isDownloading = readBoolProp(dlState, "isDownloading", "downloading", "isActive", "active")
    val dlFileName = readStringProp(dlState, "fileName", "repoName", "title")
    val dlStatus = readStringProp(dlState, "statusMessage", "status", "message")
    val dlDownloaded = readLongProp(dlState, "bytesDownloaded", "downloadedBytes")
    val dlTotal = readLongProp(dlState, "totalBytes")
    val dlLocalPath = readStringProp(dlState, "downloadedFilePath", "localFilePath", "filePath", "apkFilePath")
    val dlError = readStringProp(dlState, "error", "errorMessage")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PROJECTS WORKSPACE",
                            color = accents.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${state.projects.size} Saved Forge Project(s)",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = accents.secondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        if (isDownloading || dlError.isNotBlank() || dlLocalPath.isNotBlank()) {
            item {
                GlassCard(highlighted = isDownloading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (dlFileName.isNotBlank()) dlFileName else "APK Download",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isDownloading) {
                            IconButton(
                                onClick = onCancelDownload,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel Download",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (dlStatus.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = dlStatus,
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                    if (isDownloading) {
                        Spacer(Modifier.height(8.dp))
                        if (dlTotal > 0L) {
                            val fraction = (dlDownloaded.toFloat() / dlTotal.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = accents.primary,
                                trackColor = Color.White.copy(alpha = 0.1f)
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = accents.primary,
                                trackColor = Color.White.copy(alpha = 0.1f)
                            )
                        }
                    }
                    if (dlError.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = dlError,
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp
                        )
                    }
                    if (dlLocalPath.isNotBlank() && !isDownloading) {
                        Spacer(Modifier.height(10.dp))
                        VortexGradientButton(
                            text = "Install Downloaded APK",
                            onClick = { onInstallApk(dlLocalPath) },
                            icon = Icons.Rounded.InstallMobile
                        )
                    }
                }
            }
        }

        if (state.projects.isEmpty()) {
            item {
                GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No Projects Yet",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Create an Android app, Minecraft plugin/mod, Godot game, or script in the Build tab to track builds and download APKs here.",
                            color = Color(0xFF94A3B8),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            items(state.projects) { project ->
                val projectId = readStringProp(project, "id")
                val repoName = readStringProp(project, "repoName", "name", "title").ifBlank { "Unnamed Project" }
                val promptText = readStringProp(project, "prompt", "description", "summary")
                val statusRaw = readEnumName(project, "status", "buildStatus").ifBlank { "READY" }
                val modeLabel = readModeLabel(project)
                val modelUsed = readStringProp(project, "modelUsed", "model", "activeModel")
                val repoUrl = readStringProp(project, "repoUrl", "githubUrl", "htmlUrl", "workflowUrl")
                val apkPath = readStringProp(project, "localApkPath", "apkFilePath", "apkPath")
                val isApkMode = isApkTarget(project)

                val statusColor = when {
                    statusRaw.contains("SUCC", ignoreCase = true) || statusRaw.contains("COMP", ignoreCase = true) -> Color(0xFF10B981)
                    statusRaw.contains("FAIL", ignoreCase = true) || statusRaw.contains("ERR", ignoreCase = true) -> Color(0xFFEF4444)
                    statusRaw.contains("BUILD", ignoreCase = true) || statusRaw.contains("PROG", ignoreCase = true) || statusRaw.contains("GEN", ignoreCase = true) -> accents.primary
                    else -> Color(0xFFF59E0B)
                }

                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = repoName,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (modeLabel.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = modeLabel,
                                    color = accents.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusColor.copy(alpha = 0.16f))
                                .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = statusRaw,
                                color = statusColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    if (promptText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = promptText,
                            color = Color(0xFFCBD5E1),
                            fontSize = 12.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (modelUsed.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Model: $modelUsed",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProjectActionChip(
                            label = "Edit",
                            icon = Icons.Rounded.Edit,
                            tint = accents.primary,
                            onClick = { onEditProject(project) },
                            modifier = Modifier.weight(1f)
                        )
                        ProjectActionChip(
                            label = "Logs",
                            icon = Icons.Rounded.Terminal,
                            tint = accents.secondary,
                            onClick = { onOpenLogs(projectId) },
                            modifier = Modifier.weight(1f)
                        )
                        if (repoUrl.isNotBlank()) {
                            ProjectActionChip(
                                label = "GitHub",
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                tint = Color(0xFF94A3B8),
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IconButton(
                            onClick = {
                                pendingDeleteId = projectId
                                pendingDeleteTitle = repoName
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete Project",
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (isApkMode) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VortexGradientButton(
                                text = if (isDownloading) "Downloading..." else "Download APK",
                                onClick = { onDownloadApk(project) },
                                enabled = !isDownloading,
                                icon = Icons.Rounded.Download,
                                modifier = Modifier.weight(1f)
                            )
                            if (apkPath.isNotBlank()) {
                                ProjectActionChip(
                                    label = "Install",
                                    icon = Icons.Rounded.InstallMobile,
                                    tint = Color(0xFF10B981),
                                    onClick = { onInstallApk(apkPath) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = Color(0xFF12182B),
            title = {
                Text(
                    text = "Delete Project",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Remove '$pendingDeleteTitle' from your local Vortex Studio workspace? This does not delete the remote GitHub repository.",
                    color = Color(0xFFCBD5E1)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val idToDelete = pendingDeleteId
                        pendingDeleteId = null
                        if (!idToDelete.isNullOrBlank()) {
                            onDeleteProject(idToDelete)
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteId = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF94A3B8))
                ) {
                    Text("Cancel")
                }
            }
        )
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
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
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
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun readPropRaw(target: Any, vararg names: String): Any? {
    for (name in names) {
        val viaField = runCatching {
            val field = target.javaClass.getDeclaredField(name)
            field.isAccessible = true
            field.get(target)
        }.getOrNull()
        if (viaField != null) return viaField

        val getterName = "get" + name.replaceFirstChar { it.uppercaseChar() }
        val viaGetter = runCatching {
            target.javaClass.getMethod(getterName).invoke(target)
        }.getOrNull()
        if (viaGetter != null) return viaGetter
    }
    return null
}

private fun readStringProp(target: Any, vararg names: String): String {
    val raw = readPropRaw(target, *names) ?: return ""
    return raw as? String ?: raw.toString()
}

private fun readLongProp(target: Any, vararg names: String): Long {
    val raw = readPropRaw(target, *names) ?: return 0L
    return (raw as? Number)?.toLong() ?: 0L
}

private fun readBoolProp(target: Any, vararg names: String): Boolean {
    val raw = readPropRaw(target, *names) ?: return false
    return raw as? Boolean ?: false
}

private fun readEnumName(target: Any, vararg names: String): String {
    val raw = readPropRaw(target, *names) ?: return ""
    return if (raw is Enum<*>) raw.name else raw.toString()
}

private fun readModeLabel(project: VortexProject): String {
    val modeObj = readPropRaw(project, "mode", "buildMode") ?: return ""
    return readStringProp(modeObj, "label", "shortLabel").ifBlank { modeObj.toString() }
}

private fun isApkTarget(project: VortexProject): Boolean {
    val modeName = readEnumName(project, "mode", "buildMode")
    return modeName == "ANDROID_APP" || modeName == "GODOT_GAME" || modeName == "MY_EDITION"
}
