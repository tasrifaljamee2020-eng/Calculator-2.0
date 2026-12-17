package com.tasri.calculator.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tasri.calculator.CalculatorAction
import com.tasri.calculator.CalculatorUiState
import com.tasri.calculator.ui.components.AboutDialog
import com.tasri.calculator.ui.components.CalculatorDisplaySection
import com.tasri.calculator.ui.components.CompactLandscapeKeypad
import com.tasri.calculator.ui.components.PortraitKeypad
import com.tasri.calculator.ui.components.TabletDualKeypad
import com.tasri.calculator.ui.components.ThemePickerDialog
import com.tasri.calculator.ui.theme.ThemeMode
import com.tasri.calculator.ui.theme.calculatorColors

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalculatorScreen(
    state: CalculatorUiState,
    windowSizeClass: WindowSizeClass,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.calculatorColors
    var isHistoryOpen by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    val isCompactHeight = windowSizeClass.heightSizeClass == WindowHeightSizeClass.Compact
    val isWideScreen = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBackground)
            .systemBarsPadding()
    ) {
        when {
            isCompactHeight -> {
                // Phone landscape: compact top display + wide side-by-side scientific & basic keypads.
                Column(modifier = Modifier.fillMaxSize()) {
                    CalculatorDisplaySection(
                        state = state,
                        isHistoryOpen = isHistoryOpen,
                        isCompactHeight = true,
                        onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                        onSetHistoryOpen = { isHistoryOpen = it },
                        onAction = onAction,
                        onOpenThemeDialog = { showThemeDialog = true },
                        onOpenAboutDialog = { showAboutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.36f)
                    )

                    CompactLandscapeKeypad(
                        state = state,
                        onAction = onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.64f)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            isWideScreen -> {
                // Tablet / foldable: generous flat display on top + dual-pane keypad below.
                Column(modifier = Modifier.fillMaxSize()) {
                    CalculatorDisplaySection(
                        state = state,
                        isHistoryOpen = isHistoryOpen,
                        isCompactHeight = false,
                        onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                        onSetHistoryOpen = { isHistoryOpen = it },
                        onAction = onAction,
                        onOpenThemeDialog = { showThemeDialog = true },
                        onOpenAboutDialog = { showAboutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.42f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.58f)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        TabletDualKeypad(
                            state = state,
                            onAction = onAction,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            else -> {
                // Phone portrait: 1:1 layout matching the Google Calculator screenshots.
                Column(modifier = Modifier.fillMaxSize()) {
                    val displayWeight = when {
                        isHistoryOpen -> 0.56f
                        state.isScientificExpanded -> 0.34f
                        else -> 0.42f
                    }

                    CalculatorDisplaySection(
                        state = state,
                        isHistoryOpen = isHistoryOpen,
                        isCompactHeight = false,
                        onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                        onSetHistoryOpen = { isHistoryOpen = it },
                        onAction = onAction,
                        onOpenThemeDialog = { showThemeDialog = true },
                        onOpenAboutDialog = { showAboutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(displayWeight)
                    )

                    AnimatedVisibility(
                        visible = true,
                        enter = expandVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f - displayWeight)
                    ) {
                        PortraitKeypad(
                            state = state,
                            onAction = onAction,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        ThemePickerDialog(
            currentMode = themeMode,
            onSelectMode = { mode ->
                onThemeModeChange(mode)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showAboutDialog) {
        AboutDialog(
            onDismiss = { showAboutDialog = false }
        )
    }
}