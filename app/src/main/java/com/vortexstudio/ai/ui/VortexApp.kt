package com.vortexstudio.ai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
                    VortexTopHeader(
                        activeTab = state.selectedTab,
                        isBuilding = state.isBuilding,
                        activeModel = state.activeModel,
                        modeTag = state.selectedMode.shortLabel
                    )
                },
                bottomBar = {
                    VortexBottomNav(
                        selectedTab = state.selectedTab,
                        onSelectTab = viewModel::selectTab
                    )
                }
            ) { innerPadding ->
                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    label = "tab_content"
                ) { tab ->
                    when (tab) {
                        VortexTab.BUILD -> BuildScreen(
                            state = state,
                            onSelectWorkspaceGroup = viewModel::selectWorkspaceGroup,
                            onSelectMode = viewModel::selectMode,
                            onSelectPluginPlatform = viewModel::selectPluginPlatform,
                            onSelectModLoader = viewModel::selectModLoader,
                            onSelectMinecraftVersion = viewModel::selectMinecraftVersion,
                            onSelectScriptRuntime = viewModel::selectScriptRuntime,
                            onSelectGodotPreset = viewModel::selectGodotPreset,
                            onSelectGodotGraphicsTier = viewModel::selectGodotGraphicsTier,
                            onToggleGodotRealismPreset = viewModel::toggleGodotRealismPreset,
                            onApplyStarterPrompt = viewModel::applyStarterPrompt,
                            onSelectActiveModel = viewModel::selectActiveModel,
                            onToggleFallback = viewModel::toggleFallback,
                            onRepoNameChange = viewModel::updateRepoName,
                            onPromptChange = viewModel::updatePrompt,
                            onClearEdit = viewModel::clearEditingProject,
                            onStartBuild = viewModel::startBuild
                        )

                        VortexTab.PROJECTS -> ProjectsScreen(
                            state = state,
                            onViewLogs = viewModel::viewProjectLogs,
                            onOpenInBuild = viewModel::openProjectInBuild,
                            onRebuildProject = viewModel::rebuildProject,
                            onDeleteProject = viewModel::deleteProject,
                            onDownloadApk = viewModel::downloadApk,
                            onPauseDownload = viewModel::pauseDownload,
                            onDismissDownload = viewModel::dismissDownload,
                            onInstallApk = viewModel::installApk,
                            getCachedApk = viewModel::getCachedApk,
                            getPartialBytes = viewModel::getPartialBytes,
                            resolveFullRepo = viewModel::resolveFullRepo,
                            formatBytes = viewModel::formatBytes,
                            onNotify = viewModel::showBanner
                        )

                        VortexTab.LIVE -> LiveScreen(
                            state = state,
                            onFilterChange = viewModel::setLogFilter,
                            onClearProjectFilter = viewModel::clearProjectLogFilter,
                            onToggleFallback = viewModel::toggleFallback,
                            onToggleAutoFix = viewModel::toggleAutoFix,
                            onCycleTimeout = viewModel::cycleTimeoutMode,
                            onDiagnose = viewModel::runDiagnostics,
                            onClearLogs = viewModel::clearLogs,
                            onNotify = viewModel::showBanner
                        )

                        VortexTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onApplyGradientTheme = viewModel::applyGradientTheme,
                            onSelectActiveModel = viewModel::selectActiveModel,
                            onMoveModelOrder = viewModel::moveModelInPriorityOrder,
                            onResetModelOrder = viewModel::resetModelPriorityOrder,
                            onToggleFallback = viewModel::toggleFallback,
                            onToggleAutoFix = viewModel::toggleAutoFix,
                            onSelectTimeoutMode = viewModel::setTimeoutMode,
                            onSaveCredentials = viewModel::saveCredentials,
                            onTestGemini = viewModel::testGeminiConnection,
                            onTestGitHub = viewModel::testGitHubConnection,
                            onToggleSfx = viewModel::toggleSfx,
                            onPreviewSfx = viewModel::previewSfx,
                            onNotify = viewModel::showBanner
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
private fun VortexTopHeader(
    activeTab: VortexTab,
    isBuilding: Boolean,
    activeModel: String,
    modeTag: String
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
            VortexLogo(size = 34.dp, animate = isBuilding)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "Vortex Studio",
                    color = VortexPalette.TextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = (-0.2).sp
                )
                Text(
                    text = "${activeTab.label} • $modeTag",
                    color = VortexPalette.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accents.primary.copy(alpha = 0.14f),
            modifier = Modifier.border(1.dp, accents.borderBrush, RoundedCornerShape(999.dp))
        ) {
            Text(
                text = activeModel,
                color = accents.primary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun VortexBottomNav(
    selectedTab: VortexTab,
    onSelectTab: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .border(1.dp, accents.borderBrush, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xD90B1122)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VortexTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val tint by animateColorAsState(
                    targetValue = if (selected) accents.primary else VortexPalette.TextMuted,
                    animationSpec = tween(250),
                    label = "nav_tint_${tab.name}"
                )
                val icon: ImageVector = when (tab) {
                    VortexTab.BUILD -> Icons.Rounded.Build
                    VortexTab.PROJECTS -> Icons.Rounded.Folder
                    VortexTab.LIVE -> Icons.Rounded.Terminal
                    VortexTab.SETTINGS -> Icons.Rounded.Settings
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) accents.softGlowBrush else Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .width(if (selected) 20.dp else 0.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(accents.gradientBrush)
                    )
                }
            }
        }
    }
}
