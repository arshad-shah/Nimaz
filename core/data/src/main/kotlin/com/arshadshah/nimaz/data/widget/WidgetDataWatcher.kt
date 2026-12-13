package com.arshadshah.nimaz.data.widget

import com.arshadshah.nimaz.core.common.ApplicationScope
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.domain.repository.KhatamRepository
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.domain.repository.WidgetRefresher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Redraws the prayer-tracker and khatam widgets when the rows they draw change.
 *
 * The data-side twin of [WidgetSettingsWatcher]. Only `HomeViewModel.setPrayerStatus` pushed the
 * tracker widget: the Prayer Tracker screen, a qada make-up and a sync restore write the same
 * table and pushed nothing, and nothing ever pushed the khatam widget, so both waited for their
 * thirty-minute periodic worker (#716). Observing the flows rather than hooking each writer is
 * what makes that complete — the next screen that writes a prayer record gets this for free.
 *
 * Today's records come from `getTodayPrayerRecords`, which follows the date across midnight, so
 * the watcher never keeps watching yesterday. The first emission of each flow is dropped: it is
 * the state the widgets were already drawn from at launch.
 */
@Singleton
class WidgetDataWatcher @Inject constructor(
    private val prayerRepository: PrayerRepository,
    private val khatamRepository: KhatamRepository,
    private val widgetRefresher: WidgetRefresher,
    /** The collections live as long as the process, so they run on the process scope. */
    @ApplicationScope private val scope: CoroutineScope,
) {

    fun start() {
        watch("prayer records", prayerRepository.getTodayPrayerRecords()) {
            widgetRefresher.refreshPrayerTracker()
        }
        watch("active khatam", khatamRepository.observeActiveKhatam()) {
            widgetRefresher.refreshKhatam()
        }
    }

    private fun <T> watch(what: String, source: Flow<T>, refresh: () -> Unit) {
        scope.launch {
            source
                .distinctUntilChanged()
                .drop(1)
                .catch { e ->
                    // A widget that stays stale is worth reporting and not worth crashing over.
                    CrashReporter.log("WidgetDataWatcher stopped watching $what")
                    CrashReporter.recordException(e)
                }
                .collect { refresh() }
        }
    }
}
