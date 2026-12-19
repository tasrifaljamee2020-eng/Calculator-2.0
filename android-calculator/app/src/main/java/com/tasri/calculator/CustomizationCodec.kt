package com.tasri.calculator

/**
 * Pure (Android-free) mapping between [CustomizationSettings] and flat string key/values, so that it can
 * be unit-tested on the JVM. Decoding never throws: a missing, renamed or corrupted value falls back to
 * the default for that one field and leaves the others intact.
 */
object CustomizationCodec {

    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_KEY_SHAPE = "key_shape"
    const val KEY_COLOR_PALETTE = "color_palette"
    const val KEY_FONT_CHOICE = "font_choice"
    const val KEY_TABULAR_NUMBERS = "tabular_numbers"
    const val KEY_ULTRA_LIGHT_MODE = "ultra_light_mode"

    fun encode(settings: CustomizationSettings): Map<String, String> = mapOf(
        KEY_THEME_MODE to settings.themeMode.name,
        KEY_KEY_SHAPE to settings.keyShape.name,
        KEY_COLOR_PALETTE to settings.colorPalette.name,
        KEY_FONT_CHOICE to settings.fontChoice.name,
        KEY_TABULAR_NUMBERS to settings.isTabularNumbers.toString(),
        KEY_ULTRA_LIGHT_MODE to settings.isUltraLightMode.toString()
    )

    fun decode(read: (key: String) -> String?): CustomizationSettings {
        val d = CustomizationSettings.Default
        return CustomizationSettings(
            themeMode = enumOrDefault(read(KEY_THEME_MODE), d.themeMode),
            keyShape = enumOrDefault(read(KEY_KEY_SHAPE), d.keyShape),
            colorPalette = enumOrDefault(read(KEY_COLOR_PALETTE), d.colorPalette),
            fontChoice = enumOrDefault(read(KEY_FONT_CHOICE), d.fontChoice),
            isTabularNumbers = read(KEY_TABULAR_NUMBERS)?.toBooleanStrictOrNull() ?: d.isTabularNumbers,
            isUltraLightMode = read(KEY_ULTRA_LIGHT_MODE)?.toBooleanStrictOrNull() ?: d.isUltraLightMode
        )
    }

    private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
