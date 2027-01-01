// === ui\components\FinanceToolsScreen.kt ===
package com.tasri.calculator.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasri.calculator.NumberGrouping
import com.tasri.calculator.engine.FinanceEngine
import com.tasri.calculator.engine.RoundUpUnit
import com.tasri.calculator.engine.formatNumberForDisplay
import com.tasri.calculator.ui.theme.calculatorColors
import com.tasri.calculator.ui.theme.calculatorTextConfig
import java.math.BigDecimal
import java.math.RoundingMode

private enum class FinanceTab(val title: String) {
    LOAN("Loan / EMI"),
    DISCOUNT_TAX("Discount & Tax"),
    TIP_SPLIT("Tip & Split")
}

private val TIP_PRESETS = listOf("0", "5", "10", "15", "20")

@Composable
fun FinanceToolsScreen(
    numberGrouping: NumberGrouping,
    glassBackdrop: GlassBackdropState?,
    backdropDim: Float,
    isUltraLightMode: Boolean,
    onSendToCalculator: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val colors = MaterialTheme.calculatorColors
    val isDarkSurface = colors.displayBackground.luminance() < 0.5f
    val useGlass = glassBackdrop != null && !isUltraLightMode

    var selectedTab by remember { mutableIntStateOf(0) }

    // Loan / EMI state
    var principalText by remember { mutableStateOf("100000") }
    var annualRateText by remember { mutableStateOf("9.5") }
    var termText by remember { mutableStateOf("60") }
    var termInYears by remember { mutableStateOf(false) }

    // Discount & Tax state
    var originalPriceText by remember { mutableStateOf("1000") }
    var discountPercentText by remember { mutableStateOf("15") }
    var taxPercentText by remember { mutableStateOf("10") }
    var applyTaxAfterDiscount by remember { mutableStateOf(true) }

    // Tip & Split state
    var billAmountText by remember { mutableStateOf("1200") }
    var tipPercentText by remember { mutableStateOf("10") }
    var peopleCountText by remember { mutableStateOf("4") }
    var roundUpPerPerson by remember { mutableStateOf(false) }
    var roundUpUnit by remember { mutableStateOf(RoundUpUnit.WHOLE) }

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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = CalculatorIcons.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Finance tools",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                FinanceTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = tab.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (FinanceTab.entries[selectedTab]) {
                    FinanceTab.LOAN -> {
                        LoanTabContent(
                            principalText = principalText,
                            annualRateText = annualRateText,
                            termText = termText,
                            termInYears = termInYears,
                            numberGrouping = numberGrouping,
                            useGlass = useGlass,
                            isDarkSurface = isDarkSurface,
                            onPrincipalChange = { principalText = it },
                            onAnnualRateChange = { annualRateText = it },
                            onTermChange = { termText = it },
                            onTermInYearsChange = { useYears ->
                                if (useYears != termInYears) {
                                    val parsed = parseDecimal(termText)
                                    if (parsed != null && parsed.signum() > 0) {
                                        termText = if (useYears) {
                                            FinanceEngine.formatNumber(
                                                parsed.divide(BigDecimal("12"), FinanceEngine.MC)
                                            )
                                        } else {
                                            parsed.multiply(BigDecimal("12"))
                                                .toBigInteger()
                                                .toString()
                                        }
                                    }
                                    termInYears = useYears
                                }
                            },
                            onSendToCalculator = onSendToCalculator
                        )
                    }

                    FinanceTab.DISCOUNT_TAX -> {
                        DiscountTaxTabContent(
                            originalPriceText = originalPriceText,
                            discountPercentText = discountPercentText,
                            taxPercentText = taxPercentText,
                            applyTaxAfterDiscount = applyTaxAfterDiscount,
                            numberGrouping = numberGrouping,
                            useGlass = useGlass,
                            isDarkSurface = isDarkSurface,
                            onOriginalPriceChange = { originalPriceText = it },
                            onDiscountPercentChange = { discountPercentText = it },
                            onTaxPercentChange = { taxPercentText = it },
                            onApplyTaxAfterDiscountChange = { applyTaxAfterDiscount = it },
                            onSendToCalculator = onSendToCalculator
                        )
                    }

                    FinanceTab.TIP_SPLIT -> {
                        TipSplitTabContent(
                            billAmountText = billAmountText,
                            tipPercentText = tipPercentText,
                            peopleCountText = peopleCountText,
                            roundUpPerPerson = roundUpPerPerson,
                            roundUpUnit = roundUpUnit,
                            numberGrouping = numberGrouping,
                            useGlass = useGlass,
                            isDarkSurface = isDarkSurface,
                            onBillAmountChange = { billAmountText = it },
                            onTipPercentChange = { tipPercentText = it },
                            onPeopleCountChange = { peopleCountText = it },
                            onRoundUpChange = { roundUpPerPerson = it },
                            onRoundUpUnitChange = { roundUpUnit = it },
                            onSendToCalculator = onSendToCalculator
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun LoanTabContent(
    principalText: String,
    annualRateText: String,
    termText: String,
    termInYears: Boolean,
    numberGrouping: NumberGrouping,
    useGlass: Boolean,
    isDarkSurface: Boolean,
    onPrincipalChange: (String) -> Unit,
    onAnnualRateChange: (String) -> Unit,
    onTermChange: (String) -> Unit,
    onTermInYearsChange: (Boolean) -> Unit,
    onSendToCalculator: (String) -> Unit
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val outcome = remember(principalText, annualRateText, termText, termInYears) {
        try {
            val principal = parseDecimal(principalText)
                ?: return@remember null to "Enter a valid loan amount"
            val rate = parseDecimal(annualRateText)
                ?: return@remember null to "Enter a valid annual interest rate"
            val rawTerm = parseDecimal(termText)
                ?: return@remember null to "Enter a valid loan term"
            val monthsDecimal = if (termInYears) rawTerm.multiply(BigDecimal("12")) else rawTerm
            val termMonths = monthsDecimal.stripTrailingZeros().toIntExactOrNull()
                ?: return@remember null to "Term must be a whole number of months (1\u20131200)"
            FinanceEngine.calculateLoan(
                principal = principal,
                annualRatePercent = rate,
                termMonths = termMonths
            ) to null
        } catch (e: IllegalArgumentException) {
            null to (e.message ?: "Invalid loan input")
        } catch (e: ArithmeticException) {
            null to "Input value is out of range"
        }
    }

    val result = outcome.first
    val errorText = outcome.second

    FinanceToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = principalText,
                onValueChange = onPrincipalChange,
                label = { Text("Loan principal") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = annualRateText,
                onValueChange = onAnnualRateChange,
                label = { Text("Annual interest rate (%)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = termText,
                onValueChange = onTermChange,
                label = { Text(if (termInYears) "Term (years)" else "Term (months)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !termInYears,
                    onClick = { onTermInYearsChange(false) },
                    label = { Text("Months") }
                )
                FilterChip(
                    selected = termInYears,
                    onClick = { onTermInYearsChange(true) },
                    label = { Text("Years") }
                )
            }
        }
    }

    FinanceToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        } else if (result != null) {
            val principalColor = MaterialTheme.colorScheme.primary
            val interestColor = MaterialTheme.colorScheme.tertiary
            val principalWeight = result.principalPercent.toFloat().coerceAtLeast(0f)
            val interestWeight = result.interestPercent.toFloat().coerceAtLeast(0f)
            val principalPctRounded = result.principalPercent
                .setScale(1, RoundingMode.HALF_UP)
                .coerceIn(BigDecimal.ZERO, BigDecimal("100.0"))
            val interestPctRounded = (BigDecimal("100.0") - principalPctRounded)
                .setScale(1, RoundingMode.HALF_UP)
                .coerceIn(BigDecimal.ZERO, BigDecimal("100.0"))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Monthly payment (EMI)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatNumberForDisplay(result.monthlyPaymentDisplay, numberGrouping),
                    style = TextStyle(
                        fontFamily = textConfig.displayFontFamily,
                        fontFeatureSettings = textConfig.numberFeatureSettings,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Visual principal vs interest split bar
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(CircleShape)
                    ) {
                        if (principalWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(principalWeight)
                                    .fillMaxHeight()
                                    .background(principalColor)
                            )
                        }
                        if (interestWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(interestWeight)
                                    .fillMaxHeight()
                                    .background(interestColor)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SplitLegendItem(
                            color = principalColor,
                            label = "Principal ${principalPctRounded.toPlainString()}%"
                        )
                        SplitLegendItem(
                            color = interestColor,
                            label = "Interest ${interestPctRounded.toPlainString()}%"
                        )
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                FinanceStatRow(
                    label = "Total interest",
                    value = formatNumberForDisplay(result.totalInterestDisplay, numberGrouping)
                )
                FinanceStatRow(
                    label = "Total payment",
                    value = formatNumberForDisplay(result.totalPaymentDisplay, numberGrouping),
                    emphasize = true
                )
                FilledTonalButton(
                    onClick = { onSendToCalculator(result.monthlyPaymentDisplay) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send to Calculator")
                }
            }
        }
    }
}

@Composable
private fun DiscountTaxTabContent(
    originalPriceText: String,
    discountPercentText: String,
    taxPercentText: String,
    applyTaxAfterDiscount: Boolean,
    numberGrouping: NumberGrouping,
    useGlass: Boolean,
    isDarkSurface: Boolean,
    onOriginalPriceChange: (String) -> Unit,
    onDiscountPercentChange: (String) -> Unit,
    onTaxPercentChange: (String) -> Unit,
    onApplyTaxAfterDiscountChange: (Boolean) -> Unit,
    onSendToCalculator: (String) -> Unit
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val outcome = remember(
        originalPriceText,
        discountPercentText,
        taxPercentText,
        applyTaxAfterDiscount
    ) {
        try {
            val price = parseDecimal(originalPriceText)
                ?: return@remember null to "Enter a valid price"
            val discount = parseDecimal(discountPercentText) ?: BigDecimal.ZERO
            val tax = parseDecimal(taxPercentText) ?: BigDecimal.ZERO
            FinanceEngine.calculateDiscountAndTax(
                originalPrice = price,
                discountPercent = discount,
                taxPercent = tax,
                applyTaxAfterDiscount = applyTaxAfterDiscount
            ) to null
        } catch (e: IllegalArgumentException) {
            null to (e.message ?: "Invalid discount or tax input")
        } catch (e: ArithmeticException) {
            null to "Input value is out of range"
        }
    }

    val result = outcome.first
    val errorText = outcome.second

    FinanceToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = originalPriceText,
                onValueChange = onOriginalPriceChange,
                label = { Text("Original price") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = discountPercentText,
                onValueChange = onDiscountPercentChange,
                label = { Text("Discount (%)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = taxPercentText,
                onValueChange = onTaxPercentChange,
                label = { Text("Tax / VAT (%)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Apply tax after discount",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (applyTaxAfterDiscount) {
                            "Tax charged on discounted price"
                        } else {
                            "Tax charged on original price"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = applyTaxAfterDiscount,
                    onCheckedChange = onApplyTaxAfterDiscountChange
                )
            }
        }
    }

    FinanceToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        } else if (result != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Final price",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatNumberForDisplay(result.finalPriceDisplay, numberGrouping),
                    style = TextStyle(
                        fontFamily = textConfig.displayFontFamily,
                        fontFeatureSettings = textConfig.numberFeatureSettings,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                FinanceStatRow(
                    label = "Discount amount",
                    value = formatNumberForDisplay(result.discountAmountDisplay, numberGrouping)
                )
                FinanceStatRow(
                    label = "Price after discount",
                    value = formatNumberForDisplay(result.priceAfterDiscountDisplay, numberGrouping)
                )
                FinanceStatRow(
                    label = "Tax amount",
                    value = formatNumberForDisplay(result.taxAmountDisplay, numberGrouping)
                )
                FinanceStatRow(
                    label = "Total saved",
                    value = formatNumberForDisplay(result.totalSavedDisplay, numberGrouping),
                    emphasize = true
                )
                FilledTonalButton(
                    onClick = { onSendToCalculator(result.finalPriceDisplay) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send to Calculator")
                }
            }
        }
    }
}

@Composable
private fun TipSplitTabContent(
    billAmountText: String,
    tipPercentText: String,
    peopleCountText: String,
    roundUpPerPerson: Boolean,
    roundUpUnit: RoundUpUnit,
    numberGrouping: NumberGrouping,
    useGlass: Boolean,
    isDarkSurface: Boolean,
    onBillAmountChange: (String) -> Unit,
    onTipPercentChange: (String) -> Unit,
    onPeopleCountChange: (String) -> Unit,
    onRoundUpChange: (Boolean) -> Unit,
    onRoundUpUnitChange: (RoundUpUnit) -> Unit,
    onSendToCalculator: (String) -> Unit
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val outcome = remember(
        billAmountText,
        tipPercentText,
        peopleCountText,
        roundUpPerPerson,
        roundUpUnit
    ) {
        try {
            val bill = parseDecimal(billAmountText)
                ?: return@remember null to "Enter a valid bill amount"
            val tip = parseDecimal(tipPercentText) ?: BigDecimal.ZERO
            val people = peopleCountText.trim().toIntOrNull()
                ?: return@remember null to "Enter a valid number of people (1\u20131000)"
            FinanceEngine.calculateBillSplit(
                billAmount = bill,
                tipPercent = tip,
                peopleCount = people,
                roundUpPerPerson = roundUpPerPerson,
                roundUpUnit = roundUpUnit
            ) to null
        } catch (e: IllegalArgumentException) {
            null to (e.message ?: "Invalid bill split input")
        } catch (e: ArithmeticException) {
            null to "Input value is out of range"
        }
    }

    val result = outcome.first
    val errorText = outcome.second

    FinanceToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = billAmountText,
                onValueChange = onBillAmountChange,
                label = { Text("Bill amount") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = tipPercentText,
                onValueChange = onTipPercentChange,
                label = { Text("Tip (%)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TIP_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = tipPercentText.trim() == preset,
                        onClick = { onTipPercentChange(preset) },
                        label = { Text("$preset%") }
                    )
                }
            }

            val currentPeople = peopleCountText.trim().toIntOrNull() ?: 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = peopleCountText,
                    onValueChange = { next ->
                        if (next.length <= 4 && next.all { it.isDigit() }) {
                            onPeopleCountChange(next)
                        }
                    },
                    label = { Text("People") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        onPeopleCountChange((currentPeople - 1).coerceAtLeast(1).toString())
                    },
                    modifier = Modifier.width(52.dp)
                ) {
                    Text("\u2212")
                }
                FilledTonalButton(
                    onClick = {
                        onPeopleCountChange((currentPeople + 1).coerceAtMost(1000).toString())
                    },
                    modifier = Modifier.width(52.dp)
                ) {
                    Text("+")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Round up per person",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = roundUpPerPerson,
                    onCheckedChange = onRoundUpChange
                )
            }

            if (roundUpPerPerson) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = roundUpUnit == RoundUpUnit.WHOLE,
                        onClick = { onRoundUpUnitChange(RoundUpUnit.WHOLE) },
                        label = { Text("Whole unit") }
                    )
                    FilterChip(
                        selected = roundUpUnit == RoundUpUnit.TWO_DECIMALS,
                        onClick = { onRoundUpUnitChange(RoundUpUnit.TWO_DECIMALS) },
                        label = { Text("2 decimals") }
                    )
                }
            }
        }
    }

    FinanceToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        } else if (result != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Per person",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatNumberForDisplay(result.perPersonFinalDisplay, numberGrouping),
                    style = TextStyle(
                        fontFamily = textConfig.displayFontFamily,
                        fontFeatureSettings = textConfig.numberFeatureSettings,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                FinanceStatRow(
                    label = "Tip amount",
                    value = formatNumberForDisplay(result.tipAmountDisplay, numberGrouping)
                )
                FinanceStatRow(
                    label = "Total with tip",
                    value = formatNumberForDisplay(result.totalWithTipDisplay, numberGrouping),
                    emphasize = true
                )
                if (roundUpPerPerson) {
                    FinanceStatRow(
                        label = "Exact per person",
                        value = formatNumberForDisplay(result.perPersonExactDisplay, numberGrouping)
                    )
                    FinanceStatRow(
                        label = "Rounding extra",
                        value = formatNumberForDisplay(result.roundingDifferenceDisplay, numberGrouping)
                    )
                }
                FilledTonalButton(
                    onClick = { onSendToCalculator(result.perPersonFinalDisplay) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send to Calculator")
                }
            }
        }
    }
}

@Composable
private fun SplitLegendItem(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FinanceStatRow(
    label: String,
    value: String,
    emphasize: Boolean = false
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = TextStyle(
                fontFamily = textConfig.displayFontFamily,
                fontFeatureSettings = textConfig.numberFeatureSettings,
                fontSize = if (emphasize) 18.sp else 16.sp,
                fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (emphasize) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FinanceToolCard(
    useGlass: Boolean,
    isDarkSurface: Boolean,
    content: @Composable () -> Unit
) {
    val cardColor = if (useGlass) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkSurface) 0.46f else 0.68f)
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
        Box(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

private fun parseDecimal(text: String): BigDecimal? {
    val normalized = text.trim()
        .replace('\u2212', '-')
        .replace(",", "")
        .replace(" ", "")
    if (normalized.isEmpty()) return null
    return normalized.toBigDecimalOrNull()
}

private fun BigDecimal.toIntExactOrNull(): Int? = try {
    intValueExact()
} catch (_: ArithmeticException) {
    null
}
