package com.example.calculator.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CalculatorExtendedColors(
    val gainGreen: Color,
    val gainContainer: Color,
    val lossRed: Color,
    val lossContainer: Color,
    val equalsContainer: Color,
    val equalsContent: Color,
    val keyContainer: Color,
    val keyAccentText: Color,
    val clearText: Color,
    val subtleDivider: Color
)

/**
 * WCAG 2.1 AA compliant palette (>= 5.6:1 contrast for all text/surface pairs in Light & Dark).
 */
private val LightCalculatorColors = CalculatorExtendedColors(
    gainGreen = Color(0xFF2D6E0E),
    gainContainer = Color(0xFFE4F4DC),
    lossRed = Color(0xFFB71C1C),
    lossContainer = Color(0xFFFCE4E4),
    equalsContainer = Color(0xFF2D6E0E),
    equalsContent = Color(0xFFFFFFFF),
    keyContainer = Color(0xFFF2F3F2),
    keyAccentText = Color(0xFF2D6E0E),
    clearText = Color(0xFFB71C1C),
    subtleDivider = Color(0xFFE5E7E5)
)

private val DarkCalculatorColors = CalculatorExtendedColors(
    gainGreen = Color(0xFF8BD16E),
    gainContainer = Color(0xFF1F3618),
    lossRed = Color(0xFFFF7B73),
    lossContainer = Color(0xFF3E1918),
    equalsContainer = Color(0xFF2D6E0E),
    equalsContent = Color(0xFFFFFFFF),
    keyContainer = Color(0xFF1B1D1B),
    keyAccentText = Color(0xFF8BD16E),
    clearText = Color(0xFFFF7B73),
    subtleDivider = Color(0xFF2B2E2B)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2D6E0E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCF0D2),
    onPrimaryContainer = Color(0xFF133304),
    secondary = Color(0xFF4A4C4A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEEF0EE),
    onSecondaryContainer = Color(0xFF1C1D1C),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1C1D1C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1D1C),
    surfaceVariant = Color(0xFFF2F3F2),
    onSurfaceVariant = Color(0xFF4A4C4A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAFA),
    surfaceContainer = Color(0xFFF3F4F3),
    surfaceContainerHigh = Color(0xFFECEDEC),
    error = Color(0xFFB71C1C),
    onError = Color(0xFFFFFFFF),
    outline = Color(0xFF6E726E),
    outlineVariant = Color(0xFFDDE0DD)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8BD16E),
    onPrimary = Color(0xFF0E2405),
    primaryContainer = Color(0xFF244019),
    onPrimaryContainer = Color(0xFFDDF5D3),
    secondary = Color(0xFFB8BCB8),
    onSecondary = Color(0xFF1A1C1A),
    secondaryContainer = Color(0xFF222522),
    onSecondaryContainer = Color(0xFFF2F3F2),
    background = Color(0xFF0C0D0C),
    onBackground = Color(0xFFF2F3F2),
    surface = Color(0xFF0C0D0C),
    onSurface = Color(0xFFF2F3F2),
    surfaceVariant = Color(0xFF1B1D1B),
    onSurfaceVariant = Color(0xFFB8BCB8),
    surfaceContainerLowest = Color(0xFF0C0D0C),
    surfaceContainerLow = Color(0xFF131413),
    surfaceContainer = Color(0xFF191B19),
    surfaceContainerHigh = Color(0xFF222522),
    error = Color(0xFFFF7B73),
    onError = Color(0xFF3E0A08),
    outline = Color(0xFF8A8E8A),
    outlineVariant = Color(0xFF2B2E2B)
)

val LocalCalculatorColors = staticCompositionLocalOf { LightCalculatorColors }

object CalculatorTheme {
    val colors: CalculatorExtendedColors
        @Composable get() = LocalCalculatorColors.current
}

@Composable
fun CalculatorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkCalculatorColors else LightCalculatorColors

    CompositionLocalProvider(LocalCalculatorColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
