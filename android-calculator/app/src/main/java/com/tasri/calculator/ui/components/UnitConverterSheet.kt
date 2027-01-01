// === ui\components\UnitConverterSheet.kt ===
package com.tasri.calculator.ui.components

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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

@Composable
fun UnitConverterSheet(
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    numberGrouping: NumberGrouping,
    glassBackdrop: GlassBackdropState? = null,
    backdropDim: Float = 0.35f,
    onSendToCalculator: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val engine = remember { CalculatorEngine() }
    val colors = MaterialTheme.calculatorColors
    val configuration = LocalConfiguration.current
    val isDarkSurface = colors.displayBackground.luminance() < 0.5f
    val useGlass = glassBackdrop != null && !isUltraLightMode
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var selectedCategory by remember { mutableStateOf(UnitCategory.LENGTH) }
    val initialPair = remember { UnitConverter.defaults(UnitCategory.LENGTH) }
    var fromUnit by remember { mutableStateOf(initialPair.first) }
    var toUnit by remember { mutableStateOf(initialPair.second) }

    var inputExpr by remember { mutableStateOf("1") }
    var isHeightMode by remember { mutableStateOf(false) }
    var feetExpr by remember { mutableStateOf("5") }
    var inchesExpr by remember { mutableStateOf("7") }
    var activeHeightField by remember { mutableIntStateOf(0) }
    var showAllUnits by remember { mutableStateOf(false) }

    var fromMenuExpanded by remember { mutableStateOf(false) }
    var toMenuExpanded by remember { mutableStateOf(false) }

    val categoryUnits = remember(selectedCategory) { UnitConverter.units(selectedCategory) }
    val cmUnit = remember {
        UnitConverter.find("length.cm") ?: UnitConverter.defaults(UnitCategory.LENGTH).first
    }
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

    val feetInchesPreview = remember(selectedCategory, inLengthHeightMode, fromUnit, inputExpr) {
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

    val safeDim = backdropDim.coerceIn(0f, 0.9f)
    val tintOverlayColor = if (isDarkSurface) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(
            alpha = (safeDim * 0.35f + 0.56f).coerceIn(0.56f, 0.84f)
        )
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(
            alpha = (safeDim * 0.22f + 0.68f).coerceIn(0.68f, 0.88f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Seamless full-screen backdrop
        if (useGlass && glassBackdrop != null) {
            Image(
                bitmap = glassBackdrop.frostedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isDarkSurface) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.36f))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tintOverlayColor)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            val isNarrow = maxWidth < 360.dp
            val isShortOrFloating = !isLandscape && (maxHeight < 700.dp || maxWidth < 360.dp)

            val outerHorizontalPad = if (isShortOrFloating) 10.dp else 14.dp
        val outerVerticalGap = if (isLandscape || isShortOrFloating) 5.dp else 8.dp
        val keypadGap = if (isLandscape || isShortOrFloating) 5.dp else 8.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                
                .padding(horizontal = outerHorizontalPad)
                .padding(top = if (isShortOrFloating) 4.dp else 6.dp, bottom = if (isShortOrFloating) 6.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(outerVerticalGap)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = CalculatorIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Unit converter",
                        style = if (isShortOrFloating) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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

            val cardsAndActions: @Composable (Boolean) -> Unit = { compact ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (inLengthHeightMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeightInputCard(
                                label = "Feet (ft)",
                                value = formatExpressionForDisplay(feetExpr, numberGrouping).ifEmpty { "0" },
                                isActive = activeHeightField == 0,
                                useGlass = useGlass,
                                isDarkSurface = isDarkSurface,
                                compact = compact,
                                onClick = { activeHeightField = 0 },
                                modifier = Modifier.weight(1f)
                            )
                            HeightInputCard(
                                label = "Inches (in)",
                                value = formatExpressionForDisplay(inchesExpr, numberGrouping).ifEmpty { "0" },
                                isActive = activeHeightField == 1,
                                useGlass = useGlass,
                                isDarkSurface = isDarkSurface,
                                compact = compact,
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
                            isError = false,
                            useGlass = useGlass,
                            isDarkSurface = isDarkSurface,
                            compact = compact
                        )
                    }

                    if (!inLengthHeightMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val swapColor = if (useGlass && glassBackdrop != null) {
                                colors.operatorContainer.copy(
                                    alpha = (glassBackdrop.glassOpacity + 0.18f).coerceAtMost(0.92f)
                                )
                            } else {
                                colors.operatorContainer
                            }
                            CompositionLocalProvider(
                                LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                            ) {
                                Surface(
                                    onClick = {
                                        val prevFrom = fromUnit
                                        fromUnit = toUnit
                                        toUnit = prevFrom
                                    },
                                    shape = CircleShape,
                                    color = swapColor,
                                    contentColor = colors.operatorContent,
                                    modifier = if (useGlass) {
                                        Modifier.border(
                                            width = 0.85.dp,
                                            brush = Brush.linearGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.40f),
                                                    Color.White.copy(alpha = 0.08f)
                                                )
                                            ),
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier.size(if (compact) 30.dp else 36.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = CalculatorIcons.SwapVert,
                                            contentDescription = "Swap units",
                                            modifier = Modifier.size(if (compact) 17.dp else 20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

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
                        useGlass = useGlass,
                        isDarkSurface = isDarkSurface,
                        compact = compact,
                        subtitle = feetInchesPreview
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showAllUnits = !showAllUnits }) {
                            Text(
                                text = if (showAllUnits) "Back to keypad" else "All units",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            enabled = !rawResultText.isNullOrEmpty() && errorText == null,
                            onClick = {
                                rawResultText?.let { value ->
                                    onSendToCalculator(value.replace('\u2212', '-'))
                                }
                            }
                        ) {
                            Text(
                                text = if (isNarrow) "Send" else "Send to Calculator",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            val keypadOrAllUnits: @Composable (Modifier) -> Unit = { paneModifier ->
                if (showAllUnits) {
                    AllUnitsTable(
                        rows = allUnitRows,
                        toUnit = toUnit,
                        errorText = errorText,
                        numberGrouping = numberGrouping,
                        useGlass = useGlass,
                        isDarkSurface = isDarkSurface,
                        onSelectUnit = { unit -> toUnit = unit },
                        onBackToKeypad = { showAllUnits = false },
                        modifier = paneModifier
                    )
                } else {
                    CompositionLocalProvider(
                        LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                    ) {
                        Column(
                            modifier = paneModifier,
                            verticalArrangement = Arrangement.spacedBy(keypadGap)
                        ) {
                            for (row in CONVERTER_PAD_ROWS) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(keypadGap)
                                ) {
                                    for (label in row) {
                                        ConverterKey(
                                            label = label,
                                            keyShape = keyShape,
                                            isUltraLightMode = isUltraLightMode,
                                            isToggleActive = label == "All" && showAllUnits,
                                            glassOpacity = if (useGlass) glassBackdrop.glassOpacity else null,
                                            compact = isLandscape || isShortOrFloating,
                                            isNarrow = isNarrow,
                                            onClick = { applyKey(label) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when {
                isLandscape -> {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center
                        ) {
                            cardsAndActions(true)
                        }
                        keypadOrAllUnits(
                            Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                        )
                    }
                }

                isShortOrFloating -> {
                    // Guarantee 5-row keypad stays >= 40dp/row (min 230dp when space allows) while cards scroll above.
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val guaranteedKeypadHeight = maxOf(230.dp, maxHeight * 0.56f)
                            .coerceAtMost(maxHeight * 0.72f)

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(outerVerticalGap)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                cardsAndActions(true)
                            }
                            keypadOrAllUnits(
                                Modifier
                                    .fillMaxWidth()
                                    .height(guaranteedKeypadHeight)
                            )
                        }
                    }
                }

                else -> {
                    cardsAndActions(false)
                    keypadOrAllUnits(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 250.dp)
                            .fillMaxWidth()
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun AllUnitsTable(
    rows: List<UnitConversionRow>,
    toUnit: UnitDef,
    errorText: String?,
    numberGrouping: NumberGrouping,
    useGlass: Boolean,
    isDarkSurface: Boolean,
    onSelectUnit: (UnitDef) -> Unit,
    onBackToKeypad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val cardColor = if (useGlass) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkSurface) 0.46f else 0.66f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        modifier = modifier.then(
            if (useGlass) {
                Modifier.border(
                    width = 0.85.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    ),
                    shape = RoundedCornerShape(18.dp)
                )
            } else {
                Modifier
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "All units",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onBackToKeypad) {
                    Text("Back to keypad")
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (useGlass) 0.55f else 1f)
            )
            if (rows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = errorText ?: "Enter a value to convert",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (errorText != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(items = rows, key = { it.unit.id }) { row ->
                        val isTarget = row.unit.id == toUnit.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isTarget) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(
                                            alpha = if (useGlass) 0.55f else 0.7f
                                        )
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable { onSelectUnit(row.unit) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${row.unit.symbol} \u00B7 ${row.unit.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isTarget) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatNumberForDisplay(row.text, numberGrouping),
                                style = TextStyle(
                                    fontFamily = textConfig.displayFontFamily,
                                    fontFeatureSettings = textConfig.numberFeatureSettings,
                                    fontSize = 16.sp,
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
        }
    }
}

@Composable
private fun HeightInputCard(
    label: String,
    value: String,
    isActive: Boolean,
    useGlass: Boolean,
    isDarkSurface: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val cardColor = if (useGlass) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkSurface) 0.46f else 0.66f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderModifier = when {
        isActive -> Modifier.border(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(16.dp)
        )
        useGlass -> Modifier.border(
            width = 0.85.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.38f),
                    Color.White.copy(alpha = 0.08f)
                )
            ),
            shape = RoundedCornerShape(16.dp)
        )
        else -> Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            shape = RoundedCornerShape(16.dp)
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .then(borderModifier)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 12.dp,
                vertical = if (compact) 7.dp else 10.dp
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = value,
                style = TextStyle(
                    fontFamily = textConfig.displayFontFamily,
                    fontFeatureSettings = textConfig.numberFeatureSettings,
                    fontSize = if (compact) 20.sp else 24.sp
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
    useGlass: Boolean,
    isDarkSurface: Boolean,
    compact: Boolean,
    subtitle: String? = null
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val cardColor = if (useGlass) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkSurface) 0.46f else 0.66f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (useGlass) {
                    Modifier.border(
                        width = 0.85.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.36f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(18.dp)
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 14.dp,
                    vertical = if (compact) 6.dp else 10.dp
                ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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

                Spacer(modifier = Modifier.width(8.dp))

                Box(modifier = Modifier.weight(1f, fill = false)) {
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
                    fontSize = when {
                        isError -> 16.sp
                        compact -> 21.sp
                        else -> 28.sp
                    },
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
    glassOpacity: Float?,
    compact: Boolean,
    isNarrow: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.calculatorColors
    val textConfig = MaterialTheme.calculatorTextConfig
    val haptic = LocalHapticFeedback.current

    val isOperator = label in setOf("( )", "\u00F7", "\u00D7", "\u2212", "+", "\u00B1", "All")
    val (baseContainer, content) = when {
        label == "C" -> colors.clearContainer to colors.clearContent
        isToggleActive -> colors.clearContainer to colors.clearContent
        isOperator -> colors.operatorContainer to colors.operatorContent
        else -> colors.digitContainer to colors.digitContent
    }

    val useGlass = glassOpacity != null && !isUltraLightMode
    val container = if (useGlass && glassOpacity != null) {
        val alpha = when {
            label == "C" || isToggleActive -> (glassOpacity + 0.42f).coerceAtMost(0.95f)
            isOperator -> (glassOpacity + 0.14f).coerceAtMost(0.92f)
            else -> (glassOpacity + 0.08f).coerceAtMost(0.88f)
        }
        baseContainer.copy(alpha = alpha)
    } else {
        baseContainer
    }

    val keyContent: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            if (label == "BKSP") {
                Icon(
                    imageVector = CalculatorIcons.Backspace,
                    contentDescription = "Backspace",
                    modifier = Modifier.size(if (compact || isNarrow) 18.dp else 22.dp)
                )
            } else {
                Text(
                    text = label,
                    fontSize = when {
                        label == "All" || label == "( )" -> if (compact || isNarrow) 13.sp else 16.sp
                        isNarrow -> 16.sp
                        compact -> 18.sp
                        else -> 20.sp
                    },
                    fontFamily = if (label.length == 1 && (label[0].isDigit() || label == ".")) {
                        textConfig.digitFontFamily
                    } else {
                        textConfig.keyFontFamily
                    },
                    style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }

    val restingRadius = keyShape.restingRadiusDp.coerceAtMost(if (compact) 18 else 24).dp
    if (isUltraLightMode) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
            shape = RoundedCornerShape(restingRadius),
            color = container,
            contentColor = content,
            modifier = modifier,
            content = keyContent
        )
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val animatedRadius by animateDpAsState(
            targetValue = if (pressed) keyShape.pressedRadiusDp.coerceAtMost(14).dp else restingRadius,
            animationSpec = spring(
                dampingRatio = if (restingRadius == 0.dp) Spring.DampingRatioNoBouncy else Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "convKeyRadius"
        )
        val safeShape = RoundedCornerShape(animatedRadius.coerceAtLeast(0.dp))

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
            shape = safeShape,
            color = container,
            contentColor = content,
            interactionSource = interactionSource,
            modifier = modifier.then(
                if (useGlass) {
                    Modifier.border(
                        width = 0.85.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.38f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = safeShape
                    )
                } else {
                    Modifier
                }
            ),
            content = keyContent
        )
    }
}

private fun parseOrZero(engine: CalculatorEngine, expr: String): BigDecimal? {
    if (expr.isBlank()) return BigDecimal.ZERO
    return when (val evaluated = engine.evaluate(expr, AngleMode.DEG)) {
        is EvalResult.Success -> evaluated.value
        is EvalResult.Failure -> null
    }
}
