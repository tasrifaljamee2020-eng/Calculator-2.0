package com.tasri.calculator

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tasri.calculator.ui.CalculatorScreen
import com.tasri.calculator.ui.theme.CalculatorTheme
import com.tasri.calculator.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialThemeMode = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            ?.let { saved -> ThemeMode.entries.firstOrNull { it.name == saved } }
            ?: ThemeMode.SYSTEM

        setContent {
            var themeMode by remember { mutableStateOf(initialThemeMode) }
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            val windowSizeClass = calculateWindowSizeClass(this)
            val calculatorViewModel: CalculatorViewModel = viewModel(
                factory = CalculatorViewModel.Factory
            )
            val state by calculatorViewModel.uiState.collectAsStateWithLifecycle()

            CalculatorTheme(themeMode = themeMode) {
                CalculatorScreen(
                    state = state,
                    windowSizeClass = windowSizeClass,
                    themeMode = themeMode,
                    onThemeModeChange = { selected ->
                        themeMode = selected
                        prefs.edit().putString(KEY_THEME_MODE, selected.name).apply()
                    },
                    onAction = calculatorViewModel::onAction
                )
            }
        }
    }

    private companion object {
        const val PREFS_NAME = "calculator_ui_prefs"
        const val KEY_THEME_MODE = "theme_mode"
    }
}