package com.tasri.calculator.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasri.calculator.AngleMode
import com.tasri.calculator.KeyShape
import com.tasri.calculator.NumberGrouping
import com.tasri.calculator.engine.CalculatorEngine
import com.tasri.calculator.engine.ConversionListResult
import com.tasri.calculator.engine.ConversionResult
import com.tasri.calculator.engine.EvalResult
import com.tasri.calculator.engine.UnitCategory
import com.tasri.calculator.engine.UnitConversionRow
import com.tasri.calculator.engine.UnitConverter
import com.tasri.calculator.engine.UnitDef
import com.tasri.calculator.engine.formatExpressionForDisplay
import com.tasri.calculator.engine.formatNumberForDisplay
import com.tasri.calculator.ui.theme.calculatorColors
import com.tasri.calculator.ui.theme.calculatorTextConfig
import java.math.BigDecimal

private val CONVERTER_PAD_ROWS: List<List<String>> = listOf(
    listOf("C", "( )", "\u00F7", "BKSP"),
    listOf("7", "8", "9", "\u00D7"),
    listOf("4", "5", "6", "\u2212"),
    listOf("1", "2", "3", "+"),
    listOf("0", ".", "\u00B1", "All")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnitConverterSheet(
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    numberGrouping: NumberGrouping,
    onSendToCalculator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val engine = remember { CalculatorEngine() }
    val colors = MaterialTheme.calculatorColors
    val textConfig = MaterialTheme.calculatorTextConfig

    var selectedCategory by remember { mutableStateOf(UnitCategory.LENGTH) }
    val initialPair = remember { UnitConverter.defaults(UnitCategory.LENGTH) }
    var fromUnit by remember { mutableStateOf(initialPair.first) }
    var toUnit by remember { mutableStateOf(initialPair.second) }

    var inputExpr by remember { mutableStateOf("1") }
    var isHeightMode by remember { mutableStateOf(false) }
    var feetExpr by remember { mutableStateOf("5") }
    var inchesExpr by remember { mutableStateOf("7") }
    // 0 = feet active, 1 = inches active (used only when isHeightMode && selectedCategory == LENGTH)
    var activeHeightField by remember { mutableIntStateOf(0) }
    var showAllUnits by remember { mutableStateOf(false) }

    var fromMenuExpanded by remember { mutableStateOf(false) }
    var toMenuExpanded by remember { mutableStateOf(false) }

    val categoryUnits = remember(selectedCategory) { UnitConverter.units(selectedCategory) }
    val cmUnit = remember { UnitConverter.find("length.cm") ?: UnitConverter.defaults(UnitCategory.LENGTH).first }
    val inLengthHeightMode = selectedCategory == UnitCategory.LENGTH && isHeightMode

    val conversionOutcome: Pair<String?, String?> = remember(
        inLengthHeightMode,
        inputExpr,
        feetExpr,
        inchesExpr,
        fromUnit,
        toUnit
    ) {
        if (inLengthHeightMode) {
            val f = parseOrZero(engine, feetExpr)
            val i = parseOrZero(engine, inchesExpr)
            if (f == null || i == null) {
                null to "Invalid input"
            } else {
                val cm = UnitConverter.feetInchesToCm(f, i)
                val converted = UnitConverter.convert(cmUnit, toUnit, cm)
                engine.format(converted) to null
            }
        } else if (inputExpr.isBlank()) {
            "" to null
        } else {
            when (val res = UnitConverter.convertExpression(inputExpr, fromUnit, toUnit, engine)) {
                is ConversionResult.Success -> res.text to null
                is ConversionResult.Failure -> null to res.message
            }
        }
    }

    val rawResultText = conversionOutcome.first
    val errorText = conversionOutcome.second

    val allUnitRows: List<UnitConversionRow> = remember(
        showAllUnits,
        inLengthHeightMode,
        inputExpr,
        feetExpr,
        inchesExpr,
        fromUnit
    ) {
        if (!showAllUnits) return@remember emptyList()
        if (inLengthHeightMode) {
            val f = parseOrZero(engine, feetExpr)
            val i = parseOrZero(engine, inchesExpr)
            if (f != null && i != null) {
                val cm = UnitConverter.feetInchesToCm(f, i)
                UnitConverter.convertToAll(cmUnit, cm, engine)
            } else {
                emptyList()
            }
        } else if (inputExpr.isNotBlank()) {
            when (val res = UnitConverter.convertExpressionToAll(inputExpr, fromUnit, engine)) {
                is ConversionListResult.Success -> res.rows
                is ConversionListResult.Failure -> emptyList()
            }
        } else {
            emptyList()
        }
    }

    val feetInchesPreview = remember(selectedCategory, inLengthHeightMode, rawResultText, toUnit, fromUnit, inputExpr) {
        if (selectedCategory != UnitCategory.LENGTH || inLengthHeightMode || inputExpr.isBlank()) {
            null
        } else {
            when (val res = UnitConverter.convertExpression(inputExpr, fromUnit, cmUnit, engine)) {
                is ConversionResult.Success -> {
                    val fi = UnitConverter.cmToFeetInches(res.value, inchDecimals = 1)
                    val sign = if (fi.isNegative) "\u2212" else ""
                    "$sign${fi.feet.toPlainString()} ft ${fi.inches.toPlainString()} in"
                }
                is ConversionResult.Failure -> null
            }
        }
    }

    fun applyKey(key: String) {
        if (key == "All") {
            showAllUnits = !showAllUnits
            return
        }
        val current = when {
            inLengthHeightMode && activeHeightField == 0 -> feetExpr
            inLengthHeightMode -> inchesExpr
            else -> inputExpr
        }
        val updated = when (key) {
            "C" -> ""
            "BKSP" -> if (current.isNotEmpty()) current.dropLast(1) else ""
            "( )" -> {
                val open = current.count { it == '(' } - current.count { it == ')' }
                val prev = current.lastOrNull()
                if (open > 0 && prev != null && (prev.isDigit() || prev == ')')) "$current)" else "$current("
            }
            "\u00B1" -> {
                if (current.startsWith('\u2212')) current.drop(1)
                else if (current.isNotEmpty()) "\u2212$current"
                else "\u2212"
            }
            "." -> {
                if (current.isEmpty() || current.last() in charArrayOf('+', '\u2212', '\u00D7', '\u00F7', '(')) {
                    "${current}0."
                } else {
                    "$current."
                }
            }
            else -> "$current$key"
        }
        when {
            inLengthHeightMode && activeHeightField == 0 -> feetExpr = updated
            inLengthHeightMode -> inchesExpr = updated
            else -> inputExpr = updated
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Unit converter",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (selectedCategory == UnitCategory.LENGTH) {
                        FilterChip(
                            selected = isHeightMode,
                            onClick = {
                                isHeightMode = !isHeightMode
                                if (isHeightMode) {
                                    toUnit = cmUnit
                                    activeHeightField = 0
                                }
                            },
                            label = { Text("ft + in") }
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }

            // 8-category selector row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (category in UnitConverter.categories) {
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            if (selectedCategory != category) {
                                selectedCategory = category
                                val (defFrom, defTo) = UnitConverter.defaults(category)
                                fromUnit = defFrom
                                toUnit = defTo
                                isHeightMode = false
                                showAllUnits = false
                            }
                        },
                        label = { Text(category.label) }
                    )
                }
            }

            // From card (or ft + in height fields)
            if (inLengthHeightMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeightInputCard(
                        label = "Feet (ft)",
                        value = formatExpressionForDisplay(feetExpr, numberGrouping).ifEmpty { "0" },
                        isActive = activeHeightField == 0,
                        onClick = { activeHeightField = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    HeightInputCard(
                        label = "Inches (in)",
                        value = formatExpressionForDisplay(inchesExpr, numberGrouping).ifEmpty { "0" },
                        isActive = activeHeightField == 1,
                        onClick = { activeHeightField = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                UnitValueCard(
                    label = "From",
                    selectedUnit = fromUnit,
                    units = categoryUnits,
                    menuExpanded = fromMenuExpanded,
                    onMenuExpandedChange = { fromMenuExpanded = it },
                    onSelectUnit = { unit ->
                        fromUnit = unit
                        fromMenuExpanded = false
                    },
                    valueText = formatExpressionForDisplay(inputExpr, numberGrouping).ifEmpty { "0" },
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    isError = false
                )
            }

            // Swap button row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!inLengthHeightMode) {
                    Surface(
                        onClick = {
                            val prevFrom = fromUnit
                            fromUnit = toUnit
                            toUnit = prevFrom
                        },
                        shape = CircleShape,
                        color = colors.operatorContainer,
                        contentColor = colors.operatorContent
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CalculatorIcons.SwapVert,
                                contentDescription = "Swap units",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // To card
            UnitValueCard(
                label = "To",
                selectedUnit = toUnit,
                units = categoryUnits,
                menuExpanded = toMenuExpanded,
                onMenuExpandedChange = { toMenuExpanded = it },
                onSelectUnit = { unit ->
                    toUnit = unit
                    toMenuExpanded = false
                },
                valueText = when {
                    errorText != null -> errorText
                    !rawResultText.isNullOrEmpty() -> formatNumberForDisplay(rawResultText, numberGrouping)
                    else -> "0"
                },
                valueColor = if (errorText != null) MaterialTheme.colorScheme.error else colors.previewText,
                isError = errorText != null,
                subtitle = feetInchesPreview
            )

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showAllUnits = !showAllUnits }) {
                    Text(if (showAllUnits) "Hide all units" else "All units")
                }
                FilledTonalButton(
                    enabled = !rawResultText.isNullOrEmpty() && errorText == null,
                    onClick = {
                        rawResultText?.let { value ->
                            onSendToCalculator(value.replace('\u2212', '-'))
                        }
                    }
                ) {
                    Text("Send to Calculator")
                }
            }

            // Optional "All units in category" live table
            if (showAllUnits && allUnitRows.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(items = allUnitRows, key = { it.unit.id }) { row ->
                        val isTarget = row.unit.id == toUnit.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { toUnit = row.unit }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${row.unit.symbol} \u00B7 ${row.unit.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isTarget) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatNumberForDisplay(row.text, numberGrouping),
                                style = TextStyle(
                                    fontFamily = textConfig.displayFontFamily,
                                    fontFeatureSettings = textConfig.numberFeatureSettings,
                                    fontSize = 15.sp,
                                    fontWeight = if (isTarget) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (isTarget) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Built-in numeric/operator keypad matching user's KeyShape & theme
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in CONVERTER_PAD_ROWS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (label in row) {
                            ConverterKey(
                                label = label,
                                keyShape = keyShape,
                                isUltraLightMode = isUltraLightMode,
                                isToggleActive = label == "All" && showAllUnits,
                                onClick = { applyKey(label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeightInputCard(
    label: String,
    value: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = TextStyle(
                    fontFamily = textConfig.displayFontFamily,
                    fontFeatureSettings = textConfig.numberFeatureSettings,
                    fontSize = 24.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun UnitValueCard(
    label: String,
    selectedUnit: UnitDef,
    units: List<UnitDef>,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onSelectUnit: (UnitDef) -> Unit,
    valueText: String,
    valueColor: Color,
    isError: Boolean,
    subtitle: String? = null
) {
    val textConfig = MaterialTheme.calculatorTextConfig

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box {
                    FilterChip(
                        selected = false,
                        onClick = { onMenuExpandedChange(true) },
                        label = {
                            Text(
                                text = "${selectedUnit.symbol} \u00B7 ${selectedUnit.name}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { onMenuExpandedChange(false) },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        for (unit in units) {
                            DropdownMenuItem(
                                text = { Text("${unit.symbol} \u2014 ${unit.name}") },
                                onClick = { onSelectUnit(unit) }
                            )
                        }
                    }
                }
            }

            Text(
                text = valueText,
                color = valueColor,
                style = TextStyle(
                    fontFamily = textConfig.displayFontFamily,
                    fontFeatureSettings = textConfig.numberFeatureSettings,
                    fontSize = if (isError) 18.sp else 28.sp,
                    fontWeight = FontWeight.Normal
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )

            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ConverterKey(
    label: String,
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    isToggleActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.calculatorColors
    val textConfig = MaterialTheme.calculatorTextConfig
    val haptic = LocalHapticFeedback.current

    val isOperator = label in setOf("( )", "\u00F7", "\u00D7", "\u2212", "+", "\u00B1", "All")
    val (container, content) = when {
        label == "C" -> colors.clearContainer to colors.clearContent
        isToggleActive -> colors.clearContainer to colors.clearContent
        isOperator -> colors.operatorContainer to colors.operatorContent
        else -> colors.digitContainer to colors.digitContent
    }

    val radius = keyShape.restingRadiusDp.coerceAtMost(24).dp
    val interactionSource = remember { MutableInteractionSource() }
    val cornerRadius = if (isUltraLightMode) {
        radius
    } else {
        val pressed by interactionSource.collectIsPressedAsState()
        val animated by animateDpAsState(
            targetValue = if (pressed) keyShape.pressedRadiusDp.coerceAtMost(14).dp else radius,
            animationSpec = spring(
                dampingRatio = if (radius == 0.dp) Spring.DampingRatioNoBouncy else Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "convKeyRadius"
        )
        animated.coerceAtLeast(0.dp)
    }

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        shape = RoundedCornerShape(cornerRadius),
        color = container,
        contentColor = content,
        interactionSource = if (isUltraLightMode) null else interactionSource,
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (label == "BKSP") {
                Icon(
                    imageVector = CalculatorIcons.Backspace,
                    contentDescription = "Backspace",
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = label,
                    fontSize = if (label == "All" || label == "( )") 16.sp else 20.sp,
                    fontFamily = if (label.length == 1 && (label[0].isDigit() || label == ".")) {
                        textConfig.digitFontFamily
                    } else {
                        textConfig.keyFontFamily
                    },
                    style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                    maxLines = 1
                )
            }
        }
    }
}

private fun parseOrZero(engine: CalculatorEngine, expr: String): BigDecimal? {
    if (expr.isBlank()) return BigDecimal.ZERO
    return when (val evaluated = engine.evaluate(expr, AngleMode.DEG)) {
        is EvalResult.Success -> evaluated.value
        is EvalResult.Failure -> null
    }
}
