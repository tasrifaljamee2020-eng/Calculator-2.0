package com.tasri.calculator

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tasri.calculator.engine.CalculatorEngine
import com.tasri.calculator.media.GlassBackdropEngine
import com.tasri.calculator.ui.CalculatorScreen
import com.tasri.calculator.ui.theme.CalculatorTheme
import kotlin.concurrent.thread
import android.graphics.Color as AndroidColor

/**
 * Startup rules (Phase 3):
 *  1. Nothing in [onCreate] touches the disk. Customization is read asynchronously by [PreferencesStore];
 *     until it arrives, only the window background is visible (no wrong-theme flash, no blocked main thread).
 *  2. System bars and window background always follow the *resolved* theme (see [isDark] / [isPitchBlack]).
 *  3. The expensive one-time math constants are warmed up on a background thread so the first keystroke
 *     is not the one that pays for them.
 *  4. (Phase 8) The activity reports "fully drawn" as soon as the saved settings are known and the real UI starts
 *     composing, so logcat's "Fully drawn" time and Macrobenchmark's TTFD measure the keypad, not the blank window.
 *
 * Calls the Phase 2 UI directly (no intermediate entry-point file):
 *
 *     com.tasri.calculator.ui.theme.CalculatorTheme(settings, darkTheme, content)
 *     com.tasri.calculator.ui.CalculatorScreen(settings, onUpdateCustomization)
 *
 * `CalculatorScreen` keeps obtaining its own CalculatorViewModel (default parameter), as before.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Starts the background read immediately; returns without waiting for disk.
        val store = PreferencesStore.get(applicationContext)

        enableEdgeToEdge()                       // must precede super.onCreate()
        super.onCreate(savedInstanceState)

        window.setBackgroundDrawable(ColorDrawable(initialWindowColor(store.settings.value)))
        // Already cached (activity recreation): secure the window before the first frame.
        if (store.settings.value?.isPrivacyShieldEnabled == true) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        warmUpMathEngine()

        setContent {
            val loaded by store.settings.collectAsStateWithLifecycle()
            val settings = loaded

            // Read the State (`loaded`), not the copied `settings` value: the predicate is watched by a snapshot
            // observer, and a captured plain value would never change, so "fully drawn" would never be reported.
            ReportDrawnWhen { loaded != null }

            val systemDark = isSystemInDarkTheme()
            val darkTheme = settings?.isDark(systemDark) ?: systemDark
            val pitchBlack = settings?.isPitchBlack ?: false

            SystemBarsEffect(activity = this@MainActivity, darkTheme = darkTheme, pitchBlack = pitchBlack)

            // Stay empty (just the window background) until the saved settings are known.
            if (settings != null) {
                PrivacyShieldEffect(window, settings.isPrivacyShieldEnabled)

                val onUpdateCustomization = remember(store) { { updated: CustomizationSettings -> store.update(updated) } }
                CalculatorTheme(settings = settings, darkTheme = darkTheme) {
                    WindowBackgroundEffect(window = window, pitchBlack = pitchBlack)
                    CalculatorScreen(
                        settings = settings,
                        onUpdateCustomization = onUpdateCustomization
                    )
                }
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        GlassBackdropEngine.onTrimMemory(level)
    }

    /** Best guess for the very first frame, using only data that is available without any I/O. */
    private fun initialWindowColor(cached: CustomizationSettings?): Int {
        val systemNight =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val dark = cached?.isDark(systemNight) ?: systemNight
        return if (dark) AndroidColor.BLACK else AndroidColor.WHITE
    }

    /** Evaluates one expression off the main thread so π, e, ln 10 and the JIT are ready before the first key press. */
    private fun warmUpMathEngine() {
        thread(name = "engine-warmup", isDaemon = true) {
            CalculatorEngine().evaluate("sin(1)+ln(2)+atan(3)+e^2")
        }
    }
}

/** FLAG_SECURE while enabled: no screenshots, screen recording or recents preview of the window. */
@Composable
private fun PrivacyShieldEffect(window: Window, enabled: Boolean) {
    DisposableEffect(window, enabled) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { }
    }
}

/** Re-applies edge-to-edge whenever the resolved theme changes, so bar icons and scrims never go stale. */
@Composable
private fun SystemBarsEffect(activity: ComponentActivity, darkTheme: Boolean, pitchBlack: Boolean) {
    DisposableEffect(activity, darkTheme, pitchBlack) {
        val statusBar = if (pitchBlack) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme }
        }
        val navigationBar = if (pitchBlack) {
            SystemBarStyle.dark(AndroidColor.BLACK)           // also black in 3-button navigation
        } else {
            SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme }
        }
        activity.enableEdgeToEdge(statusBarStyle = statusBar, navigationBarStyle = navigationBar)
        onDispose { }
    }
}

/** Keeps the window itself (overscroll, transitions, rotation) the same colour as the themed UI. */
@Composable
private fun WindowBackgroundEffect(window: Window, pitchBlack: Boolean) {
    val background = if (pitchBlack) Color.Black else MaterialTheme.colorScheme.background
    LaunchedEffect(window, background) {
        window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
    }
}
