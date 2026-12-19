package com.paisen.koe.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation destinations across Koe. */
@Serializable
data object SplashRoute

@Serializable
data object OnboardingKeyRoute

@Serializable
data object OnboardingPermissionsRoute

@Serializable
data object OnboardingAutoPasteRoute

@Serializable
data object OnboardingLanguageRoute

@Serializable
data object MainTabsRoute

/** Bottom navigation tabs inside MainTabsRoute. */
enum class MainTab(val label: String) {
    HOME("Home"),
    LIBRARY("Library"),
    HISTORY("History"),
    SETTINGS("Settings"),
}
