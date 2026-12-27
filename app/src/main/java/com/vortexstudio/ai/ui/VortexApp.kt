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
                    VortexTopHeader(
                        activeTab = state.selectedTab,
                        isBuilding = state.isBuilding,
                        activeModel = state.activeModel,
                        onTabSelected = { viewModel.selectTab(it) }
                    )
                },
                bottomBar = {
                    VortexBottomNav(
                        activeTab = state.selectedTab,
                        onTabSelected = { viewModel.selectTab(it) }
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
                    label = "vortex_tab_content"
                ) { tab ->
                    when (tab) {
                        VortexTab.BUILD -> BuildScreen(
                            state = state,
                            onSelectWorkspaceGroup = { viewModel.selectWorkspaceGroup(it) },
                            onSelectMode = { viewModel.selectMode(it) },
                            onSelectPluginPlatform = { viewModel.selectPluginPlatform(it) },
                            onSelectModLoader = { viewModel.selectModLoader(it) },
                            onSelectJavaRuntime = { viewModel.selectJavaRuntime(it) },
                            onSelectMinecraftVersion = { viewModel.selectMinecraftVersion(it) },
                            onToggleUniversalMode = { viewModel.toggleUniversalMode() },
                            onSelectScriptRuntime = { viewModel.selectScriptRuntime(it) },
                            onSelectGodotPreset = { viewModel.selectGodotPreset(it) },
                            onSelectGodotGraphicsTier = { viewModel.selectGodotGraphicsTier(it) },
                            onToggleGodotRealismPreset = { viewModel.toggleGodotRealismPreset(it) },
                            onApplyStarterPrompt = { viewModel.applyStarterPrompt() },
                            onSelectActiveModel = { viewModel.selectActiveModel(it) },
                            onToggleFallback = { viewModel.toggleFallback() },
                            onRepoNameChange = { viewModel.updateRepoName(it) },
                            onPromptChange = { viewModel.updatePrompt(it) },
                            onClearEditingProject = { viewModel.clearEditingProject() },
                            onStartBuild = { viewModel.startBuild() }
                        )
                        VortexTab.PROJECTS -> ProjectsScreen(
                            state = state,
                            onViewLogs = { viewModel.viewProjectLogs(it) },
                            onOpenInBuild = { viewModel.openProjectInBuild(it) },
                            onRebuildProject = { viewModel.rebuildProject(it) },
                            onDeleteProject = { viewModel.deleteProject(it) },
                            onDownloadApk = { project, reset -> viewModel.downloadApk(project, reset) },
                            onPauseDownload = { viewModel.pauseDownload() },
                            onDismissDownload = { viewModel.dismissDownload() },
                            onInstallApk = { viewModel.installApk(it) },
                            getCachedApk = { viewModel.getCachedApk(it) },
                            getPartialBytes = { viewModel.getPartialBytes(it) },
                            resolveFullRepo = { viewModel.resolveFullRepo(it) },
                            formatBytes = { viewModel.formatBytes(it) },
                            onNotify = { viewModel.notify(it) }
                        )
                        VortexTab.LIVE -> LiveScreen(
                            state = state,
                            onFilterChange = { viewModel.setLogFilter(it) },
                            onClearProjectFilter = { viewModel.clearProjectLogFilter() },
                            onToggleFallback = { viewModel.toggleFallback() },
                            onToggleAutoFix = { viewModel.toggleAutoFix() },
                            onCycleTimeout = { viewModel.cycleTimeoutMode() },
                            onDiagnose = { viewModel.runDiagnostics() },
                            onClearLogs = { viewModel.clearLogs() },
                            onNotify = { viewModel.notify(it) }
                        )
                        VortexTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onApplyGradientTheme = { p, s -> viewModel.applyGradientTheme(p, s) },
                            onSelectActiveModel = { viewModel.selectActiveModel(it) },
                            onMoveModelOrder = { from, to -> viewModel.moveModelOrder(from, to) },
                            onResetModelOrder = { viewModel.resetModelOrder() },
                            onToggleFallback = { viewModel.toggleFallback() },
                            onToggleAutoFix = { viewModel.toggleAutoFix() },
                            onSelectTimeoutMode = { viewModel.selectTimeoutMode(it) },
                            onSaveCredentials = { g, gh, owner -> viewModel.saveCredentials(g, gh, owner) },
                            onTestGemini = { viewModel.testGemini(it) },
                            onTestGitHub = { viewModel.testGitHub(it) },
                            onToggleSfx = { viewModel.toggleSfx() },
                            onPreviewSfx = { viewModel.previewSfx(it) },
                            onNotify = { viewModel.notify(it) }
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
    onTabSelected: (VortexTab) -> Unit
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { onTabSelected(VortexTab.BUILD) }
        ) {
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
                    text = if (isBuilding) "FORGING • $activeModel" else activeTab.label.uppercase(),
                    color = accents.primary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (isBuilding) accents.primary.copy(alpha = 0.2f) else Color(0x28FFFFFF))
                .border(
                    1.dp,
                    if (isBuilding) accents.primary else Color(0x30FFFFFF),
                    RoundedCornerShape(999.dp)
                )
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = if (isBuilding) "ACTIVE" else "READY",
                color = if (isBuilding) accents.primary else VortexPalette.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
    }
}

@Composable
private fun VortexBottomNav(
    activeTab: VortexTab,
    onTabSelected: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        color = Color(0xDD080D1C),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 0.8.dp, color = Color(0x24FFFFFF))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            VortexTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val icon: ImageVector = when (tab) {
                    VortexTab.BUILD -> Icons.Rounded.Build
                    VortexTab.PROJECTS -> Icons.Rounded.Folder
                    VortexTab.LIVE -> Icons.Rounded.Terminal
                    VortexTab.SETTINGS -> Icons.Rounded.Settings
                }
                val tint = if (selected) accents.primary else VortexPalette.TextMuted
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onTabSelected(tab) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
