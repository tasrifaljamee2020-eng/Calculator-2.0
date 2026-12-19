package com.tasri.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorReducerPasteTest {

    private val reducer = CalculatorReducer()
    private val m = "\u2212"

    private fun paste(raw: String, from: CalculatorUiState = CalculatorUiState()): CalculatorUiState =
        reducer.reduce(from, CalculatorAction.PasteText(raw)).state

    private fun type(vararg tokens: String, from: CalculatorUiState = CalculatorUiState()): CalculatorUiState {
        var s = from
        for (t in tokens) s = reducer.reduce(s, CalculatorAction.InputToken(t)).state
        return s
    }

    // ---------------------------------------------------------------- basic pasting

    @Test fun pastesANumberIntoAnEmptyExpression() {
        val s = paste("$1,250.50")
        assertEquals("1250.50", s.expression)
        assertEquals(7, s.cursorPosition)
        assertEquals("", s.livePreview)                       // a bare number has no preview
        assertFalse(s.isResultShown)
        assertNull(s.errorMessage)
    }

    @Test fun pastesAnExpressionAndShowsLivePreview() {
        val s = paste("1,250.50 * 2")
        assertEquals("1250.50\u00D72", s.expression)
        assertEquals("2501", s.livePreview)
    }

    @Test fun normalisesOperatorsAndFunctions() {
        assertEquals("\u221A(16)", paste("sqrt(16)").expression)
        assertEquals("4", paste("sqrt(16)").livePreview)
        assertEquals("2\u00D7\u03C0", paste("2*pi").expression)
        assertEquals("5${m}3", paste("5-3").expression)
        assertEquals("6\u00F73", paste("6/3").expression)
        assertEquals("2", paste("6/3").livePreview)
        assertEquals("sin(30)", paste("SIN(30)").expression)
        assertEquals("0.5", paste("SIN(30)").livePreview)
    }

    @Test fun bengaliTakaExample() {
        val s = paste("\u09F3\u09E7,\u09E8\u09EB\u09E6 + \u09F3\u09EB\u09E6\u09E6")   // ৳১,২৫০ + ৳৫০০
        assertEquals("1250+500", s.expression)
        assertEquals("1750", s.livePreview)
    }

    @Test fun pasteWithEqualsKeepsTheExpressionOnly() {
        assertEquals("2+3", paste("2+3=5").expression)
        assertEquals("5", paste("2+3=5").livePreview)
    }

    // ---------------------------------------------------------------- cursor behaviour

    @Test fun pastesAtTheCursorInTheMiddle() {
        var s = type("1", "+", "9")
        s = reducer.reduce(s, CalculatorAction.MoveCursor(2)).state      // 1+|9
        s = paste("2*3", s)
        assertEquals("1+2\u00D739", s.expression)
        assertEquals(5, s.cursorPosition)
    }

    @Test fun pastesAtTheEndAfterTyping() {
        val s = paste("3", type("2", "+"))
        assertEquals("2+3", s.expression)
        assertEquals("5", s.livePreview)
    }

    @Test fun cursorEndsAfterThePastedText() {
        val s = paste("12+34")
        assertEquals(5, s.cursorPosition)
        assertEquals("12+345", type("5", from = s).expression)
    }

    @Test fun pastedFunctionTokensKeepBackspaceWorking() {
        var s = paste("sin(30")
        assertEquals("sin(30", s.expression)
        assertEquals("0.5", s.livePreview)                                 // auto-balanced
        s = reducer.reduce(s, CalculatorAction.MoveCursor(4)).state        // right after "sin("
        s = reducer.reduce(s, CalculatorAction.Backspace).state
        assertEquals("30", s.expression)                                   // the whole token went at once
    }

    @Test fun aLoneOperatorOrFunctionWithoutAnOperandIsNotPasted() {
        val before = type("1", "+")
        assertSame(before, paste("sin(", before))
        assertSame(before, paste("\u00D7", before))
    }

    // ---------------------------------------------------------------- editing rules still apply

    @Test fun invalidPiecesAreIgnoredNotFatal() {
        assertEquals("5", paste("\u00D75").expression)                   // leading operator rejected
        assertEquals("5+3", paste("5++3").expression)                    // doubled operator collapses
        assertEquals("(1+2)", paste("(1+2))").expression)                // unmatched ")" ignored
        assertEquals("1.55", paste("1.5.5").expression)                  // second decimal point ignored, digits kept
        assertEquals("5", paste("05").expression)                        // leading zero
    }

    @Test fun pasteWithoutAnythingUsableChangesNothing() {
        val before = type("1", "+", "2")
        for (junk in listOf("", "   ", "abc", "hello world", "+", "()", "$", "\u20AC")) {
            assertSame(junk, before, paste(junk, before))
        }
        assertEquals(CalculatorUiState(), paste("hello"))
    }

    @Test fun pasteTextWithOnlyRejectedTokensChangesNothing() {
        // Operand-bearing, but every token is rejected: ")" with nothing open... plus a digit is accepted, so
        // use a case where the editor is full instead.
        var s = CalculatorUiState()
        repeat(500) { s = reducer.reduce(s, CalculatorAction.InputToken("1")).state }
        assertSame(s, paste("123", s))
    }

    @Test fun neverCrashesOnHostileText() {
        for (raw in listOf(
            "\uD800", "\u0000", "sqrt(((((", "))))", "1e", "e", "E5", "\n\n\n", "x".repeat(100_000), "9".repeat(100_000),
            "(".repeat(5_000), "sin(".repeat(1_000), "\u202E1+1"
        )) {
            paste(raw)                                                     // must not throw
        }
        assertTrue(paste("9".repeat(100_000)).expression.length <= 500)
        assertTrue(paste("sin(".repeat(1_000)).expression.length <= 500)
    }

    // ---------------------------------------------------------------- after "=" and other state

    private fun afterTwoPlusThree(): CalculatorUiState = type("2", "+", "3", from = CalculatorUiState()).let {
        reducer.reduce(it, CalculatorAction.Evaluate).state
    }

    @Test fun pasteAfterEqualsStartsFreshWithANumber() {
        val s = paste("42", afterTwoPlusThree())
        assertEquals("42", s.expression)
        assertFalse(s.isResultShown)
        assertEquals(2, s.cursorPosition)
        assertEquals("", s.livePreview)
    }

    @Test fun pasteAfterEqualsStartsFreshWithAnExpression() {
        val s = paste("10/4", afterTwoPlusThree())
        assertEquals("10\u00F74", s.expression)
        assertEquals("2.5", s.livePreview)
        assertFalse(s.isResultShown)
    }

    @Test fun pastedNegativeNumberAfterEqualsIsTheNumberNotASubtraction() {
        val s = paste("-5", afterTwoPlusThree())
        assertEquals("${m}5", s.expression)
    }

    @Test fun pasteAfterEqualsOfGarbageKeepsTheResultOnScreen() {
        val after = afterTwoPlusThree()
        assertSame(after, paste("hello", after))
        assertTrue(after.isResultShown)
    }

    @Test fun pasteClearsAnErrorMessage() {
        var s = type("1", "\u00F7", "0")
        s = reducer.reduce(s, CalculatorAction.Evaluate).state
        assertEquals("Can't divide by 0", s.errorMessage)
        s = paste("5", reducer.reduce(s, CalculatorAction.ClearAll).state)
        assertNull(s.errorMessage)
        val withError = reducer.reduce(type("1", "\u00F7", "0"), CalculatorAction.Evaluate).state
        assertNull(paste("5", withError).errorMessage)
    }

    @Test fun pasteIsIndependentOfTheInverseToggle() {
        val inv = reducer.reduce(CalculatorUiState(), CalculatorAction.ToggleInverse).state
        val s = paste("sin(30)", inv)
        assertEquals("sin(30)", s.expression)                              // pasted text is not remapped to asin
        assertTrue(s.isInverse)
    }

    @Test fun pastePreviewRespectsAngleMode() {
        val rad = reducer.reduce(CalculatorUiState(), CalculatorAction.ToggleAngleMode).state
        assertEquals("${m}0.988031624092862", paste("sin(30)", rad).livePreview)
    }

    @Test fun pasteDoesNotRequestHistoryOrClear() {
        val out = reducer.reduce(CalculatorUiState(), CalculatorAction.PasteText("1+1"))
        assertNull(out.completed)
        assertFalse(out.clearHistory)
    }

    @Test fun pasteThenEvaluateRecordsTheCleanedExpression() {
        val pasted = paste("$1,000 * 3")
        val out = reducer.reduce(pasted, CalculatorAction.Evaluate)
        assertEquals(CalculatorReducer.CompletedCalculation("1000\u00D73", "3000"), out.completed)
    }

    @Test fun pasteLeavesOtherStateAlone() {
        val entries = listOf(HistoryEntry(1, "1+1", "2", 0))
        val s = paste("7", CalculatorUiState(isScientificExpanded = true, history = entries))
        assertTrue(s.isScientificExpanded)
        assertEquals(entries, s.history)
    }
}
