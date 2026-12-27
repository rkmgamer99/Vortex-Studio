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
import androidx.compose.material.icons.rounded.AutoAwesome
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
import com.vortexstudio.ai.model.BuildMode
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
                        selectedMode = state.selectedMode
                    )
                },
                bottomBar = {
                    VortexBottomNavBar(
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
                    label = "tab_switch"
                ) { tab ->
                    when (tab) {
                        VortexTab.BUILD -> BuildScreen(
                            state = state,
                            onSelectMode = viewModel::selectMode,
                            onSelectActiveModel = viewModel::selectActiveModel,
                            onToggleFallback = viewModel::toggleFallback,
                            onToggleAutoFix = viewModel::toggleAutoFix,
                            onRepoNameChange = viewModel::updateRepoName,
                            onPromptChange = viewModel::updatePrompt,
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
                            onDownloadApk = viewModel::downloadProjectApk,
                            onPauseDownload = viewModel::pauseApkDownload,
                            onDismissDownload = viewModel::dismissApkDownload,
                            onInstallApk = viewModel::installApk,
                            getCachedApk = viewModel::getCachedApk,
                            getPartialBytes = viewModel::getPartialBytes,
                            resolveFullRepo = viewModel::resolveFullRepo,
                            formatBytes = viewModel::formatBytes,
                            onNotify = viewModel::notify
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
                            onNotify = viewModel::notify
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
                            onTestSfxType = viewModel::testSfx,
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
    selectedMode: BuildMode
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
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${activeTab.label} • ${selectedMode.shortLabel} (${selectedMode.timeoutShortLabel})",
                    color = VortexPalette.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accents.primary.copy(alpha = 0.14f),
            modifier = Modifier.border(
                width = 1.dp,
                brush = accents.borderBrush,
                shape = RoundedCornerShape(999.dp)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accents.primary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = activeModel,
                    color = VortexPalette.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VortexBottomNavBar(
    selectedTab: VortexTab,
    onSelectTab: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    val items = listOf(
        VortexTab.BUILD to Icons.Rounded.Build,
        VortexTab.PROJECTS to Icons.Rounded.Folder,
        VortexTab.LIVE to Icons.Rounded.Terminal,
        VortexTab.SETTINGS to Icons.Rounded.Settings
    )

    Surface(
        color = Color(0xE60C1120),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, icon) ->
                val selected = tab == selectedTab
                NavTabItem(
                    label = tab.label,
                    icon = icon,
                    selected = selected,
                    accent = accents.primary,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else VortexPalette.TextMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = if (selected) VortexPalette.TextPrimary else VortexPalette.TextMuted,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
