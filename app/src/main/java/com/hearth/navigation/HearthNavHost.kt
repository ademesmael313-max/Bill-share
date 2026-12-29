package com.hearth.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.hearth.R
import com.hearth.core.design.component.HearthLoadingState
import com.hearth.feature.home.HomeScreen
import com.hearth.feature.household.HouseholdScreen
import com.hearth.feature.onboarding.OnboardingScreen
import com.hearth.feature.settings.SettingsScreen

/**
 * App navigation graph.
 *
 * @param onboardingCompleted null while loading, otherwise whether onboarding finished.
 * @param hasHousehold null while loading, otherwise whether a household exists.
 * Start destination is chosen once loading finishes: Onboarding if no household,
 * otherwise Home.
 */
@Composable
fun HearthNavHost(
    onboardingCompleted: Boolean?,
    hasHousehold: Boolean?,
) {
    if (onboardingCompleted == null || hasHousehold == null) {
        HearthLoadingState(message = stringResource(R.string.common_loading))
        return
    }

    val navController = rememberNavController()
    val startDestination: Any =
        if (!onboardingCompleted || !hasHousehold) OnboardingRoute else HomeRoute

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable<OnboardingRoute> {
            OnboardingScreen(
                onHouseholdCreated = {
                    navController.navigate(HomeRoute) {
                        popUpTo(OnboardingRoute) { inclusive = true }
                    }
                },
            )
        }
        composable<HomeRoute> {
            HomeScreen(
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onOpenHousehold = { householdId ->
                    navController.navigate(HouseholdRoute(householdId))
                },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable<HouseholdRoute> { backStackEntry ->
            val householdId = backStackEntry.toRoute<HouseholdRoute>().householdId
            HouseholdScreen(
                householdId = householdId,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
