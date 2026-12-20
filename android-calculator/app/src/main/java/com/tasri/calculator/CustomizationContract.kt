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
    val customFontScope: CustomFontScope = CustomFontScope.DISPLAY_AND_DIGITS
) {
    val hasCustomFont: Boolean get() = customFontName != null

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
            colorPalette = ColorPalette.DYNAMIC,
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

    /** A copy with every float inside [GlassLimits], versions >= 0 and a clean font name. Never throws. */
    fun withSafeRanges(): CustomizationSettings = copy(
        glassBlurRadius = GlassLimits.clamp(glassBlurRadius, GlassLimits.BLUR_RADIUS, GlassLimits.DEFAULT_BLUR_RADIUS),
        glassVibrancy = GlassLimits.clamp(glassVibrancy, GlassLimits.VIBRANCY, GlassLimits.DEFAULT_VIBRANCY),
        glassOpacity = GlassLimits.clamp(glassOpacity, GlassLimits.OPACITY, GlassLimits.DEFAULT_OPACITY),
        backdropDim = GlassLimits.clamp(backdropDim, GlassLimits.BACKDROP_DIM, GlassLimits.DEFAULT_BACKDROP_DIM),
        wallpaperVersion = wallpaperVersion.coerceAtLeast(0L),
        customFontVersion = customFontVersion.coerceAtLeast(0L),
        customFontName = GlassLimits.cleanFontName(customFontName)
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
