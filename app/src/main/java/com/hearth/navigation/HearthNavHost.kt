package com.hearth.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.hearth.BuildConfig
import com.hearth.R
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.component.HearthLoadingState
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.feature.gallery.GalleryScreen
import com.hearth.feature.household.HouseholdScreen
import com.hearth.feature.onboarding.OnboardingScreen

/**
 * App navigation graph.
 *
 * Start destination is Onboarding until a household exists, otherwise the
 * main shell. The debug gallery lives here (rather than in the tab shell) so
 * it opens full-screen and is not registered in release builds.
 *
 * Predictive back is enabled via the manifest
 * (android:enableOnBackInvokedCallback) and handled by Navigation Compose.
 */
@Composable
fun HearthNavHost(
    onboardingCompleted: Boolean?,
    hasHousehold: Boolean?,
) {
    val navController = rememberNavController()
    val animationsEnabled = rememberAnimationsEnabled()
    val isLoading = onboardingCompleted == null || hasHousehold == null
    // Compute once when loading finishes. Later DataStore/Room emissions must
    // not rebuild the graph underneath an active destination.
    val startDestination: Any = remember(isLoading) {
        if (!isLoading && hasHousehold == true) MainShellRoute else OnboardingRoute
    }

    if (isLoading) {
        HearthLoadingState(message = stringResource(R.string.common_loading))
    } else {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = {
                fadeIn(animationSpec = HearthMotion.standardTween(animationsEnabled))
            },
            exitTransition = {
                fadeOut(animationSpec = HearthMotion.standardTween(animationsEnabled))
            },
            popEnterTransition = {
                fadeIn(animationSpec = HearthMotion.standardTween(animationsEnabled))
            },
            popExitTransition = {
                fadeOut(animationSpec = HearthMotion.standardTween(animationsEnabled))
            },
        ) {
            composable<OnboardingRoute> {
                OnboardingScreen(
                    startAtSetup = onboardingCompleted == true && hasHousehold != true,
                    onHouseholdCreated = {
                        navController.navigate(MainShellRoute) {
                            popUpTo(OnboardingRoute) { inclusive = true }
                        }
                    },
                )
            }
            composable<MainShellRoute> {
                MainShell(
                    onOpenHousehold = { householdId ->
                        navController.navigate(HouseholdRoute(householdId))
                    },
                    onOpenGallery = if (BuildConfig.DEBUG) {
                        { navController.navigate(GalleryRoute) }
                    } else {
                        null
                    },
                )
            }
            composable<HouseholdRoute>(
                enterTransition = {
                    slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec = HearthMotion.standardTween(animationsEnabled),
                    ) + fadeIn(animationSpec = HearthMotion.standardTween(animationsEnabled))
                },
                exitTransition = {
                    slideOutHorizontally(
                        targetOffsetX = { it },
                        animationSpec = HearthMotion.standardTween(animationsEnabled),
                    ) + fadeOut(animationSpec = HearthMotion.standardTween(animationsEnabled))
                },
                popEnterTransition = {
                    slideInHorizontally(
                        initialOffsetX = { -it },
                        animationSpec = HearthMotion.standardTween(animationsEnabled),
                    ) + fadeIn(animationSpec = HearthMotion.standardTween(animationsEnabled))
                },
                popExitTransition = {
                    slideOutHorizontally(
                        targetOffsetX = { it },
                        animationSpec = HearthMotion.standardTween(animationsEnabled),
                    ) + fadeOut(animationSpec = HearthMotion.standardTween(animationsEnabled))
                },
            ) { backStackEntry ->
                val householdId = backStackEntry.toRoute<HouseholdRoute>().householdId
                HouseholdScreen(
                    householdId = householdId,
                    onBack = { navController.popBackStack() },
                )
            }
            if (BuildConfig.DEBUG) {
                composable<GalleryRoute> {
                    GalleryScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
