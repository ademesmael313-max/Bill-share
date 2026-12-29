package com.hearth.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.hearth.domain.repository.ThemeMode

private val LightColors = lightColorScheme(
    primary = ClayPrimary,
    onPrimary = ClayOnPrimary,
    primaryContainer = ClayPrimaryContainer,
    onPrimaryContainer = ClayOnPrimaryContainer,
    secondary = SageSecondary,
    onSecondary = SageOnSecondary,
    secondaryContainer = SageSecondaryContainer,
    onSecondaryContainer = SageOnSecondaryContainer,
    tertiary = HoneyTertiary,
    onTertiaryContainer = HoneyOnTertiaryContainer,
    tertiaryContainer = HoneyTertiaryContainer,
    background = PaperBackground,
    onBackground = PaperOnBackground,
    surface = PaperSurface,
    onSurface = PaperOnSurface,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = PaperOnSurfaceVariant,
    outline = PaperOutline,
)

private val DarkColors = darkColorScheme(
    primary = ClayPrimaryDark,
    onPrimary = ClayOnPrimaryDark,
    primaryContainer = ClayPrimaryContainerDark,
    onPrimaryContainer = ClayOnPrimaryContainerDark,
    secondary = SageSecondaryDark,
    onSecondary = SageOnSecondaryDark,
    secondaryContainer = SageSecondaryContainerDark,
    onSecondaryContainer = SageOnSecondaryContainerDark,
    tertiary = HoneyTertiaryDark,
    onTertiaryContainer = HoneyOnTertiaryContainerDark,
    tertiaryContainer = HoneyTertiaryContainerDark,
    background = CharBackground,
    onBackground = CharOnBackground,
    surface = CharSurface,
    onSurface = CharOnSurface,
    surfaceVariant = CharSurfaceVariant,
    onSurfaceVariant = CharOnSurfaceVariant,
    outline = CharOutline,
)

/**
 * Hearth theme. Dynamic color is intentionally OFF so the warm home-object
 * palette stays consistent across devices.
 */
@Composable
fun HearthTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HearthTypography,
        content = content,
    )
}
