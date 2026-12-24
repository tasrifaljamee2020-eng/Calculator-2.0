package com.tasri.calculator

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tasri.calculator.data.DataStoreHistoryStore
import com.tasri.calculator.data.HistoryStore
import com.tasri.calculator.data.calculatorHistoryDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Single entry point for the UI: collect [uiState], call [onAction]. All calculator logic lives in
 * [CalculatorReducer]; this class only wires it to persisted history. Call [onAction] from the main thread.
 *
 * Incognito: [incognitoSource] is the persisted `isIncognito` setting. Every change is turned into a
 * `SetIncognito` action, and the reducer then stops reporting finished calculations, so nothing reaches
 * [historyStore]. The UI never has to sync the flag by hand. [setIncognito] is there for tests and manual use.
 */
class CalculatorViewModel(
    private val historyStore: HistoryStore,
    private val reducer: CalculatorReducer = CalculatorReducer(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    incognitoSource: Flow<Boolean> = emptyFlow()
) : ViewModel() {

    private val core = MutableStateFlow(CalculatorUiState())

    val uiState: StateFlow<CalculatorUiState> =
        combine(core, historyStore.history) { state, history -> state.copy(history = history) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalculatorUiState())

    init {
        viewModelScope.launch {
            incognitoSource.distinctUntilChanged().collect { enabled ->
                onAction(CalculatorAction.SetIncognito(enabled))
            }
        }
    }

    fun onAction(action: CalculatorAction) {
        val output = reducer.reduce(core.value, action)
        core.value = output.state
        output.completed?.let { done ->
            // Belt and braces: the reducer already reports nothing while incognito.
            if (!output.state.isIncognito) {
                viewModelScope.launch { historyStore.add(done.expression, done.result, clock()) }
            }
        }
        if (output.clearHistory) {
            viewModelScope.launch { historyStore.clear() }
        }
    }

    fun setIncognito(enabled: Boolean) = onAction(CalculatorAction.SetIncognito(enabled))

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                CalculatorViewModel(
                    historyStore = DataStoreHistoryStore(app.calculatorHistoryDataStore),
                    incognitoSource = PreferencesStore.get(app).settings.map { it?.isIncognito ?: false }
                )
            }
        }
    }
}
