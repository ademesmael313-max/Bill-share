package com.hearth.core.design.theme

import androidx.compose.ui.graphics.Color

// Hearth palette — warm, calm, premium. Feels like a well-made home object.
//
// Light: warm off-white background, deep teal primary, coral accent,
// sage for "you are owed", amber-red for "you owe".
// Dark: matching deep-teal / coral on warm charcoal.

/** Deep teal — primary (light). */
val TealPrimary = Color(0xFF00696D)
val TealOnPrimary = Color(0xFFFFFFFF)
val TealPrimaryContainer = Color(0xFFC9E9EA)
val TealOnPrimaryContainer = Color(0xFF00201F)

/** Coral — accent / tertiary (light). */
val CoralTertiary = Color(0xFFB33A2B)
val CoralOnTertiary = Color(0xFFFFFFFF)
val CoralTertiaryContainer = Color(0xFFFBDCD6)
val CoralOnTertiaryContainer = Color(0xFF410D06)

/** Sage — secondary; also the "you are owed" semantic color (light). */
val SageSecondary = Color(0xFF5F7355)
val SageOnSecondary = Color(0xFFFFFFFF)
val SageSecondaryContainer = Color(0xFFDCE5D5)
val SageOnSecondaryContainer = Color(0xFF1E2B1A)

/** Warm off-white neutrals (light). */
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

/** Deep teal — primary (dark, brightened for contrast on charcoal). */
val TealPrimaryDark = Color(0xFF4FD8DC)
val TealOnPrimaryDark = Color(0xFF003737)
val TealPrimaryContainerDark = Color(0xFF005354)
val TealOnPrimaryContainerDark = Color(0xFFC9E9EA)

/** Coral — accent (dark, softened). */
val CoralTertiaryDark = Color(0xFFFFB4A8)
val CoralOnTertiaryDark = Color(0xFF5F150C)
val CoralTertiaryContainerDark = Color(0xFF7A2A1F)
val CoralOnTertiaryContainerDark = Color(0xFFFBDCD6)

/** Sage — secondary (dark). */
val SageSecondaryDark = Color(0xFFA8C09A)
val SageOnSecondaryDark = Color(0xFF1E2B1A)
val SageSecondaryContainerDark = Color(0xFF35422F)
val SageOnSecondaryContainerDark = Color(0xFFDCE5D5)

/**
 * Semantic balance colors (used by BalanceChip and balance lists).
 * Sage = you are owed (creditor). Amber-red = you owe (debtor).
 */
val OwedGreen = Color(0xFF4C7A45)
val OwedGreenContainer = Color(0xFFDCE5D5)
val OwedGreenDark = Color(0xFFA8C09A)
val OwedGreenContainerDark = Color(0xFF35422F)

val OweRed = Color(0xFFC2431F)
val OweOnRed = Color(0xFFFFFFFF)
val OweRedContainer = Color(0xFFFBDCD6)
val OweOnRedContainer = Color(0xFF410D06)
val OweRedDark = Color(0xFFFFB4A8)
val OweOnRedDark = Color(0xFF5F150C)
val OweRedContainerDark = Color(0xFF7A2A1F)
val OweOnRedContainerDark = Color(0xFFFBDCD6)

/** Member avatar tints (deterministic by member id hash). */
val MemberTints: List<Color> = listOf(
    Color(0xFF00696D),
    Color(0xFF5F7355),
    Color(0xFFB33A2B),
    Color(0xFF4A6B8A),
    Color(0xFF7A4A6B),
    Color(0xFF3E7A6B),
)
