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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasri.calculator.CustomizationSettings
import com.tasri.calculator.engine.AgeResult
import com.tasri.calculator.engine.DateCalculatorEngine
import com.tasri.calculator.engine.WeekendConfig
import com.tasri.calculator.engine.WeekendPreset
import com.tasri.calculator.ui.theme.calculatorColors
import com.tasri.calculator.ui.theme.calculatorTextConfig
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private enum class DateTab(val title: String) {
    DIFFERENCE("Difference"),
    ADD_SUBTRACT("Add / Subtract"),
    AGE("Age")
}

private enum class ActiveDatePickerTarget {
    DIFF_START,
    DIFF_END,
    ADD_HOLIDAY,
    SHIFT_START,
    AGE_BIRTH,
    AGE_AS_OF
}

private val DATE_DISPLAY_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())

private val SHORT_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

@Composable
fun DateCalculatorScreen(
    settings: CustomizationSettings,
    onUpdateSettings: (CustomizationSettings) -> Unit,
    glassBackdrop: GlassBackdropState?,
    backdropDim: Float,
    isUltraLightMode: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val colors = MaterialTheme.calculatorColors
    val isDarkSurface = colors.displayBackground.luminance() < 0.5f
    val useGlass = glassBackdrop != null && !isUltraLightMode

    var selectedTab by remember { mutableIntStateOf(0) }
    var activePicker by remember { mutableStateOf<ActiveDatePickerTarget?>(null) }

    val today = remember { LocalDate.now() }

    // Difference state
    var diffStart by remember { mutableStateOf(today) }
    var diffEnd by remember { mutableStateOf(today.plusDays(30)) }
    var includeEndDay by remember { mutableStateOf(false) }
    var excludeWeekends by remember { mutableStateOf(true) }
    var holidays by remember { mutableStateOf<Set<LocalDate>>(emptySet()) }

    // Add / Subtract state
    var shiftStart by remember { mutableStateOf(today) }
    var isAddOperation by remember { mutableStateOf(true) }
    var useBusinessDays by remember { mutableStateOf(false) }
    var yearsText by remember { mutableStateOf("0") }
    var monthsText by remember { mutableStateOf("0") }
    var weeksText by remember { mutableStateOf("0") }
    var daysText by remember { mutableStateOf("14") }
    var businessDaysText by remember { mutableStateOf("10") }

    // Age state
    var birthDate by remember { mutableStateOf(today.minusYears(25)) }
    var asOfDate by remember { mutableStateOf(today) }

    val activeWeekendConfig = remember(excludeWeekends, settings.weekendPreset, settings.customWeekendDays) {
        if (excludeWeekends) {
            WeekendConfig(settings.weekendPreset, settings.customWeekendDays)
        } else {
            WeekendConfig(WeekendPreset.CUSTOM, emptySet())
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
            // Top bar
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
                    text = "Date calculator",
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
                DateTab.entries.forEachIndexed { index, tab ->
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
                when (DateTab.entries[selectedTab]) {
                    DateTab.DIFFERENCE -> {
                        DifferenceTabContent(
                            startDate = diffStart,
                            endDate = diffEnd,
                            includeEndDay = includeEndDay,
                            excludeWeekends = excludeWeekends,
                            settings = settings,
                            weekendConfig = activeWeekendConfig,
                            holidays = holidays,
                            useGlass = useGlass,
                            isDarkSurface = isDarkSurface,
                            onPickStart = { activePicker = ActiveDatePickerTarget.DIFF_START },
                            onPickEnd = { activePicker = ActiveDatePickerTarget.DIFF_END },
                            onSwapDates = {
                                val old = diffStart
                                diffStart = diffEnd
                                diffEnd = old
                            },
                            onIncludeEndDayChange = { includeEndDay = it },
                            onExcludeWeekendsChange = { excludeWeekends = it },
                            onUpdateSettings = onUpdateSettings,
                            onAddHolidayClick = { activePicker = ActiveDatePickerTarget.ADD_HOLIDAY },
                            onRemoveHoliday = { date -> holidays = holidays - date },
                            onClearHolidays = { holidays = emptySet() }
                        )
                    }

                    DateTab.ADD_SUBTRACT -> {
                        AddSubtractTabContent(
                            startDate = shiftStart,
                            today = today,
                            isAddOperation = isAddOperation,
                            useBusinessDays = useBusinessDays,
                            yearsText = yearsText,
                            monthsText = monthsText,
                            weeksText = weeksText,
                            daysText = daysText,
                            businessDaysText = businessDaysText,
                            settings = settings,
                            holidays = holidays,
                            useGlass = useGlass,
                            isDarkSurface = isDarkSurface,
                            onPickStart = { activePicker = ActiveDatePickerTarget.SHIFT_START },
                            onSetToday = { shiftStart = today },
                            onOperationChange = { isAddOperation = it },
                            onUseBusinessDaysChange = { useBusinessDays = it },
                            onYearsChange = { yearsText = it },
                            onMonthsChange = { monthsText = it },
                            onWeeksChange = { weeksText = it },
                            onDaysChange = { daysText = it },
                            onBusinessDaysChange = { businessDaysText = it }
                        )
                    }

                    DateTab.AGE -> {
                        AgeTabContent(
                            birthDate = birthDate,
                            asOfDate = asOfDate,
                            today = today,
                            useGlass = useGlass,
                            isDarkSurface = isDarkSurface,
                            onPickBirthDate = { activePicker = ActiveDatePickerTarget.AGE_BIRTH },
                            onPickAsOfDate = { activePicker = ActiveDatePickerTarget.AGE_AS_OF },
                            onSetAsOfToday = { asOfDate = today }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    val currentPicker = activePicker
    if (currentPicker != null) {
        val initialDate = when (currentPicker) {
            ActiveDatePickerTarget.DIFF_START -> diffStart
            ActiveDatePickerTarget.DIFF_END -> diffEnd
            ActiveDatePickerTarget.ADD_HOLIDAY -> diffStart
            ActiveDatePickerTarget.SHIFT_START -> shiftStart
            ActiveDatePickerTarget.AGE_BIRTH -> birthDate
            ActiveDatePickerTarget.AGE_AS_OF -> asOfDate
        }
        LocalDatePickerModal(
            initialDate = initialDate,
            onConfirm = { picked ->
                when (currentPicker) {
                    ActiveDatePickerTarget.DIFF_START -> diffStart = picked
                    ActiveDatePickerTarget.DIFF_END -> diffEnd = picked
                    ActiveDatePickerTarget.ADD_HOLIDAY -> holidays = (holidays + picked).toSortedSet()
                    ActiveDatePickerTarget.SHIFT_START -> shiftStart = picked
                    ActiveDatePickerTarget.AGE_BIRTH -> birthDate = picked
                    ActiveDatePickerTarget.AGE_AS_OF -> asOfDate = picked
                }
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
    }
}

@Composable
private fun DifferenceTabContent(
    startDate: LocalDate,
    endDate: LocalDate,
    includeEndDay: Boolean,
    excludeWeekends: Boolean,
    settings: CustomizationSettings,
    weekendConfig: WeekendConfig,
    holidays: Set<LocalDate>,
    useGlass: Boolean,
    isDarkSurface: Boolean,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    onSwapDates: () -> Unit,
    onIncludeEndDayChange: (Boolean) -> Unit,
    onExcludeWeekendsChange: (Boolean) -> Unit,
    onUpdateSettings: (CustomizationSettings) -> Unit,
    onAddHolidayClick: () -> Unit,
    onRemoveHoliday: (LocalDate) -> Unit,
    onClearHolidays: () -> Unit
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val diff = remember(startDate, endDate, includeEndDay, weekendConfig, holidays) {
        DateCalculatorEngine.differenceBetween(
            start = startDate,
            end = endDate,
            includeEndDay = includeEndDay,
            weekendConfig = weekendConfig,
            holidays = holidays
        )
    }

    // Date pickers card
    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DateSelectorRow(
                label = "Start date",
                date = startDate,
                onClick = onPickStart
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                IconButton(onClick = onSwapDates) {
                    Icon(
                        imageVector = CalculatorIcons.SwapVert,
                        contentDescription = "Swap dates",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }
            DateSelectorRow(
                label = "End date",
                date = endDate,
                onClick = onPickEnd
            )
        }
    }

    // Result summary card
    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Difference",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatYmd(diff.years, diff.months, diff.days),
                style = TextStyle(
                    fontFamily = textConfig.displayFontFamily,
                    fontFeatureSettings = textConfig.numberFeatureSettings,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.primary
            )
            if (diff.isNegative) {
                Text(
                    text = "Start date is after end date (showing absolute span).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (diff.isExtremeSpan) {
                Text(
                    text = "Warning: Span exceeds 500 years. Results are computed across an extreme range.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
            DateStatRow(
                label = "Total days",
                value = formatLongCount(diff.totalDays)
            )
            DateStatRow(
                label = "Total weeks",
                value = "${formatLongCount(diff.totalWeeks)} wk, ${diff.remainingDaysAfterWeeks} d"
            )
            DateStatRow(
                label = "Weekend days",
                value = formatLongCount(diff.weekendDays)
            )
            DateStatRow(
                label = "Holidays excluded",
                value = formatLongCount(diff.holidayDaysExcluded)
            )
            DateStatRow(
                label = "Working days",
                value = formatLongCount(diff.workingDays),
                emphasize = true
            )
        }
    }

    // Options card
    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Include end day (+1 day)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = includeEndDay,
                    onCheckedChange = onIncludeEndDayChange
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Exclude weekends",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (excludeWeekends) {
                            formatWeekendDays(weekendConfig.resolvedDays())
                        } else {
                            "All 7 days counted as working days"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = excludeWeekends,
                    onCheckedChange = onExcludeWeekendsChange
                )
            }

            if (excludeWeekends) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeekendPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.weekendPreset == preset,
                            onClick = {
                                val nextCustom = if (
                                    preset == WeekendPreset.CUSTOM &&
                                    settings.customWeekendDays.isEmpty() &&
                                    settings.weekendPreset != WeekendPreset.CUSTOM
                                ) {
                                    settings.weekendPreset.defaultDays
                                } else {
                                    settings.customWeekendDays
                                }
                                onUpdateSettings(
                                    settings.copy(
                                        weekendPreset = preset,
                                        customWeekendDays = nextCustom
                                    )
                                )
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }

                if (settings.weekendPreset == WeekendPreset.CUSTOM) {
                    var atLeastOneWorkingError by remember { mutableStateOf(false) }
                    Text(
                        text = "Select weekend days (keep at least 1 working day):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DayOfWeek.entries.forEach { day ->
                            val selected = day in settings.customWeekendDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) {
                                        settings.customWeekendDays - day
                                    } else {
                                        settings.customWeekendDays + day
                                    }
                                    if (updated.size >= 7) {
                                        atLeastOneWorkingError = true
                                    } else {
                                        atLeastOneWorkingError = false
                                        onUpdateSettings(settings.copy(customWeekendDays = updated))
                                    }
                                },
                                label = {
                                    Text(day.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault()))
                                }
                            )
                        }
                    }
                    if (atLeastOneWorkingError) {
                        Text(
                            text = "At least one day of the week must remain a working day.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    // Holidays card
    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Public holidays (${holidays.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (holidays.isNotEmpty()) {
                        TextButton(onClick = onClearHolidays) {
                            Text("Clear")
                        }
                    }
                    FilledTonalButton(onClick = onAddHolidayClick) {
                        Text("Add date")
                    }
                }
            }
            if (holidays.isEmpty()) {
                Text(
                    text = "No holiday dates added. Weekday holidays inside the range are excluded from working days.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val sorted = remember(holidays) { holidays.sorted() }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (date in sorted) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = date.format(DATE_DISPLAY_FORMAT),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = { onRemoveHoliday(date) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = CalculatorIcons.Close,
                                    contentDescription = "Remove holiday",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSubtractTabContent(
    startDate: LocalDate,
    today: LocalDate,
    isAddOperation: Boolean,
    useBusinessDays: Boolean,
    yearsText: String,
    monthsText: String,
    weeksText: String,
    daysText: String,
    businessDaysText: String,
    settings: CustomizationSettings,
    holidays: Set<LocalDate>,
    useGlass: Boolean,
    isDarkSurface: Boolean,
    onPickStart: () -> Unit,
    onSetToday: () -> Unit,
    onOperationChange: (Boolean) -> Unit,
    onUseBusinessDaysChange: (Boolean) -> Unit,
    onYearsChange: (String) -> Unit,
    onMonthsChange: (String) -> Unit,
    onWeeksChange: (String) -> Unit,
    onDaysChange: (String) -> Unit,
    onBusinessDaysChange: (String) -> Unit
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val sign = if (isAddOperation) 1 else -1
    val weekendConfig = remember(settings.weekendPreset, settings.customWeekendDays) {
        WeekendConfig(settings.weekendPreset, settings.customWeekendDays)
    }

    val shiftOutcome: Pair<LocalDate?, String?> = remember(
        startDate,
        sign,
        useBusinessDays,
        yearsText,
        monthsText,
        weeksText,
        daysText,
        businessDaysText,
        weekendConfig,
        holidays
    ) {
        try {
            if (useBusinessDays) {
                val count = parseNonNegativeInt(businessDaysText)
                    ?: return@remember null to "Enter a valid non-negative integer."
                val result = DateCalculatorEngine.addBusinessDays(
                    start = startDate,
                    businessDays = sign * count,
                    weekendConfig = weekendConfig,
                    holidays = holidays
                )
                result to null
            } else {
                val y = parseNonNegativeInt(yearsText)
                    ?: return@remember null to "Enter a valid number of years."
                val m = parseNonNegativeInt(monthsText)
                    ?: return@remember null to "Enter a valid number of months."
                val w = parseNonNegativeInt(weeksText)
                    ?: return@remember null to "Enter a valid number of weeks."
                val d = parseNonNegativeInt(daysText)
                    ?: return@remember null to "Enter a valid number of days."
                val result = DateCalculatorEngine.shiftDate(
                    start = startDate,
                    years = sign * y,
                    months = sign * m,
                    weeks = sign * w,
                    days = sign * d
                )
                result to null
            }
        } catch (e: IllegalArgumentException) {
            null to (e.message ?: "Invalid input")
        } catch (e: Exception) {
            null to "Resulting date is out of range."
        }
    }

    val resultDate = shiftOutcome.first
    val errorMsg = shiftOutcome.second

    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Start date",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (startDate != today) {
                    TextButton(onClick = onSetToday) {
                        Text("Today")
                    }
                }
            }
            OutlinedButton(
                onClick = onPickStart,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(startDate.format(DATE_DISPLAY_FORMAT))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = isAddOperation,
                    onClick = { onOperationChange(true) },
                    label = { Text("Add (+)") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = !isAddOperation,
                    onClick = { onOperationChange(false) },
                    label = { Text("Subtract (\u2212)") },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Business days",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Skips ${formatWeekendDays(weekendConfig.resolvedDays())} & holidays (${holidays.size})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = useBusinessDays,
                    onCheckedChange = onUseBusinessDaysChange
                )
            }
        }
    }

    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (useBusinessDays) {
                StepperFieldRow(
                    label = "Business days",
                    value = businessDaysText,
                    onValueChange = onBusinessDaysChange
                )
            } else {
                StepperFieldRow(label = "Years", value = yearsText, onValueChange = onYearsChange)
                StepperFieldRow(label = "Months", value = monthsText, onValueChange = onMonthsChange)
                StepperFieldRow(label = "Weeks", value = weeksText, onValueChange = onWeeksChange)
                StepperFieldRow(label = "Days", value = daysText, onValueChange = onDaysChange)
            }
        }
    }

    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Resulting date",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (errorMsg != null) {
                Text(
                    text = errorMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (resultDate != null) {
                Text(
                    text = resultDate.format(SHORT_DATE_FORMAT),
                    style = TextStyle(
                        fontFamily = textConfig.displayFontFamily,
                        fontFeatureSettings = textConfig.numberFeatureSettings,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = resultDate.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.getDefault()),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val calendarDelta = ChronoUnit.DAYS.between(startDate, resultDate)
                Text(
                    text = "Calendar offset: ${if (calendarDelta >= 0) "+" else ""}${formatLongCount(calendarDelta)} days",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AgeTabContent(
    birthDate: LocalDate,
    asOfDate: LocalDate,
    today: LocalDate,
    useGlass: Boolean,
    isDarkSurface: Boolean,
    onPickBirthDate: () -> Unit,
    onPickAsOfDate: () -> Unit,
    onSetAsOfToday: () -> Unit
) {
    val textConfig = MaterialTheme.calculatorTextConfig
    val ageResult = remember(birthDate, asOfDate) {
        DateCalculatorEngine.calculateAge(birthDate = birthDate, asOfDate = asOfDate)
    }

    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DateSelectorRow(
                label = "Birth date",
                date = birthDate,
                onClick = onPickBirthDate
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "As of date",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (asOfDate != today) {
                        TextButton(onClick = onSetAsOfToday) {
                            Text("Today")
                        }
                    }
                }
                OutlinedButton(
                    onClick = onPickAsOfDate,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(asOfDate.format(DATE_DISPLAY_FORMAT))
                }
            }
        }
    }

    DateToolCard(useGlass = useGlass, isDarkSurface = isDarkSurface) {
        when (ageResult) {
            is AgeResult.Error -> {
                Text(
                    text = ageResult.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            is AgeResult.Success -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (ageResult.isBirthdayToday) {
                        Text(
                            text = "Happy Birthday!",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Exact age",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatYmd(ageResult.years, ageResult.months, ageResult.days),
                        style = TextStyle(
                            fontFamily = textConfig.displayFontFamily,
                            fontFeatureSettings = textConfig.numberFeatureSettings,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                    DateStatRow(
                        label = "Total days lived",
                        value = formatLongCount(ageResult.totalDaysLived)
                    )
                    DateStatRow(
                        label = "Next birthday",
                        value = ageResult.nextBirthday.format(SHORT_DATE_FORMAT)
                    )
                    DateStatRow(
                        label = "Day of week",
                        value = ageResult.nextBirthdayDayOfWeek.getDisplayName(
                            JavaTextStyle.FULL,
                            Locale.getDefault()
                        )
                    )
                    DateStatRow(
                        label = "Countdown",
                        value = if (ageResult.isBirthdayToday) {
                            "Today"
                        } else {
                            "${formatLongCount(ageResult.daysUntilNextBirthday)} days"
                        },
                        emphasize = true
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    val currentInt = value.trim().toIntOrNull() ?: 0
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        FilledTonalButton(
            onClick = { onValueChange((currentInt - 1).coerceAtLeast(0).toString()) },
            modifier = Modifier.width(48.dp)
        ) {
            Text("\u2212", textAlign = TextAlign.Center)
        }
        OutlinedTextField(
            value = value,
            onValueChange = { next ->
                if (next.length <= 6 && next.all { it.isDigit() }) {
                    onValueChange(next)
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
            modifier = Modifier.width(88.dp)
        )
        FilledTonalButton(
            onClick = { onValueChange((currentInt + 1).coerceAtMost(99999).toString()) },
            modifier = Modifier.width(48.dp)
        ) {
            Text("+", textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DateSelectorRow(
    label: String,
    date: LocalDate,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(date.format(DATE_DISPLAY_FORMAT))
        }
    }
}

@Composable
private fun DateStatRow(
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
private fun DateToolCard(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalDatePickerModal(
    initialDate: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.toUtcMillis()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        onConfirm(millis.toUtcLocalDate())
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = pickerState)
    }
}

private fun LocalDate.toUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun parseNonNegativeInt(text: String): Int? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0
    val parsed = trimmed.toIntOrNull() ?: return null
    return parsed.takeIf { it >= 0 }
}

private fun formatLongCount(value: Long): String =
    String.format(Locale.getDefault(), "%,d", value)

private fun formatYmd(years: Int, months: Int, days: Int): String {
    val yLabel = if (years == 1) "year" else "years"
    val mLabel = if (months == 1) "month" else "months"
    val dLabel = if (days == 1) "day" else "days"
    return "$years $yLabel, $months $mLabel, $days $dLabel"
}

private fun formatWeekendDays(days: Set<DayOfWeek>): String {
    if (days.isEmpty()) return "None"
    return days.sorted().joinToString(", ") {
        it.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
    }
}
