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
                        activeModel = state.activeModel
                    )
                },
                bottomBar = {
                    VortexBottomBar(
                        selectedTab = state.selectedTab,
                        projectCount = state.projects.size,
                        onSelectTab = viewModel::selectTab
                    )
                }
            ) { innerPadding ->
                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(durationMillis = 180)) togetherWith
                            fadeOut(animationSpec = tween(durationMillis = 140))
                    },
                    label = "vortex_tab_content",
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
                            onStartBuild = viewModel::startBuild,
                            onOpenLive = { viewModel.selectTab(VortexTab.LIVE) }
                        )
                        VortexTab.PROJECTS -> ProjectsScreen(
                            state = state,
                            onViewLogs = viewModel::viewProjectLogs,
                            onOpenInBuild = viewModel::openProjectInBuild,
                            onRebuildProject = viewModel::rebuildProject,
                            onDeleteProject = viewModel::deleteProject,
                            onNotify = viewModel::showBanner
                        )
                        VortexTab.LIVE -> LiveScreen(
                            state = state,
                            onFilterChange = viewModel::setLogFilter,
                            onClearProjectFilter = viewModel::clearProjectLogFilter,
                            onToggleFallback = viewModel::toggleFallback,
                            onCycleTimeout = viewModel::cycleTimeoutMode,
                            onDiagnose = viewModel::runDiagnostics,
                            onClearLogs = viewModel::clearLogs,
                            onNotify = viewModel::showBanner
                        )
                        VortexTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onSaveCredentials = viewModel::saveCredentials,
                            onTestGemini = viewModel::testGeminiConnection,
                            onTestGitHub = viewModel::testGitHubConnection,
                            onSelectActiveModel = viewModel::selectActiveModel,
                            onSelectFallbackModel = viewModel::selectFallbackModel,
                            onToggleFallback = viewModel::toggleFallback,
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
            VortexLogo(size = 34.dp, animate = isBuilding)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Vortex Studio",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = VortexPalette.TextPrimary
                )
                Text(
                    text = "${activeTab.label} • $activeModel",
                    fontSize = 11.5.sp,
                    color = VortexPalette.TextSecondary
                )
            }
        }

        val badgeShape = RoundedCornerShape(999.dp)
        Box(
            modifier = Modifier
                .clip(badgeShape)
                .background(color = accents.primary.copy(alpha = 0.14f))
                .border(width = 1.dp, color = accents.primary.copy(alpha = 0.4f), shape = badgeShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (isBuilding) "BUILDING" else "ONLINE",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = accents.primary
            )
        }
    }
}

@Composable
private fun VortexBottomBar(
    selectedTab: VortexTab,
    projectCount: Int,
    onSelectTab: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    val barShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(barShape)
            .background(color = VortexPalette.GlassCardStrong)
            .border(width = 1.dp, color = VortexPalette.GlassBorderSubtle, shape = barShape)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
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
            val labelText = if (tab == VortexTab.PROJECTS && projectCount > 0) {
                "${tab.label} ($projectCount)"
            } else {
                tab.label
            }
            val itemShape = RoundedCornerShape(12.dp)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .background(
                        color = if (selected) accents.primary.copy(alpha = 0.14f) else Color.Transparent
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.label,
                    tint = if (selected) accents.primary else VortexPalette.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = labelText,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextMuted
                )
            }
        }
    }
}
