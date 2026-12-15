package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.ThemePreferences

object OrbitTheme {
    val colors: OrbitExtendedColors
        @Composable get() = LocalOrbitColors.current
}

@Composable
fun MyApplicationTheme(
    accentColor: Color = TelemetryCyanDark,
    secondaryColor: Color? = null,
    accentThemeId: String? = null,
    appearanceMode: String = ThemePreferences.APPEARANCE_SYSTEM,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val resolvedDark = when (appearanceMode) {
        ThemePreferences.APPEARANCE_LIGHT -> false
        ThemePreferences.APPEARANCE_DARK -> true
        else -> darkTheme
    }

    val resolvedThemeId = accentThemeId ?: inferAccentIdFromColor(accentColor)
    val accent = if (resolvedThemeId == ThemePreferences.CUSTOM_THEME_ID) {
        resolveCustomAccentTokens(accentColor, secondaryColor ?: accentColor, resolvedDark)
    } else {
        resolveAccentTokens(resolvedThemeId, resolvedDark)
    }
    val extendedColors = if (resolvedThemeId == ThemePreferences.CUSTOM_THEME_ID) {
        resolveCustomOrbitExtendedColors(accentColor, secondaryColor ?: accentColor, resolvedDark)
    } else {
        resolveOrbitExtendedColors(resolvedThemeId, resolvedDark)
    }

    val colorScheme = if (resolvedDark) {
        darkColorScheme(
            primary = accent.primary,
            onPrimary = accent.onPrimary,
            primaryContainer = accent.primaryContainer,
            onPrimaryContainer = accent.onPrimaryContainer,
            secondary = accent.secondary,
            onSecondary = accent.onSecondary,
            secondaryContainer = accent.secondaryContainer,
            onSecondaryContainer = accent.onSecondaryContainer,
            tertiary = accent.tertiary,
            onTertiary = Color.White,
            background = extendedColors.canvas,
            onBackground = extendedColors.inkPrimary,
            surface = extendedColors.card,
            onSurface = extendedColors.inkPrimary,
            surfaceVariant = extendedColors.cardElevated,
            onSurfaceVariant = extendedColors.inkSecondary,
            surfaceContainerHigh = extendedColors.cardElevated,
            surfaceContainerHighest = extendedColors.overlayCard,
            outline = extendedColors.borderSubtle,
            outlineVariant = extendedColors.borderSubtle,
            error = extendedColors.statusDanger,
            onError = Color.White,
            scrim = extendedColors.scrim
        )
    } else {
        lightColorScheme(
            primary = accent.primary,
            onPrimary = accent.onPrimary,
            primaryContainer = accent.primaryContainer,
            onPrimaryContainer = accent.onPrimaryContainer,
            secondary = accent.secondary,
            onSecondary = accent.onSecondary,
            secondaryContainer = accent.secondaryContainer,
            onSecondaryContainer = accent.onSecondaryContainer,
            tertiary = accent.tertiary,
            onTertiary = Color.White,
            background = extendedColors.canvas,
            onBackground = extendedColors.inkPrimary,
            surface = extendedColors.card,
            onSurface = extendedColors.inkPrimary,
            surfaceVariant = extendedColors.cardElevated,
            onSurfaceVariant = extendedColors.inkSecondary,
            surfaceContainerHigh = extendedColors.cardElevated,
            surfaceContainerHighest = extendedColors.overlayCard,
            outline = extendedColors.borderSubtle,
            outlineVariant = extendedColors.borderSubtle,
            error = extendedColors.statusDanger,
            onError = Color.White,
            scrim = extendedColors.scrim
        )
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val typography = buildOrbitTypography(isRtl = isRtl)

    CompositionLocalProvider(LocalOrbitColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
