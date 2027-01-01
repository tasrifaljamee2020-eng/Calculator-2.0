package com.tasri.calculator.engine

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class WeekendPreset(val label: String, val defaultDays: Set<DayOfWeek>) {
    FRI_SAT("Fri–Sat", setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)),
    SAT_SUN("Sat–Sun", setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)),
    CUSTOM("Custom", emptySet()),
}

data class WeekendConfig(
    val preset: WeekendPreset = WeekendPreset.FRI_SAT,
    val customDays: Set<DayOfWeek> = emptySet(),
) {
    /** [customDays] applies only to [WeekendPreset.CUSTOM]. */
    fun resolvedDays(): Set<DayOfWeek> =
        if (preset == WeekendPreset.CUSTOM) customDays.toSet() else preset.defaultDays
}

/** All counts are absolute values; [isNegative] records that start was after end. */
data class DateDifference(
    val start: LocalDate,
    val end: LocalDate,
    val isNegative: Boolean,
    val includesEndDay: Boolean,
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val totalWeeks: Long,
    val remainingDaysAfterWeeks: Int,
    val weekendDays: Long,
    /** Holidays inside the range that do not already fall on a weekend. */
    val holidayDaysExcluded: Long,
    val workingDays: Long,
    /** True above 500 years. Results are still computed; the UI may warn. */
    val isExtremeSpan: Boolean,
)

sealed interface AgeResult {
    data class Success(
        val years: Int,
        val months: Int,
        val days: Int,
        val totalDaysLived: Long,
        /** Equals the as-of date when the birthday is today. */
        val nextBirthday: LocalDate,
        val daysUntilNextBirthday: Long,
        val nextBirthdayDayOfWeek: DayOfWeek,
        val isBirthdayToday: Boolean,
    ) : AgeResult

    data class Error(val message: String) : AgeResult
}

object DateCalculatorEngine {

    private const val EXTREME_SPAN_MONTHS = 500L * 12

    /**
     * Counts from the earlier date (included) to the later date, which is included only
     * when [includeEndDay] is true. Reversed input gives the same counts.
     */
    fun differenceBetween(
        start: LocalDate,
        end: LocalDate,
        includeEndDay: Boolean = false,
        weekendConfig: WeekendConfig = WeekendConfig(),
        holidays: Set<LocalDate> = emptySet(),
    ): DateDifference {
        val isNegative = start.isAfter(end)
        val first = if (isNegative) end else start
        val last = if (isNegative) start else end

        val totalDays = ChronoUnit.DAYS.between(first, last) + if (includeEndDay) 1 else 0
        val periodEnd = if (includeEndDay && last != LocalDate.MAX) last.plusDays(1) else last
        val period = Period.between(first, periodEnd)

        val weekend = weekendConfig.resolvedDays()
        val weekendDays = countWeekendDays(first, totalDays, weekend)

        val firstEpochDay = first.toEpochDay()
        val endEpochDay = firstEpochDay + totalDays // exclusive
        val holidayDays = holidays.count {
            it.toEpochDay() >= firstEpochDay &&
                it.toEpochDay() < endEpochDay &&
                it.dayOfWeek !in weekend
        }.toLong()

        val spanMonths = period.toTotalMonths()

        return DateDifference(
            start = start,
            end = end,
            isNegative = isNegative,
            includesEndDay = includeEndDay,
            years = period.years,
            months = period.months,
            days = period.days,
            totalDays = totalDays,
            totalWeeks = totalDays / 7,
            remainingDaysAfterWeeks = (totalDays % 7).toInt(),
            weekendDays = weekendDays,
            holidayDaysExcluded = holidayDays,
            workingDays = totalDays - weekendDays - holidayDays,
            isExtremeSpan = spanMonths > EXTREME_SPAN_MONTHS ||
                (spanMonths == EXTREME_SPAN_MONTHS && period.days > 0),
        )
    }

    /**
     * Years and months are applied together, so month-end clamping happens only once.
     * Weeks and days are applied after that.
     */
    fun shiftDate(
        start: LocalDate,
        years: Int = 0,
        months: Int = 0,
        weeks: Int = 0,
        days: Int = 0,
    ): LocalDate = start
        .plusMonths(years * 12L + months)
        .plusDays(weeks * 7L + days)

    /**
     * Moves [businessDays] working days from [start], not counting [start] itself.
     * Zero returns [start] unchanged, even if it is not a working day.
     *
     * @throws IllegalArgumentException if every day of the week is a weekend day.
     */
    fun addBusinessDays(
        start: LocalDate,
        businessDays: Int,
        weekendConfig: WeekendConfig = WeekendConfig(),
        holidays: Set<LocalDate> = emptySet(),
    ): LocalDate {
        if (businessDays == 0) return start
        val weekend = weekendConfig.resolvedDays()
        require(weekend.size < 7) { "At least one day of the week must be a working day" }

        val step = if (businessDays > 0) 1L else -1L
        var cursor = start
        var pending = abs(businessDays.toLong())
        while (pending > 0) {
            val next = advanceIgnoringHolidays(cursor, pending, step, weekend)
            val from = cursor.toEpochDay()
            val to = next.toEpochDay()
            // Each weekday holiday just passed over must be made up by one more day.
            pending = holidays.count {
                val day = it.toEpochDay()
                val passed = if (step > 0) day > from && day <= to else day < from && day >= to
                passed && it.dayOfWeek !in weekend
            }.toLong()
            cursor = next
        }
        return cursor
    }

    /**
     * A Feb 29 birthday is observed on Feb 28 in non-leap years.
     */
    fun calculateAge(birthDate: LocalDate, asOfDate: LocalDate = LocalDate.now()): AgeResult {
        if (birthDate.isAfter(asOfDate)) {
            return AgeResult.Error("Birth date cannot be after the as-of date")
        }
        // withYear clamps Feb 29 to Feb 28 when the target year is not a leap year.
        val thisYear = birthDate.withYear(asOfDate.year)
        val next = if (thisYear.isBefore(asOfDate)) birthDate.withYear(asOfDate.year + 1) else thisYear
        val isBirthdayToday = next == asOfDate

        // Period alone reports 11m 30d on a clamped Feb 28 birthday.
        val age = if (isBirthdayToday) {
            Period.ofYears(asOfDate.year - birthDate.year)
        } else {
            Period.between(birthDate, asOfDate)
        }

        return AgeResult.Success(
            years = age.years,
            months = age.months,
            days = age.days,
            totalDaysLived = ChronoUnit.DAYS.between(birthDate, asOfDate),
            nextBirthday = next,
            daysUntilNextBirthday = ChronoUnit.DAYS.between(asOfDate, next),
            nextBirthdayDayOfWeek = next.dayOfWeek,
            isBirthdayToday = isBirthdayToday,
        )
    }

    /** O(1): whole weeks by multiplication, then at most 6 leftover days. */
    private fun countWeekendDays(first: LocalDate, dayCount: Long, weekend: Set<DayOfWeek>): Long {
        var count = (dayCount / 7) * weekend.size
        for (offset in 0L until dayCount % 7) {
            if (first.dayOfWeek.plus(offset) in weekend) count++
        }
        return count
    }

    private fun advanceIgnoringHolidays(
        from: LocalDate,
        workingDays: Long,
        step: Long,
        weekend: Set<DayOfWeek>,
    ): LocalDate {
        val perWeek = 7 - weekend.size
        val fullWeeks = (workingDays - 1) / perWeek
        var date = from.plusDays(step * fullWeeks * 7)
        var remaining = workingDays - fullWeeks * perWeek
        while (remaining > 0) {
            date = date.plusDays(step)
            if (date.dayOfWeek !in weekend) remaining--
        }
        return date
    }
}
