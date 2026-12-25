package com.chromapro.studio.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * H Converter Pro Dark Media Studio — 60-30-10 Color Token System.
 *
 * - 60% Deep Canvas: ObsidianDeep (#090E17) + optional OledBlack (#000000)
 * - 30% Elevated Surfaces: CardSurface (#121A28) & ElevatedSurface (#1A2436) with 1dp BorderSubtle (#233044)
 * - 10% Primary Accent: ElectricCyan (#00D8FF) reserved for primary CTAs, active tabs, and focus states
 * - Semantic Tokens: SuccessGreen (#22C55E), WarningAmber (#F59E0B), DestructiveRed (#EF4444)
 * - WCAG AA Contrast Verified on #090E17 and #121A28 (>= 4.5:1 body, >= 3:1 headings/controls)
 */
object StudioColors {
    // 60% Deep Canvas
    val ObsidianDeep = Color(0xFF090E17)
    val OledBlack = Color(0xFF000000)

    // 30% Elevated Surfaces & Crisp 1dp Borders (no heavy drop shadows)
    val CardSurface = Color(0xFF121A28)
    val ElevatedSurface = Color(0xFF1A2436)
    val BorderSubtle = Color(0xFF233044)
    val BorderFocus = Color(0xFF2F4461)

    // 10% Primary Accent (CTAs, active tabs, focus states only)
    val ElectricCyan = Color(0xFF00D8FF)
    val ElectricCyanContainer = Color(0xFF0A3244)
    val OnElectricCyan = Color(0xFF04131B)
    val OnElectricCyanContainer = Color(0xFFB5F4FF)

    // Semantic Colors
    val SuccessGreen = Color(0xFF22C55E)
    val SuccessGreenContainer = Color(0xFF0D2E1D)
    val WarningAmber = Color(0xFFF59E0B)
    val WarningAmberContainer = Color(0xFF3A280A)
    val DestructiveRed = Color(0xFFEF4444)
    val DestructiveRedContainer = Color(0xFF3A1419)

    // WCAG AA Text Hierarchy (all >= 4.5:1 on both #090E17 and #121A28)
    val TextPrimary = Color(0xFFF4F7FB)     // ~16.8:1 on #090E17, ~14.7:1 on #121A28
    val TextSecondary = Color(0xFFA3B2C7)   // ~8.7:1 on #090E17, ~7.6:1 on #121A28
    val TextMuted = Color(0xFF8192A8)       // ~5.9:1 on #090E17, ~5.1:1 on #121A28
}

/**
 * Backward-compatible color facade so existing inner screens inherit the
 * 60-30-10 Obsidian Deep + Electric Cyan Pro Studio palette seamlessly.
 */
object ChromaColors {
    val Obsidian: Color = StudioColors.ObsidianDeep
    val OledBlack: Color = StudioColors.OledBlack
    val SurfaceDark: Color = StudioColors.CardSurface
    val SurfaceCard: Color = StudioColors.CardSurface
    val SurfaceElevated: Color = StudioColors.ElevatedSurface
    val BorderSubtle: Color = StudioColors.BorderSubtle

    val CyanAccent: Color = StudioColors.ElectricCyan
    val CyanMuted: Color = StudioColors.ElectricCyanContainer
    val AmberAccent: Color = StudioColors.WarningAmber
    val AmberMuted: Color = StudioColors.WarningAmberContainer
    val RoseAccent: Color = StudioColors.DestructiveRed
    val EmeraldAccent: Color = StudioColors.SuccessGreen

    val TextPrimary: Color = StudioColors.TextPrimary
    val TextSecondary: Color = StudioColors.TextSecondary
    val TextMuted: Color = StudioColors.TextMuted
}
