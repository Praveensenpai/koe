package com.paisen.koe.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.feature.history.HistoryRoute
import com.paisen.koe.ui.feature.history.HistoryViewModel
import com.paisen.koe.ui.feature.home.HomeRoute
import com.paisen.koe.ui.feature.home.HomeViewModel
import com.paisen.koe.ui.feature.library.LibraryRoute
import com.paisen.koe.ui.feature.library.LibraryViewModel
import com.paisen.koe.ui.feature.onboarding.OnboardingAutoPasteRoute
import com.paisen.koe.ui.feature.onboarding.OnboardingKeyRoute
import com.paisen.koe.ui.feature.onboarding.OnboardingLanguageRoute
import com.paisen.koe.ui.feature.onboarding.OnboardingPermissionsRoute
import com.paisen.koe.ui.feature.onboarding.OnboardingViewModel
import com.paisen.koe.ui.feature.settings.SettingsRoute
import com.paisen.koe.ui.feature.settings.SettingsViewModel
import com.paisen.koe.ui.feature.splash.SplashRoute
import com.paisen.koe.ui.feature.splash.SplashViewModel

/** Activity-scoped ViewModels injected into Koe's root navigation graph. */
@Immutable
data class KoeViewModels(
    val splash: SplashViewModel,
    val onboarding: OnboardingViewModel,
    val home: HomeViewModel,
    val library: LibraryViewModel,
    val history: HistoryViewModel,
    val settings: SettingsViewModel,
)

/** Root Navigation graph connecting Splash, Onboarding, and the 4-tab Companion Shell. */
@Composable
fun KoeNavHost(
    viewModels: KoeViewModels,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = SplashRoute,
        modifier = modifier,
    ) {
        composable<SplashRoute> {
            SplashRoute(
                viewModel = viewModels.splash,
                onNavigateToKey = {
                    navController.navigate(OnboardingKeyRoute) {
                        popUpTo<SplashRoute> { inclusive = true }
                    }
                },
                onNavigateToPermissions = {
                    navController.navigate(OnboardingPermissionsRoute) {
                        popUpTo<SplashRoute> { inclusive = true }
                    }
                },
                onNavigateToHome = {
                    navController.navigate(MainTabsRoute) {
                        popUpTo<SplashRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<OnboardingKeyRoute> {
            OnboardingKeyRoute(
                viewModel = viewModels.onboarding,
                onContinueToPermissions = {
                    navController.navigate(OnboardingPermissionsRoute)
                },
            )
        }

        composable<OnboardingPermissionsRoute> {
            OnboardingPermissionsRoute(
                viewModel = viewModels.onboarding,
                onContinueToAutoPaste = {
                    navController.navigate(OnboardingAutoPasteRoute)
                },
            )
        }

        composable<OnboardingAutoPasteRoute> {
            OnboardingAutoPasteRoute(
                viewModel = viewModels.onboarding,
                onContinueToLanguages = {
                    navController.navigate(OnboardingLanguageRoute)
                },
            )
        }

        composable<OnboardingLanguageRoute> {
            OnboardingLanguageRoute(
                viewModel = viewModels.onboarding,
                onCompleted = {
                    navController.navigate(MainTabsRoute) {
                        popUpTo<OnboardingKeyRoute> { inclusive = true }
                        popUpTo<OnboardingPermissionsRoute> { inclusive = true }
                        popUpTo<OnboardingAutoPasteRoute> { inclusive = true }
                        popUpTo<OnboardingLanguageRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<MainTabsRoute> {
            MainTabsShell(viewModels = viewModels)
        }
    }
}

@Composable
private fun MainTabsShell(
    viewModels: KoeViewModels,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LinearColors.Canvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = LinearColors.Surface2,
                    contentColor = LinearColors.Ink,
                    actionColor = LinearColors.PrimaryHover,
                )
            }
        },
        bottomBar = {
            KoeBottomBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                MainTab.HOME -> HomeRoute(viewModel = viewModels.home, snackbarHostState = snackbarHostState)
                MainTab.LIBRARY -> LibraryRoute(viewModel = viewModels.library)
                MainTab.HISTORY -> HistoryRoute(viewModel = viewModels.history, snackbarHostState = snackbarHostState)
                MainTab.SETTINGS -> SettingsRoute(viewModel = viewModels.settings, snackbarHostState = snackbarHostState)
            }
        }
    }
}

@Composable
private fun KoeBottomBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        HorizontalDivider(color = LinearColors.Hairline)
        NavigationBar(
            containerColor = LinearColors.Surface1,
            contentColor = LinearColors.Ink,
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = tab.label,
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = LinearColors.PrimaryHover,
                        selectedTextColor = LinearColors.Ink,
                        indicatorColor = LinearColors.Surface2,
                        unselectedIconColor = LinearColors.InkSubtle,
                        unselectedTextColor = LinearColors.InkSubtle,
                    ),
                )
            }
        }
    }
}

private fun tabIcon(tab: MainTab): ImageVector = when (tab) {
    MainTab.HOME -> Icons.Rounded.Home
    MainTab.LIBRARY -> Icons.Rounded.Bookmarks
    MainTab.HISTORY -> Icons.Rounded.History
    MainTab.SETTINGS -> Icons.Rounded.Settings
}
