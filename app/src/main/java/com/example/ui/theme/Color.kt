package com.example.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.data.AppTheme

data class WolfyPalette(
    val theme: AppTheme,
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val primary: Color,
    val primaryBright: Color,
    val primaryDeep: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val cyanAccent: Color,
    val cyanContainer: Color,
    val amberWarning: Color,
    val amberContainer: Color,
    val incognitoAccent: Color,
    val incognitoContainer: Color,
    val errorRed: Color,
    val errorContainer: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val borderHairline: Color,
    val borderStrong: Color
)

object WolfyPalettes {
    val EmeraldOled = WolfyPalette(
        theme = AppTheme.EMERALD_OLED,
        isLight = false,
        background = Color(0xFF0B0F14),
        surface = Color(0xFF0E141B),
        surfaceContainerLow = Color(0xFF111821),
        surfaceContainer = Color(0xFF151E29),
        surfaceContainerHigh = Color(0xFF1B2634),
        surfaceContainerHighest = Color(0xFF233041),
        primary = Color(0xFF10B981),
        primaryBright = Color(0xFF34D399),
        primaryDeep = Color(0xFF059669),
        primaryContainer = Color(0xFF063729),
        onPrimaryContainer = Color(0xFFA7F3D0),
        cyanAccent = Color(0xFF22D3EE),
        cyanContainer = Color(0xFF0B3540),
        amberWarning = Color(0xFFF59E0B),
        amberContainer = Color(0xFF3B2806),
        incognitoAccent = Color(0xFFA78BFA),
        incognitoContainer = Color(0xFF261C42),
        errorRed = Color(0xFFEF4444),
        errorContainer = Color(0xFF3B1214),
        inkPrimary = Color(0xFFF1F5F9),
        inkSecondary = Color(0xFF94A3B8),
        inkTertiary = Color(0xFF64748B),
        borderHairline = Color(0xFF1E2B3A),
        borderStrong = Color(0xFF2E4054)
    )

    val MidnightBlue = WolfyPalette(
        theme = AppTheme.MIDNIGHT_BLUE,
        isLight = false,
        background = Color(0xFF070D18),
        surface = Color(0xFF0A1220),
        surfaceContainerLow = Color(0xFF0E1729),
        surfaceContainer = Color(0xFF121E35),
        surfaceContainerHigh = Color(0xFF182844),
        surfaceContainerHighest = Color(0xFF203354),
        primary = Color(0xFF38BDF8),
        primaryBright = Color(0xFF7DD3FC),
        primaryDeep = Color(0xFF0284C7),
        primaryContainer = Color(0xFF0C2E4A),
        onPrimaryContainer = Color(0xFFBAE6FD),
        cyanAccent = Color(0xFF2DD4BF),
        cyanContainer = Color(0xFF0D3338),
        amberWarning = Color(0xFFFBBF24),
        amberContainer = Color(0xFF3B2B08),
        incognitoAccent = Color(0xFFC084FC),
        incognitoContainer = Color(0xFF291A44),
        errorRed = Color(0xFFF87171),
        errorContainer = Color(0xFF3B151B),
        inkPrimary = Color(0xFFF0F6FC),
        inkSecondary = Color(0xFF93A8C4),
        inkTertiary = Color(0xFF647996),
        borderHairline = Color(0xFF1B2B45),
        borderStrong = Color(0xFF2A4166)
    )

    val AmethystDark = WolfyPalette(
        theme = AppTheme.AMETHYST_DARK,
        isLight = false,
        background = Color(0xFF0D0A14),
        surface = Color(0xFF120E1C),
        surfaceContainerLow = Color(0xFF171224),
        surfaceContainer = Color(0xFF1D172E),
        surfaceContainerHigh = Color(0xFF251E3B),
        surfaceContainerHighest = Color(0xFF2F264A),
        primary = Color(0xFFA855F7),
        primaryBright = Color(0xFFC084FC),
        primaryDeep = Color(0xFF9333EA),
        primaryContainer = Color(0xFF2E164A),
        onPrimaryContainer = Color(0xFFE9D5FF),
        cyanAccent = Color(0xFF38BDF8),
        cyanContainer = Color(0xFF102E47),
        amberWarning = Color(0xFFFBBF24),
        amberContainer = Color(0xFF3C2908),
        incognitoAccent = Color(0xFFF472B6),
        incognitoContainer = Color(0xFF3F1630),
        errorRed = Color(0xFFFB7185),
        errorContainer = Color(0xFF3E1420),
        inkPrimary = Color(0xFFF5F3FF),
        inkSecondary = Color(0xFFA8A0BE),
        inkTertiary = Color(0xFF746B8C),
        borderHairline = Color(0xFF2A2142),
        borderStrong = Color(0xFF3D3161)
    )

    val SunsetAmber = WolfyPalette(
        theme = AppTheme.SUNSET_AMBER,
        isLight = false,
        background = Color(0xFF120C0A),
        surface = Color(0xFF17100D),
        surfaceContainerLow = Color(0xFF1D1410),
        surfaceContainer = Color(0xFF241914),
        surfaceContainerHigh = Color(0xFF2E201A),
        surfaceContainerHighest = Color(0xFF3A2921),
        primary = Color(0xFFF97316),
        primaryBright = Color(0xFFFB923C),
        primaryDeep = Color(0xFFEA580C),
        primaryContainer = Color(0xFF421C09),
        onPrimaryContainer = Color(0xFFFED7AA),
        cyanAccent = Color(0xFF2DD4BF),
        cyanContainer = Color(0xFF0E3330),
        amberWarning = Color(0xFFFACC15),
        amberContainer = Color(0xFF3B3006),
        incognitoAccent = Color(0xFFC084FC),
        incognitoContainer = Color(0xFF2D1B3B),
        errorRed = Color(0xFFEF4444),
        errorContainer = Color(0xFF3D1313),
        inkPrimary = Color(0xFFFAF3EE),
        inkSecondary = Color(0xFFB5A196),
        inkTertiary = Color(0xFF826F65),
        borderHairline = Color(0xFF33241D),
        borderStrong = Color(0xFF4B362B)
    )

    val RoseQuartz = WolfyPalette(
        theme = AppTheme.ROSE_QUARTZ,
        isLight = false,
        background = Color(0xFF120B10),
        surface = Color(0xFF170F15),
        surfaceContainerLow = Color(0xFF1E131B),
        surfaceContainer = Color(0xFF251822),
        surfaceContainerHigh = Color(0xFF2F1F2B),
        surfaceContainerHighest = Color(0xFF3B2836),
        primary = Color(0xFFF43F5E),
        primaryBright = Color(0xFFFB7185),
        primaryDeep = Color(0xFFE11D48),
        primaryContainer = Color(0xFF431122),
        onPrimaryContainer = Color(0xFFFECDD3),
        cyanAccent = Color(0xFF38BDF8),
        cyanContainer = Color(0xFF102E46),
        amberWarning = Color(0xFFFBBF24),
        amberContainer = Color(0xFF3B2A09),
        incognitoAccent = Color(0xFFC084FC),
        incognitoContainer = Color(0xFF2B1A40),
        errorRed = Color(0xFFEF4444),
        errorContainer = Color(0xFF3D1214),
        inkPrimary = Color(0xFFFFF1F5),
        inkSecondary = Color(0xFFB89CA9),
        inkTertiary = Color(0xFF876B78),
        borderHairline = Color(0xFF352230),
        borderStrong = Color(0xFF4E3347)
    )

    val Daylight = WolfyPalette(
        theme = AppTheme.DAYLIGHT,
        isLight = true,
        background = Color(0xFFF4F7FA),
        surface = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF8FAFC),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFEEF2F6),
        surfaceContainerHighest = Color(0xFFE2E8F0),
        primary = Color(0xFF0D9488),
        primaryBright = Color(0xFF0F766E),
        primaryDeep = Color(0xFF115E59),
        primaryContainer = Color(0xFFCCFBF1),
        onPrimaryContainer = Color(0xFF115E59),
        cyanAccent = Color(0xFF0284C7),
        cyanContainer = Color(0xFFE0F2FE),
        amberWarning = Color(0xFFD97706),
        amberContainer = Color(0xFFFEF3C7),
        incognitoAccent = Color(0xFF7C3AED),
        incognitoContainer = Color(0xFFEDE9FE),
        errorRed = Color(0xFFDC2626),
        errorContainer = Color(0xFFFEE2E2),
        inkPrimary = Color(0xFF0F172A),
        inkSecondary = Color(0xFF475569),
        inkTertiary = Color(0xFF64748B),
        borderHairline = Color(0xFFDCE3EC),
        borderStrong = Color(0xFFCBD5E1)
    )

    val CloudBlue = WolfyPalette(
        theme = AppTheme.CLOUD_BLUE,
        isLight = true,
        background = Color(0xFFF4F8FD),
        surface = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F6FC),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFE6F0FA),
        surfaceContainerHighest = Color(0xFFD8E6F5),
        primary = Color(0xFF0284C7),
        primaryBright = Color(0xFF0369A1),
        primaryDeep = Color(0xFF075985),
        primaryContainer = Color(0xFFE0F2FE),
        onPrimaryContainer = Color(0xFF075985),
        cyanAccent = Color(0xFF0891B2),
        cyanContainer = Color(0xFFCFFAFE),
        amberWarning = Color(0xFFD97706),
        amberContainer = Color(0xFFFEF3C7),
        incognitoAccent = Color(0xFF7C3AED),
        incognitoContainer = Color(0xFFEDE9FE),
        errorRed = Color(0xFFDC2626),
        errorContainer = Color(0xFFFEE2E2),
        inkPrimary = Color(0xFF0F172A),
        inkSecondary = Color(0xFF475569),
        inkTertiary = Color(0xFF64748B),
        borderHairline = Color(0xFFD6E4F2),
        borderStrong = Color(0xFFBCD4EB)
    )

    val PeachCream = WolfyPalette(
        theme = AppTheme.PEACH_CREAM,
        isLight = true,
        background = Color(0xFFFFF8F2),
        surface = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFEF3EA),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFDEDE0),
        surfaceContainerHighest = Color(0xFFF9E0CD),
        primary = Color(0xFFEA580C),
        primaryBright = Color(0xFFC2410C),
        primaryDeep = Color(0xFF9A3412),
        primaryContainer = Color(0xFFFFEDD5),
        onPrimaryContainer = Color(0xFF9A3412),
        cyanAccent = Color(0xFF0284C7),
        cyanContainer = Color(0xFFE0F2FE),
        amberWarning = Color(0xFFB45309),
        amberContainer = Color(0xFFFEF3C7),
        incognitoAccent = Color(0xFF7C3AED),
        incognitoContainer = Color(0xFFEDE9FE),
        errorRed = Color(0xFFDC2626),
        errorContainer = Color(0xFFFEE2E2),
        inkPrimary = Color(0xFF1C1917),
        inkSecondary = Color(0xFF57534E),
        inkTertiary = Color(0xFF78716C),
        borderHairline = Color(0xFFF2DFD1),
        borderStrong = Color(0xFFE6C8B2)
    )

    val LavenderMist = WolfyPalette(
        theme = AppTheme.LAVENDER_MIST,
        isLight = true,
        background = Color(0xFFF7F4FC),
        surface = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3EEFA),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFECE4F7),
        surfaceContainerHighest = Color(0xFFE1D5F2),
        primary = Color(0xFF7C3AED),
        primaryBright = Color(0xFF6D28D9),
        primaryDeep = Color(0xFF5B21B6),
        primaryContainer = Color(0xFFEDE9FE),
        onPrimaryContainer = Color(0xFF5B21B6),
        cyanAccent = Color(0xFF0284C7),
        cyanContainer = Color(0xFFE0F2FE),
        amberWarning = Color(0xFFD97706),
        amberContainer = Color(0xFFFEF3C7),
        incognitoAccent = Color(0xFF9333EA),
        incognitoContainer = Color(0xFFF3E8FF),
        errorRed = Color(0xFFDC2626),
        errorContainer = Color(0xFFFEE2E2),
        inkPrimary = Color(0xFF1E1B2E),
        inkSecondary = Color(0xFF524B6B),
        inkTertiary = Color(0xFF71698A),
        borderHairline = Color(0xFFE2D9F0),
        borderStrong = Color(0xFFCCBFE3)
    )

    val RoseBlossom = WolfyPalette(
        theme = AppTheme.ROSE_BLOSSOM,
        isLight = true,
        background = Color(0xFFFFF5F7),
        surface = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFDF0F3),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFAE6EB),
        surfaceContainerHighest = Color(0xFFF4D5DE),
        primary = Color(0xFFE11D48),
        primaryBright = Color(0xFFBE123C),
        primaryDeep = Color(0xFF9F1239),
        primaryContainer = Color(0xFFFFE4E6),
        onPrimaryContainer = Color(0xFF9F1239),
        cyanAccent = Color(0xFF0284C7),
        cyanContainer = Color(0xFFE0F2FE),
        amberWarning = Color(0xFFD97706),
        amberContainer = Color(0xFFFEF3C7),
        incognitoAccent = Color(0xFF7C3AED),
        incognitoContainer = Color(0xFFEDE9FE),
        errorRed = Color(0xFFDC2626),
        errorContainer = Color(0xFFFEE2E2),
        inkPrimary = Color(0xFF23131A),
        inkSecondary = Color(0xFF634552),
        inkTertiary = Color(0xFF836070),
        borderHairline = Color(0xFFF2D6DE),
        borderStrong = Color(0xFFE5B8C6)
    )

    val CrimsonOled = WolfyPalette(
        theme = AppTheme.CRIMSON_OLED,
        isLight = false,
        background = Color(0xFF0A0607),
        surface = Color(0xFF10090B),
        surfaceContainerLow = Color(0xFF160D10),
        surfaceContainer = Color(0xFF1D1215),
        surfaceContainerHigh = Color(0xFF27181C),
        surfaceContainerHighest = Color(0xFF321F24),
        primary = Color(0xFFF43F5E),
        primaryBright = Color(0xFFFB7185),
        primaryDeep = Color(0xFFE11D48),
        primaryContainer = Color(0xFF4C0F1C),
        onPrimaryContainer = Color(0xFFFECDD3),
        cyanAccent = Color(0xFF38BDF8),
        cyanContainer = Color(0xFF0C2D42),
        amberWarning = Color(0xFFF59E0B),
        amberContainer = Color(0xFF3B2806),
        incognitoAccent = Color(0xFFC084FC),
        incognitoContainer = Color(0xFF2E1645),
        errorRed = Color(0xFFEF4444),
        errorContainer = Color(0xFF3B1214),
        inkPrimary = Color(0xFFF8FAFC),
        inkSecondary = Color(0xFFCBD5E1),
        inkTertiary = Color(0xFF94A3B8),
        borderHairline = Color(0xFF311F24),
        borderStrong = Color(0xFF472D34)
    )

    val CyberLime = WolfyPalette(
        theme = AppTheme.CYBER_LIME,
        isLight = false,
        background = Color(0xFF050806),
        surface = Color(0xFF090E0A),
        surfaceContainerLow = Color(0xFF0D140F),
        surfaceContainer = Color(0xFF121C14),
        surfaceContainerHigh = Color(0xFF19261C),
        surfaceContainerHighest = Color(0xFF213125),
        primary = Color(0xFF84CC16),
        primaryBright = Color(0xFFA3E635),
        primaryDeep = Color(0xFF65A30D),
        primaryContainer = Color(0xFF1F3308),
        onPrimaryContainer = Color(0xFFD9F99D),
        cyanAccent = Color(0xFF2DD4BF),
        cyanContainer = Color(0xFF0B3530),
        amberWarning = Color(0xFFFACC15),
        amberContainer = Color(0xFF362E06),
        incognitoAccent = Color(0xFFA78BFA),
        incognitoContainer = Color(0xFF261C42),
        errorRed = Color(0xFFEF4444),
        errorContainer = Color(0xFF3B1214),
        inkPrimary = Color(0xFFF8FAFC),
        inkSecondary = Color(0xFFCBD5E1),
        inkTertiary = Color(0xFF94A3B8),
        borderHairline = Color(0xFF1E2D21),
        borderStrong = Color(0xFF2D4331)
    )

    val RoyalGold = WolfyPalette(
        theme = AppTheme.ROYAL_GOLD,
        isLight = false,
        background = Color(0xFF0B0A08),
        surface = Color(0xFF110F0B),
        surfaceContainerLow = Color(0xFF17140E),
        surfaceContainer = Color(0xFF1F1B13),
        surfaceContainerHigh = Color(0xFF292419),
        surfaceContainerHighest = Color(0xFF352E20),
        primary = Color(0xFFEAB308),
        primaryBright = Color(0xFFFACC15),
        primaryDeep = Color(0xFFCA8A04),
        primaryContainer = Color(0xFF3A2D07),
        onPrimaryContainer = Color(0xFFFEF08A),
        cyanAccent = Color(0xFF38BDF8),
        cyanContainer = Color(0xFF0C2D42),
        amberWarning = Color(0xFFF97316),
        amberContainer = Color(0xFF3C1C0A),
        incognitoAccent = Color(0xFFA78BFA),
        incognitoContainer = Color(0xFF261C42),
        errorRed = Color(0xFFEF4444),
        errorContainer = Color(0xFF3B1214),
        inkPrimary = Color(0xFFFAF8F5),
        inkSecondary = Color(0xFFD6CFC2),
        inkTertiary = Color(0xFFA89F91),
        borderHairline = Color(0xFF302A1E),
        borderStrong = Color(0xFF473E2C)
    )

    val ArcticSlate = WolfyPalette(
        theme = AppTheme.ARCTIC_SLATE,
        isLight = false,
        background = Color(0xFF0A0F14),
        surface = Color(0xFF0F161E),
        surfaceContainerLow = Color(0xFF131C26),
        surfaceContainer = Color(0xFF182431),
        surfaceContainerHigh = Color(0xFF1F2E3E),
        surfaceContainerHighest = Color(0xFF283A4E),
        primary = Color(0xFF06B6D4),
        primaryBright = Color(0xFF22D3EE),
        primaryDeep = Color(0xFF0891B2),
        primaryContainer = Color(0xFF083344),
        onPrimaryContainer = Color(0xFFCFFAFE),
        cyanAccent = Color(0xFF60A5FA),
        cyanContainer = Color(0xFF102A4A),
        amberWarning = Color(0xFFF59E0B),
        amberContainer = Color(0xFF3B2806),
        incognitoAccent = Color(0xFFA78BFA),
        incognitoContainer = Color(0xFF261C42),
        errorRed = Color(0xFFEF4444),
        errorContainer = Color(0xFF3B1214),
        inkPrimary = Color(0xFFF8FAFC),
        inkSecondary = Color(0xFFCBD5E1),
        inkTertiary = Color(0xFF94A3B8),
        borderHairline = Color(0xFF223142),
        borderStrong = Color(0xFF334860)
    )

    fun forTheme(theme: AppTheme): WolfyPalette = when (theme) {
        AppTheme.EMERALD_OLED -> EmeraldOled
        AppTheme.MIDNIGHT_BLUE -> MidnightBlue
        AppTheme.AMETHYST_DARK -> AmethystDark
        AppTheme.SUNSET_AMBER -> SunsetAmber
        AppTheme.ROSE_QUARTZ -> RoseQuartz
        AppTheme.CRIMSON_OLED -> CrimsonOled
        AppTheme.CYBER_LIME -> CyberLime
        AppTheme.ROYAL_GOLD -> RoyalGold
        AppTheme.ARCTIC_SLATE -> ArcticSlate
        AppTheme.DAYLIGHT -> Daylight
        AppTheme.CLOUD_BLUE -> CloudBlue
        AppTheme.PEACH_CREAM -> PeachCream
        AppTheme.LAVENDER_MIST -> LavenderMist
        AppTheme.ROSE_BLOSSOM -> RoseBlossom
    }
}

private var activePaletteState by mutableStateOf(WolfyPalettes.EmeraldOled)

fun applyWolfyThemePalette(theme: AppTheme) {
    val next = WolfyPalettes.forTheme(theme)
    if (activePaletteState.theme != next.theme) {
        activePaletteState = next
    }
}

fun currentWolfyPalette(): WolfyPalette = activePaletteState

// Live snapshot-backed palette tokens so every screen, sheet, and dialog recomposes instantly on theme change.
val OledBackground: Color get() = activePaletteState.background
val OledSurface: Color get() = activePaletteState.surface
val OledSurfaceContainerLow: Color get() = activePaletteState.surfaceContainerLow
val OledSurfaceContainer: Color get() = activePaletteState.surfaceContainer
val OledSurfaceContainerHigh: Color get() = activePaletteState.surfaceContainerHigh
val OledSurfaceContainerHighest: Color get() = activePaletteState.surfaceContainerHighest

val EmeraldPrimary: Color get() = activePaletteState.primary
val EmeraldBright: Color get() = activePaletteState.primaryBright
val EmeraldDeep: Color get() = activePaletteState.primaryDeep
val EmeraldContainer: Color get() = activePaletteState.primaryContainer
val EmeraldOnContainer: Color get() = activePaletteState.onPrimaryContainer

val CyanAccent: Color get() = activePaletteState.cyanAccent
val CyanContainer: Color get() = activePaletteState.cyanContainer

val AmberWarning: Color get() = activePaletteState.amberWarning
val AmberContainer: Color get() = activePaletteState.amberContainer

val IncognitoAccent: Color get() = activePaletteState.incognitoAccent
val IncognitoContainer: Color get() = activePaletteState.incognitoContainer

val ErrorRed: Color get() = activePaletteState.errorRed
val ErrorContainer: Color get() = activePaletteState.errorContainer

val InkPrimary: Color get() = activePaletteState.inkPrimary
val InkSecondary: Color get() = activePaletteState.inkSecondary
val InkTertiary: Color get() = activePaletteState.inkTertiary
val BorderHairline: Color get() = activePaletteState.borderHairline
val BorderStrong: Color get() = activePaletteState.borderStrong
