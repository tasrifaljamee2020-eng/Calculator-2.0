package com.tasri.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test fun stylePresetsMatchTheSpecification() {
        assertEquals(
            listOf(
                "VIBRANT_GLASS" to "Vibrant Glass",
                "STOCK_GOOGLE" to "Stock Google 1:1",
                "AMOLED_MINIMAL" to "Pure AMOLED",
                "RETRO_SHARP" to "Retro Sharp",
                "CUSTOM" to "Custom"
            ),
            StylePreset.entries.map { it.name to it.label }
        )
    }

    @Test fun customFontScopesMatchTheSpecification() {
        assertEquals(
            listOf("DISPLAY_ONLY" to "Display Only", "DISPLAY_AND_DIGITS" to "Display + Digits", "EVERYWHERE" to "Everywhere"),
            CustomFontScope.entries.map { it.name to it.label }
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

    @Test fun glassDefaultsMatchTheSpecification() {
        val d = CustomizationSettings.Default
        assertEquals(StylePreset.VIBRANT_GLASS, d.stylePreset)
        assertTrue(d.isGlassEnabled)
        assertEquals(18f, d.glassBlurRadius, 0f)
        assertEquals(1.4f, d.glassVibrancy, 0f)
        assertEquals(0.28f, d.glassOpacity, 0f)
        assertEquals(0.35f, d.backdropDim, 0f)
        assertFalse(d.hasCustomWallpaper)
        assertEquals(0L, d.wallpaperVersion)
        assertNull(d.customFontName)
        assertFalse(d.hasCustomFont)
        assertEquals(0L, d.customFontVersion)
        assertEquals(CustomFontScope.DISPLAY_AND_DIGITS, d.customFontScope)
    }

    @Test fun defaultsSitInsideTheirOwnLimits() {
        val d = CustomizationSettings.Default
        assertTrue(d.glassBlurRadius in GlassLimits.BLUR_RADIUS)
        assertTrue(d.glassVibrancy in GlassLimits.VIBRANCY)
        assertTrue(d.glassOpacity in GlassLimits.OPACITY)
        assertTrue(d.backdropDim in GlassLimits.BACKDROP_DIM)
        assertEquals(d, d.withSafeRanges())
    }

    // ---------------------------------------------------------------- dark resolution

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

    // ---------------------------------------------------------------- presets

    /** Fields that no preset may ever touch. */
    private fun assertUserAssetsKept(before: CustomizationSettings, after: CustomizationSettings) {
        assertEquals(before.hasCustomWallpaper, after.hasCustomWallpaper)
        assertEquals(before.wallpaperVersion, after.wallpaperVersion)
        assertEquals(before.customFontName, after.customFontName)
        assertEquals(before.customFontVersion, after.customFontVersion)
        assertEquals(before.customFontScope, after.customFontScope)
        assertEquals(before.isTabularNumbers, after.isTabularNumbers)
        assertEquals(before.isUltraLightMode, after.isUltraLightMode)
    }

    private val tuned = CustomizationSettings(
        themeMode = ThemeMode.LIGHT, keyShape = KeyShape.ROUNDED_RECT, colorPalette = ColorPalette.MINT,
        fontChoice = FontChoice.MONOSPACE, isTabularNumbers = false, isUltraLightMode = true,
        stylePreset = StylePreset.CUSTOM, isGlassEnabled = false,
        glassBlurRadius = 5f, glassVibrancy = 2.2f, glassOpacity = 0.6f, backdropDim = 0.1f,
        hasCustomWallpaper = true, wallpaperVersion = 123L, customFontName = "Fira Code", customFontVersion = 456L,
        customFontScope = CustomFontScope.EVERYWHERE
    )

    @Test fun vibrantGlassPreset() {
        val s = tuned.applyPreset(StylePreset.VIBRANT_GLASS)
        assertEquals(StylePreset.VIBRANT_GLASS, s.stylePreset)
        assertTrue(s.isGlassEnabled)
        assertEquals(KeyShape.SQUIRCLE, s.keyShape)
        assertEquals(ColorPalette.DYNAMIC, s.colorPalette)
        assertEquals(FontChoice.GEOMETRIC, s.fontChoice)
        assertEquals(18f, s.glassBlurRadius, 0f)
        assertEquals(1.4f, s.glassVibrancy, 0f)
        assertEquals(0.28f, s.glassOpacity, 0f)
        assertEquals(0.35f, s.backdropDim, 0f)
        assertEquals(ThemeMode.LIGHT, s.themeMode)               // theme mode is the user's choice
        assertUserAssetsKept(tuned, s)                           // wallpaper and font kept
        assertTrue(s.hasCustomWallpaper && s.hasCustomFont)
    }

    @Test fun stockGooglePreset() {
        for (mode in ThemeMode.entries) {
            val s = tuned.copy(themeMode = mode).applyPreset(StylePreset.STOCK_GOOGLE)
            assertEquals(StylePreset.STOCK_GOOGLE, s.stylePreset)
            assertFalse(s.isGlassEnabled)
            assertEquals(KeyShape.CIRCLE, s.keyShape)
            assertEquals(ColorPalette.DYNAMIC, s.colorPalette)
            assertEquals(FontChoice.GEOMETRIC, s.fontChoice)
            assertEquals("theme mode $mode is kept", mode, s.themeMode)
            assertUserAssetsKept(tuned, s)
        }
    }

    @Test fun amoledMinimalPreset() {
        val s = tuned.applyPreset(StylePreset.AMOLED_MINIMAL)
        assertEquals(StylePreset.AMOLED_MINIMAL, s.stylePreset)
        assertFalse(s.isGlassEnabled)
        assertEquals(ColorPalette.AMOLED_BLACK, s.colorPalette)
        assertEquals(KeyShape.SQUIRCLE, s.keyShape)
        assertEquals(FontChoice.GEOMETRIC, s.fontChoice)
        assertTrue(s.isPitchBlack)
        assertUserAssetsKept(tuned, s)
    }

    @Test fun retroSharpPreset() {
        val s = tuned.applyPreset(StylePreset.RETRO_SHARP)
        assertEquals(StylePreset.RETRO_SHARP, s.stylePreset)
        assertFalse(s.isGlassEnabled)
        assertEquals(KeyShape.SHARP_RECT, s.keyShape)
        assertEquals(FontChoice.RETRO_LCD, s.fontChoice)
        assertEquals(ColorPalette.SLATE, s.colorPalette)
        assertUserAssetsKept(tuned, s)
    }

    @Test fun customPresetOnlyRelabels() {
        val base = tuned.copy(stylePreset = StylePreset.VIBRANT_GLASS)
        assertEquals(base.copy(stylePreset = StylePreset.CUSTOM), base.applyPreset(StylePreset.CUSTOM))
    }

    @Test fun nonGlassPresetsKeepTheGlassSliders() {
        for (preset in listOf(StylePreset.STOCK_GOOGLE, StylePreset.AMOLED_MINIMAL, StylePreset.RETRO_SHARP)) {
            val s = tuned.copy(isGlassEnabled = true).applyPreset(preset)
            assertEquals(5f, s.glassBlurRadius, 0f)
            assertEquals(2.2f, s.glassVibrancy, 0f)
            assertEquals(0.6f, s.glassOpacity, 0f)
            assertEquals(0.1f, s.backdropDim, 0f)
        }
    }

    @Test fun presetsAreIdempotent() {
        for (preset in StylePreset.entries) {
            val once = tuned.applyPreset(preset)
            assertEquals(preset.name, once, once.applyPreset(preset))
        }
    }

    @Test fun presetsAlwaysProduceSafeValues() {
        for (preset in StylePreset.entries) assertEquals(preset.name, tuned.applyPreset(preset), tuned.applyPreset(preset).withSafeRanges())
    }

    @Test fun switchingBackToGlassRestoresTheGlassLook() {
        val glass = CustomizationSettings.Default
        val back = glass.applyPreset(StylePreset.RETRO_SHARP).applyPreset(StylePreset.VIBRANT_GLASS)
        assertEquals(glass, back)
    }

    // ---------------------------------------------------------------- detectPreset

    @Test fun detectPresetRecognisesEveryPreset() {
        for (preset in listOf(StylePreset.VIBRANT_GLASS, StylePreset.STOCK_GOOGLE, StylePreset.AMOLED_MINIMAL, StylePreset.RETRO_SHARP)) {
            assertEquals(preset, tuned.applyPreset(preset).detectPreset())
            assertEquals(preset, CustomizationSettings.Default.copy(themeMode = ThemeMode.DARK).applyPreset(preset).detectPreset())
        }
    }

    @Test fun detectPresetSaysCustomAfterManualChanges() {
        val glass = CustomizationSettings.Default.applyPreset(StylePreset.VIBRANT_GLASS)
        assertEquals(StylePreset.CUSTOM, glass.copy(keyShape = KeyShape.CIRCLE).detectPreset())
        assertEquals(StylePreset.CUSTOM, glass.copy(glassBlurRadius = 30f).detectPreset())
        assertEquals(StylePreset.CUSTOM, glass.copy(colorPalette = ColorPalette.SUNSET).detectPreset())
        assertEquals(StylePreset.CUSTOM, glass.copy(isGlassEnabled = false).detectPreset())
        assertEquals(StylePreset.CUSTOM, glass.applyPreset(StylePreset.STOCK_GOOGLE).copy(fontChoice = FontChoice.MONOSPACE).detectPreset())
    }

    @Test fun detectPresetIgnoresThingsNoPresetControls() {
        val glass = CustomizationSettings.Default
        val withExtras = glass.copy(
            themeMode = ThemeMode.DARK, hasCustomWallpaper = true, wallpaperVersion = 9, customFontName = "X",
            customFontVersion = 3, customFontScope = CustomFontScope.EVERYWHERE, isTabularNumbers = false, isUltraLightMode = true
        )
        assertEquals(StylePreset.VIBRANT_GLASS, withExtras.detectPreset())
    }

    @Test fun defaultSettingsAreTheVibrantGlassLook() {
        assertEquals(StylePreset.VIBRANT_GLASS, CustomizationSettings.Default.detectPreset())
    }

    // ---------------------------------------------------------------- safe ranges

    @Test fun limitsAreTheDocumentedRanges() {
        assertEquals(0f..40f, GlassLimits.BLUR_RADIUS)
        assertEquals(0f..3f, GlassLimits.VIBRANCY)
        assertEquals(0f..1f, GlassLimits.OPACITY)
        assertEquals(0f..0.9f, GlassLimits.BACKDROP_DIM)
    }

    @Test fun clampHandlesEverything() {
        assertEquals(10f, GlassLimits.clamp(10f, GlassLimits.BLUR_RADIUS, 18f), 0f)
        assertEquals(40f, GlassLimits.clamp(1_000f, GlassLimits.BLUR_RADIUS, 18f), 0f)
        assertEquals(0f, GlassLimits.clamp(-1_000f, GlassLimits.BLUR_RADIUS, 18f), 0f)
        assertEquals(18f, GlassLimits.clamp(Float.NaN, GlassLimits.BLUR_RADIUS, 18f), 0f)
        assertEquals(18f, GlassLimits.clamp(Float.POSITIVE_INFINITY, GlassLimits.BLUR_RADIUS, 18f), 0f)
        assertEquals(18f, GlassLimits.clamp(Float.NEGATIVE_INFINITY, GlassLimits.BLUR_RADIUS, 18f), 0f)
        assertEquals(0f, GlassLimits.clamp(0f, GlassLimits.BLUR_RADIUS, 18f), 0f)
        assertEquals(40f, GlassLimits.clamp(40f, GlassLimits.BLUR_RADIUS, 18f), 0f)
    }

    @Test fun withSafeRangesFixesEveryField() {
        val bad = CustomizationSettings(
            glassBlurRadius = 9_999f, glassVibrancy = -4f, glassOpacity = Float.NaN, backdropDim = 5f,
            wallpaperVersion = -7, customFontVersion = Long.MIN_VALUE, customFontName = "  \u0000  "
        )
        val safe = bad.withSafeRanges()
        assertEquals(40f, safe.glassBlurRadius, 0f)
        assertEquals(0f, safe.glassVibrancy, 0f)
        assertEquals(GlassLimits.DEFAULT_OPACITY, safe.glassOpacity, 0f)
        assertEquals(0.9f, safe.backdropDim, 0f)
        assertEquals(0L, safe.wallpaperVersion)
        assertEquals(0L, safe.customFontVersion)
        assertNull(safe.customFontName)
    }

    @Test fun withSafeRangesLeavesGoodValuesAlone() {
        assertEquals(tuned, tuned.withSafeRanges())
    }

    @Test fun fontNamesAreCleaned() {
        assertEquals("Fira Code", GlassLimits.cleanFontName("  Fira Code  "))
        assertEquals("a b", GlassLimits.cleanFontName("a\nb"))
        assertNull(GlassLimits.cleanFontName(null))
        assertNull(GlassLimits.cleanFontName(""))
        assertNull(GlassLimits.cleanFontName("   "))
        assertEquals(GlassLimits.MAX_FONT_NAME_LENGTH, GlassLimits.cleanFontName("x".repeat(500))!!.length)
    }

    @Test fun hasCustomFontFollowsTheName() {
        assertFalse(CustomizationSettings().hasCustomFont)
        assertTrue(CustomizationSettings(customFontName = "Fira Code").hasCustomFont)
    }
}
