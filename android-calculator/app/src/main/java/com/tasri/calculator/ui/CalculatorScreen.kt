package com.tasri.calculator.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tasri.calculator.CalculatorViewModel
import com.tasri.calculator.CustomizationSettings
import com.tasri.calculator.ui.components.AboutDialog
import com.tasri.calculator.ui.components.CalculatorDisplaySection
import com.tasri.calculator.ui.components.CompactLandscapeKeypad
import com.tasri.calculator.ui.components.CustomizationSheet
import com.tasri.calculator.ui.components.PortraitKeypad
import com.tasri.calculator.ui.components.TabletDualKeypad
import com.tasri.calculator.ui.theme.calculatorColors

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalculatorScreen(
    settings: CustomizationSettings,
    onUpdateCustomization: (CustomizationSettings) -> Unit,
    viewModel: CalculatorViewModel = viewModel(factory = CalculatorViewModel.Factory),
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MaterialTheme.calculatorColors
    val configuration = LocalConfiguration.current

    var isHistoryOpen by rememberSaveable { mutableStateOf(false) }
    var showCustomizationSheet by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    // Strict tablet/phone layout rule:
    // Dual-pane (scientific left + numpad right) ONLY when physically in LANDSCAPE.
    // Portrait (even on ~600dp tablets like Galaxy Tab A7 Lite) ALWAYS renders full-width single keypad.
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape && configuration.screenHeightDp < 480
    val isWidePortrait = !isLandscape && configuration.screenWidthDp >= 540

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBackground)
            .systemBarsPadding()
    ) {
        if (isLandscape) {
            Column(modifier = Modifier.fillMaxSize()) {
                CalculatorDisplaySection(
                    state = state,
                    isHistoryOpen = isHistoryOpen,
                    isCompactHeight = isCompactHeight,
                    onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                    onSetHistoryOpen = { isHistoryOpen = it },
                    onAction = viewModel::onAction,
                    onOpenCustomize = { showCustomizationSheet = true },
                    onOpenAboutDialog = { showAboutDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (isCompactHeight) 0.36f else 0.42f)
                )

                if (isCompactHeight) {
                    CompactLandscapeKeypad(
                        state = state,
                        keyShape = settings.keyShape,
                        onAction = viewModel::onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.64f)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                } else {
                    TabletDualKeypad(
                        state = state,
                        keyShape = settings.keyShape,
                        onAction = viewModel::onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.58f)
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            }
        } else {
            val displayWeight = when {
                isHistoryOpen -> 0.54f
                state.isScientificExpanded -> 0.34f
                else -> 0.42f
            }

            Column(modifier = Modifier.fillMaxSize()) {
                CalculatorDisplaySection(
                    state = state,
                    isHistoryOpen = isHistoryOpen,
                    isCompactHeight = false,
                    onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                    onSetHistoryOpen = { isHistoryOpen = it },
                    onAction = viewModel::onAction,
                    onOpenCustomize = { showCustomizationSheet = true },
                    onOpenAboutDialog = { showAboutDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(displayWeight)
                )

                PortraitKeypad(
                    state = state,
                    keyShape = settings.keyShape,
                    isWidePortrait = isWidePortrait,
                    onAction = viewModel::onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f - displayWeight)
                        .fillMaxHeight()
                        .padding(
                            horizontal = if (isWidePortrait) 20.dp else 12.dp,
                            vertical = if (isWidePortrait) 12.dp else 8.dp
                        )
                )
            }
        }
    }

    if (showCustomizationSheet) {
        CustomizationSheet(
            settings = settings,
            onUpdateSettings = onUpdateCustomization,
            onDismiss = { showCustomizationSheet = false }
        )
    }

    if (showAboutDialog) {
        AboutDialog(
            onDismiss = { showAboutDialog = false }
        )
    }
}