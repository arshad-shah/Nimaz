package com.arshadshah.nimaz.presentation.screens.settings

import android.content.Context
import com.arshadshah.nimaz.core.common.LocaleHelper
import kotlin.system.exitProcess
import android.content.Intent
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.navigation.taggedComposable
import com.arshadshah.nimaz.presentation.screens.adaptive.AdaptiveSettingsScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuaSettingsScreen
import com.arshadshah.nimaz.presentation.screens.quran.SelectReciterScreen
import com.arshadshah.nimaz.presentation.screens.quran.SelectTranslationScreen
import com.arshadshah.nimaz.presentation.screens.hadith.HadithSettingsScreen

/**
 * The 16 Settings destinations — every settings screen, including the notification and worship trees.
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
fun NavGraphBuilder.settingsGraph(navController: NavController) {
    // Dua and hadith *display* settings. Their screens sit in `screens/dua` and `screens/hadith`
    // but they are settings screens: both drive `SettingsViewModel` and dispatch `SettingsEvent`,
    // so by the rule this migration follows — **the module boundary follows the ViewModel axis,
    // not the `screens/` axis** — they belong to the settings feature, not to `:feature:content`.
    // PR 17 of #551 registered them here rather than in `contentGraph` for that reason; they go
    // to `:feature:settings` with `SettingsViewModel` in PR 21.
    taggedComposable<Route.DuaSettings>(ScreenTags.DuaSettings) {
        DuaSettingsScreen(onNavigateBack = { navController.popBackStack() })
    }

    // Reciter and translation pickers. Same rule as the dua and hadith settings screens above:
    // both drive `SettingsViewModel` and dispatch `SettingsEvent`, so they belong to the settings
    // feature, not to `:feature:quran` whose `screens/quran` directory they sit in. All four move
    // together in PR 21.
    taggedComposable<Route.SelectReciter>(ScreenTags.SelectReciter) {
        SelectReciterScreen(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    taggedComposable<Route.SelectTranslation>(ScreenTags.SelectTranslation) {
        SelectTranslationScreen(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    taggedComposable<Route.HadithSettings>(ScreenTags.HadithSettings) {
        HadithSettingsScreen(onNavigateBack = { navController.popBackStack() })
    }

    taggedComposable<Route.SettingsZakat>(ScreenTags.SettingsZakat) {
        ZakatSettingsScreen(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    // Settings
    taggedComposable<Route.Settings>(ScreenTags.Settings) {
        val context = androidx.compose.ui.platform.LocalContext.current
        AdaptiveSettingsScreen(
            onNavigate = { navController.navigate(it) },
            onBack = { navController.popBackStack() },
            onRestartApp = { restartApp(context) },
        )
    }

    taggedComposable<Route.SettingsPrayerCalculation>(ScreenTags.SettingsPrayerCalculation) {
        PrayerSettingsScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToNotifications = { navController.navigate(Route.SettingsNotifications) },
            onOpenHelp = { navController.navigate(it) },
        )
    }

    taggedComposable<Route.PrayerTimesHelp>(ScreenTags.PrayerTimesHelp) { backStackEntry ->
        PrayerTimesHelpScreen(
            section = backStackEntry.toRoute<Route.PrayerTimesHelp>().section,
            onNavigateBack = { navController.popBackStack() },
        )
    }

    taggedComposable<Route.SettingsNotifications>(ScreenTags.SettingsNotifications) {
        NotificationSettingsScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToPrayers = { navController.navigate(Route.SettingsNotificationsPrayers) },
            onNavigateToWorshipReminders = { navController.navigate(Route.SettingsWorshipReminders) },
            onNavigateToWeekly = { navController.navigate(Route.SettingsNotificationsWeekly) },
            onNavigateToSound = { navController.navigate(Route.SettingsNotificationsSound) },
            onNavigateToDiagnostics = { navController.navigate(Route.SettingsNotificationsDiagnostics) },
        )
    }

    taggedComposable<Route.SettingsWorshipReminders>(
        ScreenTags.SettingsWorshipReminders
    ) {
        WorshipRemindersScreen(onNavigateBack = { navController.popBackStack() })
    }

    taggedComposable<Route.SettingsNotificationsPrayers>(
        ScreenTags.SettingsNotificationsPrayers
    ) {
        PrayerNotificationsScreen(onNavigateBack = { navController.popBackStack() })
    }

    taggedComposable<Route.SettingsNotificationsWeekly>(
        ScreenTags.SettingsNotificationsWeekly
    ) {
        NotificationWeeklyScreen(onNavigateBack = { navController.popBackStack() })
    }

    taggedComposable<Route.SettingsNotificationsSound>(
        ScreenTags.SettingsNotificationsSound
    ) {
        NotificationSoundScreen(onNavigateBack = { navController.popBackStack() })
    }

    taggedComposable<Route.SettingsNotificationsDiagnostics>(
        ScreenTags.SettingsNotificationsDiagnostics
    ) {
        NotificationDiagnosticsScreen(onNavigateBack = { navController.popBackStack() })
    }

    taggedComposable<Route.SettingsAppearance>(ScreenTags.SettingsAppearance) {
        AppearanceSettingsScreen(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    taggedComposable<Route.SettingsLanguage>(ScreenTags.SettingsLanguage) {
        val context = androidx.compose.ui.platform.LocalContext.current
        LanguageScreen(
            onNavigateBack = { navController.popBackStack() },
            onLanguageApplied = { showAppliedLanguage(context) },
        )
    }

    taggedComposable<Route.SettingsLocation>(ScreenTags.SettingsLocation) {
        LocationScreen(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    taggedComposable<Route.SettingsQuran>(ScreenTags.SettingsQuran) {
        QuranSettingsScreen(
            onNavigateBack = { navController.popBackStack() },
            onNavigateToSelectReciter = { navController.navigate(Route.SelectReciter) },
            onNavigateToSelectTranslation = {
                navController.navigate(Route.SelectTranslation)
            }
        )
    }

    taggedComposable<Route.SettingsWidgets>(ScreenTags.SettingsWidgets) {
        WidgetsScreen(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    taggedComposable<Route.SettingsSync>(ScreenTags.SettingsSync) {
        com.arshadshah.nimaz.presentation.screens.settings.SyncScreen(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    taggedComposable<Route.SearchSettings>(ScreenTags.SearchSettings) {
        SearchSettingsScreen(
            onNavigateBack = { navController.popBackStack() }
        )
    }
}

/**
 * Show a language that has just been applied. From API 33 `LocaleManager` recreates every
 * Activity itself; below it nothing does, so the Activity is recreated here — and
 * `MainActivity.attachBaseContext` wraps the new one in the chosen locale (`LocaleHelper.wrap`).
 * A recreate rather than [restartApp]: the back stack and the screen the user is on survive.
 */
internal fun showAppliedLanguage(context: Context) {
    if (!LocaleHelper.needsManualRecreate) return
    var current: Context? = context
    while (current is android.content.ContextWrapper) {
        if (current is Activity) {
            current.recreate()
            return
        }
        current = current.baseContext
    }
}

/**
 * Relaunch the process, so a language change takes effect everywhere at once.
 *
 * Lived in `NavGraph.kt` as an `internal` helper until PR 21 of #551; this graph was always its
 * only caller, and `internal` meant it could not follow the screen out of `:app` on its own. It
 * names no `:app` type — it asks the package manager which Activity is the launcher, the same
 * inversion the widgets use — so it travels as-is.
 */
internal fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
    intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
    if (context is Activity) {
        context.finish()
    }
    exitProcess(0)
}
