package com.tasri.calculator

import com.tasri.calculator.data.BackupDecodeResult
import com.tasri.calculator.data.SettingsBackupCodec
import com.tasri.calculator.engine.WeekendPreset
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleModeAndBackupTest {

    private val newKeys = setOf(
        CustomizationCodec.KEY_SIMPLE_MODE,
        CustomizationCodec.KEY_PRIVACY_SHIELD,
        CustomizationCodec.KEY_BIOMETRIC_LOCK,
        CustomizationCodec.KEY_SOFT_KEYBOARD,
        CustomizationCodec.KEY_WEEKEND_PRESET,
        CustomizationCodec.KEY_CUSTOM_WEEKEND_DAYS
    )

    private fun roundTrip(settings: CustomizationSettings): CustomizationSettings {
        val map = CustomizationCodec.encode(settings)
        return CustomizationCodec.decode { map[it] }
    }

    private fun withAllNewFields(base: CustomizationSettings) = base.copy(
        isSimpleMode = true,
        isPrivacyShieldEnabled = true,
        isBiometricLockEnabled = true,
        isSoftKeyboardEnabled = true,
        weekendPreset = WeekendPreset.CUSTOM,
        customWeekendDays = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)
    )

    @Test
    fun simpleModeDefaultsOffAndPersists() {
        assertFalse(CustomizationSettings().isSimpleMode)
        assertTrue(roundTrip(CustomizationSettings(isSimpleMode = true)).isSimpleMode)
        assertFalse(roundTrip(CustomizationSettings(isSimpleMode = false)).isSimpleMode)
    }

    @Test
    fun togglingSimpleModeKeepsOtherPreferences() {
        val base = CustomizationSettings(
            themeMode = ThemeMode.DARK,
            colorPalette = ColorPalette.MINT,
            keyShape = KeyShape.CIRCLE,
            fontChoice = FontChoice.MONOSPACE,
            isGlassEnabled = false,
            stylePreset = StylePreset.CUSTOM,
            keypadPreset = KeypadPreset.CUSTOM,
            customKeyOrder = KeypadLayout.LEFT_HANDED_ORDER,
            weekendPreset = WeekendPreset.SAT_SUN
        )
        val on = roundTrip(base.copy(isSimpleMode = true))

        assertEquals(base.themeMode, on.themeMode)
        assertEquals(base.colorPalette, on.colorPalette)
        assertEquals(base.keyShape, on.keyShape)
        assertEquals(base.fontChoice, on.fontChoice)
        assertEquals(base.isGlassEnabled, on.isGlassEnabled)
        assertEquals(base.customKeyOrder, on.customKeyOrder)
        assertEquals(base.weekendPreset, on.weekendPreset)
        assertEquals(base, roundTrip(on.copy(isSimpleMode = false)))
    }

    @Test
    fun presetsIgnorePhase10Fields() {
        for (preset in StylePreset.entries.filter { it != StylePreset.CUSTOM }) {
            val plain = CustomizationSettings().applyPreset(preset)
            val flagged = withAllNewFields(plain)
            assertEquals(preset, plain.detectPreset())
            assertEquals(preset, flagged.detectPreset())
            assertEquals(flagged, flagged.applyPreset(preset))
        }
    }

    @Test
    fun newFieldsRoundTrip() {
        val settings = withAllNewFields(CustomizationSettings())
        assertEquals(settings, roundTrip(settings))
        for (preset in WeekendPreset.entries) {
            assertEquals(preset, roundTrip(settings.copy(weekendPreset = preset)).weekendPreset)
        }
    }

    @Test
    fun unknownValuesAreIgnored() {
        val map = mapOf(
            CustomizationCodec.KEY_SIMPLE_MODE to "yes",
            CustomizationCodec.KEY_WEEKEND_PRESET to "BIWEEKLY",
            CustomizationCodec.KEY_CUSTOM_WEEKEND_DAYS to "MONDAY,FUNDAY,,friday"
        )
        val decoded = CustomizationCodec.decode { map[it] }
        assertFalse(decoded.isSimpleMode)
        assertEquals(WeekendPreset.FRI_SAT, decoded.weekendPreset)
        assertEquals(setOf(DayOfWeek.MONDAY), decoded.customWeekendDays)

        val wholeWeek = CustomizationSettings(customWeekendDays = DayOfWeek.entries.toSet())
        assertTrue(roundTrip(wholeWeek).customWeekendDays.isEmpty())
    }

    @Test
    fun version090MapDecodesWithDefaults() {
        val saved = withAllNewFields(CustomizationSettings(keyShape = KeyShape.CIRCLE, isIncognito = true))
        val old = CustomizationCodec.encode(saved).filterKeys { it !in newKeys }
        val decoded = CustomizationCodec.decode { old[it] }

        assertEquals(KeyShape.CIRCLE, decoded.keyShape)
        assertTrue(decoded.isIncognito)
        assertFalse(decoded.isSimpleMode)
        assertFalse(decoded.isPrivacyShieldEnabled)
        assertFalse(decoded.isBiometricLockEnabled)
        assertFalse(decoded.isSoftKeyboardEnabled)
        assertEquals(WeekendPreset.FRI_SAT, decoded.weekendPreset)
        assertTrue(decoded.customWeekendDays.isEmpty())
    }

    @Test
    fun restoreClearsSettingsForMissingFiles() {
        val saved = CustomizationSettings(
            hasCustomWallpaper = true,
            wallpaperVersion = 7L,
            customFontName = "My Font",
            customFontVersion = 9L
        )
        val values = CustomizationCodec.encode(saved)

        val missing = SettingsBackupCodec.fromValues(values) as BackupDecodeResult.Success
        assertFalse(missing.settings.hasCustomWallpaper)
        assertFalse(missing.settings.hasCustomFont)

        val present = SettingsBackupCodec.fromValues(values, true, true) as BackupDecodeResult.Success
        assertEquals(saved, present.settings)
    }

    @Test
    fun restoreRejectsUnrelatedValues() {
        val result = SettingsBackupCodec.fromValues(mapOf("something_else" to "1"))
        assertTrue(result is BackupDecodeResult.Error)
    }
}
