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
                        fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(150))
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
                            onApplyStarterPrompt = viewModel::applyStarterPromptForMode,
                            onSelectActiveModel = viewModel::selectActiveModel,
                            onToggleFallback = viewModel::toggleFallback,
                            onToggleAutoFix = viewModel::toggleAutoFix,
                            onRepoNameChange = viewModel::onRepoNameChange,
                            onPromptChange = viewModel::onPromptChange,
                            onClearForm = viewModel::clearBuildForm,
                            onDismissSuccess = viewModel::dismissSuccessBadge,
                            onStartBuild = viewModel::startBuild,
                            onOpenLive = { viewModel.selectTab(VortexTab.LIVE) }
                        )

                        VortexTab.PROJECTS -> ProjectsScreen(
                            state = state,
                            onViewLogs = viewModel::viewProjectLogs,
                            onOpenInBuild = viewModel::openProjectInBuild,
                            onRebuildProject = viewModel::rebuildProject,
                            onDeleteProject = viewModel::deleteProject,
                            onDownloadApk = viewModel::downloadLatestApk,
                            onPauseDownload = viewModel::pauseApkDownload,
                            onDismissDownload = viewModel::dismissApkDownload,
                            onInstallApk = viewModel::installApk,
                            getCachedApk = viewModel::getCachedApk,
                            getPartialBytes = viewModel::getPartialBytes,
                            resolveFullRepo = viewModel::resolveFullRepo,
                            formatBytes = viewModel::formatBytes,
                            onNotify = viewModel::notifyUser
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
                            onNotify = viewModel::notifyUser
                        )

                        VortexTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onSaveCredentials = viewModel::saveCredentials,
                            onTestGemini = viewModel::testGeminiConnection,
                            onTestGitHub = viewModel::testGitHubConnection,
                            onSelectActiveModel = viewModel::selectActiveModel,
                            onMoveModelUp = viewModel::moveModelUp,
                            onMoveModelDown = viewModel::moveModelDown,
                            onResetModelOrder = viewModel::resetModelOrder,
                            onToggleFallback = viewModel::toggleFallback,
                            onToggleAutoFix = viewModel::toggleAutoFix,
                            onToggleSfx = viewModel::toggleSfx,
                            onTestSfx = { viewModel.testSfx() },
                            onTestSfxType = { viewModel.testSfx(it) },
                            onSelectTimeout = viewModel::selectTimeoutMode,
                            onUpdateGradient = viewModel::updateGradientTheme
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
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = VortexPalette.TextPrimary
                )
                Text(
                    text = "${activeTab.label} • $modeTag",
                    fontSize = 11.sp,
                    color = VortexPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF10172A),
            border = androidx.compose.foundation.BorderStroke(1.dp, accents.primary.copy(alpha = 0.35f))
        ) {
            Text(
                text = activeModel,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = accents.primary,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xD90E1426))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VortexTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val icon = tabIcon(tab)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) accents.primary.copy(alpha = 0.16f) else Color.Transparent
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (selected) accents.primary else VortexPalette.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) accents.primary else VortexPalette.TextMuted
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: VortexTab): ImageVector {
    return when (tab) {
        VortexTab.BUILD -> Icons.Rounded.Build
        VortexTab.PROJECTS -> Icons.Rounded.Folder
        VortexTab.LIVE -> Icons.Rounded.Terminal
        VortexTab.SETTINGS -> Icons.Rounded.Settings
    }
}
