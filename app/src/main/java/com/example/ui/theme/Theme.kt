package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AppTheme

val LocalWolfyPalette = staticCompositionLocalOf { WolfyPalettes.EmeraldOled }

private fun buildColorScheme(palette: WolfyPalette): ColorScheme {
    val onAccent = if (palette.isLight) Color.White else palette.background
    return if (palette.isLight) {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = onAccent,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.cyanAccent,
            onSecondary = onAccent,
            secondaryContainer = palette.cyanContainer,
            onSecondaryContainer = palette.inkPrimary,
            tertiary = palette.amberWarning,
            onTertiary = onAccent,
            tertiaryContainer = palette.amberContainer,
            onTertiaryContainer = palette.inkPrimary,
            background = palette.background,
            onBackground = palette.inkPrimary,
            surface = palette.surface,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.surfaceContainerHigh,
            onSurfaceVariant = palette.inkSecondary,
            surfaceContainerLowest = palette.surface,
            surfaceContainerLow = palette.surfaceContainerLow,
            surfaceContainer = palette.surfaceContainer,
            surfaceContainerHigh = palette.surfaceContainerHigh,
            surfaceContainerHighest = palette.surfaceContainerHighest,
            outline = palette.borderStrong,
            outlineVariant = palette.borderHairline,
            error = palette.errorRed,
            onError = Color.White,
            errorContainer = palette.errorContainer,
            onErrorContainer = palette.inkPrimary
        )
    } else {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = onAccent,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.cyanAccent,
            onSecondary = onAccent,
            secondaryContainer = palette.cyanContainer,
            onSecondaryContainer = palette.inkPrimary,
            tertiary = palette.amberWarning,
            onTertiary = onAccent,
            tertiaryContainer = palette.amberContainer,
            onTertiaryContainer = palette.inkPrimary,
            background = palette.background,
            onBackground = palette.inkPrimary,
            surface = palette.surface,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.surfaceContainerHigh,
            onSurfaceVariant = palette.inkSecondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surfaceContainerLow,
            surfaceContainer = palette.surfaceContainer,
            surfaceContainerHigh = palette.surfaceContainerHigh,
            surfaceContainerHighest = palette.surfaceContainerHighest,
            outline = palette.borderStrong,
            outlineVariant = palette.borderHairline,
            error = palette.errorRed,
            onError = palette.inkPrimary,
            errorContainer = palette.errorContainer,
            onErrorContainer = palette.inkPrimary
        )
    }
}

val WolfyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun WolfyTheme(
    appTheme: AppTheme = AppTheme.EMERALD_OLED,
    content: @Composable () -> Unit
) {
    val palette = WolfyPalettes.forTheme(appTheme)
    CompositionLocalProvider(LocalWolfyPalette provides palette) {
        MaterialTheme(
            colorScheme = buildColorScheme(palette),
            typography = WolfyTypography,
            shapes = WolfyShapes,
            content = content
        )
    }
}
