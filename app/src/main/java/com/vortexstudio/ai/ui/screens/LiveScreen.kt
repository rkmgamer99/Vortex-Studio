package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
import com.vortexstudio.ai.model.LogLevel
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.GlassPillButton
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiveScreen(
    state: VortexUiState,
    onSelectFilter: (LogFilter) -> Unit,
    onClearLogs: () -> Unit,
    onClearProjectFilter: () -> Unit,
    onDiagnoseAndFix: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val clipboard = LocalClipboardManager.current
    val activeModel = VortexDefaults.sanitizeModel(state.activeModel)
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val filteredLogs by remember(state.logs, state.activeLogFilter, state.activeProjectLogFilterId, searchQuery) {
        derivedStateOf {
            state.logs.filter { entry ->
                val matchesProject = state.activeProjectLogFilterId == null || entry.projectId == state.activeProjectLogFilterId
                val matchesFilter = when (state.activeLogFilter) {
                    LogFilter.ALL -> true
                    LogFilter.BUILD -> entry.level == LogLevel.BUILD || entry.level == LogLevel.OK
                    LogFilter.API -> entry.level == LogLevel.API
                    LogFilter.WARN -> entry.level == LogLevel.WARN
                    LogFilter.ERR -> entry.level == LogLevel.ERR
                }
                val matchesQuery = searchQuery.isBlank() || entry.message.contains(searchQuery, ignoreCase = true)
                matchesProject && matchesFilter && matchesQuery
            }
        }
    }

    val hasErrors by remember(filteredLogs) {
        derivedStateOf { filteredLogs.any { it.level == LogLevel.ERR } }
    }

    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty()) {
            listState.animateScrollToItem(filteredLogs.lastIndex)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiveStatusPill(
                icon = Icons.Rounded.Memory,
                label = "MODEL",
                value = activeModel,
                accentColor = accents.primary,
                pulse = state.isBuilding,
                pulseAlpha = pulseAlpha
            )
            LiveStatusPill(
                icon = Icons.Rounded.Timer,
                label = "TIMEOUT",
                value = state.timeoutMode.shortLabel,
                accentColor = accents.secondary
            )
            LiveStatusPill(
                icon = Icons.Rounded.Terminal,
                label = "FALLBACK",
                value = if (state.fallbackEnabled) "ON" else "OFF",
                accentColor = if (state.fallbackEnabled) VortexPalette.LogOk else VortexPalette.TextMuted
            )
        }

        Spacer(Modifier.height(10.dp))

        AnimatedVisibility(
            visible = showSearch,
            enter = fadeIn(tween(180)) + expandVertically(),
            exit = fadeOut(tween(140)) + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCC11192E))
                    .border(1.dp, accents.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = accents.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = VortexPalette.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp
                    ),
                    cursorBrush = SolidColor(accents.primary),
                    modifier = Modifier.weight(1f)
                )
                if (searchQuery.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear Search",
                        tint = VortexPalette.TextMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(LogFilter.entries) { filter ->
                    GlassPillButton(
                        text = filter.label,
                        selected = state.activeLogFilter == filter,
                        onClick = { onSelectFilter(filter) }
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LiveIconAction(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Search Logs",
                    onClick = { showSearch = !showSearch }
                )
                LiveIconAction(
                    icon = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy All Logs",
                    onClick = {
                        val text = filteredLogs.joinToString("\n") { "[${it.timestamp}] [${it.level.tag}] ${it.message}" }
                        clipboard.setText(AnnotatedString(text))
                    }
                )
                LiveIconAction(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Clear Logs",
                    onClick = onClearLogs
                )
            }
        }

        if (state.activeProjectLogFilterId != null) {
            Spacer(Modifier.height(8.dp))
            GlassPillButton(
                text = "Clear Project Filter",
                icon = Icons.Rounded.Close,
                selected = true,
                onClick = onClearProjectFilter
            )
        }

        Spacer(Modifier.height(10.dp))

        GlassCard(
            modifier = Modifier.weight(1f),
            highlighted = state.isBuilding,
            contentPadding = PaddingValues(10.dp)
        ) {
            if (filteredLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = VortexPalette.TextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No live logs yet",
                            color = VortexPalette.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Launch a build to stream AI & CI telemetry here.",
                            color = VortexPalette.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { entry ->
                        LogEntryRow(
                            entry = entry,
                            onLongClick = {
                                clipboard.setText(AnnotatedString("[${entry.timestamp}] [${entry.level.tag}] ${entry.message}"))
                            }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = hasErrors && !state.isBuilding,
            enter = fadeIn(tween(220)) + expandVertically(),
            exit = fadeOut(tween(160)) + shrinkVertically()
        ) {
            Column {
                Spacer(Modifier.height(10.dp))
                VortexGradientButton(
                    text = if (state.isDiagnosing) "DIAGNOSING..." else "AUTO-FIX WITH AI",
                    icon = Icons.Rounded.AutoFixHigh,
                    isLoading = state.isDiagnosing,
                    enabled = !state.isDiagnosing,
                    onClick = onDiagnoseAndFix
                )
            }
        }

        Spacer(Modifier.height(88.dp))
    }
}

@Composable
private fun LiveStatusPill(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    pulse: Boolean = false,
    pulseAlpha: Float = 1f
) {
    val animColor by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(360),
        label = "pill_accent"
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xC8111A30))
            .border(1.dp, animColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(if (pulse) pulseAlpha else 1f)
                .clip(CircleShape)
                .background(animColor)
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = animColor,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = "$label: ",
            color = VortexPalette.TextMuted,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        Text(
            text = value,
            color = VortexPalette.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LiveIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "icon_action_scale"
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xAA141E36))
            .border(0.9.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = VortexPalette.TextSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LogEntryRow(
    entry: LogEntry,
    onLongClick: () -> Unit
) {
    val levelColor = when (entry.level) {
        LogLevel.OK -> VortexPalette.LogOk
        LogLevel.INFO -> VortexPalette.LogInfo
        LogLevel.API -> VortexPalette.LogApi
        LogLevel.WARN -> VortexPalette.LogWarn
        LogLevel.ERR -> VortexPalette.LogErr
        LogLevel.BUILD -> VortexPalette.LogBuild
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x900C1326))
            .border(0.6.dp, levelColor.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = {},
                onLongClick = onLongClick
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = entry.timestamp,
            color = VortexPalette.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 1.dp)
        )
        Spacer(Modifier.width(7.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(levelColor.copy(alpha = 0.16f))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = entry.level.tag,
                color = levelColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = entry.message,
            color = VortexPalette.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
