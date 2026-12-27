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
                        currentTab = state.selectedTab,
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
                            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                        },
                        label = "screen_transition"
                    ) { tab ->
                        when (tab) {
                            VortexTab.BUILD -> {
                                BuildScreen(
                                    state = state,
                                    onSelectWorkspaceGroup = { viewModel.selectWorkspaceGroup(it) },
                                    onSelectMode = { viewModel.selectMode(it) },
                                    onSelectPluginPlatform = { viewModel.setPluginPlatform(it) },
                                    onSelectModLoader = { viewModel.setModLoader(it) },
                                    onSelectMinecraftVersion = { viewModel.setMinecraftVersion(it) },
                                    onSelectScriptRuntime = { viewModel.setScriptRuntime(it) },
                                    onSelectGodotPreset = { viewModel.setGodotPreset(it) },
                                    onSelectGodotGraphicsTier = { viewModel.setGodotGraphicsTier(it) },
                                    onToggleGodotRealismPreset = { viewModel.toggleGodotRealism(it) },
                                    onApplyStarterPrompt = { viewModel.applyStarterPrompt() },
                                    onSelectActiveModel = { viewModel.setActiveModel(it) },
                                    onToggleFallback = { viewModel.toggleFallback() },
                                    onRepoNameChange = { viewModel.setRepoName(it) },
                                    onPromptChange = { viewModel.setPrompt() },
                                    onStartBuild = { viewModel.startBuild() }
                                )
                            }
                            VortexTab.PROJECTS -> {
                                ProjectsScreen(
                                    state = state,
                                    onViewLogs = {
                                        viewModel.setProjectLogFilter(it.id)
                                        viewModel.selectTab(VortexTab.LIVE)
                                    },
                                    onOpenInBuild = { viewModel.openProjectInBuild(it) },
                                    onRebuildProject = {
                                        viewModel.openProjectInBuild(it)
                                        viewModel.startBuild()
                                    },
                                    onDeleteProject = { viewModel.deleteProject(it) },
                                    onDownloadApk = { proj, reset -> viewModel.downloadApk(proj, reset) },
                                    onPauseDownload = { viewModel.pauseDownload() },
                                    onDismissDownload = { viewModel.dismissDownloadError() },
                                    onInstallApk = { viewModel.installApk(it) },
                                    getCachedApk = { viewModel.getCachedApk(it) },
                                    getPartialBytes = { viewModel.getPartialBytes(it) },
                                    resolveFullRepo = { viewModel.resolveFullRepo(it) },
                                    formatBytes = { viewModel.formatBytes(it) },
                                    onNotify = { msg -> viewModel.setPrompt(msg) }
                                )
                            }
                            VortexTab.LIVE -> {
                                LiveScreen(
                                    state = state,
                                    onFilterChange = { viewModel.setLogFilter(it) },
                                    onClearProjectFilter = { viewModel.setProjectLogFilter(null) },
                                    onToggleFallback = { viewModel.toggleFallback() },
                                    onToggleAutoFix = { viewModel.toggleAutoFix() },
                                    onCycleTimeout = { viewModel.cycleTimeoutMode() },
                                    onDiagnose = { viewModel.testGemini(state.geminiApiKey) },
                                    onClearLogs = { viewModel.clearLogs() },
                                    onNotify = { }
                                )
                            }
                            VortexTab.SETTINGS -> {
                                SettingsScreen(
                                    state = state,
                                    onApplyGradientTheme = { p, s -> viewModel.setGradientTheme(p, s) },
                                    onSelectActiveModel = { viewModel.setActiveModel(it) },
                                    onMoveModelOrder = { from, to -> viewModel.moveModelOrder(from, to) },
                                    onResetModelOrder = { viewModel.resetModelOrder() },
                                    onToggleFallback = { viewModel.toggleFallback() },
                                    onToggleAutoFix = { viewModel.toggleAutoFix() },
                                    onSelectTimeoutMode = { viewModel.setTimeoutMode(it) },
                                    onSaveCredentials = { k, t, o -> viewModel.saveCredentials(k, t, o) },
                                    onTestGemini = { viewModel.testGemini(it) },
                                    onTestGitHub = { viewModel.testGitHub(it) },
                                    onToggleSfx = { viewModel.toggleSfx() },
                                    onPreviewSfx = { viewModel.playSfxPreview(it) },
                                    onNotify = { }
                                )
                            }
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
fun VortexTopHeader(
    activeTab: VortexTab,
    isBuilding: Boolean,
    activeModel: String,
    onTabSelected: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VortexLogo(size = 32.dp, animate = isBuilding)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "VORTEX STUDIO",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = activeModel,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = accents.primary
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x331E293B))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = activeTab.label.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accents.secondary
                )
            }
        }
    }
}

@Composable
fun VortexBottomNav(
    currentTab: VortexTab,
    onSelectTab: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = Color(0xF2070B18)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VortexTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val icon = when (tab) {
                    VortexTab.BUILD -> Icons.rounded.Build
                    VortexTab.PROJECTS -> Icons.rounded.Folder
                    VortexTab.LIVE -> Icons.rounded.Terminal
                    VortexTab.SETTINGS -> Icons.rounded.Settings
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) accents.primary else Color(0xFF6B7280),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) Color.White else Color(0xFF6B7280)
                    )
                    if (selected) {
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accents.gradientBrush)
                        )
                    }
                }
            }
        }
    }
}
