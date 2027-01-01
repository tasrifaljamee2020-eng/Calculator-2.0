package com.tasri.calculator

import java.time.DayOfWeek

/**
 * Pure (Android-free) mapping between [CustomizationSettings] and flat string key/values, so that it can
 * be unit-tested on the JVM. Decoding never throws: a missing, renamed or corrupted value falls back to
 * the default for that one field and leaves the others intact. Numbers are clamped to [GlassLimits] both
 * when encoding (nothing out of range is ever persisted) and when decoding (a hand-edited or damaged file
 * cannot produce an unsafe blur radius or NaN opacity).
 *
 * [encode] always returns **every** key (an absent font name is stored as an empty string): the store only
 * writes the keys it is given, so omitting a key would leave an old value behind on disk.
 */
object CustomizationCodec {

    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_KEY_SHAPE = "key_shape"
    const val KEY_COLOR_PALETTE = "color_palette"
    const val KEY_FONT_CHOICE = "font_choice"
    const val KEY_TABULAR_NUMBERS = "tabular_numbers"
    const val KEY_ULTRA_LIGHT_MODE = "ultra_light_mode"

    const val KEY_STYLE_PRESET = "style_preset"
    const val KEY_GLASS_ENABLED = "glass_enabled"
    const val KEY_GLASS_BLUR_RADIUS = "glass_blur_radius"
    const val KEY_GLASS_VIBRANCY = "glass_vibrancy"
    const val KEY_GLASS_OPACITY = "glass_opacity"
    const val KEY_BACKDROP_DIM = "backdrop_dim"
    const val KEY_HAS_CUSTOM_WALLPAPER = "has_custom_wallpaper"
    const val KEY_WALLPAPER_VERSION = "wallpaper_version"
    const val KEY_CUSTOM_FONT_NAME = "custom_font_name"
    const val KEY_CUSTOM_FONT_VERSION = "custom_font_version"
    const val KEY_CUSTOM_FONT_SCOPE = "custom_font_scope"

    const val KEY_NUMBER_GROUPING = "number_grouping"
    const val KEY_KEYPAD_PRESET = "keypad_preset"
    const val KEY_CUSTOM_KEY_ORDER = "custom_key_order"
    const val KEY_KEYPAD_HEIGHT_SCALE = "keypad_height_scale"
    const val KEY_INCOGNITO = "incognito"

    const val KEY_SIMPLE_MODE = "simple_mode"
    const val KEY_PRIVACY_SHIELD = "privacy_shield"
    const val KEY_BIOMETRIC_LOCK = "biometric_lock"
    const val KEY_SOFT_KEYBOARD = "soft_keyboard"
    const val KEY_WEEKEND_PRESET = "weekend_preset"
    const val KEY_CUSTOM_WEEKEND_DAYS = "custom_weekend_days"

    /** Key ids and day names contain no comma, so a comma-separated list is unambiguous. */
    private const val KEY_ORDER_SEPARATOR = ','

    fun encode(settings: CustomizationSettings): Map<String, String> {
        val s = settings.withSafeRanges()
        return mapOf(
            KEY_THEME_MODE to s.themeMode.name,
            KEY_KEY_SHAPE to s.keyShape.name,
            KEY_COLOR_PALETTE to s.colorPalette.name,
            KEY_FONT_CHOICE to s.fontChoice.name,
            KEY_TABULAR_NUMBERS to s.isTabularNumbers.toString(),
            KEY_ULTRA_LIGHT_MODE to s.isUltraLightMode.toString(),
            KEY_STYLE_PRESET to s.stylePreset.name,
            KEY_GLASS_ENABLED to s.isGlassEnabled.toString(),
            KEY_GLASS_BLUR_RADIUS to s.glassBlurRadius.toString(),
            KEY_GLASS_VIBRANCY to s.glassVibrancy.toString(),
            KEY_GLASS_OPACITY to s.glassOpacity.toString(),
            KEY_BACKDROP_DIM to s.backdropDim.toString(),
            KEY_HAS_CUSTOM_WALLPAPER to s.hasCustomWallpaper.toString(),
            KEY_WALLPAPER_VERSION to s.wallpaperVersion.toString(),
            KEY_CUSTOM_FONT_NAME to (s.customFontName ?: ""),
            KEY_CUSTOM_FONT_VERSION to s.customFontVersion.toString(),
            KEY_CUSTOM_FONT_SCOPE to s.customFontScope.name,
            KEY_NUMBER_GROUPING to s.numberGrouping.name,
            KEY_KEYPAD_PRESET to s.keypadPreset.name,
            KEY_CUSTOM_KEY_ORDER to s.customKeyOrder.joinToString(KEY_ORDER_SEPARATOR.toString()),
            KEY_KEYPAD_HEIGHT_SCALE to s.keypadHeightScale.toString(),
            KEY_INCOGNITO to s.isIncognito.toString(),
            KEY_SIMPLE_MODE to s.isSimpleMode.toString(),
            KEY_PRIVACY_SHIELD to s.isPrivacyShieldEnabled.toString(),
            KEY_BIOMETRIC_LOCK to s.isBiometricLockEnabled.toString(),
            KEY_SOFT_KEYBOARD to s.isSoftKeyboardEnabled.toString(),
            KEY_WEEKEND_PRESET to s.weekendPreset.name,
            KEY_CUSTOM_WEEKEND_DAYS to
                s.customWeekendDays.sorted().joinToString(KEY_ORDER_SEPARATOR.toString()) { it.name }
        )
    }

    fun decode(read: (key: String) -> String?): CustomizationSettings {
        val d = CustomizationSettings.Default
        val decoded = CustomizationSettings(
            themeMode = enumOrDefault(read(KEY_THEME_MODE), d.themeMode),
            keyShape = enumOrDefault(read(KEY_KEY_SHAPE), d.keyShape),
            colorPalette = enumOrDefault(read(KEY_COLOR_PALETTE), d.colorPalette),
            fontChoice = enumOrDefault(read(KEY_FONT_CHOICE), d.fontChoice),
            isTabularNumbers = read(KEY_TABULAR_NUMBERS)?.toBooleanStrictOrNull() ?: d.isTabularNumbers,
            isUltraLightMode = read(KEY_ULTRA_LIGHT_MODE)?.toBooleanStrictOrNull() ?: d.isUltraLightMode,

            stylePreset = enumOrDefault(read(KEY_STYLE_PRESET), d.stylePreset),
            isGlassEnabled = read(KEY_GLASS_ENABLED)?.toBooleanStrictOrNull() ?: d.isGlassEnabled,
            glassBlurRadius = float(read(KEY_GLASS_BLUR_RADIUS), GlassLimits.BLUR_RADIUS, d.glassBlurRadius),
            glassVibrancy = float(read(KEY_GLASS_VIBRANCY), GlassLimits.VIBRANCY, d.glassVibrancy),
            glassOpacity = float(read(KEY_GLASS_OPACITY), GlassLimits.OPACITY, d.glassOpacity),
            backdropDim = float(read(KEY_BACKDROP_DIM), GlassLimits.BACKDROP_DIM, d.backdropDim),
            hasCustomWallpaper = read(KEY_HAS_CUSTOM_WALLPAPER)?.toBooleanStrictOrNull() ?: d.hasCustomWallpaper,
            wallpaperVersion = (read(KEY_WALLPAPER_VERSION)?.toLongOrNull() ?: d.wallpaperVersion).coerceAtLeast(0L),
            customFontName = GlassLimits.cleanFontName(read(KEY_CUSTOM_FONT_NAME)),
            customFontVersion = (read(KEY_CUSTOM_FONT_VERSION)?.toLongOrNull() ?: d.customFontVersion).coerceAtLeast(0L),
            customFontScope = enumOrDefault(read(KEY_CUSTOM_FONT_SCOPE), d.customFontScope),

            numberGrouping = enumOrDefault(read(KEY_NUMBER_GROUPING), d.numberGrouping),
            keypadPreset = enumOrDefault(read(KEY_KEYPAD_PRESET), d.keypadPreset),
            customKeyOrder = KeypadLayout.sanitize(read(KEY_CUSTOM_KEY_ORDER)?.split(KEY_ORDER_SEPARATOR)),
            keypadHeightScale = float(read(KEY_KEYPAD_HEIGHT_SCALE), KeypadLimits.HEIGHT_SCALE, d.keypadHeightScale),
            isIncognito = read(KEY_INCOGNITO)?.toBooleanStrictOrNull() ?: d.isIncognito,

            isSimpleMode = read(KEY_SIMPLE_MODE)?.toBooleanStrictOrNull() ?: d.isSimpleMode,
            isPrivacyShieldEnabled = read(KEY_PRIVACY_SHIELD)?.toBooleanStrictOrNull() ?: d.isPrivacyShieldEnabled,
            isBiometricLockEnabled = read(KEY_BIOMETRIC_LOCK)?.toBooleanStrictOrNull() ?: d.isBiometricLockEnabled,
            isSoftKeyboardEnabled = read(KEY_SOFT_KEYBOARD)?.toBooleanStrictOrNull() ?: d.isSoftKeyboardEnabled,
            weekendPreset = enumOrDefault(read(KEY_WEEKEND_PRESET), d.weekendPreset),
            customWeekendDays = weekendDays(read(KEY_CUSTOM_WEEKEND_DAYS))
        )
        // Settings written before presets existed have no "style_preset": label them honestly.
        return if (read(KEY_STYLE_PRESET) == null) decoded.copy(stylePreset = decoded.detectPreset()) else decoded
    }

    private fun float(text: String?, range: ClosedFloatingPointRange<Float>, default: Float): Float =
        GlassLimits.clamp(text?.toFloatOrNull() ?: default, range, default)

    /** Unknown names are skipped. A set covering the whole week is discarded. */
    private fun weekendDays(text: String?): Set<DayOfWeek> =
        text?.split(KEY_ORDER_SEPARATOR)
            ?.mapNotNull { name -> enumValues<DayOfWeek>().firstOrNull { it.name == name } }
            ?.toSet()
            ?.takeIf { it.size < 7 }
            ?: emptySet()

    private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
