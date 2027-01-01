package com.tasri.calculator.engine

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DateCalculatorEngineTest {

    private val engine = DateCalculatorEngine
    private val friSat = WeekendConfig(WeekendPreset.FRI_SAT)
    private val satSun = WeekendConfig(WeekendPreset.SAT_SUN)
    private val custom = WeekendConfig(
        WeekendPreset.CUSTOM,
        setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
    )

    private fun date(text: String) = LocalDate.parse(text)

    private fun age(birth: String, asOf: String) =
        engine.calculateAge(date(birth), date(asOf)) as AgeResult.Success

    @Test
    fun sameDate() {
        val monday = date("2024-01-01")
        val exclusive = engine.differenceBetween(monday, monday)
        assertEquals(0L, exclusive.totalDays)
        assertEquals(0L, exclusive.workingDays)
        assertFalse(exclusive.isNegative)

        val inclusive = engine.differenceBetween(monday, monday, includeEndDay = true)
        assertEquals(1L, inclusive.totalDays)
        assertEquals(1, inclusive.days)
        assertEquals(1L, inclusive.workingDays)
    }

    @Test
    fun reversedDatesMatchForwardCounts() {
        val forward = engine.differenceBetween(date("2024-01-10"), date("2024-03-15"))
        val reversed = engine.differenceBetween(date("2024-03-15"), date("2024-01-10"))

        assertTrue(reversed.isNegative)
        assertEquals(0, reversed.years)
        assertEquals(2, reversed.months)
        assertEquals(5, reversed.days)
        assertEquals(65L, reversed.totalDays)
        assertEquals(9L, reversed.totalWeeks)
        assertEquals(2, reversed.remainingDaysAfterWeeks)
        assertEquals(
            forward,
            reversed.copy(start = forward.start, end = forward.end, isNegative = false),
        )
    }

    @Test
    fun leapYearSpans() {
        val leap = engine.differenceBetween(date("2024-02-28"), date("2024-03-01"))
        val common = engine.differenceBetween(date("2023-02-28"), date("2023-03-01"))
        assertEquals(2L, leap.totalDays)
        assertEquals(1L, common.totalDays)
    }

    @Test
    fun includeEndDayCompletesAMonth() {
        val result = engine.differenceBetween(
            date("2024-01-01"), date("2024-01-31"), includeEndDay = true,
        )
        assertEquals(1, result.months)
        assertEquals(0, result.days)
        assertEquals(31L, result.totalDays)
    }

    @Test
    fun weekendPresets() {
        // Monday to Friday, end included.
        fun weekends(config: WeekendConfig) = engine.differenceBetween(
            date("2024-01-01"), date("2024-01-05"), true, config,
        ).weekendDays

        assertEquals(1L, weekends(friSat))
        assertEquals(0L, weekends(satSun))
        assertEquals(3L, weekends(custom))
        assertEquals(0L, weekends(WeekendConfig(WeekendPreset.CUSTOM)))
    }

    @Test
    fun workingDaysMatchBruteForce() {
        val holidays = setOf(
            date("2024-01-03"), date("2024-01-05"), date("2024-01-07"),
            date("2024-01-20"), date("2024-02-29"),
        )
        for (config in listOf(friSat, satSun, custom)) {
            val weekend = config.resolvedDays()
            for (startOffset in 0L..13L) {
                for (length in 0L..70L) {
                    for (includeEnd in listOf(false, true)) {
                        val start = date("2024-01-01").plusDays(startOffset)
                        val end = start.plusDays(length)
                        val last = if (includeEnd) end else end.minusDays(1)
                        var expected = 0L
                        var day = start
                        while (!day.isAfter(last)) {
                            if (day.dayOfWeek !in weekend && day !in holidays) expected++
                            day = day.plusDays(1)
                        }
                        val actual =
                            engine.differenceBetween(start, end, includeEnd, config, holidays)
                        assertEquals("$start..$end $includeEnd", expected, actual.workingDays)
                    }
                }
            }
        }
    }

    @Test
    fun largeSpanUsesExactWeekMath() {
        // 800 years is two Gregorian cycles of 146097 days (20871 weeks) each.
        val result = engine.differenceBetween(date("2000-01-01"), date("2800-01-01"))
        assertEquals(292_194L, result.totalDays)
        assertEquals(83_484L, result.weekendDays)
        assertEquals(208_710L, result.workingDays)
        assertTrue(result.isExtremeSpan)

        assertFalse(engine.differenceBetween(date("2000-01-01"), date("2500-01-01")).isExtremeSpan)
        assertTrue(engine.differenceBetween(LocalDate.MAX, LocalDate.MIN, true).isNegative)
    }

    @Test
    fun holidaysAreNotDoubleCounted() {
        val holidays = setOf(
            date("2024-01-05"), // Friday, already a weekend day
            date("2024-01-03"), // Wednesday
            date("2024-01-08"), // the excluded end date
            date("2024-02-01"), // outside the range
        )
        val result = engine.differenceBetween(
            date("2024-01-01"), date("2024-01-08"), weekendConfig = friSat, holidays = holidays,
        )
        assertEquals(2L, result.weekendDays)
        assertEquals(1L, result.holidayDaysExcluded)
        assertEquals(4L, result.workingDays)
    }

    @Test
    fun shiftDateClampsMonthEnds() {
        val leapDay = date("2024-02-29")
        assertEquals(date("2025-02-28"), engine.shiftDate(leapDay, years = 1))
        assertEquals(date("2028-02-29"), engine.shiftDate(leapDay, years = 4))
        assertEquals(date("2023-02-28"), engine.shiftDate(leapDay, years = -1))
        assertEquals(date("2025-03-29"), engine.shiftDate(leapDay, years = 1, months = 1))
        assertEquals(leapDay, engine.shiftDate(date("2024-01-31"), months = 1))
        assertEquals(date("2024-01-11"), engine.shiftDate(date("2024-01-01"), weeks = 1, days = 3))
    }

    @Test
    fun addBusinessDaysBothDirections() {
        val thursday = date("2024-01-04")
        val sunday = date("2024-01-07")
        assertEquals(sunday, engine.addBusinessDays(thursday, 1, friSat))
        assertEquals(thursday, engine.addBusinessDays(sunday, -1, friSat))
        assertEquals(date("2024-01-08"), engine.addBusinessDays(thursday, 1, friSat, setOf(sunday)))
        assertEquals(
            sunday,
            engine.addBusinessDays(thursday, 1, friSat, setOf(date("2024-01-05"))),
        )
        assertEquals(date("2024-01-08"), engine.addBusinessDays(date("2024-01-05"), 1, satSun))
        assertEquals(date("2024-01-05"), engine.addBusinessDays(date("2024-01-08"), -1, satSun))
        assertEquals(thursday, engine.addBusinessDays(thursday, 0, friSat))
        assertEquals(
            date("2024-01-01").plusWeeks(100),
            engine.addBusinessDays(date("2024-01-01"), 500, satSun),
        )
    }

    @Test
    fun addBusinessDaysMatchesBruteForce() {
        val holidays = (0L..40L step 3).map { date("2023-12-15").plusDays(it) }.toSet()
        for (config in listOf(friSat, satSun, custom)) {
            val weekend = config.resolvedDays()
            for (count in -30..30) {
                val start = date("2024-01-01")
                var expected = start
                var remaining = kotlin.math.abs(count)
                while (remaining > 0) {
                    expected = expected.plusDays(if (count > 0) 1 else -1)
                    if (expected.dayOfWeek !in weekend && expected !in holidays) remaining--
                }
                assertEquals(
                    "$config $count",
                    expected,
                    engine.addBusinessDays(start, count, config, holidays),
                )
            }
        }
    }

    @Test
    fun addBusinessDaysRejectsAllWeekend() {
        val never = WeekendConfig(WeekendPreset.CUSTOM, DayOfWeek.entries.toSet())
        assertThrows(IllegalArgumentException::class.java) {
            engine.addBusinessDays(date("2024-01-01"), 1, never)
        }
    }

    @Test
    fun ageBeforeBirthday() {
        val result = age("1990-06-15", "2024-06-14")
        assertEquals(33, result.years)
        assertEquals(11, result.months)
        assertEquals(30, result.days)
        assertEquals(12_418L, result.totalDaysLived)
        assertEquals(date("2024-06-15"), result.nextBirthday)
        assertEquals(1L, result.daysUntilNextBirthday)
        assertEquals(DayOfWeek.SATURDAY, result.nextBirthdayDayOfWeek)
        assertFalse(result.isBirthdayToday)
    }

    @Test
    fun leapDayBirthdayInCommonYear() {
        val eve = age("2000-02-29", "2025-02-27")
        assertEquals(1L, eve.daysUntilNextBirthday)
        assertEquals(24, eve.years)

        val observed = age("2000-02-29", "2025-02-28")
        assertTrue(observed.isBirthdayToday)
        assertEquals(25, observed.years)
        assertEquals(0, observed.months)
        assertEquals(0, observed.days)
        assertEquals(0L, observed.daysUntilNextBirthday)

        val after = age("2000-02-29", "2025-03-01")
        assertEquals(25, after.years)
        assertEquals(0, after.months)
        assertEquals(1, after.days)
        assertEquals(date("2026-02-28"), after.nextBirthday)
        assertEquals(364L, after.daysUntilNextBirthday)
    }

    @Test
    fun leapDayBirthdayReturnsToFeb29() {
        val result = age("2000-02-29", "2027-03-01")
        assertEquals(date("2028-02-29"), result.nextBirthday)
        assertEquals(365L, result.daysUntilNextBirthday)
        assertEquals(DayOfWeek.TUESDAY, result.nextBirthdayDayOfWeek)
        assertTrue(age("2000-02-29", "2024-02-29").isBirthdayToday)
    }

    @Test
    fun futureBirthDateIsError() {
        val result = engine.calculateAge(date("2025-01-02"), date("2025-01-01"))
        assertTrue(result is AgeResult.Error)
    }
}
