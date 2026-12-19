package com.tasri.calculator

/** Shape of the calculator keys. Radii are in dp; "pressed" is the radius the key morphs to while held. */
enum class KeyShape(val label: String, val restingRadiusDp: Int, val pressedRadiusDp: Int) {
    SQUIRCLE("Squircle", 28, 14),
    CIRCLE("Circle", 100, 24),
    ROUNDED_RECT("Rounded", 12, 6),
    SHARP_RECT("Sharp", 0, 0)
}

enum class ColorPalette(val label: String) {
    DYNAMIC("Dynamic Material You"),
    AMOLED_BLACK("Pure Black AMOLED"),
    SLATE("Nord Slate"),
    CYBERPUNK("Neon Violet"),
    MINT("Matcha Mint"),
    SUNSET("Sunset Peach")
}

enum class FontChoice(val label: String) {
    GEOMETRIC("Geometric / Google Sans style"),
    CLEAN("Modern Clean / Sans"),
    MONOSPACE("Terminal Monospace"),
    RETRO_LCD("7-Segment Digital")
}

/**
 * Everything the user can customise. Persisted by [PreferencesStore] under the *names* of the enum
 * entries, so never rename an existing entry (an unknown stored name safely falls back to the default,
 * but the user's choice would be lost). Adding entries is always safe.
 */
data class CustomizationSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val keyShape: KeyShape = KeyShape.SQUIRCLE,
    val colorPalette: ColorPalette = ColorPalette.DYNAMIC,
    val fontChoice: FontChoice = FontChoice.GEOMETRIC,
    val isTabularNumbers: Boolean = true,
    /**
     * Budget-device mode. When true the UI must skip spring/morph/shape animations and respond instantly
     * (zero-frame-drop on low-end tablets). Default false keeps the Material 3 Expressive motion.
     */
    val isUltraLightMode: Boolean = false
) {
    companion object {
        val Default = CustomizationSettings()
    }
}

/** True for palettes that only make sense on a dark surface, whatever [ThemeMode] says. */
val ColorPalette.forcesDark: Boolean get() = this == ColorPalette.AMOLED_BLACK

/** The single place that decides "is the UI dark?" (theme, system bars and window background all use it). */
fun CustomizationSettings.isDark(systemInDarkTheme: Boolean): Boolean = when {
    colorPalette.forcesDark -> true
    themeMode == ThemeMode.DARK -> true
    themeMode == ThemeMode.LIGHT -> false
    else -> systemInDarkTheme
}

/** True when system bars and window must be pure #000000 (AMOLED power saving, no grey scrims). */
val CustomizationSettings.isPitchBlack: Boolean get() = colorPalette == ColorPalette.AMOLED_BLACK
