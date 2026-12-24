package com.tasri.calculator.engine

import java.math.BigDecimal
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class UnitConverterTest {

    private val m = "\u2212"

    private fun unit(id: String): UnitDef = UnitConverter.find(id) ?: error("no unit $id")

    private fun conv(from: String, to: String, value: String): BigDecimal =
        UnitConverter.convert(unit(from), unit(to), BigDecimal(value))

    /** Exact equality of numeric value (scale ignored). */
    private fun assertExact(expected: String, actual: BigDecimal) {
        assertEquals("expected $expected but was ${actual.toPlainString()}", 0, BigDecimal(expected).compareTo(actual))
    }

    private fun assertExact(expected: String, from: String, to: String, value: String) =
        assertExact(expected, conv(from, to, value))

    /** |actual - expected| <= 1e-digits * max(1, |expected|). */
    private fun assertClose(expected: String, actual: BigDecimal, digits: Int = 25) {
        val e = BigDecimal(expected)
        val tolerance = BigDecimal.ONE.movePointLeft(digits).multiply(e.abs().max(BigDecimal.ONE))
        assertTrue("expected $expected but was ${actual.toPlainString()}", actual.subtract(e).abs() <= tolerance)
    }

    // ---------------------------------------------------------------- catalogue

    @Test fun categoriesAndUnitCountsMatchTheSpecification() {
        assertEquals(
            listOf("LENGTH", "WEIGHT", "TEMPERATURE", "AREA", "VOLUME", "SPEED", "DATA", "TIME"),
            UnitConverter.categories.map { it.name }
        )
        val expected = mapOf(
            UnitCategory.LENGTH to listOf("mm", "cm", "m", "km", "in", "ft", "yd", "mi"),
            UnitCategory.WEIGHT to listOf("mg", "g", "kg", "t", "oz", "lb", "tola"),
            UnitCategory.TEMPERATURE to listOf("\u00B0C", "\u00B0F", "K"),
            UnitCategory.AREA to listOf("mm\u00B2", "cm\u00B2", "m\u00B2", "km\u00B2", "ft\u00B2", "acre", "ha", "shotok", "katha", "bigha"),
            UnitCategory.VOLUME to listOf("mL", "L", "tsp", "tbsp", "cup", "fl oz", "gal"),
            UnitCategory.SPEED to listOf("km/h", "mph", "m/s", "kn"),
            UnitCategory.DATA to listOf("bit", "B", "KB", "KiB", "MB", "MiB", "GB", "GiB", "TB", "TiB"),
            UnitCategory.TIME to listOf("ms", "s", "min", "hr", "day", "week", "year")
        )
        for ((category, symbols) in expected) assertEquals(category.name, symbols, UnitConverter.units(category).map { it.symbol })
    }

    @Test fun idsAreUniqueStableAndFindable() {
        val all = UnitConverter.categories.flatMap { UnitConverter.units(it) }
        assertEquals(56, all.size)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        for (u in all) {
            assertSame(u, UnitConverter.find(u.id))
            assertTrue(u.id, u.id.startsWith(u.category.name.lowercase() + "."))
            assertTrue(u.name.isNotBlank() && u.symbol.isNotBlank())
        }
        assertEquals(null, UnitConverter.find("length.parsec"))
        assertEquals(null, UnitConverter.find(""))
    }

    @Test fun everyCategoryHasSensibleDefaults() {
        for (c in UnitConverter.categories) {
            val (from, to) = UnitConverter.defaults(c)
            assertEquals(c, from.category)
            assertEquals(c, to.category)
            assertTrue(from !== to)
        }
    }

    // ---------------------------------------------------------------- length

    @Test fun length() {
        assertExact("2.54", "length.in", "length.cm", "1")
        assertExact("12", "length.ft", "length.in", "1")
        assertExact("3", "length.yd", "length.ft", "1")
        assertExact("5280", "length.mi", "length.ft", "1")
        assertExact("1.609344", "length.mi", "length.km", "1")
        assertExact("1000", "length.km", "length.m", "1")
        assertExact("1", "length.cm", "length.m", "100")
        assertExact("0.001", "length.mm", "length.m", "1")
        assertExact("160.9344", "length.mi", "length.m", "0.1")
        assertExact("304.8", "length.ft", "length.mm", "1")
        assertExact("72", "length.m", "length.in", "1.8288")
    }

    // ---------------------------------------------------------------- weight

    @Test fun weight() {
        assertExact("453.59237", "weight.lb", "weight.g", "1")
        assertExact("16", "weight.lb", "weight.oz", "1")
        assertExact("28.349523125", "weight.oz", "weight.g", "1")
        assertExact("1000", "weight.kg", "weight.g", "1")
        assertExact("1000", "weight.t", "weight.kg", "1")
        assertExact("0.001", "weight.mg", "weight.g", "1")
        assertExact("1000", "weight.g", "weight.mg", "1")
    }

    @Test fun tolaAndVori() {
        assertExact("11.6638038", "weight.tola", "weight.g", "1")
        assertExact("116.638038", "weight.tola", "weight.g", "10")
        assertClose("85.73532418300795", conv("weight.kg", "weight.tola", "1"), 13)
        assertExact("2", "weight.g", "weight.tola", "23.3276076")
    }

    // ---------------------------------------------------------------- temperature (affine)

    @Test fun temperatureIsExact() {
        assertExact("212", "temperature.c", "temperature.f", "100")
        assertExact("32", "temperature.c", "temperature.f", "0")
        assertExact("-40", "temperature.f", "temperature.c", "-40")
        assertExact("0", "temperature.f", "temperature.c", "32")
        assertExact("100", "temperature.f", "temperature.c", "212")
        assertExact("98.6", "temperature.c", "temperature.f", "37")
        assertExact("37", "temperature.f", "temperature.c", "98.6")
        assertExact("-273.15", "temperature.k", "temperature.c", "0")
        assertExact("0", "temperature.k", "temperature.c", "273.15")
        assertExact("273.15", "temperature.c", "temperature.k", "0")
        assertExact("373.15", "temperature.c", "temperature.k", "100")
        assertExact("273.15", "temperature.f", "temperature.k", "32")
        assertExact("80.33", "temperature.k", "temperature.f", "300")
        assertExact("-459.67", "temperature.k", "temperature.f", "0")
    }

    @Test fun temperatureIsAffineNotProportional() {
        // 0 °C is not 0 °F, and doubling °C does not double °F.
        assertTrue(conv("temperature.c", "temperature.f", "0").signum() != 0)
        val a = conv("temperature.c", "temperature.f", "10")
        val b = conv("temperature.c", "temperature.f", "20")
        assertExact("50", a)
        assertExact("68", b)
        assertTrue(b.compareTo(a.multiply(BigDecimal(2))) != 0)
        assertExact("18", b.subtract(a))                      // a 10 degree step is 18 degrees Fahrenheit
    }

    @Test fun temperatureRoundTripsExactlyWhenTheTrueResultsTerminate() {
        // Starting from °C or K every intermediate value is a terminating decimal, so there is no rounding at all.
        // (Starting from an arbitrary °F value is not: 0 °F is -160/9 °C, which only fits in 32 digits.)
        for (v in listOf("-40", "0", "36.6", "100", "451", "-273.15", "12345.678")) {
            for (pair in listOf("temperature.c" to "temperature.f", "temperature.c" to "temperature.k", "temperature.k" to "temperature.f")) {
                val there = conv(pair.first, pair.second, v)
                val back = UnitConverter.convert(unit(pair.second), unit(pair.first), there)
                assertExact(v, back)
            }
        }
    }

    // ---------------------------------------------------------------- area (incl. Bangladeshi units)

    @Test fun area() {
        assertExact("43560", "area.acre", "area.sqft", "1")
        assertExact("100", "area.acre", "area.shotok", "1")
        assertExact("10000", "area.hectare", "area.sqm", "1")
        assertExact("10000", "area.sqm", "area.sqcm", "1")
        assertExact("100", "area.sqkm", "area.hectare", "1")
        assertExact("1000000", "area.sqm", "area.sqmm", "1")
        assertExact("0.40468564224", "area.acre", "area.hectare", "1")
        assertExact("0.09290304", "area.sqft", "area.sqm", "1")
    }

    @Test fun shotokKathaBigha() {
        assertExact("435.6", "area.shotok", "area.sqft", "1")
        assertExact("720", "area.katha", "area.sqft", "1")
        assertExact("14400", "area.bigha", "area.sqft", "1")
        assertExact("20", "area.bigha", "area.katha", "1")
        assertExact("66.8901888", "area.katha", "area.sqm", "1")
        assertExact("1337.803776", "area.bigha", "area.sqm", "1")
        assertExact("1", "area.sqft", "area.katha", "720")
        assertClose("1.6528925619834710743801652892562", conv("area.katha", "area.shotok", "1"), 28)
    }

    // ---------------------------------------------------------------- volume (US customary)

    @Test fun volume() {
        assertExact("128", "volume.gal", "volume.floz", "1")
        assertExact("16", "volume.gal", "volume.cup", "1")
        assertExact("16", "volume.cup", "volume.tbsp", "1")
        assertExact("3", "volume.tbsp", "volume.tsp", "1")
        assertExact("2", "volume.floz", "volume.tbsp", "1")
        assertExact("768", "volume.gal", "volume.tsp", "1")
        assertExact("3785.411784", "volume.gal", "volume.ml", "1")
        assertExact("3.785411784", "volume.gal", "volume.l", "1")
        assertExact("1000", "volume.l", "volume.ml", "1")
        assertExact("236.5882365", "volume.cup", "volume.ml", "1")
        assertExact("4.92892159375", "volume.tsp", "volume.ml", "1")
        assertExact("29.5735295625", "volume.floz", "volume.ml", "1")
    }

    // ---------------------------------------------------------------- speed

    @Test fun speed() {
        assertExact("10", "speed.kmh", "speed.ms", "36")
        assertExact("36", "speed.ms", "speed.kmh", "10")
        assertExact("0.44704", "speed.mph", "speed.ms", "1")
        assertExact("96.56064", "speed.mph", "speed.kmh", "60")
        assertExact("1.852", "speed.kn", "speed.kmh", "1")
        assertExact("1", "speed.kn", "speed.kn", "1")
        assertClose("62.1371192237334", conv("speed.kmh", "speed.mph", "100"), 13)
        assertExact("100", "speed.kmh", "speed.kmh", "100")
    }

    // ---------------------------------------------------------------- data

    @Test fun data() {
        assertExact("8", "data.byte", "data.bit", "1")
        assertExact("1", "data.bit", "data.byte", "8")
        assertExact("1024", "data.kib", "data.byte", "1")
        assertExact("1000", "data.kb", "data.byte", "1")
        assertExact("1024", "data.gib", "data.mib", "1")
        assertExact("1024", "data.tib", "data.gib", "1")
        assertExact("1000", "data.mb", "data.kb", "1")
        assertExact("1073741824", "data.gib", "data.byte", "1")
        assertExact("0.931322574615478515625", "data.gb", "data.gib", "1")
        assertExact("953.67431640625", "data.gb", "data.mib", "1")
        assertExact("1099511627776", "data.tib", "data.byte", "1")
        assertExact("8000000000", "data.gb", "data.bit", "1")
    }

    // ---------------------------------------------------------------- time

    @Test fun time() {
        assertExact("60", "time.hr", "time.min", "1")
        assertExact("24", "time.day", "time.hr", "1")
        assertExact("7", "time.week", "time.day", "1")
        assertExact("365.25", "time.year", "time.day", "1")
        assertExact("86400", "time.day", "time.s", "1")
        assertExact("1000", "time.s", "time.ms", "1")
        assertExact("1.5", "time.min", "time.hr", "90")
        assertExact("31557600", "time.year", "time.s", "1")
        assertExact("604800", "time.week", "time.s", "1")
    }

    // ---------------------------------------------------------------- general behaviour

    @Test fun identityZeroAndNegatives() {
        for (c in UnitConverter.categories) for (u in UnitConverter.units(c)) {
            assertExact("12.5", UnitConverter.convert(u, u, BigDecimal("12.5")))
            if (c != UnitCategory.TEMPERATURE) {               // zero is zero in every proportional unit
                assertExact("0", UnitConverter.convert(u, UnitConverter.units(c).last(), BigDecimal.ZERO))
            }
        }
        assertExact("-304.8", "length.ft", "length.mm", "-1")
        assertExact("0", "length.km", "length.mi", "0")
        assertExact("0", "weight.kg", "weight.lb", "0.000")
    }

    @Test fun differentCategoriesAreRejected() {
        try {
            UnitConverter.convert(unit("length.m"), unit("weight.kg"), BigDecimal.ONE)
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
        }
        assertEquals(
            ConversionResult.Failure("Units are not compatible"),
            UnitConverter.convertExpression("5", unit("length.m"), unit("time.s"))
        )
    }

    @Test fun roundTripsStayWithinThirtyTwoDigitPrecision() {
        val random = Random(17)
        for (category in UnitConverter.categories) {
            val units = UnitConverter.units(category)
            for (a in units) for (b in units) repeat(5) {
                val value = BigDecimal(random.nextInt(2_000_000_000) - 1_000_000_000).movePointLeft(random.nextInt(8))
                val there = UnitConverter.convert(a, b, value)
                val back = UnitConverter.convert(b, a, there)
                val tolerance = BigDecimal.ONE.movePointLeft(24).multiply(value.abs().max(BigDecimal.ONE))
                assertTrue("${a.id} -> ${b.id} -> ${a.id} of $value gave ${back.toPlainString()}", back.subtract(value).abs() <= tolerance)
            }
        }
    }

    @Test fun conversionsAreTransitive() {
        val random = Random(18)
        for (category in UnitConverter.categories) {
            val units = UnitConverter.units(category)
            repeat(200) {
                val a = units[random.nextInt(units.size)]
                val b = units[random.nextInt(units.size)]
                val c = units[random.nextInt(units.size)]
                val value = BigDecimal(random.nextInt(1_000_000) + 1).movePointLeft(random.nextInt(5))
                val direct = UnitConverter.convert(a, c, value)
                val viaB = UnitConverter.convert(b, c, UnitConverter.convert(a, b, value))
                val tolerance = BigDecimal.ONE.movePointLeft(24).multiply(direct.abs().max(BigDecimal.ONE))
                assertTrue("${a.id} ${b.id} ${c.id}", direct.subtract(viaB).abs() <= tolerance)
            }
        }
    }

    @Test fun linearUnitsScaleLinearly() {
        val random = Random(19)
        for (category in UnitConverter.categories.filter { it != UnitCategory.TEMPERATURE }) {
            val units = UnitConverter.units(category)
            repeat(100) {
                val a = units[random.nextInt(units.size)]
                val b = units[random.nextInt(units.size)]
                val x = BigDecimal(random.nextInt(100_000) + 1).movePointLeft(2)
                val one = UnitConverter.convert(a, b, x)
                val three = UnitConverter.convert(a, b, x.multiply(BigDecimal(3)))
                val tolerance = BigDecimal.ONE.movePointLeft(24).multiply(three.abs().max(BigDecimal.ONE))
                assertTrue(three.subtract(one.multiply(BigDecimal(3))).abs() <= tolerance)
            }
        }
    }

    @Test fun veryLargeAndVerySmallValuesWork() {
        assertExact("1E+30", "length.km", "length.m", "1E27")
        assertExact("1E-30", "length.m", "length.km", "1E-27")
        assertTrue(conv("time.year", "time.ms", "1E50").signum() > 0)
        assertClose("3.1557600000000000000000000000E+60", conv("time.year", "time.ms", "1E50"), 24)
    }

    @Test fun inputsWithMoreThanThirtyTwoDigitsAreRoundedNotRejected() {
        val result = UnitConverter.convert(unit("length.m"), unit("length.cm"), BigDecimal("1.2345678901234567890123456789012345678901234567890"))
        assertTrue(result.precision() <= 32)
        assertClose("123.45678901234567890123456789012", result, 28)
    }

    // ---------------------------------------------------------------- expressions

    @Test fun expressionsAreEvaluatedBeforeConverting() {
        val r = UnitConverter.convertExpression("3\u00D7450", unit("length.cm"), unit("length.m")) as ConversionResult.Success
        assertExact("13.5", r.value)
        assertEquals("13.5", r.text)
        val bigger = UnitConverter.convertExpression("3\u00D7450", unit("length.m"), unit("length.cm")) as ConversionResult.Success
        assertEquals("135000", bigger.text)
        assertExact("135000", bigger.value)
    }

    @Test fun expressionsUseTheFullCalculatorSyntax() {
        fun text(expr: String, from: String, to: String) =
            (UnitConverter.convertExpression(expr, unit(from), unit(to)) as ConversionResult.Success).text
        assertEquals("16.5346696638658", text("(2+3)\u00D71.5", "weight.kg", "weight.lb"))
        assertEquals("16.5346696638658", text("7.5", "weight.kg", "weight.lb"))
        assertEquals("2", text("1+1", "length.m", "length.m"))
        assertEquals("212", text("50\u00D72", "temperature.c", "temperature.f"))
        assertEquals("10", text("36", "speed.kmh", "speed.ms"))
        assertEquals("100", text("sqrt(100)\u00D710", "length.cm", "length.cm"))
        assertEquals("${m}40", text("${m}40", "temperature.c", "temperature.f"))
        assertEquals("1", text("200%\u00F72", "length.m", "length.m"))
        assertEquals("1.5", text("90", "time.min", "time.hr"))
        assertEquals("2.54", text("1", "length.in", "length.cm"))
    }

    @Test fun badExpressionsFailInsteadOfThrowing() {
        fun failure(expr: String) = UnitConverter.convertExpression(expr, unit("length.m"), unit("length.ft")) as ConversionResult.Failure
        assertEquals("Format error", failure("").message)
        assertEquals("Format error", failure("3\u00D7").message)
        assertEquals("Format error", failure("abc").message)
        assertEquals("Can't divide by 0", failure("1\u00F70").message)
        assertEquals("Domain error", failure("sqrt(${m}4)").message)
    }

    @Test fun expressionResultsUseTheCalculatorDisplayFormat() {
        fun text(expr: String, from: String, to: String) =
            (UnitConverter.convertExpression(expr, unit(from), unit(to)) as ConversionResult.Success).text
        assertEquals("0.000001", text("1", "length.mm", "length.km"))               // 1E-6 is still written out
        assertEquals("1E${m}7", text("0.1", "length.mm", "length.km"))              // below that: scientific, with U+2212
        assertEquals("1E15", text("1E9", "length.km", "length.mm"))                // 10^15 and up: scientific
        assertEquals("0.931322574615479", text("1", "data.gb", "data.gib"))          // 15 significant digits, rounded half up
    }

    // ---------------------------------------------------------------- all units at once

    @Test fun convertToAllListsEveryUnitInOrder() {
        val rows = UnitConverter.convertToAll(unit("length.m"), BigDecimal.ONE)
        assertEquals(UnitConverter.units(UnitCategory.LENGTH), rows.map { it.unit })
        fun row(id: String) = rows.first { it.unit.id == id }
        assertExact("1000", row("length.mm").value)
        assertExact("100", row("length.cm").value)
        assertExact("1", row("length.m").value)
        assertExact("0.001", row("length.km").value)
        assertClose("39.37007874015748031496062992126", row("length.in").value, 28)
        assertEquals("100", row("length.cm").text)
        assertEquals("1", row("length.m").text)
    }

    @Test fun convertToAllWorksForEveryCategoryAndKeepsTheSourceRow() {
        for (category in UnitConverter.categories) for (source in UnitConverter.units(category)) {
            val rows = UnitConverter.convertToAll(source, BigDecimal("7.25"))
            assertEquals(UnitConverter.units(category).size, rows.size)
            assertExact("7.25", rows.first { it.unit === source }.value)
            assertTrue(rows.all { it.text.isNotBlank() })
        }
    }

    @Test fun convertExpressionToAll() {
        val ok = UnitConverter.convertExpressionToAll("3\u00D7450", unit("length.cm")) as ConversionListResult.Success
        assertExact("1350", ok.input)
        assertEquals(8, ok.rows.size)
        assertEquals("13.5", ok.rows.first { it.unit.id == "length.m" }.text)
        assertEquals("1350", ok.rows.first { it.unit.id == "length.cm" }.text)
        assertEquals("13500", ok.rows.first { it.unit.id == "length.mm" }.text)
        val bad = UnitConverter.convertExpressionToAll("5\u00F70", unit("length.cm")) as ConversionListResult.Failure
        assertEquals("Can't divide by 0", bad.message)
    }

    @Test fun temperatureToAll() {
        val rows = UnitConverter.convertToAll(unit("temperature.c"), BigDecimal(100))
        assertEquals(listOf("100", "212", "373.15"), rows.map { it.text })
    }

    // ---------------------------------------------------------------- feet and inches

    @Test fun feetAndInchesToCentimeters() {
        assertExact("170.18", UnitConverter.feetInchesToCm(BigDecimal(5), BigDecimal(7)))
        assertExact("30.48", UnitConverter.feetInchesToCm(BigDecimal(1), BigDecimal.ZERO))
        assertExact("2.54", UnitConverter.feetInchesToCm(BigDecimal.ZERO, BigDecimal.ONE))
        assertExact("182.88", UnitConverter.feetInchesToCm(BigDecimal(6), BigDecimal.ZERO))
        assertExact("171.45", UnitConverter.feetInchesToCm(BigDecimal(5), BigDecimal("7.5")))
        assertExact("0", UnitConverter.feetInchesToCm(BigDecimal.ZERO, BigDecimal.ZERO))
        assertExact("-170.18", UnitConverter.feetInchesToCm(BigDecimal(-5), BigDecimal(-7)))
    }

    @Test fun centimetersToFeetAndInches() {
        val exact = UnitConverter.cmToFeetInches(BigDecimal("170.18"))
        assertExact("5", exact.feet)
        assertExact("7", exact.inches)
        assertFalse(exact.isNegative)

        val six = UnitConverter.cmToFeetInches(BigDecimal("182.88"))
        assertExact("6", six.feet)
        assertExact("0", six.inches)

        val typical = UnitConverter.cmToFeetInches(BigDecimal(170))
        assertExact("5", typical.feet)
        assertClose("6.929133858267716535433070866142", typical.inches, 25)

        val small = UnitConverter.cmToFeetInches(BigDecimal("2.54"))
        assertExact("0", small.feet)
        assertExact("1", small.inches)

        val zero = UnitConverter.cmToFeetInches(BigDecimal.ZERO)
        assertExact("0", zero.feet)
        assertExact("0", zero.inches)
        assertFalse(zero.isNegative)
    }

    @Test fun negativeLengthsKeepTheirSignOnTheWholeValue() {
        val r = UnitConverter.cmToFeetInches(BigDecimal("-170.18"))
        assertTrue(r.isNegative)
        assertExact("5", r.feet)
        assertExact("7", r.inches)
        assertFalse(UnitConverter.cmToFeetInches(BigDecimal("-0.0")).isNegative)
    }

    @Test fun roundingInchesCarriesIntoFeet() {
        // 5 ft 11.96 in -> at one decimal that is 12.0 in -> 6 ft 0 in
        val cm = UnitConverter.feetInchesToCm(BigDecimal(5), BigDecimal("11.96"))
        val rounded = UnitConverter.cmToFeetInches(cm, inchDecimals = 1)
        assertExact("6", rounded.feet)
        assertExact("0", rounded.inches)
        val unrounded = UnitConverter.cmToFeetInches(cm)
        assertExact("5", unrounded.feet)
        assertExact("11.96", unrounded.inches)
        val twoDecimals = UnitConverter.cmToFeetInches(cm, inchDecimals = 2)
        assertExact("5", twoDecimals.feet)
        assertExact("11.96", twoDecimals.inches)
        val none = UnitConverter.cmToFeetInches(BigDecimal(170), inchDecimals = 0)
        assertExact("5", none.feet)
        assertExact("7", none.inches)
    }

    @Test fun feetInchesRoundTrip() {
        val random = Random(23)
        repeat(500) {
            val feet = BigDecimal(random.nextInt(9))
            val inches = BigDecimal(random.nextInt(1200)).movePointLeft(2).min(BigDecimal("11.99"))
            val cm = UnitConverter.feetInchesToCm(feet, inches)
            val back = UnitConverter.cmToFeetInches(cm)
            assertEquals("$feet ft $inches in", 0, feet.compareTo(back.feet))
            assertClose(inches.toPlainString(), back.inches, 25)
        }
    }

    @Test fun feetInchesAgreeWithTheGeneralConverter() {
        val viaConverter = UnitConverter.convert(unit("length.ft"), unit("length.cm"), BigDecimal("5.5"))
        assertExact(viaConverter.toPlainString(), UnitConverter.feetInchesToCm(BigDecimal(5), BigDecimal(6)))
        assertNotNull(UnitConverter.cmToFeetInches(viaConverter))
    }
}
