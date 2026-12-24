package com.tasri.calculator

enum class AngleMode { DEG, RAD }

data class HistoryEntry(
    val id: Long,
    val expression: String,
    val result: String,
    val timestampMillis: Long
)

data class CalculatorUiState(
    val expression: String = "",
    val cursorPosition: Int = 0,
    val livePreview: String = "",
    val isResultShown: Boolean = false,
    val errorMessage: String? = null,
    val angleMode: AngleMode = AngleMode.DEG,
    val isInverse: Boolean = false,
    val isScientificExpanded: Boolean = false,
    val history: List<HistoryEntry> = emptyList(),
    /** True while incognito is on: results are shown as usual but never recorded in history. */
    val isIncognito: Boolean = false
)

sealed interface CalculatorAction {
    data class InputToken(val token: String) : CalculatorAction
    data class MoveCursor(val position: Int) : CalculatorAction
    data object Backspace : CalculatorAction
    data object ClearAll : CalculatorAction
    data object Evaluate : CalculatorAction
    data object ToggleAngleMode : CalculatorAction
    data object ToggleInverse : CalculatorAction
    data object ToggleScientific : CalculatorAction
    data class SelectHistory(val entry: HistoryEntry) : CalculatorAction
    data object ClearHistory : CalculatorAction
    /** Clipboard text; cleaned by `PasteSanitizer` and inserted at the cursor (or replaces a shown result). */
    data class PasteText(val rawText: String) : CalculatorAction

    /**
     * Turns incognito on or off. [CalculatorViewModel] sends this by itself whenever the persisted
     * `isIncognito` setting changes, so the UI only has to flip the setting.
     */
    data class SetIncognito(val enabled: Boolean) : CalculatorAction
}
