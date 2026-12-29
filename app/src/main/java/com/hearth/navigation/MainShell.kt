package com.hearth.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hearth.R
import com.hearth.core.design.HearthMotion
import com.hearth.core.design.rememberAnimationsEnabled
import com.hearth.feature.balances.BalancesScreen
import com.hearth.feature.bills.BillsScreen
import com.hearth.feature.chores.ChoresScreen
import com.hearth.feature.home.HomeScreen
import com.hearth.feature.settings.SettingsScreen

private data class Tab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val Tabs = listOf(
    Tab(HomeRoute, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    Tab(BillsRoute, R.string.nav_bills, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    Tab(BalancesRoute, R.string.nav_balances, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    Tab(ChoresRoute, R.string.nav_chores, Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt),
    Tab(SettingsRoute, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
)

/** Adaptive shell: a rail on wide screens and a bottom bar on compact screens. */
@Composable
fun MainShell(
    onOpenHousehold: (String) -> Unit,
    onOpenGallery: (() -> Unit)? = null,
    onOpenAuth: (() -> Unit)? = null,
    onOpenInvite: ((String) -> Unit)? = null,
    onOpenActivity: ((String) -> Unit)? = null,
) {
    val navController = rememberNavController()
    var openBillsEditor by rememberSaveable { mutableStateOf(false) }
    var openChoreCreator by rememberSaveable { mutableStateOf(false) }
    val animationsEnabled = rememberAnimationsEnabled()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination: NavDestination? = backStackEntry?.destination
    val currentTabIndex = when {
        destination?.hasRoute<HomeRoute>() == true -> 0
        destination?.hasRoute<BillsRoute>() == true -> 1
        destination?.hasRoute<BalancesRoute>() == true -> 2
        destination?.hasRoute<ChoresRoute>() == true -> 3
        destination?.hasRoute<SettingsRoute>() == true -> 4
        else -> 0
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp
        fun selectTab(index: Int) {
            if (index == currentTabIndex) return
            val options: NavOptionsBuilder.() -> Unit = {
                popUpTo(HomeRoute) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            when (Tabs[index].route) {
                HomeRoute -> navController.navigate(HomeRoute, options)
                BillsRoute -> navController.navigate(BillsRoute, options)
                BalancesRoute -> navController.navigate(BalancesRoute, options)
                ChoresRoute -> navController.navigate(ChoresRoute, options)
                SettingsRoute -> navController.navigate(SettingsRoute, options)
                else -> error("Unknown navigation tab")
            }
        }
        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                TabNavigation(
                    currentTabIndex = currentTabIndex,
                    animationsEnabled = animationsEnabled,
                    vertical = true,
                    onSelect = ::selectTab,
                )
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                bottomBar = {
                    if (!useNavigationRail) {
                        TabNavigation(
                            currentTabIndex = currentTabIndex,
                            animationsEnabled = animationsEnabled,
                            vertical = false,
                            onSelect = ::selectTab,
                        )
                    }
                },
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.padding(padding),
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
                    composable<HomeRoute> {
                        HomeScreen(
                            onOpenSettings = {
                                navController.navigate(SettingsRoute) {
                                    popUpTo(HomeRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenHousehold = onOpenHousehold,
                            onAddExpense = {
                                openBillsEditor = true
                                navController.navigate(BillsRoute) {
                                    popUpTo(HomeRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onAddChore = {
                                openChoreCreator = true
                                navController.navigate(ChoresRoute) {
                                    popUpTo(HomeRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                    composable<BillsRoute> {
                        BillsScreen(
                            initialEditorOpen = openBillsEditor,
                            onEditorOpened = { openBillsEditor = false },
                        )
                    }
                    composable<BalancesRoute> {
                        BalancesScreen(
                            onOpenBills = {
                                navController.navigate(BillsRoute) {
                                    popUpTo(HomeRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                    composable<ChoresRoute> {
                        ChoresScreen(
                            initialCreateOpen = openChoreCreator,
                            onCreateOpened = { openChoreCreator = false },
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            onBack = null,
                            onOpenGallery = onOpenGallery,
                            onOpenAuth = onOpenAuth,
                            onOpenInvite = onOpenInvite,
                            onOpenActivity = onOpenActivity,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabNavigation(
    currentTabIndex: Int,
    animationsEnabled: Boolean,
    vertical: Boolean,
    onSelect: (Int) -> Unit,
) {
    if (vertical) {
        NavigationRail {
            Tabs.forEachIndexed { index, tab ->
                NavigationRailItem(
                    selected = index == currentTabIndex,
                    onClick = { onSelect(index) },
                    icon = {
                        TabIcon(tab = tab, selected = index == currentTabIndex, animationsEnabled = animationsEnabled)
                    },
                    label = { Text(stringResource(tab.labelRes)) },
                )
            }
        }
    } else {
        NavigationBar {
            Tabs.forEachIndexed { index, tab ->
                NavigationBarItem(
                    selected = index == currentTabIndex,
                    onClick = { onSelect(index) },
                    icon = {
                        TabIcon(tab = tab, selected = index == currentTabIndex, animationsEnabled = animationsEnabled)
                    },
                    label = { Text(stringResource(tab.labelRes)) },
                )
            }
        }
    }
}

@Composable
private fun TabIcon(
    tab: Tab,
    selected: Boolean,
    animationsEnabled: Boolean,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = HearthMotion.springOrSnap(
            animationsEnabled = animationsEnabled,
            spec = HearthMotion.QuickSpring,
        ),
        label = "tabIconScale",
    )
    Icon(
        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
        contentDescription = stringResource(tab.labelRes),
        modifier = Modifier.size((24f * scale).dp),
    )
}
