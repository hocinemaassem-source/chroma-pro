package com.chromapro.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ChromaColors {
    val Obsidian = Color(0xFF0A0C12)
    val SurfaceDark = Color(0xFF121622)
    val SurfaceElevated = Color(0xFF1B2133)
    val SurfaceCard = Color(0xFF161B29)
    val BorderSubtle = Color(0xFF283149)

    val CyanAccent = Color(0xFF00E5FF)
    val CyanMuted = Color(0xFF004F59)
    val AmberAccent = Color(0xFFFFAB40)
    val AmberMuted = Color(0xFF4A3210)
    val RoseAccent = Color(0xFFFF5277)
    val EmeraldAccent = Color(0xFF2CE5A7)

    val TextPrimary = Color(0xFFF3F6FC)
    val TextSecondary = Color(0xFF9BA6C0)
    val TextMuted = Color(0xFF6B7591)
}

private val ChromaDarkColorScheme = darkColorScheme(
    primary = ChromaColors.CyanAccent,
    onPrimary = Color(0xFF001F24),
    primaryContainer = ChromaColors.CyanMuted,
    onPrimaryContainer = Color(0xFF9AF3FF),
    secondary = ChromaColors.AmberAccent,
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = ChromaColors.AmberMuted,
    onSecondaryContainer = Color(0xFFFFDDB3),
    tertiary = ChromaColors.EmeraldAccent,
    onTertiary = Color(0xFF002116),
    background = ChromaColors.Obsidian,
    onBackground = ChromaColors.TextPrimary,
    surface = ChromaColors.SurfaceDark,
    onSurface = ChromaColors.TextPrimary,
    surfaceVariant = ChromaColors.SurfaceElevated,
    onSurfaceVariant = ChromaColors.TextSecondary,
    outline = ChromaColors.BorderSubtle,
    error = ChromaColors.RoseAccent,
    onError = Color(0xFF33000E)
)

private val ChromaTypography = Typography(
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = 0.4.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    )
)

@Composable
fun ChromaProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChromaDarkColorScheme,
        typography = ChromaTypography,
        content = content
    )
}
