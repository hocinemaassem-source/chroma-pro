package com.chromapro.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class StudioSurfaceTokens(
    val canvas: Color = StudioColors.ObsidianDeep,
    val card: Color = StudioColors.CardSurface,
    val elevated: Color = StudioColors.ElevatedSurface,
    val border: Color = StudioColors.BorderSubtle,
    val borderWidth: Dp = 1.dp,
    val accent: Color = StudioColors.ElectricCyan,
    val accentContainer: Color = StudioColors.ElectricCyanContainer,
    val success: Color = StudioColors.SuccessGreen,
    val warning: Color = StudioColors.WarningAmber,
    val destructive: Color = StudioColors.DestructiveRed,
    val textPrimary: Color = StudioColors.TextPrimary,
    val textSecondary: Color = StudioColors.TextSecondary,
    val textMuted: Color = StudioColors.TextMuted
)

val LocalStudioTokens = staticCompositionLocalOf { StudioSurfaceTokens() }

private fun buildStudioDarkColorScheme(useOledBlack: Boolean) = darkColorScheme(
    primary = StudioColors.ElectricCyan,
    onPrimary = StudioColors.OnElectricCyan,
    primaryContainer = StudioColors.ElectricCyanContainer,
    onPrimaryContainer = StudioColors.OnElectricCyanContainer,
    secondary = StudioColors.WarningAmber,
    onSecondary = Color(0xFF2B1800),
    secondaryContainer = StudioColors.WarningAmberContainer,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = StudioColors.SuccessGreen,
    onTertiary = Color(0xFF04210F),
    tertiaryContainer = StudioColors.SuccessGreenContainer,
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = if (useOledBlack) StudioColors.OledBlack else StudioColors.ObsidianDeep,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.CardSurface,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.ElevatedSurface,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.BorderSubtle,
    outlineVariant = StudioColors.BorderSubtle,
    error = StudioColors.DestructiveRed,
    onError = Color(0xFF2C0609),
    errorContainer = StudioColors.DestructiveRedContainer,
    onErrorContainer = Color(0xFFFECACA)
)

@Composable
fun ChromaProTheme(
    useOledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = StudioSurfaceTokens(
        canvas = if (useOledBlack) StudioColors.OledBlack else StudioColors.ObsidianDeep
    )
    CompositionLocalProvider(LocalStudioTokens provides tokens) {
        MaterialTheme(
            colorScheme = buildStudioDarkColorScheme(useOledBlack),
            typography = StudioTypography,
            content = content
        )
    }
}
