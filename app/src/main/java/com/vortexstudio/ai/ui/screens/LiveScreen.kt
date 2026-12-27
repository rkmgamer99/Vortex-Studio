package com.vortexstudio.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.LogFilter
import com.vortexstudio.ai.model.LogLevel
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.GlassPillButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette

@Composable
fun LiveScreen(
    state: VortexUiState,
    onFilterChange: (LogFilter) -> Unit,
    onClearProjectFilter: () -> Unit,
    onToggleFallback: () -> Unit,
    onToggleAutoFix: () -> Unit,
    onCycleTimeout: () -> Unit,
    onDiagnose: () -> Unit,
    onClearLogs: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current
    val listState = rememberLazyListState()

    val filteredLogs by remember(state.logs, state.activeLogFilter, state.activeProjectLogFilterId) {
        derivedStateOf {
            state.logs.filter {
                val matchesLevel = state.activeLogFilter.level == null || it.level == state.activeLogFilter.level
                val matchesProject = state.activeProjectLogFilterId == null || it.projectId == state.activeProjectLogFilterId
                matchesLevel && matchesProject
            }
        }
    }

    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty()) {
            listState.animateScrollToItem(filteredLogs.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LogFilter.entries.forEach { filter ->
                item(key = filter.name) {
                    GlassPillButton(
                        text = filter.label,
                        selected = state.activeLogFilter == filter,
                        onClick = { onFilterChange(filter) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDiagnose() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = "Diagnose",
                            tint = accents.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (state.isDiagnosing) "Diagnosing..." else "Diagnose",
                            color = VortexPalette.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onClearLogs() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear Logs",
                            tint = VortexPalette.LogErr,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Clear",
                            color = VortexPalette.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (state.activeProjectLogFilterId != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accents.primary.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onClearProjectFilter() }
                ) {
                    Text(
                        text = "Filtered (Reset)",
                        color = accents.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Text(
                    text = "${filteredLogs.size} logs",
                    color = VortexPalette.TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPillButton(
                text = if (state.fallbackEnabled) "Fallback: ON" else "Fallback: OFF",
                selected = state.fallbackEnabled,
                onClick = onToggleFallback
            )
            GlassPillButton(
                text = if (state.autoFixEnabled) "AutoFix: ON" else "AutoFix: OFF",
                selected = state.autoFixEnabled,
                onClick = onToggleAutoFix
            )
            GlassPillButton(
                text = "Timeout: ${state.timeoutMode.name}",
                selected = false,
                onClick = onCycleTimeout
            )
        }

        GlassCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            highlighted = false
        ) {
            if (filteredLogs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No logs recorded yet.",
                        color = VortexPalette.TextMuted,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredLogs, key = { it.id }) {
                        val levelColor = when (it.level) {
                            LogLevel.INFO -> VortexPalette.LogInfo
                            LogLevel.WARN -> VortexPalette.LogWarn
                            LogLevel.API -> VortexPalette.LogApi
                            LogLevel.BUILD -> VortexPalette.LogBuild
                            LogLevel.OK -> VortexPalette.LogOk
                            LogLevel.ERR -> VortexPalette.LogErr
                            else -> VortexPalette.LogInfo
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onNotify(it.message) }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = it.timestamp,
                                color = VortexPalette.TextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(top = 1.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = levelColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = it.level.name,
                                    color = levelColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                text = it.message,
                                color = VortexPalette.TextPrimary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
