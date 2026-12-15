package com.arshadshah.nimaz.core.navigation

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingVariant
import com.arshadshah.nimaz.presentation.screens.about.aboutGraph
import com.arshadshah.nimaz.presentation.screens.calendar.calendarGraph
import com.arshadshah.nimaz.presentation.screens.content.contentGraph
import com.arshadshah.nimaz.presentation.screens.home.homeGraph
import com.arshadshah.nimaz.presentation.screens.onboarding.onboardingGraph
import com.arshadshah.nimaz.presentation.screens.prayer.prayerGraph
import com.arshadshah.nimaz.presentation.screens.quran.quranGraph
import com.arshadshah.nimaz.presentation.screens.search.searchGraph
import com.arshadshah.nimaz.presentation.screens.settings.settingsGraph
import com.arshadshah.nimaz.presentation.screens.stats.statsGraph
import com.arshadshah.nimaz.presentation.screens.tools.toolsGraph
import com.arshadshah.nimaz.presentation.screens.tracker.trackerGraph
import com.arshadshah.nimaz.presentation.theme.isTablet

/**
 * The app shell: the `NavHost`, the navigation suite around it, and the outside entry points.
 *
 * [startDestination] is null until `MainViewModel` has read the first-run flag, and is decided
 * once — see `MainViewModel.startDestination` for why it must never change under a live host.
 */
@Composable
fun NavGraph(
    startDestination: Route?,
    pendingQuranSurah: Int? = null,
    onPendingQuranSurahConsumed: () -> Unit = {},
    pendingIslamicCalendar: Boolean = false,
    onPendingIslamicCalendarConsumed: () -> Unit = {},
    pendingAnnouncementRoute: String? = null,
    onPendingAnnouncementRouteConsumed: () -> Unit = {},
    pendingRoute: Route? = null,
    onPendingRouteConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Analytics: log a screen_view whenever the active destination changes.
    // Type-safe routes serialize as a fully-qualified name with optional args
    // (e.g. "...Route$QuranReader/{surahNumber}?..."), so trim down to the simple
    // screen name for readable analytics.
    val analyticsContext = LocalContext.current
    var previousScreen by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(currentDestination?.route) {
        val route = currentDestination?.route ?: return@LaunchedEffect
        val screenName = route
            .substringBefore('/')
            .substringBefore('?')
            .substringAfterLast('.')
            .substringAfterLast('$')
        // Attach the screen the user came from so funnel reports can surface
        // dead-ends and back-and-forth loops where users get stuck.
        AppAnalytics.logScreenView(
            screenName = screenName,
            previousScreen = previousScreen,
            context = analyticsContext,
        )
        previousScreen = screenName
    }

    // Show navigation only on the five tab roots.
    val showNav = currentDestination?.hierarchy?.any { dest ->
        bottomNavItems.any { dest.hasRoute(it.destination.route::class) }
    } == true

    // Loading while the first-run flag is read. Nothing below this line — the NavHost, and the
    // pending entries that navigate it — exists until it has been.
    if (startDestination == null) {
        NimazLoadingState(variant = NimazLoadingVariant.FULLSCREEN)
        return
    }

    // Determine navigation layout type:
    // - Phone (Compact): BottomNav
    // - Tablet (Medium/Expanded): NavigationRail
    // - Hidden on detail screens
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val navLayoutType = if (!showNav) {
        NavigationSuiteType.None
    } else {
        val defaultType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)
        // Force NavigationRail on all non-compact sizes (user preference: no drawer)
        if (adaptiveInfo.windowSizeClass.isTablet) {
            NavigationSuiteType.NavigationRail
        } else {
            defaultType
        }
    }

    NavigationSuiteScaffold(
        layoutType = navLayoutType,
        // Transparent container so the app-wide NimazPatternBackground (drawn at the
        // root in MainActivity) shows through. The default is an OPAQUE
        // colorScheme.background, which painted over the ornament between the root
        // and every screen — the reason patterns appeared nowhere despite the
        // per-screen scaffolds being transparent. contentColor is pinned explicitly
        // since it would otherwise derive from the (now transparent) container.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationRailContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        navigationSuiteItems = {
            bottomNavItems.forEach { navItem ->
                val selected = currentDestination?.hierarchy?.any {
                    it.hasRoute(navItem.destination.route::class)
                } == true

                item(
                    // Keyed on the destination's stable English title, not on the label the
                    // reader sees, so instrumented tests find the tab in every locale.
                    modifier = Modifier.testTag(ScreenTags.bottomNav(navItem.destination.title)),
                    // The label beside it already names the tab; a contentDescription here made
                    // TalkBack read every tab twice ("Home, Home").
                    icon = { NimazIcon(navItem.icon, contentDescription = null) },
                    label = { Text(stringResource(navItem.label)) },
                    selected = selected,
                    // The same rule every other tab switch uses: pop to Home by name. Popping to
                    // the graph's start destination stacked every tab through a first session,
                    // whose start destination is Onboarding — no longer on the back stack.
                    onClick = { navController.navigateToTab(navItem.destination.route) },
                )
            }
        }
    ) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
        ) {
            // Every destination lives in its feature's graph extension. See #563: one file
            // registering all 94 of them is what stopped any feature moving into its own
            // module, because :app would have had to import from all eleven at once.
            onboardingGraph(navController)
            homeGraph(navController, analyticsContext)
            quranGraph(navController)
            contentGraph(navController)
            trackerGraph(navController)
            prayerGraph(navController)
            calendarGraph(navController)
            searchGraph(navController)
            toolsGraph(navController)
            statsGraph(navController)
            aboutGraph(navController)
            settingsGraph(navController)
        }
    }

    // After the NavHost, and below the loading gate — never above it. Composed first, these
    // effects ran while the graph did not exist yet: a widget tap, a worship reminder or an FCM
    // announcement that cold-started the app had already set its pending value in
    // `MainActivity.onCreate`, so the effect fired on the very first frame, reached
    // `navController.graph` and crashed the launch ("You must call setGraph() before calling
    // getGraph()"). PendingEntryEffects also waits for the graph itself, so a future reordering
    // cannot bring the crash back.
    PendingEntryEffects(
        navController = navController,
        pendingQuranSurah = pendingQuranSurah,
        onPendingQuranSurahConsumed = onPendingQuranSurahConsumed,
        pendingIslamicCalendar = pendingIslamicCalendar,
        onPendingIslamicCalendarConsumed = onPendingIslamicCalendarConsumed,
        pendingAnnouncementRoute = pendingAnnouncementRoute,
        onPendingAnnouncementRouteConsumed = onPendingAnnouncementRouteConsumed,
        pendingRoute = pendingRoute,
        onPendingRouteConsumed = onPendingRouteConsumed,
        openUrl = { url ->
            runCatching { analyticsContext.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
        },
    )
}

/**
 * One tab of the bar: which [destination] it is (its route, and the stable key its test tag is
 * built from), what it is called in the reader's language, and its icon.
 */
internal data class BottomNavItem(
    val destination: BottomNavDestination,
    @param:StringRes val label: Int,
    val icon: ImageVector,
)

/**
 * The bar, in [BottomNavDestination] order. The labels were hard-coded English — "Home",
 * "Quran" … — so the bar was the one piece of chrome that never translated.
 */
internal val bottomNavItems: List<BottomNavItem> = BottomNavDestination.entries.map { destination ->
    when (destination) {
        BottomNavDestination.HOME ->
            BottomNavItem(destination, R.string.nav_tab_home, Icons.Default.Home)
        BottomNavDestination.QURAN ->
            BottomNavItem(destination, R.string.quran, Icons.AutoMirrored.Filled.MenuBook)
        BottomNavDestination.TASBIH ->
            BottomNavItem(destination, R.string.nav_tab_tasbih, Icons.Default.TouchApp)
        BottomNavDestination.QIBLA ->
            BottomNavItem(destination, R.string.nav_tab_qibla, Icons.Default.Explore)
        BottomNavDestination.MORE ->
            BottomNavItem(destination, R.string.more, Icons.Default.MoreHoriz)
    }
}
