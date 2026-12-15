package com.arshadshah.nimaz.presentation.screens.tracker

import com.arshadshah.nimaz.core.navigation.popBackStackFrom
import com.arshadshah.nimaz.core.navigation.navigateFrom
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.navigation.taggedComposable
import com.arshadshah.nimaz.presentation.screens.prayer.PrayerStatsScreen
import com.arshadshah.nimaz.presentation.screens.prayer.PrayerTrackerScreen
import com.arshadshah.nimaz.presentation.screens.prayer.QadaPrayersScreen
import com.arshadshah.nimaz.presentation.screens.fasting.FastTrackerScreen
import com.arshadshah.nimaz.presentation.screens.fasting.MakeupFastsScreen
import com.arshadshah.nimaz.presentation.screens.tasbih.TasbihScreen

/**
 * The 14 Tracker destinations — the prayer tracker, fasting and tasbih.
 *
 * Fourteen, not the eleven this said before #613: `docs/NAVIGATION.md` was corrected to 14 in
 * #625 (which recounted every graph and found five wrong), and `TrackerGraphTest` now asserts the
 * number against the graph itself. `check_docs.py`'s NAV-03 cannot catch a drift here — it
 * compares the 94-destination total against `Routes.kt`, not the per-graph split.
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
fun NavGraphBuilder.trackerGraph(navController: NavController) {
    // Prayer *tracking*, moved out of `prayerGraph` in PR 18 of #551. Their screens live in
    // `screens/prayer` but drive `viewmodel/tracker`, and by the axis this migration follows —
    // a screen belongs to the module owning the ViewModel it drives — they are tracking surfaces,
    // not prayer-time ones. Prayer *times* (calculation, adhan, qibla) stay behind for PR 20.
    taggedComposable<Route.PrayerTracker>(ScreenTags.PrayerTracker) { backStackEntry ->
        PrayerTrackerScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToStats = { navController.navigateFrom(backStackEntry, Route.PrayerStats) },
            onNavigateToQada = { navController.navigateFrom(backStackEntry, Route.QadaPrayers) },
            onNavigateToLocation = { navController.navigateFrom(backStackEntry, Route.SettingsLocation) },
        )
    }

    taggedComposable<Route.PrayerStats>(ScreenTags.PrayerStats) { backStackEntry ->
        PrayerStatsScreen(onNavigateBack = { navController.popBackStackFrom(backStackEntry) })
    }

    taggedComposable<Route.QadaPrayers>(ScreenTags.QadaPrayers) { backStackEntry ->
        QadaPrayersScreen(onNavigateBack = { navController.popBackStackFrom(backStackEntry) })
    }

    taggedComposable<Route.Tasbih>(ScreenTags.Tasbih) { backStackEntry ->
        TasbihScreen(
            onNavigateToHistory = { navController.navigateFrom(backStackEntry, Route.TasbihHistory) },
            onEditPreset = { navController.navigateFrom(backStackEntry, Route.TasbihAddPreset(it)) },
            onNavigateToAddPreset = { navController.navigateFrom(backStackEntry, Route.TasbihAddPreset()) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.Settings) }
        )
    }

    // Fasting screens
    taggedComposable<Route.FastingHome>(ScreenTags.FastingHome) { backStackEntry ->
        FastTrackerScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToMakeup = { navController.navigateFrom(backStackEntry, Route.MakeupFasts) },
            onNavigateToIslamicCalendar = {
                navController.navigateFrom(backStackEntry, Route.IslamicCalendar)
            },
        )
    }

    taggedComposable<Route.FastingTracker>(ScreenTags.FastingTracker) { backStackEntry ->
        FastTrackerScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToMakeup = { navController.navigateFrom(backStackEntry, Route.MakeupFasts) },
            onNavigateToIslamicCalendar = {
                navController.navigateFrom(backStackEntry, Route.IslamicCalendar)
            },
        )
    }

    taggedComposable<Route.FastingStats>(ScreenTags.FastingStats) { backStackEntry ->
        FastTrackerScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToMakeup = { navController.navigateFrom(backStackEntry, Route.MakeupFasts) },
            onNavigateToIslamicCalendar = {
                navController.navigateFrom(backStackEntry, Route.IslamicCalendar)
            },
        )
    }

    taggedComposable<Route.MakeupFasts>(ScreenTags.MakeupFasts) { backStackEntry ->
        MakeupFastsScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) }
        )
    }

    // Tasbih screens
    taggedComposable<Route.TasbihHome>(ScreenTags.TasbihHome) { backStackEntry ->
        TasbihScreen(
            onNavigateToHistory = { navController.navigateFrom(backStackEntry, Route.TasbihHistory) },
            onEditPreset = { navController.navigateFrom(backStackEntry, Route.TasbihAddPreset(it)) },
            onNavigateToAddPreset = { navController.navigateFrom(backStackEntry, Route.TasbihAddPreset()) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.Settings) }
        )
    }

    taggedComposable<Route.TasbihCounter>(ScreenTags.TasbihCounterScreen) { backStackEntry ->
        val route = backStackEntry.toRoute<Route.TasbihCounter>()
        TasbihScreen(
            onNavigateToHistory = { navController.navigateFrom(backStackEntry, Route.TasbihHistory) },
            onEditPreset = { navController.navigateFrom(backStackEntry, Route.TasbihAddPreset(it)) },
            onNavigateToAddPreset = { navController.navigateFrom(backStackEntry, Route.TasbihAddPreset()) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.Settings) },
            openPresetId = route.presetId,
        )
    }

    taggedComposable<Route.TasbihPresets>(ScreenTags.TasbihPresets) { backStackEntry ->
        com.arshadshah.nimaz.presentation.screens.tasbih.ChooseDhikrScreen(
            onBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToAddPreset = { navController.navigateFrom(backStackEntry, Route.TasbihAddPreset()) },
            onEditPreset = { presetId ->
                navController.navigateFrom(backStackEntry, Route.TasbihAddPreset(presetId))
            }
        )
    }

    // The stats live on the history screen (today, sessions, streak, then the log). This used
    // to render the counter a second time, with a history button wired to nothing — and it was
    // where the counter's own history button went.
    taggedComposable<Route.TasbihStats>(ScreenTags.TasbihStats) { backStackEntry ->
        com.arshadshah.nimaz.presentation.screens.tasbih.TasbihHistoryScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) }
        )
    }

    taggedComposable<Route.TasbihHistory>(ScreenTags.TasbihHistory) { backStackEntry ->
        com.arshadshah.nimaz.presentation.screens.tasbih.TasbihHistoryScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) }
        )
    }

    taggedComposable<Route.TasbihAddPreset>(ScreenTags.TasbihAddPreset) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.TasbihAddPreset>()
        com.arshadshah.nimaz.presentation.screens.tasbih.AddPresetScreen(
            presetId = args.presetId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) }
        )
    }
}
