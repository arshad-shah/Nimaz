package com.arshadshah.nimaz.core.util

import kotlinx.coroutines.CancellationException
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.domain.usecase.notification.RescheduleNotificationsUseCase
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Re-arms today's prayer notifications from the current preferences.
 *
 * Extracted from [BootReceiver], where it existed twice. `reschedulePrayerNotifications` and
 * `markMissedPrayersAndReschedule` were the same twenty-odd lines — read seven preferences, call
 * `scheduleTodaysPrayerNotifications` with all of them — and were collapsed into one method once
 * the only difference between them (marking past prayers missed on a date change) was removed.
 *
 * It is a class rather than a private helper because of what depends on it: after a reboot,
 * **nothing re-arms an alarm except this**. If it regresses, prayer notifications simply stop,
 * and they stop *silently* — there is no crash, no error state, and no screen that shows an
 * alarm was expected. A user notices weeks later, if at all. `BootReceiver` is 851 lines with a
 * `BroadcastReceiver` at the top of it and cannot be unit-tested; this can.
 *
 * It delegates to [RescheduleNotificationsUseCase], the one place that reads **every** value
 * the scheduler needs. It used to build the call itself from seven preferences and leave the
 * calculation method, Asr rule, high-latitude rule and per-prayer adjustments to the port's
 * defaults, so after every reboot and every midnight the alarms were computed with MWL and
 * Standard Asr whatever the user had chosen (S1). What it adds is the receiver's contract: a
 * failure is reported and swallowed, and the outcome comes back as a Boolean.
 */
@Singleton
class PrayerRescheduler @Inject constructor(
    private val rescheduleNotifications: RescheduleNotificationsUseCase,
) {

    /**
     * Re-arm today's notifications.
     *
     * It used to take a `markPastAsMissed` flag, true on a date change, which rewrote every
     * prayer the user had not logged into a `missed` record — and those records were what the
     * qada list read. Confirming a prayer missed is now something only the user does, from the
     * tracker's review banner. Rescheduling and record-keeping are separate concerns and this
     * only does the first.
     *
     * @return true when the reschedule completed. Failures are reported and swallowed — a
     *   receiver has nowhere to propagate to, and crashing on boot is worse than one missed
     *   re-arm — so the return value exists for tests and callers that want to know.
     */
    suspend fun rescheduleToday(): Boolean = try {
        rescheduleNotifications()
        true
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (e: Exception) {
        CrashReporter.log("prayer reschedule failed")
        CrashReporter.recordException(e)
        false
    }
}
