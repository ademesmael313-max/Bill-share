package com.hearth.core.design.theme

import androidx.compose.ui.graphics.Color

// Warm, calm palette — feels like a well-made home object, not a bank app.

/** Terracotta clay — primary. */
val ClayPrimary = Color(0xFFB85C38)
val ClayPrimaryVariant = Color(0xFF9A4A2C)
val ClayOnPrimary = Color(0xFFFFFFFF)
val ClayPrimaryContainer = Color(0xFFF3DDD3)
val ClayOnPrimaryContainer = Color(0xFF3E1D10)

/** Sage — secondary. */
val SageSecondary = Color(0xFF5F7355)
val SageOnSecondary = Color(0xFFFFFFFF)
val SageSecondaryContainer = Color(0xFFDCE5D5)
val SageOnSecondaryContainer = Color(0xFF1E2B1A)

/** Honey — tertiary accent. */
val HoneyTertiary = Color(0xFF8A6D1B)
val HoneyTertiaryContainer = Color(0xFFF5E7C3)
val HoneyOnTertiaryContainer = Color(0xFF3A2E08)

/** Warm paper neutrals (light). */
val PaperBackground = Color(0xFFFAF7F2)
val PaperSurface = Color(0xFFFFFFFF)
val PaperSurfaceVariant = Color(0xFFF1EAE2)
val PaperOnBackground = Color(0xFF2B2118)
val PaperOnSurface = Color(0xFF2B2118)
val PaperOnSurfaceVariant = Color(0xFF6B5D4F)
val PaperOutline = Color(0xFFD8CFC4)

/** Warm charcoal neutrals (dark). */
val CharBackground = Color(0xFF1C1917)
val CharSurface = Color(0xFF292524)
val CharSurfaceVariant = Color(0xFF3A3532)
val CharOnBackground = Color(0xFFF5EFE8)
val CharOnSurface = Color(0xFFF5EFE8)
val CharOnSurfaceVariant = Color(0xFFC9BBA9)
val CharOutline = Color(0xFF57504A)

/** Dark-theme accents (softened for contrast on charcoal). */
val ClayPrimaryDark = Color(0xFFE8A87C)
val ClayOnPrimaryDark = Color(0xFF3E1D10)
val ClayPrimaryContainerDark = Color(0xFF5A3120)
val ClayOnPrimaryContainerDark = Color(0xFFF3DDD3)

val SageSecondaryDark = Color(0xFFA8C09A)
val SageOnSecondaryDark = Color(0xFF1E2B1A)
val SageSecondaryContainerDark = Color(0xFF35422F)
val SageOnSecondaryContainerDark = Color(0xFFDCE5D5)

val HoneyTertiaryDark = Color(0xFFD9B84A)
val HoneyTertiaryContainerDark = Color(0xFF4A3E14)
val HoneyOnTertiaryContainerDark = Color(0xFFF5E7C3)

/** Member avatar tints (deterministic by member id hash). */
val MemberTints: List<Color> = listOf(
    Color(0xFFB85C38),
    Color(0xFF5F7355),
    Color(0xFF8A6D1B),
    Color(0xFF4A6B8A),
    Color(0xFF7A4A6B),
    Color(0xFF3E7A6B),
)
