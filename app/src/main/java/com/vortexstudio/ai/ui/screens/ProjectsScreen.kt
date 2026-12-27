package com.vortexstudio.ai.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.LogEntry
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ProjectStatusFilter(val label: String) {
    ALL("All"),
    READY("Ready"),
    ACTIVE("Building"),
    FAILED("Failed")
}

private data class ProjectDownloadSnapshot(
    val isDownloading: Boolean,
    val isPaused: Boolean,
    val repoName: String,
    val fileName: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val attempt: Int,
    val maxAttempts: Int,
    val statusMessage: String,
    val errorMessage: String,
    val downloadedFile: File?
)

@OptIn(ExperimentalMaterial3Api::class)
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

    var pendingDeleteProject by remember { mutableStateOf<VortexProject?>(null) }
    var menuProject by remember { mutableStateOf<VortexProject?>(null) }
    var logsSheetProject by remember { mutableStateOf<VortexProject?>(null) }
    var detailProject by remember { mutableStateOf<VortexProject?>(null) }
    var statusFilter by remember { mutableStateOf(ProjectStatusFilter.ALL) }

    val downloadSnapshot = remember(state.apkDownloadState) {
        readDownloadSnapshot(state.apkDownloadState)
    }

    val filteredProjects = remember(state.projects, statusFilter) {
        when (statusFilter) {
            ProjectStatusFilter.ALL -> state.projects
            ProjectStatusFilter.READY -> state.projects.filter { isProjectSuccess(it.status) }
            ProjectStatusFilter.ACTIVE -> state.projects.filter { isProjectActive(it.status) }
            ProjectStatusFilter.FAILED -> state.projects.filter { isProjectFailed(it.status) }
        }
    }

    val readyCount = remember(state.projects) { state.projects.count { isProjectSuccess(it.status) } }
    val failedCount = remember(state.projects) { state.projects.count { isProjectFailed(it.status) } }

    BackHandler(enabled = detailProject != null) {
        detailProject = null
    }

    fun openInGitHub(project: VortexProject) {
        val fullRepo = resolveFullRepo(project)
        val url = resolveProjectRepoUrl(project, fullRepo)
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            onNotify("Opening $fullRepo in GitHub")
        }.onFailure {
            clipboard.setText(AnnotatedString(url))
            onNotify("Could not open browser. Repo URL copied.")
        }
    }

    fun copyProjectDetails(project: VortexProject) {
        val fullRepo = resolveFullRepo(project)
        val repoUrl = resolveProjectRepoUrl(project, fullRepo)
        val toolchain = resolveProjectToolchainLabel(project, state.workspaceConfig)
        val updated = formatTimestamp(resolveProjectTimestamp(project), dateFmt)
        val text = buildString {
            appendLine("Project: ${project.repoName}")
            appendLine("Repository: $fullRepo")
            appendLine("URL: $repoUrl")
            appendLine("Mode: ${project.mode.label} (${project.mode.targetTag})")
            appendLine("Toolchain: $toolchain")
            appendLine("Status: ${statusDisplayLabel(project.status)}")
            if (updated.isNotBlank()) appendLine("Updated: $updated")
            if (project.prompt.isNotBlank()) {
                appendLine("Prompt:")
                append(project.prompt.trim())
            }
        }
        clipboard.setText(AnnotatedString(text))
        onNotify("Copied repo URL & details for ${project.repoName}")
    }

    pendingDeleteProject?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProject = null },
            containerColor = Color(0xEE0E1529),
            titleContentColor = VortexPalette.TextPrimary,
            textContentColor = VortexPalette.TextSecondary,
            shape = RoundedCornerShape(22.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x26F43F5E))
                        .border(1.dp, Color(0x66F43F5E), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = Color(0xFFF43F5E),
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Delete Project?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "Remove \"${target.repoName}\" from Vortex Studio history? Your GitHub repository remains completely untouched.",
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (detailProject?.id == target.id) detailProject = null
                        onDeleteProject(target.id)
                        pendingDeleteProject = null
                    }
                ) {
                    Text(
                        text = "Delete",
                        color = Color(0xFFF43F5E),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProject = null }) {
                    Text("Cancel", color = VortexPalette.TextPrimary)
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (state.projects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(28.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(accents.softGlowBrush)
                                .border(1.dp, accents.borderBrush, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = "No Projects Forged Yet",
                            color = VortexPalette.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Launch your first build in the Build tab to track status, inspect logs, update prompts, and download APKs here.",
                            color = VortexPalette.TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "projects_summary_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStatPill(
                                label = "TOTAL",
                                value = state.projects.size.toString(),
                                accent = accents.primary,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStatPill(
                                label = "READY",
                                value = readyCount.toString(),
                                accent = Color(0xFF10B981),
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStatPill(
                                label = "FAILED",
                                value = failedCount.toString(),
                                accent = Color(0xFFF43F5E),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(ProjectStatusFilter.entries, key = { it.name }) { filter ->
                                val selected = statusFilter == filter
                                val chipColor by animateColorAsState(
                                    targetValue = when {
                                        !selected -> Color.White.copy(alpha = 0.05f)
                                        filter == ProjectStatusFilter.READY -> Color(0x2E10B981)
                                        filter == ProjectStatusFilter.FAILED -> Color(0x2EF43F5E)
                                        filter == ProjectStatusFilter.ACTIVE -> Color(0x2E22D3EE)
                                        else -> accents.primary.copy(alpha = 0.22f)
                                    },
                                    animationSpec = tween(200),
                                    label = "filter_bg"
                                )
                                val borderColor by animateColorAsState(
                                    targetValue = when {
                                        !selected -> Color.White.copy(alpha = 0.12f)
                                        filter == ProjectStatusFilter.READY -> Color(0xAA10B981)
                                        filter == ProjectStatusFilter.FAILED -> Color(0xAAF43F5E)
                                        filter == ProjectStatusFilter.ACTIVE -> Color(0xAA22D3EE)
                                        else -> accents.primary.copy(alpha = 0.85f)
                                    },
                                    animationSpec = tween(200),
                                    label = "filter_border"
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(chipColor)
                                        .border(1.dp, borderColor, RoundedCornerShape(50))
                                        .clickable { statusFilter = filter }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = filter.label,
                                        color = if (selected) Color.White else VortexPalette.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (downloadSnapshot.isDownloading || downloadSnapshot.isPaused ||
                    downloadSnapshot.errorMessage.isNotBlank() || downloadSnapshot.downloadedFile != null
                ) {
                    item(key = "active_apk_download") {
                        ApkDownloadProgressCard(
                            snapshot = downloadSnapshot,
                            formatBytes = formatBytes,
                            onPause = onPauseDownload,
                            onResume = {
                                val target = state.projects.firstOrNull {
                                    it.repoName.equals(downloadSnapshot.repoName, ignoreCase = true)
                                }
                                if (target != null) {
                                    onDownloadApk(target, false)
                                }
                            },
                            onDismiss = onDismissDownload,
                            onInstall = { file -> onInstallApk(file) }
                        )
                    }
                }

                if (filteredProjects.isEmpty()) {
                    item(key = "empty_filtered") {
                        GlassCard(contentPadding = PaddingValues(20.dp)) {
                            Text(
                                text = "No projects match \"${statusFilter.label}\".",
                                color = VortexPalette.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    items(filteredProjects, key = { it.id }) { project ->
                        val fullRepo = resolveFullRepo(project)
                        val cachedApk = getCachedApk(project.repoName)
                        val partialBytes = getPartialBytes(project.repoName)
                        val isHighlighted = state.editingProjectId == project.id || isProjectActive(project.status)
                        val toolchainLabel = resolveProjectToolchainLabel(project, state.workspaceConfig)
                        val timestampLabel = formatTimestamp(resolveProjectTimestamp(project), dateFmt)
                        val errorCount = state.logs.count {
                            it.projectId == project.id && isErrorLog(it.level.name)
                        }

                        ProjectGlassCard(
                            project = project,
                            fullRepo = fullRepo,
                            toolchainLabel = toolchainLabel,
                            timestampLabel = timestampLabel,
                            cachedApk = cachedApk,
                            partialBytes = partialBytes,
                            errorCount = errorCount,
                            highlighted = isHighlighted,
                            formatBytes = formatBytes,
                            onCardClick = { detailProject = project },
                            onMenuClick = { menuProject = project },
                            onInstallApk = { file -> onInstallApk(file) }
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = detailProject != null,
            enter = fadeIn(tween(220)) + slideInVertically(tween(280)) { it / 8 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 10 },
            modifier = Modifier.fillMaxSize()
        ) {
            detailProject?.let { project ->
                val fullRepo = resolveFullRepo(project)
                val toolchainLabel = resolveProjectToolchainLabel(project, state.workspaceConfig)
                val timestampLabel = formatTimestamp(resolveProjectTimestamp(project), dateFmt)
                val modelUsed = resolveProjectModel(project)
                val lastError = resolveProjectLastError(project)

                ProjectDetailUpdateOverlay(
                    project = project,
                    fullRepo = fullRepo,
                    toolchainLabel = toolchainLabel,
                    timestampLabel = timestampLabel,
                    modelUsed = modelUsed,
                    lastError = lastError,
                    cachedApk = getCachedApk(project.repoName),
                    onBack = { detailProject = null },
                    onCopyRepoUrl = {
                        copyProjectDetails(project)
                    },
                    onOpenGitHub = {
                        openInGitHub(project)
                    },
                    onOpenLogs = {
                        logsSheetProject = project
                    },
                    onInstallApk = onInstallApk,
                    onSendToBuild = { updatedPrompt ->
                        val trimmed = updatedPrompt.trim()
                        val updated = if (trimmed != project.prompt.trim()) {
                            project.copy(prompt = trimmed)
                        } else {
                            project
                        }
                        detailProject = null
                        onOpenInBuild(updated)
                        onNotify("Loaded ${project.repoName} into Build Studio")
                    }
                )
            }
        }
    }

    menuProject?.let { project ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val fullRepo = resolveFullRepo(project)
        val cachedApk = getCachedApk(project.repoName)
        val partialBytes = getPartialBytes(project.repoName)
        val errorCount = state.logs.count {
            it.projectId == project.id && isErrorLog(it.level.name)
        }
        val statusColor = projectStatusColor(project.status)

        ModalBottomSheet(
            onDismissRequest = { menuProject = null },
            sheetState = sheetState,
            containerColor = Color(0xF20B1224),
            scrimColor = Color(0xA602040B),
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 6.dp)
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.25f))
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xCC162038), Color(0xCC10182D))
                            )
                        )
                        .border(1.dp, statusColor.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.repoName,
                                color = VortexPalette.TextPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$fullRepo · ${project.mode.shortLabel}",
                                color = VortexPalette.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusBadgePill(status = project.status)
                    }
                }

                Spacer(Modifier.height(2.dp))

                GlassMenuActionRow(
                    icon = Icons.Rounded.Terminal,
                    title = "View Build Logs & Errors",
                    subtitle = if (errorCount > 0) "$errorCount error line(s) captured" else "Inspect console output & failure reasons",
                    accent = if (errorCount > 0) Color(0xFFF43F5E) else Color(0xFF22D3EE),
                    badgeText = if (errorCount > 0) errorCount.toString() else null,
                    onClick = {
                        menuProject = null
                        logsSheetProject = project
                    }
                )

                GlassMenuActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    title = "Copy Repo URL / Project Details",
                    subtitle = fullRepo,
                    accent = accents.primary,
                    onClick = {
                        menuProject = null
                        copyProjectDetails(project)
                    }
                )

                GlassMenuActionRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    title = "Open in GitHub",
                    subtitle = resolveProjectRepoUrl(project, fullRepo),
                    accent = Color(0xFFA855F7),
                    onClick = {
                        menuProject = null
                        openInGitHub(project)
                    }
                )

                GlassMenuActionRow(
                    icon = if (cachedApk != null) Icons.Rounded.InstallMobile else Icons.Rounded.Download,
                    title = "Download Latest Artifact / APK",
                    subtitle = when {
                        partialBytes > 0L -> "Resume partial download (${formatBytes(partialBytes)})"
                        cachedApk != null -> "Cached APK ready (${formatBytes(cachedApk.length())}) · tap to re-fetch"
                        else -> "Fetch latest release artifact from GitHub"
                    },
                    accent = Color(0xFF10B981),
                    onClick = {
                        menuProject = null
                        onDownloadApk(project, partialBytes == 0L)
                    }
                )

                if (cachedApk != null) {
                    GlassMenuActionRow(
                        icon = Icons.Rounded.InstallMobile,
                        title = "Install Cached APK",
                        subtitle = "${cachedApk.name} (${formatBytes(cachedApk.length())})",
                        accent = Color(0xFF34D399),
                        onClick = {
                            menuProject = null
                            onInstallApk(cachedApk)
                        }
                    )
                }

                GlassMenuActionRow(
                    icon = Icons.Rounded.Refresh,
                    title = "Rebuild / Retry",
                    subtitle = "Trigger a fresh AI & CI build run",
                    accent = Color(0xFFF59E0B),
                    onClick = {
                        menuProject = null
                        onRebuildProject(project)
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = Color.White.copy(alpha = 0.08f)
                )

                GlassMenuActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Delete Project",
                    subtitle = "Remove from Vortex Studio history only",
                    accent = Color(0xFFF43F5E),
                    destructive = true,
                    onClick = {
                        menuProject = null
                        pendingDeleteProject = project
                    }
                )

                Spacer(Modifier.height(10.dp))
            }
        }
    }

    logsSheetProject?.let { project ->
        BuildLogsDetailSheet(
            project = project,
            fullRepo = resolveFullRepo(project),
            allLogs = state.logs,
            lastErrorHint = resolveProjectLastError(project),
            onDismiss = { logsSheetProject = null },
            onCopyText = { text ->
                clipboard.setText(AnnotatedString(text))
                onNotify("Build log copied to clipboard")
            },
            onOpenLiveTerminal = {
                logsSheetProject = null
                onViewLogs(project)
            }
        )
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color(0xB80E162B))
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.36f),
                shape = shape
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = VortexPalette.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Text(
            text = value,
            color = accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun ProjectGlassCard(
    project: VortexProject,
    fullRepo: String,
    toolchainLabel: String,
    timestampLabel: String,
    cachedApk: File?,
    partialBytes: Long,
    errorCount: Int,
    highlighted: Boolean,
    formatBytes: (Long) -> String,
    onCardClick: () -> Unit,
    onMenuClick: () -> Unit,
    onInstallApk: (File) -> Unit
) {
    val accents = LocalVortexAccents.current
    val statusColor = projectStatusColor(project.status)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "project_card_scale"
    )
    val shape = RoundedCornerShape(20.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .border(
                width = if (highlighted) 1.25.dp else 1.dp,
                brush = if (highlighted) {
                    accents.borderBrush
                } else {
                    Brush.linearGradient(
                        listOf(
                            statusColor.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.14f),
                            accents.secondary.copy(alpha = 0.18f)
                        )
                    )
                },
                shape = shape
            ),
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xD4141E36), Color(0xCC0D1426))
                    )
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(98.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(statusColor, statusColor.copy(alpha = 0.35f))
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onCardClick
                    )
                    .padding(start = 13.dp, top = 13.dp, bottom = 13.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = project.repoName,
                        color = VortexPalette.TextPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatusBadgePill(status = project.status)
                }

                Text(
                    text = fullRepo,
                    color = VortexPalette.TextMuted,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MicroGlassTag(
                        text = project.mode.shortLabel,
                        color = accents.primary
                    )
                    MicroGlassTag(
                        text = toolchainLabel,
                        color = Color(0xFFA855F7)
                    )
                    if (errorCount > 0) {
                        MicroGlassTag(
                            text = "$errorCount err",
                            color = Color(0xFFF43F5E)
                        )
                    }
                }

                if (project.prompt.isNotBlank()) {
                    Text(
                        text = project.prompt.trim().replace("\n", " "),
                        color = VortexPalette.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (timestampLabel.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = VortexPalette.TextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = timestampLabel,
                                color = VortexPalette.TextMuted,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (cachedApk != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x2410B981))
                                .border(1.dp, Color(0x6610B981), RoundedCornerShape(50))
                                .clickable { onInstallApk(cachedApk) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Install · ${formatBytes(cachedApk.length())}",
                                color = Color(0xFF34D399),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (partialBytes > 0L) {
                        MicroGlassTag(
                            text = "Partial ${formatBytes(partialBytes)}",
                            color = Color(0xFFF59E0B)
                        )
                    } else {
                        Text(
                            text = "Tap to update",
                            color = accents.primary.copy(alpha = 0.8f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.04f))
                    .clickable(onClick = onMenuClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Project actions",
                    tint = VortexPalette.TextPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusBadgePill(status: BuildStatus) {
    val color = projectStatusColor(status)
    val active = isProjectActive(status)
    val pulseAlpha = if (active) {
        val transition = rememberInfiniteTransition(label = "proj_status_pulse")
        val v by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "proj_pulse_alpha"
        )
        v
    } else {
        1f
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .alpha(pulseAlpha)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = statusDisplayLabel(status),
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp
        )
    }
}

@Composable
private fun MicroGlassTag(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.13f))
            .border(0.8.dp, color.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GlassMenuActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    badgeText: String? = null,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "menu_row_scale"
    )
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(shape)
            .background(
                if (destructive) Color(0x1FF43F5E) else Color(0xB8141D35)
            )
            .border(
                width = 1.dp,
                color = if (destructive) Color(0x4DF43F5E) else Color.White.copy(alpha = 0.09f),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (destructive) Color(0xFFFDA4AF) else VortexPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = VortexPalette.TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.25f))
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badgeText,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuildLogsDetailSheet(
    project: VortexProject,
    fullRepo: String,
    allLogs: List<LogEntry>,
    lastErrorHint: String,
    onDismiss: () -> Unit,
    onCopyText: (String) -> Unit,
    onOpenLiveTerminal: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val projectLogs = remember(allLogs, project.id) {
        allLogs.filter { it.projectId == project.id }
    }
    var showSessionFallback by remember(project.id) { mutableStateOf(projectLogs.isEmpty()) }
    var errorsOnly by remember { mutableStateOf(false) }

    val sourceLogs = if (showSessionFallback) allLogs else projectLogs
    val displayedLogs = remember(sourceLogs, errorsOnly) {
        if (errorsOnly) {
            sourceLogs.filter { isErrorLog(it.level.name) || it.level.name.uppercase().contains("WARN") }
        } else {
            sourceLogs
        }
    }
    val failureLines = remember(sourceLogs, lastErrorHint) {
        buildList {
            if (lastErrorHint.isNotBlank()) add(lastErrorHint.trim())
            sourceLogs.filter { isErrorLog(it.level.name) }
                .map { logEntryMessage(it).trim() }
                .filter { it.isNotBlank() && it !in this }
                .forEach { add(it) }
        }
    }

    fun buildCopyPayload(): String = buildString {
        appendLine("=== VORTEX STUDIO BUILD LOG ===")
        appendLine("Project: ${project.repoName} ($fullRepo)")
        appendLine("Mode: ${project.mode.label}")
        appendLine("Status: ${statusDisplayLabel(project.status)}")
        if (failureLines.isNotEmpty()) {
            appendLine()
            appendLine("--- FAILURE REASONS ---")
            failureLines.forEach { appendLine("• $it") }
        }
        appendLine()
        appendLine("--- LOG OUTPUT (${displayedLogs.size} lines) ---")
        if (displayedLogs.isEmpty()) {
            appendLine("(No matching log lines recorded.)")
        } else {
            displayedLogs.forEach { entry ->
                val time = logEntryTime(entry)
                val prefix = if (time.isNotBlank()) "[$time] " else ""
                appendLine("$prefix[${entry.level.name}] ${logEntryMessage(entry)}")
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xF5080D1C),
        scrimColor = Color(0xB802040B),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.25f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x2422D3EE))
                        .border(1.dp, Color(0x6622D3EE), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        tint = Color(0xFF22D3EE),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Build Logs & Errors",
                        color = VortexPalette.TextPrimary,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${project.repoName} · ${statusDisplayLabel(project.status)}",
                        color = VortexPalette.TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = VortexPalette.TextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SheetToggleChip(
                    text = "All (${sourceLogs.size})",
                    selected = !errorsOnly,
                    accent = accents.primary,
                    onClick = { errorsOnly = false }
                )
                SheetToggleChip(
                    text = "Errors/Warn",
                    selected = errorsOnly,
                    accent = Color(0xFFF43F5E),
                    onClick = { errorsOnly = true }
                )
                if (projectLogs.isEmpty() && allLogs.isNotEmpty()) {
                    SheetToggleChip(
                        text = if (showSessionFallback) "Session" else "Project",
                        selected = showSessionFallback,
                        accent = Color(0xFFA855F7),
                        onClick = { showSessionFallback = !showSessionFallback }
                    )
                }
            }

            if (failureLines.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x26F43F5E))
                        .border(1.dp, Color(0x66F43F5E), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFF43F5E),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Exact Failure Reasons (${failureLines.size})",
                            color = Color(0xFFFDA4AF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    failureLines.take(5).forEach { reason ->
                        Text(
                            text = "• $reason",
                            color = Color(0xFFFFE4E6),
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xE6050914))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            ) {
                if (displayedLogs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (errorsOnly) {
                                "No errors or warnings recorded for this project."
                            } else {
                                "No build log lines found yet. Run a build or retry to stream live output."
                            },
                            color = VortexPalette.TextMuted,
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(displayedLogs.size) { index ->
                            val entry = displayedLogs[index]
                            val stripeColor = projectLogLevelColor(entry.level.name)
                            val time = logEntryTime(entry)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(stripeColor.copy(alpha = 0.08f))
                                    .padding(end = 8.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .heightIn(min = 18.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(stripeColor)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = entry.level.name.uppercase(),
                                            color = stripeColor,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        if (time.isNotBlank()) {
                                            Text(
                                                text = time,
                                                color = VortexPalette.TextMuted,
                                                fontSize = 9.5.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                    Text(
                                        text = logEntryMessage(entry),
                                        color = VortexPalette.TextPrimary.copy(alpha = 0.92f),
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xB8141E36))
                        .border(1.dp, accents.primary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable { onCopyText(buildCopyPayload()) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Copy Log",
                            color = VortexPalette.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accents.gradientBrush)
                        .clickable { onOpenLiveTerminal() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = Color(0xFF060A14),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Live Terminal",
                            color = Color(0xFF060A14),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetToggleChip(
    text: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (selected) accent.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else VortexPalette.TextSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectDetailUpdateOverlay(
    project: VortexProject,
    fullRepo: String,
    toolchainLabel: String,
    timestampLabel: String,
    modelUsed: String,
    lastError: String,
    cachedApk: File?,
    onBack: () -> Unit,
    onCopyRepoUrl: () -> Unit,
    onOpenGitHub: () -> Unit,
    onOpenLogs: () -> Unit,
    onInstallApk: (File) -> Unit,
    onSendToBuild: (String) -> Unit
) {
    val accents = LocalVortexAccents.current
    var updatePrompt by remember(project.id) { mutableStateOf(project.prompt) }
    val quickSuggestions = remember {
        listOf(
            "Fix any build errors",
            "Upgrade UI polish",
            "Add smooth animations",
            "Optimize performance"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF5080D1C), Color(0xF7050812), Color(0xF50A1124))
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xCC0D1528))
                .border(0.5.dp, Color.White.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = VortexPalette.TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Project Details",
                    color = VortexPalette.TextPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = project.repoName,
                    color = accents.primary,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusBadgePill(status = project.status)
            Spacer(Modifier.width(4.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(highlighted = true, cornerRadius = 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "REPOSITORY",
                                color = VortexPalette.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = project.repoName,
                                color = VortexPalette.TextPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = fullRepo,
                                color = accents.primary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallGlassIconButton(
                                icon = Icons.Rounded.ContentCopy,
                                tint = accents.primary,
                                contentDescription = "Copy details",
                                onClick = onCopyRepoUrl
                            )
                            SmallGlassIconButton(
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                tint = Color(0xFFA855F7),
                                contentDescription = "Open GitHub",
                                onClick = onOpenGitHub
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricBox(
                            label = "MODE",
                            value = project.mode.label,
                            icon = Icons.Rounded.Code,
                            accent = accents.primary,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricBox(
                            label = "JAVA / MC",
                            value = toolchainLabel,
                            icon = Icons.Rounded.Memory,
                            accent = Color(0xFFA855F7),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricBox(
                            label = "LAST STATUS",
                            value = statusDisplayLabel(project.status),
                            icon = if (isProjectFailed(project.status)) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                            accent = projectStatusColor(project.status),
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricBox(
                            label = "UPDATED",
                            value = timestampLabel.ifBlank { modelUsed.ifBlank { "—" } },
                            icon = Icons.Rounded.Schedule,
                            accent = Color(0xFF22D3EE),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (cachedApk != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x2210B981))
                                .border(1.dp, Color(0x6610B981), RoundedCornerShape(12.dp))
                                .clickable { onInstallApk(cachedApk) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    tint = Color(0xFF34D399),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Cached APK ready — tap to install",
                                    color = Color(0xFF6EE7B7),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (lastError.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x22F43F5E))
                        .border(1.dp, Color(0x55F43F5E), RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenLogs)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFF43F5E),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Last Build Issue (tap for full logs)",
                            color = Color(0xFFFDA4AF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = lastError,
                        color = Color(0xFFFFE4E6),
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            GlassCard(cornerRadius = 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Update Prompt / Changes",
                                color = VortexPalette.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${updatePrompt.length} chars",
                            color = VortexPalette.TextMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    OutlinedTextField(
                        value = updatePrompt,
                        onValueChange = { updatePrompt = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp),
                        placeholder = {
                            Text(
                                text = "Describe updates, new features, bug fixes, or visual changes to send straight to Build Studio...",
                                color = VortexPalette.TextMuted,
                                fontSize = 13.sp
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xCC090F20),
                            unfocusedContainerColor = Color(0xB8070C1A),
                            focusedBorderColor = accents.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                            focusedTextColor = VortexPalette.TextPrimary,
                            unfocusedTextColor = VortexPalette.TextPrimary,
                            cursorColor = accents.primary
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickSuggestions.forEach { suggestion ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(accents.primary.copy(alpha = 0.10f))
                                    .border(1.dp, accents.primary.copy(alpha = 0.30f), RoundedCornerShape(50))
                                    .clickable {
                                        updatePrompt = if (updatePrompt.isBlank()) {
                                            suggestion
                                        } else {
                                            "${updatePrompt.trim()}\n- $suggestion"
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = accents.primary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = suggestion,
                                        color = VortexPalette.TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Auto-fills Build tab when sent.",
                            color = VortexPalette.TextMuted,
                            fontSize = 11.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (updatePrompt != project.prompt) {
                                Text(
                                    text = "Reset",
                                    color = accents.secondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { updatePrompt = project.prompt }
                                )
                            }
                            if (updatePrompt.isNotEmpty()) {
                                Text(
                                    text = "Clear",
                                    color = Color(0xFFF43F5E),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { updatePrompt = "" }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xE60A1021))
                .border(0.5.dp, Color.White.copy(alpha = 0.08f))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xB8141E36))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenLogs)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = VortexPalette.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Logs",
                        color = VortexPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            VortexGradientButton(
                text = "Done · Send to Build",
                icon = Icons.Rounded.RocketLaunch,
                onClick = { onSendToBuild(updatePrompt) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SmallGlassIconButton(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DetailMetricBox(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xB8090F1F))
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                color = VortexPalette.TextMuted,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }
        Text(
            text = value,
            color = VortexPalette.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ApkDownloadProgressCard(
    snapshot: ProjectDownloadSnapshot,
    formatBytes: (Long) -> String,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDismiss: () -> Unit,
    onInstall: (File) -> Unit
) {
    val accents = LocalVortexAccents.current
    val progress = if (snapshot.totalBytes > 0L) {
        (snapshot.bytesDownloaded.toFloat() / snapshot.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    GlassCard(highlighted = true, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (snapshot.downloadedFile != null) Icons.Rounded.InstallMobile else Icons.Rounded.Download,
                        contentDescription = null,
                        tint = if (snapshot.errorMessage.isNotBlank()) Color(0xFFF43F5E) else accents.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = snapshot.fileName.ifBlank { snapshot.repoName.ifBlank { "Artifact Download" } },
                        color = VortexPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = VortexPalette.TextMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onDismiss)
                )
            }

            if (snapshot.isDownloading || snapshot.isPaused) {
                if (snapshot.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = accents.primary,
                        trackColor = Color.White.copy(alpha = 0.1f),
                        strokeCap = StrokeCap.Round
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = accents.primary,
                        trackColor = Color.White.copy(alpha = 0.1f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }

            AnimatedContent(
                targetState = snapshot.errorMessage.ifBlank { snapshot.statusMessage },
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                label = "dl_status_text"
            ) { msg ->
                Text(
                    text = msg.ifBlank { "Preparing download..." },
                    color = if (snapshot.errorMessage.isNotBlank()) Color(0xFFFDA4AF) else VortexPalette.TextSecondary,
                    fontSize = 11.5.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (snapshot.totalBytes > 0L) {
                        "${formatBytes(snapshot.bytesDownloaded)} / ${formatBytes(snapshot.totalBytes)}"
                    } else if (snapshot.bytesDownloaded > 0L) {
                        formatBytes(snapshot.bytesDownloaded)
                    } else {
                        ""
                    },
                    color = VortexPalette.TextMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (snapshot.downloadedFile != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x2E10B981))
                                .border(1.dp, Color(0xAA10B981), RoundedCornerShape(50))
                                .clickable { onInstall(snapshot.downloadedFile) }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Install APK",
                                color = Color(0xFF34D399),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (snapshot.isDownloading) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                                .clickable(onClick = onPause)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = null,
                                tint = VortexPalette.TextPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Pause",
                                color = VortexPalette.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else if (snapshot.isPaused || snapshot.errorMessage.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(accents.primary.copy(alpha = 0.18f))
                                .border(1.dp, accents.primary.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .clickable(onClick = onResume)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Resume",
                                color = accents.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun projectStatusColor(status: BuildStatus): Color {
    val upper = status.name.uppercase()
    return when {
        upper.contains("FAIL") || upper.contains("ERR") -> Color(0xFFF43F5E)
        upper.contains("SUCC") || upper.contains("COMPLETE") || upper.contains("READY") || upper.contains("OK") -> Color(0xFF10B981)
        upper.contains("BUILD") || upper.contains("RUN") || upper.contains("PROG") || upper.contains("GEN") || upper.contains("PUSH") -> Color(0xFF22D3EE)
        upper.contains("QUEUE") || upper.contains("PEND") || upper.contains("WAIT") -> Color(0xFFF59E0B)
        else -> Color(0xFF94A3B8)
    }
}

private fun isProjectSuccess(status: BuildStatus): Boolean {
    val upper = status.name.uppercase()
    return upper.contains("SUCC") || upper.contains("COMPLETE") || upper.contains("READY") || upper.contains("OK")
}

private fun isProjectFailed(status: BuildStatus): Boolean {
    val upper = status.name.uppercase()
    return upper.contains("FAIL") || upper.contains("ERR")
}

private fun isProjectActive(status: BuildStatus): Boolean {
    val upper = status.name.uppercase()
    return upper.contains("BUILD") || upper.contains("RUN") || upper.contains("PROG") ||
        upper.contains("GEN") || upper.contains("PUSH") || upper.contains("QUEUE")
}

private fun statusDisplayLabel(status: BuildStatus): String {
    val upper = status.name.uppercase()
    return when {
        upper.contains("SUCC") || upper.contains("COMPLETE") -> "SUCCESS"
        upper.contains("FAIL") || upper.contains("ERR") -> "FAILED"
        upper.contains("BUILD") || upper.contains("RUN") || upper.contains("PROG") -> "BUILDING"
        upper.contains("GEN") -> "FORGING"
        upper.contains("PUSH") -> "PUSHING"
        upper.contains("QUEUE") || upper.contains("PEND") -> "QUEUED"
        else -> upper.replace("_", " ")
    }
}

private fun isErrorLog(levelName: String): Boolean {
    val u = levelName.uppercase()
    return u == "ERR" || u == "ERROR" || u.contains("FAIL")
}

private fun projectLogLevelColor(levelName: String): Color = when (levelName.uppercase()) {
    "INFO" -> Color(0xFF22D3EE)
    "OK", "SUCCESS" -> Color(0xFF10B981)
    "WARN", "WARNING" -> Color(0xFFF59E0B)
    "ERR", "ERROR" -> Color(0xFFF43F5E)
    "API" -> Color(0xFFA855F7)
    "BUILD" -> Color(0xFF3B82F6)
    else -> VortexPalette.LogInfo
}

private fun resolveProjectToolchainLabel(
    project: VortexProject,
    fallbackConfig: WorkspaceBuildConfig
): String {
    val ws = (invokeNoArg(project, "getWorkspaceConfig", "getConfig") as? WorkspaceBuildConfig) ?: fallbackConfig
    return when (project.mode) {
        BuildMode.PLUGIN, BuildMode.MOD -> {
            val tc = MinecraftJavaMapper.resolveToolchain(
                minecraftVersion = ws.minecraftVersion,
                javaRuntime = ws.selectedJavaRuntime,
                universalMode = ws.universalMode
            )
            if (ws.universalMode) {
                "Java ${tc.javaVersion} · Universal"
            } else {
                "Java ${tc.javaVersion} · MC ${ws.minecraftVersion}"
            }
        }
        BuildMode.GODOT_GAME -> "Godot 4.3 · SDK 34"
        BuildMode.ANDROID_APP -> "JDK 17 · SDK 35"
        BuildMode.MY_EDITION -> "JDK 17 · 30m Lnch"
        BuildMode.SCRIPT -> "CLI Script"
    }
}

private fun resolveProjectRepoUrl(project: VortexProject, fullRepo: String): String {
    val explicit = readStringProp(project, "getRepoUrl", "getHtmlUrl", "getGithubUrl", "getUrl")
    if (explicit.startsWith("http")) return explicit
    return "https://github.com/$fullRepo"
}

private fun resolveProjectTimestamp(project: VortexProject): Long {
    val raw = invokeNoArg(project, "getUpdatedAt", "getLastUpdated", "getLastBuildAt", "getCreatedAt", "getTimestamp")
    return when (raw) {
        is Long -> raw
        is Int -> raw.toLong()
        else -> 0L
    }
}

private fun resolveProjectLastError(project: VortexProject): String {
    return readStringProp(project, "getLastError", "getErrorMessage", "getFailureReason", "getLastSummary", "getSummary")
}

private fun resolveProjectModel(project: VortexProject): String {
    return readStringProp(project, "getModelUsed", "getLastModel", "getModel")
}

private fun formatTimestamp(epochMs: Long, fmt: SimpleDateFormat): String {
    return if (epochMs > 0L) {
        runCatching { fmt.format(Date(epochMs)) }.getOrDefault("")
    } else {
        ""
    }
}

private fun logEntryTime(entry: LogEntry): String {
    val raw = invokeNoArg(entry, "getTimestamp", "getTime", "getTimeText", "getFormattedTime")
    return when (raw) {
        is String -> raw
        is Long -> runCatching { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(raw)) }.getOrDefault("")
        else -> ""
    }
}

private fun logEntryMessage(entry: LogEntry): String {
    return readStringProp(entry, "getMessage", "getText", "getContent", "getLine").ifBlank { entry.toString() }
}

private fun readDownloadSnapshot(raw: Any): ProjectDownloadSnapshot {
    val isDownloading = (invokeNoArg(raw, "isDownloading", "getDownloading", "isActive") as? Boolean) ?: false
    val isPaused = (invokeNoArg(raw, "isPaused", "getPaused") as? Boolean) ?: false
    val repoName = readStringProp(raw, "getRepoName", "getActiveRepo", "getRepo")
    val fileName = readStringProp(raw, "getFileName", "getName")
    val bytesDownloaded = readLongProp(raw, "getBytesDownloaded", "getDownloadedBytes")
    val totalBytes = readLongProp(raw, "getTotalBytes")
    val attempt = (invokeNoArg(raw, "getAttempt") as? Int) ?: 1
    val maxAttempts = (invokeNoArg(raw, "getMaxAttempts") as? Int) ?: 4
    val statusMessage = readStringProp(raw, "getStatusMessage", "getMessage")
    val errorMessage = readStringProp(raw, "getErrorMessage", "getError")
    val downloadedFile = (invokeNoArg(raw, "getDownloadedFile", "getFile", "getCompletedFile") as? File)
        ?: readStringProp(raw, "getLocalPath", "getFilePath").takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    return ProjectDownloadSnapshot(
        isDownloading = isDownloading,
        isPaused = isPaused,
        repoName = repoName,
        fileName = fileName,
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        attempt = attempt,
        maxAttempts = maxAttempts,
        statusMessage = statusMessage,
        errorMessage = errorMessage,
        downloadedFile = downloadedFile
    )
}

private fun invokeNoArg(target: Any, vararg names: String): Any? {
    for (name in names) {
        val result = runCatching {
            target.javaClass.getMethod(name).invoke(target)
        }
        if (result.isSuccess) {
            val value = result.getOrNull()
            if (value != null) return value
        }
    }
    return null
}

private fun readStringProp(target: Any, vararg names: String): String {
    val v = invokeNoArg(target, *names)
    return (v as? String).orEmpty()
}

private fun readLongProp(target: Any, vararg names: String): Long {
    val v = invokeNoArg(target, *names)
    return when (v) {
        is Long -> v
        is Int -> v.toLong()
        else -> 0L
    }
}
