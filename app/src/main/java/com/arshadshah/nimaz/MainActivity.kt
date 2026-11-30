package com.arshadshah.nimaz

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import com.arshadshah.nimaz.core.navigation.NavGraph
import com.arshadshah.nimaz.core.navigation.LaunchEntries
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.util.InAppUpdateManager
import com.arshadshah.nimaz.data.announcement.AnnouncementPayloadMapper
import com.arshadshah.nimaz.data.audio.AdhanPlaybackService
import com.arshadshah.nimaz.data.audio.QuranAudioManager
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.domain.usecase.AnnouncementUseCases
import com.arshadshah.nimaz.presentation.components.atoms.NimazPatternBackground
import com.arshadshah.nimaz.presentation.components.atoms.ProvideNimazClock
import com.arshadshah.nimaz.presentation.theme.NimazPatternStyle
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.app.AppIdentity
import com.arshadshah.nimaz.presentation.app.LocalAppIdentity
import com.arshadshah.nimaz.presentation.update.LocalAppUpdateController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * App identity, stated once at the composition root.
 *
 * `BuildConfig` and the launcher mipmap are both `:app`-only — a library's `BuildConfig` holds
 * only its own fields, and `nonTransitiveRClass` keeps the application's `R` off a library's
 * classpath — so a feature module cannot read either. See `presentation/app/AppIdentity.kt`.
 */
private val appIdentity = AppIdentity(
    versionName = BuildConfig.VERSION_NAME,
    versionCode = BuildConfig.VERSION_CODE,
    iconRes = R.mipmap.ic_launcher_foreground,
)

@AndroidEntryPoint
@UnstableApi
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var quranAudioManager: QuranAudioManager

    @Inject
    lateinit var announcementUseCases: AnnouncementUseCases

    @Inject
    lateinit var announcementPayloadMapper: AnnouncementPayloadMapper

    @Inject
    lateinit var todayProvider: TodayProvider

    private lateinit var inAppUpdateManager: InAppUpdateManager

    // Receives the result of the Play in-app update confirmation dialog so the
    // manager can fall back to an interactive state if the user cancels. Must be
    // registered before the activity is STARTED, hence a field initializer.
    private val updateFlowLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (::inAppUpdateManager.isInitialized) {
                inAppUpdateManager.onUpdateFlowResult(result.resultCode)
            }
        }

    // Pending surah to navigate to from a Quran audio notification tap. NavGraph
    // observes this and consumes it after navigation.
    private var pendingQuranSurah by mutableStateOf<Int?>(null)

    // Pending Islamic Calendar deep-link from the home-screen Hijri calendar
    // widget. NavGraph observes this, navigates with popUpTo(Home) so system
    // Back returns the user to the home screen rather than dropping out.
    private var pendingIslamicCalendar by mutableStateOf(false)

    // Pending announcement route from a tapped FCM tray notification (cold or
    // warm start). NavGraph resolves it against the allowlist and consumes it.
    private var pendingAnnouncementRoute by mutableStateOf<String?>(null)

    // A destination resolved here from an intent, rather than by NavGraph from a key — today a
    // tapped worship reminder, which opens the screen its Home card opens.
    private var pendingRoute by mutableStateOf<Route?>(null)

    /**
     * Below API 33 the per-app locale is process-local, and a (re)created Activity would build its
     * resources from the device configuration — so a language picked on Android 10–12 never
     * showed until the process restarted (S10). From 33 this is a no-op.
     */
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.arshadshah.nimaz.core.common.LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Keep splash visible until AppInitializer finishes (max 5s timeout).
        // Guard the cast: under instrumented tests the host Application is
        // HiltTestApplication, not NimazApp, so there is no initializer to await —
        // lift the splash immediately so the UI is visible to the test harness.
        val appInitializer = (application as? NimazApp)?.appInitializer
        splashScreen.setKeepOnScreenCondition { appInitializer?.isReady?.value == false }

        // Check if opened from prayer notification - stop adhan if so
        handleIntent(intent)

        // Initialize in-app update manager
        inAppUpdateManager = InAppUpdateManager(this)
        inAppUpdateManager.setUpdateFlowLauncher(updateFlowLauncher)
        inAppUpdateManager.checkForUpdate()

        setContent {
            val themeModeString by settingsRepository.themeMode.collectAsState(initial = "system")
            val dynamicColor by settingsRepository.dynamicColor.collectAsState(initial = false)
            val hapticEnabled by settingsRepository.hapticFeedback.collectAsState(initial = true)
            val animationsEnabled by settingsRepository.animationsEnabled.collectAsState(initial = true)
            val use24HourFormat by settingsRepository.use24HourFormat.collectAsState(initial = false)
            val useHijriPrimary by settingsRepository.useHijriPrimary.collectAsState(initial = false)
            val showIslamicPatterns by settingsRepository.showIslamicPatterns.collectAsState(
                initial = true
            )
            val patternStyleKey by settingsRepository.patternStyle.collectAsState(
                initial = "CORNER_MEDALLION"
            )
            val localeCode by settingsRepository.appLanguage.collectAsState(initial = "en")

            // NONE is "off": if the reader disabled patterns via the legacy boolean,
            // honour that regardless of the stored style so the two can't disagree.
            val patternStyle = NimazPatternStyle.fromKey(patternStyleKey)
                .takeIf { showIslamicPatterns } ?: NimazPatternStyle.NONE

            val themeMode = when (themeModeString) {
                "light" -> ThemeMode.LIGHT
                "dark" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }

            CompositionLocalProvider(
                LocalAppUpdateController provides inAppUpdateManager,
                LocalAppIdentity provides appIdentity,
            ) {
                NimazTheme(
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                    hapticEnabled = hapticEnabled,
                    animationsEnabled = animationsEnabled,
                    use24HourFormat = use24HourFormat,
                    useHijriPrimary = useHijriPrimary,
                    showIslamicPatterns = showIslamicPatterns,
                    patternStyle = patternStyle,
                    localeCode = localeCode
                ) {
                    // One shared, lifecycle-aware ticker for the whole app — the single source
                    // countdowns and clocks read via rememberNow, replacing the per-screen 1s/30s/60s
                    // loops. Installed immediately inside the theme so every screen shares it.
                    ProvideNimazClock {
                        // The app-wide decorative background. Replaces the plain
                        // Surface: it paints the same background colour, then draws
                        // the ornament behind the whole nav graph. Screens show it
                        // through by using NimazScreenScaffold (whose container is
                        // transparent) instead of a bare Scaffold.
                        NimazPatternBackground(
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            NavGraph(
                                pendingQuranSurah = pendingQuranSurah,
                                onPendingQuranSurahConsumed = { pendingQuranSurah = null },
                                pendingIslamicCalendar = pendingIslamicCalendar,
                                onPendingIslamicCalendarConsumed = {
                                    pendingIslamicCalendar = false
                                },
                                pendingAnnouncementRoute = pendingAnnouncementRoute,
                                onPendingAnnouncementRouteConsumed = {
                                    pendingAnnouncementRoute = null
                                },
                                pendingRoute = pendingRoute,
                                onPendingRouteConsumed = { pendingRoute = null },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // The midnight timer behind `todayChanges` does not run while the phone sleeps (P2);
        // coming back to the foreground is when a screen left open overnight must hear the date.
        todayProvider.recheck()
    }

    override fun onResume() {
        super.onResume()
        // Check for stalled updates (download completed while app was in background)
        if (::inAppUpdateManager.isInitialized) {
            inAppUpdateManager.checkForStalledUpdate()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::inAppUpdateManager.isInitialized) {
            inAppUpdateManager.cleanup()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /**
     * Handle intents from external entry points:
     * - Prayer notification → stop adhan playback.
     * - Quran audio notification → deep-link to the playing surah.
     * - Hijri calendar widget → deep-link to the Islamic Calendar screen.
     * - Worship reminder notification → the screen that reminder is about.
     * - FCM announcement notification tap → persist the announcement so the
     *   Home banner shows, and deep-link to its route if it names one.
     */
    private fun handleIntent(intent: Intent?) {
        val entries = LaunchEntries.read(intent, announcementPayloadMapper)

        entries.announcement?.let { announcement ->
            lifecycleScope.launch { announcementUseCases.setAnnouncement(announcement) }
            // Tapping the notification implies intent to act — navigate when a route is
            // present; otherwise land on Home with the banner showing.
            announcement.route?.let { pendingAnnouncementRoute = it }
        }
        if (entries.stopAdhan) AdhanPlaybackService.stopAdhan(this)
        if (entries.openPlayingSurah) {
            val surah = quranAudioManager.audioState.value.currentSurahNumber
            if (surah > 0) pendingQuranSurah = surah
        }
        entries.worshipDestination?.let { pendingRoute = it }
        if (entries.openIslamicCalendar) pendingIslamicCalendar = true
    }
}
