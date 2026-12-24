package com.tasri.calculator.ui.components

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasri.calculator.CalculatorAction
import com.tasri.calculator.CalculatorUiState
import com.tasri.calculator.HistoryEntry
import com.tasri.calculator.NumberGrouping
import com.tasri.calculator.engine.formatExpressionForDisplay
import com.tasri.calculator.engine.formatNumberForDisplay
import com.tasri.calculator.engine.formattedIndexToRaw
import com.tasri.calculator.engine.rawIndexToFormatted
import com.tasri.calculator.ui.theme.calculatorColors
import com.tasri.calculator.ui.theme.calculatorTextConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Suppress("DEPRECATION")
@Composable
fun CalculatorDisplaySection(
    state: CalculatorUiState,
    isHistoryOpen: Boolean,
    isCompactHeight: Boolean,
    isUltraLightMode: Boolean,
    isGlassEnabled: Boolean,
    numberGrouping: NumberGrouping,
    isIncognito: Boolean,
    onToggleHistory: () -> Unit,
    onSetHistoryOpen: (Boolean) -> Unit,
    onAction: (CalculatorAction) -> Unit,
    onToggleIncognito: () -> Unit,
    onOpenUnitConverter: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenAboutDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.calculatorColors
    val textConfig = MaterialTheme.calculatorTextConfig
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val swipeThresholdPx = with(density) { 28.dp.toPx() }
    var menuExpanded by remember { mutableStateOf(false) }
    var copyPasteMenuExpanded by remember { mutableStateOf(false) }

    val openCopyPasteMenu = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        copyPasteMenuExpanded = true
    }

    val displayBg = if (isGlassEnabled) Color.Transparent else colors.displayBackground
    val historyBg = if (isGlassEnabled) {
        colors.historyBackground.copy(alpha = 0.90f)
    } else {
        colors.historyBackground
    }

    val formattedExpression = remember(state.expression, numberGrouping) {
        formatExpressionForDisplay(state.expression, numberGrouping)
    }
    val formattedPreview = remember(state.livePreview, numberGrouping) {
        formatNumberForDisplay(state.livePreview, numberGrouping)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(displayBg)
            .pointerInput(isHistoryOpen) {
                var cumulativeDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { cumulativeDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        cumulativeDrag += dragAmount
                        if (!isHistoryOpen && cumulativeDrag > swipeThresholdPx) {
                            onSetHistoryOpen(true)
                            cumulativeDrag = 0f
                        } else if (isHistoryOpen && cumulativeDrag < -swipeThresholdPx) {
                            onSetHistoryOpen(false)
                            cumulativeDrag = 0f
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isHistoryOpen) {
                        Modifier
                            .weight(1f)
                            .background(historyBg)
                    } else {
                        Modifier
                    }
                )
        ) {
            DisplayTopBar(
                isHistoryOpen = isHistoryOpen,
                hasHistory = state.history.isNotEmpty(),
                isIncognito = isIncognito,
                menuExpanded = menuExpanded,
                onToggleHistory = onToggleHistory,
                onMenuExpandedChange = { menuExpanded = it },
                onOpenUnitConverter = {
                    menuExpanded = false
                    onOpenUnitConverter()
                },
                onToggleIncognito = {
                    menuExpanded = false
                    onToggleIncognito()
                },
                onClearHistory = {
                    menuExpanded = false
                    onAction(CalculatorAction.ClearHistory)
                },
                onOpenCustomize = {
                    menuExpanded = false
                    onOpenCustomize()
                },
                onOpenAboutDialog = {
                    menuExpanded = false
                    onOpenAboutDialog()
                }
            )

            if (isUltraLightMode) {
                if (isHistoryOpen) {
                    HistoryPanel(
                        history = state.history,
                        numberGrouping = numberGrouping,
                        onSelectEntry = { entry ->
                            onAction(CalculatorAction.SelectHistory(entry))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    )
                }
            } else {
                AnimatedVisibility(
                    visible = isHistoryOpen,
                    enter = expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(),
                    exit = shrinkVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeOut(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    HistoryPanel(
                        history = state.history,
                        numberGrouping = numberGrouping,
                        onSelectEntry = { entry ->
                            onAction(CalculatorAction.SelectHistory(entry))
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (isHistoryOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSetHistoryOpen(false) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(colors.dividerHandle)
                    )
                }
            }
        }

        val showResultMode = state.isResultShown && state.errorMessage == null
        val canCopy = state.expression.isNotEmpty() || state.livePreview.isNotEmpty()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (!isHistoryOpen) Modifier.weight(1f) else Modifier)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = { openCopyPasteMenu() }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomEnd)
                    .padding(
                        horizontal = 20.dp,
                        vertical = if (isCompactHeight) 4.dp else 12.dp
                    ),
                verticalArrangement = Arrangement.Bottom
            ) {
                if (isHistoryOpen) {
                    Text(
                        text = "Current expression",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                if (showResultMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(state.expression) {
                                detectTapGestures(
                                    onTap = {
                                        onAction(CalculatorAction.MoveCursor(state.expression.length))
                                    },
                                    onLongPress = { openCopyPasteMenu() }
                                )
                            },
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = formattedExpression,
                            fontSize = if (isCompactHeight) 18.sp else 24.sp,
                            fontFamily = textConfig.displayFontFamily,
                            fontWeight = FontWeight.Normal,
                            style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 6.dp))
                        Text(
                            text = formattedPreview,
                            fontSize = if (isCompactHeight) 36.sp else 56.sp,
                            fontFamily = textConfig.displayFontFamily,
                            fontWeight = textConfig.displayFontWeight,
                            letterSpacing = textConfig.displayLetterSpacing,
                            style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    InteractiveExpressionText(
                        rawExpression = state.expression,
                        formattedExpression = formattedExpression,
                        rawCursorPosition = state.cursorPosition,
                        numberGrouping = numberGrouping,
                        isCompactHeight = isCompactHeight,
                        isHistoryOpen = isHistoryOpen,
                        isUltraLightMode = isUltraLightMode,
                        onMoveCursor = { rawPos -> onAction(CalculatorAction.MoveCursor(rawPos)) },
                        onLongPress = openCopyPasteMenu,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 6.dp))

                    val previewHeight = if (isCompactHeight) 28.dp else 42.dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(previewHeight),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        when {
                            state.errorMessage != null -> {
                                Text(
                                    text = state.errorMessage,
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = if (isCompactHeight) 18.sp else 24.sp,
                                    fontFamily = textConfig.displayFontFamily,
                                    style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End
                                )
                            }

                            formattedPreview.isNotEmpty() -> {
                                Text(
                                    text = formattedPreview,
                                    color = colors.previewText,
                                    fontSize = if (isCompactHeight) 22.sp else 32.sp,
                                    fontFamily = textConfig.displayFontFamily,
                                    fontWeight = textConfig.displayFontWeight,
                                    letterSpacing = textConfig.displayLetterSpacing,
                                    style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 12.dp)
            ) {
                DropdownMenu(
                    expanded = copyPasteMenuExpanded,
                    onDismissRequest = { copyPasteMenuExpanded = false },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (canCopy) {
                        DropdownMenuItem(
                            text = { Text("Copy") },
                            onClick = {
                                // Always copy raw unformatted text (no grouping separators).
                                val raw = if (showResultMode) {
                                    state.livePreview
                                } else {
                                    state.livePreview.ifEmpty { state.expression }
                                }
                                val normalized = raw.replace('\u2212', '-')
                                if (normalized.isNotEmpty()) {
                                    clipboardManager.setText(AnnotatedString(normalized))
                                }
                                copyPasteMenuExpanded = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Paste") },
                        enabled = clipboardManager.hasText(),
                        onClick = {
                            val clipText = clipboardManager.getText()?.text
                            if (!clipText.isNullOrEmpty()) {
                                onAction(CalculatorAction.PasteText(clipText))
                            }
                            copyPasteMenuExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DisplayTopBar(
    isHistoryOpen: Boolean,
    hasHistory: Boolean,
    isIncognito: Boolean,
    menuExpanded: Boolean,
    onToggleHistory: () -> Unit,
    onMenuExpandedChange: (Boolean) -> Unit,
    onOpenUnitConverter: () -> Unit,
    onToggleIncognito: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenAboutDialog: () -> Unit
) {
    val colors = MaterialTheme.calculatorColors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onToggleHistory,
                shape = CircleShape,
                color = if (isHistoryOpen) colors.operatorContainer else Color.Transparent,
                contentColor = if (isHistoryOpen) {
                    colors.operatorContent
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            ) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CalculatorIcons.History,
                        contentDescription = if (isHistoryOpen) "Close history" else "Open history",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Subtle indicator shown ONLY when Incognito mode is active.
            if (isIncognito) {
                Surface(
                    shape = CircleShape,
                    color = colors.operatorContainer.copy(alpha = 0.72f),
                    contentColor = colors.operatorContent
                ) {
                    Text(
                        text = "Incognito",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Box {
            IconButton(onClick = { onMenuExpandedChange(true) }) {
                Icon(
                    imageVector = CalculatorIcons.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { onMenuExpandedChange(false) },
                shape = RoundedCornerShape(16.dp)
            ) {
                DropdownMenuItem(
                    text = { Text("Unit converter") },
                    onClick = onOpenUnitConverter
                )
                DropdownMenuItem(
                    text = {
                        Text(if (isIncognito) "Turn off incognito" else "Incognito mode")
                    },
                    onClick = onToggleIncognito
                )
                DropdownMenuItem(
                    text = { Text("Customize") },
                    onClick = onOpenCustomize
                )
                if (hasHistory) {
                    DropdownMenuItem(
                        text = { Text("Clear history") },
                        onClick = onClearHistory
                    )
                }
                DropdownMenuItem(
                    text = { Text("About") },
                    onClick = onOpenAboutDialog
                )
            }
        }
    }
}

@Composable
private fun HistoryPanel(
    history: List<HistoryEntry>,
    numberGrouping: NumberGrouping,
    onSelectEntry: (HistoryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val textConfig = MaterialTheme.calculatorTextConfig

    if (history.isEmpty()) {
        Box(
            modifier = modifier.padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No history",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(
            items = history,
            key = { _, entry -> entry.id }
        ) { index, entry ->
            val currentLabel = remember(entry.timestampMillis) {
                formatDayLabel(entry.timestampMillis)
            }
            val nextLabel = if (index + 1 < history.size) {
                remember(history[index + 1].timestampMillis) {
                    formatDayLabel(history[index + 1].timestampMillis)
                }
            } else {
                null
            }
            val formattedExpr = remember(entry.expression, numberGrouping) {
                formatExpressionForDisplay(entry.expression, numberGrouping)
            }
            val formattedRes = remember(entry.result, numberGrouping) {
                formatNumberForDisplay(entry.result, numberGrouping)
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                if (currentLabel != nextLabel) {
                    Text(
                        text = currentLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectEntry(entry) }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formattedExpr,
                        fontSize = 20.sp,
                        fontFamily = textConfig.displayFontFamily,
                        style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formattedRes,
                        fontSize = 28.sp,
                        fontFamily = textConfig.displayFontFamily,
                        fontWeight = textConfig.displayFontWeight,
                        letterSpacing = textConfig.displayLetterSpacing,
                        style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveExpressionText(
    rawExpression: String,
    formattedExpression: String,
    rawCursorPosition: Int,
    numberGrouping: NumberGrouping,
    isCompactHeight: Boolean,
    isHistoryOpen: Boolean,
    isUltraLightMode: Boolean,
    onMoveCursor: (Int) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.calculatorColors
    val textConfig = MaterialTheme.calculatorTextConfig
    val scrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val cursorAlpha = remember { Animatable(1f) }
    LaunchedEffect(rawExpression, rawCursorPosition, isUltraLightMode) {
        cursorAlpha.snapTo(1f)
        if (isUltraLightMode) return@LaunchedEffect
        val deadlineNanos = System.nanoTime() + 10_000_000_000L
        while (System.nanoTime() < deadlineNanos) {
            cursorAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 530)
            )
            if (System.nanoTime() >= deadlineNanos) break
            cursorAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 530)
            )
        }
        cursorAlpha.snapTo(1f)
    }

    val candidateSizes: List<TextUnit> = remember(isCompactHeight, isHistoryOpen) {
        when {
            isCompactHeight -> listOf(34.sp, 28.sp, 24.sp)
            isHistoryOpen -> listOf(48.sp, 40.sp, 32.sp, 26.sp)
            else -> listOf(66.sp, 54.sp, 44.sp, 36.sp, 28.sp)
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterEnd
    ) {
        val availableWidthPx = constraints.maxWidth
        val displayText = formattedExpression

        val chosenFontSize = remember(
            displayText,
            availableWidthPx,
            candidateSizes,
            textConfig
        ) {
            if (displayText.isEmpty()) {
                candidateSizes.first()
            } else {
                candidateSizes.firstOrNull { size ->
                    val measured = textMeasurer.measure(
                        text = displayText,
                        style = TextStyle(
                            fontSize = size,
                            fontFamily = textConfig.displayFontFamily,
                            fontWeight = textConfig.displayFontWeight,
                            letterSpacing = textConfig.displayLetterSpacing,
                            fontFeatureSettings = textConfig.numberFeatureSettings
                        ),
                        maxLines = 1
                    )
                    measured.size.width <= availableWidthPx
                } ?: candidateSizes.last()
            }
        }

        val formattedCursor = remember(rawExpression, rawCursorPosition, numberGrouping) {
            rawIndexToFormatted(rawExpression, rawCursorPosition, numberGrouping)
                .coerceIn(0, displayText.length)
        }

        LaunchedEffect(displayText, formattedCursor, textLayoutResult) {
            val layout = textLayoutResult ?: return@LaunchedEffect
            if (displayText.isEmpty()) {
                scrollState.scrollTo(0)
            } else {
                val cursorRect = layout.getCursorRect(formattedCursor)
                val targetScroll = (cursorRect.right.toInt() - availableWidthPx / 2)
                    .coerceIn(0, scrollState.maxValue)
                scrollState.animateScrollTo(targetScroll)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (displayText.isEmpty()) {
                Box(
                    modifier = Modifier
                        .height(with(LocalDensity.current) { chosenFontSize.toDp() * 1.15f })
                        .width(2.dp)
                        .graphicsLayer { alpha = cursorAlpha.value }
                        .background(colors.cursorColor)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { onMoveCursor(0) },
                                onLongPress = { onLongPress() }
                            )
                        }
                )
            } else {
                val cursorColor = colors.cursorColor
                Text(
                    text = displayText,
                    fontSize = chosenFontSize,
                    fontFamily = textConfig.displayFontFamily,
                    fontWeight = textConfig.displayFontWeight,
                    letterSpacing = textConfig.displayLetterSpacing,
                    style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    onTextLayout = { textLayoutResult = it },
                    modifier = Modifier
                        .pointerInput(rawExpression, displayText, numberGrouping) {
                            detectTapGestures(
                                onTap = { offset ->
                                    val layout = textLayoutResult ?: return@detectTapGestures
                                    val tappedFormatted = layout
                                        .getOffsetForPosition(offset)
                                        .coerceIn(0, displayText.length)
                                    val tappedRaw = formattedIndexToRaw(
                                        rawExpression,
                                        tappedFormatted,
                                        numberGrouping
                                    )
                                    onMoveCursor(tappedRaw)
                                },
                                onLongPress = { onLongPress() }
                            )
                        }
                        .drawWithContent {
                            drawContent()
                            val layout = textLayoutResult ?: return@drawWithContent
                            val rect = layout.getCursorRect(formattedCursor)
                            val strokePx = 2.dp.toPx()
                            val x = rect.left.coerceIn(strokePx / 2f, size.width - strokePx / 2f)
                            drawLine(
                                color = cursorColor.copy(alpha = cursorAlpha.value),
                                start = Offset(x, rect.top + 4f),
                                end = Offset(x, rect.bottom - 4f),
                                strokeWidth = strokePx
                            )
                        }
                )
            }
        }
    }
}

private fun formatDayLabel(timestampMillis: Long): String = when {
    DateUtils.isToday(timestampMillis) -> "Today"
    DateUtils.isToday(timestampMillis + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
    else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestampMillis))
}
