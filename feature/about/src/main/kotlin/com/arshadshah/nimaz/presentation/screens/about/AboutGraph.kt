package com.arshadshah.nimaz.presentation.screens.about

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.navigation.helpDeepLinkRoute
import com.arshadshah.nimaz.core.navigation.navigateInApp
import com.arshadshah.nimaz.core.navigation.taggedComposable
import com.arshadshah.nimaz.presentation.screens.adaptive.AdaptiveMoreScreen
import com.arshadshah.nimaz.presentation.screens.help.HelpGuideScreen
import com.arshadshah.nimaz.presentation.screens.help.HelpScreen
import com.arshadshah.nimaz.presentation.screens.help.HelpTopicDetailScreen

/**
 * The 7 About destinations — about, help, licenses and the More menu.
 *
 * Split out of `NavGraph.kt` in PR 12 of #551. That file registered all 94 destinations and
 * imported 69 screen composables, which meant every screen in the app was reachable from one
 * place — and no feature could move into its own module while that was true, because `:app`
 * would have had to import from all eleven feature modules at once.
 *
 * Each body is navigation wiring and nothing else. What a screen does without leaving the app's
 * navigation — opening a web page, writing to support, rating or sharing — the screen does
 * itself, so the tablet pane in `AdaptiveMoreScreen` does not have to build it a second time.
 * The topic and guide ids reach their ViewModels through the destination's `SavedStateHandle`.
 *
 * It takes a `NavController` rather than an `onNavigate` lambda because a graph function *is*
 * navigation wiring, so holding the controller is what it is for; the rule that matters is that
 * a **screen** must not, which `NavControllerConfinementTest` enforces.
 */
fun NavGraphBuilder.aboutGraph(navController: NavController) {
    val navigate: (Route) -> Unit = { navController.navigateInApp(it) }
    val back: () -> Unit = { navController.popBackStack() }

    taggedComposable<Route.More>(ScreenTags.More) {
        AdaptiveMoreScreen(onNavigate = navigate)
    }

    taggedComposable<Route.SettingsAbout>(ScreenTags.SettingsAbout) {
        AboutScreen(onNavigateBack = back, onNavigateToLicenses = { navigate(Route.Licenses) })
    }

    taggedComposable<Route.Licenses>(ScreenTags.Licenses) {
        LicensesScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToDetail = { libraryId ->
                navController.navigate(Route.LicenseDetail(libraryId))
            }
        )
    }

    taggedComposable<Route.LicenseDetail>(ScreenTags.LicenseDetail) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.LicenseDetail>()
        LicenseDetailScreen(
            libraryId = args.libraryHashCode,
            onNavigateBack = { navController.popBackStack() }
        )
    }

    taggedComposable<Route.SettingsHelp>(ScreenTags.SettingsHelp) {
        HelpScreen(onNavigateBack = back, onNavigate = navigate)
    }

    taggedComposable<Route.HelpTopicDetail>(ScreenTags.HelpTopicDetail) { backStackEntry ->
        HelpTopicDetailScreen(
            expandedItemId = backStackEntry.toRoute<Route.HelpTopicDetail>().itemId,
            onNavigateBack = back,
            onOpenGuide = { guideId -> navigate(Route.HelpGuide(guideId)) }
        )
    }

    taggedComposable<Route.HelpGuide>(ScreenTags.HelpGuide) {
        HelpGuideScreen(
            onNavigateBack = back,
            onDeepLink = { key -> helpDeepLinkRoute(key)?.let(navigate) }
        )
    }
}
