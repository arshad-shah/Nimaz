package com.arshadshah.nimaz.core.init

import kotlinx.coroutines.CancellationException
import android.content.Context
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.core.monitoring.PerfMonitor
import com.arshadshah.nimaz.core.common.ApplicationScope
import com.arshadshah.nimaz.core.common.LocaleHelper
import com.arshadshah.nimaz.core.util.PrayerRescheduler
import com.arshadshah.nimaz.data.announcement.AnnouncementBootstrap
import com.arshadshah.nimaz.data.audio.AdhanAudioManager
import com.arshadshah.nimaz.data.audio.AdhanDownloadService
import com.arshadshah.nimaz.data.audio.AdhanSound
import com.arshadshah.nimaz.data.local.user.UserDataMigrator
import com.arshadshah.nimaz.core.datastore.PreferencesDataStore
import com.arshadshah.nimaz.data.widget.WidgetDataWatcher
import com.arshadshah.nimaz.data.widget.WidgetSettingsWatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

@Singleton
class AppInitializer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesDataStore: PreferencesDataStore,
    private val prayerRescheduler: PrayerRescheduler,
    private val adhanAudioManager: AdhanAudioManager,
    private val announcementBootstrap: AnnouncementBootstrap,
    private val userDataMigrator: UserDataMigrator,
    private val widgetSettingsWatcher: WidgetSettingsWatcher,
    private val widgetDataWatcher: WidgetDataWatcher,
    /**
     * Start-up outlives the Activity that asked for it, so it runs on the process scope rather
     * than one built here — which also lets a test drive it with a `TestScope` instead of
     * polling `isReady` on a real thread.
     */
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val fullStarted = AtomicBoolean(false)

    /** Started on first access; `lazy` is synchronized, so it starts exactly once. */
    private val processWork: Deferred<Unit> by lazy {
        scope.async {
            applySavedLocale()
            migratePreferences()
        }
    }

    /**
     * What every process start needs, Activity or not: the saved language (below API 33 the
     * per-app locale is process-local, and a receiver's notification text is resolved through
     * it) and the one-shot preference migration that the receiver's reads depend on.
     *
     * An alarm, a widget update or a push starts the process several times a day with no screen.
     * Each of those used to run all of [initialize] — a full alarm re-arm racing the alarm being
     * handled, an FCM topic sign-up, the adhan download check and the user-data migration (D9).
     * `NimazApp` calls this from `onCreate` and [initialize] only when the first Activity is
     * created. Idempotent.
     */
    fun initializeProcess() {
        processWork
    }

    /**
     * Everything else, for a start that shows a screen. Runs [initializeProcess] first if it has
     * not run, waits for it inside the startup budget, and is idempotent.
     */
    fun initialize() {
        if (!fullStarted.compareAndSet(false, true)) return
        initializeProcess()
        // Outside the timed block: they start long-lived collections rather than doing work, so
        // they neither delay startup nor should be cancelled when startup runs long.
        widgetSettingsWatcher.start()
        widgetDataWatcher.start()
        scope.launch {
            val startMs = System.currentTimeMillis()
            var timedOut = false
            val perfTrace = PerfMonitor.newTrace(PerfMonitor.Traces.APP_INITIALIZE)
            try {
                withTimeout(5_000L.milliseconds) {
                    // Language and the preference migration, which must land before anything
                    // reads a preference or draws a string.
                    processWork.await()
                    val notificationTask = async { scheduleInitialNotifications() }
                    val adhanTask = async { downloadDefaultAdhanIfNeeded() }
                    // FCM announcements: create the Updates channel + (re-)subscribe
                    // to the topic each launch. Internally guarded, never throws.
                    val announcementTask = async { announcementBootstrap.initialize() }
                    // A person's data, out of the content database and into their own, once.
                    // Awaited rather than fire-and-forget for two reasons: the reader and the
                    // bookmark lists read the user database as soon as the UI starts, and a
                    // half-copied database on screen would look like data loss even though it is
                    // not — and until this reports success, ContentArtifactInstaller holds off
                    // replacing the content database, because those legacy rows are still the
                    // only copy.
                    val userDataTask = async { userDataMigrator.migrateIfNeeded() }

                    notificationTask.await()
                    adhanTask.await()
                    announcementTask.await()
                    userDataTask.await()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                // Timeout or other failure — report it but proceed to UI anyway
                timedOut = e is kotlinx.coroutines.TimeoutCancellationException
                CrashReporter.recordException(e)
                AppAnalytics.logError(
                    domain = "app_init",
                    type = e.javaClass.simpleName,
                    message = e.message,
                )
            } finally {
                _isReady.value = true
                PerfMonitor.stop(
                    perfTrace,
                    attributes = mapOf("timed_out" to timedOut.toString()),
                )
                AppAnalytics.logAppInit(
                    durationMs = System.currentTimeMillis() - startMs,
                    timedOut = timedOut,
                )
                // Capture the current notification-delivery prerequisites so the
                // population-level "do notifications work?" question is answerable.
                AppAnalytics.logDiagnostics(context)
            }
        }
    }

    private suspend fun applySavedLocale() {
        try {
            val langCode = preferencesDataStore.appLanguage.first()
            AppAnalytics.setUserProperty(
                AppAnalytics.UserProperty.APP_LANGUAGE,
                langCode.ifEmpty { "en" })
            // On 13+ a language picked in system Settings wins and is stored; otherwise the
            // stored choice is applied. "en" is the resources' default and needs no applying.
            val effective = LocaleHelper.reconcile(context, langCode.takeUnless { it == "en" } ?: "")
            if (effective.isNotEmpty() && effective != langCode) {
                preferencesDataStore.setAppLanguage(effective)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            AppAnalytics.logError("app_init", e.javaClass.simpleName, e.message)
        }
    }

    private suspend fun migratePreferences() {
        try {
            // Carry an existing install onto the per-prayer alert style and reminder before
            // anything reads them. Runs at most once; a no-op on every start after that.
            preferencesDataStore.migratePrayerNotificationPreferences()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            AppAnalytics.logError("preference_migration", e.javaClass.simpleName, e.message)
        }
    }

    private suspend fun scheduleInitialNotifications() {
        try {
            val prefs = preferencesDataStore.userPreferences.first()
            AppAnalytics.setUserProperty(
                AppAnalytics.UserProperty.NOTIFICATIONS_ENABLED,
                prefs.prayerNotificationsEnabled.toString(),
            )
            AppAnalytics.setUserProperty(
                AppAnalytics.UserProperty.LOCATION_SET,
                (prefs.latitude != 0.0 || prefs.longitude != 0.0).toString(),
            )
            if (prefs.latitude != 0.0 && prefs.longitude != 0.0) {
                // The same path the reboot and midnight re-arm take, so launch computes the
                // alarms from every setting — method, Asr rule, adjustments, Friday reminder —
                // rather than the subset this used to pass (S1).
                prayerRescheduler.rescheduleToday()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            AppAnalytics.logError("notification_scheduling", e.javaClass.simpleName, e.message)
        }
    }

    private fun downloadDefaultAdhanIfNeeded() {
        try {
            adhanAudioManager.cleanupTempFiles()
            adhanAudioManager.invalidateStaleDownloads()

            val defaultSound = AdhanSound.MISHARY
            val beepReady = adhanAudioManager.isDownloaded(AdhanSound.SIMPLE_BEEP, false)

            if (!adhanAudioManager.isFullyDownloaded(defaultSound) || !beepReady) {
                AdhanDownloadService.downloadDefault(context)
            }
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            AppAnalytics.logError("adhan_download", e.javaClass.simpleName, e.message)
        }
    }
}
