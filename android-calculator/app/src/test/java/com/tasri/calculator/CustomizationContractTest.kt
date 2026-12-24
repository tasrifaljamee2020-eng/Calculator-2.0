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
                "SUNSET" to "Sunset Peach",
                "GOOGLE_INDIGO" to "Google Indigo"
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
            assertEquals(ColorPalette.GOOGLE_INDIGO, s.colorPalette)      // Phase 7: the Google Indigo look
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

    // ================================================================ Phase 7

    private val m = "\u2212"

    @Test fun phase7EnumsMatchTheSpecification() {
        assertEquals(
            listOf("NONE" to "Off", "INTERNATIONAL" to "1,000,000", "LAKH_CRORE" to "1,00,00,000", "SPACE" to "1 000 000"),
            NumberGrouping.entries.map { it.name to it.label }
        )
        assertEquals(
            listOf("DEFAULT" to "Default", "LEFT_HANDED" to "Left-Handed", "DIALER" to "Dialer 1-2-3", "CUSTOM" to "Custom"),
            KeypadPreset.entries.map { it.name to it.label }
        )
    }

    @Test fun phase7Defaults() {
        val d = CustomizationSettings.Default
        assertEquals(NumberGrouping.NONE, d.numberGrouping)
        assertEquals(KeypadPreset.DEFAULT, d.keypadPreset)
        assertEquals(KeypadLayout.DEFAULT_ORDER, d.customKeyOrder)
        assertEquals(1.0f, d.keypadHeightScale, 0f)
        assertFalse(d.isIncognito)
    }

    @Test fun googleIndigoColors() {
        assertEquals(0xFF0E0C24L, GoogleIndigoColors.DARK_BACKGROUND)
        assertEquals(0xFFF2F6FFL, GoogleIndigoColors.LIGHT_BACKGROUND)
        for (c in listOf(
            GoogleIndigoColors.DARK_BACKGROUND, GoogleIndigoColors.DARK_KEY_SURFACE, GoogleIndigoColors.PERIWINKLE_AC,
            GoogleIndigoColors.PINK_EQUALS, GoogleIndigoColors.LIGHT_BACKGROUND, GoogleIndigoColors.LIGHT_KEY_SURFACE,
            GoogleIndigoColors.INDIGO
        )) assertEquals("opaque: ${c.toString(16)}", 0xFFL, c ushr 24)
    }

    @Test fun googleIndigoWorksInLightAndDark() {
        val s = CustomizationSettings(colorPalette = ColorPalette.GOOGLE_INDIGO)
        assertFalse(ColorPalette.GOOGLE_INDIGO.forcesDark)
        assertFalse(s.isPitchBlack)
        assertTrue(s.copy(themeMode = ThemeMode.DARK).isDark(false))
        assertFalse(s.copy(themeMode = ThemeMode.LIGHT).isDark(true))
    }

    @Test fun stockGoogleIsTheGoogleIndigoCircleLook() {
        val s = CustomizationSettings.Default.applyPreset(StylePreset.STOCK_GOOGLE)
        assertEquals(ColorPalette.GOOGLE_INDIGO, s.colorPalette)
        assertEquals(KeyShape.CIRCLE, s.keyShape)
        assertFalse(s.isGlassEnabled)
        assertEquals(FontChoice.GEOMETRIC, s.fontChoice)
        assertEquals(StylePreset.STOCK_GOOGLE, s.detectPreset())
        // The old DYNAMIC look is no longer "stock Google".
        assertEquals(StylePreset.CUSTOM, s.copy(colorPalette = ColorPalette.DYNAMIC).detectPreset())
    }

    @Test fun otherPresetsDoNotTouchPhase7Settings() {
        val custom = CustomizationSettings(
            numberGrouping = NumberGrouping.LAKH_CRORE, keypadPreset = KeypadPreset.DIALER,
            keypadHeightScale = 0.9f, isIncognito = true
        )
        for (preset in StylePreset.entries) {
            val s = custom.applyPreset(preset)
            assertEquals(NumberGrouping.LAKH_CRORE, s.numberGrouping)
            assertEquals(KeypadPreset.DIALER, s.keypadPreset)
            assertEquals(0.9f, s.keypadHeightScale, 0f)
            assertTrue(s.isIncognito)
        }
    }

    // ---------------------------------------------------------------- keypad layouts

    @Test fun defaultKeyOrderIsTheTwentyStandardKeys() {
        assertEquals(
            listOf("AC", "()", "%", "\u00F7", "7", "8", "9", "\u00D7", "4", "5", "6", m, "1", "2", "3", "+", "0", ".", "BKSP", "="),
            KeypadLayout.DEFAULT_ORDER
        )
        assertEquals(KeypadLayout.COLUMNS * KeypadLayout.ROWS, KeypadLayout.DEFAULT_ORDER.size)
        assertEquals(20, KeypadLayout.DEFAULT_ORDER.toSet().size)
    }

    @Test fun everyPresetOrderIsAValidPermutation() {
        for (order in listOf(KeypadLayout.DEFAULT_ORDER, KeypadLayout.LEFT_HANDED_ORDER, KeypadLayout.DIALER_ORDER)) {
            assertTrue(KeypadLayout.isValidOrder(order))
            assertTrue("AC" in order && "=" in order)
        }
        for (preset in KeypadPreset.entries) {
            val order = CustomizationSettings(keypadPreset = preset).resolvedKeyOrder()
            assertTrue(preset.name, KeypadLayout.isValidOrder(order))
        }
    }

    @Test fun leftHandedMirrorsEveryRow() {
        val rows = KeypadLayout.DEFAULT_ORDER.chunked(4)
        assertEquals(rows.flatMap { it.reversed() }, KeypadLayout.LEFT_HANDED_ORDER)
        assertEquals(listOf("=", "BKSP", ".", "0"), KeypadLayout.LEFT_HANDED_ORDER.takeLast(4))
        assertEquals(listOf("\u00F7", "%", "()", "AC"), KeypadLayout.LEFT_HANDED_ORDER.take(4))
    }

    @Test fun dialerPutsOneTwoThreeOnTop() {
        assertEquals(listOf("1", "2", "3", "\u00D7"), KeypadLayout.DIALER_ORDER.slice(4..7))
        assertEquals(listOf("7", "8", "9", "+"), KeypadLayout.DIALER_ORDER.slice(12..15))
        assertEquals(KeypadLayout.DEFAULT_ORDER.take(4), KeypadLayout.DIALER_ORDER.take(4))
        assertEquals(KeypadLayout.DEFAULT_ORDER.takeLast(4), KeypadLayout.DIALER_ORDER.takeLast(4))
    }

    @Test fun resolvedKeyOrderFollowsThePreset() {
        val custom = KeypadLayout.DEFAULT_ORDER.reversed()
        val s = CustomizationSettings(customKeyOrder = custom)
        assertEquals(KeypadLayout.DEFAULT_ORDER, s.copy(keypadPreset = KeypadPreset.DEFAULT).resolvedKeyOrder())
        assertEquals(KeypadLayout.LEFT_HANDED_ORDER, s.copy(keypadPreset = KeypadPreset.LEFT_HANDED).resolvedKeyOrder())
        assertEquals(KeypadLayout.DIALER_ORDER, s.copy(keypadPreset = KeypadPreset.DIALER).resolvedKeyOrder())
        assertEquals(custom, s.copy(keypadPreset = KeypadPreset.CUSTOM).resolvedKeyOrder())
    }

    @Test fun brokenCustomOrdersAreRepairedNeverRejected() {
        val ids = KeypadLayout.DEFAULT_ORDER
        val broken = listOf(
            emptyList(),
            ids.take(19),
            ids + "EXTRA",
            ids.map { "7" },
            ids.map { it.lowercase() },
            List(20) { "AC" },
            listOf("x", "y", "z"),
            ids.drop(1) + "AC" + "AC",
            ids.map { if (it == "=") "AC" else it },          // "=" replaced by a duplicate "AC"
            List(500) { "BKSP" }
        )
        for (order in broken) {
            val fixed = CustomizationSettings(keypadPreset = KeypadPreset.CUSTOM, customKeyOrder = order).resolvedKeyOrder()
            assertTrue("$order -> $fixed", KeypadLayout.isValidOrder(fixed))
            assertTrue("AC kept in $fixed", "AC" in fixed)
            assertTrue("= kept in $fixed", "=" in fixed)
        }
    }

    @Test fun repairKeepsEveryGoodSlotInPlace() {
        val damaged = KeypadLayout.DEFAULT_ORDER.toMutableList()
        damaged[5] = "BOGUS"                 // was "8"
        damaged[10] = "7"                    // was "6", now a duplicate of the "7" in slot 4
        val fixed = KeypadLayout.sanitize(damaged)
        assertTrue(KeypadLayout.isValidOrder(fixed))
        for (i in damaged.indices) if (i != 5 && i != 10) assertEquals("slot $i", damaged[i], fixed[i])
        assertEquals(setOf("8", "6"), setOf(fixed[5], fixed[10]))        // the two missing keys filled the two holes
        assertEquals(listOf("6", "8").sorted(), listOf(fixed[5], fixed[10]).sorted())
    }

    @Test fun validOrdersAreReturnedUnchanged() {
        val shuffled = KeypadLayout.DEFAULT_ORDER.shuffled(java.util.Random(3))
        assertEquals(shuffled, KeypadLayout.sanitize(shuffled))
        assertEquals(KeypadLayout.DEFAULT_ORDER, KeypadLayout.sanitize(null))
    }

    @Test fun sanitizeAlwaysYieldsAPermutation() {
        val random = java.util.Random(99)
        val pool = KeypadLayout.DEFAULT_ORDER + listOf("", "x", "ac", "AC ", "\u0000", "BKSP", "=", "=")
        repeat(3_000) {
            val order = List(random.nextInt(60)) { pool[random.nextInt(pool.size)] }
            val fixed = KeypadLayout.sanitize(order)
            assertTrue("$order -> $fixed", KeypadLayout.isValidOrder(fixed))
            assertEquals(KeypadLayout.sanitize(fixed), fixed)               // idempotent
        }
    }

    // ---------------------------------------------------------------- swapKeys

    @Test fun swapKeysSwapsAndSwitchesToCustom() {
        val s = CustomizationSettings.Default.swapKeys("7", "9")
        assertEquals(KeypadPreset.CUSTOM, s.keypadPreset)
        val order = s.resolvedKeyOrder()
        assertEquals("9", order[4])
        assertEquals("7", order[6])
        assertEquals("8", order[5])
        assertTrue(KeypadLayout.isValidOrder(order))
        assertEquals(order, s.customKeyOrder)
    }

    @Test fun swapKeysStartsFromTheLayoutOnScreen() {
        val s = CustomizationSettings(keypadPreset = KeypadPreset.DIALER).swapKeys("1", "0")
        val expected = KeypadLayout.DIALER_ORDER.toMutableList().also { it[it.indexOf("1")] = "0"; it[it.lastIndexOf("0")] = "1" }
        assertEquals(KeypadPreset.CUSTOM, s.keypadPreset)
        assertEquals(expected, s.resolvedKeyOrder())
    }

    @Test fun swapKeysIgnoresNonsense() {
        val base = CustomizationSettings.Default
        assertEquals(base, base.swapKeys("7", "7"))
        assertEquals(base, base.swapKeys("7", "nope"))
        assertEquals(base, base.swapKeys("", "7"))
        assertEquals(base, base.swapKeys("ac", "7"))
    }

    @Test fun anyTwoKeysIncludingACAndEqualsCanBeSwapped() {
        val s = CustomizationSettings.Default.swapKeys("AC", "=")
        val order = s.resolvedKeyOrder()
        assertEquals("=", order.first())
        assertEquals("AC", order.last())
        assertTrue(KeypadLayout.isValidOrder(order))
    }

    @Test fun swappingTwiceRestoresTheLayout() {
        val once = CustomizationSettings.Default.swapKeys("4", "+")
        val twice = once.swapKeys("4", "+")
        assertEquals(KeypadLayout.DEFAULT_ORDER, twice.resolvedKeyOrder())
    }

    @Test fun manyRandomSwapsAlwaysKeepAValidPermutation() {
        val random = java.util.Random(5)
        var s = CustomizationSettings.Default
        repeat(1_000) {
            val a = KeypadLayout.DEFAULT_ORDER[random.nextInt(20)]
            val b = KeypadLayout.DEFAULT_ORDER[random.nextInt(20)]
            s = s.swapKeys(a, b)
            assertTrue(KeypadLayout.isValidOrder(s.resolvedKeyOrder()))
        }
        assertEquals(s, s.withSafeRanges())
    }

    @Test fun keyIdHelper() {
        assertTrue(KeypadLayout.isKeyId("AC"))
        assertTrue(KeypadLayout.isKeyId("\u2212"))
        assertFalse(KeypadLayout.isKeyId("-"))                       // the id is the typographic minus
        assertFalse(KeypadLayout.isKeyId(""))
    }

    // ---------------------------------------------------------------- safe ranges (Phase 7)

    @Test fun keypadHeightScaleLimits() {
        assertEquals(0.78f..1.05f, KeypadLimits.HEIGHT_SCALE)
        fun fixed(v: Float) = CustomizationSettings(keypadHeightScale = v).withSafeRanges().keypadHeightScale
        assertEquals(0.78f, fixed(0.1f), 0f)
        assertEquals(1.05f, fixed(5f), 0f)
        assertEquals(0.9f, fixed(0.9f), 0f)
        assertEquals(1.0f, fixed(Float.NaN), 0f)
        assertEquals(1.0f, fixed(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0.78f, fixed(0.78f), 0f)
        assertEquals(1.05f, fixed(1.05f), 0f)
    }

    @Test fun withSafeRangesRepairsTheCustomOrder() {
        val s = CustomizationSettings(customKeyOrder = listOf("junk")).withSafeRanges()
        assertTrue(KeypadLayout.isValidOrder(s.customKeyOrder))
    }
}
