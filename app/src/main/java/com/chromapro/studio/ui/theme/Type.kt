package com.chromapro.studio.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.chromapro.studio.R

/**
 * Bundled offline IBM Plex Sans Arabic family (SIL OFL) covering both Arabic RTL and English LTR
 * with crisp geometric proportions across 400 (Regular), 500 (Medium), and 700 (Bold).
 */
val StudioFontFamily = FontFamily(
    Font(resId = R.font.ibm_plex_sans_arabic_regular, weight = FontWeight.Normal),
    Font(resId = R.font.ibm_plex_sans_arabic_medium, weight = FontWeight.Medium),
    Font(resId = R.font.ibm_plex_sans_arabic_medium, weight = FontWeight.SemiBold),
    Font(resId = R.font.ibm_plex_sans_arabic_bold, weight = FontWeight.Bold)
)

private const val TABULAR_NUMERALS = "tnum"

val StudioTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = TABULAR_NUMERALS
    ),
    labelMedium = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = TABULAR_NUMERALS
    ),
    labelSmall = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = TABULAR_NUMERALS
    )
)

/**
 * Dedicated tabular numeric text styles for timecodes, file sizes, bitrates, and savings badges.
 */
object StudioTextStyles {
    val TabularMetricLarge = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = TABULAR_NUMERALS
    )

    val TabularMetricSmall = TextStyle(
        fontFamily = StudioFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = TABULAR_NUMERALS
    )
}
