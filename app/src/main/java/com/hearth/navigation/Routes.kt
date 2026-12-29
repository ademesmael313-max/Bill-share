package com.hearth.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation routes (Navigation Compose + kotlinx.serialization). */

@Serializable
object OnboardingRoute

@Serializable
object HomeRoute

@Serializable
object SettingsRoute

@Serializable
data class HouseholdRoute(val householdId: String)
