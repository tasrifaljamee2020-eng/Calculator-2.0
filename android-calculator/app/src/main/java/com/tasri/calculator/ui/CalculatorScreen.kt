package com.tasri.calculator.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tasri.calculator.CalculatorAction
import com.tasri.calculator.CalculatorViewModel
import com.tasri.calculator.CustomizationSettings
import com.tasri.calculator.StylePreset
import com.tasri.calculator.media.GlassBackdropEngine
import com.tasri.calculator.ui.components.AboutDialog
import com.tasri.calculator.ui.components.CalculatorDisplaySection
import com.tasri.calculator.ui.components.CompactLandscapeKeypad
import com.tasri.calculator.ui.components.CustomizationSheet
import com.tasri.calculator.ui.components.GlassBackdropState
import com.tasri.calculator.ui.components.PortraitKeypad
import com.tasri.calculator.ui.components.TabletDualKeypad
import com.tasri.calculator.ui.components.UnitConverterSheet
import com.tasri.calculator.ui.theme.calculatorColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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
    val trimGeneration by GlassBackdropEngine.trimGeneration.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val colors = MaterialTheme.calculatorColors
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboardManager = LocalClipboardManager.current
    val focusRequester = remember { FocusRequester() }

    var isHistoryOpen by rememberSaveable { mutableStateOf(false) }
    var showCustomizationSheet by rememberSaveable { mutableStateOf(false) }
    var showUnitConverter by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    var isStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isStarted = true
                Lifecycle.Event.ON_STOP -> isStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var sharpAndroidBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sharpBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var frostedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var loadedBackdropKey by remember { mutableStateOf<Pair<Boolean, Long>?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    val safeSettings = remember(settings) { settings.withSafeRanges() }
    val keyOrder = remember(safeSettings.keypadPreset, safeSettings.customKeyOrder) {
        safeSettings.resolvedKeyOrder()
    }
    val isGlassEnabled = safeSettings.isGlassEnabled
    val isUltraLightMode = safeSettings.isUltraLightMode
    val isStockGoogle = safeSettings.stylePreset == StylePreset.STOCK_GOOGLE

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

    LaunchedEffect(showCustomizationSheet, showAboutDialog, showUnitConverter) {
        if (!showCustomizationSheet && !showAboutDialog && !showUnitConverter) {
            focusRequester.requestFocus()
        }
    }

    // Strict tablet/phone layout rule:
    // Dual-pane (scientific left + numpad right) ONLY when physically in LANDSCAPE.
    // Portrait (even on ~600dp tablets like Galaxy Tab A7 Lite) ALWAYS renders full-width single keypad.
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape && configuration.screenHeightDp < 480
    val isWidePortrait = !isLandscape && configuration.screenWidthDp >= 540
    val canHandleKeys = !showCustomizationSheet && !showAboutDialog && !showUnitConverter
    val isDarkSurface = colors.displayBackground.luminance() < 0.5f
    val scrimBaseColor = if (isDarkSurface) Color.Black else MaterialTheme.colorScheme.surface
    val showBackdrop = isGlassEnabled && sharpBitmap != null

    val onToggleIncognito = remember(safeSettings, onUpdateCustomization) {
        { onUpdateCustomization(safeSettings.copy(isIncognito = !safeSettings.isIncognito)) }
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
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
                        onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                        onSetHistoryOpen = { isHistoryOpen = it },
                        onAction = viewModel::onAction,
                        onToggleIncognito = onToggleIncognito,
                        onOpenUnitConverter = { showUnitConverter = true },
                        onOpenCustomize = { showCustomizationSheet = true },
                        onOpenAboutDialog = { showAboutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (isCompactHeight) 0.44f else 0.42f)
                    )

                    if (isCompactHeight) {
                        CompactLandscapeKeypad(
                            state = state,
                            keyOrder = keyOrder,
                            keyShape = safeSettings.keyShape,
                            isUltraLightMode = isUltraLightMode,
                            glassBackdrop = glassBackdrop,
                            onAction = viewModel::onAction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.56f)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    } else {
                        TabletDualKeypad(
                            state = state,
                            keyOrder = keyOrder,
                            keyShape = safeSettings.keyShape,
                            isUltraLightMode = isUltraLightMode,
                            glassBackdrop = glassBackdrop,
                            onAction = viewModel::onAction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.58f)
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            } else {
                val isStockGoogleCompactPortrait =
                    isStockGoogle && !isWidePortrait && !state.isScientificExpanded && !isHistoryOpen

                val isCircleNonStock = !isStockGoogle && !isWidePortrait &&
                    !state.isScientificExpanded && !isHistoryOpen &&
                    safeSettings.keyShape == com.tasri.calculator.KeyShape.CIRCLE
                val baseKeypadWeight = when {
                    isHistoryOpen -> 0.46f
                    state.isScientificExpanded -> 0.66f
                    isStockGoogleCompactPortrait -> 0.65f
                    isCircleNonStock -> 0.62f
                    else -> 0.58f
                }
                val scaledKeypadWeight = (baseKeypadWeight * safeSettings.keypadHeightScale)
                    .coerceIn(0.40f, 0.72f)
                val displayWeight = (1f - scaledKeypadWeight).coerceIn(0.28f, 0.60f)

                val keypadHorizontalPadding = when {
                    isWidePortrait -> 20.dp
                    isStockGoogleCompactPortrait -> 6.dp
                    else -> 12.dp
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
                        onToggleHistory = { isHistoryOpen = !isHistoryOpen },
                        onSetHistoryOpen = { isHistoryOpen = it },
                        onAction = viewModel::onAction,
                        onToggleIncognito = onToggleIncognito,
                        onOpenUnitConverter = { showUnitConverter = true },
                        onOpenCustomize = { showCustomizationSheet = true },
                        onOpenAboutDialog = { showAboutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(displayWeight)
                    )

                    PortraitKeypad(
                        state = state,
                        keyOrder = keyOrder,
                        keyShape = safeSettings.keyShape,
                        isWidePortrait = isWidePortrait,
                        isUltraLightMode = isUltraLightMode,
                        isStockGoogle = isStockGoogle,
                        isHistoryOpen = isHistoryOpen,
                        glassBackdrop = glassBackdrop,
                        onAction = viewModel::onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(scaledKeypadWeight)
                            .padding(
                                horizontal = keypadHorizontalPadding,
                                vertical = if (isWidePortrait) 12.dp else 8.dp
                            )
                    )
                }
            }
        }

        // Full-screen Unit Converter overlay (rendered directly inside the root Box for seamless glass)
        if (isUltraLightMode) {
            if (showUnitConverter) {
                UnitConverterSheet(
                    keyShape = safeSettings.keyShape,
                    isUltraLightMode = true,
                    numberGrouping = safeSettings.numberGrouping,
                    glassBackdrop = null,
                    backdropDim = safeSettings.backdropDim,
                    onSendToCalculator = { rawValue ->
                        viewModel.onAction(CalculatorAction.PasteText(rawValue))
                        showUnitConverter = false
                    },
                    onDismiss = { showUnitConverter = false }
                )
            }
        } else {
            AnimatedVisibility(
                visible = showUnitConverter,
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
                UnitConverterSheet(
                    keyShape = safeSettings.keyShape,
                    isUltraLightMode = false,
                    numberGrouping = safeSettings.numberGrouping,
                    glassBackdrop = glassBackdrop,
                    backdropDim = safeSettings.backdropDim,
                    onSendToCalculator = { rawValue ->
                        viewModel.onAction(CalculatorAction.PasteText(rawValue))
                        showUnitConverter = false
                    },
                    onDismiss = { showUnitConverter = false }
                )
            }
        }
    }

    if (showCustomizationSheet) {
        CustomizationSheet(
            settings = safeSettings,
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