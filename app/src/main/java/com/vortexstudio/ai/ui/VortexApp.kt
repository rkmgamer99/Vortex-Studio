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
import androidx.compose.ui.text.style.TextOverflow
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
                        onSelectTab = viewModel::selectTab
                    )
                }
            ) { innerPadding ->
                AnimatedContent(
                    targetState = state.selectedTab,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    label = "vortex_tab_transition"
                ) { tab ->
                    when (tab) {
                        VortexTab.BUILD -> BuildScreen(
                            state = state,
                            onSelectWorkspaceGroup = viewModel::selectWorkspaceGroup,
                            onSelectMode = viewModel::selectMode,
                            onUpdatePluginPlatform = viewModel::updatePluginPlatform,
                            onUpdateModLoader = viewModel::updateModLoader,
                            onUpdateScriptRuntime = viewModel::updateScriptRuntime,
                            onUpdateMinecraftVersion = viewModel::updateMinecraftVersion,
                            onUpdateJavaRuntime = viewModel::updateJavaRuntime,
                            onUpdateUniversalMode = viewModel::updateUniversalMode,
                            onUpdateGodotGamePreset = viewModel::updateGodotGamePreset,
                            onUpdateGodotGraphicsTier = viewModel::updateGodotGraphicsTier,
                            onUpdateGodotRealismPreset = viewModel::updateGodotRealismPreset,
                            onUpdateRepoName = viewModel::updateRepoName,
                            onUpdatePrompt = viewModel::updatePrompt,
                            onSelectModel = viewModel::selectModel,
                            onToggleFallback = viewModel::setFallbackEnabled,
                            onStartBuild = viewModel::startBuild,
                            onCancelEdit = viewModel::cancelEditingProject
                        )

                        VortexTab.PROJECTS -> ProjectsScreen(
                            state = state,
                            onDeleteProject = viewModel::deleteProject,
                            onEditProject = viewModel::editProject,
                            onOpenLogs = viewModel::openProjectLogs,
                            onDownloadApk = viewModel::downloadProjectApk,
                            onCancelDownload = viewModel::cancelApkDownload,
                            onInstallApk = viewModel::installApk
                        )

                        VortexTab.LIVE -> LiveScreen(
                            state = state,
                            onSelectFilter = viewModel::selectLogFilter,
                            onSelectModel = viewModel::selectModel,
                            onToggleFallback = viewModel::setFallbackEnabled,
                            onDiagnose = viewModel::diagnoseLatestErrors,
                            onClearLogs = viewModel::clearLogs,
                            onClearProjectFilter = viewModel::clearProjectLogFilter
                        )

                        VortexTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onSaveCredentials = viewModel::saveCredentials,
                            onTestOpenRouter = viewModel::testOpenRouterConnection,
                            onTestGitHub = viewModel::testGitHubConnection,
                            onSelectModel = viewModel::selectModel,
                            onToggleFallback = viewModel::setFallbackEnabled,
                            onMoveModel = viewModel::moveModelInPriorityOrder,
                            onResetModelOrder = viewModel::resetModelPriorityOrder,
                            onToggleAutoFix = viewModel::setAutoFixEnabled,
                            onToggleSfx = viewModel::setSfxEnabled,
                            onSelectTimeoutMode = viewModel::setTimeoutMode,
                            onSelectTheme = viewModel::setGradientTheme
                        )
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VortexLogo(size = 30.dp, animate = isBuilding)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "VORTEX STUDIO",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = if (isBuilding) "OpenRouter Building..." else "OpenRouter · $activeModel",
                    color = accents.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, accents.primary.copy(alpha = 0.35f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (isBuilding) "ACTIVE" else "19 FREE",
                color = if (isBuilding) accents.primary else Color.White.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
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
        color = Color(0xD90B1020),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VortexTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val icon: ImageVector = when (tab) {
                    VortexTab.BUILD -> Icons.Rounded.Build
                    VortexTab.PROJECTS -> Icons.Rounded.Folder
                    VortexTab.LIVE -> Icons.Rounded.Terminal
                    VortexTab.SETTINGS -> Icons.Rounded.Settings
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (isSelected) accents.primary else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.55f),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
