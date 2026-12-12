package com.arshadshah.nimaz.domain.usecase.khatam

import com.arshadshah.nimaz.domain.model.KhatamReminder
import com.arshadshah.nimaz.domain.repository.settings.KhatamReminderSettings
import com.arshadshah.nimaz.domain.usecase.notification.RescheduleNotificationsUseCase
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * The khatam form's handle on the daily khatam reminder.
 *
 * The form used to save its Reminder switch and time onto the khatam row, where nothing read
 * them: the alarm is armed from the global preference that Settings › Notifications › Weekly
 * edits, so a reminder switched on in the form never fired (#700). Now both screens edit that one
 * preference, and a change re-arms the alarm the same way the settings screen does.
 */
class KhatamReminderUseCases @Inject constructor(
    private val settings: KhatamReminderSettings,
    private val rescheduleNotifications: RescheduleNotificationsUseCase,
) {
    /** The reminder as it is stored now. */
    suspend fun current(): KhatamReminder = KhatamReminder(
        enabled = settings.khatamReminderEnabled.first(),
        time = settings.khatamReminderTime.first(),
    )

    /**
     * Stores [reminder] and re-arms the alarm. Does nothing when it is what is already stored,
     * so saving a form whose reminder was left alone costs no rebuild of every alarm.
     */
    suspend fun set(reminder: KhatamReminder) {
        val stored = current()
        if (stored == reminder) return
        if (stored.enabled != reminder.enabled) settings.setKhatamReminderEnabled(reminder.enabled)
        if (stored.time != reminder.time) settings.setKhatamReminderTime(reminder.time)
        rescheduleNotifications()
    }
}
