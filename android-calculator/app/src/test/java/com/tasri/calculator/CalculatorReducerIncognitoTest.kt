package com.tasri.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorReducerIncognitoTest {

    private val reducer = CalculatorReducer()

    private fun input(t: String) = CalculatorAction.InputToken(t)

    private fun run(from: CalculatorUiState, vararg actions: CalculatorAction): CalculatorReducer.Output {
        var output = CalculatorReducer.Output(from)
        for (a in actions) output = reducer.reduce(output.state, a)
        return output
    }

    private fun twoPlusThree(from: CalculatorUiState = CalculatorUiState()) =
        run(from, input("2"), input("+"), input("3"), CalculatorAction.Evaluate)

    // ---------------------------------------------------------------- the flag

    @Test fun incognitoIsOffByDefault() {
        assertFalse(CalculatorUiState().isIncognito)
    }

    @Test fun setIncognitoTurnsTheFlagOnAndOff() {
        val on = reducer.reduce(CalculatorUiState(), CalculatorAction.SetIncognito(true)).state
        assertTrue(on.isIncognito)
        assertFalse(reducer.reduce(on, CalculatorAction.SetIncognito(false)).state.isIncognito)
        assertTrue(reducer.reduce(on, CalculatorAction.SetIncognito(true)).state.isIncognito)      // idempotent
    }

    @Test fun setIncognitoChangesNothingElse() {
        val before = run(CalculatorUiState(isInverse = true, isScientificExpanded = true), input("2"), input("+"), input("3")).state
        val after = reducer.reduce(before, CalculatorAction.SetIncognito(true)).state
        assertEquals(before.copy(isIncognito = true), after)
        // also while a result is on screen
        val shown = twoPlusThree().state
        assertEquals(shown.copy(isIncognito = true), reducer.reduce(shown, CalculatorAction.SetIncognito(true)).state)
    }

    @Test fun setIncognitoRequestsNeitherHistoryNorClear() {
        val out = reducer.reduce(CalculatorUiState(), CalculatorAction.SetIncognito(true))
        assertNull(out.completed)
        assertFalse(out.clearHistory)
    }

    // ---------------------------------------------------------------- evaluate

    @Test fun normalEvaluateStillRecordsHistory() {
        val out = twoPlusThree()
        assertEquals(CalculatorReducer.CompletedCalculation("2+3", "5"), out.completed)
    }

    @Test fun incognitoEvaluateShowsTheResultButRecordsNothing() {
        val out = twoPlusThree(CalculatorUiState(isIncognito = true))
        assertNull(out.completed)
        // ...yet everything the user sees is exactly what a normal evaluation shows:
        val normal = twoPlusThree().state
        assertTrue(out.state.isResultShown)
        assertEquals("5", out.state.livePreview)
        assertEquals("2+3", out.state.expression)
        assertEquals(normal.copy(isIncognito = true), out.state)
    }

    @Test fun incognitoSurvivesEvaluateAndClearAll() {
        val shown = twoPlusThree(CalculatorUiState(isIncognito = true)).state
        assertTrue(shown.isIncognito)
        assertTrue(reducer.reduce(shown, CalculatorAction.ClearAll).state.isIncognito)
        assertTrue(run(shown, input("7"), input("\u00D7"), input("6"), CalculatorAction.Evaluate).state.isIncognito)
    }

    @Test fun everyEvaluationWhileIncognitoIsUnrecorded() {
        var state = CalculatorUiState(isIncognito = true)
        repeat(5) { i ->
            val out = run(state, input("1"), input("+"), input("${i + 1}"), CalculatorAction.Evaluate)
            assertNull("calculation $i", out.completed)
            state = reducer.reduce(out.state, CalculatorAction.ClearAll).state
        }
    }

    @Test fun switchingIncognitoMidSessionOnlyAffectsLaterCalculations() {
        var out = twoPlusThree()                                                    // normal: recorded
        assertNotNull(out.completed)
        var state = reducer.reduce(out.state, CalculatorAction.ClearAll).state

        state = reducer.reduce(state, CalculatorAction.SetIncognito(true)).state
        out = twoPlusThree(state)                                                   // incognito: not recorded
        assertNull(out.completed)
        state = reducer.reduce(out.state, CalculatorAction.ClearAll).state

        state = reducer.reduce(state, CalculatorAction.SetIncognito(false)).state
        out = twoPlusThree(state)                                                   // normal again: recorded
        assertEquals(CalculatorReducer.CompletedCalculation("2+3", "5"), out.completed)
    }

    @Test fun turningIncognitoOnWhileAResultIsShownDoesNotRecordItRetroactively() {
        val shown = twoPlusThree().state
        val out = reducer.reduce(shown, CalculatorAction.SetIncognito(true))
        assertNull(out.completed)
        assertTrue(out.state.isResultShown)
    }

    @Test fun pasteAndAngleModeCalculationsAreAlsoUnrecorded() {
        val pasted = reducer.reduce(CalculatorUiState(isIncognito = true), CalculatorAction.PasteText("$1,000 * 3")).state
        val out = reducer.reduce(pasted, CalculatorAction.Evaluate)
        assertNull(out.completed)
        assertEquals("3000", out.state.livePreview)
        val rad = reducer.reduce(out.state, CalculatorAction.ToggleAngleMode)
        assertNull(rad.completed)
    }

    @Test fun errorsAndPlainNumbersBehaveAsBefore() {
        val error = run(CalculatorUiState(isIncognito = true), input("1"), input("\u00F7"), input("0"), CalculatorAction.Evaluate)
        assertEquals("Can't divide by 0", error.state.errorMessage)
        assertNull(error.completed)
        assertTrue(error.state.isIncognito)
        val plain = run(CalculatorUiState(isIncognito = true), input("5"), CalculatorAction.Evaluate)
        assertTrue(plain.state.isResultShown)
        assertNull(plain.completed)
    }

    // ---------------------------------------------------------------- history actions are unaffected

    @Test fun clearHistoryStillWorksWhileIncognito() {
        val out = reducer.reduce(CalculatorUiState(isIncognito = true), CalculatorAction.ClearHistory)
        assertTrue(out.clearHistory)
        assertTrue(out.state.isIncognito)
    }

    @Test fun selectingAnEntryStillLoadsItWhileIncognito() {
        val entry = HistoryEntry(1, "2+3", "5", 0)
        val s = reducer.reduce(CalculatorUiState(isIncognito = true), CalculatorAction.SelectHistory(entry)).state
        assertEquals("2+3", s.expression)
        assertEquals("5", s.livePreview)
        assertTrue(s.isIncognito)
    }

    @Test fun reducerStillDoesNotTouchTheHistoryField() {
        val history = listOf(HistoryEntry(1, "1+1", "2", 0))
        val s = twoPlusThree(CalculatorUiState(history = history, isIncognito = true)).state
        assertEquals(history, s.history)
    }
}
