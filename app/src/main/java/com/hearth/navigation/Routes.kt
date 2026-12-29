package com.hearth.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation routes (Navigation Compose + kotlinx.serialization). */

@Serializable
object OnboardingRoute

@Serializable
object MainShellRoute

@Serializable
object HomeRoute

@Serializable
object BillsRoute

@Serializable
object ChoresRoute

@Serializable
object BalancesRoute

@Serializable
object SettingsRoute

@Serializable
object GalleryRoute

@Serializable
data class HouseholdRoute(val householdId: String)
