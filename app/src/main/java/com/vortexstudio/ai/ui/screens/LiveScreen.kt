package com.vortexstudio.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.MaterialTheme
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
                    onClick = { onNotify("Change model in Settings") }
                )
            }
            item(key = "chip_fallback") {
                TopStatusChip(
                    label = "FALLBACK",
                    value = if (state.fallbackEnabled) state.fallbackModel else "OFF",
                    accent = if (state.fallbackEnabled) VortexPalette.LogOk else VortexPalette.TextMuted,
                    onClick = onToggleFallback
                )
            }
            item(key = "chip_timeout") {
                TopStatusChip(
                    label = "TIMEOUT",
                    value = state.timeoutMode.label,
                    accent = accents.secondary,
                    onClick = onCycleTimeout
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPillButton(
                text = "Diagnose",
                icon = Icons.Rounded.HealthAndSafety,
                tint = VortexPalette.LogOk,
                borderColor = VortexPalette.LogOk.copy(alpha = 0.4f),
                isLoading = state.isDiagnosing,
                onClick = onDiagnose,
                modifier = Modifier.weight(1f)
            )
            GlassPillButton(
                text = "Copy",
                icon = Icons.Rounded.ContentCopy,
                tint = accents.primary,
                borderColor = accents.primary.copy(alpha = 0.4f),
                onClick = {
                    val text = filteredLogs.joinToString("\n") { "${it.timestamp} [${it.level.tag}] ${it.message}" }
                    clipboard.setText(AnnotatedString(text))
                    onNotify("Copied ${filteredLogs.size} log line(s)")
                },
                modifier = Modifier.weight(1f)
            )
            GlassPillButton(
                text = "Clear",
                icon = Icons.Rounded.DeleteOutline,
                tint = VortexPalette.LogErr,
                borderColor = VortexPalette.LogErr.copy(alpha = 0.4f),
                onClick = onClearLogs,
                modifier = Modifier.weight(1f)
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = LogFilter.entries,
                key = { it.name }
            ) { filter ->
                val selected = filter == state.activeLogFilter
                val chipColor = filter.level?.let { logLevelColor(it) } ?: accents.primary
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onFilterChange(filter) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) chipColor.copy(alpha = 0.22f) else Color(0xA6101628),
                    border = BorderStroke(
                        1.dp,
                        if (selected) chipColor.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.14f)
                    )
                ) {
                    Text(
                        text = filter.label,
                        color = if (selected) chipColor else VortexPalette.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (state.activeProjectLogFilterId != null) {
            val projName = state.projects.firstOrNull { it.id == state.activeProjectLogFilterId }?.repoName ?: "Project"
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClearProjectFilter),
                shape = RoundedCornerShape(10.dp),
                color = accents.secondary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accents.secondary.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Scoped to: $projName (tap to show all)",
                        color = VortexPalette.TextPrimary,
                        fontSize = 11.5.sp
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear scope",
                        tint = VortexPalette.TextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        GlassCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            highlighted = true,
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE TERMINAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = accents.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${filteredLogs.size} lines",
                    style = MaterialTheme.typography.labelSmall,
                    color = VortexPalette.TextMuted
                )
            }
            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xD9060912))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                if (filteredLogs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No log lines match filter ${state.activeLogFilter.label}",
                            color = VortexPalette.TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = filteredLogs,
                            key = { it.id }
                        ) { entry ->
                            TerminalLogRow(entry = entry)
                        }
                    }
                }
            }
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
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xB811172A),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                color = VortexPalette.TextMuted,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TerminalLogRow(entry: LogEntry) {
    val tagColor = logLevelColor(entry.level)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = entry.timestamp,
            color = VortexPalette.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "[${entry.level.tag}]",
            color = tagColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            modifier = Modifier.width(56.dp)
        )
        Text(
            text = entry.message,
            color = VortexPalette.TextPrimary.copy(alpha = 0.92f),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun logLevelColor(level: LogLevel): Color = when (level) {
    LogLevel.OK -> VortexPalette.LogOk
    LogLevel.INFO -> VortexPalette.LogInfo
    LogLevel.API -> VortexPalette.LogApi
    LogLevel.WARN -> VortexPalette.LogWarn
    LogLevel.ERR -> VortexPalette.LogErr
    LogLevel.BUILD -> VortexPalette.LogBuild
}
