package com.arshadshah.nimaz.presentation.screens.tools

import com.arshadshah.nimaz.core.navigation.popBackStackFrom
import com.arshadshah.nimaz.core.navigation.navigateFrom
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.navigation.taggedComposable
import com.arshadshah.nimaz.presentation.screens.zakat.ZakatCalculatorScreen
import com.arshadshah.nimaz.presentation.screens.zakat.ZakatHistoryScreen

/**
 * The 2 Tools destinations — zakat.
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
fun NavGraphBuilder.toolsGraph(navController: NavController) {
    // Zakat screens
    taggedComposable<Route.ZakatCalculator>(ScreenTags.ZakatCalculator) { backStackEntry ->
        ZakatCalculatorScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToHistory = { navController.navigateFrom(backStackEntry, Route.ZakatHistory) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.SettingsZakat) }
        )
    }

    taggedComposable<Route.ZakatHistory>(ScreenTags.ZakatHistory) { backStackEntry ->
        ZakatHistoryScreen(
            // History is reached only from the calculator, so Back is the way to a new
            // calculation. A "new calculation" button here pushed a *second* calculator, whose
            // History icon pushed a second history, and so on: a loop Back had to unwind.
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
        )
    }
}
