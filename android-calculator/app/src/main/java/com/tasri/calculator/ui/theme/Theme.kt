package com.tasri.calculator.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.tasri.calculator.ColorPalette
import com.tasri.calculator.CustomFontScope
import com.tasri.calculator.CustomizationSettings
import com.tasri.calculator.FontChoice
import com.tasri.calculator.GoogleIndigoColors
import com.tasri.calculator.media.CustomFontManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class CalculatorColors(
    val displayBackground: Color,
    val historyBackground: Color,
    val digitContainer: Color,
    val digitContent: Color,
    val operatorContainer: Color,
    val operatorContent: Color,
    val scientificContainer: Color,
    val scientificContent: Color,
    val clearContainer: Color,
    val clearContent: Color,
    val equalsContainer: Color,
    val equalsContent: Color,
    val previewText: Color,
    val cursorColor: Color,
    val dividerHandle: Color
)

@Immutable
data class CalculatorTextConfig(
    val displayFontFamily: FontFamily,
    val displayFontWeight: FontWeight,
    val displayLetterSpacing: TextUnit,
    val digitFontFamily: FontFamily,
    val keyFontFamily: FontFamily,
    val numberFeatureSettings: String
)

// Exact Google Calculator 1:1 Midnight Indigo Dark & Clean Light schemes
private val GoogleIndigoDarkScheme = darkColorScheme(
    primary = Color(0xFF95A0FF),
    onPrimary = Color(0xFF0C1242),
    primaryContainer = Color(0xFF95A0FF),
    onPrimaryContainer = Color(0xFF0C1242),
    secondary = Color(0xFFC2C1FF),
    onSecondary = Color(0xFF1E1959),
    secondaryContainer = Color(0xFF38327D),
    onSecondaryContainer = Color(0xFFECEBFF),
    tertiary = Color(0xFFFFB0E4),
    onTertiary = Color(0xFF3D002D),
    tertiaryContainer = Color(0xFFFFB0E4),
    onTertiaryContainer = Color(0xFF3D002D),
    background = Color(GoogleIndigoColors.DARK_BACKGROUND),
    onBackground = Color(0xFFECEBFF),
    surface = Color(GoogleIndigoColors.DARK_BACKGROUND),
    onSurface = Color(0xFFECEBFF),
    surfaceVariant = Color(0xFF282457),
    onSurfaceVariant = Color(0xFFAFAED4),
    surfaceContainerLowest = Color(0xFF0A081C),
    surfaceContainerLow = Color(0xFF171434),
    surfaceContainer = Color(GoogleIndigoColors.DARK_KEY_SURFACE),
    surfaceContainerHigh = Color(GoogleIndigoColors.DARK_KEY_SURFACE),
    surfaceContainerHighest = Color(0xFF2B265F),
    outline = Color(0xFF5B568E),
    outlineVariant = Color(0xFF322D63),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val GoogleIndigoLightScheme = lightColorScheme(
    primary = Color(GoogleIndigoColors.INDIGO),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC8CEFF),
    onPrimaryContainer = Color(0xFF0B114D),
    secondary = Color(0xFF50528E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9DFF8),
    onSecondaryContainer = Color(0xFF191A4F),
    tertiary = Color(0xFFAA316F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8EC),
    onTertiaryContainer = Color(0xFF3D0023),
    background = Color(GoogleIndigoColors.LIGHT_BACKGROUND),
    onBackground = Color(0xFF181930),
    surface = Color(GoogleIndigoColors.LIGHT_BACKGROUND),
    onSurface = Color(0xFF181930),
    surfaceVariant = Color(0xFFE3E7F7),
    onSurfaceVariant = Color(0xFF51536F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEBEEFC),
    surfaceContainer = Color(GoogleIndigoColors.LIGHT_KEY_SURFACE),
    surfaceContainerHigh = Color(GoogleIndigoColors.LIGHT_KEY_SURFACE),
    surfaceContainerHighest = Color(0xFFD8DDF3),
    outline = Color(0xFF777A9B),
    outlineVariant = Color(0xFFC6CBE1),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

private val AmoledBlackScheme = darkColorScheme(
    primary = Color(0xFF8C9EFF),
    onPrimary = Color(0xFF070F38),
    primaryContainer = Color(0xFF8C9EFF),
    onPrimaryContainer = Color(0xFF070F38),
    secondary = Color(0xFFB5B9FF),
    onSecondary = Color(0xFF151842),
    secondaryContainer = Color(0xFF232534),
    onSecondaryContainer = Color(0xFFE6E8FF),
    tertiary = Color(0xFFFF9CE0),
    onTertiary = Color(0xFF3B0029),
    tertiaryContainer = Color(0xFFFF9CE0),
    onTertiaryContainer = Color(0xFF3B0029),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF4F4FA),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF4F4FA),
    surfaceVariant = Color(0xFF1C1C24),
    onSurfaceVariant = Color(0xFFA8A8BA),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF09090D),
    surfaceContainer = Color(0xFF111117),
    surfaceContainerHigh = Color(0xFF17171F),
    surfaceContainerHighest = Color(0xFF22222D),
    outline = Color(0xFF4C4C5E),
    outlineVariant = Color(0xFF2A2A36),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val SlateDarkScheme = darkColorScheme(
    primary = Color(0xFF88C0D0),
    onPrimary = Color(0xFF1B2B34),
    primaryContainer = Color(0xFF88C0D0),
    onPrimaryContainer = Color(0xFF1B2B34),
    secondary = Color(0xFF81A1C1),
    onSecondary = Color(0xFF1D2733),
    secondaryContainer = Color(0xFF434C5E),
    onSecondaryContainer = Color(0xFFECEFF4),
    tertiary = Color(0xFFB48EAD),
    onTertiary = Color(0xFF2E1E2B),
    tertiaryContainer = Color(0xFFB48EAD),
    onTertiaryContainer = Color(0xFF2A1827),
    background = Color(0xFF2E3440),
    onBackground = Color(0xFFECEFF4),
    surface = Color(0xFF2E3440),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF434C5E),
    onSurfaceVariant = Color(0xFFD8DEE9),
    surfaceContainerLowest = Color(0xFF252A34),
    surfaceContainerLow = Color(0xFF343B49),
    surfaceContainer = Color(0xFF3B4252),
    surfaceContainerHigh = Color(0xFF3B4252),
    surfaceContainerHighest = Color(0xFF4C566A),
    outline = Color(0xFF6D7890),
    outlineVariant = Color(0xFF4C566A),
    error = Color(0xFFBF616A),
    onError = Color(0xFFFFFFFF)
)

private val SlateLightScheme = lightColorScheme(
    primary = Color(0xFF5E81AC),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD0E3F0),
    onPrimaryContainer = Color(0xFF1D2D3E),
    secondary = Color(0xFF4C566A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8DEE9),
    onSecondaryContainer = Color(0xFF2E3440),
    tertiary = Color(0xFF9E6B95),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEBD9E8),
    onTertiaryContainer = Color(0xFF361B31),
    background = Color(0xFFECEFF4),
    onBackground = Color(0xFF2E3440),
    surface = Color(0xFFECEFF4),
    onSurface = Color(0xFF2E3440),
    surfaceVariant = Color(0xFFD8DEE9),
    onSurfaceVariant = Color(0xFF4C566A),
    surfaceContainerLowest = Color(0xFFF6F8FA),
    surfaceContainerLow = Color(0xFFE5E9F0),
    surfaceContainer = Color(0xFFE2E6EE),
    surfaceContainerHigh = Color(0xFFDCE1EB),
    surfaceContainerHighest = Color(0xFFD2D8E4),
    outline = Color(0xFF7B8599),
    outlineVariant = Color(0xFFC2C9D6),
    error = Color(0xFFBF616A),
    onError = Color(0xFFFFFFFF)
)

private val CyberpunkDarkScheme = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF002730),
    primaryContainer = Color(0xFF00E5FF),
    onPrimaryContainer = Color(0xFF002730),
    secondary = Color(0xFFC48BFF),
    onSecondary = Color(0xFF290B4D),
    secondaryContainer = Color(0xFF3A1C70),
    onSecondaryContainer = Color(0xFFF0E4FF),
    tertiary = Color(0xFFFF49B8),
    onTertiary = Color(0xFF3D0024),
    tertiaryContainer = Color(0xFFFF49B8),
    onTertiaryContainer = Color(0xFF3D0024),
    background = Color(0xFF0D061A),
    onBackground = Color(0xFFF3EBFF),
    surface = Color(0xFF0D061A),
    onSurface = Color(0xFFF3EBFF),
    surfaceVariant = Color(0xFF28164A),
    onSurfaceVariant = Color(0xFFC7B6E8),
    surfaceContainerLowest = Color(0xFF080412),
    surfaceContainerLow = Color(0xFF150C29),
    surfaceContainer = Color(0xFF1C1036),
    surfaceContainerHigh = Color(0xFF211440),
    surfaceContainerHighest = Color(0xFF2F1D57),
    outline = Color(0xFF6B4AA8),
    outlineVariant = Color(0xFF3E276B),
    error = Color(0xFFFF5E7E),
    onError = Color(0xFF3F0010)
)

private val CyberpunkLightScheme = lightColorScheme(
    primary = Color(0xFF007E99),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBDF4FF),
    onPrimaryContainer = Color(0xFF002833),
    secondary = Color(0xFF6A2CD8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9DAFF),
    onSecondaryContainer = Color(0xFF26065C),
    tertiary = Color(0xFFC41483),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD6EC),
    onTertiaryContainer = Color(0xFF3E0024),
    background = Color(0xFFF8F3FF),
    onBackground = Color(0xFF1E1133),
    surface = Color(0xFFF8F3FF),
    onSurface = Color(0xFF1E1133),
    surfaceVariant = Color(0xFFEAE0FA),
    onSurfaceVariant = Color(0xFF534073),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2EAFF),
    surfaceContainer = Color(0xFFECE2FC),
    surfaceContainerHigh = Color(0xFFE4D8F8),
    surfaceContainerHighest = Color(0xFFD9CAF2),
    outline = Color(0xFF7D69A3),
    outlineVariant = Color(0xFFD0C2E8),
    error = Color(0xFFBA1A3B),
    onError = Color(0xFFFFFFFF)
)

private val MintDarkScheme = darkColorScheme(
    primary = Color(0xFF83E5B7),
    onPrimary = Color(0xFF062C1C),
    primaryContainer = Color(0xFF83E5B7),
    onPrimaryContainer = Color(0xFF062C1C),
    secondary = Color(0xFFAAD9BF),
    onSecondary = Color(0xFF112C1E),
    secondaryContainer = Color(0xFF274535),
    onSecondaryContainer = Color(0xFFE2F7EA),
    tertiary = Color(0xFFF6C296),
    onTertiary = Color(0xFF3D2106),
    tertiaryContainer = Color(0xFFF6C296),
    onTertiaryContainer = Color(0xFF3D2106),
    background = Color(0xFF0D1712),
    onBackground = Color(0xFFE6F4EC),
    surface = Color(0xFF0D1712),
    onSurface = Color(0xFFE6F4EC),
    surfaceVariant = Color(0xFF20362A),
    onSurfaceVariant = Color(0xFFA8C4B4),
    surfaceContainerLowest = Color(0xFF08100C),
    surfaceContainerLow = Color(0xFF13211A),
    surfaceContainer = Color(0xFF17271F),
    surfaceContainerHigh = Color(0xFF1B2E24),
    surfaceContainerHighest = Color(0xFF243B2F),
    outline = Color(0xFF4F6F5E),
    outlineVariant = Color(0xFF2B4236),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val MintLightScheme = lightColorScheme(
    primary = Color(0xFF1F7A53),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC3F2DA),
    onPrimaryContainer = Color(0xFF072B1B),
    secondary = Color(0xFF3D6652),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6EDE0),
    onSecondaryContainer = Color(0xFF132C1E),
    tertiary = Color(0xFF9C5B2C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC4),
    onTertiaryContainer = Color(0xFF371A05),
    background = Color(0xFFF3FAF6),
    onBackground = Color(0xFF112119),
    surface = Color(0xFFF3FAF6),
    onSurface = Color(0xFF112119),
    surfaceVariant = Color(0xFFDCEBE2),
    onSurfaceVariant = Color(0xFF465E51),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECF5EF),
    surfaceContainer = Color(0xFFE5F0E9),
    surfaceContainerHigh = Color(0xFFDDEAE2),
    surfaceContainerHighest = Color(0xFFD2E2D8),
    outline = Color(0xFF6F877A),
    outlineVariant = Color(0xFFC1D4C8),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

private val SunsetDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB594),
    onPrimary = Color(0xFF421706),
    primaryContainer = Color(0xFFFFB594),
    onPrimaryContainer = Color(0xFF421706),
    secondary = Color(0xFFF0B7C5),
    onSecondary = Color(0xFF3B1520),
    secondaryContainer = Color(0xFF4F2B36),
    onSecondaryContainer = Color(0xFFFFE8ED),
    tertiary = Color(0xFFFFD178),
    onTertiary = Color(0xFF382400),
    tertiaryContainer = Color(0xFFFFD178),
    onTertiaryContainer = Color(0xFF382400),
    background = Color(0xFF1A0F14),
    onBackground = Color(0xFFFBECEF),
    surface = Color(0xFF1A0F14),
    onSurface = Color(0xFFFBECEF),
    surfaceVariant = Color(0xFF38212A),
    onSurfaceVariant = Color(0xFFD5B7C0),
    surfaceContainerLowest = Color(0xFF120A0E),
    surfaceContainerLow = Color(0xFF23151B),
    surfaceContainer = Color(0xFF291920),
    surfaceContainerHigh = Color(0xFF2F1D25),
    surfaceContainerHighest = Color(0xFF3D2730),
    outline = Color(0xFF7B5A66),
    outlineVariant = Color(0xFF4A2E38),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val SunsetLightScheme = lightColorScheme(
    primary = Color(0xFFB34E29),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBCC),
    onPrimaryContainer = Color(0xFF3E1404),
    secondary = Color(0xFF8C485C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFCDCE4),
    onSecondaryContainer = Color(0xFF38121E),
    tertiary = Color(0xFF8F6200),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE2AA),
    onTertiaryContainer = Color(0xFF2E1E00),
    background = Color(0xFFFFF8F6),
    onBackground = Color(0xFF2A161B),
    surface = Color(0xFFFFF8F6),
    onSurface = Color(0xFF2A161B),
    surfaceVariant = Color(0xFFF5E2E5),
    onSurfaceVariant = Color(0xFF684B52),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFDF1EE),
    surfaceContainer = Color(0xFFF9EAE6),
    surfaceContainerHigh = Color(0xFFF4E2DD),
    surfaceContainerHighest = Color(0xFFECD7D2),
    outline = Color(0xFF8F7077),
    outlineVariant = Color(0xFFE0C8CD),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

private fun ColorScheme.toCalculatorColors(): CalculatorColors = CalculatorColors(
    displayBackground = surface,
    historyBackground = surfaceContainerLow,
    digitContainer = surfaceContainerHigh,
    digitContent = onSurface,
    operatorContainer = secondaryContainer,
    operatorContent = onSecondaryContainer,
    scientificContainer = secondaryContainer,
    scientificContent = onSecondaryContainer,
    clearContainer = primaryContainer,
    clearContent = onPrimaryContainer,
    equalsContainer = tertiaryContainer,
    equalsContent = onTertiaryContainer,
    previewText = tertiary,
    cursorColor = primary,
    dividerHandle = outlineVariant
)

private fun textConfigFor(
    fontChoice: FontChoice,
    isTabularNumbers: Boolean,
    customFontFamily: FontFamily? = null,
    customFontScope: CustomFontScope = CustomFontScope.DISPLAY_AND_DIGITS
): CalculatorTextConfig {
    val features = if (isTabularNumbers) "tnum" else "pnum"
    val base = when (fontChoice) {
        FontChoice.GEOMETRIC -> CalculatorTextConfig(
            displayFontFamily = FontFamily.SansSerif,
            displayFontWeight = FontWeight.Normal,
            displayLetterSpacing = (-0.5).sp,
            digitFontFamily = FontFamily.SansSerif,
            keyFontFamily = FontFamily.SansSerif,
            numberFeatureSettings = features
        )
        FontChoice.CLEAN -> CalculatorTextConfig(
            displayFontFamily = FontFamily.Default,
            displayFontWeight = FontWeight.Light,
            displayLetterSpacing = 0.sp,
            digitFontFamily = FontFamily.Default,
            keyFontFamily = FontFamily.Default,
            numberFeatureSettings = features
        )
        FontChoice.MONOSPACE -> CalculatorTextConfig(
            displayFontFamily = FontFamily.Monospace,
            displayFontWeight = FontWeight.Normal,
            displayLetterSpacing = (-0.5).sp,
            digitFontFamily = FontFamily.Monospace,
            keyFontFamily = FontFamily.Monospace,
            numberFeatureSettings = features
        )
        FontChoice.RETRO_LCD -> CalculatorTextConfig(
            displayFontFamily = FontFamily.Monospace,
            displayFontWeight = FontWeight.SemiBold,
            displayLetterSpacing = 1.4.sp,
            digitFontFamily = FontFamily.Monospace,
            keyFontFamily = FontFamily.Monospace,
            numberFeatureSettings = features
        )
    }

    if (customFontFamily == null) return base

    return when (customFontScope) {
        CustomFontScope.DISPLAY_ONLY -> base.copy(
            displayFontFamily = customFontFamily,
            displayFontWeight = FontWeight.Normal,
            displayLetterSpacing = 0.sp
        )
        CustomFontScope.DISPLAY_AND_DIGITS -> base.copy(
            displayFontFamily = customFontFamily,
            displayFontWeight = FontWeight.Normal,
            displayLetterSpacing = 0.sp,
            digitFontFamily = customFontFamily
        )
        CustomFontScope.EVERYWHERE -> base.copy(
            displayFontFamily = customFontFamily,
            displayFontWeight = FontWeight.Normal,
            displayLetterSpacing = 0.sp,
            digitFontFamily = customFontFamily,
            keyFontFamily = customFontFamily
        )
    }
}

private fun buildTypography(config: CalculatorTextConfig): Typography {
    val base = Typography()
    fun TextStyle.applyKeyFont(): TextStyle = copy(
        fontFamily = config.keyFontFamily,
        fontFeatureSettings = config.numberFeatureSettings
    )
    return base.copy(
        displayLarge = base.displayLarge.applyKeyFont(),
        displayMedium = base.displayMedium.applyKeyFont(),
        displaySmall = base.displaySmall.applyKeyFont(),
        headlineLarge = base.headlineLarge.applyKeyFont(),
        headlineMedium = base.headlineMedium.applyKeyFont(),
        headlineSmall = base.headlineSmall.applyKeyFont(),
        titleLarge = base.titleLarge.applyKeyFont(),
        titleMedium = base.titleMedium.applyKeyFont(),
        titleSmall = base.titleSmall.applyKeyFont(),
        bodyLarge = base.bodyLarge.applyKeyFont(),
        bodyMedium = base.bodyMedium.applyKeyFont(),
        bodySmall = base.bodySmall.applyKeyFont(),
        labelLarge = base.labelLarge.applyKeyFont(),
        labelMedium = base.labelMedium.applyKeyFont(),
        labelSmall = base.labelSmall.applyKeyFont()
    )
}

private val LocalCalculatorColors = staticCompositionLocalOf {
    GoogleIndigoDarkScheme.toCalculatorColors()
}

private val LocalCalculatorTextConfig = staticCompositionLocalOf {
    textConfigFor(FontChoice.GEOMETRIC, isTabularNumbers = true)
}

val MaterialTheme.calculatorColors: CalculatorColors
    @Composable
    @ReadOnlyComposable
    get() = LocalCalculatorColors.current

val MaterialTheme.calculatorTextConfig: CalculatorTextConfig
    @Composable
    @ReadOnlyComposable
    get() = LocalCalculatorTextConfig.current

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalculatorTheme(
    settings: CustomizationSettings,
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val colorScheme = remember(settings.colorPalette, darkTheme, context) {
        when (settings.colorPalette) {
            ColorPalette.DYNAMIC -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                } else {
                    if (darkTheme) GoogleIndigoDarkScheme else GoogleIndigoLightScheme
                }
            }
            ColorPalette.GOOGLE_INDIGO -> if (darkTheme) GoogleIndigoDarkScheme else GoogleIndigoLightScheme
            ColorPalette.AMOLED_BLACK -> AmoledBlackScheme
            ColorPalette.SLATE -> if (darkTheme) SlateDarkScheme else SlateLightScheme
            ColorPalette.CYBERPUNK -> if (darkTheme) CyberpunkDarkScheme else CyberpunkLightScheme
            ColorPalette.MINT -> if (darkTheme) MintDarkScheme else MintLightScheme
            ColorPalette.SUNSET -> if (darkTheme) SunsetDarkScheme else SunsetLightScheme
        }
    }

    val customFontFamily by produceState<FontFamily?>(
        initialValue = null,
        key1 = settings.customFontName,
        key2 = settings.customFontVersion,
        key3 = context
    ) {
        value = if (settings.hasCustomFont) {
            withContext(Dispatchers.IO) {
                CustomFontManager.loadCustomTypeface(context)?.let { FontFamily(it) }
            }
        } else {
            null
        }
    }

    val calculatorColors = remember(colorScheme) {
        colorScheme.toCalculatorColors()
    }
    val textConfig = remember(
        settings.fontChoice,
        settings.isTabularNumbers,
        customFontFamily,
        settings.customFontScope
    ) {
        textConfigFor(
            fontChoice = settings.fontChoice,
            isTabularNumbers = settings.isTabularNumbers,
            customFontFamily = customFontFamily,
            customFontScope = settings.customFontScope
        )
    }
    val typography = remember(textConfig) {
        buildTypography(textConfig)
    }

    CompositionLocalProvider(
        LocalCalculatorColors provides calculatorColors,
        LocalCalculatorTextConfig provides textConfig
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = typography,
            content = content
        )
    }
}
