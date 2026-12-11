package com.arshadshah.nimaz.domain.repository

import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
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
 */
interface PrayerAlarmScheduler {

    /**
     * Schedule (or cancel) every prayer alarm for today from the values given.
     *
     * @param enabledPrayers null means "every prayer", which is what the pre-per-prayer-toggle
     *   callers meant; an empty set means none.
     * @param preReminders lead time in minutes per prayer. A prayer absent from the map gets no
     *   pre-reminder — that is how "off" is expressed, rather than a zero offset.
     */
    suspend fun scheduleTodaysPrayerNotifications(
        latitude: Double,
        longitude: Double,
        notificationsEnabled: Boolean,
        enabledPrayers: Set<PrayerType>?,
        preReminders: Map<PrayerType, Int>,
        calculationMethod: CalculationMethod,
        asrCalculation: AsrCalculation,
        highLatitudeRule: HighLatitudeRule?,
        adjustments: Map<PrayerType, Int>,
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
