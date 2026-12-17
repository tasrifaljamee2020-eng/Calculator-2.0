package com.tasri.calculator.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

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

private val CalculatorDarkColorScheme = darkColorScheme(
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
    background = Color(0xFF0E0C24),
    onBackground = Color(0xFFECEBFF),
    surface = Color(0xFF0E0C24),
    onSurface = Color(0xFFECEBFF),
    surfaceVariant = Color(0xFF282457),
    onSurfaceVariant = Color(0xFFAFAED4),
    surfaceContainerLowest = Color(0xFF0A081C),
    surfaceContainerLow = Color(0xFF171434),
    surfaceContainer = Color(0xFF1B183E),
    surfaceContainerHigh = Color(0xFF1F1B4A),
    surfaceContainerHighest = Color(0xFF2B265F),
    outline = Color(0xFF5B568E),
    outlineVariant = Color(0xFF322D63),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val CalculatorLightColorScheme = lightColorScheme(
    primary = Color(0xFF4353C8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE0FF),
    onPrimaryContainer = Color(0xFF0A145A),
    secondary = Color(0xFF555392),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E0FF),
    onSecondaryContainer = Color(0xFF18164D),
    tertiary = Color(0xFF963B79),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8EE),
    onTertiaryContainer = Color(0xFF3B002B),
    background = Color(0xFFF9F8FF),
    onBackground = Color(0xFF1A192D),
    surface = Color(0xFFF9F8FF),
    onSurface = Color(0xFF1A192D),
    surfaceVariant = Color(0xFFE6E4F5),
    onSurfaceVariant = Color(0xFF54526E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F0FC),
    surfaceContainer = Color(0xFFECEAF8),
    surfaceContainerHigh = Color(0xFFE5E3F4),
    surfaceContainerHighest = Color(0xFFDCD9EE),
    outline = Color(0xFF7B7898),
    outlineVariant = Color(0xFFCBC8DE),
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
    clearContainer = tertiaryContainer,
    clearContent = onTertiaryContainer,
    equalsContainer = primaryContainer,
    equalsContent = onPrimaryContainer,
    previewText = tertiary,
    cursorColor = primary,
    dividerHandle = outlineVariant
)

private val LocalCalculatorColors = staticCompositionLocalOf {
    CalculatorDarkColorScheme.toCalculatorColors()
}

val MaterialTheme.calculatorColors: CalculatorColors
    @Composable
    @ReadOnlyComposable
    get() = LocalCalculatorColors.current

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalculatorTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> CalculatorDarkColorScheme
        else -> CalculatorLightColorScheme
    }

    val calculatorColors = colorScheme.toCalculatorColors()

    CompositionLocalProvider(LocalCalculatorColors provides calculatorColors) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = Typography(),
            content = content
        )
    }
}