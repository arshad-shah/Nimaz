package com.arshadshah.nimaz.domain.usecase.notification

import com.arshadshah.nimaz.core.common.IoDispatcher
import com.arshadshah.nimaz.domain.repository.PrayerAlarmScheduler
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.repository.enabledPrayerTypes
import com.arshadshah.nimaz.domain.repository.preReminderMinutesByPrayer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Re-arms today's prayer alarms from **what is persisted**, never from a ViewModel's state.
 *
 * This lived in `SettingsViewModel.rescheduleNotifications()` and built its alarm set from
 * `_notificationState.value` and `_prayerState.value` — two one-shot snapshots taken by
 * `loadSettings()` at construction. `hiltViewModel()` scopes to the nav back-stack entry, so
 * Notification Settings, Prayer Settings and Appearance each run their **own** instance, and a
 * snapshot taken by one goes stale the moment another writes.
 *
 * That produced an alarm the user had switched off:
 *
 *  1. Open Prayer Settings — instance B snapshots `ishaNotification = true`.
 *  2. Go to Notification Settings — instance A. Turn Isha off. DataStore is now `false`.
 *  3. Back to Prayer Settings, change the Asr juristic method. That calls reschedule on **B**,
 *     whose snapshot still says `true` — and the Isha adhan is re-armed.
 *
 * There was a second way in with the same root cause. `loadSettings()` does ~40 sequential
 * `.first()` reads, and until it finishes the state holds its **defaults** — notifications on,
 * every prayer except sunrise on. A user with notifications globally off who tapped the
 * calculation-method row on the frame the screen appeared scheduled a full day of alarms.
 *
 * Reading DataStore here closes both, and being a use case means no ViewModel can reintroduce
 * either by passing its own state in — there is nothing to pass.
 *
 * **The calculation settings are the repository's, not a re-read** (#717). This used to rebuild
 * them from `userPreferences` plus six `xxxAdjustment.first()` reads and its own
 * `CalculationMethod.fromString` / `HighLatitudeRule.fromString` calls — a second copy of
 * `PrayerRepository.observeCalculationSettings()`, which is what Home and the widgets read. The
 * next change to how a setting is parsed or defaulted would have landed in one copy, and the adhan
 * would have fired at a different minute from the one on screen. One snapshot, taken here, is
 * passed whole.
 */
class RescheduleNotificationsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val prayerRepository: PrayerRepository,
    private val scheduler: PrayerAlarmScheduler,
    /**
     * Where the scheduler call runs. It is blocking — `AlarmManager` IPC per alarm — and the
     * settings screens call this from the main thread, so toggling a switch stalled a frame for
     * every rebuild (S11). Injected rather than `Dispatchers.IO`, which a secondary constructor
     * used to hard-code, so a test of a caller can keep the whole re-arm on its own scheduler.
     */
    @IoDispatcher private val dispatcher: CoroutineDispatcher,
) {

    suspend operator fun invoke() {
        val calculationSettings = prayerRepository.observeCalculationSettings().first()

        withContext(dispatcher) {
            scheduler.scheduleTodaysPrayerNotifications(
                calculationSettings = calculationSettings,
                notificationsEnabled = settingsRepository.prayerNotificationsEnabled.first(),
                // `enabledPrayerTypes()` already existed beside `preReminderMinutesByPrayer()` and
                // reads the same six flags off the repository — BootReceiver has been using it all
                // along. The ViewModel built its own set from state instead.
                enabledPrayers = settingsRepository.enabledPrayerTypes(),
                preReminders = settingsRepository.preReminderMinutesByPrayer(),
                fridayReminderEnabled = settingsRepository.fridayReminderEnabled.first(),
                fridayReminderMinutes = settingsRepository.fridayReminderMinutes.first(),
            )
        }
    }
}
