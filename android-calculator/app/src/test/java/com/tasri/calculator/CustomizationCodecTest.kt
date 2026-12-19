package com.tasri.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomizationCodecTest {

    private fun roundTrip(s: CustomizationSettings): CustomizationSettings {
        val stored = CustomizationCodec.encode(s)
        return CustomizationCodec.decode { stored[it] }
    }

    @Test fun everyCombinationOfEachFieldRoundTrips() {
        for (mode in ThemeMode.entries) assertEquals(mode, roundTrip(CustomizationSettings(themeMode = mode)).themeMode)
        for (shape in KeyShape.entries) assertEquals(shape, roundTrip(CustomizationSettings(keyShape = shape)).keyShape)
        for (p in ColorPalette.entries) assertEquals(p, roundTrip(CustomizationSettings(colorPalette = p)).colorPalette)
        for (f in FontChoice.entries) assertEquals(f, roundTrip(CustomizationSettings(fontChoice = f)).fontChoice)
        for (b in listOf(true, false)) assertEquals(b, roundTrip(CustomizationSettings(isTabularNumbers = b)).isTabularNumbers)
        for (b in listOf(true, false)) assertEquals(b, roundTrip(CustomizationSettings(isUltraLightMode = b)).isUltraLightMode)
    }

    @Test fun fullSettingsRoundTrip() {
        val s = CustomizationSettings(ThemeMode.DARK, KeyShape.CIRCLE, ColorPalette.AMOLED_BLACK, FontChoice.RETRO_LCD, false, true)
        assertEquals(s, roundTrip(s))
    }

    @Test fun settingsSavedBeforeUltraLightModeExistedStillLoad() {
        // Exactly what an older app version wrote: no "ultra_light_mode" key.
        val old = mapOf(
            CustomizationCodec.KEY_THEME_MODE to "LIGHT",
            CustomizationCodec.KEY_KEY_SHAPE to "SHARP_RECT",
            CustomizationCodec.KEY_COLOR_PALETTE to "MINT",
            CustomizationCodec.KEY_FONT_CHOICE to "CLEAN",
            CustomizationCodec.KEY_TABULAR_NUMBERS to "false"
        )
        val s = CustomizationCodec.decode { old[it] }
        assertEquals(CustomizationSettings(ThemeMode.LIGHT, KeyShape.SHARP_RECT, ColorPalette.MINT, FontChoice.CLEAN, false, false), s)
    }

    @Test fun emptyStorageGivesDefaults() {
        assertEquals(CustomizationSettings.Default, CustomizationCodec.decode { null })
    }

    @Test fun unknownOrCorruptedValuesFallBackPerField() {
        val stored = mapOf(
            CustomizationCodec.KEY_THEME_MODE to "DARK",                 // valid
            CustomizationCodec.KEY_KEY_SHAPE to "HEXAGON",               // unknown entry
            CustomizationCodec.KEY_COLOR_PALETTE to "",                  // empty
            CustomizationCodec.KEY_FONT_CHOICE to "mono",                // wrong case
            CustomizationCodec.KEY_TABULAR_NUMBERS to "maybe",           // not a boolean
            CustomizationCodec.KEY_ULTRA_LIGHT_MODE to "1"               // not a strict boolean
        )
        val s = CustomizationCodec.decode { stored[it] }
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(CustomizationSettings.Default.keyShape, s.keyShape)
        assertEquals(CustomizationSettings.Default.colorPalette, s.colorPalette)
        assertEquals(CustomizationSettings.Default.fontChoice, s.fontChoice)
        assertEquals(CustomizationSettings.Default.isTabularNumbers, s.isTabularNumbers)
        assertEquals(CustomizationSettings.Default.isUltraLightMode, s.isUltraLightMode)
    }

    @Test fun partialStorageKeepsStoredFields() {
        val s = CustomizationCodec.decode { if (it == CustomizationCodec.KEY_COLOR_PALETTE) "MINT" else null }
        assertEquals(CustomizationSettings.Default.copy(colorPalette = ColorPalette.MINT), s)
    }

    @Test fun encodedKeysAreStableAndComplete() {
        val keys = CustomizationCodec.encode(CustomizationSettings.Default).keys
        assertEquals(setOf("theme_mode", "key_shape", "color_palette", "font_choice", "tabular_numbers", "ultra_light_mode"), keys)
    }

    @Test fun encodedValuesAreEntryNames() {
        val e = CustomizationCodec.encode(CustomizationSettings(ThemeMode.LIGHT, KeyShape.SHARP_RECT, ColorPalette.SUNSET, FontChoice.MONOSPACE, true, true))
        assertEquals("LIGHT", e["theme_mode"])
        assertEquals("SHARP_RECT", e["key_shape"])
        assertEquals("SUNSET", e["color_palette"])
        assertEquals("MONOSPACE", e["font_choice"])
        assertEquals("true", e["tabular_numbers"])
        assertEquals("true", e["ultra_light_mode"])
        assertNotNull(e)
        assertTrue(e.values.none { it.isBlank() })
    }
}
