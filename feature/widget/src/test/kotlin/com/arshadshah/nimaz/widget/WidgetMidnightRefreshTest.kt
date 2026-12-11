package com.arshadshah.nimaz.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.arshadshah.nimaz.widget.hijridate.HijriDateWidgetReceiver
import com.arshadshah.nimaz.widget.prayertracker.PrayerTrackerWidgetReceiver
import com.google.common.truth.Truth.assertThat
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * D7: the date-bound widgets refresh at local midnight.
 *
 * Their periodic workers run every 30 minutes to a few hours, so for up to that long after
 * midnight the prayer tracker showed yesterday's weekday and ticks, and a tap on it marked a
 * prayer for the new day while the widget still drew the old one. The only midnight alarm the app
 * had was `PrayerNotificationScheduler`'s, which is armed only while prayer notifications are on
 * and a location is set, and which never touched the widgets.
 */
@RunWith(RobolectricTestRunner::class)
class WidgetMidnightRefreshTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alarmManager get() = context.getSystemService(AlarmManager::class.java)

    private fun midnightAlarms() = shadowOf(alarmManager).scheduledAlarms.filter {
        shadowOf(it.operation).savedIntent.action == WidgetUpdateScheduler.ACTION_MIDNIGHT_REFRESH
    }

    private fun place(receiver: Class<*>, id: Int) {
        shadowOf(AppWidgetManager.getInstance(context))
            .bindAppWidgetId(id, ComponentName(context, receiver))
    }

    @Before
    fun initWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    @Suppress("DEPRECATION") // ShadowAlarmManager exposes trigger time and type only as fields.
    @Test
    fun `the refresh is armed for the next local midnight`() {
        val zone = ZoneId.of("Europe/Berlin")
        val lateEvening = ZonedDateTime.of(2026, 8, 10, 23, 40, 0, 0, zone)

        WidgetUpdateScheduler.scheduleMidnightRefresh(context, now = lateEvening)

        val alarm = midnightAlarms().single()
        val midnight = ZonedDateTime.of(2026, 8, 11, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertThat(alarm.triggerAtTime).isEqualTo(midnight)
        // Wall-clock, not elapsed time: midnight is a time of day. Non-waking: a widget nobody
        // is looking at can wait for the screen to come on.
        assertThat(alarm.type).isEqualTo(AlarmManager.RTC)
    }

    @Test
    fun `re-arming replaces the alarm rather than stacking another`() {
        val now = ZonedDateTime.of(2026, 8, 10, 9, 0, 0, 0, ZoneId.of("UTC"))

        repeat(3) { WidgetUpdateScheduler.scheduleMidnightRefresh(context, now = now) }

        assertThat(midnightAlarms()).hasSize(1)
    }

    @Test
    fun `placing the prayer tracker widget arms the midnight refresh`() {
        PrayerTrackerWidgetReceiver().onEnabled(context)

        assertThat(midnightAlarms()).hasSize(1)
    }

    /** Boot and a clock or time-zone change go through `ensureScheduled`, from `BootReceiver`. */
    @Test
    fun `ensureScheduled arms the midnight refresh when any widget is placed`() {
        WidgetUpdateScheduler.ensureScheduled(context)
        assertThat(midnightAlarms()).isEmpty()

        place(PrayerTrackerWidgetReceiver::class.java, id = 21)
        WidgetUpdateScheduler.ensureScheduled(context)

        assertThat(midnightAlarms()).hasSize(1)
    }

    @Test
    fun `removing the last widget cancels the midnight refresh`() {
        PrayerTrackerWidgetReceiver().onEnabled(context)

        PrayerTrackerWidgetReceiver().onDisabled(context)

        assertThat(midnightAlarms()).isEmpty()
    }

    /** One alarm serves all six widgets, so removing one must not cancel it for the rest. */
    @Test
    fun `removing one widget while another is placed keeps it`() {
        place(HijriDateWidgetReceiver::class.java, id = 31)
        PrayerTrackerWidgetReceiver().onEnabled(context)

        PrayerTrackerWidgetReceiver().onDisabled(context)

        assertThat(midnightAlarms()).hasSize(1)
    }

    @Test
    fun `the midnight broadcast refreshes the tracker and arms the next midnight`() {
        val receiver = WidgetTickReceiver()
        context.registerReceiver(
            receiver,
            IntentFilter(WidgetUpdateScheduler.ACTION_MIDNIGHT_REFRESH),
            Context.RECEIVER_NOT_EXPORTED,
        )
        try {
            context.sendBroadcast(Intent(WidgetUpdateScheduler.ACTION_MIDNIGHT_REFRESH))
            shadowOf(Looper.getMainLooper()).idle()
        } finally {
            context.unregisterReceiver(receiver)
        }

        assertThat(
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWork("PrayerTrackerWorkerOneTime").get()
        ).isNotEmpty()
        assertThat(midnightAlarms()).hasSize(1)
    }
}
