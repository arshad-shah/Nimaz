package com.arshadshah.nimaz.core.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder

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
