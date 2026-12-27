package com.vortexstudio.ai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vortexstudio.ai.model.VortexTab
import com.vortexstudio.ai.state.VortexViewModel
import com.vortexstudio.ai.ui.components.SplashOverlay
import com.vortexstudio.ai.ui.components.VortexLogo
import com.vortexstudio.ai.ui.screens.BuildScreen
import com.vortexstudio.ai.ui.screens.LiveScreen
import com.vortexstudio.ai.ui.screens.ProjectsScreen
import com.vortexstudio.ai.ui.screens.SettingsScreen
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import com.vortexstudio.ai.ui.theme.VortexTheme

@Composable
fun VortexApp(viewModel: VortexViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSplash by remember { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    VortexTheme(gradientTheme = state.gradientTheme) {
        val accents = LocalVortexAccents.current
        val bgBrush = remember(accents.primary, accents.secondary) {
            Brush.verticalGradient(
                colors = listOf(
                    accents.primary.copy(alpha = 0.14f),
                    VortexPalette.VoidBg,
                    accents.secondary.copy(alpha = 0.12f)
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(color = VortexPalette.VoidBg)
                .background(brush = bgBrush)
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    VortexTopBar(
                        isBuilding = state.isBuilding,
                        activeModel = state.activeModel
                    )
                },
                bottomBar = {
                    VortexBottomBar(
                        selectedTab = state.selectedTab,
                        onSelectTab = { viewModel.selectTab(it) }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    AnimatedContent(
                        targetState = state.selectedTab,
                        transitionSpec = {
                            fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                        },
                        label = "vortex_tab_content"
                    ) { tab ->
                        when (tab) {
                            VortexTab.BUILD -> BuildScreen(
                                state = state,
                                onSelectMode = { viewModel.selectMode(it) },
                                onUpdateWorkspaceConfig = { viewModel.updateWorkspaceConfig(it) },
                                onRepoNameChange = { viewModel.updateRepoName(it) },
                                onPromptChange = { viewModel.updatePrompt(it) },
                                onSelectModel = { viewModel.selectModel(it) },
                                onStartBuild = { viewModel.startBuild() },
                                onCancelEdit = { viewModel.cancelEditing() }
                            )
                            VortexTab.PROJECTS -> ProjectsScreen(
                                state = state,
                                onRefresh = { viewModel.refreshProjects() },
                                onEditProject = { viewModel.editProject(it) },
                                onDeleteProject = { viewModel.deleteProject(it) },
                                onViewLogs = { viewModel.viewProjectLogs(it) },
                                onDownloadApk = { viewModel.downloadApk(it) },
                                onInstallApk = { viewModel.installApk(it) }
                            )
                            VortexTab.LIVE -> LiveScreen(
                                logs = state.logs,
                                activeFilter = state.activeLogFilter,
                                activeProjectFilterId = state.activeProjectLogFilterId,
                                isBuilding = state.isBuilding,
                                isDiagnosing = state.isDiagnosing,
                                onSelectFilter = { viewModel.selectLogFilter(it) },
                                onClearProjectFilter = { viewModel.clearProjectFilter() },
                                onDiagnoseAndFix = { viewModel.diagnoseAndFix() },
                                onClearLogs = { viewModel.clearLogs() }
                            )
                            VortexTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onSaveCredentials = { gemini, token, owner ->
                                    viewModel.saveCredentials(gemini, token, owner)
                                },
                                onTestGemini = { key -> viewModel.testGeminiConnection(key) },
                                onTestGitHub = { token, owner ->
                                    viewModel.testGitHubConnection(token, owner)
                                },
                                onSelectModel = { viewModel.selectModel(it) },
                                onToggleFallback = { viewModel.setFallbackEnabled(it) },
                                onToggleAutoFix = { viewModel.setAutoFixEnabled(it) },
                                onToggleSfx = { viewModel.setSfxEnabled(it) },
                                onSelectTimeoutMode = { viewModel.setTimeoutMode(it) },
                                onSelectGradientTheme = { viewModel.setGradientTheme(it) }
                            )
                        }
                    }
                }
            }

            if (showSplash) {
                SplashOverlay(onFinished = { showSplash = false })
            }
        }
    }
}

@Composable
private fun VortexTopBar(
    isBuilding: Boolean,
    activeModel: String
) {
    val accents = LocalVortexAccents.current
    Surface(
        color = Color(0xCC0B0F1E),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VortexLogo(size = 32.dp, animate = isBuilding)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "VORTEX STUDIO",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = if (isBuilding) "Building with $activeModel..." else activeModel,
                        color = accents.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun VortexBottomBar(
    selectedTab: VortexTab,
    onSelectTab: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        color = Color(0xE60B0F1E),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VortexTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val icon: ImageVector = when (tab) {
                    VortexTab.BUILD -> Icons.Rounded.Build
                    VortexTab.PROJECTS -> Icons.Rounded.Folder
                    VortexTab.LIVE -> Icons.Rounded.Terminal
                    VortexTab.SETTINGS -> Icons.Rounded.Settings
                }
                val itemShape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .clip(itemShape)
                        .then(
                            if (selected) {
                                Modifier
                                    .background(accents.primary.copy(alpha = 0.14f))
                                    .border(1.dp, accents.primary.copy(alpha = 0.45f), itemShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) accents.primary else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
