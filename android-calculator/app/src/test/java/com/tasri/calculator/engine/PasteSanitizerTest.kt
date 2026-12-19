package com.tasri.calculator.engine

import com.tasri.calculator.AngleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasteSanitizerTest {

    private val m = "\u2212"      // −
    private fun clean(raw: String) = PasteSanitizer.sanitize(raw)

    // ---------------------------------------------------------------- spec: whitespace, currency, grouping

    @Test fun groupingCommasAreRemoved() {
        assertEquals("1250.50", clean("1,250.50"))
        assertEquals("1234567", clean("1,234,567"))
        assertEquals("1234567", clean("12,34,567"))          // Indian / Bangladeshi grouping
        assertEquals("1250.50+3", clean("1,250.50 + 3"))
    }

    @Test fun currencySymbolsAreStripped() {
        assertEquals("1250.50", clean("$1,250.50"))
        assertEquals("99", clean("\u20AC99"))                 // €
        assertEquals("5", clean("\u00A35"))                   // £
        assertEquals("1500", clean("\u09F31,500"))            // ৳
        assertEquals("250", clean("\u20B9 250"))              // ₹
        assertEquals("30", clean("\u00A530"))                 // ¥ (any currency symbol)
        assertEquals("12", clean("12 USD"))
        assertEquals("1500", clean("Tk 1,500"))
        assertEquals("5+3", clean("$5 + \u20AC3"))
    }

    @Test fun whitespaceOfAllKindsIsStripped() {
        assertEquals("12+34", clean("  12 + 34  "))
        assertEquals("1250000", clean("1 250 000"))
        assertEquals("12+3", clean("12\u00A0+\u00A03"))       // no-break spaces
        assertEquals("12+3", clean("12\u2009+\u20093"))       // thin spaces
        assertEquals("12+3", clean("12\t+ 3"))
        assertEquals("12+3", clean("12\u200B+3"))             // zero-width space is junk
    }

    // ---------------------------------------------------------------- spec: operator normalisation

    @Test fun asciiOperatorsAreNormalised() {
        assertEquals("2\u00D73", clean("2*3"))
        assertEquals("6\u00F72", clean("6/2"))
        assertEquals("5${m}3", clean("5-3"))
        assertEquals("2\u00D73\u00F74${m}1+5", clean("2*3/4-1+5"))
        assertEquals("2^3", clean("2**3"))
        assertEquals("2^3", clean("2^3"))
    }

    @Test fun unicodeOperatorVariantsAreNormalised() {
        assertEquals("5${m}3", clean("5\u22123"))
        assertEquals("5${m}3", clean("5\u20133"))             // en dash
        assertEquals("5${m}3", clean("5\u20143"))             // em dash
        assertEquals("5${m}3", clean("5\u20113"))             // non-breaking hyphen
        assertEquals("2\u00D73", clean("2\u00B73"))
        assertEquals("2\u00D73", clean("2\u22C53"))
        assertEquals("6\u00F72", clean("6\u22152"))
    }

    @Test fun sqrtAndPiAreNormalised() {
        assertEquals("\u221A(16)", clean("sqrt(16)"))
        assertEquals("\u221A(16)", clean("SQRT(16)"))
        assertEquals("\u221A(16)", clean("\u221A(16)"))
        assertEquals("\u221A16", clean("\u221A16"))           // paren-less form kept
        assertEquals("\u221A9", clean("sqrt 9"))
        assertEquals("\u03C0", clean("pi"))
        assertEquals("\u03C0", clean("PI"))
        assertEquals("2\u00D7\u03C0", clean("2*pi"))
        assertEquals("2\u03C0", clean("2pi"))
        assertEquals("\u03C0\u00F72", clean("\u03C0/2"))
    }

    @Test fun functionNamesAreCaseInsensitiveAndNormalised() {
        assertEquals("sin(30)", clean("SIN(30)"))
        assertEquals("sin(30)", clean("Sin(30)"))
        assertEquals("asin(0.5)", clean("arcsin(0.5)"))
        assertEquals("atan(1)", clean("arctan(1)"))
        assertEquals("log(100)", clean("log10(100)"))
        assertEquals("log(100)", clean("Log10 (100)"))
        assertEquals("ln(2)", clean("ln(2)"))
        assertEquals("exp(1)", clean("exp(1)"))
        assertEquals("sin(30)", clean("sin (30)"))
        assertEquals("sin(30)+cos(60)", clean("sin(30) + cos(60)"))
    }

    @Test fun bracketsBecomeParentheses() {
        assertEquals("(1+2)\u00D73", clean("[1+2]*3"))
        assertEquals("(1+2)\u00D73", clean("{1+2}*3"))
    }

    @Test fun functionWithoutParenthesesTakesAPlainNumber() {
        assertEquals("sin(30)", clean("sin30"))
        assertEquals("ln(2)", clean("ln 2"))
        assertEquals("sin(30)+1", clean("sin30+1"))
        assertEquals("cos(${m}60)", clean("cos-60"))
        assertEquals("", clean("sin"))                         // nothing to apply it to
        assertEquals("5", clean("sin, 5"))                     // a lone function word is dropped, the 5 survives
    }

    @Test fun postfixOperatorsSurvive() {
        assertEquals("50%", clean("50 %"))
        assertEquals("5!", clean("5!"))
        assertEquals("30\u00B0", clean("30\u00B0"))
        assertEquals("200+10%", clean("200 + 10%"))
    }

    // ---------------------------------------------------------------- scientific notation, digits

    @Test fun scientificNotationIsRecognisedAfterANumber() {
        assertEquals("1E${m}5", clean("1e-5"))
        assertEquals("1E${m}5", clean("1E\u22125"))
        assertEquals("2.5E10", clean("2.5E10"))
        assertEquals("2.5E+10", clean("2.5e+10"))
        assertEquals("1.5E${m}7\u00D72", clean("1.5E\u22127 * 2"))
        assertEquals("2000", engineText("2e3"))                 // paste: scientific notation
    }

    @Test fun eulerNumberStillWorksWhenNotScientificNotation() {
        assertEquals("e", clean("e"))
        assertEquals("e^2", clean("e^2"))
        assertEquals("2e", clean("2e"))                        // no digits after: Euler's number
        assertEquals("e\u00D72", clean("e*2"))
    }

    @Test fun unicodeDigitsAreConvertedToAscii() {
        assertEquals("1250", clean("\u09E7\u09E8\u09EB\u09E6"))               // Bengali ১২৫০
        assertEquals("1250", clean("\u09F3\u09E7,\u09E8\u09EB\u09E6"))        // ৳১,২৫০
        assertEquals("123", clean("\u0661\u0662\u0663"))                      // Arabic-Indic ١٢٣
        assertEquals("123", clean("\uFF11\uFF12\uFF13"))                      // full-width １２３
        assertEquals("12+3", clean("\u0967\u0968+\u0969"))                    // Devanagari
    }

    // ---------------------------------------------------------------- junk, words, structure

    @Test fun unknownWordsAreDroppedWholeSoTheLetterEIsNotInjected() {
        assertEquals("5", clean("Price: 5"))
        assertEquals("5", clean("Result 5"))
        assertEquals("1250", clean("Total: $1,250"))
        assertEquals("5+3", clean("Total: 5 + 3"))
        assertEquals("100", clean("100 meters"))
        assertEquals("100", clean("Between 100"))
    }

    @Test fun equalsSignSelectsTheUsableSide() {
        assertEquals("2+3", clean("2+3=5"))
        assertEquals("2+3", clean("2 + 3 ="))
        assertEquals("5+3", clean("x = 5+3"))
        assertEquals("5", clean("=5"))
        assertEquals("2+3", clean("2+3 = 5 = 5"))
    }

    @Test fun multiLineTextUsesTheFirstUsableLine() {
        assertEquals("2+3", clean("2+3\n5"))
        assertEquals("2+3", clean("2+3\r\n5\r\n"))
        assertEquals("7", clean("History\n\n7\n8"))
        assertEquals("1+1", clean("Calculation\n1 + 1 = 2\n2 + 2 = 4"))
    }

    @Test fun everythingElseIsIgnored() {
        assertEquals("5", clean("<5>"))
        assertEquals("12", clean("#12"))
        assertEquals("12", clean("\"12\""))
        assertEquals("12", clean("'12'"))
        assertEquals("1000", clean("1_000"))
        assertEquals("1000", clean("1'000"))
        assertEquals("12", clean("\uD83D\uDE00 12 \uD83D\uDE00"))              // emoji
        assertEquals("5", clean("5\u0000"))
    }

    @Test fun textWithoutAnOperandGivesNothing() {
        for (s in listOf("", "   ", "abc", "hello world", "+", "-", "()", "*/", "=", "$", "\u20AC", "sin", "...", ",,,", "!%", "\u221A")) {
            assertTrue("'$s' -> '${clean(s)}'", PasteSanitizer.toTokens(s).isEmpty())
        }
    }

    @Test fun hugeInputIsBounded() {
        val huge = "1+".repeat(50_000)
        val tokens = PasteSanitizer.toTokens(huge)
        assertTrue(tokens.size <= PasteSanitizer.MAX_RAW_LENGTH)
        assertTrue(PasteSanitizer.toTokens("x".repeat(1_000_000)).isEmpty())
    }

    @Test fun neverThrowsOnWeirdInput() {
        val weird = listOf(
            "\uD800", "\uDC00\uD800", "\u0000\u0001\u0002", "e", "E", "1e", "1E+", "1e-", "sqrt(", "\u221A", "\u221A(",
            "log10", "log10(", "sin(((", ")))", "1..2..3", "1.2.3", "..5", "5..", "----", "++--", "\n\n\n", "=\n=\n=",
            "\u202E5+3", "\uFEFF5"
        )
        for (s in weird) PasteSanitizer.sanitize(s)       // must not throw
    }

    @Test fun tokensAreAtomicForFunctionsAndSingleCharactersOtherwise() {
        assertEquals(listOf("sin(", "3", "0", ")"), PasteSanitizer.toTokens("sin(30)"))
        assertEquals(listOf("\u221A(", "9", ")"), PasteSanitizer.toTokens("sqrt(9)"))
        assertEquals(listOf("1", "2", "5", "0", ".", "5", "0"), PasteSanitizer.toTokens("1,250.50"))
        for (token in PasteSanitizer.toTokens("sin(cos(tan(asin(acos(atan(ln(log(exp(sqrt(1))))))))))")) {
            assertTrue(token, token.length == 1 || token in ExpressionTokens.FUNCTION_TOKENS)
        }
    }

    // ---------------------------------------------------------------- end to end with the real engine

    private fun engineText(raw: String): String {
        val r = CalculatorEngine().evaluate(PasteSanitizer.sanitize(raw), AngleMode.DEG)
        return (r as EvalResult.Success).text
    }

    @Test fun sanitisedTextEvaluatesCorrectly() {
        assertEquals("1255.5", engineText("$1,250.50 + 5"))
        assertEquals("2500", engineText("\u09F31,250 * 2"))
        assertEquals("4", engineText("sqrt(16)"))
        assertEquals("6.28318530717959", engineText("2*pi"))
        assertEquals("0.5", engineText("sin(30)"))
        assertEquals("0.5", engineText("sin30"))
        assertEquals("5", engineText("2+3=5"))
        assertEquals("8", engineText("2**3"))
        assertEquals("0.00001", engineText("1e-5"))
        assertEquals("220", engineText("200 + 10%"))
        assertEquals("3", engineText("log10(1000)"))
        assertEquals("1255.5", engineText("\u09E7,\u09E8\u09EB\u09E6.\u09EB + \u09EB"))   // ১,২৫০.৫ + ৫
    }
}
