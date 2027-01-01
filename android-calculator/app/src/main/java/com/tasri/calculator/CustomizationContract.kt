package com.tasri.calculator

import com.tasri.calculator.engine.WeekendPreset
import java.time.DayOfWeek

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
    SUNSET("Sunset Peach"),

    /**
     * The look of Google Calculator: deep midnight indigo (see [GoogleIndigoColors.DARK_BACKGROUND]) with a
     * periwinkle "AC" key and a pink "=" key in the dark scheme, and a clean light scheme on
     * [GoogleIndigoColors.LIGHT_BACKGROUND]. Works in both light and dark, so [ThemeMode] still decides.
     */
    GOOGLE_INDIGO("Google Indigo")
}

/**
 * Starting ARGB colours for [ColorPalette.GOOGLE_INDIGO], shared with the launcher icon so the app and its icon
 * match. Use as `Color(GoogleIndigoColors.DARK_BACKGROUND)`. Theme.kt may refine the in-between tones.
 */
object GoogleIndigoColors {
    const val DARK_BACKGROUND = 0xFF0E0C24L
    const val DARK_KEY_SURFACE = 0xFF1B1940L
    const val PERIWINKLE_AC = 0xFFAEB4FFL
    const val PINK_EQUALS = 0xFFFF8FB8L
    const val LIGHT_BACKGROUND = 0xFFF2F6FFL
    const val LIGHT_KEY_SURFACE = 0xFFE3E8FAL
    const val INDIGO = 0xFF3B3A9EL
}

enum class FontChoice(val label: String) {
    GEOMETRIC("Geometric / Google Sans style"),
    CLEAN("Modern Clean / Sans"),
    MONOSPACE("Terminal Monospace"),
    RETRO_LCD("7-Segment Digital")
}

/** One-tap looks. [CUSTOM] means "the individual settings no longer match any preset". */
enum class StylePreset(val label: String) {
    VIBRANT_GLASS("Vibrant Glass"),
    STOCK_GOOGLE("Stock Google 1:1"),
    AMOLED_MINIMAL("Pure AMOLED"),
    RETRO_SHARP("Retro Sharp"),
    CUSTOM("Custom")
}

/** Which parts of the UI use the user's imported font. */
enum class CustomFontScope(val label: String) {
    DISPLAY_ONLY("Display Only"),
    DISPLAY_AND_DIGITS("Display + Digits"),
    EVERYWHERE("Everywhere")
}

/** Digit grouping in the display. [LAKH_CRORE] is the South Asian 3-2-2 pattern. */
enum class NumberGrouping(val label: String) {
    NONE("Off"),
    INTERNATIONAL("1,000,000"),
    LAKH_CRORE("1,00,00,000"),
    SPACE("1 000 000")
}

enum class KeypadPreset(val label: String) {
    DEFAULT("Default"),
    LEFT_HANDED("Left-Handed"),
    DIALER("Dialer 1-2-3"),
    CUSTOM("Custom")
}

/**
 * The basic keypad: 20 keys in a 4 x 5 grid, row by row, identified by stable ids. [DEFAULT_ORDER] is Google
 * Calculator's layout. Every order this object hands out is a permutation of exactly these 20 ids, so the
 * keypad can never lose "AC" or "=" no matter what is stored or passed in.
 */
object KeypadLayout {
    const val COLUMNS = 4
    const val ROWS = 5

    val DEFAULT_ORDER: List<String> = listOf(
        "AC", "()", "%", "\u00F7",
        "7", "8", "9", "\u00D7",
        "4", "5", "6", "\u2212",
        "1", "2", "3", "+",
        "0", ".", "BKSP", "="
    )

    /** Every row mirrored: operators and "=" on the left edge. */
    val LEFT_HANDED_ORDER: List<String> = DEFAULT_ORDER.chunked(COLUMNS).flatMap { it.reversed() }

    /** Phone-dialer digits: 1-2-3 on top, 7-8-9 below. */
    val DIALER_ORDER: List<String> = listOf(
        "AC", "()", "%", "\u00F7",
        "1", "2", "3", "\u00D7",
        "4", "5", "6", "\u2212",
        "7", "8", "9", "+",
        "0", ".", "BKSP", "="
    )

    private val ALL_IDS: Set<String> = DEFAULT_ORDER.toSet()

    fun isKeyId(id: String): Boolean = id in ALL_IDS

    fun isValidOrder(order: List<String>): Boolean = order.size == DEFAULT_ORDER.size && order.toSet() == ALL_IDS

    /**
     * Always a valid permutation. A valid [order] is returned unchanged. Otherwise each good id (known, first
     * occurrence) keeps its slot, and the unknown / duplicate / missing slots are filled with the missing ids in
     * default order, so a slightly damaged custom layout stays as close to what the user made as possible.
     * Entries beyond the 20th are ignored; null or empty gives [DEFAULT_ORDER].
     */
    fun sanitize(order: List<String>?): List<String> {
        if (order == null) return DEFAULT_ORDER
        if (isValidOrder(order)) return order
        val slots = arrayOfNulls<String>(DEFAULT_ORDER.size)
        val seen = HashSet<String>()
        for (i in 0 until minOf(DEFAULT_ORDER.size, order.size)) {
            val id = order[i]
            if (id in ALL_IDS && seen.add(id)) slots[i] = id
        }
        val missing = DEFAULT_ORDER.filter { it !in seen }.iterator()
        return slots.map { it ?: missing.next() }
    }

    /** The order for a preset; [custom] is only used (after sanitising) for [KeypadPreset.CUSTOM]. */
    fun orderFor(preset: KeypadPreset, custom: List<String>?): List<String> = when (preset) {
        KeypadPreset.DEFAULT -> DEFAULT_ORDER
        KeypadPreset.LEFT_HANDED -> LEFT_HANDED_ORDER
        KeypadPreset.DIALER -> DIALER_ORDER
        KeypadPreset.CUSTOM -> sanitize(custom)
    }
}

/** Range of `keypadHeightScale` (1.0 = normal; below 1 leaves more room for the display on small screens). */
object KeypadLimits {
    const val DEFAULT_HEIGHT_SCALE = 1.0f
    val HEIGHT_SCALE: ClosedFloatingPointRange<Float> = 0.78f..1.05f
}

/**
 * Valid ranges and defaults of the glass sliders: the single source of truth for the codec (clamps on write
 * and on read), the backdrop engine and the UI sliders.
 */
object GlassLimits {
    const val DEFAULT_BLUR_RADIUS = 18f
    const val DEFAULT_VIBRANCY = 1.4f
    const val DEFAULT_OPACITY = 0.28f
    const val DEFAULT_BACKDROP_DIM = 0.35f

    /** Blur radius in pixels of the 360 px working copy (so ~5% of the screen width at the default). */
    val BLUR_RADIUS: ClosedFloatingPointRange<Float> = 0f..40f

    /** Saturation multiplier: 0 = grayscale, 1 = unchanged, 3 = very vivid. */
    val VIBRANCY: ClosedFloatingPointRange<Float> = 0f..3f

    /** Alpha of the glass tint over the blurred backdrop: 0 = clear glass, 1 = opaque. */
    val OPACITY: ClosedFloatingPointRange<Float> = 0f..1f

    /** Black scrim over the sharp wallpaper: 0 = none, 0.9 = almost black (never fully black). */
    val BACKDROP_DIM: ClosedFloatingPointRange<Float> = 0f..0.9f

    const val MAX_FONT_NAME_LENGTH = 80

    /** [value] clamped into [range]; NaN and infinities become [fallback]. */
    fun clamp(value: Float, range: ClosedFloatingPointRange<Float>, fallback: Float): Float =
        if (value.isFinite()) value.coerceIn(range.start, range.endInclusive) else fallback

    /** Single-line, trimmed, at most [MAX_FONT_NAME_LENGTH] characters; blank becomes null. */
    fun cleanFontName(name: String?): String? {
        if (name == null) return null
        val cleaned = buildString { for (ch in name) append(if (ch.isISOControl()) ' ' else ch) }
            .trim()
            .take(MAX_FONT_NAME_LENGTH)
            .trim()
        return cleaned.ifEmpty { null }
    }
}

/**
 * Everything the user can customise. Persisted by [PreferencesStore] under the *names* of the enum
 * entries, so never rename an existing entry (an unknown stored name safely falls back to the default,
 * but the user's choice would be lost). Adding entries is always safe.
 *
 * The wallpaper and the font themselves live as files in `filesDir` (see `GlassBackdropEngine` and
 * `CustomFontManager`); only flags and *versions* are stored here. Bump `wallpaperVersion` /
 * `customFontVersion` (e.g. to `System.currentTimeMillis()`) after every import so the UI knows to reload.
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
    val isUltraLightMode: Boolean = false,

    // ---- Phase 6: presets, Vibrant Glass, wallpaper, custom font
    val stylePreset: StylePreset = StylePreset.VIBRANT_GLASS,
    val isGlassEnabled: Boolean = true,
    val glassBlurRadius: Float = GlassLimits.DEFAULT_BLUR_RADIUS,
    val glassVibrancy: Float = GlassLimits.DEFAULT_VIBRANCY,
    val glassOpacity: Float = GlassLimits.DEFAULT_OPACITY,
    val backdropDim: Float = GlassLimits.DEFAULT_BACKDROP_DIM,
    val hasCustomWallpaper: Boolean = false,
    val wallpaperVersion: Long = 0L,
    val customFontName: String? = null,
    val customFontVersion: Long = 0L,
    val customFontScope: CustomFontScope = CustomFontScope.DISPLAY_AND_DIGITS,

    // ---- Phase 7: grouping, keypad, incognito
    val numberGrouping: NumberGrouping = NumberGrouping.NONE,
    val keypadPreset: KeypadPreset = KeypadPreset.DEFAULT,
    /** Layout used when [keypadPreset] is CUSTOM. Always read it through [resolvedKeyOrder]. */
    val customKeyOrder: List<String> = KeypadLayout.DEFAULT_ORDER,
    val keypadHeightScale: Float = KeypadLimits.DEFAULT_HEIGHT_SCALE,
    /** When true, calculations are not written to history (the result is shown as usual). */
    val isIncognito: Boolean = false,

    // ---- Phase 10: simple mode, security, input, weekends. Style presets never touch these.
    /** Reversible simplified UI. Never changes other preferences, math or rendering. */
    val isSimpleMode: Boolean = false,
    /** Sets FLAG_SECURE on the window (blocks screenshots and the recents preview). */
    val isPrivacyShieldEnabled: Boolean = false,
    /** Optional lock for the app / history. */
    val isBiometricLockEnabled: Boolean = false,
    /** Optional input through the system keyboard (Gboard / voice). */
    val isSoftKeyboardEnabled: Boolean = false,
    /** Weekend definition for date math. Public holidays are kept separately. */
    val weekendPreset: WeekendPreset = WeekendPreset.FRI_SAT,
    /** Used when [weekendPreset] is CUSTOM. At most six days. */
    val customWeekendDays: Set<DayOfWeek> = emptySet()
) {
    val hasCustomFont: Boolean get() = customFontName != null

    /** The 20 key ids in grid order (4 columns, row by row) for the current keypad preset; always a valid permutation. */
    fun resolvedKeyOrder(): List<String> = KeypadLayout.orderFor(keypadPreset, customKeyOrder)

    /**
     * Swaps two keys of the layout currently on screen (even if it comes from a preset) and switches to the CUSTOM
     * keypad. Unknown ids or `idA == idB` change nothing. Any two keys may be swapped, including "AC" and "=".
     */
    fun swapKeys(idA: String, idB: String): CustomizationSettings {
        if (idA == idB) return this
        val order = resolvedKeyOrder().toMutableList()
        val a = order.indexOf(idA)
        val b = order.indexOf(idB)
        if (a < 0 || b < 0) return this
        order[a] = idB
        order[b] = idA
        return copy(keypadPreset = KeypadPreset.CUSTOM, customKeyOrder = order)
    }

    /**
     * One-tap preset. Only the fields a preset defines are changed; the user's wallpaper, imported font,
     * font scope, tabular numbers and ultra-light mode are always kept. [StylePreset.CUSTOM] only relabels.
     *
     * [StylePreset.STOCK_GOOGLE] keeps the current [themeMode] (a preset should not flip light/dark), and
     * the non-glass presets keep the glass slider values so switching back to glass loses nothing.
     */
    fun applyPreset(preset: StylePreset): CustomizationSettings = when (preset) {
        StylePreset.VIBRANT_GLASS -> copy(
            stylePreset = preset,
            isGlassEnabled = true,
            keyShape = KeyShape.SQUIRCLE,
            colorPalette = ColorPalette.DYNAMIC,
            fontChoice = FontChoice.GEOMETRIC,
            glassBlurRadius = GlassLimits.DEFAULT_BLUR_RADIUS,
            glassVibrancy = GlassLimits.DEFAULT_VIBRANCY,
            glassOpacity = GlassLimits.DEFAULT_OPACITY,
            backdropDim = GlassLimits.DEFAULT_BACKDROP_DIM
        )
        StylePreset.STOCK_GOOGLE -> copy(
            stylePreset = preset,
            isGlassEnabled = false,
            keyShape = KeyShape.CIRCLE,
            colorPalette = ColorPalette.GOOGLE_INDIGO,
            fontChoice = FontChoice.GEOMETRIC
        )
        StylePreset.AMOLED_MINIMAL -> copy(
            stylePreset = preset,
            isGlassEnabled = false,
            colorPalette = ColorPalette.AMOLED_BLACK,
            keyShape = KeyShape.SQUIRCLE,
            fontChoice = FontChoice.GEOMETRIC
        )
        StylePreset.RETRO_SHARP -> copy(
            stylePreset = preset,
            isGlassEnabled = false,
            keyShape = KeyShape.SHARP_RECT,
            fontChoice = FontChoice.RETRO_LCD,
            colorPalette = ColorPalette.SLATE
        )
        StylePreset.CUSTOM -> copy(stylePreset = preset)
    }

    /**
     * The preset whose look the current settings already match exactly (applying it would change nothing),
     * or [StylePreset.CUSTOM]. Use after a manual change to keep the preset chips honest.
     */
    fun detectPreset(): StylePreset =
        PRESETS_TO_MATCH.firstOrNull { applyPreset(it).copy(stylePreset = stylePreset) == this } ?: StylePreset.CUSTOM

    /**
     * A copy with every float inside its limits, versions >= 0, a clean font name, a valid custom key order
     * and at least one working day. Never throws.
     */
    fun withSafeRanges(): CustomizationSettings = copy(
        glassBlurRadius = GlassLimits.clamp(glassBlurRadius, GlassLimits.BLUR_RADIUS, GlassLimits.DEFAULT_BLUR_RADIUS),
        glassVibrancy = GlassLimits.clamp(glassVibrancy, GlassLimits.VIBRANCY, GlassLimits.DEFAULT_VIBRANCY),
        glassOpacity = GlassLimits.clamp(glassOpacity, GlassLimits.OPACITY, GlassLimits.DEFAULT_OPACITY),
        backdropDim = GlassLimits.clamp(backdropDim, GlassLimits.BACKDROP_DIM, GlassLimits.DEFAULT_BACKDROP_DIM),
        wallpaperVersion = wallpaperVersion.coerceAtLeast(0L),
        customFontVersion = customFontVersion.coerceAtLeast(0L),
        customFontName = GlassLimits.cleanFontName(customFontName),
        customKeyOrder = KeypadLayout.sanitize(customKeyOrder),
        keypadHeightScale = GlassLimits.clamp(keypadHeightScale, KeypadLimits.HEIGHT_SCALE, KeypadLimits.DEFAULT_HEIGHT_SCALE),
        customWeekendDays = if (customWeekendDays.size < 7) customWeekendDays else emptySet()
    )

    companion object {
        val Default = CustomizationSettings()

        private val PRESETS_TO_MATCH = listOf(
            StylePreset.VIBRANT_GLASS,
            StylePreset.STOCK_GOOGLE,
            StylePreset.AMOLED_MINIMAL,
            StylePreset.RETRO_SHARP
        )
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
