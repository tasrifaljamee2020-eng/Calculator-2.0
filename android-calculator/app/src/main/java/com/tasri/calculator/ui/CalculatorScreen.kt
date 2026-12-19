package com.tasri.calculator.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tasri.calculator.CalculatorAction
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
@Suppress("DEPRECATION")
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
    val clipboardManager = LocalClipboardManager.current
    val focusRequester = remember { FocusRequester() }

    var isHistoryOpen by rememberSaveable { mutableStateOf(false) }
    var showCustomizationSheet by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(showCustomizationSheet, showAboutDialog) {
        if (!showCustomizationSheet && !showAboutDialog) {
            focusRequester.requestFocus()
        }
    }

    // Strict tablet/phone layout rule:
    // Dual-pane (scientific left + numpad right) ONLY when physically in LANDSCAPE.
    // Portrait (even on ~600dp tablets like Galaxy Tab A7 Lite) ALWAYS renders full-width single keypad.
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape && configuration.screenHeightDp < 480
    val isWidePortrait = !isLandscape && configuration.screenWidthDp >= 540
    val isUltraLightMode = settings.isUltraLightMode
    val canHandleKeys = !showCustomizationSheet && !showAboutDialog

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBackground)
            .systemBarsPadding()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (!canHandleKeys) {
                    false
                } else {
                    handleHardwareKeyEvent(
                        event = event,
                        onCopy = {
                            val toCopy = state.livePreview
                                .ifEmpty { state.expression }
                                .replace('\u2212', '-')
                            if (toCopy.isNotEmpty()) {
                                clipboardManager.setText(AnnotatedString(toCopy))
                            }
                        },
                        onPaste = {
                            val text = clipboardManager.getText()?.text
                            if (!text.isNullOrEmpty()) {
                                viewModel.onAction(CalculatorAction.PasteText(text))
                            }
                        },
                        onAction = viewModel::onAction
                    )
                }
            }
    ) {
        if (isLandscape) {
            Column(modifier = Modifier.fillMaxSize()) {
                CalculatorDisplaySection(
                    state = state,
                    isHistoryOpen = isHistoryOpen,
                    isCompactHeight = isCompactHeight,
                    isUltraLightMode = isUltraLightMode,
                    onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                    onSetHistoryOpen = { isHistoryOpen = it },
                    onAction = viewModel::onAction,
                    onOpenCustomize = { showCustomizationSheet = true },
                    onOpenAboutDialog = { showAboutDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (isCompactHeight) 0.44f else 0.42f)
                )

                if (isCompactHeight) {
                    CompactLandscapeKeypad(
                        state = state,
                        keyShape = settings.keyShape,
                        isUltraLightMode = isUltraLightMode,
                        onAction = viewModel::onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.56f)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                } else {
                    TabletDualKeypad(
                        state = state,
                        keyShape = settings.keyShape,
                        isUltraLightMode = isUltraLightMode,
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
                    isUltraLightMode = isUltraLightMode,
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
                    isUltraLightMode = isUltraLightMode,
                    onAction = viewModel::onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f - displayWeight)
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

private fun handleHardwareKeyEvent(
    event: KeyEvent,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onAction: (CalculatorAction) -> Unit
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false

    if (event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed) {
        return when (event.key) {
            Key.C -> {
                onCopy()
                true
            }
            Key.V -> {
                onPaste()
                true
            }
            else -> false
        }
    }

    if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return false

    when (event.key) {
        Key.Enter, Key.NumPadEnter, Key.NumPadEquals -> {
            onAction(CalculatorAction.Evaluate)
            return true
        }
        Key.Equals -> if (!event.isShiftPressed) {
            onAction(CalculatorAction.Evaluate)
            return true
        }
        Key.Backspace -> {
            onAction(CalculatorAction.Backspace)
            return true
        }
        Key.Escape, Key.Delete -> {
            onAction(CalculatorAction.ClearAll)
            return true
        }
        else -> Unit
    }

    val unicode = event.nativeKeyEvent.unicodeChar
    if (unicode == 0) return false

    val ch = unicode.toChar()
    val token = when (ch) {
        in '0'..'9', '.', '+', '^', '%', '!', '(', ')' -> ch.toString()
        '-', '\u2212' -> "\u2212"
        '*', '\u00D7' -> "\u00D7"
        '/', '\u00F7' -> "\u00F7"
        else -> return false
    }
    onAction(CalculatorAction.InputToken(token))
    return true
}