package com.arshadshah.nimaz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.domain.repository.settings.AppChromeSettings
import com.arshadshah.nimaz.domain.repository.settings.AppSettings
import com.arshadshah.nimaz.presentation.theme.NimazPatternStyle
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take

/**
 * Everything the composition root needs to draw the app's chrome — the theme, the ornament,
 * feedback, the clock and the language — as one value.
 *
 * The defaults are what `MainActivity` showed before the preferences had loaded, and what it
 * falls back to if they cannot be read.
 */
data class AppChromeState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val hapticEnabled: Boolean = true,
    val animationsEnabled: Boolean = true,
    val use24HourFormat: Boolean = false,
    val useHijriPrimary: Boolean = false,
    val showIslamicPatterns: Boolean = true,
    /** Already resolved: [NimazPatternStyle.NONE] whenever [showIslamicPatterns] is off. */
    val patternStyle: NimazPatternStyle = NimazPatternStyle.CORNER_MEDALLION,
    val localeCode: String = "en",
)

/**
 * The composition root's ViewModel: reads the [AppChromeSettings] seam and exposes one
 * [AppChromeState].
 *
 * `MainActivity` used to inject the whole `SettingsRepository` and collect nine of its flows with
 * `collectAsState`, which kept them running while the app sat in the background and left the
 * string-to-theme mapping untestable inside `setContent`. The mapping lives here now, and the
 * activity collects the result with `collectAsStateWithLifecycle`.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    settings: AppChromeSettings,
    appSettings: AppSettings,
    telemetry: Telemetry,
) : ViewModel() {

    /**
     * The `NavHost`'s start destination: null until the first-run flag has been read, then
     * [Route.Home] or [Route.Onboarding] — **decided once** and never changed for the life of
     * this ViewModel (which outlives configuration changes).
     *
     * Once, because a `NavHost` handed a different start destination rebuilds its graph and
     * throws away the back stack. Finishing onboarding therefore does *not* move the start
     * destination: Onboarding pops itself onto Home, and the tab switches pop to `Route.Home`
     * by name (`navigateToTab`) rather than to the graph's start, which is what used to stack
     * every tab through the whole first session.
     *
     * It replaces an activity-scoped `OnboardingViewModel` that `NavGraph` used only for this
     * read — a second instance of the screen's own ViewModel, which re-ran its permission checks
     * and could never hear the onboarding screen's instance finish.
     *
     * `Lazily` rather than `WhileSubscribed`: the upstream is `take(1)`, and a re-subscription
     * after the app sat in the background would re-read the flag and could hand a running
     * `NavHost` a new start destination.
     */
    val startDestination: StateFlow<Route?> = appSettings.onboardingCompleted
        .take(1)
        .map<Boolean, Route?> { completed -> if (completed) Route.Home else Route.Onboarding }
        // An unreadable preference file shows onboarding again rather than a blank screen —
        // the same fallback the old OnboardingViewModel read had.
        .catchAndReport(telemetry, "app", "load_onboarding_status") { emit(Route.Onboarding) }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val state: StateFlow<AppChromeState> = combine(
        combine(
            settings.themeMode,
            settings.dynamicColor,
            settings.hapticFeedback,
            settings.animationsEnabled,
            settings.use24HourFormat,
        ) { theme, dynamic, haptic, animations, use24Hour ->
            AppChromeState(
                themeMode = themeModeOf(theme),
                dynamicColor = dynamic,
                hapticEnabled = haptic,
                animationsEnabled = animations,
                use24HourFormat = use24Hour,
            )
        },
        combine(
            settings.useHijriPrimary,
            settings.showIslamicPatterns,
            settings.patternStyle,
            settings.appLanguage,
        ) { hijriPrimary, showPatterns, styleKey, language ->
            Ornament(hijriPrimary, showPatterns, styleKey, language)
        },
    ) { display, ornament ->
        display.copy(
            useHijriPrimary = ornament.useHijriPrimary,
            showIslamicPatterns = ornament.showIslamicPatterns,
            // NONE is "off": if the reader disabled patterns via the legacy boolean, honour that
            // regardless of the stored style so the two can't disagree.
            patternStyle = NimazPatternStyle.fromKey(ornament.patternStyleKey)
                .takeIf { ornament.showIslamicPatterns } ?: NimazPatternStyle.NONE,
            localeCode = ornament.localeCode,
        )
    }
        .catchAndReport(telemetry, "app", "load_chrome_settings") { emit(AppChromeState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppChromeState())

    private data class Ornament(
        val useHijriPrimary: Boolean,
        val showIslamicPatterns: Boolean,
        val patternStyleKey: String,
        val localeCode: String,
    )

    private companion object {
        fun themeModeOf(stored: String): ThemeMode = when (stored) {
            "light" -> ThemeMode.LIGHT
            "dark" -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }
}
