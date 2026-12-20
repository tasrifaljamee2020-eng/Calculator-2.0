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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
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

private fun scientificRows(state: CalculatorUiState): List<List<CalcKeySpec>> {
    val inv = state.isInverse
    val angleLabel = if (state.angleMode == AngleMode.DEG) "Deg" else "Rad"

    return listOf(
        listOf(
            if (inv) {
                CalcKeySpec("x\u00B2", KeyStyle.SCIENTIFIC, "Square") {
                    CalculatorAction.InputToken("^2")
                }
            } else {
                CalcKeySpec("\u221A", KeyStyle.SCIENTIFIC, "Square root") {
                    CalculatorAction.InputToken("\u221A(")
                }
            },
            CalcKeySpec("\u03C0", KeyStyle.SCIENTIFIC, "Pi") {
                CalculatorAction.InputToken("\u03C0")
            },
            CalcKeySpec("^", KeyStyle.SCIENTIFIC, "Power") {
                CalculatorAction.InputToken("^")
            },
            CalcKeySpec("!", KeyStyle.SCIENTIFIC, "Factorial") {
                CalculatorAction.InputToken("!")
            }
        ),
        listOf(
            CalcKeySpec(angleLabel, KeyStyle.SCIENTIFIC, "Toggle angle mode") {
                CalculatorAction.ToggleAngleMode
            },
            if (inv) {
                CalcKeySpec("sin\u207B\u00B9", KeyStyle.SCIENTIFIC, "Arcsine") {
                    CalculatorAction.InputToken("asin(")
                }
            } else {
                CalcKeySpec("sin", KeyStyle.SCIENTIFIC, "Sine") {
                    CalculatorAction.InputToken("sin(")
                }
            },
            if (inv) {
                CalcKeySpec("cos\u207B\u00B9", KeyStyle.SCIENTIFIC, "Arccosine") {
                    CalculatorAction.InputToken("acos(")
                }
            } else {
                CalcKeySpec("cos", KeyStyle.SCIENTIFIC, "Cosine") {
                    CalculatorAction.InputToken("cos(")
                }
            },
            if (inv) {
                CalcKeySpec("tan\u207B\u00B9", KeyStyle.SCIENTIFIC, "Arctangent") {
                    CalculatorAction.InputToken("atan(")
                }
            } else {
                CalcKeySpec("tan", KeyStyle.SCIENTIFIC, "Tangent") {
                    CalculatorAction.InputToken("tan(")
                }
            }
        ),
        listOf(
            CalcKeySpec(
                label = "Inv",
                style = if (inv) KeyStyle.SCIENTIFIC_ACTIVE else KeyStyle.SCIENTIFIC,
                contentDescription = "Toggle inverse functions"
            ) {
                CalculatorAction.ToggleInverse
            },
            CalcKeySpec("e", KeyStyle.SCIENTIFIC, "Euler's number") {
                CalculatorAction.InputToken("e")
            },
            if (inv) {
                CalcKeySpec("e\u02E3", KeyStyle.SCIENTIFIC, "Exponential") {
                    CalculatorAction.InputToken("e^(")
                }
            } else {
                CalcKeySpec("ln", KeyStyle.SCIENTIFIC, "Natural logarithm") {
                    CalculatorAction.InputToken("ln(")
                }
            },
            if (inv) {
                CalcKeySpec("10\u02E3", KeyStyle.SCIENTIFIC, "Ten to the power") {
                    CalculatorAction.InputToken("10^(")
                }
            } else {
                CalcKeySpec("log", KeyStyle.SCIENTIFIC, "Logarithm base 10") {
                    CalculatorAction.InputToken("log(")
                }
            }
        )
    )
}

private val BASIC_ROWS: List<List<CalcKeySpec>> = listOf(
    listOf(
        CalcKeySpec("AC", KeyStyle.CLEAR, "All clear") { CalculatorAction.ClearAll },
        CalcKeySpec("( )", KeyStyle.OPERATOR, "Parentheses") { state ->
            CalculatorAction.InputToken(smartParenthesisToken(state.expression, state.cursorPosition))
        },
        CalcKeySpec("%", KeyStyle.OPERATOR, "Percent") { CalculatorAction.InputToken("%") },
        CalcKeySpec("\u00F7", KeyStyle.OPERATOR, "Divide") { CalculatorAction.InputToken("\u00F7") }
    ),
    listOf(
        CalcKeySpec("7", KeyStyle.DIGIT) { CalculatorAction.InputToken("7") },
        CalcKeySpec("8", KeyStyle.DIGIT) { CalculatorAction.InputToken("8") },
        CalcKeySpec("9", KeyStyle.DIGIT) { CalculatorAction.InputToken("9") },
        CalcKeySpec("\u00D7", KeyStyle.OPERATOR, "Multiply") { CalculatorAction.InputToken("\u00D7") }
    ),
    listOf(
        CalcKeySpec("4", KeyStyle.DIGIT) { CalculatorAction.InputToken("4") },
        CalcKeySpec("5", KeyStyle.DIGIT) { CalculatorAction.InputToken("5") },
        CalcKeySpec("6", KeyStyle.DIGIT) { CalculatorAction.InputToken("6") },
        CalcKeySpec("\u2212", KeyStyle.OPERATOR, "Minus") { CalculatorAction.InputToken("\u2212") }
    ),
    listOf(
        CalcKeySpec("1", KeyStyle.DIGIT) { CalculatorAction.InputToken("1") },
        CalcKeySpec("2", KeyStyle.DIGIT) { CalculatorAction.InputToken("2") },
        CalcKeySpec("3", KeyStyle.DIGIT) { CalculatorAction.InputToken("3") },
        CalcKeySpec("+", KeyStyle.OPERATOR, "Plus") { CalculatorAction.InputToken("+") }
    ),
    listOf(
        CalcKeySpec("0", KeyStyle.DIGIT) { CalculatorAction.InputToken("0") },
        CalcKeySpec(".", KeyStyle.DIGIT, "Decimal point") { CalculatorAction.InputToken(".") },
        CalcKeySpec(
            label = "",
            style = KeyStyle.DIGIT,
            contentDescription = "Backspace",
            icon = CalculatorIcons.Backspace
        ) { CalculatorAction.Backspace },
        CalcKeySpec("=", KeyStyle.EQUALS, "Equals") { CalculatorAction.Evaluate }
    )
)

@Composable
fun PortraitKeypad(
    state: CalculatorUiState,
    keyShape: KeyShape,
    isWidePortrait: Boolean,
    isUltraLightMode: Boolean,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val expanded = state.isScientificExpanded
    val sciRows = remember(state.isInverse, state.angleMode) { scientificRows(state) }
    val rowGap = when {
        expanded -> 6.dp
        isWidePortrait -> 10.dp
        else -> 6.dp
    }
    val colGap = if (isWidePortrait) 10.dp else 6.dp

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(rowGap)
    ) {
        ScientificTogglePill(
            expanded = expanded,
            isUltraLightMode = isUltraLightMode,
            onToggle = { onAction(CalculatorAction.ToggleScientific) },
            modifier = Modifier.padding(start = 6.dp)
        )

        if (isUltraLightMode) {
            if (expanded) {
                ScientificRowsGrid(
                    sciRows = sciRows,
                    state = state,
                    keyShape = keyShape,
                    isWidePortrait = isWidePortrait,
                    isUltraLightMode = true,
                    glassBackdrop = null,
                    colGap = colGap,
                    onAction = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.35f)
                )
            }
        } else {
            AnimatedVisibility(
                visible = expanded,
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
                    .weight(0.35f, fill = false)
            ) {
                ScientificRowsGrid(
                    sciRows = sciRows,
                    state = state,
                    keyShape = keyShape,
                    isWidePortrait = isWidePortrait,
                    isUltraLightMode = false,
                    glassBackdrop = glassBackdrop,
                    colGap = colGap,
                    onAction = onAction,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (expanded) 0.65f else 1f),
            verticalArrangement = Arrangement.spacedBy(rowGap)
        ) {
            for (row in BASIC_ROWS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(colGap)
                ) {
                    for (spec in row) {
                        val baseSize = when {
                            isWidePortrait && expanded -> 26.sp
                            isWidePortrait -> 34.sp
                            expanded -> 24.sp
                            else -> 30.sp
                        }
                        val fontSize = if (spec.label == "AC") baseSize * 0.86f else baseSize
                        ExpressiveCalcKey(
                            spec = spec,
                            state = state,
                            keyShape = keyShape,
                            isUltraLightMode = isUltraLightMode,
                            glassBackdrop = glassBackdrop,
                            onAction = onAction,
                            fontSize = fontSize,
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

@Composable
private fun ScientificRowsGrid(
    sciRows: List<List<CalcKeySpec>>,
    state: CalculatorUiState,
    keyShape: KeyShape,
    isWidePortrait: Boolean,
    isUltraLightMode: Boolean,
    glassBackdrop: GlassBackdropState?,
    colGap: Dp,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        fontSize = if (isWidePortrait) 21.sp else 18.sp,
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
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    DualPaneKeypad(
        state = state,
        keyShape = keyShape,
        isUltraLightMode = isUltraLightMode,
        glassBackdrop = glassBackdrop,
        onAction = onAction,
        sciWeight = 0.43f,
        basicWeight = 0.57f,
        sciFontSize = 15.sp,
        basicFontSize = 20.sp,
        gap = 6.dp,
        modifier = modifier
    )
}

@Composable
fun TabletDualKeypad(
    state: CalculatorUiState,
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    DualPaneKeypad(
        state = state,
        keyShape = keyShape,
        isUltraLightMode = isUltraLightMode,
        glassBackdrop = glassBackdrop,
        onAction = onAction,
        sciWeight = 0.42f,
        basicWeight = 0.58f,
        sciFontSize = 22.sp,
        basicFontSize = 30.sp,
        gap = 12.dp,
        modifier = modifier
    )
}

@Composable
private fun DualPaneKeypad(
    state: CalculatorUiState,
    keyShape: KeyShape,
    isUltraLightMode: Boolean,
    glassBackdrop: GlassBackdropState?,
    onAction: (CalculatorAction) -> Unit,
    sciWeight: Float,
    basicWeight: Float,
    sciFontSize: TextUnit,
    basicFontSize: TextUnit,
    gap: Dp,
    modifier: Modifier = Modifier
) {
    val sciRows = remember(state.isInverse, state.angleMode) { scientificRows(state) }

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
            for (row in BASIC_ROWS) {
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
                            fontSize = if (spec.label == "AC") basicFontSize * 0.85f else basicFontSize,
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
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val toggleContent: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (expanded) CalculatorIcons.UnfoldLess else CalculatorIcons.UnfoldMore,
                contentDescription = if (expanded) "Hide scientific functions" else "Show scientific functions",
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (isUltraLightMode) {
        Surface(
            onClick = onToggle,
            shape = CircleShape,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
                .height(26.dp)
                .width(40.dp),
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
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            interactionSource = interactionSource,
            modifier = modifier
                .height(26.dp)
                .width(40.dp)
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
                    modifier = Modifier.size(24.dp)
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
        val clipShapePath = remember { Path() }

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
                .drawWithContent {
                    val outline = keyShapeInstance.createOutline(size, layoutDirection, this)
                    clipShapePath.reset()
                    clipShapePath.addOutline(outline)

                    val maxRadiusPx = minOf(size.width, size.height) / 2f
                    val clampedRadiusPx = safeCornerRadius.toPx().coerceIn(0f, maxRadiusPx)

                    clipPath(clipShapePath) {
                        val bw = glassBackdrop.frostedBitmap.width.toFloat()
                        val bh = glassBackdrop.frostedBitmap.height.toFloat()
                        val rw = glassBackdrop.rootSize.width.toFloat()
                        val rh = glassBackdrop.rootSize.height.toFloat()
                        if (bw > 0f && bh > 0f && rw > 0f && rh > 0f) {
                            val cropScale = max(rw / bw, rh / bh)
                            val dstW = bw * cropScale
                            val dstH = bh * cropScale
                            val cropOffsetX = (rw - dstW) / 2f
                            val cropOffsetY = (rh - dstH) / 2f
                            val relX = keyTopLeft.x - glassBackdrop.rootOrigin.x
                            val relY = keyTopLeft.y - glassBackdrop.rootOrigin.y
                            drawImage(
                                image = glassBackdrop.frostedBitmap,
                                dstOffset = IntOffset(
                                    (cropOffsetX - relX).roundToInt(),
                                    (cropOffsetY - relY).roundToInt()
                                ),
                                dstSize = IntSize(dstW.roundToInt(), dstH.roundToInt()),
                                filterQuality = FilterQuality.Low
                            )
                        }
                        drawRect(color = tintColor)
                    }

                    val strokePx = 0.85.dp.toPx()
                    val inset = strokePx / 2f
                    val rimBrush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.08f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                    drawRoundRect(
                        brush = rimBrush,
                        topLeft = Offset(inset, inset),
                        size = Size(
                            (size.width - strokePx).coerceAtLeast(0f),
                            (size.height - strokePx).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(
                            (clampedRadiusPx - inset).coerceAtLeast(0f),
                            (clampedRadiusPx - inset).coerceAtLeast(0f)
                        ),
                        style = Stroke(width = strokePx)
                    )

                    drawContent()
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
