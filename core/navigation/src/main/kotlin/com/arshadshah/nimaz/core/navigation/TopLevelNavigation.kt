package com.arshadshah.nimaz.core.navigation

import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.NavBackStackEntry

/**
 * The bottom-bar tab a route *is*, when it is one — including the two routes that duplicate a
 * tab under another name.
 *
 * `TasbihHome` and `Qibla` render the same screens as the `Tasbih` and `QiblaNav` tabs, but they
 * are not tabs: the bar only shows on the five [BottomNavDestination] routes, so landing on either
 * duplicate hid it. An announcement for `tasbih`, the Home screen's Tasbih shortcut and the More
 * screen all went there — and the Tasbih screen, being a tab, has no back button — so the reader
 * arrived on a page with no bar and no way on but the system back gesture.
 */
fun Route.asTab(): Route? = when (this) {
    Route.Home -> Route.Home
    Route.Quran -> Route.Quran
    Route.Tasbih, Route.TasbihHome -> Route.Tasbih
    Route.QiblaNav, Route.Qibla -> Route.QiblaNav
    Route.More -> Route.More
    else -> null
}

/**
 * Switch to [tab] exactly as tapping it in the bottom bar does: back to Home, the tab's own back
 * stack saved and restored, and never two copies on top of each other.
 *
 * **Home, by name — not `graph.findStartDestination()`.** On a first run the graph's start
 * destination is `Onboarding`, and it stays `Onboarding` for the whole session: finishing
 * onboarding pops it (`popUpTo(Onboarding) { inclusive = true }`) but does not rebuild the graph.
 * Popping up to a destination that is no longer on the back stack pops nothing, so every tab tap
 * of that first session *pushed* — `[Home, Quran, Tasbih, Home]`, a second `HomeViewModel`, and a
 * Back that walked every tab ever touched. Home is the root of the tabs whatever the graph started
 * on.
 */
fun NavController.navigateToTab(tab: Route) {
    navigate(tab) {
        popUpTo(Route.Home) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Open [route] from inside the app. A route that is a tab — or duplicates one — becomes a tab
 * switch, so the bottom bar stays; anything else is an ordinary push.
 */
fun NavController.navigateInApp(route: Route) {
    val tab = route.asTab()
    if (tab != null) navigateToTab(tab) else navigate(route)
}

/**
 * Open [route] from outside the app's own navigation — an announcement, a notification, a widget.
 *
 * A tab becomes a switch to that tab's own screen, for the reason [asTab] gives. Anything else lands on top of Home,
 * so Back returns there rather than out of the app, and a second identical link does not stack
 * a second copy.
 */
fun NavController.navigateFromOutside(route: Route) {
    val tab = route.asTab()
    if (tab != null) {
        // The tab itself, not the tab as it was left. The bar's restoreState brings back the
        // tab's saved stack — and since everything pushed on top of Home belongs to Home's, a
        // `home` link opened over Settings restored Settings. A link names a place; land there.
        navigate(tab) {
            // Home by name, for the reason navigateToTab gives.
            popUpTo(Route.Home)
            launchSingleTop = true
        }
        return
    }
    navigate(route) {
        popUpTo(Route.Home) { inclusive = false }
        launchSingleTop = true
    }
}

/*
 * A navigation from a destination that is no longer on top of the back stack is a second tap that
 * arrived during the first one's transition, and is dropped (#706).
 *
 * The outgoing screen stays composed while it fades out, and its buttons still take input. So a
 * double tap on Back popped twice — out of Qibla *and* out of Home, emptying the back stack and
 * leaving a blank NavHost — and a double tap on a surah row pushed the reader twice, so Back seemed
 * not to work. After the first tap the tapped destination is no longer the top entry; that is the
 * whole test.
 *
 * Why "is it on top" and not "is it RESUMED": an entry is only RESUMED once its enter transition
 * settles, so a lifecycle check would also drop a navigation a screen makes on purpose while it is
 * still arriving (a redirect from a `LaunchedEffect`). The arriving screen is already on top, so
 * this rule lets that through.
 *
 * Every `<Feature>Graph.kt` wires its callbacks through these two, passing the entry
 * `taggedComposable` hands its content; a bare `navController.navigate(…)` there is the bug.
 */

/** [NavController.navigate] to [route], unless [from] has already been navigated away from. */
fun <T : Any> NavController.navigateFrom(
    from: NavBackStackEntry,
    route: T,
    builder: NavOptionsBuilder.() -> Unit = {},
) {
    if (currentBackStackEntry?.id == from.id) navigate(route, builder)
}

/** [navigateInApp] to [route], unless [from] has already been navigated away from. */
fun NavController.navigateInAppFrom(from: NavBackStackEntry, route: Route) {
    if (currentBackStackEntry?.id == from.id) navigateInApp(route)
}

/**
 * [NavController.popBackStack], unless [from] has already left the top of the stack.
 *
 * @return whether a pop happened, as [NavController.popBackStack] reports it.
 */
fun NavController.popBackStackFrom(from: NavBackStackEntry): Boolean =
    currentBackStackEntry?.id == from.id && popBackStack()
