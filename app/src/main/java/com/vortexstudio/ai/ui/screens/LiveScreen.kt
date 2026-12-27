package com.vortexstudio.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents

@Composable
fun LiveScreen(
    state: VortexUiState,
    onSelectFilter: (LogFilter) -> Unit,
    onSelectModel: (String) -> Unit,
    onToggleFallback: (Boolean) -> Unit,
    onDiagnose: () -> Unit,
    onClearLogs: () -> Unit,
    onClearProjectFilter: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var modelPillExpanded by remember { mutableStateOf(false) }

    val orderedModels = remember(state.modelPriorityOrder) {
        VortexDefaults.sanitizeModelOrder(state.modelPriorityOrder)
    }
    val activeSpec = remember(state.activeModel) {
        VortexDefaults.getModelSpec(state.activeModel)
    }

    val filteredLogs = remember(state.logs, state.activeLogFilter, state.activeProjectLogFilterId) {
        state.logs.filter { entry ->
            val matchesProject = state.activeProjectLogFilterId == null || entry.projectId == state.activeProjectLogFilterId
            val matchesFilter = when (state.activeLogFilter) {
                LogFilter.ALL -> true
                LogFilter.AI -> entry.level == LogLevel.AI
                LogFilter.BUILD -> entry.level == LogLevel.BUILD || entry.level == LogLevel.GIT || entry.level == LogLevel.SUCCESS
                LogFilter.INFO -> entry.level == LogLevel.INFO
                LogFilter.WARN -> entry.level == LogLevel.WARN
                LogFilter.ERROR -> entry.level == LogLevel.ERROR
            }
            matchesProject && matchesFilter
        }
    }

    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty()) {
            listState.animateScrollToItem(filteredLogs.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(highlighted = state.isBuilding, contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accents.primary.copy(alpha = 0.16f))
                            .border(1.dp, accents.primary.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .clickable { modelPillExpanded = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "MODEL: ${activeSpec.displayName}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Switch model",
                            tint = accents.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = modelPillExpanded,
                        onDismissRequest = { modelPillExpanded = false },
                        modifier = Modifier
                            .width(290.dp)
                            .heightIn(max = 340.dp)
                            .background(Color(0xFF121A2E))
                    ) {
                        orderedModels.forEachIndexed { index, modelId ->
                            val spec = VortexDefaults.getModelSpec(modelId)
                            val selected = modelId == state.activeModel
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${index + 1}. ${spec.displayName}",
                                                color = if (selected) accents.primary else Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontFamily = FontFamily.Monospace,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = spec.role + if (spec.apiModelId != spec.id) " → ${spec.apiModelId}" else "",
                                            color = Color.White.copy(alpha = 0.56f),
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = accents.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onSelectModel(modelId)
                                    modelPillExpanded = false
                                }
                            )
                            if (index < orderedModels.lastIndex) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (state.fallbackEnabled) Color(0x3300E676) else Color.White.copy(alpha = 0.08f))
                            .border(
                                1.dp,
                                if (state.fallbackEnabled) Color(0xFF00E676).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.2f),
                                RoundedCornerShape(50)
                            )
                            .clickable { onToggleFallback(!state.fallbackEnabled) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (state.fallbackEnabled) "FALLBACK ON" else "FALLBACK OFF",
                            color = if (state.fallbackEnabled) Color(0xFF00E676) else Color.White.copy(alpha = 0.6f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LogFilter.entries.forEach { filter ->
                        val selected = state.activeLogFilter == filter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) accents.primary.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                                .border(
                                    1.dp,
                                    if (selected) accents.primary else Color.White.copy(alpha = 0.14f),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectFilter(filter) }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = filter.label,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val text = filteredLogs.joinToString("\n") { "[${it.timestamp}] [${it.tag}] ${it.message}" }
                            clipboard.setText(AnnotatedString(text))
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy logs",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onClearLogs, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear logs",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (state.activeProjectLogFilterId != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Filtered to selected project",
                        color = accents.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear project filter",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onClearProjectFilter() }
                    )
                }
            }
        }

        GlassCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp)
        ) {
            if (filteredLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Live OpenRouter console ready",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredLogs, key = { it.id }) { entry ->
                        LogEntryRow(entry = entry)
                    }
                }
            }
        }

        VortexGradientButton(
            text = if (state.isDiagnosing) "Diagnosing via ${state.activeModel}..." else "AI DIAGNOSE ERRORS",
            onClick = onDiagnose,
            enabled = !state.isDiagnosing,
            isLoading = state.isDiagnosing,
            icon = Icons.Rounded.AutoFixHigh
        )
    }
}

@Composable
private fun LogEntryRow(entry: LogEntry) {
    val accents = LocalVortexAccents.current
    val levelColor = when (entry.level) {
        LogLevel.INFO -> Color(0xFF90CAF9)
        LogLevel.AI -> accents.primary
        LogLevel.GIT -> Color(0xFFB39DDB)
        LogLevel.BUILD -> Color(0xFFFFCA28)
        LogLevel.SUCCESS -> Color(0xFF00E676)
        LogLevel.WARN -> Color(0xFFFFAB40)
        LogLevel.ERROR -> Color(0xFFFF5252)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = entry.timestamp,
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = entry.tag,
            color = levelColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = entry.message,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
