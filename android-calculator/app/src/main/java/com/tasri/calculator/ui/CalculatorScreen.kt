// === ui\CalculatorScreen.kt ===
package com.tasri.calculator.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Bitmap
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tasri.calculator.CalculatorAction
import com.tasri.calculator.CalculatorViewModel
import com.tasri.calculator.CustomizationSettings
import com.tasri.calculator.KeyShape
import com.tasri.calculator.StylePreset
import com.tasri.calculator.media.GlassBackdropEngine
import com.tasri.calculator.ui.components.AboutDialog
import com.tasri.calculator.ui.components.CalculatorDisplaySection
import com.tasri.calculator.ui.components.CompactLandscapeKeypad
import com.tasri.calculator.ui.components.CustomizationSheet
import com.tasri.calculator.ui.components.DateCalculatorScreen
import com.tasri.calculator.ui.components.FinanceToolsScreen
import com.tasri.calculator.ui.components.GlassBackdropState
import com.tasri.calculator.ui.components.PortraitKeypad
import com.tasri.calculator.ui.components.TabletDualKeypad
import com.tasri.calculator.ui.components.UnitConverterSheet
import com.tasri.calculator.ui.components.copySensitiveText
import com.tasri.calculator.ui.components.readClipboardText
import com.tasri.calculator.ui.theme.calculatorColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object LockSession {
    @Volatile var authenticatedInThisProcess = false
}

private val MATH_ACCESSORY_KEYS = listOf(
    "+", "\u2212", "\u00D7", "\u00F7", "^", "(", ")", "\u221A", "\u03C0", "="
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalculatorScreen(
    settings: CustomizationSettings,
    onUpdateCustomization: (CustomizationSettings) -> Unit,
    viewModel: CalculatorViewModel = viewModel(factory = CalculatorViewModel.Factory),
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val trimGeneration by GlassBackdropEngine.trimGeneration.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val colors = MaterialTheme.calculatorColors
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusRequester = remember { FocusRequester() }

    var isHistoryOpen by rememberSaveable { mutableStateOf(false) }
    var showCustomizationSheet by rememberSaveable { mutableStateOf(false) }
    var showUnitConverter by rememberSaveable { mutableStateOf(false) }
    var showDateCalculator by rememberSaveable { mutableStateOf(false) }
    var showFinanceTools by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    // Soft keyboard & voice dictation input buffer.
    var softInputValue by remember { mutableStateOf(TextFieldValue("")) }
    var isSoftInputFocused by remember { mutableStateOf(false) }

    val safeSettings = remember(settings) { settings.withSafeRanges() }
    val keyOrder = remember(safeSettings.keypadPreset, safeSettings.customKeyOrder) {
        safeSettings.resolvedKeyOrder()
    }
    val isGlassEnabled = safeSettings.isGlassEnabled
    val isUltraLightMode = safeSettings.isUltraLightMode
    val isStockGoogle = safeSettings.stylePreset == StylePreset.STOCK_GOOGLE

    // ---- Biometric / Device Credential App Lock (platform APIs only) ----
    var isLocked by remember {
        mutableStateOf(
            safeSettings.isBiometricLockEnabled &&
                !LockSession.authenticatedInThisProcess &&
                canAuthenticateWithDeviceOrBiometric(context)
        )
    }
    var lockErrorMessage by remember { mutableStateOf<String?>(null) }
    var isAuthenticating by remember { mutableStateOf(false) }
    var shouldAutoPromptUnlock by remember { mutableStateOf(isLocked) }
    var activeCancellationSignal by remember { mutableStateOf<CancellationSignal?>(null) }
    var wasStopped by rememberSaveable { mutableStateOf(false) }
    var didEvaluateInitialLock by remember { mutableStateOf(false) }

    val currentLockEnabled by rememberUpdatedState(safeSettings.isBiometricLockEnabled)
    val currentIsAuthenticating by rememberUpdatedState(isAuthenticating)
    val currentShowCustomization by rememberUpdatedState(showCustomizationSheet)

    @Suppress("DEPRECATION")
    val legacyCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isAuthenticating = false
        if (result.resultCode == Activity.RESULT_OK) {
            isLocked = false
            lockErrorMessage = null
        } else {
            lockErrorMessage = "Authentication cancelled"
        }
    }

    val triggerUnlockPrompt: () -> Unit = remember(context, legacyCredentialLauncher) {
        {
            if (!isAuthenticating) {
                if (!canAuthenticateWithDeviceOrBiometric(context)) {
                    // Gracefully bypass so users with no screen lock cannot lock themselves out.
                    isLocked = false
                    lockErrorMessage = null
                } else {
                    val activity = context.findActivity()
                    if (activity != null) {
                        isAuthenticating = true
                        lockErrorMessage = null
                        authenticateWithPlatform(
                            activity = activity,
                            onCreateSignal = { activeCancellationSignal = it },
                            onLaunchLegacyIntent = { intent -> legacyCredentialLauncher.launch(intent) },
                            onSuccess = {
                                LockSession.authenticatedInThisProcess = true
                                activeCancellationSignal = null
                                isAuthenticating = false
                                isLocked = false
                                lockErrorMessage = null
                            },
                            onUnavailable = {
                                LockSession.authenticatedInThisProcess = true
                                activeCancellationSignal = null
                                isAuthenticating = false
                                isLocked = false
                                lockErrorMessage = null
                            },
                            onError = { message ->
                                activeCancellationSignal = null
                                isAuthenticating = false
                                lockErrorMessage = message
                            }
                        )
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeCancellationSignal?.cancel()
            activeCancellationSignal = null
        }
    }

    // Handle initial load / toggling biometric lock off or on.
    LaunchedEffect(safeSettings.isBiometricLockEnabled) {
        if (!safeSettings.isBiometricLockEnabled) {
            LockSession.authenticatedInThisProcess = false
            activeCancellationSignal?.cancel()
            activeCancellationSignal = null
            isAuthenticating = false
            isLocked = false
            lockErrorMessage = null
            shouldAutoPromptUnlock = false
            didEvaluateInitialLock = true
        } else if (!didEvaluateInitialLock) {
            didEvaluateInitialLock = true
            // Do not lock immediately if user just toggled the switch on inside Customize.
            if (!currentShowCustomization && canAuthenticateWithDeviceOrBiometric(context)) {
                isLocked = true
                shouldAutoPromptUnlock = true
            }
        }
    }

    // Clear soft input buffer when Soft Keyboard mode is disabled.
    LaunchedEffect(safeSettings.isSoftKeyboardEnabled) {
        if (!safeSettings.isSoftKeyboardEnabled) {
            softInputValue = TextFieldValue("")
            isSoftInputFocused = false
        }
    }

    var isStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isStarted = true
                    if (wasStopped && currentLockEnabled && !currentIsAuthenticating) {
                        if (canAuthenticateWithDeviceOrBiometric(context)) {
                            isLocked = true
                            lockErrorMessage = null
                            shouldAutoPromptUnlock = true
                        } else {
                            isLocked = false
                        }
                    }
                    wasStopped = false
                }
                Lifecycle.Event.ON_STOP -> {
                    isStarted = false
                    if (!currentIsAuthenticating) {
                        wasStopped = true
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isLocked, isStarted, shouldAutoPromptUnlock) {
        if (isLocked && isStarted && shouldAutoPromptUnlock) {
            shouldAutoPromptUnlock = false
            triggerUnlockPrompt()
        }
    }

    var sharpAndroidBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sharpBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var frostedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var loadedBackdropKey by remember { mutableStateOf<Pair<Boolean, Long>?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    // Keep ViewModel incognito flag synced with settings.
    LaunchedEffect(safeSettings.isIncognito) {
        viewModel.setIncognito(safeSettings.isIncognito)
    }

    // Release backdrop bitmaps immediately when trimmed while backgrounded.
    LaunchedEffect(trimGeneration) {
        if (trimGeneration > 0L && !isStarted) {
            sharpAndroidBitmap = null
            sharpBitmap = null
            frostedBitmap = null
            loadedBackdropKey = null
        }
    }

    // Load sharp backdrop (custom wallpaper or procedural aurora) off the main thread when started.
    val targetBackdropKey = safeSettings.hasCustomWallpaper to safeSettings.wallpaperVersion
    LaunchedEffect(isGlassEnabled, isStarted, targetBackdropKey) {
        if (!isGlassEnabled) {
            sharpAndroidBitmap = null
            sharpBitmap = null
            frostedBitmap = null
            loadedBackdropKey = null
            return@LaunchedEffect
        }
        if (isStarted && (sharpAndroidBitmap == null || loadedBackdropKey != targetBackdropKey)) {
            val loaded = GlassBackdropEngine.loadSharpBackdrop(context)
            sharpAndroidBitmap = loaded
            sharpBitmap = loaded.asImageBitmap()
            loadedBackdropKey = targetBackdropKey
        }
    }

    // Build pre-blurred & vibrancy-boosted backdrop off the main thread when sliders or backdrop change.
    LaunchedEffect(
        sharpAndroidBitmap,
        isGlassEnabled,
        isUltraLightMode,
        safeSettings.glassBlurRadius,
        safeSettings.glassVibrancy
    ) {
        val sharp = sharpAndroidBitmap
        if (!isGlassEnabled || isUltraLightMode || sharp == null) {
            frostedBitmap = null
            return@LaunchedEffect
        }
        if (frostedBitmap != null) {
            delay(50)
        }
        val frosted = withContext(Dispatchers.Default) {
            GlassBackdropEngine.buildFrostedBackdrop(
                source = sharp,
                blurRadius = safeSettings.glassBlurRadius,
                vibrancy = safeSettings.glassVibrancy
            ).asImageBitmap()
        }
        frostedBitmap = frosted
    }

    val glassBackdrop = remember(
        isGlassEnabled,
        isUltraLightMode,
        frostedBitmap,
        rootOrigin,
        rootSize,
        safeSettings.glassOpacity
    ) {
        val frosted = frostedBitmap
        if (
            isGlassEnabled &&
            !isUltraLightMode &&
            frosted != null &&
            rootSize.width > 0 &&
            rootSize.height > 0
        ) {
            GlassBackdropState(
                frostedBitmap = frosted,
                rootOrigin = rootOrigin,
                rootSize = rootSize,
                glassOpacity = safeSettings.glassOpacity
            )
        } else {
            null
        }
    }

    val isAnyOverlayOpen =
        showCustomizationSheet ||
            showAboutDialog ||
            showUnitConverter ||
            showDateCalculator ||
            showFinanceTools ||
            isLocked

    LaunchedEffect(isAnyOverlayOpen) {
        if (!isAnyOverlayOpen) {
            focusRequester.requestFocus()
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    // Strict tablet/phone layout rule:
    // Dual-pane (scientific left + numpad right) ONLY when physically in LANDSCAPE.
    // Portrait (even on ~600dp tablets like Galaxy Tab A7 Lite) ALWAYS renders full-width single keypad.
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape && configuration.screenHeightDp < 480
    val isWidePortrait = !isLandscape && configuration.screenWidthDp >= 540
    val isNarrowFloating = configuration.screenWidthDp < 350 || (!isLandscape && configuration.screenHeightDp < 560)
    val canHandleKeys = !isAnyOverlayOpen && !isSoftInputFocused
    val isDarkSurface = colors.displayBackground.luminance() < 0.5f
    val scrimBaseColor = if (isDarkSurface) Color.Black else MaterialTheme.colorScheme.surface
    val showBackdrop = isGlassEnabled && sharpBitmap != null
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    val onToggleIncognito = remember(safeSettings, onUpdateCustomization) {
        { onUpdateCustomization(safeSettings.copy(isIncognito = !safeSettings.isIncognito)) }
    }

    val submitSoftInput: (Boolean) -> Unit = { shouldEvaluate ->
        val rawText = softInputValue.text
        if (rawText.isNotBlank()) {
            viewModel.onAction(CalculatorAction.PasteText(rawText))
            softInputValue = TextFieldValue("")
        }
        if (shouldEvaluate) {
            viewModel.onAction(CalculatorAction.Evaluate)
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val handleAccessoryKey: (String) -> Unit = { symbol ->
        if (symbol == "=") {
            submitSoftInput(true)
        } else if (softInputValue.text.isNotEmpty() || isSoftInputFocused) {
            val current = softInputValue.text
            val selStart = softInputValue.selection.min.coerceIn(0, current.length)
            val selEnd = softInputValue.selection.max.coerceIn(selStart, current.length)
            val nextText = current.substring(0, selStart) + symbol + current.substring(selEnd)
            val nextCursor = selStart + symbol.length
            softInputValue = TextFieldValue(
                text = nextText,
                selection = TextRange(nextCursor)
            )
        } else {
            viewModel.onAction(CalculatorAction.InputToken(symbol))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.displayBackground)
            .onGloballyPositioned { coords ->
                rootOrigin = coords.positionInRoot()
                rootSize = coords.size
            }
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
                            copySensitiveText(context, toCopy)
                        },
                        onPaste = {
                            val text = readClipboardText(context)
                            if (!text.isNullOrEmpty()) {
                                viewModel.onAction(CalculatorAction.PasteText(text))
                            }
                        },
                        onAction = viewModel::onAction
                    )
                }
            }
    ) {
        if (showBackdrop) {
            sharpBitmap?.let { backdrop ->
                Image(
                    bitmap = backdrop,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scrimBaseColor.copy(alpha = safeSettings.backdropDim))
                )
            }
        }

        val showAccessoryStrip = safeSettings.isSoftKeyboardEnabled && isImeVisible && !isAnyOverlayOpen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (showAccessoryStrip) 50.dp else 0.dp)
            ) {
            if (isLandscape) {
                Column(modifier = Modifier.fillMaxSize()) {
                    CalculatorDisplaySection(
                        state = state,
                        isHistoryOpen = isHistoryOpen,
                        isCompactHeight = isCompactHeight,
                        isUltraLightMode = isUltraLightMode,
                        isGlassEnabled = showBackdrop,
                        isStockGoogle = isStockGoogle,
                        numberGrouping = safeSettings.numberGrouping,
                        isIncognito = safeSettings.isIncognito,
                        isSimpleMode = safeSettings.isSimpleMode,
                        isSoftKeyboardEnabled = safeSettings.isSoftKeyboardEnabled,
                        softInputValue = softInputValue,
                        onSoftInputValueChange = { softInputValue = it },
                        onSoftInputFocusChanged = { isSoftInputFocused = it },
                        onSubmitSoftInput = { submitSoftInput(false) },
                        onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                        onSetHistoryOpen = { isHistoryOpen = it },
                        onAction = viewModel::onAction,
                        onToggleIncognito = onToggleIncognito,
                        onOpenUnitConverter = { showUnitConverter = true },
                        onOpenDateCalculator = { showDateCalculator = true },
                        onOpenFinanceTools = { showFinanceTools = true },
                        onOpenCustomize = { showCustomizationSheet = true },
                        onOpenAboutDialog = { showAboutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (showAccessoryStrip) 1f else if (isCompactHeight) 0.44f else 0.42f)
                    )

                    if (!showAccessoryStrip) {
                        if (isCompactHeight) {
                        CompactLandscapeKeypad(
                            state = state,
                            keyOrder = keyOrder,
                            keyShape = safeSettings.keyShape,
                            isUltraLightMode = isUltraLightMode,
                            isNarrowFloating = isNarrowFloating,
                            glassBackdrop = glassBackdrop,
                            onAction = viewModel::onAction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.56f)
                                .padding(
                                    horizontal = if (isNarrowFloating) 4.dp else 12.dp,
                                    vertical = if (isNarrowFloating) 4.dp else 6.dp
                                )
                        )
                    } else {
                        TabletDualKeypad(
                            state = state,
                            keyOrder = keyOrder,
                            keyShape = safeSettings.keyShape,
                            isUltraLightMode = isUltraLightMode,
                            isNarrowFloating = isNarrowFloating,
                            glassBackdrop = glassBackdrop,
                            onAction = viewModel::onAction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.58f)
                                .padding(
                                    horizontal = if (isNarrowFloating) 4.dp else 20.dp,
                                    vertical = if (isNarrowFloating) 4.dp else 12.dp
                                )
                        )
                    }
                    }
                }
            } else {
                val isStockGoogleCompactPortrait =
                    isStockGoogle && !isWidePortrait && !state.isScientificExpanded && !isHistoryOpen

                val isCircleNonStock = !isStockGoogle && !isWidePortrait &&
                    !state.isScientificExpanded && !isHistoryOpen &&
                    safeSettings.keyShape == KeyShape.CIRCLE
                val baseKeypadWeight = when {
                    isHistoryOpen -> 0.46f
                    state.isScientificExpanded -> 0.66f
                    isStockGoogleCompactPortrait -> 0.65f
                    isCircleNonStock -> 0.62f
                    else -> 0.58f
                }
                val targetKeypadWeight = (baseKeypadWeight * safeSettings.keypadHeightScale)
                    .coerceIn(0.40f, 0.72f)
                val scaledKeypadWeight = if (isUltraLightMode) {
                    targetKeypadWeight
                } else {
                    animateFloatAsState(
                        targetValue = targetKeypadWeight,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "keypadWeight"
                    ).value
                }
                val displayWeight = (1f - scaledKeypadWeight).coerceIn(0.28f, 0.60f)

                val keypadHorizontalPadding = when {
                    isNarrowFloating -> 4.dp
                    isWidePortrait -> 20.dp
                    isStockGoogleCompactPortrait -> 6.dp
                    else -> 12.dp
                }
                val keypadVerticalPadding = when {
                    isNarrowFloating -> 4.dp
                    isWidePortrait -> 12.dp
                    else -> 8.dp
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    CalculatorDisplaySection(
                        state = state,
                        isHistoryOpen = isHistoryOpen,
                        isCompactHeight = false,
                        isUltraLightMode = isUltraLightMode,
                        isGlassEnabled = showBackdrop,
                        isStockGoogle = isStockGoogle,
                        numberGrouping = safeSettings.numberGrouping,
                        isIncognito = safeSettings.isIncognito,
                        isSimpleMode = safeSettings.isSimpleMode,
                        isSoftKeyboardEnabled = safeSettings.isSoftKeyboardEnabled,
                        softInputValue = softInputValue,
                        onSoftInputValueChange = { softInputValue = it },
                        onSoftInputFocusChanged = { isSoftInputFocused = it },
                        onSubmitSoftInput = { submitSoftInput(false) },
                        onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                        onSetHistoryOpen = { isHistoryOpen = it },
                        onAction = viewModel::onAction,
                        onToggleIncognito = onToggleIncognito,
                        onOpenUnitConverter = { showUnitConverter = true },
                        onOpenDateCalculator = { showDateCalculator = true },
                        onOpenFinanceTools = { showFinanceTools = true },
                        onOpenCustomize = { showCustomizationSheet = true },
                        onOpenAboutDialog = { showAboutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (showAccessoryStrip) 1f else displayWeight)
                    )

                    if (!showAccessoryStrip) {
                        PortraitKeypad(
                        state = state,
                        keyOrder = keyOrder,
                        keyShape = safeSettings.keyShape,
                        isWidePortrait = isWidePortrait,
                        isUltraLightMode = isUltraLightMode,
                        isStockGoogle = isStockGoogle,
                        isHistoryOpen = isHistoryOpen,
                        isNarrowFloating = isNarrowFloating,
                        glassBackdrop = glassBackdrop,
                        onAction = viewModel::onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(scaledKeypadWeight)
                            .padding(
                                horizontal = keypadHorizontalPadding,
                                vertical = keypadVerticalPadding
                            )
                    )
                    }
                }
            }

            // Slim 1-line Math Accessory Strip docked right above the soft keyboard.
            }
            if (showAccessoryStrip) {
                MathAccessoryStrip(
                    isGlassEnabled = showBackdrop,
                    onKeyPress = handleAccessoryKey,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                )
            }
        }

        // Full-screen tool overlays (rendered directly inside the root Box for seamless glass)
        FullScreenToolOverlay(
            visible = showUnitConverter,
            isUltraLightMode = isUltraLightMode
        ) {
            UnitConverterSheet(
                keyShape = safeSettings.keyShape,
                isUltraLightMode = isUltraLightMode,
                numberGrouping = safeSettings.numberGrouping,
                glassBackdrop = if (isUltraLightMode) null else glassBackdrop,
                backdropDim = safeSettings.backdropDim,
                onSendToCalculator = { rawValue ->
                    viewModel.onAction(CalculatorAction.PasteText(rawValue))
                    showUnitConverter = false
                },
                onDismiss = { showUnitConverter = false }
            )
        }

        FullScreenToolOverlay(
            visible = showDateCalculator,
            isUltraLightMode = isUltraLightMode
        ) {
            DateCalculatorScreen(
                settings = safeSettings,
                onUpdateSettings = onUpdateCustomization,
                glassBackdrop = if (isUltraLightMode) null else glassBackdrop,
                backdropDim = safeSettings.backdropDim,
                isUltraLightMode = isUltraLightMode,
                onDismiss = { showDateCalculator = false }
            )
        }

        FullScreenToolOverlay(
            visible = showFinanceTools,
            isUltraLightMode = isUltraLightMode
        ) {
            FinanceToolsScreen(
                numberGrouping = safeSettings.numberGrouping,
                glassBackdrop = if (isUltraLightMode) null else glassBackdrop,
                backdropDim = safeSettings.backdropDim,
                isUltraLightMode = isUltraLightMode,
                onSendToCalculator = { rawValue ->
                    viewModel.onAction(CalculatorAction.PasteText(rawValue))
                    showFinanceTools = false
                },
                onDismiss = { showFinanceTools = false }
            )
        }

        // Frosted Biometric / PIN Lock Overlay
        if (isLocked) {
            AppLockOverlay(
                frostedBitmap = if (isGlassEnabled && !isUltraLightMode) frostedBitmap else null,
                scrimBaseColor = scrimBaseColor,
                errorMessage = lockErrorMessage,
                onUnlock = triggerUnlockPrompt
            )
        }
    }

    if (showCustomizationSheet && !isLocked) {
        CustomizationSheet(
            settings = safeSettings,
            onUpdateSettings = onUpdateCustomization,
            onDismiss = { showCustomizationSheet = false }
        )
    }

    if (showAboutDialog && !isLocked) {
        AboutDialog(
            onDismiss = { showAboutDialog = false }
        )
    }
}

@Composable
private fun FullScreenToolOverlay(
    visible: Boolean,
    isUltraLightMode: Boolean,
    content: @Composable () -> Unit
) {
    if (isUltraLightMode) {
        if (visible) {
            content()
        }
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(durationMillis = 200)) + slideInVertically(
                initialOffsetY = { it / 10 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(animationSpec = tween(durationMillis = 150)) + slideOutVertically(
                targetOffsetY = { it / 10 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        ) {
            content()
        }
    }
}

@Composable
private fun MathAccessoryStrip(
    isGlassEnabled: Boolean,
    onKeyPress: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.calculatorColors
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    val barColor = if (isGlassEnabled) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Surface(
        modifier = modifier,
        color = barColor,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (symbol in MATH_ACCESSORY_KEYS) {
                val isEquals = symbol == "="
                val containerColor = if (isEquals) {
                    colors.equalsContainer
                } else {
                    colors.operatorContainer
                }
                val contentColor = if (isEquals) {
                    colors.equalsContent
                } else {
                    colors.operatorContent
                }
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onKeyPress(symbol)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = containerColor,
                    contentColor = contentColor,
                    modifier = Modifier
                        .height(38.dp)
                        .defaultMinSize(minWidth = 38.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = symbol,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLockOverlay(
    frostedBitmap: ImageBitmap?,
    scrimBaseColor: Color,
    errorMessage: String?,
    onUnlock: () -> Unit
) {
    val colors = MaterialTheme.calculatorColors
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        if (frostedBitmap != null) {
            Image(
                bitmap = frostedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBaseColor.copy(alpha = 0.72f))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.displayBackground)
            )
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                alpha = if (frostedBitmap != null) 0.90f else 1f
            ),
            tonalElevation = 6.dp,
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 28.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LockGlyph(
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = "Calculator locked",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Unlock with biometrics or your device PIN to view your calculations.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onUnlock,
                    shape = CircleShape
                ) {
                    Text(
                        text = "Unlock",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LockGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.11f

        // Shackle arc
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.27f, h * 0.12f),
            size = Size(w * 0.46f, h * 0.46f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        // Shackle straight legs
        drawLine(
            color = color,
            start = Offset(w * 0.27f, h * 0.35f),
            end = Offset(w * 0.27f, h * 0.48f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.73f, h * 0.35f),
            end = Offset(w * 0.73f, h * 0.48f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        // Lock body
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.16f, h * 0.44f),
            size = Size(w * 0.68f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun canAuthenticateWithDeviceOrBiometric(context: Context): Boolean {
    val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    if (keyguard?.isDeviceSecure == true) return true

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val biometricManager = context.getSystemService(BiometricManager::class.java)
        if (biometricManager != null) {
            val status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                biometricManager.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                @Suppress("DEPRECATION")
                biometricManager.canAuthenticate()
            }
            if (status == BiometricManager.BIOMETRIC_SUCCESS) return true
        }
    }
    return false
}

private fun authenticateWithPlatform(
    activity: Activity,
    onCreateSignal: (CancellationSignal) -> Unit,
    onLaunchLegacyIntent: (android.content.Intent) -> Unit,
    onSuccess: () -> Unit,
    onUnavailable: () -> Unit,
    onError: (String?) -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val builder = BiometricPrompt.Builder(activity)
            .setTitle("Unlock Calculator")
            .setSubtitle("Verify your identity to continue")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }

        val signal = CancellationSignal()
        onCreateSignal(signal)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                val isUnavailable = errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                    errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT ||
                    errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE ||
                    errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL
                val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                if (isUnavailable && keyguard?.isDeviceSecure != true) {
                    onUnavailable()
                } else {
                    val message = when (errorCode) {
                        BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
                        BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> "Authentication cancelled"
                        else -> errString?.toString()
                    }
                    onError(message)
                }
            }
        }
        try {
            builder.build().authenticate(signal, activity.mainExecutor, callback)
        } catch (e: RuntimeException) {
            val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (keyguard?.isDeviceSecure != true) {
                onUnavailable()
            } else {
                onError("Could not start authentication")
            }
        }
    } else {
        // API 26-28 fallback: KeyguardManager confirm device credential intent.
        val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        @Suppress("DEPRECATION")
        val intent = keyguard?.createConfirmDeviceCredentialIntent(
            "Unlock Calculator",
            "Verify your identity to continue"
        )
        if (intent == null) {
            onUnavailable()
        } else {
            onLaunchLegacyIntent(intent)
        }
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
