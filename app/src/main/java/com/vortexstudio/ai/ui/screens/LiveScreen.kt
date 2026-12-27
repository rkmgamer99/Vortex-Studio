package com.vortexstudio.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.LogEntry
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
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    val filteredLogs by remember(state.logs, state.activeLogFilter, state.activeProjectLogFilterId) {
        derivedStateOf {
            state.logs.filter { entry ->
                val matchesLevel = state.activeLogFilter.level == null || entry.level == state.activeLogFilter.level
                val matchesProject = state.activeProjectLogFilterId == null || entry.projectId == state.activeProjectLogFilterId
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
            item(key = "chip_model") {
                TopStatusChip(
                    label = "MODEL",
                    value = state.activeModel,
                    accent = accents.primary,
                    onClick = { onNotify("Switch active model in Build or Settings") }
                )
            }
            item(key = "chip_fallback") {
                TopStatusChip(
                    label = "FALLBACK",
                    value = if (state.fallbackEnabled) "ON" else "OFF",
                    accent = if (state.fallbackEnabled) VortexPalette.LogOk else VortexPalette.LogWarn,
                    onClick = onToggleFallback
                )
            }
            item(key = "chip_autofix") {
                TopStatusChip(
                    label = "AUTO-FIX",
                    value = if (state.autoFixEnabled) "ON" else "OFF",
                    accent = if (state.autoFixEnabled) VortexPalette.LogOk else VortexPalette.LogWarn,
                    onClick = onToggleAutoFix
                )
            }
            item(key = "chip_timeout") {
                TopStatusChip(
                    label = "TIMEOUT",
                    value = state.selectedMode.timeoutShortLabel,
                    accent = accents.secondary,
                    onClick = onCycleTimeout
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(items = LogFilter.entries, key = { it.name }) { filter ->
                val selected = filter == state.activeLogFilter
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onFilterChange(filter) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) accents.primary.copy(alpha = 0.2f) else Color(0xAA12192D),
                    border = BorderStroke(
                        1.dp,
                        if (selected) accents.primary else Color.White.copy(alpha = 0.14f)
                    )
                ) {
                    Text(
                        text = filter.label,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        color = if (selected) accents.primary else VortexPalette.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (state.activeProjectLogFilterId != null) {
                item(key = "project_filter_clear") {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onClearProjectFilter),
                        shape = RoundedCornerShape(999.dp),
                        color = VortexPalette.LogWarn.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, VortexPalette.LogWarn.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PROJECT",
                                color = VortexPalette.LogWarn,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear project filter",
                                tint = VortexPalette.LogWarn,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        GlassCard(
            modifier = Modifier.weight(1f),
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(10.dp)
        ) {
            if (filteredLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No log lines match the current filter.",
                        color = VortexPalette.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = filteredLogs, key = { it.id }) { entry ->
                        LogLineRow(entry)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPillButton(
                text = "Diagnose",
                onClick = onDiagnose,
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.HealthAndSafety,
                tint = accents.primary,
                isLoading = state.isDiagnosing
            )
            GlassPillButton(
                text = "Copy",
                onClick = {
                    val text = filteredLogs.joinToString("\n") { "[${it.timestamp}] [${it.level.tag}] ${it.message}" }
                    clipboard.setText(AnnotatedString(text))
                    onNotify("Copied ${filteredLogs.size} log lines")
                },
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.ContentCopy,
                tint = VortexPalette.TextPrimary
            )
            GlassPillButton(
                text = "Clear",
                onClick = onClearLogs,
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.DeleteOutline,
                tint = VortexPalette.LogErr
            )
        }
    }
}

@Composable
private fun TopStatusChip(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = VortexPalette.TextMuted
            )
            Text(
                text = value,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LogLineRow(entry: LogEntry) {
    val levelColor = when (entry.level) {
        LogLevel.INFO -> VortexPalette.LogInfo
        LogLevel.API -> VortexPalette.LogApi
        LogLevel.OK -> VortexPalette.LogOk
        LogLevel.WARN -> VortexPalette.LogWarn
        LogLevel.ERR -> VortexPalette.LogErr
        LogLevel.BUILD -> VortexPalette.LogBuild
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x66080D1A))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = entry.timestamp,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = VortexPalette.TextMuted
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "[${entry.level.tag}]",
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = levelColor
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = entry.message,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontFamily = FontFamily.Monospace,
            color = VortexPalette.TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
