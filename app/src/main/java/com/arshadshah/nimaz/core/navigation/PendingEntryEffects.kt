package com.arshadshah.nimaz.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import kotlinx.coroutines.flow.first

/**
 * Everything that arrives from outside the app's own navigation, turned into navigation.
 *
 * `MainActivity` collects these from the intent it was launched or re-launched with — a tapped
 * Quran audio notification, the Hijri calendar widget, an FCM announcement, a worship reminder
 * — and this is where each becomes a destination, then is consumed so a recomposition does not
 * navigate twice. Every one goes through [navigateFromOutside]: a tab stays a tab (with its
 * bottom bar), anything else lands on top of Home so Back returns there.
 *
 * Out of `NavGraph` so it can be exercised on a real `NavHost` without the app's Hilt graph —
 * every one of these used to be a `LaunchedEffect` no test reached.
 *
 * **Each waits for the graph before navigating.** On a cold start the pending value is set in
 * `MainActivity.onCreate`, before the first frame — and the `NavHost` does not exist until the
 * first-run flag has been read. Navigating then reached `navController.graph` with no graph set,
 * which throws, inside a `LaunchedEffect`, which crashes the app: every widget tap, worship
 * reminder and announcement tap that had to start the process. `NavGraph` now composes this after
 * its `NavHost`; the wait makes the order not matter.
 */
@Composable
fun PendingEntryEffects(
    navController: NavController,
    pendingQuranSurah: Int?,
    onPendingQuranSurahConsumed: () -> Unit,
    pendingIslamicCalendar: Boolean,
    onPendingIslamicCalendarConsumed: () -> Unit,
    pendingAnnouncementRoute: String?,
    onPendingAnnouncementRouteConsumed: () -> Unit,
    pendingRoute: Route?,
    onPendingRouteConsumed: () -> Unit,
    openUrl: (String) -> Unit,
) {
    // The Quran audio notification / lock-screen player: the surah that is playing.
    LaunchedEffect(pendingQuranSurah) {
        val surah = pendingQuranSurah ?: return@LaunchedEffect
        navController.awaitGraph()
        navController.navigateFromOutside(Route.QuranReader(surahNumber = surah))
        onPendingQuranSurahConsumed()
    }

    // The Hijri calendar home-screen widget.
    LaunchedEffect(pendingIslamicCalendar) {
        if (!pendingIslamicCalendar) return@LaunchedEffect
        navController.awaitGraph()
        navController.navigateFromOutside(Route.IslamicCalendar)
        onPendingIslamicCalendarConsumed()
    }

    // A destination MainActivity has already resolved — today a tapped worship reminder.
    LaunchedEffect(pendingRoute) {
        val route = pendingRoute ?: return@LaunchedEffect
        navController.awaitGraph()
        navController.navigateFromOutside(route)
        onPendingRouteConsumed()
    }

    // A tapped FCM announcement. The key is the route of the announcement the messaging service
    // stored — never a value read off the intent (see LaunchEntries). Allowlist-resolved: an
    // unknown key lands nowhere new (Home, where its banner shows), and an https link opens in
    // the browser.
    LaunchedEffect(pendingAnnouncementRoute) {
        val key = pendingAnnouncementRoute ?: return@LaunchedEffect
        navController.awaitGraph()
        if (key.startsWith("https://")) {
            openUrl(key)
        } else {
            announcementRoute(key)?.let { route -> navController.navigateFromOutside(route) }
        }
        onPendingAnnouncementRouteConsumed()
    }
}

/**
 * Suspends until the controller has a graph and a destination on its back stack.
 *
 * `currentBackStackEntryFlow` replays the current entry and emits nothing before `setGraph`, so
 * this returns at once on a warm start and waits out the first-run read on a cold one.
 */
private suspend fun NavController.awaitGraph() {
    currentBackStackEntryFlow.first()
}
