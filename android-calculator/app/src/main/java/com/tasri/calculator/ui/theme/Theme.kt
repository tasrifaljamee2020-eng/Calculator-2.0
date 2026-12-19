package com.tasri.calculator

import androidx.compose.runtime.Composable
import com.tasri.calculator.ui.CalculatorScreen as UiCalculatorScreen
import com.tasri.calculator.ui.theme.CalculatorTheme as UiCalculatorTheme

/**
 * Exposes [CalculatorTheme] and [CalculatorScreen] in `com.tasri.calculator` with the exact
 * signatures called by [MainActivity], while keeping the UI implementation under `com.tasri.calculator.ui.*`.
 */
@Composable
fun CalculatorTheme(
    settings: CustomizationSettings,
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    UiCalculatorTheme(
        settings = settings,
        darkTheme = darkTheme,
        content = content
    )
}

@Composable
fun CalculatorScreen(
    settings: CustomizationSettings,
    onUpdateCustomization: (CustomizationSettings) -> Unit
) {
    UiCalculatorScreen(
        settings = settings,
        onUpdateCustomization = onUpdateCustomization
    )
}