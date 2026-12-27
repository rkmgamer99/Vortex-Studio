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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch

@Composable
fun VortexApp(viewModel: VortexViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSplash by remember { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    VortexTheme(gradientTheme = state.gradientTheme) {
        val accents = LocalVortexAccents.current
        val bgBrush = remember(accents.primary, accents.secondary) {
            Brush.verticalGradient(
                listOf(
                    accents.primary.copy(alpha = 0.14f),
                    VortexPalette.VoidBg,
                    accents.secondary.copy(alpha = 0.12f)
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VortexPalette.VoidBg)
                .background(bgBrush)
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState)
                },
                topBar = {
                    VortexTopBar(
                        activeTab = state.selectedTab,
                        apiReady = state.geminiApiKey.isNotBlank()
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
                    transitionSpec = {
                        fadeIn(tween(170)) togetherWith fadeOut(tween(130))
                    },
                    label = "tab_transition",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) { tab ->
                    when (tab) {
                        VortexTab.BUILD -> BuildScreen(
                            state = state,
                            onSelectMode = viewModel::selectMode,
                            onRepoNameChange = viewModel::updateRepoName,
                            onPromptChange = viewModel::updatePrompt,
                            onClearForm = viewModel::clearBuildForm,
                            onStartBuild = { viewModel.startBuild() },
                            onOpenLive = { viewModel.selectTab(VortexTab.LIVE) }
                        )
                        VortexTab.PROJECTS -> ProjectsScreen(
                            state = state,
                            onViewLogs = viewModel::viewProjectLogs,
                            onOpenInBuild = viewModel::openProjectInBuild,
                            onRebuildProject = { viewModel.startBuild(it) },
                            onDeleteProject = viewModel::deleteProject,
                            onNotify = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                        VortexTab.LIVE -> LiveScreen(
                            state = state,
                            onFilterChange = viewModel::setLogFilter,
                            onClearProjectFilter = viewModel::clearProjectLogFilter,
                            onToggleFallback = viewModel::toggleFallbackEnabled,
                            onCycleTimeout = viewModel::cycleTimeoutMode,
                            onDiagnose = viewModel::runDiagnostics,
                            onClearLogs = viewModel::clearLogs,
                            onNotify = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                        VortexTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onSaveCredentials = viewModel::saveCredentials,
                            onTestGemini = viewModel::testGeminiConnection,
                            onTestGitHub = viewModel::testGitHubConnection,
                            onSelectActiveModel = viewModel::setActiveModel,
                            onSelectFallbackModel = viewModel::setFallbackModel,
                            onToggleFallback = viewModel::toggleFallbackEnabled,
                            onSelectTimeout = viewModel::setTimeoutMode,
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
private fun VortexTopBar(
    activeTab: VortexTab,
    apiReady: Boolean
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
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VortexLogo(size = 34.dp, animate = false)
            Column {
                Text(
                    text = "Vortex Studio",
                    color = VortexPalette.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp
                )
                Text(
                    text = activeTab.label,
                    color = accents.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (apiReady) VortexPalette.LogOk.copy(alpha = 0.14f)
                    else VortexPalette.LogWarn.copy(alpha = 0.14f)
                )
                .border(
                    width = 1.dp,
                    color = if (apiReady) VortexPalette.LogOk.copy(alpha = 0.45f)
                    else VortexPalette.LogWarn.copy(alpha = 0.45f)
                )
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (apiReady) "AI READY" else "SETUP KEY",
                color = if (apiReady) VortexPalette.LogOk else VortexPalette.LogWarn,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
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
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(shape)
                .background(Color(0xE00E1426))
                .border(1.dp, accents.borderBrush, shape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VortexTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val tint = if (selected) accents.primary else VortexPalette.TextSecondary
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) accents.softGlowBrush else Color.Transparent
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: VortexTab): ImageVector = when (tab) {
    VortexTab.BUILD -> Icons.Rounded.Build
    VortexTab.PROJECTS -> Icons.Rounded.Folder
    VortexTab.LIVE -> Icons.Rounded.Terminal
    VortexTab.SETTINGS -> Icons.Rounded.Settings
}
