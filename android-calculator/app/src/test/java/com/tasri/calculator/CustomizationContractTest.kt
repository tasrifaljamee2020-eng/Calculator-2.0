package com.tasri.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomizationContractTest {

    @Test fun keyShapesMatchTheSpecification() {
        assertEquals(listOf("SQUIRCLE", "CIRCLE", "ROUNDED_RECT", "SHARP_RECT"), KeyShape.entries.map { it.name })
        KeyShape.SQUIRCLE.let { assertEquals(Triple("Squircle", 28, 14), Triple(it.label, it.restingRadiusDp, it.pressedRadiusDp)) }
        KeyShape.CIRCLE.let { assertEquals(Triple("Circle", 100, 24), Triple(it.label, it.restingRadiusDp, it.pressedRadiusDp)) }
        KeyShape.ROUNDED_RECT.let { assertEquals(Triple("Rounded", 12, 6), Triple(it.label, it.restingRadiusDp, it.pressedRadiusDp)) }
        KeyShape.SHARP_RECT.let { assertEquals(Triple("Sharp", 0, 0), Triple(it.label, it.restingRadiusDp, it.pressedRadiusDp)) }
    }

    @Test fun pressedRadiusNeverExceedsRestingRadius() {
        for (shape in KeyShape.entries) assertTrue(shape.name, shape.pressedRadiusDp <= shape.restingRadiusDp)
    }

    @Test fun colorPalettesMatchTheSpecification() {
        assertEquals(
            listOf(
                "DYNAMIC" to "Dynamic Material You",
                "AMOLED_BLACK" to "Pure Black AMOLED",
                "SLATE" to "Nord Slate",
                "CYBERPUNK" to "Neon Violet",
                "MINT" to "Matcha Mint",
                "SUNSET" to "Sunset Peach"
            ),
            ColorPalette.entries.map { it.name to it.label }
        )
    }

    @Test fun fontChoicesMatchTheSpecification() {
        assertEquals(
            listOf(
                "GEOMETRIC" to "Geometric / Google Sans style",
                "CLEAN" to "Modern Clean / Sans",
                "MONOSPACE" to "Terminal Monospace",
                "RETRO_LCD" to "7-Segment Digital"
            ),
            FontChoice.entries.map { it.name to it.label }
        )
    }

    @Test fun defaults() {
        val d = CustomizationSettings.Default
        assertEquals(CustomizationSettings(), d)
        assertEquals(ThemeMode.SYSTEM, d.themeMode)
        assertEquals(KeyShape.SQUIRCLE, d.keyShape)
        assertEquals(ColorPalette.DYNAMIC, d.colorPalette)
        assertEquals(FontChoice.GEOMETRIC, d.fontChoice)
        assertTrue(d.isTabularNumbers)
        assertFalse(d.isUltraLightMode)          // M3 Expressive motion stays the default
    }

    @Test fun darkResolution() {
        fun s(mode: ThemeMode, palette: ColorPalette = ColorPalette.DYNAMIC) =
            CustomizationSettings(themeMode = mode, colorPalette = palette)
        assertTrue(s(ThemeMode.SYSTEM).isDark(systemInDarkTheme = true))
        assertFalse(s(ThemeMode.SYSTEM).isDark(systemInDarkTheme = false))
        assertTrue(s(ThemeMode.DARK).isDark(false))
        assertFalse(s(ThemeMode.LIGHT).isDark(true))
        // Pure black is dark by definition, whatever the mode or the system says.
        for (mode in ThemeMode.entries) for (system in listOf(true, false)) {
            assertTrue("$mode/$system", s(mode, ColorPalette.AMOLED_BLACK).isDark(system))
        }
    }

    @Test fun pitchBlackOnlyForAmoledPalette() {
        for (palette in ColorPalette.entries) {
            assertEquals(palette.name, palette == ColorPalette.AMOLED_BLACK, CustomizationSettings(colorPalette = palette).isPitchBlack)
            assertEquals(palette.name, palette == ColorPalette.AMOLED_BLACK, palette.forcesDark)
        }
    }
}
