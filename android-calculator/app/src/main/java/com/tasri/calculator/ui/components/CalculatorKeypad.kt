// === ui\components\CalculatorKeypad.kt ===
package com.tasri.calculator.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasri.calculator.AngleMode
import com.tasri.calculator.CalculatorAction
import com.tasri.calculator.CalculatorUiState
import com.tasri.calculator.KeyShape
import com.tasri.calculator.KeypadLayout
import com.tasri.calculator.ui.theme.calculatorColors
import com.tasri.calculator.ui.theme.calculatorTextConfig
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class GlassBackdropState(
    val frostedBitmap: ImageBitmap,
    val rootOrigin: Offset,
    val rootSize: IntSize,
    val glassOpacity: Float
)

private enum class KeyStyle {
    DIGIT,
    OPERATOR,
    SCIENTIFIC,
    CLEAR,
    EQUALS,
    SCIENTIFIC_ACTIVE
}

private data class CalcKeySpec(
    val id: String,
    val label: String,
    val style: KeyStyle,
    val contentDescription: String = label,
    val icon: ImageVector? = null,
    val onClick: (CalculatorUiState) -> CalculatorAction
)

private fun smartParenthesisToken(expression: String, cursorPosition: Int): String {
    val cursor = cursorPosition.coerceIn(0, expression.length)
    val before = expression.substring(0, cursor)
    val open = before.count { it == '(' } - before.count { it == ')' }
    val prev = before.lastOrNull()
    val isPrevOperator = prev != null && prev in charArrayOf('+', '\u2212', '\u00D7', '\u00F7', '^')
    return if (open > 0 && prev != null && prev != '(' && !isPrevOperator) ")" else "("
}

private fun keySpecForId(id: String): CalcKeySpec = when (id) {
    "AC" -> CalcKeySpec(id, "AC", KeyStyle.CLEAR, "All clear") { CalculatorAction.ClearAll }
    "()" -> CalcKeySpec(id, "( )", KeyStyle.OPERATOR, "Parentheses") { state ->
        CalculatorAction.InputToken(smartParenthesisToken(state.expression, state.cursorPosition))
    }
    "%" -> CalcKeySpec(id, "%", KeyStyle.OPERATOR, "Percent") { CalculatorAction.InputToken("%") }
    "\u00F7" -> CalcKeySpec(id, "\u00F7", KeyStyle.OPERATOR, "Divide") { CalculatorAction.InputToken("\u00F7") }
    "\u00D7" -> CalcKeySpec(id, "\u00D7", KeyStyle.OPERATOR, "Multiply") { CalculatorAction.InputToken("\u00D7") }
    "\u2212" -> CalcKeySpec(id, "\u2212", KeyStyle.OPERATOR, "Minus") { CalculatorAction.InputToken("\u2212") }
    "+" -> CalcKeySpec(id, "+", KeyStyle.OPERATOR, "Plus") { CalculatorAction.InputToken("+") }
    "." -> CalcKeySpec(id, ".", KeyStyle.DIGIT, "Decimal point") { CalculatorAction.InputToken(".") }
    "BKSP" -> CalcKeySpec(
        id = id,
        label = "",
        style = KeyStyle.DIGIT,
        contentDescription = "Backspace",
        icon = CalculatorIcons.Backspace
    ) { CalculatorAction.Backspace }
    "=" -> CalcKeySpec(id, "=", KeyStyle.EQUALS, "Equals") { CalculatorAction.Evaluate }
    else -> CalcKeySpec(id, id, KeyStyle.DIGIT, id) { CalculatorAction.InputToken(id) }
}

private fun scientificRows(state: CalculatorUiState): List<List<CalcKeySpec>> {
    val inv = state.isInverse
    val angleLabel = if (state.angleMode == AngleMode.DEG) "Deg" else "Rad"

    return listOf(
        listOf(
            if (inv) {
                CalcKeySpec("sq", "x\u00B2", KeyStyle.SCIENTIFIC, "Square") {
                    CalculatorAction.InputToken("^2")
                }
            } else {
                CalcKeySpec("sqrt", "\u221A", KeyStyle.SCIENTIFIC, "Square root") {
                    CalculatorAction.InputToken("\u221A(")
                }
            },
            CalcKeySpec("pi", "\u03C0", KeyStyle.SCIENTIFIC, "Pi") {
                CalculatorAction.InputToken("\u03C0")
            },
            CalcKeySpec("pow", "^", KeyStyle.SCIENTIFIC, "Power") {
                CalculatorAction.InputToken("^")
            },
            CalcKeySpec("fact", "!", KeyStyle.SCIENTIFIC, "Factorial") {
                CalculatorAction.InputToken("!")
            }
        ),
        listOf(
            CalcKeySpec("angle", angleLabel, KeyStyle.SCIENTIFIC, "Toggle angle mode") {
                CalculatorAction.ToggleAngleMode
            },
            if (inv) {
                CalcKeySpec("asin", "sin\u207B\u00B9", KeyStyle.SCIENTIFIC, "Arcsine") {
                    CalculatorAction.InputToken("asin(")
                }
            } else {
                CalcKeySpec("sin", "sin", KeyStyle.SCIENTIFIC, "Sine") {
                    CalculatorAction.InputToken("sin(")
                }
            },
            if (inv) {
                CalcKeySpec("acos", "cos\u207B\u00B9", KeyStyle.SCIENTIFIC, "Arccosine") {
                    CalculatorAction.InputToken("acos(")
                }
            } else {
                CalcKeySpec("cos", "cos", KeyStyle.SCIENTIFIC, "Cosine") {
                    CalculatorAction.InputToken("cos(")
                }
            },
            if (inv) {
                CalcKeySpec("atan", "tan\u207B\u00B9", KeyStyle.SCIENTIFIC, "Arctangent") {
                    CalculatorAction.InputToken("atan(")
                }
            } else {
                CalcKeySpec("tan", "tan", KeyStyle.SCIENTIFIC, "Tangent") {
                    CalculatorAction.InputToken("tan(")
                }
            }
        ),
        listOf(
            CalcKeySpec(
                id = "inv",
                label = "Inv",
                style = if (inv) KeyStyle.SCIENTIFIC_ACTIVE else KeyStyle.SCIENTIFIC,
                contentDescription = "Toggle inverse functions"
            ) {
                CalculatorAction.ToggleInverse
            },
            CalcKeySpec("e", "e", KeyStyle.SCIENTIFIC, "Euler's number") {
                CalculatorAction.InputToken("e")
            },
            if (inv) {
                CalcKeySpec("exp", "e\u02E3", KeyStyle.SCIENTIFIC, "Exponential") {
                    CalculatorAction.InputToken("e^(")
                }
            } else {
                CalcKeySpec("ln", "ln", KeyStyle.SCIENTIFIC, "Natural logarithm") {
                    CalculatorAction.InputToken("ln(")
                }
            },
            if (inv) {
                CalcKeySpec("pow10", "10\u02E3", KeyStyle.SCIENTIFIC, "Ten to the power") {
                    CalculatorAction.InputToken("10^(")
                }
            } else {
                CalcKeySpec("log", "log", KeyStyle.SCIENTIFIC, "Logarithm base 10") {
                    CalculatorAction.InputToken("log(")
                }
            }
        )
    )
}

@Composable
fun PortraitKeypad(
    state: CalculatorUiState,
    keyOrder: List<String>,
    keyShape: KeyShape,
    isWidePortrait: Boolean,
    isUltraLightMode: Boolean,
    isStockGoogle: Boolean = false,
    isHistoryOpen: Boolean = false,
    isNarrowFloating: Boolean = false,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val expanded = state.isScientificExpanded
    val sciRows = remember(state.isInverse, state.angleMode) { scientificRows(state) }
    val basicRows = remember(keyOrder) {
        KeypadLayout.sanitize(keyOrder).map(::keySpecForId).chunked(KeypadLayout.COLUMNS)
    }

    val isStockGoogleCompactPortrait =
        isStockGoogle && !isWidePortrait && !expanded && !isHistoryOpen

    // For non-Stock-Google presets in CIRCLE shape, enforce true 1:1 round circles (never ovals).
    // Stock Google 1:1 keeps full edge-to-edge plump pill-circles matching Real Google Calculator.
    val useTrueCircles =
        !isStockGoogle && !isWidePortrait && !expanded && !isHistoryOpen && keyShape == KeyShape.CIRCLE

    val colGap = when {
        isNarrowFloating -> 4.dp
        isWidePortrait -> 10.dp
        isStockGoogleCompactPortrait -> 5.dp
        useTrueCircles -> 6.dp
        keyShape == KeyShape.CIRCLE -> 8.dp
        else -> 6.dp
    }
    val rowGap = when {
        isNarrowFloating -> 4.dp
        expanded -> 6.dp
        isWidePortrait -> 10.dp
        isStockGoogleCompactPortrait -> 5.dp
        useTrueCircles -> 6.dp
        keyShape == KeyShape.CIRCLE -> 8.dp
        else -> 6.dp
    }

    val minTouchSize = if (isNarrowFloating) Dp.Unspecified else LocalMinimumInteractiveComponentSize.current

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides minTouchSize) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(rowGap)
        ) {
            ScientificTogglePill(
                expanded = expanded,
                isUltraLightMode = isUltraLightMode,
                isNarrowFloating = isNarrowFloating,
                onToggle = { onAction(CalculatorAction.ToggleScientific) },
                modifier = Modifier.padding(start = if (isNarrowFloating) 2.dp else 6.dp)
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val sciTargetHeight = (maxHeight * 0.35f)
                    .coerceAtLeast(if (isNarrowFloating) 92.dp else 112.dp)
                    .coerceAtMost(maxHeight * 0.42f)

                Column(modifier = Modifier.fillMaxSize()) {
                    if (isUltraLightMode) {
                        if (expanded) {
                            ScientificRowsGrid(
                                sciRows = sciRows,
                                state = state,
                                keyShape = keyShape,
                                isWidePortrait = isWidePortrait,
                                isUltraLightMode = true,
                                isNarrowFloating = isNarrowFloating,
                                glassBackdrop = null,
                                colGap = colGap,
                                rowGap = rowGap,
                                onAction = onAction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = rowGap)
                                    .height(sciTargetHeight)
                            )
                        }
                    } else {
                        AnimatedVisibility(
                            visible = expanded,
                            enter = expandVertically(
                                expandFrom = Alignment.Top,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeIn(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                            exit = shrinkVertically(
                                shrinkTowards = Alignment.Top,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeOut(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ScientificRowsGrid(
                                sciRows = sciRows,
                                state = state,
                                keyShape = keyShape,
                                isWidePortrait = isWidePortrait,
                                isUltraLightMode = false,
                                isNarrowFloating = isNarrowFloating,
                                glassBackdrop = glassBackdrop,
                                colGap = colGap,
                                rowGap = rowGap,
                                onAction = onAction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = rowGap)
                                    .height(sciTargetHeight)
                            )
                        }
                    }

                    if (useTrueCircles) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            val cellWidth = (maxWidth - colGap * (KeypadLayout.COLUMNS - 1)) / KeypadLayout.COLUMNS
                            val cellHeight = (maxHeight - rowGap * (KeypadLayout.ROWS - 1)) / KeypadLayout.ROWS
                            val fitsFullWidthCircles = cellHeight >= cellWidth * 0.92f
                            if (fitsFullWidthCircles) {
                                val minDiameter = if (isNarrowFloating) 32.dp else 36.dp
                                val diameter = minOf(cellWidth, cellHeight).coerceAtLeast(minDiameter)
                                val gridWidth = diameter * KeypadLayout.COLUMNS + colGap * (KeypadLayout.COLUMNS - 1)

                                Column(
                                    modifier = Modifier.width(gridWidth),
                                    verticalArrangement = Arrangement.spacedBy(rowGap)
                                ) {
                                    for (row in basicRows) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(colGap)
                                        ) {
                                            for (spec in row) {
                                                ExpressiveCalcKey(
                                                    spec = spec,
                                                    state = state,
                                                    keyShape = keyShape,
                                                    isUltraLightMode = isUltraLightMode,
                                                    glassBackdrop = glassBackdrop,
                                                    onAction = onAction,
                                                    fontSize = basicKeyFontSize(
                                                        id = spec.id,
                                                        expanded = false,
                                                        isWidePortrait = isWidePortrait,
                                                        isNarrowFloating = isNarrowFloating
                                                    ),
                                                    iconSize = if (isNarrowFloating) 20.dp else 28.dp,
                                                    modifier = Modifier.size(diameter)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(rowGap)
                                ) {
                                    for (row in basicRows) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(colGap)
                                        ) {
                                            for (spec in row) {
                                                ExpressiveCalcKey(
                                                    spec = spec,
                                                    state = state,
                                                    keyShape = keyShape,
                                                    isUltraLightMode = isUltraLightMode,
                                                    glassBackdrop = glassBackdrop,
                                                    onAction = onAction,
                                                    fontSize = basicKeyFontSize(
                                                        id = spec.id,
                                                        expanded = false,
                                                        isWidePortrait = isWidePortrait,
                                                        isNarrowFloating = isNarrowFloating
                                                    ),
                                                    iconSize = if (isNarrowFloating) 20.dp else 28.dp,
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
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(rowGap)
                        ) {
                            for (row in basicRows) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(colGap)
                                ) {
                                    for (spec in row) {
                                        ExpressiveCalcKey(
                                            spec = spec,
                                            state = state,
                                            keyShape = keyShape,
                                            isUltraLightMode = isUltraLightMode,
                                            glassBackdrop = glassBackdrop,
                                            onAction = onAction,
                                            fontSize = basicKeyFontSize(
                                                id = spec.id,
                                                expanded = expanded,
                                                isWidePortrait = isWidePortrait,
                                                isNarrowFloating = isNarrowFloating
                                            ),
                                            iconSize = when {
                                                isNarrowFloating && expanded -> 18.dp
                                                isNarrowFloating -> 20.dp
                                                isWidePortrait && !expanded -> 32.dp
                                                expanded -> 24.dp
                                                else -> 28.dp
                                            },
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
        }
    }
}

private fun basicKeyFontSize(
    id: String,
    expanded: Boolean,
    isWidePortrait: Boolean,
    isNarrowFloating: Boolean
): TextUnit {
    val isUtility = id == "AC" || id == "()" || id == "%"
    return when {
        isNarrowFloating && expanded -> if (isUtility) 17.sp else 19.sp
        isNarrowFloating -> if (isUtility) 20.sp else 24.sp
        isWidePortrait && !expanded -> if (isUtility) 32.sp else 42.sp
        isWidePortrait && expanded -> if (isUtility) 25.sp else 30.sp
        !expanded -> if (isUtility) 29.sp else 37.sp
        else -> if (isUtility) 22.sp else 26.sp
    }
}

@Composable
private fun ScientificRowsGrid(
    sciRows: List<List<CalcKeySpec>>,
    state: CalculatorUiState,
    keyShape: KeyShape,
    isWidePortrait: Boolean,
    isUltraLightMode: Boolean,
    isNarrowFloating: Boolean,
    glassBackdrop: GlassBackdropState?,
    colGap: Dp,
    rowGap: Dp,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (isNarrowFloating) 4.dp else rowGap)
    ) {
        for (row in sciRows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(colGap)
            ) {
                for (spec in row) {
                    ExpressiveCalcKey(
                        spec = spec,
                        state = state,
                        keyShape = keyShape,
                        isUltraLightMode = isUltraLightMode,
                        glassBackdrop = glassBackdrop,
                        onAction = onAction,
                        fontSize = when {
                            isNarrowFloating -> 14.sp
                            isWidePortrait -> 21.sp
                            else -> 18.sp
                        },
                        iconSize = if (isNarrowFloating) 18.dp else 22.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
fun CompactLandscapeKeypad(
    state: CalculatorUiState,
    keyOrder: List<String>,
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    isNarrowFloating: Boolean = false,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    // Allow weighted rows to shrink below M3's 48dp touch floor so vertical gaps never collapse to 0dp in landscape.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        DualPaneKeypad(
            state = state,
            keyOrder = keyOrder,
            keyShape = keyShape,
            isUltraLightMode = isUltraLightMode,
            glassBackdrop = glassBackdrop,
            onAction = onAction,
            sciWeight = 0.43f,
            basicWeight = 0.57f,
            sciFontSize = if (isNarrowFloating) 14.sp else 15.sp,
            basicFontSize = if (isNarrowFloating) 20.sp else 21.sp,
            iconSize = if (isNarrowFloating) 20.dp else 22.dp,
            gap = if (isNarrowFloating) 4.dp else 6.dp,
            modifier = modifier
        )
    }
}

@Composable
fun TabletDualKeypad(
    state: CalculatorUiState,
    keyOrder: List<String>,
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    isNarrowFloating: Boolean = false,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val minTouchSize = if (isNarrowFloating) Dp.Unspecified else LocalMinimumInteractiveComponentSize.current
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides minTouchSize) {
        DualPaneKeypad(
            state = state,
            keyOrder = keyOrder,
            keyShape = keyShape,
            isUltraLightMode = isUltraLightMode,
            glassBackdrop = glassBackdrop,
            onAction = onAction,
            sciWeight = 0.42f,
            basicWeight = 0.58f,
            sciFontSize = if (isNarrowFloating) 14.sp else 22.sp,
            basicFontSize = if (isNarrowFloating) 20.sp else 32.sp,
            iconSize = if (isNarrowFloating) 20.dp else 28.dp,
            gap = if (isNarrowFloating) 4.dp else 12.dp,
            modifier = modifier
        )
    }
}

@Composable
private fun DualPaneKeypad(
    state: CalculatorUiState,
    keyOrder: List<String>,
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    sciWeight: Float,
    basicWeight: Float,
    sciFontSize: TextUnit,
    basicFontSize: TextUnit,
    iconSize: Dp,
    gap: Dp,
    modifier: Modifier = Modifier
) {
    val sciRows = remember(state.isInverse, state.angleMode) { scientificRows(state) }
    val basicRows = remember(keyOrder) {
        KeypadLayout.sanitize(keyOrder).map(::keySpecForId).chunked(KeypadLayout.COLUMNS)
    }

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(gap * 1.5f)
    ) {
        Column(
            modifier = Modifier
                .weight(sciWeight)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            for (row in sciRows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    for (spec in row) {
                        ExpressiveCalcKey(
                            spec = spec,
                            state = state,
                            keyShape = keyShape,
                            isUltraLightMode = isUltraLightMode,
                            glassBackdrop = glassBackdrop,
                            onAction = onAction,
                            fontSize = sciFontSize,
                            iconSize = iconSize,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(basicWeight)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            for (row in basicRows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    for (spec in row) {
                        val isUtility = spec.id == "AC" || spec.id == "()" || spec.id == "%"
                        ExpressiveCalcKey(
                            spec = spec,
                            state = state,
                            keyShape = keyShape,
                            isUltraLightMode = isUltraLightMode,
                            glassBackdrop = glassBackdrop,
                            onAction = onAction,
                            fontSize = if (isUtility) basicFontSize * 0.82f else basicFontSize,
                            iconSize = iconSize,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScientificTogglePill(
    expanded: Boolean,
    isUltraLightMode: Boolean,
    isNarrowFloating: Boolean = false,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.calculatorColors
    val containerColor = if (expanded) colors.digitContainer else Color.Transparent
    val contentColor = if (expanded) colors.digitContent else MaterialTheme.colorScheme.onSurfaceVariant
    val pillSize = if (isNarrowFloating) 26.dp else 32.dp
    val iconSize = if (isNarrowFloating) 16.dp else 20.dp

    val toggleContent: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (expanded) CalculatorIcons.UnfoldLess else CalculatorIcons.UnfoldMore,
                contentDescription = if (expanded) "Hide scientific functions" else "Show scientific functions",
                modifier = Modifier.size(iconSize)
            )
        }
    }

    if (isUltraLightMode) {
        Surface(
            onClick = onToggle,
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            modifier = modifier.size(pillSize),
            content = toggleContent
        )
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed) 0.90f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "toggleScale"
        )

        Surface(
            onClick = onToggle,
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            interactionSource = interactionSource,
            modifier = modifier
                .size(pillSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            content = toggleContent
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveCalcKey(
    spec: CalcKeySpec,
    state: CalculatorUiState,
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    fontSize: TextUnit,
    iconSize: Dp,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.calculatorColors
    val textConfig = MaterialTheme.calculatorTextConfig
    val haptic = LocalHapticFeedback.current

    val (containerColor, contentColor) = when (spec.style) {
        KeyStyle.DIGIT -> colors.digitContainer to colors.digitContent
        KeyStyle.OPERATOR -> colors.operatorContainer to colors.operatorContent
        KeyStyle.SCIENTIFIC -> colors.scientificContainer to colors.scientificContent
        KeyStyle.SCIENTIFIC_ACTIVE -> colors.clearContainer to colors.clearContent
        KeyStyle.CLEAR -> colors.clearContainer to colors.clearContent
        KeyStyle.EQUALS -> colors.equalsContainer to colors.equalsContent
    }

    val keyFontFamily = if (spec.style == KeyStyle.DIGIT) {
        textConfig.digitFontFamily
    } else {
        textConfig.keyFontFamily
    }

    val keyContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (spec.icon != null) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize)
                )
            } else {
                Text(
                    text = spec.label,
                    fontSize = fontSize,
                    fontFamily = keyFontFamily,
                    fontWeight = FontWeight.Normal,
                    style = TextStyle(fontFeatureSettings = textConfig.numberFeatureSettings),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }

    if (isUltraLightMode) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onAction(spec.onClick(state))
            },
            shape = RoundedCornerShape(keyShape.restingRadiusDp.dp),
            color = containerColor,
            contentColor = contentColor,
            modifier = modifier.semantics { contentDescription = spec.contentDescription },
            content = keyContent
        )
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        var keyTopLeft by remember { mutableStateOf(Offset.Zero) }

        val targetCorner = if (isPressed) {
            keyShape.pressedRadiusDp.dp
        } else {
            keyShape.restingRadiusDp.dp
        }

        val cornerRadius by animateDpAsState(
            targetValue = targetCorner,
            animationSpec = spring(
                dampingRatio = if (targetCorner == 0.dp) Spring.DampingRatioNoBouncy else Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "keyCornerMorph"
        )

        val scale by animateFloatAsState(
            targetValue = if (isPressed) 0.94f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "keyPressScale"
        )

        val safeCornerRadius = cornerRadius.coerceAtLeast(0.dp)
        val keyShapeInstance = RoundedCornerShape(safeCornerRadius)
        val useGlass = glassBackdrop != null
        val surfaceColor = if (useGlass) Color.Transparent else containerColor

        val glassModifier = if (useGlass && glassBackdrop != null) {
            val opacity = glassBackdrop.glassOpacity.coerceIn(0f, 1f)
            val tintAlpha = when (spec.style) {
                KeyStyle.DIGIT -> opacity
                KeyStyle.OPERATOR, KeyStyle.SCIENTIFIC -> (opacity + 0.12f).coerceAtMost(1f)
                KeyStyle.SCIENTIFIC_ACTIVE -> (opacity + 0.30f).coerceAtMost(1f)
                KeyStyle.CLEAR, KeyStyle.EQUALS -> (opacity + 0.42f).coerceAtMost(1f)
            }
            val tintColor = containerColor.copy(alpha = tintAlpha)

            Modifier
                .onGloballyPositioned { coords ->
                    keyTopLeft = coords.positionInRoot()
                }
                .drawWithCache {
                    val outline = keyShapeInstance.createOutline(size, layoutDirection, this)
                    val cachedPath = Path().apply { addOutline(outline) }

                    val maxRadiusPx = minOf(size.width, size.height) / 2f
                    val clampedRadiusPx = safeCornerRadius.toPx().coerceIn(0f, maxRadiusPx)
                    val strokePx = 0.85.dp.toPx()
                    val inset = strokePx / 2f
                    val rimRadius = (clampedRadiusPx - inset).coerceAtLeast(0f)
                    val rimSize = Size(
                        (size.width - strokePx).coerceAtLeast(0f),
                        (size.height - strokePx).coerceAtLeast(0f)
                    )
                    val rimBrush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.08f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )

                    val bw = glassBackdrop.frostedBitmap.width.toFloat()
                    val bh = glassBackdrop.frostedBitmap.height.toFloat()
                    val rw = glassBackdrop.rootSize.width.toFloat()
                    val rh = glassBackdrop.rootSize.height.toFloat()
                    val hasValidSizes = bw > 0f && bh > 0f && rw > 0f && rh > 0f
                    val cropScale = if (hasValidSizes) max(rw / bw, rh / bh) else 1f
                    val dstW = bw * cropScale
                    val dstH = bh * cropScale
                    val dstSize = IntSize(dstW.roundToInt(), dstH.roundToInt())
                    val cropOffsetX = (rw - dstW) / 2f
                    val cropOffsetY = (rh - dstH) / 2f

                    onDrawWithContent {
                        clipPath(cachedPath) {
                            if (hasValidSizes) {
                                val relX = keyTopLeft.x - glassBackdrop.rootOrigin.x
                                val relY = keyTopLeft.y - glassBackdrop.rootOrigin.y
                                drawImage(
                                    image = glassBackdrop.frostedBitmap,
                                    dstOffset = IntOffset(
                                        (cropOffsetX - relX).roundToInt(),
                                        (cropOffsetY - relY).roundToInt()
                                    ),
                                    dstSize = dstSize,
                                    filterQuality = FilterQuality.Low
                                )
                            }
                            drawRect(color = tintColor)
                        }

                        drawRoundRect(
                            brush = rimBrush,
                            topLeft = Offset(inset, inset),
                            size = rimSize,
                            cornerRadius = CornerRadius(rimRadius, rimRadius),
                            style = Stroke(width = strokePx)
                        )

                        drawContent()
                    }
                }
        } else {
            Modifier
        }

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onAction(spec.onClick(state))
            },
            shape = keyShapeInstance,
            color = surfaceColor,
            contentColor = contentColor,
            interactionSource = interactionSource,
            modifier = modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .then(glassModifier)
                .semantics { contentDescription = spec.contentDescription },
            content = keyContent
        )
    }
}
