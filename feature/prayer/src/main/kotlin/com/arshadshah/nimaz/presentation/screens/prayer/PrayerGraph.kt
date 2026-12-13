package com.arshadshah.nimaz.presentation.screens.prayer

import com.arshadshah.nimaz.core.navigation.popBackStackFrom
import com.arshadshah.nimaz.core.navigation.navigateFrom
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.navigation.taggedComposable
import com.arshadshah.nimaz.presentation.screens.qibla.QiblaScreen
import com.arshadshah.nimaz.presentation.screens.worship.NightWorshipScreen

/**
 * The 8 Prayer destinations — prayer times, qibla and the night-worship screens.
 *
 * Split out of `NavGraph.kt` in PR 12 of #551. That file registered all 94 destinations and
 * imported 69 screen composables, which meant every screen in the app was reachable from one
 * place — and no feature could move into its own module while that was true, because `:app`
 * would have had to import from all eleven feature modules at once.
 *
 * The bodies are unchanged; only their location is. `:app` keeps the `NavHost` and calls this.
 *
 * It takes a `NavController` rather than the `onNavigate` lambda #563 sketches because 11 of the
 * 158 `navigate` calls in these blocks pass a `NavOptionsBuilder` — `popUpTo`, `launchSingleTop` —
 * which `(Route) -> Unit` cannot express, and flattening them would change back-stack behaviour
 * silently. A graph function *is* navigation wiring, so holding the controller is what it is for;
 * the rule that matters is that a **screen** must not, which `NavControllerConfinementTest`
 * enforces.
 */
fun NavGraphBuilder.prayerGraph(navController: NavController) {
    taggedComposable<Route.QiblaNav>(ScreenTags.QiblaNav) { backStackEntry ->
        QiblaScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenLocation = { navController.navigateFrom(backStackEntry, Route.SettingsLocation) },
        )
    }

    // Prayer screens
    taggedComposable<Route.PrayerTimes>(ScreenTags.PrayerTimes) { backStackEntry ->
        PrayerTimesScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.SettingsPrayerCalculation) },
            onNavigateToLocation = { navController.navigateFrom(backStackEntry, Route.SettingsLocation) },
        )
    }

    taggedComposable<Route.MonthlyPrayerTimes>(ScreenTags.MonthlyPrayerTimes) { backStackEntry ->
        MonthlyPrayerTimesScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) }
        )
    }

    taggedComposable<Route.NightWorship>(ScreenTags.NightWorship) { backStackEntry ->
        NightWorshipScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenSurah = { surah: Int -> navController.navigateFrom(backStackEntry, Route.QuranReader(surah)) },
            onOpenDuaCategory = { id: String -> navController.navigateFrom(backStackEntry, Route.DuaCategory(id)) },
            onOpenHadith = { id: String -> navController.navigateFrom(backStackEntry, Route.HadithReader(id)) },
        )
    }

    // Qibla
    taggedComposable<Route.Qibla>(ScreenTags.Qibla) { backStackEntry ->
        QiblaScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenLocation = { navController.navigateFrom(backStackEntry, Route.SettingsLocation) },
        )
    }
}
