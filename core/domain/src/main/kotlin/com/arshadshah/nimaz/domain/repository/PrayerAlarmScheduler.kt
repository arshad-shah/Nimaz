package com.arshadshah.nimaz.domain.repository

import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerType

/**
 * Arms today's prayer alarms.
 *
 * A seam of the same kind as [WidgetRefresher] and [CompassSensors]: the domain says *what*
 * should be scheduled, in domain terms, and the Android layer owns *how* — `AlarmManager`,
 * `PendingIntent`, notification channels and the rest.
 *
 * It exists because `RescheduleNotificationsUseCase` constructor-injected the concrete
 * `core.util.PrayerNotificationScheduler`, which pulls in `AlarmManager`, `Context`,
 * `NotificationCompat`, `R` and `@ApplicationContext`. That made the domain layer depend on
 * Android *transitively* — invisible to an import census of `domain/`, but fatal to compiling
 * the domain layer as a plain JVM module. Only the direction of the arrow changes here; the
 * implementation stays exactly where it was.
 *
 * **No parameter has a default, on purpose.** They used to (MWL, Standard Asr, no adjustments,
 * Friday reminder off), and two of the three callers — the reboot/midnight re-arm and the launch
 * re-arm — silently took them: a Hanafi user's Asr alert fired up to an hour early, per-prayer
 * minute adjustments were dropped, and every app open cancelled the Jumu'ah reminder (S1). Every
 * caller now goes through `RescheduleNotificationsUseCase`, which reads each value from settings,
 * and a new caller that forgets one is a compile error rather than a wrong alarm.
 *
 * **The calculation inputs arrive as one [PrayerCalculationSettings]** (#717), the snapshot
 * `PrayerRepository.observeCalculationSettings()` produces for Home and the widgets. It used to be
 * six scalars — latitude, longitude, method, school, high-latitude rule, adjustments — that
 * `RescheduleNotificationsUseCase` re-read from preferences by hand, and the implementation fed
 * them straight to `PrayerTimeCalculator` in three places. Any change to how a setting is parsed,
 * defaulted or resolved landed in the repository only, and the adhan fired at a different minute
 * from the one Home showed. The implementation now computes every time through
 * `PrayerRepository.getDaySchedule` / `getSunnahNightTimes` under this snapshot, so there is one
 * settings path and one calculation entry point.
 */
interface PrayerAlarmScheduler {

    /**
     * Schedule (or cancel) every prayer alarm for today from the values given.
     *
     * @param calculationSettings the reader's resolved calculation settings. A
     *   [fallback][com.arshadshah.nimaz.domain.model.ResolvedLocation.isFallback] location means
     *   none was set: no prayer alarm is armed for a city the reader is not in.
     * @param enabledPrayers null means "every prayer", which is what the pre-per-prayer-toggle
     *   callers meant; an empty set means none.
     * @param preReminders lead time in minutes per prayer. A prayer absent from the map gets no
     *   pre-reminder — that is how "off" is expressed, rather than a zero offset.
     */
    suspend fun scheduleTodaysPrayerNotifications(
        calculationSettings: PrayerCalculationSettings,
        notificationsEnabled: Boolean,
        enabledPrayers: Set<PrayerType>?,
        preReminders: Map<PrayerType, Int>,
        fridayReminderEnabled: Boolean,
        fridayReminderMinutes: Int,
    )

    /**
     * Tear every armed prayer alarm down.
     *
     * Added in PR 21 of #551, when `SettingsScreen` left `:app`: turning notifications off in
     * settings has to cancel what is already armed, and the concrete scheduler cannot travel — one
     * `AppR.drawable` reference pins it. Alarm lifecycle, so it belongs on this port; the two
     * *test*-notification calls the same screen makes do not, and are [PrayerNotificationTester].
     */
    fun cancelAllPrayerNotifications()
}
