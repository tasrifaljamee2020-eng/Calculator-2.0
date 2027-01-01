// === ui\components\CalculatorDialogs.kt ===
package com.tasri.calculator.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasri.calculator.ColorPalette
import com.tasri.calculator.CustomFontScope
import com.tasri.calculator.CustomizationSettings
import com.tasri.calculator.FontChoice
import com.tasri.calculator.GlassLimits
import com.tasri.calculator.GoogleIndigoColors
import com.tasri.calculator.KeyShape
import com.tasri.calculator.KeypadLayout
import com.tasri.calculator.KeypadLimits
import com.tasri.calculator.KeypadPreset
import com.tasri.calculator.NumberGrouping
import com.tasri.calculator.StylePreset
import com.tasri.calculator.ThemeMode
import com.tasri.calculator.data.BackupDecodeResult
import com.tasri.calculator.data.SettingsBackupCodec
import com.tasri.calculator.engine.WeekendPreset
import com.tasri.calculator.forcesDark
import com.tasri.calculator.media.CustomFontManager
import com.tasri.calculator.media.GlassBackdropEngine
import com.tasri.calculator.media.ImportFontResult
import java.io.IOException
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SHEET_TABS = listOf(
    "Presets",
    "Theme",
    "Fonts"
)

private const val MAX_BACKUP_READ_CHARS = 65_537

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizationSheet(
    settings: CustomizationSettings,
    onUpdateSettings: (CustomizationSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Fixed tab body height clamped to screen height so switching tabs or toggling glass never jumps.
    val reservedHeightDp = 180
    val maxBodyHeightDp = (configuration.screenHeightDp - reservedHeightDp).coerceAtLeast(140)
    val tabBodyHeight = (configuration.screenHeightDp * 0.56f).dp
        .coerceIn(140.dp, minOf(470.dp, maxBodyHeightDp.dp))

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSwapDialog by rememberSaveable { mutableStateOf(false) }
    var wallpaperStatus by remember { mutableStateOf<String?>(null) }
    var fontError by remember { mutableStateOf<String?>(null) }
    var fontHint by remember { mutableStateOf<String?>(null) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var backupIsError by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTab) {
        scrollState.scrollTo(0)
    }

    fun updateManual(transform: (CustomizationSettings) -> CustomizationSettings) {
        val next = transform(settings).withSafeRanges()
        onUpdateSettings(next.copy(stylePreset = next.detectPreset()))
    }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = GlassBackdropEngine.importWallpaper(context, uri)
            if (ok) {
                wallpaperStatus = null
                updateManual {
                    it.copy(
                        hasCustomWallpaper = true,
                        isGlassEnabled = true,
                        wallpaperVersion = System.currentTimeMillis()
                    )
                }
            } else {
                wallpaperStatus = "Could not load that image. Try a JPEG, PNG, or WebP file."
            }
        }
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                CustomFontManager.importFont(context, uri)
            }
            when (result) {
                is ImportFontResult.Success -> {
                    fontError = null
                    fontHint = if (result.supportsMathSymbols) {
                        null
                    } else {
                        "Missing math symbols (\u00F7 \u00D7 \u2212 \u221A \u03C0) will use the system font."
                    }
                    updateManual {
                        it.copy(
                            customFontName = result.displayName,
                            customFontVersion = System.currentTimeMillis()
                        )
                    }
                }
                is ImportFontResult.Error -> {
                    fontError = result.reason
                    fontHint = null
                }
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val exported = withContext(Dispatchers.IO) {
                try {
                    val json = SettingsBackupCodec.toJson(settings.withSafeRanges())
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: return@withContext false
                    output.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(json)
                    }
                    true
                } catch (e: IOException) {
                    false
                } catch (e: SecurityException) {
                    false
                }
            }
            if (exported) {
                backupIsError = false
                backupStatus = "Settings exported."
            } else {
                backupIsError = true
                backupStatus = "Could not save settings backup."
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val raw = try {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { reader ->
                            val sb = StringBuilder()
                            val buf = CharArray(4096)
                            while (sb.length < MAX_BACKUP_READ_CHARS) {
                                val read = reader.read(buf, 0, minOf(buf.size, MAX_BACKUP_READ_CHARS - sb.length))
                                if (read <= 0) break
                                sb.append(buf, 0, read)
                            }
                            sb.toString()
                        }
                } catch (e: IOException) {
                    return@withContext BackupDecodeResult.Error("Could not read backup file")
                } catch (e: SecurityException) {
                    return@withContext BackupDecodeResult.Error("No permission to read that file")
                } ?: return@withContext BackupDecodeResult.Error("Could not open backup file")

                SettingsBackupCodec.fromJson(
                    raw = raw,
                    hasWallpaperFile = GlassBackdropEngine.hasWallpaper(context),
                    hasFontFile = CustomFontManager.loadCustomTypeface(context) != null
                )
            }
            when (outcome) {
                is BackupDecodeResult.Success -> {
                    backupIsError = false
                    backupStatus = "Settings restored."
                    onUpdateSettings(outcome.settings.withSafeRanges())
                }
                is BackupDecodeResult.Error -> {
                    backupIsError = true
                    backupStatus = outcome.reason
                }
            }
        }
    }

    val exitSimpleMode = {
        onUpdateSettings(settings.copy(isSimpleMode = false).withSafeRanges())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Pinned header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Customize",
                    style = MaterialTheme.typography.headlineSmall
                )
                TextButton(
                    onClick = {
                        wallpaperStatus = null
                        fontError = null
                        fontHint = null
                        backupStatus = null
                        backupIsError = false
                        onUpdateSettings(CustomizationSettings.Default)
                    },
                    enabled = settings != CustomizationSettings.Default
                ) {
                    Text("Reset")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Pinned short-label category tabs (zero truncation)
            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                modifier = Modifier.fillMaxWidth()
            ) {
                SHEET_TABS.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    )
                }
            }

            // Fixed-height scrollable active tab body (zero jump on tab switch or toggle)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(tabBodyHeight)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                when (selectedTab) {
                    0 -> PresetsAndGlassTab(
                        settings = settings,
                        wallpaperStatus = wallpaperStatus,
                        onApplyPreset = { preset ->
                            onUpdateSettings(settings.applyPreset(preset).withSafeRanges())
                        },
                        onUpdateManual = ::updateManual,
                        onExitSimpleMode = exitSimpleMode,
                        onPickWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                        onResetWallpaper = {
                            GlassBackdropEngine.clearWallpaper(context)
                            wallpaperStatus = null
                            updateManual {
                                it.copy(
                                    hasCustomWallpaper = false,
                                    wallpaperVersion = System.currentTimeMillis()
                                )
                            }
                        }
                    )
                    1 -> ColorsAndKeysTab(
                        settings = settings,
                        onUpdateManual = ::updateManual,
                        onExitSimpleMode = exitSimpleMode,
                        onOpenSwapDialog = { showSwapDialog = true }
                    )
                    else -> FontsAndSpeedTab(
                        settings = settings,
                        fontError = fontError,
                        fontHint = fontHint,
                        backupStatus = backupStatus,
                        backupIsError = backupIsError,
                        onUpdateManual = ::updateManual,
                        onExitSimpleMode = exitSimpleMode,
                        onLoadFont = { fontPicker.launch(arrayOf("*/*")) },
                        onClearFont = {
                            CustomFontManager.clearCustomFont(context)
                            fontError = null
                            fontHint = null
                            updateManual {
                                it.copy(
                                    customFontName = null,
                                    customFontVersion = System.currentTimeMillis()
                                )
                            }
                        },
                        onExportBackup = {
                            exportBackupLauncher.launch("calculator-settings.json")
                        },
                        onImportBackup = {
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                    )
                }
            }
        }
    }

    if (showSwapDialog) {
        KeypadSwapDialog(
            settings = settings,
            onSwap = { idA, idB ->
                onUpdateSettings(settings.swapKeys(idA, idB).withSafeRanges())
            },
            onResetLayout = {
                updateManual {
                    it.copy(
                        keypadPreset = KeypadPreset.DEFAULT,
                        customKeyOrder = KeypadLayout.DEFAULT_ORDER
                    )
                }
            },
            onDismiss = { showSwapDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetsAndGlassTab(
    settings: CustomizationSettings,
    wallpaperStatus: String?,
    onApplyPreset: (StylePreset) -> Unit,
    onUpdateManual: ((CustomizationSettings) -> CustomizationSettings) -> Unit,
    onExitSimpleMode: () -> Unit,
    onPickWallpaper: () -> Unit,
    onResetWallpaper: () -> Unit
) {
    val activePreset = remember(settings) { settings.detectPreset() }

    // 1. Simple Mode toggle at the top of Presets
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingSwitchRow(
            title = "Simple Mode",
            subtitle = "Focus on basic calculation with fewer menu items and controls",
            checked = settings.isSimpleMode,
            onCheckedChange = { enabled ->
                onUpdateManual { it.copy(isSimpleMode = enabled) }
            }
        )
        if (settings.isSimpleMode) {
            Text(
                text = "Simple Mode is on \u2014 advanced sliders and tools are hidden; settings are preserved.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // 2. Style presets
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Style presets",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val primaryPresets = listOf(
                StylePreset.VIBRANT_GLASS,
                StylePreset.STOCK_GOOGLE,
                StylePreset.AMOLED_MINIMAL,
                StylePreset.RETRO_SHARP
            )
            for (preset in primaryPresets) {
                FilterChip(
                    selected = activePreset == preset,
                    onClick = { onApplyPreset(preset) },
                    label = { Text(preset.label) }
                )
            }
            if (activePreset == StylePreset.CUSTOM) {
                FilterChip(
                    selected = true,
                    onClick = {},
                    label = { Text(StylePreset.CUSTOM.label) }
                )
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    if (settings.isSimpleMode) {
        AdvancedSettingsPrompt(onOpenAdvanced = onExitSimpleMode)
        return
    }

    // 3. Glass & wallpaper controls
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    onUpdateManual { it.copy(isGlassEnabled = !it.isGlassEnabled) }
                }
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Translucent Glass",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Pre-blurred backdrop with tinted glass keys",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = settings.isGlassEnabled,
                onCheckedChange = { enabled ->
                    onUpdateManual { it.copy(isGlassEnabled = enabled) }
                }
            )
        }

        if (settings.isGlassEnabled) {
            if (settings.isUltraLightMode) {
                Text(
                    text = "Blur slicing and glass rims are paused while Ultra-Light Mode is on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SettingSliderRow(
                label = "Blur",
                valueText = "${settings.glassBlurRadius.roundToInt()} px",
                value = settings.glassBlurRadius,
                valueRange = GlassLimits.BLUR_RADIUS,
                onValueChange = { v -> onUpdateManual { it.copy(glassBlurRadius = v) } }
            )
            SettingSliderRow(
                label = "Vibrancy",
                valueText = "${((settings.glassVibrancy * 10f).roundToInt() / 10f)}\u00D7",
                value = settings.glassVibrancy,
                valueRange = GlassLimits.VIBRANCY,
                onValueChange = { v -> onUpdateManual { it.copy(glassVibrancy = v) } }
            )
            SettingSliderRow(
                label = "Glass opacity",
                valueText = "${(settings.glassOpacity * 100f).roundToInt()}%",
                value = settings.glassOpacity,
                valueRange = GlassLimits.OPACITY,
                onValueChange = { v -> onUpdateManual { it.copy(glassOpacity = v) } }
            )
            SettingSliderRow(
                label = "Backdrop dim",
                valueText = "${(settings.backdropDim * 100f).roundToInt()}%",
                value = settings.backdropDim,
                valueRange = GlassLimits.BACKDROP_DIM,
                onValueChange = { v -> onUpdateManual { it.copy(backdropDim = v) } }
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(onClick = onPickWallpaper) {
                Text("Pick Wallpaper")
            }
            if (settings.hasCustomWallpaper) {
                TextButton(onClick = onResetWallpaper) {
                    Text("Reset Wallpaper")
                }
            }
        }

        wallpaperStatus?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // 4. Privacy & Input controls
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Privacy & input",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        SettingSwitchRow(
            title = "Privacy Shield (FLAG_SECURE)",
            subtitle = "Block screenshots and hide the app preview in Recents",
            checked = settings.isPrivacyShieldEnabled,
            onCheckedChange = { enabled ->
                onUpdateManual { it.copy(isPrivacyShieldEnabled = enabled) }
            }
        )
        SettingSwitchRow(
            title = "Biometric / PIN App Lock",
            subtitle = "Require device unlock on launch and resume (bypassed if no screen lock is set)",
            checked = settings.isBiometricLockEnabled,
            onCheckedChange = { enabled ->
                onUpdateManual { it.copy(isBiometricLockEnabled = enabled) }
            }
        )
        SettingSwitchRow(
            title = "Soft Keyboard & Voice Mode",
            subtitle = "Show an input bar for swipe typing, voice dictation, and handwriting",
            checked = settings.isSoftKeyboardEnabled,
            onCheckedChange = { enabled ->
                onUpdateManual { it.copy(isSoftKeyboardEnabled = enabled) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorsAndKeysTab(
    settings: CustomizationSettings,
    onUpdateManual: ((CustomizationSettings) -> CustomizationSettings) -> Unit,
    onExitSimpleMode: () -> Unit,
    onOpenSwapDialog: () -> Unit
) {
    // 1. Theme mode
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Theme",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (settings.colorPalette.forcesDark) {
            Text(
                text = "${settings.colorPalette.label} forces Dark theme",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (mode in ThemeMode.entries) {
                FilterChip(
                    selected = settings.themeMode == mode,
                    enabled = !settings.colorPalette.forcesDark,
                    onClick = { onUpdateManual { it.copy(themeMode = mode) } },
                    label = {
                        Text(
                            text = when (mode) {
                                ThemeMode.SYSTEM -> "System"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.DARK -> "Dark"
                            }
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // 2. Color palette
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Color palette",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (palette in ColorPalette.entries) {
                val selected = settings.colorPalette == palette
                val (dotPrimary, dotAccent) = palettePreviewColors(palette)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            onUpdateManual { it.copy(colorPalette = palette) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(dotPrimary)
                            )
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(dotAccent)
                            )
                        }
                        Text(
                            text = palette.label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // 3. Key shape
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Key shape",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (shape in KeyShape.entries) {
                val selected = settings.keyShape == shape
                val previewCorner = (shape.restingRadiusDp / 2).coerceAtMost(14).dp
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            onUpdateManual { it.copy(keyShape = shape) }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(previewCorner))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = shape.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    if (settings.isSimpleMode) {
        AdvancedSettingsPrompt(onOpenAdvanced = onExitSimpleMode)
        return
    }

    // 4. Keypad layout & height
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Keypad layout",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (preset in KeypadPreset.entries) {
                FilterChip(
                    selected = settings.keypadPreset == preset,
                    onClick = {
                        onUpdateManual { it.copy(keypadPreset = preset) }
                    },
                    label = { Text(preset.label) }
                )
            }
        }

        FilledTonalButton(onClick = onOpenSwapDialog) {
            Text("Swap Button Positions")
        }

        SettingSliderRow(
            label = "Keypad height (portrait)",
            valueText = "${(settings.keypadHeightScale * 100f).roundToInt()}%",
            value = settings.keypadHeightScale,
            valueRange = KeypadLimits.HEIGHT_SCALE,
            onValueChange = { scale ->
                onUpdateManual { it.copy(keypadHeightScale = scale) }
            }
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // 5. Weekend definition (for Date calculator)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Weekend days",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Used for working-day calculations in Date calculator",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (preset in WeekendPreset.entries) {
                FilterChip(
                    selected = settings.weekendPreset == preset,
                    onClick = {
                        onUpdateManual { it.copy(weekendPreset = preset) }
                    },
                    label = { Text(formatWeekendPresetLabel(preset)) }
                )
            }
        }
        if (settings.weekendPreset.name == "CUSTOM") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (day in DayOfWeek.entries) {
                    val selected = day in settings.customWeekendDays
                    val canAdd = selected || settings.customWeekendDays.size < 6
                    FilterChip(
                        selected = selected,
                        enabled = canAdd,
                        onClick = {
                            onUpdateManual { current ->
                                val nextDays = current.customWeekendDays.toMutableSet()
                                if (day in nextDays) {
                                    nextDays.remove(day)
                                } else if (nextDays.size < 6) {
                                    nextDays.add(day)
                                }
                                current.copy(customWeekendDays = nextDays)
                            }
                        },
                        label = {
                            Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontsAndSpeedTab(
    settings: CustomizationSettings,
    fontError: String?,
    fontHint: String?,
    backupStatus: String?,
    backupIsError: Boolean,
    onUpdateManual: ((CustomizationSettings) -> CustomizationSettings) -> Unit,
    onExitSimpleMode: () -> Unit,
    onLoadFont: () -> Unit,
    onClearFont: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    // 1. Built-in (& optional Custom) Fonts
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Font style",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (font in FontChoice.entries) {
                val previewFamily = when (font) {
                    FontChoice.GEOMETRIC -> FontFamily.SansSerif
                    FontChoice.CLEAN -> FontFamily.Default
                    FontChoice.MONOSPACE, FontChoice.RETRO_LCD -> FontFamily.Monospace
                }
                FilterChip(
                    selected = settings.fontChoice == font,
                    onClick = { onUpdateManual { it.copy(fontChoice = font) } },
                    label = {
                        Text(
                            text = font.label,
                            fontFamily = previewFamily,
                            fontWeight = if (font == FontChoice.RETRO_LCD) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            letterSpacing = if (font == FontChoice.RETRO_LCD) 0.8.sp else 0.sp
                        )
                    }
                )
            }
        }

        if (!settings.isSimpleMode) {
            Spacer(modifier = Modifier.height(2.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(onClick = onLoadFont) {
                    Text("Load Font (.ttf/.otf)")
                }
                if (settings.hasCustomFont) {
                    TextButton(onClick = onClearFont) {
                        Text("Clear Font")
                    }
                }
            }

            if (settings.hasCustomFont) {
                Text(
                    text = "Active font: ${settings.customFontName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (fontScope in CustomFontScope.entries) {
                        FilterChip(
                            selected = settings.customFontScope == fontScope,
                            onClick = { onUpdateManual { it.copy(customFontScope = fontScope) } },
                            label = { Text(fontScope.label) }
                        )
                    }
                }
            }

            fontHint?.let { hint ->
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            fontError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // 2. Number grouping
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Number grouping",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (grouping in NumberGrouping.entries) {
                FilterChip(
                    selected = settings.numberGrouping == grouping,
                    onClick = { onUpdateManual { it.copy(numberGrouping = grouping) } },
                    label = { Text(grouping.label) }
                )
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // 3. Tabular numbers toggle
    SettingSwitchRow(
        title = "Tabular numbers",
        subtitle = "Keep digits fixed-width so numbers do not shift while typing",
        checked = settings.isTabularNumbers,
        onCheckedChange = { checked ->
            onUpdateManual { it.copy(isTabularNumbers = checked) }
        }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // 4. Ultra-Light Mode toggle
    SettingSwitchRow(
        title = "Ultra-Light Mode",
        subtitle = "Skip spring morphs, glass blur, transitions, and cursor blink for instant response",
        checked = settings.isUltraLightMode,
        onCheckedChange = { checked ->
            onUpdateManual { it.copy(isUltraLightMode = checked) }
        }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    if (settings.isSimpleMode) {
        AdvancedSettingsPrompt(onOpenAdvanced = onExitSimpleMode)
        return
    }

    // 5. Offline Backup & Restore (.json)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Backup & restore",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Save or load your settings offline. Wallpapers and custom font files are not included.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(onClick = onExportBackup) {
                Text("Export Setup (.json)")
            }
            FilledTonalButton(onClick = onImportBackup) {
                Text("Import Setup (.json)")
            }
        }
        backupStatus?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (backupIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.tertiary
                }
            )
        }
    }
}

@Composable
private fun AdvancedSettingsPrompt(
    onOpenAdvanced: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "More options are tucked away while Simple Mode is active.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FilledTonalButton(onClick = onOpenAdvanced) {
            Text("Advanced settings")
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun KeypadSwapDialog(
    settings: CustomizationSettings,
    onSwap: (String, String) -> Unit,
    onResetLayout: () -> Unit,
    onDismiss: () -> Unit
) {
    val order = remember(settings.keypadPreset, settings.customKeyOrder) {
        settings.resolvedKeyOrder()
    }
    val rows = remember(order) { order.chunked(KeypadLayout.COLUMNS) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Swap button positions",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (selectedId == null) {
                        "Tap any key, then tap a second key to swap them."
                    } else {
                        "Selected \"${displayLabelForKeyId(selectedId!!)}\". Tap another key to swap."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (keyId in row) {
                                val isSelected = selectedId == keyId
                                Surface(
                                    onClick = {
                                        val first = selectedId
                                        if (first == null) {
                                            selectedId = keyId
                                        } else if (first == keyId) {
                                            selectedId = null
                                        } else {
                                            onSwap(first, keyId)
                                            selectedId = null
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .border(
                                            width = if (isSelected) 2.dp else 0.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = displayLabelForKeyId(keyId),
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    selectedId = null
                    onResetLayout()
                }
            ) {
                Text("Reset layout")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

private fun displayLabelForKeyId(id: String): String = when (id) {
    "BKSP" -> "\u232B"
    "()" -> "( )"
    else -> id
}

private fun formatWeekendPresetLabel(preset: WeekendPreset): String = when (preset.name) {
    "FRI_SAT" -> "Fri / Sat"
    "SAT_SUN" -> "Sat / Sun"
    "FRI_ONLY" -> "Friday"
    "SUN_ONLY" -> "Sunday"
    "CUSTOM" -> "Custom"
    else -> preset.name
        .lowercase(Locale.getDefault())
        .split('_')
        .joinToString(" / ") { part ->
            part.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }
        }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}

private fun palettePreviewColors(palette: ColorPalette): Pair<Color, Color> = when (palette) {
    ColorPalette.DYNAMIC -> Color(0xFF95A0FF) to Color(0xFFFFB0E4)
    ColorPalette.GOOGLE_INDIGO -> Color(GoogleIndigoColors.PERIWINKLE_AC) to Color(GoogleIndigoColors.PINK_EQUALS)
    ColorPalette.AMOLED_BLACK -> Color(0xFF000000) to Color(0xFF8C9EFF)
    ColorPalette.SLATE -> Color(0xFF3B4252) to Color(0xFF88C0D0)
    ColorPalette.CYBERPUNK -> Color(0xFF00E5FF) to Color(0xFFFF49B8)
    ColorPalette.MINT -> Color(0xFF83E5B7) to Color(0xFFF6C296)
    ColorPalette.SUNSET -> Color(0xFFFFB594) to Color(0xFFFFD178)
}

@Composable
fun AboutDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Calculator",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column {
                Text(
                    text = "Offline Material 3 Expressive scientific calculator with instant expression evaluation, unit converter, date calculator, finance tools, cursor editing, vibrant glass themes, custom fonts/wallpapers, and local-only calculation history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Fixed 54-significant-digit BigDecimal math (15-digit display rounding). Zero telemetry, zero network or dangerous permissions; USE_BIOMETRIC is used only for the optional app lock. External keyboards used for voice dictation run outside this app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        }
    )
}
