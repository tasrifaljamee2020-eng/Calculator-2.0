package com.tasri.calculator

import com.tasri.calculator.engine.CalculatorEngine
import com.tasri.calculator.engine.EvalResult
import com.tasri.calculator.engine.ExpressionEditor
import com.tasri.calculator.engine.ExpressionTokens
import com.tasri.calculator.engine.PasteSanitizer

/**
 * Pure state machine behind the calculator UX: (state, action) -> new state (+ side-effect requests).
 * No Android, no coroutines, no I/O, so it is fully unit-testable. [CalculatorViewModel] owns persistence.
 *
 * Result mode: after `Evaluate` succeeds, `expression` keeps the (auto-balanced) expression that was
 * evaluated, `livePreview` holds the formatted result and `isResultShown` is true. The UI should render
 * `livePreview` as the big answer and `expression` as the small line above it. `history` is not touched
 * here; the ViewModel overlays it from storage.
 *
 * Incognito: while `isIncognito` is true, `Evaluate` behaves exactly as usual (result shown, `isResultShown`)
 * but reports no [CompletedCalculation], so nothing is written to history. Nothing already stored is touched.
 */
class CalculatorReducer(private val engine: CalculatorEngine = CalculatorEngine()) {

    data class CompletedCalculation(val expression: String, val result: String)

    data class Output(
        val state: CalculatorUiState,
        /** Non-null when a calculation finished and should be stored in history. */
        val completed: CompletedCalculation? = null,
        val clearHistory: Boolean = false
    )

    fun reduce(state: CalculatorUiState, action: CalculatorAction): Output = when (action) {
        is CalculatorAction.InputToken -> Output(onInput(state, action.token))
        is CalculatorAction.MoveCursor -> Output(onMoveCursor(state, action.position))
        CalculatorAction.Backspace -> Output(onBackspace(state))
        CalculatorAction.ClearAll -> Output(onClearAll(state))
        CalculatorAction.Evaluate -> onEvaluate(state)
        CalculatorAction.ToggleAngleMode -> Output(onToggleAngleMode(state))
        CalculatorAction.ToggleInverse -> Output(state.copy(isInverse = !state.isInverse))
        CalculatorAction.ToggleScientific -> Output(state.copy(isScientificExpanded = !state.isScientificExpanded))
        is CalculatorAction.SelectHistory -> Output(onSelectHistory(state, action.entry))
        CalculatorAction.ClearHistory -> Output(state, clearHistory = true)
        is CalculatorAction.PasteText -> Output(onPaste(state, action.rawText))
        is CalculatorAction.SetIncognito -> Output(state.copy(isIncognito = action.enabled))
    }

    private fun onInput(state: CalculatorUiState, rawToken: String): CalculatorUiState {
        var token = ExpressionTokens.canonicalize(rawToken) ?: return state
        if (state.isInverse) token = ExpressionTokens.applyInverse(token)

        var text = state.expression
        var cursor = state.cursorPosition.coerceIn(0, text.length)
        if (state.isResultShown) {
            if (ExpressionTokens.continuesFromResult(token)) {
                text = ExpressionTokens.continuation(state.livePreview, token)
                cursor = text.length
            } else {
                text = ""
                cursor = 0
            }
        }
        val edit = ExpressionEditor.insertToken(text, cursor, token) ?: return state
        return refresh(
            state.copy(
                expression = edit.text,
                cursorPosition = edit.cursor,
                isResultShown = false,
                errorMessage = null
            )
        )
    }

    /**
     * Pastes clipboard text: sanitised by [PasteSanitizer], then inserted token by token with the same editing
     * rules as typing (so "5++3" collapses, an unmatched ")" is ignored, ...). Tokens the editor rejects are
     * skipped; if nothing at all can be inserted the state is returned unchanged. After "=", pasting always
     * starts a fresh expression (a pasted "-5" is the number minus five, not "result minus 5").
     */
    private fun onPaste(state: CalculatorUiState, rawText: String): CalculatorUiState {
        val tokens = PasteSanitizer.toTokens(rawText)
        if (tokens.isEmpty()) return state

        var text = if (state.isResultShown) "" else state.expression
        var cursor = if (state.isResultShown) 0 else state.cursorPosition.coerceIn(0, text.length)
        var inserted = false
        for (token in tokens) {
            val edit = ExpressionEditor.insertToken(text, cursor, token) ?: continue
            text = edit.text
            cursor = edit.cursor
            inserted = true
        }
        if (!inserted) return state
        return refresh(
            state.copy(expression = text, cursorPosition = cursor, isResultShown = false, errorMessage = null)
        )
    }

    private fun onMoveCursor(state: CalculatorUiState, position: Int): CalculatorUiState {
        val moved = state.copy(cursorPosition = position.coerceIn(0, state.expression.length))
        // Touching the expression after "=" puts it back into edit mode.
        return if (state.isResultShown) refresh(moved.copy(isResultShown = false)) else moved
    }

    private fun onBackspace(state: CalculatorUiState): CalculatorUiState {
        val cursor = if (state.isResultShown) state.expression.length else state.cursorPosition
        val edit = ExpressionEditor.backspace(state.expression, cursor)
        return refresh(
            state.copy(
                expression = edit.text,
                cursorPosition = edit.cursor,
                isResultShown = false,
                errorMessage = null
            )
        )
    }

    private fun onClearAll(state: CalculatorUiState) = state.copy(
        expression = "",
        cursorPosition = 0,
        livePreview = "",
        isResultShown = false,
        errorMessage = null
    )

    private fun onEvaluate(state: CalculatorUiState): Output {
        if (state.isResultShown || state.expression.isBlank()) return Output(state)
        val balanced = engine.autoBalance(state.expression)
        return when (val result = engine.evaluate(balanced, state.angleMode, autoBalance = false)) {
            is EvalResult.Success -> Output(
                state = state.copy(
                    expression = balanced,
                    cursorPosition = balanced.length,
                    livePreview = result.text,
                    isResultShown = true,
                    errorMessage = null
                ),
                completed = if (state.isIncognito || engine.isNumberLiteral(balanced)) null
                else CompletedCalculation(balanced, result.text)
            )
            is EvalResult.Failure -> Output(state.copy(livePreview = "", errorMessage = result.message))
        }
    }

    private fun onToggleAngleMode(state: CalculatorUiState): CalculatorUiState {
        val toggled = state.copy(
            angleMode = if (state.angleMode == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG
        )
        if (!state.isResultShown) return refresh(toggled)
        return when (val result = engine.evaluate(toggled.expression, toggled.angleMode, autoBalance = false)) {
            is EvalResult.Success -> toggled.copy(livePreview = result.text)
            is EvalResult.Failure -> toggled.copy(livePreview = "", isResultShown = false, errorMessage = result.message)
        }
    }

    private fun onSelectHistory(state: CalculatorUiState, entry: HistoryEntry) = refresh(
        state.copy(
            expression = entry.expression,
            cursorPosition = entry.expression.length,
            isResultShown = false,
            errorMessage = null
        )
    )

    /** Recomputes the live preview: blank for empty input, bare numbers and unfinished/invalid expressions. */
    private fun refresh(state: CalculatorUiState): CalculatorUiState = state.copy(livePreview = previewFor(state))

    private fun previewFor(state: CalculatorUiState): String {
        val expression = state.expression
        if (expression.isBlank() || engine.isNumberLiteral(expression)) return ""
        return when (val result = engine.evaluate(expression, state.angleMode)) {
            is EvalResult.Success -> result.text
            is EvalResult.Failure -> ""
        }
    }
}
