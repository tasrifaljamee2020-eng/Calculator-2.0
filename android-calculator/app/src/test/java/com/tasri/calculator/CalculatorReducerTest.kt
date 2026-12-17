package com.tasri.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorReducerTest {

    private val reducer = CalculatorReducer()
    private val m = "\u2212"

    private fun run(vararg actions: CalculatorAction, from: CalculatorUiState = CalculatorUiState()): CalculatorReducer.Output {
        var output = CalculatorReducer.Output(from)
        for (a in actions) output = reducer.reduce(output.state, a)
        return output
    }

    private fun type(vararg tokens: String, from: CalculatorUiState = CalculatorUiState()): CalculatorUiState =
        run(*tokens.map { CalculatorAction.InputToken(it) }.toTypedArray(), from = from).state

    private fun input(t: String) = CalculatorAction.InputToken(t)

    // ---------------------------------------------------------------- typing and live preview

    @Test fun typingBuildsExpressionAndLivePreview() {
        val s = type("2", "+", "3")
        assertEquals("2+3", s.expression)
        assertEquals(3, s.cursorPosition)
        assertEquals("5", s.livePreview)
        assertFalse(s.isResultShown)
        assertNull(s.errorMessage)
    }

    @Test fun previewIsSuppressedForSingleNumbers() {
        assertEquals("", type("5").livePreview)
        assertEquals("", type("1", "2", ".", "5").livePreview)
        assertEquals("", type(m).livePreview)
        assertEquals("", type(m, "5").livePreview)
        assertEquals("", type().livePreview)
        assertEquals("3.14159265358979", type("\u03C0").livePreview)   // a constant is not "a single number"
    }

    @Test fun previewIsBlankWhileExpressionIsIncompleteOrInvalid() {
        assertEquals("", type("5", "+").livePreview)
        assertEquals("", type("sin(").livePreview)
        assertEquals("", type("1", "\u00F7", "0").livePreview)       // errors are only shown on "="
        assertNull(type("1", "\u00F7", "0").errorMessage)
    }

    @Test fun previewAutoBalancesParentheses() {
        assertEquals("3", type("(", "1", "+", "2").livePreview)
        assertEquals("0.5", type("sin(", "3", "0").livePreview)
        assertEquals("20", type("(", "(", "2", "+", "3", ")", "\u00D7", "4").livePreview)
    }

    @Test fun previewUpdatesWithEveryKeystroke() {
        assertEquals("", type("1").livePreview)
        assertEquals("", type("1", "+").livePreview)
        assertEquals("3", type("1", "+", "2").livePreview)
        assertEquals("24", type("1", "+", "2", "3").livePreview)
        assertEquals("7", type("1", "+", "2", "\u00D7", "3").livePreview)
    }

    @Test fun percentPreview() {
        assertEquals("220", type("2", "0", "0", "+", "1", "0", "%").livePreview)
        assertEquals("120", type("5", "!").livePreview)
    }

    // ---------------------------------------------------------------- smart insertion rules

    @Test fun leadingZeroIsReplaced() {
        assertEquals("5", type("0", "5").expression)
        assertEquals("0.5", type("0", ".", "5").expression)
        assertEquals("10", type("1", "0").expression)
        assertEquals("100", type("1", "0", "0").expression)
        assertEquals("0", type("0", "0").expression)
        assertEquals("1.05", type("1", ".", "0", "5").expression)
    }

    @Test fun decimalPoint() {
        assertEquals("0.", type(".").expression)
        assertEquals("1.5", type("1", ".", "5", ".").expression)         // second point ignored
        assertEquals("1.5+0.2", type("1", ".", "5", "+", ".", "2").expression)
        assertEquals("1.5+2.5", type("1", ".", "5", "+", "2", ".", "5").expression)
        assertEquals("2\u00D70.5", type("2", "\u00D7", ".", "5").expression)
    }

    @Test fun operatorReplacementAndLeadingOperators() {
        assertEquals("5\u00D7", type("5", "+", "\u00D7").expression)
        assertEquals("5\u00F7", type("5", "\u00D7", "\u00F7").expression)
        assertEquals("5+", type("5", "\u2212", "+").expression)
        assertEquals("5\u2212", type("5", "+", "-").expression)           // ASCII minus accepted, + replaced
        assertEquals("", type("\u00D7").expression)                          // no leading binary operator
        assertEquals("", type("+").expression)
        assertEquals("", type("^").expression)
        assertEquals("$m", type("-").expression)                             // leading minus is unary
        assertEquals("$m", type("-", "\u00D7").expression)
        assertEquals("5\u00D7$m", type("5", "\u00D7", "-").expression)       // 5×−
        assertEquals("5\u00D7${m}3", type("5", "\u00D7", "-", "3").expression)
        assertEquals("5+", type("5", "\u00D7", "-", "+").expression)         // strips the whole operator run
        assertEquals("5$m", type("5", "\u2212", "\u2212").expression)        // no "−−"
        assertEquals("(", type("(", "\u00D7").expression)
        assertEquals("($m", type("(", "-").expression)
        assertEquals("($m", type("(", "-", "+").expression)               // would leave "(+": rejected
    }

    @Test fun asciiOperatorsAreNormalised() {
        assertEquals("2\u00D73\u00F74", type("2", "*", "3", "/", "4").expression)
        assertEquals("5\u22123", type("5", "-", "3").expression)
    }

    @Test fun postfixOperatorsNeedAnOperand() {
        assertEquals("", type("!").expression)
        assertEquals("", type("%").expression)
        assertEquals("5+", type("5", "+", "!").expression)
        assertEquals("5!", type("5", "!").expression)
        assertEquals("5!!", type("5", "!", "!").expression)
        assertEquals("(1+2)!", type("(", "1", "+", "2", ")", "!").expression)
        assertEquals("50%", type("5", "0", "%").expression)
        assertEquals("30\u00B0", type("3", "0", "\u00B0").expression)
        assertEquals("5.", type("5", ".", "!").expression)
    }

    @Test fun closingParenthesisRules() {
        assertEquals("", type(")").expression)                              // nothing open
        assertEquals("(", type("(", ")").expression)                        // empty parens rejected
        assertEquals("(1+", type("(", "1", "+", ")").expression)            // not after an operator
        assertEquals("(1)", type("(", "1", ")").expression)
        assertEquals("(1)", type("(", "1", ")", ")").expression)            // no extra close
        assertEquals("(1+(2)", type("(", "1", "+", "(", "2", ")").expression)
    }

    @Test fun implicitMultiplicationIsLeftToTheEngine() {
        assertEquals("2\u03C0", type("2", "\u03C0").expression)
        assertEquals("2(3+4)", type("2", "(", "3", "+", "4", ")").expression)
        assertEquals("14", type("2", "(", "3", "+", "4", ")").livePreview)
        assertEquals("2sin(", type("2", "sin(").expression)
    }

    @Test fun functionTokenAliasesAreCanonicalised() {
        assertEquals("sin(", type("sin").expression)
        assertEquals("sin(", type("sin(").expression)
        assertEquals("asin(", type("arcsin").expression)
        assertEquals("asin(", type("sin\u207B\u00B9").expression)
        assertEquals("\u221A(", type("sqrt").expression)
        assertEquals("\u221A(", type("\u221A").expression)
        assertEquals("log(", type("log10").expression)
        assertEquals("\u03C0", type("pi").expression)
        assertEquals("e^(", type("e^(").expression)
        assertEquals("10^(", type("10^(").expression)
    }

    @Test fun unknownTokensAreIgnored() {
        val s = type("2", "abc", "", "  ", "$", "=", "x", "2")
        assertEquals("22", s.expression)
    }

    @Test fun expressionLengthIsCapped() {
        var s = CalculatorUiState()
        repeat(600) { s = reducer.reduce(s, input("1")).state }
        assertEquals(500, s.expression.length)
    }

    // ---------------------------------------------------------------- cursor editing

    @Test fun insertAtCursorMidExpression() {
        var s = type("1", "3")
        s = reducer.reduce(s, CalculatorAction.MoveCursor(1)).state
        assertEquals(1, s.cursorPosition)
        s = reducer.reduce(s, input("2")).state
        assertEquals("123", s.expression)
        assertEquals(2, s.cursorPosition)
    }

    @Test fun moveCursorIsClamped() {
        var s = type("1", "2")
        s = reducer.reduce(s, CalculatorAction.MoveCursor(99)).state
        assertEquals(2, s.cursorPosition)
        s = reducer.reduce(s, CalculatorAction.MoveCursor(-5)).state
        assertEquals(0, s.cursorPosition)
    }

    @Test fun insertingOperatorMidExpressionKeepsPreviewCurrent() {
        var s = type("1", "2", "3")
        s = reducer.reduce(s, CalculatorAction.MoveCursor(1)).state
        s = reducer.reduce(s, input("+")).state
        assertEquals("1+23", s.expression)
        assertEquals("24", s.livePreview)
    }

    // ---------------------------------------------------------------- backspace

    @Test fun backspaceDeletesOneCharacter() {
        val s = run(input("1"), input("2"), input("3"), CalculatorAction.Backspace).state
        assertEquals("12", s.expression)
        assertEquals(2, s.cursorPosition)
    }

    @Test fun backspaceRemovesWholeFunctionTokens() {
        assertEquals("", run(input("sin("), CalculatorAction.Backspace).state.expression)
        assertEquals("2", run(input("2"), input("sin("), CalculatorAction.Backspace).state.expression)
        assertEquals("", run(input("asin("), CalculatorAction.Backspace).state.expression)
        assertEquals("", run(input("atan("), CalculatorAction.Backspace).state.expression)
        assertEquals("1+", run(input("1"), input("+"), input("ln("), CalculatorAction.Backspace).state.expression)
        assertEquals("", run(input("log("), CalculatorAction.Backspace).state.expression)
        assertEquals("", run(input("\u221A("), CalculatorAction.Backspace).state.expression)
        assertEquals("sin(", run(input("sin("), input("3"), CalculatorAction.Backspace).state.expression)
        // One more backspace removes the rest of the token, not just "(".
        assertEquals("", run(input("sin("), input("3"), CalculatorAction.Backspace, CalculatorAction.Backspace).state.expression)
    }

    @Test fun backspaceAfterAsinDoesNotLeaveAStrayA() {
        assertEquals("5", run(input("5"), input("asin("), CalculatorAction.Backspace).state.expression)
        assertEquals("5\u00D7", run(input("5"), input("\u00D7"), input("acos("), CalculatorAction.Backspace).state.expression)
    }

    @Test fun backspaceAtCursorMidExpression() {
        var s = type("1", "2", "3")
        s = reducer.reduce(s, CalculatorAction.MoveCursor(2)).state
        s = reducer.reduce(s, CalculatorAction.Backspace).state
        assertEquals("13", s.expression)
        assertEquals(1, s.cursorPosition)
    }

    @Test fun backspaceMidExpressionRemovesTokenBeforeCursor() {
        var s = type("sin(", "3", "0", ")", "+", "1")
        s = reducer.reduce(s, CalculatorAction.MoveCursor(4)).state     // right after "sin("
        s = reducer.reduce(s, CalculatorAction.Backspace).state
        assertEquals("30)+1", s.expression)
        assertEquals(0, s.cursorPosition)
    }

    @Test fun backspaceAtStartAndOnEmptyIsHarmless() {
        assertEquals("", run(CalculatorAction.Backspace).state.expression)
        var s = type("1", "2")
        s = reducer.reduce(s, CalculatorAction.MoveCursor(0)).state
        s = reducer.reduce(s, CalculatorAction.Backspace).state
        assertEquals("12", s.expression)
    }

    @Test fun backspaceUpdatesPreview() {
        val s = run(input("1"), input("+"), input("2"), input("3"), CalculatorAction.Backspace).state
        assertEquals("1+2", s.expression)
        assertEquals("3", s.livePreview)
        assertEquals("", run(input("1"), input("+"), input("2"), CalculatorAction.Backspace, CalculatorAction.Backspace).state.livePreview)
    }

    // ---------------------------------------------------------------- evaluate

    @Test fun evaluateShowsResultAndRecordsHistoryRequest() {
        val out = run(input("2"), input("+"), input("3"), CalculatorAction.Evaluate)
        assertTrue(out.state.isResultShown)
        assertEquals("2+3", out.state.expression)
        assertEquals("5", out.state.livePreview)
        assertEquals(3, out.state.cursorPosition)
        assertNull(out.state.errorMessage)
        assertEquals(CalculatorReducer.CompletedCalculation("2+3", "5"), out.completed)
    }

    @Test fun evaluateAutoBalancesParentheses() {
        val out = run(input("("), input("1"), input("+"), input("2"), CalculatorAction.Evaluate)
        assertEquals("(1+2)", out.state.expression)
        assertEquals("3", out.state.livePreview)
        assertEquals("(1+2)", out.completed?.expression)
        val sin = run(input("sin("), input("3"), input("0"), CalculatorAction.Evaluate)
        assertEquals("sin(30)", sin.state.expression)
        assertEquals("0.5", sin.state.livePreview)
    }

    @Test fun evaluatingAPlainNumberDoesNotCreateHistory() {
        val out = run(input("5"), CalculatorAction.Evaluate)
        assertTrue(out.state.isResultShown)
        assertNull(out.completed)
    }

    @Test fun evaluateEmptyOrRepeatedDoesNothing() {
        assertEquals(CalculatorUiState(), run(CalculatorAction.Evaluate).state)
        val first = run(input("2"), input("+"), input("3"), CalculatorAction.Evaluate)
        val again = reducer.reduce(first.state, CalculatorAction.Evaluate)
        assertEquals(first.state, again.state)
        assertNull(again.completed)
    }

    @Test fun evaluateErrorsAreReportedAndExpressionKept() {
        val div = run(input("1"), input("\u00F7"), input("0"), CalculatorAction.Evaluate)
        assertEquals("Can't divide by 0", div.state.errorMessage)
        assertEquals("1\u00F70", div.state.expression)
        assertFalse(div.state.isResultShown)
        assertNull(div.completed)
        assertEquals("Domain error", run(input("tan("), input("9"), input("0"), CalculatorAction.Evaluate).state.errorMessage)
        assertEquals("Format error", run(input("5"), input("+"), CalculatorAction.Evaluate).state.errorMessage)
    }

    @Test fun typingClearsTheError() {
        var s = run(input("1"), input("\u00F7"), input("0"), CalculatorAction.Evaluate).state
        assertNotNull(s.errorMessage)
        s = reducer.reduce(s, CalculatorAction.Backspace).state
        assertNull(s.errorMessage)
        assertEquals("1\u00F7", s.expression)
    }

    // ---------------------------------------------------------------- after "="

    private fun afterTwoPlusThree() = run(input("2"), input("+"), input("3"), CalculatorAction.Evaluate).state

    @Test fun digitAfterEqualsStartsFreshExpression() {
        val s = reducer.reduce(afterTwoPlusThree(), input("7")).state
        assertEquals("7", s.expression)
        assertFalse(s.isResultShown)
        assertEquals("", s.livePreview)
        assertEquals(1, s.cursorPosition)
    }

    @Test fun pointConstantsAndFunctionsAfterEqualsStartFresh() {
        assertEquals("0.", reducer.reduce(afterTwoPlusThree(), input(".")).state.expression)
        assertEquals("\u03C0", reducer.reduce(afterTwoPlusThree(), input("\u03C0")).state.expression)
        assertEquals("e", reducer.reduce(afterTwoPlusThree(), input("e")).state.expression)
        assertEquals("sin(", reducer.reduce(afterTwoPlusThree(), input("sin(")).state.expression)
        assertEquals("(", reducer.reduce(afterTwoPlusThree(), input("(")).state.expression)
        assertEquals("e^(", reducer.reduce(afterTwoPlusThree(), input("e^(")).state.expression)
    }

    @Test fun operatorsAfterEqualsContinueFromResult() {
        for (op in listOf("+", "\u2212", "\u00D7", "\u00F7", "^")) {
            val s = reducer.reduce(afterTwoPlusThree(), input(op)).state
            assertEquals("5$op", s.expression)
            assertFalse(s.isResultShown)
            assertEquals(2, s.cursorPosition)
        }
        assertEquals("5%", reducer.reduce(afterTwoPlusThree(), input("%")).state.expression)
        assertEquals("5!", reducer.reduce(afterTwoPlusThree(), input("!")).state.expression)
        val chained = type("\u00D7", "2", from = afterTwoPlusThree())
        assertEquals("5\u00D72", chained.expression)
        assertEquals("10", chained.livePreview)
    }

    @Test fun negativeResultIsParenthesisedBeforePowerAndFactorial() {
        val neg = run(input("0"), input("\u2212"), input("5"), CalculatorAction.Evaluate).state
        assertEquals("${m}5", neg.livePreview)
        assertEquals("(${m}5)^", reducer.reduce(neg, input("^")).state.expression)
        assertEquals("${m}5+", reducer.reduce(neg, input("+")).state.expression)
        val squared = type("^", "2", from = neg)
        assertEquals("(${m}5)^2", squared.expression)
        assertEquals("25", squared.livePreview)
    }

    @Test fun backspaceAfterEqualsReturnsToEditing() {
        val s = reducer.reduce(afterTwoPlusThree(), CalculatorAction.Backspace).state
        assertEquals("2+", s.expression)
        assertFalse(s.isResultShown)
        assertEquals(2, s.cursorPosition)
    }

    @Test fun movingCursorAfterEqualsReturnsToEditing() {
        val s = reducer.reduce(afterTwoPlusThree(), CalculatorAction.MoveCursor(1)).state
        assertFalse(s.isResultShown)
        assertEquals(1, s.cursorPosition)
        assertEquals("2+3", s.expression)
        assertEquals("5", s.livePreview)
        assertEquals("29+3", reducer.reduce(s, input("9")).state.expression)   // inserted at the cursor
    }

    @Test fun rejectedTokenAfterEqualsLeavesResultUntouched() {
        val after = afterTwoPlusThree()
        assertEquals(after, reducer.reduce(after, input(")")).state)
    }

    // ---------------------------------------------------------------- clear / toggles / history

    @Test fun clearAllResetsEditingStateButKeepsSettings() {
        var s = type("sin(", "3", "0")
        s = reducer.reduce(s, CalculatorAction.ToggleAngleMode).state
        s = reducer.reduce(s, CalculatorAction.ToggleInverse).state
        s = reducer.reduce(s, CalculatorAction.ToggleScientific).state
        s = reducer.reduce(s, CalculatorAction.ClearAll).state
        assertEquals("", s.expression)
        assertEquals(0, s.cursorPosition)
        assertEquals("", s.livePreview)
        assertNull(s.errorMessage)
        assertFalse(s.isResultShown)
        assertEquals(AngleMode.RAD, s.angleMode)
        assertTrue(s.isInverse)
        assertTrue(s.isScientificExpanded)
    }

    @Test fun clearAllAfterErrorAndResult() {
        val err = run(input("1"), input("\u00F7"), input("0"), CalculatorAction.Evaluate, CalculatorAction.ClearAll).state
        assertNull(err.errorMessage)
        assertEquals("", err.expression)
        val res = reducer.reduce(afterTwoPlusThree(), CalculatorAction.ClearAll).state
        assertFalse(res.isResultShown)
        assertEquals("", res.livePreview)
    }

    @Test fun toggleAngleModeRecomputesPreview() {
        var s = type("sin(", "3", "0")
        assertEquals("0.5", s.livePreview)
        s = reducer.reduce(s, CalculatorAction.ToggleAngleMode).state
        assertEquals(AngleMode.RAD, s.angleMode)
        assertEquals("${m}0.988031624092862", s.livePreview)
        s = reducer.reduce(s, CalculatorAction.ToggleAngleMode).state
        assertEquals(AngleMode.DEG, s.angleMode)
        assertEquals("0.5", s.livePreview)
    }

    @Test fun toggleAngleModeRecomputesShownResult() {
        var s = run(input("sin("), input("3"), input("0"), CalculatorAction.Evaluate).state
        assertEquals("0.5", s.livePreview)
        s = reducer.reduce(s, CalculatorAction.ToggleAngleMode).state
        assertTrue(s.isResultShown)
        assertEquals("sin(30)", s.expression)
        assertEquals("${m}0.988031624092862", s.livePreview)
    }

    @Test fun toggleAngleModeCanTurnAResultIntoAnError() {
        // tan(π/2) is fine in degrees (π/2 = 1.57°) but a pole in radians.
        var s = run(input("tan("), input("\u03C0"), input("\u00F7"), input("2"), CalculatorAction.Evaluate).state
        assertTrue(s.isResultShown)
        assertNull(s.errorMessage)
        s = reducer.reduce(s, CalculatorAction.ToggleAngleMode).state
        assertEquals(AngleMode.RAD, s.angleMode)
        assertFalse(s.isResultShown)
        assertEquals("", s.livePreview)
        assertEquals("Domain error", s.errorMessage)
    }

    @Test fun inverseToggleMapsFunctionKeys() {
        var s = reducer.reduce(CalculatorUiState(), CalculatorAction.ToggleInverse).state
        assertTrue(s.isInverse)
        assertEquals("asin(", reducer.reduce(s, input("sin(")).state.expression)
        assertEquals("acos(", reducer.reduce(s, input("cos(")).state.expression)
        assertEquals("atan(", reducer.reduce(s, input("tan(")).state.expression)
        assertEquals("e^(", reducer.reduce(s, input("ln(")).state.expression)
        assertEquals("10^(", reducer.reduce(s, input("log(")).state.expression)
        assertEquals("asin(", reducer.reduce(s, input("asin(")).state.expression)     // already inverse
        assertEquals("\u221A(", reducer.reduce(s, input("\u221A(")).state.expression)
        assertEquals("7", reducer.reduce(s, input("7")).state.expression)
        s = reducer.reduce(s, CalculatorAction.ToggleInverse).state
        assertFalse(s.isInverse)
        assertEquals("sin(", reducer.reduce(s, input("sin(")).state.expression)
    }

    @Test fun inverseFunctionsEvaluateEndToEnd() {
        val inv = reducer.reduce(CalculatorUiState(), CalculatorAction.ToggleInverse).state
        assertEquals("30", type("sin(", "0", ".", "5", from = inv).livePreview)
        assertEquals("e^(1", type("ln(", "1", from = inv).expression)
        assertEquals("2.71828182845905", type("ln(", "1", from = inv).livePreview)
        assertEquals("1000", type("log(", "3", from = inv).livePreview)
    }

    @Test fun backspaceOnInverseTokensRemovesTheWholeToken() {
        val inv = reducer.reduce(CalculatorUiState(), CalculatorAction.ToggleInverse).state
        val typed = reducer.reduce(inv, input("sin(")).state
        assertEquals("asin(", typed.expression)
        assertEquals("", reducer.reduce(typed, CalculatorAction.Backspace).state.expression)
    }

    @Test fun toggleScientific() {
        val on = reducer.reduce(CalculatorUiState(), CalculatorAction.ToggleScientific).state
        assertTrue(on.isScientificExpanded)
        assertFalse(reducer.reduce(on, CalculatorAction.ToggleScientific).state.isScientificExpanded)
    }

    @Test fun selectHistoryLoadsExpressionCleanly() {
        val entry = HistoryEntry(1, "2+3", "5", 1000)
        // From a shown result of something else:
        var s = run(input("9"), input("\u00D7"), input("9"), CalculatorAction.Evaluate).state
        s = reducer.reduce(s, CalculatorAction.SelectHistory(entry)).state
        assertEquals("2+3", s.expression)
        assertEquals(3, s.cursorPosition)
        assertFalse(s.isResultShown)
        assertEquals("5", s.livePreview)
        assertNull(s.errorMessage)
        // Typing continues the loaded expression.
        assertEquals("2+3\u00D74", type("\u00D7", "4", from = s).expression)
        // From an error state:
        val err = run(input("1"), input("\u00F7"), input("0"), CalculatorAction.Evaluate).state
        val loaded = reducer.reduce(err, CalculatorAction.SelectHistory(entry)).state
        assertNull(loaded.errorMessage)
        assertEquals("2+3", loaded.expression)
    }

    @Test fun selectHistoryUsesCurrentAngleMode() {
        val entry = HistoryEntry(1, "sin(30)", "0.5", 1000)
        val rad = reducer.reduce(CalculatorUiState(), CalculatorAction.ToggleAngleMode).state
        val loaded = reducer.reduce(rad, CalculatorAction.SelectHistory(entry)).state
        assertEquals("${m}0.988031624092862", loaded.livePreview)
    }

    @Test fun selectHistoryKeepsOtherSettings() {
        val s = reducer.reduce(CalculatorUiState(isInverse = true, isScientificExpanded = true), CalculatorAction.SelectHistory(HistoryEntry(1, "1+1", "2", 0))).state
        assertTrue(s.isInverse)
        assertTrue(s.isScientificExpanded)
    }

    @Test fun clearHistoryRequestsStorageClear() {
        val out = reducer.reduce(type("1", "+", "1"), CalculatorAction.ClearHistory)
        assertTrue(out.clearHistory)
        assertEquals("1+1", out.state.expression)
        assertFalse(run(input("1")).clearHistory)
    }

    @Test fun reducerDoesNotTouchHistoryField() {
        val entries = listOf(HistoryEntry(1, "1+1", "2", 0))
        val s = type("2", "+", "2", from = CalculatorUiState(history = entries))
        assertEquals(entries, s.history)
    }
}
