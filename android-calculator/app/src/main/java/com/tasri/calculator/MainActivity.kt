package com.tasri.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/** Phase 1 placeholder: a bare keypad that proves engine + ViewModel + history are wired up. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PlaceholderCalculator()
                }
            }
        }
    }
}

private val KEY_ROWS: List<List<String>> = listOf(
    listOf("C", "(", ")", "\u232B"),
    listOf("sin(", "\u03C0", "^", "!"),
    listOf("7", "8", "9", "\u00F7"),
    listOf("4", "5", "6", "\u00D7"),
    listOf("1", "2", "3", "\u2212"),
    listOf("0", ".", "=", "+")
)

private fun actionFor(label: String): CalculatorAction = when (label) {
    "C" -> CalculatorAction.ClearAll
    "\u232B" -> CalculatorAction.Backspace
    "=" -> CalculatorAction.Evaluate
    else -> CalculatorAction.InputToken(label)
}

@Composable
private fun PlaceholderCalculator(
    viewModel: CalculatorViewModel = viewModel<CalculatorViewModel>(factory = CalculatorViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Calculator \u2013 Phase 1 engine check", style = MaterialTheme.typography.titleMedium)
        Text(state.expression.ifEmpty { "0" }, style = MaterialTheme.typography.headlineMedium)
        Text(state.errorMessage ?: state.livePreview, style = MaterialTheme.typography.headlineLarge)
        Text(
            "${state.angleMode} \u00B7 history: ${state.history.size}",
            style = MaterialTheme.typography.bodyMedium
        )

        for (row in KEY_ROWS) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (label in row) {
                    Button(
                        onClick = { viewModel.onAction(actionFor(label)) },
                        modifier = Modifier.weight(1f)
                    ) { Text(label) }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.onAction(CalculatorAction.ToggleAngleMode) }, modifier = Modifier.weight(1f)) {
                Text("DEG/RAD")
            }
            Button(onClick = { viewModel.onAction(CalculatorAction.ClearHistory) }, modifier = Modifier.weight(1f)) {
                Text("Clear history")
            }
        }

        for (entry in state.history.take(5)) {
            Text(
                "${entry.expression} = ${entry.result}",
                modifier = Modifier.clickable { viewModel.onAction(CalculatorAction.SelectHistory(entry)) }
            )
        }
    }
}
