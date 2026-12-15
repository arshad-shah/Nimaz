package com.arshadshah.nimaz.presentation.screens.stats

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.navigation.navigateFrom
import com.arshadshah.nimaz.core.navigation.popBackStackFrom
import com.arshadshah.nimaz.core.navigation.taggedComposable
import com.arshadshah.nimaz.domain.model.StatsArea

/**
 * The one Statistics destination. `Route.Statistics()` is the summary; `Route.Statistics(area)`
 * is one area's detail — the same screen, so the range control and the figures are one
 * ViewModel's, and a tracker can open the page on its own area with nothing else to know.
 *
 * An area key this build does not know (an announcement written for a newer one) opens the
 * summary rather than nothing.
 */
fun NavGraphBuilder.statsGraph(navController: NavController) {
    taggedComposable<Route.Statistics>(ScreenTags.Statistics) { backStackEntry ->
        val route = backStackEntry.toRoute<Route.Statistics>()
        StatisticsScreen(
            area = StatsArea.fromKey(route.area),
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenArea = { area, range ->
                navController.navigateFrom(backStackEntry, Route.Statistics(area.name.lowercase(), range.name))
            },
            onNavigate = { navController.navigateFrom(backStackEntry, it) },
        )
    }
}
