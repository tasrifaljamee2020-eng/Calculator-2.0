package com.tasri.calculator.engine

import com.tasri.calculator.NumberGrouping
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberFormatterTest {

    private val m = "\u2212"
    private val nbsp = "\u00A0"
    private val intl = NumberGrouping.INTERNATIONAL
    private val lakh = NumberGrouping.LAKH_CRORE
    private val space = NumberGrouping.SPACE

    private fun fmt(s: String, g: NumberGrouping) = formatExpressionForDisplay(s, g)

    // ---------------------------------------------------------------- international

    @Test fun internationalGrouping() {
        assertEquals("1", fmt("1", intl))
        assertEquals("123", fmt("123", intl))
        assertEquals("1,234", fmt("1234", intl))
        assertEquals("12,345", fmt("12345", intl))
        assertEquals("123,456", fmt("123456", intl))
        assertEquals("1,234,567", fmt("1234567", intl))
        assertEquals("1,000,000", fmt("1000000", intl))
        assertEquals("12,345,678,901,234,567,890", fmt("12345678901234567890", intl))
    }

    @Test fun lakhCroreGrouping() {
        assertEquals("999", fmt("999", lakh))
        assertEquals("1,000", fmt("1000", lakh))
        assertEquals("12,345", fmt("12345", lakh))
        assertEquals("1,23,456", fmt("123456", lakh))
        assertEquals("12,34,567", fmt("1234567", lakh))
        assertEquals("1,23,45,678", fmt("12345678", lakh))
        assertEquals("1,00,00,000", fmt("10000000", lakh))
        assertEquals("10,00,00,000", fmt("100000000", lakh))
        assertEquals("1,00,00,00,000", fmt("1000000000", lakh))
    }

    @Test fun spaceGroupingUsesANoBreakSpace() {
        assertEquals("1${nbsp}000${nbsp}000", fmt("1000000", space))
        assertEquals("123", fmt("123", space))
        assertEquals("12${nbsp}345", fmt("12345", space))
        assertEquals('\u00A0', SPACE_GROUP_SEPARATOR)
        assertEquals(SPACE_GROUP_SEPARATOR, groupingSeparator(space))
        assertEquals(',', groupingSeparator(intl))
        assertEquals(',', groupingSeparator(lakh))
        assertEquals(null, groupingSeparator(NumberGrouping.NONE))
    }

    @Test fun offLeavesEverythingAlone() {
        for (s in listOf("1234567", "1234567.891", "1.2E10", "1234+5678", "sin(1234)", "", "\u00F7", "-1234")) {
            assertEquals(s, fmt(s, NumberGrouping.NONE))
        }
    }

    // ---------------------------------------------------------------- what is (and is not) grouped

    @Test fun onlyTheIntegerPartIsGrouped() {
        assertEquals("1,234,567.891", fmt("1234567.891", intl))
        assertEquals("1,234.56789", fmt("1234.56789", intl))
        assertEquals("0.123456", fmt("0.123456", intl))
        assertEquals("0.1234567", fmt("0.1234567", intl))
        assertEquals(".1234567", fmt(".1234567", intl))
        assertEquals("1,234.", fmt("1234.", intl))
        assertEquals("12,34,567.891234", fmt("1234567.891234", lakh))
        assertEquals("1${nbsp}234.5678", fmt("1234.5678", space))
    }

    @Test fun scientificNotationIsNeverBroken() {
        assertEquals("1.2E10", fmt("1.2E10", intl))
        assertEquals("1.5E${m}7", fmt("1.5E${m}7", intl))
        assertEquals("1E15", fmt("1E15", intl))
        assertEquals("1E1234567", fmt("1E1234567", intl))          // exponent digits stay verbatim
        assertEquals("5E-3", fmt("5E-3", intl))
        assertEquals("5E+12345", fmt("5E+12345", intl))
        assertEquals("12,345E5", fmt("12345E5", intl))             // the mantissa's integer part is a number like any other
        assertEquals("1,234.5678E${m}12", fmt("1234.5678E${m}12", intl))
        assertEquals("1.2345678E1234567", fmt("1.2345678E1234567", lakh))
    }

    @Test fun aLoneEIsNotAnExponent() {
        assertEquals("1,234E", fmt("1234E", intl))
        assertEquals("1,234E+", fmt("1234E+", intl))
        assertEquals("1,234E${m}x", fmt("1234E${m}x", intl))
        assertEquals("2e3,456", fmt("2e3456", intl))               // lower-case e is Euler's number: two separate numbers
    }

    @Test fun shortNumbersAreUntouched() {
        for (n in listOf("0", "7", "42", "999", "100", "0.5", "999.999")) assertEquals(n, fmt(n, intl))
    }

    @Test fun signsAndOperatorsAreCopiedAsIs() {
        assertEquals("${m}1,250,000.5", fmt("${m}1250000.5", intl))
        assertEquals("-1,250,000", fmt("-1250000", intl))
        assertEquals("1,234+5,678\u00D79\u00F71,000", fmt("1234+5678\u00D79\u00F71000", intl))
        assertEquals("sin(1,234,567)", fmt("sin(1234567)", intl))
        assertEquals("2^1,000", fmt("2^1000", intl))
        assertEquals("1,234!", fmt("1234!", intl))
        assertEquals("1,234%", fmt("1234%", intl))
        assertEquals("(1,234+5,678)", fmt("(1234+5678)", intl))
        assertEquals("\u03C01,234", fmt("\u03C01234", intl))
        assertEquals("e1,234", fmt("e1234", intl))
        assertEquals("\u221A(1,000,000)", fmt("\u221A(1000000)", intl))
    }

    @Test fun numbersSeparatedByNonDigitsAreGroupedIndependently() {
        assertEquals("1,234.5+6,789.1", fmt("1234.5+6789.1", intl))
        assertEquals("1,234.5.6789", fmt("1234.5.6789", intl))          // ".6789" is a fraction, never grouped
        assertEquals("1,234..", fmt("1234..", intl))
    }

    @Test fun edgeCases() {
        assertEquals("", fmt("", intl))
        assertEquals("+", fmt("+", intl))
        assertEquals(".", fmt(".", intl))
        assertEquals("E", fmt("E", intl))
        assertEquals("0,001,234", fmt("0001234", intl))              // text is shown as given, leading zeros included
    }

    @Test fun formatNumberForDisplayMatchesTheExpressionFormatter() {
        for (s in listOf("1250000.5", "${m}1250000", "1.5E${m}7", "1E15", "123", "0.000001")) {
            for (g in NumberGrouping.entries) assertEquals(s, formatExpressionForDisplay(s, g), formatNumberForDisplay(s, g))
        }
        assertEquals("${m}12,50,000.5", formatNumberForDisplay("${m}1250000.5", lakh))
    }

    // ---------------------------------------------------------------- independent reference + properties

    private fun reference(digits: String, g: NumberGrouping): String {
        if (digits.length < 4) return digits
        return when (g) {
            NumberGrouping.INTERNATIONAL -> digits.reversed().chunked(3).joinToString(",").reversed()
            NumberGrouping.SPACE -> digits.reversed().chunked(3).joinToString(nbsp).reversed()
            NumberGrouping.LAKH_CRORE -> digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + digits.takeLast(3)
            NumberGrouping.NONE -> digits
        }
    }

    @Test fun matchesAnIndependentImplementationForEveryLength() {
        val random = Random(4)
        for (length in 1..40) {
            val digits = (1..length).map { '0' + random.nextInt(10) }.joinToString("")
            for (g in listOf(intl, lakh, space)) assertEquals("$digits $g", reference(digits, g), fmt(digits, g))
        }
    }

    private val alphabet = "0123456789012345678901234567890123456789.+\u2212\u00D7\u00F7()^!%\u03C0eE-sin"

    private fun randomExpression(random: Random) = (1..random.nextInt(40)).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")

    @Test fun removingSeparatorsGivesBackTheOriginal() {
        val random = Random(11)
        repeat(5_000) {
            val raw = randomExpression(random)
            for (g in listOf(intl, lakh, space)) {
                val sep = groupingSeparator(g)!!
                assertEquals("$raw $g", raw, fmt(raw, g).replace(sep.toString(), ""))
            }
        }
    }

    @Test fun separatorsOnlyAppearBetweenDigits() {
        val random = Random(12)
        repeat(3_000) {
            val raw = randomExpression(random)
            val out = fmt(raw, lakh)
            for (i in out.indices) if (out[i] == ',' && raw.indexOf(',') < 0) {
                assertTrue("$raw -> $out", i > 0 && i < out.length - 1 && out[i - 1] in '0'..'9' && out[i + 1] in '0'..'9')
            }
        }
    }

    // ---------------------------------------------------------------- cursor mapping

    @Test fun cursorMappingOnAPlainNumber() {
        val raw = "1234567"                              // displayed "1,234,567"
        val expected = intArrayOf(0, 2, 3, 4, 6, 7, 8, 9)
        for (r in 0..raw.length) assertEquals("raw $r", expected[r], rawIndexToFormatted(raw, r, intl))
        val back = intArrayOf(0, 1, 1, 2, 3, 4, 4, 5, 6, 7)
        for (f in 0..9) assertEquals("formatted $f", back[f], formattedIndexToRaw(raw, f, intl))
    }

    @Test fun cursorMappingInsideAnExpression() {
        val raw = "12+3456"                              // displayed "12+3,456"
        assertEquals(3, rawIndexToFormatted(raw, 3, intl))
        assertEquals(5, rawIndexToFormatted(raw, 4, intl))
        assertEquals(6, rawIndexToFormatted(raw, 5, intl))
        assertEquals(8, rawIndexToFormatted(raw, 7, intl))
        assertEquals(4, formattedIndexToRaw(raw, 5, intl))
        assertEquals(4, formattedIndexToRaw(raw, 4, intl))      // before the comma: same gap
        assertEquals(7, formattedIndexToRaw(raw, 8, intl))
    }

    @Test fun cursorMappingWithDecimalsAndLakh() {
        val raw = "1234567.89"                           // displayed "12,34,567.89"
        assertEquals("12,34,567.89", fmt(raw, lakh))
        assertEquals(12, rawIndexToFormatted(raw, raw.length, lakh))
        assertEquals(raw.length, formattedIndexToRaw(raw, 12, lakh))
        assertEquals(9, rawIndexToFormatted(raw, 7, lakh))              // the caret in front of the "." sits after "12,34,567"
    }

    @Test fun rawToFormattedToRawIsTheIdentityForEveryCursor() {
        val random = Random(21)
        repeat(3_000) {
            val raw = randomExpression(random)
            for (g in NumberGrouping.entries) for (r in 0..raw.length) {
                val f = rawIndexToFormatted(raw, r, g)
                assertEquals("$raw $g r=$r f=$f", r, formattedIndexToRaw(raw, f, g))
            }
        }
    }

    @Test fun mappingsAreMonotonicAndInRange() {
        val random = Random(22)
        repeat(1_500) {
            val raw = randomExpression(random)
            for (g in listOf(intl, lakh, space)) {
                val formatted = fmt(raw, g)
                var previousF = -1
                for (r in 0..raw.length) {
                    val f = rawIndexToFormatted(raw, r, g)
                    assertTrue("$raw $g", f in 0..formatted.length)
                    assertTrue("strictly increasing: $raw $g r=$r", f > previousF)
                    previousF = f
                }
                var previousR = -1
                for (f in 0..formatted.length) {
                    val r = formattedIndexToRaw(raw, f, g)
                    assertTrue("$raw $g", r in 0..raw.length)
                    assertTrue("non-decreasing: $raw $g f=$f", r >= previousR)
                    previousR = r
                }
            }
        }
    }

    @Test fun theCaretNeverLandsBetweenADigitAndItsOwnSeparatorOnTheWayIn() {
        // rawIndexToFormatted always lands right in front of the digit the caret precedes.
        val raw = "1234567890"
        val formatted = fmt(raw, intl)
        for (r in 0 until raw.length) {
            val f = rawIndexToFormatted(raw, r, intl)
            assertEquals("r=$r", raw[r], formatted[f])
        }
    }

    @Test fun indicesAreClamped() {
        val raw = "1234567"
        assertEquals(0, rawIndexToFormatted(raw, -5, intl))
        assertEquals(9, rawIndexToFormatted(raw, 99, intl))
        assertEquals(0, formattedIndexToRaw(raw, -5, intl))
        assertEquals(7, formattedIndexToRaw(raw, 99, intl))
        assertEquals(0, rawIndexToFormatted("", 3, intl))
        assertEquals(0, formattedIndexToRaw("", 3, intl))
        assertEquals(3, rawIndexToFormatted(raw, 3, NumberGrouping.NONE))
        assertEquals(7, rawIndexToFormatted(raw, 70, NumberGrouping.NONE))
        assertEquals(7, formattedIndexToRaw(raw, 70, NumberGrouping.NONE))
    }

    @Test fun noneIsTheIdentityMapping() {
        val raw = "1234+5678"
        for (i in 0..raw.length) {
            assertEquals(i, rawIndexToFormatted(raw, i, NumberGrouping.NONE))
            assertEquals(i, formattedIndexToRaw(raw, i, NumberGrouping.NONE))
        }
    }

    @Test fun longExpressionsAreFast() {
        val raw = "1234567.89+".repeat(45)               // ~500 characters, the editor maximum
        val start = System.nanoTime()
        repeat(200) { fmt(raw, lakh); rawIndexToFormatted(raw, raw.length / 2, lakh) }
        val millis = (System.nanoTime() - start) / 1_000_000
        assertTrue("200 formats of a 500 char expression took $millis ms", millis < 2_000)
    }
}
