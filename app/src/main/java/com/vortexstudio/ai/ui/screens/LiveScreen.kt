package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.LogEntry
import com.vortexstudio.ai.model.LogFilter
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val scope = rememberCoroutineScope()

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val seenIds = remember { mutableSetOf<Long>() }

    val pulseTransition = rememberInfiniteTransition(label = "live_status_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val levelCounts by remember(state.logs, state.activeProjectLogFilterId) {
        derivedStateOf {
            val scoped = if (state.activeProjectLogFilterId == null) {
                state.logs
            } else {
                state.logs.filter { it.projectId == state.activeProjectLogFilterId }
            }
            val map = mutableMapOf<String, Int>()
            scoped.forEach { entry ->
                val key = entry.level.name.uppercase()
                map[key] = (map[key] ?: 0) + 1
            }
            map
        }
    }

    val filteredLogs by remember(state.logs, state.activeLogFilter, state.activeProjectLogFilterId, searchQuery) {
        derivedStateOf {
            val query = searchQuery.trim()
            state.logs.filter { entry ->
                val matchesLevel = state.activeLogFilter.level == null || entry.level == state.activeLogFilter.level
                val matchesProject = state.activeProjectLogFilterId == null || entry.projectId == state.activeProjectLogFilterId
                val matchesQuery = query.isEmpty() ||
                    readLogMessage(entry).contains(query, ignoreCase = true) ||
                    entry.level.name.contains(query, ignoreCase = true)
                matchesLevel && matchesProject && matchesQuery
            }
        }
    }

    val isAtBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            if (info.totalItemsCount == 0) return@derivedStateOf true
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= info.totalItemsCount - 3
        }
    }

    val activeProjectName = remember(state.activeProjectLogFilterId, state.projects) {
        state.activeProjectLogFilterId?.let { id ->
            state.projects.firstOrNull { it.id == id }?.repoName
        }
    }

    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty() && isAtBottom) {
            listState.animateScrollToItem(filteredLogs.lastIndex)
        }
    }

    val timeoutValue = if (state.timeoutMode == TimeoutMode.STANDARD) "10m Std" else "30m Lnch"
    val shortModelLabel = remember(state.activeModel) { formatModelShort(state.activeModel) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassStatusStatPill(
                label = "MODEL",
                value = shortModelLabel,
                icon = Icons.Rounded.Memory,
                accent = accents.primary,
                active = true,
                pulsing = state.isBuilding || state.isDiagnosing,
                pulseAlpha = pulseAlpha,
                pulseScale = pulseScale,
                onClick = null
            )
            GlassStatusStatPill(
                label = "FALLBACK",
                value = if (state.fallbackEnabled) "ON" else "OFF",
                icon = Icons.Rounded.Bolt,
                accent = if (state.fallbackEnabled) Color(0xFF10B981) else Color(0xFF64748B),
                active = state.fallbackEnabled,
                pulsing = false,
                pulseAlpha = pulseAlpha,
                pulseScale = pulseScale,
                onClick = onToggleFallback
            )
            GlassStatusStatPill(
                label = "AUTO-FIX",
                value = if (state.autoFixEnabled) "ON" else "OFF",
                icon = Icons.Rounded.AutoFixHigh,
                accent = if (state.autoFixEnabled) Color(0xFFA855F7) else Color(0xFF64748B),
                active = state.autoFixEnabled,
                pulsing = state.isDiagnosing,
                pulseAlpha = pulseAlpha,
                pulseScale = pulseScale,
                onClick = onToggleAutoFix
            )
            GlassStatusStatPill(
                label = "TIMEOUT",
                value = timeoutValue,
                icon = Icons.Rounded.Timer,
                accent = if (state.timeoutMode == TimeoutMode.STANDARD) Color(0xFF3B82F6) else Color(0xFFF59E0B),
                active = true,
                pulsing = false,
                pulseAlpha = pulseAlpha,
                pulseScale = pulseScale,
                onClick = onCycleTimeout
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(LogFilter.entries, key = { it.name }) { filter ->
                    val selected = state.activeLogFilter == filter
                    val accent = filterAccentColor(filter.level?.name, accents.primary)
                    val count = if (filter.level == null) {
                        levelCounts.values.sum()
                    } else {
                        levelCounts[filter.level!!.name.uppercase()] ?: 0
                    }

                    AnimatedFilterGlassPill(
                        label = filter.label,
                        count = count,
                        selected = selected,
                        accent = accent,
                        onClick = { onFilterChange(filter) }
                    )
                }
            }

            val searchBg by animateColorAsState(
                targetValue = if (searchVisible || searchQuery.isNotBlank()) {
                    accents.primary.copy(alpha = 0.24f)
                } else {
                    Color(0xB8111930)
                },
                animationSpec = tween(200),
                label = "search_btn_bg"
            )
            val searchBorder by animateColorAsState(
                targetValue = if (searchVisible || searchQuery.isNotBlank()) {
                    accents.primary.copy(alpha = 0.85f)
                } else {
                    Color.White.copy(alpha = 0.16f)
                },
                animationSpec = tween(200),
                label = "search_btn_border"
            )

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(searchBg)
                    .border(1.dp, searchBorder, RoundedCornerShape(12.dp))
                    .clickable {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (searchVisible) "Close search" else "Search logs",
                    tint = if (searchVisible || searchQuery.isNotBlank()) accents.primary else VortexPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = searchVisible,
            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(180))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color(0xD90A1020))
                    .border(1.dp, accents.primary.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = accents.primary,
                    modifier = Modifier.size(16.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Filter terminal output...",
                            color = VortexPalette.TextMuted,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = VortexPalette.TextPrimary,
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(accents.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Text(
                        text = "${filteredLogs.size}",
                        color = accents.primary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = VortexPalette.TextSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            }
        }

        if (state.activeProjectLogFilterId != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(accents.primary.copy(alpha = 0.14f))
                    .border(1.dp, accents.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Scoped to: ${activeProjectName ?: state.activeProjectLogFilterId}",
                        color = VortexPalette.TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onClearProjectFilter)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Show All",
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xEB070C18), Color(0xF204070F))
                    )
                )
                .border(
                    width = 1.1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            accents.primary.copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.16f),
                            accents.secondary.copy(alpha = 0.42f)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xCC0C1427))
                        .border(0.5.dp, Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF43F5E).copy(alpha = 0.85f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF59E0B).copy(alpha = 0.85f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981).copy(alpha = 0.85f))
                            )
                        }
                        Text(
                            text = "vortex-console // live",
                            color = VortexPalette.TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.isBuilding || state.isDiagnosing) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0x2210B981))
                                    .border(1.dp, Color(0x6610B981), RoundedCornerShape(50))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .alpha(pulseAlpha)
                                        .scale(pulseScale)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981))
                                )
                                Text(
                                    text = if (state.isDiagnosing) "DIAG" else "LIVE",
                                    color = Color(0xFF34D399),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.07f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${filteredLogs.size} ln",
                                color = VortexPalette.TextMuted,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (filteredLogs.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = accents.primary.copy(alpha = 0.4f),
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    "No lines match \"$searchQuery\""
                                } else {
                                    "Awaiting live telemetry..."
                                },
                                color = VortexPalette.TextSecondary,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Start a build or tap Diagnose to stream real-time logs.",
                                color = VortexPalette.TextMuted,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(
                                items = filteredLogs,
                                key = { entry -> readLogId(entry) }
                            ) { entry ->
                                val entryId = readLogId(entry)
                                val isNewLine = remember(entryId) { seenIds.add(entryId) }
                                TerminalLogLineItem(
                                    entry = entry,
                                    animateIn = isNewLine,
                                    onLongPress = {
                                        val ts = readLogTime(entry)
                                        val formatted = buildString {
                                            if (ts.isNotBlank()) append("[$ts] ")
                                            append("[${entry.level.name}] ")
                                            append(readLogMessage(entry))
                                        }
                                        clipboard.setText(AnnotatedString(formatted))
                                        onNotify("Log line copied to clipboard")
                                    }
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isAtBottom && filteredLogs.isNotEmpty(),
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xE6101B33))
                                .border(1.dp, accents.primary.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .clickable {
                                    scope.launch {
                                        if (filteredLogs.isNotEmpty()) {
                                            listState.animateScrollToItem(filteredLogs.lastIndex)
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Latest",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SpringGlassActionButton(
                text = if (state.isDiagnosing) "Scanning..." else "Diagnose",
                icon = Icons.Rounded.HealthAndSafety,
                accent = Color(0xFF22D3EE),
                isLoading = state.isDiagnosing,
                enabled = !state.isDiagnosing,
                onClick = onDiagnose,
                modifier = Modifier.weight(1.15f)
            )
            SpringGlassActionButton(
                text = "Copy",
                icon = Icons.Rounded.ContentCopy,
                accent = Color(0xFF10B981),
                enabled = filteredLogs.isNotEmpty(),
                onClick = {
                    val text = filteredLogs.joinToString(separator = "\n") { entry ->
                        val ts = readLogTime(entry)
                        val prefix = if (ts.isNotBlank()) "[$ts] " else ""
                        "$prefix[${entry.level.name.uppercase()}] ${readLogMessage(entry)}"
                    }
                    clipboard.setText(AnnotatedString(text))
                    onNotify("Copied ${filteredLogs.size} log line(s) to clipboard")
                },
                modifier = Modifier.weight(1f)
            )
            SpringGlassActionButton(
                text = "Clear",
                icon = Icons.Rounded.DeleteOutline,
                accent = Color(0xFFF43F5E),
                enabled = state.logs.isNotEmpty(),
                onClick = {
                    seenIds.clear()
                    onClearLogs()
                    onNotify("Terminal logs cleared")
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GlassStatusStatPill(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    active: Boolean,
    pulsing: Boolean,
    pulseAlpha: Float,
    pulseScale: Float,
    onClick: (() -> Unit)?
) {
    val shape = RoundedCornerShape(14.dp)
    val bgColor by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = 0.14f) else Color(0x99101627),
        animationSpec = tween(220),
        label = "stat_pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.12f),
        animationSpec = tween(220),
        label = "stat_pill_border"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "stat_pill_scale"
    )

    Row(
        modifier = Modifier
            .scale(scale)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (pulsing) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .scale(pulseScale)
                        .alpha(pulseAlpha * 0.45f)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(if (active) (if (pulsing) pulseAlpha else 1f) else 0.4f)
                    .clip(CircleShape)
                    .background(accent)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent.copy(alpha = if (active) 0.9f else 0.55f),
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = label,
                    color = VortexPalette.TextMuted,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
            }
            Text(
                text = value,
                color = if (active) VortexPalette.TextPrimary else VortexPalette.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnimatedFilterGlassPill(
    label: String,
    count: Int,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            selected -> 1.03f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "filter_pill_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.24f) else Color(0xA60F172B),
        animationSpec = tween(200),
        label = "filter_pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.13f),
        animationSpec = tween(200),
        label = "filter_pill_border"
    )

    Row(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (selected) accent else accent.copy(alpha = 0.48f))
        )
        Text(
            text = label,
            color = if (selected) Color.White else VortexPalette.TextSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                color = if (selected) accent else VortexPalette.TextMuted,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TerminalLogLineItem(
    entry: LogEntry,
    animateIn: Boolean,
    onLongPress: () -> Unit
) {
    val stripeColor = terminalLevelColor(entry.level.name)
    val timestamp = readLogTime(entry)
    val message = readLogMessage(entry)
    val levelTag = entry.level.name.uppercase()
    val isErrorOrWarn = levelTag == "ERR" || levelTag == "ERROR" || levelTag == "WARN" || levelTag == "WARNING"

    val alphaAnim = remember { Animatable(if (animateIn) 0f else 1f) }
    val offsetAnim = remember { Animatable(if (animateIn) 10f else 0f) }

    LaunchedEffect(Unit) {
        if (animateIn) {
            launch {
                alphaAnim.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            }
            launch {
                offsetAnim.animateTo(0f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .graphicsLayer {
                alpha = alphaAnim.value
                translationY = offsetAnim.value
            }
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (isErrorOrWarn) stripeColor.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.025f)
            )
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress
            )
            .padding(end = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        listOf(stripeColor, stripeColor.copy(alpha = 0.55f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 9.dp, top = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(stripeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = levelTag,
                        color = stripeColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (timestamp.isNotBlank()) {
                    Text(
                        text = timestamp,
                        color = VortexPalette.TextMuted,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Text(
                text = message,
                color = if (levelTag == "ERR" || levelTag == "ERROR") {
                    Color(0xFFFFE4E6)
                } else {
                    VortexPalette.TextPrimary.copy(alpha = 0.92f)
                },
                fontSize = 11.8.sp,
                lineHeight = 16.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun SpringGlassActionButton(
    text: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "action_btn_scale"
    )
    val shape = RoundedCornerShape(15.dp)

    Row(
        modifier = modifier
            .height(48.dp)
            .scale(scale)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (enabled) {
                        listOf(accent.copy(alpha = 0.22f), Color(0xD90E162B))
                    } else {
                        listOf(Color(0x88141B2D), Color(0x880E1322))
                    }
                )
            )
            .border(
                width = 1.dp,
                color = if (enabled) accent.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.08f),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled && !isLoading,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = accent
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) accent else VortexPalette.TextMuted,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = if (enabled) VortexPalette.TextPrimary else VortexPalette.TextMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun terminalLevelColor(levelName: String): Color = when (levelName.uppercase()) {
    "INFO" -> Color(0xFF22D3EE)
    "OK", "SUCCESS" -> Color(0xFF10B981)
    "WARN", "WARNING" -> Color(0xFFF59E0B)
    "ERR", "ERROR" -> Color(0xFFF43F5E)
    "API" -> Color(0xFFA855F7)
    "BUILD" -> Color(0xFF3B82F6)
    else -> VortexPalette.LogInfo
}

private fun filterAccentColor(levelName: String?, fallback: Color): Color {
    if (levelName == null) return fallback
    return terminalLevelColor(levelName)
}

private fun formatModelShort(model: String): String {
    val clean = model.trim().removePrefix("models/").removePrefix("gemini-")
    return if (clean.length > 14) clean.take(14) else clean
}

private fun readLogId(entry: LogEntry): Long {
    val raw = invokeLogNoArg(entry, "getId")
    return when (raw) {
        is Long -> raw
        is Int -> raw.toLong()
        else -> entry.hashCode().toLong()
    }
}

private fun readLogTime(entry: LogEntry): String {
    val raw = invokeLogNoArg(entry, "getTimestamp", "getTime", "getTimeText", "getFormattedTime")
    return when (raw) {
        is String -> raw
        is Long -> runCatching { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(raw)) }.getOrDefault("")
        else -> ""
    }
}

private fun readLogMessage(entry: LogEntry): String {
    val v = invokeLogNoArg(entry, "getMessage", "getText", "getContent", "getLine")
    return (v as? String)?.takeIf { it.isNotBlank() } ?: entry.toString()
}

private fun invokeLogNoArg(target: Any, vararg names: String): Any? {
    for (name in names) {
        val result = runCatching {
            target.javaClass.getMethod(name).invoke(target)
        }
        if (result.isSuccess) {
            val value = result.getOrNull()
            if (value != null) return value
        }
    }
    return null
}
