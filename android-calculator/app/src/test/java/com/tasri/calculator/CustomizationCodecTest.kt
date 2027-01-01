package com.tasri.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomizationCodecTest {

    private fun roundTrip(s: CustomizationSettings): CustomizationSettings {
        val stored = CustomizationCodec.encode(s)
        return CustomizationCodec.decode { stored[it] }
    }

    private val allKeys = setOf(
        "theme_mode", "key_shape", "color_palette", "font_choice", "tabular_numbers", "ultra_light_mode",
        "style_preset", "glass_enabled", "glass_blur_radius", "glass_vibrancy", "glass_opacity", "backdrop_dim",
        "has_custom_wallpaper", "wallpaper_version", "custom_font_name", "custom_font_version", "custom_font_scope",
        "number_grouping", "keypad_preset", "custom_key_order", "keypad_height_scale", "incognito", "simple_mode", "privacy_shield", "biometric_lock", "soft_keyboard", "weekend_preset", "custom_weekend_days")

    private val everything = CustomizationSettings(
        themeMode = ThemeMode.DARK, keyShape = KeyShape.CIRCLE, colorPalette = ColorPalette.AMOLED_BLACK,
        fontChoice = FontChoice.RETRO_LCD, isTabularNumbers = false, isUltraLightMode = true,
        stylePreset = StylePreset.CUSTOM, isGlassEnabled = false,
        glassBlurRadius = 7.5f, glassVibrancy = 2.25f, glassOpacity = 0.6f, backdropDim = 0.8f,
        hasCustomWallpaper = true, wallpaperVersion = 1_700_000_000_123L,
        customFontName = "Fira Code", customFontVersion = 1_700_000_000_456L, customFontScope = CustomFontScope.EVERYWHERE,
        numberGrouping = NumberGrouping.LAKH_CRORE, keypadPreset = KeypadPreset.CUSTOM,
        customKeyOrder = KeypadLayout.DEFAULT_ORDER.reversed(), keypadHeightScale = 0.85f, isIncognito = true
    )

    // ---------------------------------------------------------------- round trips

    @Test fun everyCombinationOfEachFieldRoundTrips() {
        for (mode in ThemeMode.entries) assertEquals(mode, roundTrip(CustomizationSettings(themeMode = mode)).themeMode)
        for (shape in KeyShape.entries) assertEquals(shape, roundTrip(CustomizationSettings(keyShape = shape)).keyShape)
        for (p in ColorPalette.entries) assertEquals(p, roundTrip(CustomizationSettings(colorPalette = p)).colorPalette)
        for (f in FontChoice.entries) assertEquals(f, roundTrip(CustomizationSettings(fontChoice = f)).fontChoice)
        for (b in listOf(true, false)) assertEquals(b, roundTrip(CustomizationSettings(isTabularNumbers = b)).isTabularNumbers)
        for (b in listOf(true, false)) assertEquals(b, roundTrip(CustomizationSettings(isUltraLightMode = b)).isUltraLightMode)
        for (p in StylePreset.entries) assertEquals(p, roundTrip(CustomizationSettings(stylePreset = p)).stylePreset)
        for (b in listOf(true, false)) assertEquals(b, roundTrip(CustomizationSettings(isGlassEnabled = b)).isGlassEnabled)
        for (b in listOf(true, false)) assertEquals(b, roundTrip(CustomizationSettings(hasCustomWallpaper = b)).hasCustomWallpaper)
        for (s in CustomFontScope.entries) assertEquals(s, roundTrip(CustomizationSettings(customFontScope = s)).customFontScope)
        for (g in NumberGrouping.entries) assertEquals(g, roundTrip(CustomizationSettings(numberGrouping = g)).numberGrouping)
        for (k in KeypadPreset.entries) assertEquals(k, roundTrip(CustomizationSettings(keypadPreset = k)).keypadPreset)
        for (b in listOf(true, false)) assertEquals(b, roundTrip(CustomizationSettings(isIncognito = b)).isIncognito)
        for (p in ColorPalette.entries) assertEquals(p, roundTrip(CustomizationSettings(colorPalette = p)).colorPalette)
    }

    @Test fun fullSettingsRoundTrip() {
        val s = CustomizationSettings(ThemeMode.DARK, KeyShape.CIRCLE, ColorPalette.AMOLED_BLACK, FontChoice.RETRO_LCD, false, true)
        assertEquals(s, roundTrip(s))
        assertEquals(everything, roundTrip(everything))
    }

    @Test fun floatsRoundTripExactly() {
        for (v in listOf(0f, 0.1f, 0.28f, 0.35f, 1.4f, 18f, 17.999f, 33.33f, 40f)) {
            assertEquals(v, roundTrip(CustomizationSettings(glassBlurRadius = v)).glassBlurRadius, 0f)
        }
        for (v in listOf(0f, 0.05f, 0.28f, 0.999f, 1f)) {
            assertEquals(v, roundTrip(CustomizationSettings(glassOpacity = v)).glassOpacity, 0f)
        }
    }

    @Test fun versionsRoundTripIncludingLargeTimestamps() {
        for (v in listOf(0L, 1L, 1_700_000_000_000L, Long.MAX_VALUE)) {
            val s = roundTrip(CustomizationSettings(wallpaperVersion = v, customFontVersion = v))
            assertEquals(v, s.wallpaperVersion)
            assertEquals(v, s.customFontVersion)
        }
    }

    @Test fun fontNamesRoundTripIncludingUnicode() {
        for (name in listOf("Fira Code", "Roboto Mono", "\u09B8\u09C1\u09A8\u09CD\u09A6\u09B0\u09C0", "DS-Digital 7", "A")) {
            assertEquals(name, roundTrip(CustomizationSettings(customFontName = name)).customFontName)
        }
    }

    // ---------------------------------------------------------------- the "key is always written" rule

    @Test fun encodeAlwaysContainsEveryKey() {
        assertEquals(allKeys, CustomizationCodec.encode(CustomizationSettings.Default).keys)
        assertEquals(allKeys, CustomizationCodec.encode(everything).keys)
    }

    @Test fun clearingTheFontIsPersistedAsAnEmptyValueNotAMissingKey() {
        val encoded = CustomizationCodec.encode(CustomizationSettings(customFontName = null))
        assertEquals("", encoded["custom_font_name"])
        assertNull(CustomizationCodec.decode { encoded[it] }.customFontName)
        // Simulates the store: values on disk are overwritten by the new map.
        val disk = HashMap(CustomizationCodec.encode(everything))
        disk.putAll(CustomizationCodec.encode(everything.copy(customFontName = null)))
        assertNull(CustomizationCodec.decode { disk[it] }.customFontName)
    }

    @Test fun encodedValuesAreEntryNames() {
        val e = CustomizationCodec.encode(everything.copy(themeMode = ThemeMode.LIGHT, keyShape = KeyShape.SHARP_RECT, colorPalette = ColorPalette.SUNSET, fontChoice = FontChoice.MONOSPACE, isTabularNumbers = true))
        assertEquals("LIGHT", e["theme_mode"])
        assertEquals("SHARP_RECT", e["key_shape"])
        assertEquals("SUNSET", e["color_palette"])
        assertEquals("MONOSPACE", e["font_choice"])
        assertEquals("true", e["tabular_numbers"])
        assertEquals("true", e["ultra_light_mode"])
        assertEquals("CUSTOM", e["style_preset"])
        assertEquals("false", e["glass_enabled"])
        assertEquals("EVERYWHERE", e["custom_font_scope"])
        assertEquals("Fira Code", e["custom_font_name"])
        assertNotNull(e)
        assertTrue(e.filterKeys { it != "custom_font_name" && it != "custom_weekend_days" }.values.none { it.isBlank() })
    }

    // ---------------------------------------------------------------- defaults and old data

    @Test fun emptyStorageGivesDefaults() {
        assertEquals(CustomizationSettings.Default, CustomizationCodec.decode { null })
    }

    @Test fun settingsSavedBeforeUltraLightModeExistedStillLoad() {
        // Exactly what an older app version wrote: no keys from later phases.
        val old = mapOf(
            CustomizationCodec.KEY_THEME_MODE to "LIGHT",
            CustomizationCodec.KEY_KEY_SHAPE to "SHARP_RECT",
            CustomizationCodec.KEY_COLOR_PALETTE to "MINT",
            CustomizationCodec.KEY_FONT_CHOICE to "CLEAN",
            CustomizationCodec.KEY_TABULAR_NUMBERS to "false"
        )
        val s = CustomizationCodec.decode { old[it] }
        assertEquals(ThemeMode.LIGHT, s.themeMode)
        assertEquals(KeyShape.SHARP_RECT, s.keyShape)
        assertEquals(ColorPalette.MINT, s.colorPalette)
        assertEquals(FontChoice.CLEAN, s.fontChoice)
        assertFalse(s.isTabularNumbers)
        assertFalse(s.isUltraLightMode)
    }

    @Test fun settingsSavedBeforePhase6GetDefaultsForTheNewFields() {
        val phase5 = mapOf(
            CustomizationCodec.KEY_THEME_MODE to "DARK",
            CustomizationCodec.KEY_KEY_SHAPE to "SQUIRCLE",
            CustomizationCodec.KEY_COLOR_PALETTE to "DYNAMIC",
            CustomizationCodec.KEY_FONT_CHOICE to "GEOMETRIC",
            CustomizationCodec.KEY_TABULAR_NUMBERS to "true",
            CustomizationCodec.KEY_ULTRA_LIGHT_MODE to "true"
        )
        val s = CustomizationCodec.decode { phase5[it] }
        assertTrue(s.isUltraLightMode)
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(18f, s.glassBlurRadius, 0f)
        assertEquals(1.4f, s.glassVibrancy, 0f)
        assertEquals(0.28f, s.glassOpacity, 0f)
        assertEquals(0.35f, s.backdropDim, 0f)
        assertTrue(s.isGlassEnabled)
        assertFalse(s.hasCustomWallpaper)
        assertNull(s.customFontName)
        assertEquals(CustomFontScope.DISPLAY_AND_DIGITS, s.customFontScope)
    }

    @Test fun legacyStylePresetIsDetectedFromTheLook() {
        // No "style_preset" key: the label must match what the settings actually look like.
        val defaultLook = mapOf<String, String>()
        assertEquals(StylePreset.VIBRANT_GLASS, CustomizationCodec.decode { defaultLook[it] }.stylePreset)

        val retro = mapOf(
            CustomizationCodec.KEY_KEY_SHAPE to "SHARP_RECT", CustomizationCodec.KEY_FONT_CHOICE to "RETRO_LCD",
            CustomizationCodec.KEY_COLOR_PALETTE to "SLATE", CustomizationCodec.KEY_GLASS_ENABLED to "false"
        )
        assertEquals(StylePreset.RETRO_SHARP, CustomizationCodec.decode { retro[it] }.stylePreset)

        val random = mapOf(CustomizationCodec.KEY_COLOR_PALETTE to "SUNSET", CustomizationCodec.KEY_KEY_SHAPE to "CIRCLE")
        assertEquals(StylePreset.CUSTOM, CustomizationCodec.decode { random[it] }.stylePreset)
    }

    @Test fun anExplicitStylePresetIsNeverOverridden() {
        val stored = mapOf(CustomizationCodec.KEY_STYLE_PRESET to "STOCK_GOOGLE")       // but the rest looks like glass
        assertEquals(StylePreset.STOCK_GOOGLE, CustomizationCodec.decode { stored[it] }.stylePreset)
    }

    @Test fun partialStorageKeepsStoredFields() {
        val s = CustomizationCodec.decode { if (it == CustomizationCodec.KEY_COLOR_PALETTE) "MINT" else null }
        assertEquals(ColorPalette.MINT, s.colorPalette)
        assertEquals(CustomizationSettings.Default.keyShape, s.keyShape)
        assertEquals(CustomizationSettings.Default.glassBlurRadius, s.glassBlurRadius, 0f)
    }

    // ---------------------------------------------------------------- corruption and clamping

    @Test fun unknownOrCorruptedValuesFallBackPerField() {
        val stored = mapOf(
            CustomizationCodec.KEY_THEME_MODE to "DARK",                 // valid
            CustomizationCodec.KEY_KEY_SHAPE to "HEXAGON",               // unknown entry
            CustomizationCodec.KEY_COLOR_PALETTE to "",                  // empty
            CustomizationCodec.KEY_FONT_CHOICE to "mono",                // wrong case
            CustomizationCodec.KEY_TABULAR_NUMBERS to "maybe",           // not a boolean
            CustomizationCodec.KEY_ULTRA_LIGHT_MODE to "1",              // not a strict boolean
            CustomizationCodec.KEY_STYLE_PRESET to "NEON_DREAM",         // unknown preset
            CustomizationCodec.KEY_GLASS_ENABLED to "yes",
            CustomizationCodec.KEY_HAS_CUSTOM_WALLPAPER to "TRUE",       // wrong case
            CustomizationCodec.KEY_CUSTOM_FONT_SCOPE to "ALL"
        )
        val s = CustomizationCodec.decode { stored[it] }
        val d = CustomizationSettings.Default
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(d.keyShape, s.keyShape)
        assertEquals(d.colorPalette, s.colorPalette)
        assertEquals(d.fontChoice, s.fontChoice)
        assertEquals(d.isTabularNumbers, s.isTabularNumbers)
        assertEquals(d.isUltraLightMode, s.isUltraLightMode)
        assertEquals(d.stylePreset, s.stylePreset)
        assertEquals(d.isGlassEnabled, s.isGlassEnabled)
        assertEquals(d.hasCustomWallpaper, s.hasCustomWallpaper)
        assertEquals(d.customFontScope, s.customFontScope)
    }

    private fun decodeFloat(key: String, text: String): CustomizationSettings = CustomizationCodec.decode { if (it == key) text else null }

    @Test fun floatsAreClampedOnDecode() {
        assertEquals(40f, decodeFloat(CustomizationCodec.KEY_GLASS_BLUR_RADIUS, "9999").glassBlurRadius, 0f)
        assertEquals(0f, decodeFloat(CustomizationCodec.KEY_GLASS_BLUR_RADIUS, "-12.5").glassBlurRadius, 0f)
        assertEquals(3f, decodeFloat(CustomizationCodec.KEY_GLASS_VIBRANCY, "100").glassVibrancy, 0f)
        assertEquals(0f, decodeFloat(CustomizationCodec.KEY_GLASS_VIBRANCY, "-1").glassVibrancy, 0f)
        assertEquals(1f, decodeFloat(CustomizationCodec.KEY_GLASS_OPACITY, "7").glassOpacity, 0f)
        assertEquals(0f, decodeFloat(CustomizationCodec.KEY_GLASS_OPACITY, "-0.3").glassOpacity, 0f)
        assertEquals(0.9f, decodeFloat(CustomizationCodec.KEY_BACKDROP_DIM, "1").backdropDim, 0f)
        assertEquals(0f, decodeFloat(CustomizationCodec.KEY_BACKDROP_DIM, "-1").backdropDim, 0f)
    }

    @Test fun nonFiniteAndGarbageFloatsFallBackToTheDefault() {
        for (text in listOf("NaN", "Infinity", "-Infinity", "abc", "", "1,5", "1.2.3", "  ", "\u0000", "1e999")) {
            val s = CustomizationCodec.decode {
                when (it) {
                    CustomizationCodec.KEY_GLASS_BLUR_RADIUS, CustomizationCodec.KEY_GLASS_VIBRANCY,
                    CustomizationCodec.KEY_GLASS_OPACITY, CustomizationCodec.KEY_BACKDROP_DIM -> text
                    else -> null
                }
            }
            assertTrue("'$text' blur ${s.glassBlurRadius}", s.glassBlurRadius in GlassLimits.BLUR_RADIUS)
            assertTrue("'$text' vibrancy ${s.glassVibrancy}", s.glassVibrancy in GlassLimits.VIBRANCY)
            assertTrue("'$text' opacity ${s.glassOpacity}", s.glassOpacity in GlassLimits.OPACITY)
            assertTrue("'$text' dim ${s.backdropDim}", s.backdropDim in GlassLimits.BACKDROP_DIM)
        }
        assertEquals(18f, decodeFloat(CustomizationCodec.KEY_GLASS_BLUR_RADIUS, "NaN").glassBlurRadius, 0f)
        assertEquals(1.4f, decodeFloat(CustomizationCodec.KEY_GLASS_VIBRANCY, "abc").glassVibrancy, 0f)
        assertEquals(0.28f, decodeFloat(CustomizationCodec.KEY_GLASS_OPACITY, "").glassOpacity, 0f)
        assertEquals(0.35f, decodeFloat(CustomizationCodec.KEY_BACKDROP_DIM, "Infinity").backdropDim, 0f)
    }

    @Test fun outOfRangeValuesAreNeverEncoded() {
        val e = CustomizationCodec.encode(CustomizationSettings(glassBlurRadius = 500f, glassVibrancy = Float.NaN, glassOpacity = -2f, backdropDim = 9f))
        assertEquals("40.0", e["glass_blur_radius"])
        assertEquals("1.4", e["glass_vibrancy"])
        assertEquals("0.0", e["glass_opacity"])
        assertEquals("0.9", e["backdrop_dim"])
    }

    @Test fun versionsAreNeverNegativeAndGarbageBecomesZero() {
        fun decodeLong(key: String, text: String) = CustomizationCodec.decode { if (it == key) text else null }
        assertEquals(0L, decodeLong(CustomizationCodec.KEY_WALLPAPER_VERSION, "-5").wallpaperVersion)
        assertEquals(0L, decodeLong(CustomizationCodec.KEY_WALLPAPER_VERSION, "abc").wallpaperVersion)
        assertEquals(0L, decodeLong(CustomizationCodec.KEY_WALLPAPER_VERSION, "1.5").wallpaperVersion)
        assertEquals(0L, decodeLong(CustomizationCodec.KEY_CUSTOM_FONT_VERSION, "99999999999999999999").customFontVersion)
        assertEquals(42L, decodeLong(CustomizationCodec.KEY_CUSTOM_FONT_VERSION, "42").customFontVersion)
    }

    @Test fun fontNamesAreCleanedOnDecode() {
        fun decodeName(text: String?) = CustomizationCodec.decode { if (it == CustomizationCodec.KEY_CUSTOM_FONT_NAME) text else null }.customFontName
        assertNull(decodeName(null))
        assertNull(decodeName(""))
        assertNull(decodeName("    "))
        assertNull(decodeName("\n\t\u0000"))
        assertEquals("Fira Code", decodeName("  Fira Code\n"))
        assertEquals(GlassLimits.MAX_FONT_NAME_LENGTH, decodeName("x".repeat(10_000))!!.length)
        assertTrue(decodeName("Evil\u0007Name")!!.none { it.isISOControl() })
    }

    @Test fun decodedSettingsAreAlwaysSafe() {
        val random = java.util.Random(2024)
        val junk = listOf("", "NaN", "-1", "1e30", "true", "false", "DARK", "CIRCLE", "x".repeat(300), "\u0000", "0.5", "-0.0", "123456789012")
        repeat(2_000) {
            val picks = HashMap<String, String>()
            for (key in allKeys) if (random.nextBoolean()) picks[key] = junk[random.nextInt(junk.size)]
            val s = CustomizationCodec.decode { picks[it] }
            assertEquals("decoded settings must already be safe: $picks", s, s.withSafeRanges())
        }
    }

    @Test fun encodeThenDecodeIsStableForSafeSettings() {
        val random = java.util.Random(1)
        repeat(500) {
            val s = CustomizationSettings(
                themeMode = ThemeMode.entries[random.nextInt(ThemeMode.entries.size)],
                keyShape = KeyShape.entries[random.nextInt(KeyShape.entries.size)],
                colorPalette = ColorPalette.entries[random.nextInt(ColorPalette.entries.size)],
                fontChoice = FontChoice.entries[random.nextInt(FontChoice.entries.size)],
                isTabularNumbers = random.nextBoolean(), isUltraLightMode = random.nextBoolean(),
                stylePreset = StylePreset.entries[random.nextInt(StylePreset.entries.size)],
                isGlassEnabled = random.nextBoolean(),
                glassBlurRadius = random.nextFloat() * 40f, glassVibrancy = random.nextFloat() * 3f,
                glassOpacity = random.nextFloat(), backdropDim = random.nextFloat() * 0.9f,
                hasCustomWallpaper = random.nextBoolean(), wallpaperVersion = random.nextLong() ushr 1,
                customFontName = if (random.nextBoolean()) "Font ${random.nextInt(1000)}" else null,
                customFontVersion = random.nextLong() ushr 1,
                customFontScope = CustomFontScope.entries[random.nextInt(CustomFontScope.entries.size)]
            )
            assertEquals(s, roundTrip(s))
        }
    }

    // ================================================================ Phase 7

    private fun decodeOne(key: String, text: String?) = CustomizationCodec.decode { if (it == key) text else null }

    @Test fun settingsSavedBeforePhase7GetPhase7Defaults() {
        val phase6 = CustomizationCodec.encode(everything).filterKeys {
            it !in setOf("number_grouping", "keypad_preset", "custom_key_order", "keypad_height_scale", "incognito", "simple_mode", "privacy_shield", "biometric_lock", "soft_keyboard", "weekend_preset", "custom_weekend_days")
        }
        val s = CustomizationCodec.decode { phase6[it] }
        assertEquals(NumberGrouping.NONE, s.numberGrouping)
        assertEquals(KeypadPreset.DEFAULT, s.keypadPreset)
        assertEquals(KeypadLayout.DEFAULT_ORDER, s.customKeyOrder)
        assertEquals(1.0f, s.keypadHeightScale, 0f)
        assertFalse(s.isIncognito)
        // ...and nothing from the earlier phases was lost.
        assertEquals(everything.copy(numberGrouping = NumberGrouping.NONE, keypadPreset = KeypadPreset.DEFAULT,
            customKeyOrder = KeypadLayout.DEFAULT_ORDER, keypadHeightScale = 1.0f, isIncognito = false), s)
    }

    @Test fun customKeyOrderIsStoredAsACommaSeparatedList() {
        val e = CustomizationCodec.encode(CustomizationSettings.Default)
        assertEquals("AC,(),%,\u00F7,7,8,9,\u00D7,4,5,6,\u2212,1,2,3,+,0,.,BKSP,=", e["custom_key_order"])
        assertEquals(KeypadLayout.DEFAULT_ORDER, CustomizationCodec.decode { e[it] }.customKeyOrder)
    }

    @Test fun customKeyOrderRoundTripsForManyLayouts() {
        val random = java.util.Random(8)
        repeat(300) {
            val order = KeypadLayout.DEFAULT_ORDER.shuffled(random)
            val s = CustomizationSettings(keypadPreset = KeypadPreset.CUSTOM, customKeyOrder = order)
            assertEquals(order, roundTrip(s).customKeyOrder)
        }
    }

    @Test fun damagedKeyOrdersAreRepairedOnDecode() {
        for (text in listOf("", "AC", "x,y,z", ",,,,,", "AC,AC,AC", "ac,()", "7,7,7,7", "AC,(),%,\u00F7,7,8,9,\u00D7,4,5,6,\u2212,1,2,3,+,0,.,BKSP", "a".repeat(10_000))) {
            val s = decodeOne("custom_key_order", text)
            assertTrue("'$text' -> ${s.customKeyOrder}", KeypadLayout.isValidOrder(s.customKeyOrder))
        }
        assertEquals(KeypadLayout.DEFAULT_ORDER, decodeOne("custom_key_order", null).customKeyOrder)
        // a nearly valid list keeps its arrangement
        val almost = "7,AC,(),%,\u00F7,8,9,\u00D7,4,5,6,\u2212,1,2,3,+,0,.,BKSP"        // "=" missing, 19 items
        val fixed = decodeOne("custom_key_order", almost).customKeyOrder
        assertEquals("7", fixed[0])
        assertEquals("AC", fixed[1])
        assertEquals("=", fixed[19])
    }

    @Test fun outOfRangeOrBrokenKeyOrderIsNeverEncoded() {
        val e = CustomizationCodec.encode(CustomizationSettings(customKeyOrder = listOf("junk", "AC")))
        assertTrue(KeypadLayout.isValidOrder(e.getValue("custom_key_order").split(',')))
    }

    @Test fun keypadHeightScaleIsClamped() {
        assertEquals(0.78f, decodeOne("keypad_height_scale", "0.1").keypadHeightScale, 0f)
        assertEquals(1.05f, decodeOne("keypad_height_scale", "9").keypadHeightScale, 0f)
        assertEquals(0.9f, decodeOne("keypad_height_scale", "0.9").keypadHeightScale, 0f)
        for (bad in listOf("NaN", "Infinity", "-Infinity", "abc", "", "1,0")) {
            assertEquals("'$bad'", 1.0f, decodeOne("keypad_height_scale", bad).keypadHeightScale, 0f)
        }
        assertEquals("0.78", CustomizationCodec.encode(CustomizationSettings(keypadHeightScale = -3f))["keypad_height_scale"])
        assertEquals("1.05", CustomizationCodec.encode(CustomizationSettings(keypadHeightScale = 3f))["keypad_height_scale"])
    }

    @Test fun phase7EnumsAndFlagsFallBackOnGarbage() {
        assertEquals(NumberGrouping.NONE, decodeOne("number_grouping", "INDIAN").numberGrouping)
        assertEquals(NumberGrouping.NONE, decodeOne("number_grouping", "lakh_crore").numberGrouping)
        assertEquals(KeypadPreset.DEFAULT, decodeOne("keypad_preset", "RIGHT").keypadPreset)
        assertFalse(decodeOne("incognito", "1").isIncognito)
        assertFalse(decodeOne("incognito", "TRUE").isIncognito)
        assertTrue(decodeOne("incognito", "true").isIncognito)
        assertEquals(ColorPalette.DYNAMIC, decodeOne("color_palette", "GOOGLE_BLUE").colorPalette)
        assertEquals(ColorPalette.GOOGLE_INDIGO, decodeOne("color_palette", "GOOGLE_INDIGO").colorPalette)
    }

    @Test fun encodedValuesOfPhase7() {
        val e = CustomizationCodec.encode(everything)
        assertEquals("LAKH_CRORE", e["number_grouping"])
        assertEquals("CUSTOM", e["keypad_preset"])
        assertEquals("0.85", e["keypad_height_scale"])
        assertEquals("true", e["incognito"])
    }
}
