package com.arshadshah.nimaz.widget

import kotlinx.coroutines.CancellationException
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.seconds
import androidx.glance.appwidget.updateAll
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.core.common.CountdownUnits
import com.arshadshah.nimaz.core.common.countdownOf
import com.arshadshah.nimaz.core.common.formatMinuteCountdown
import com.arshadshah.nimaz.widget.hijricalendar.HijriCalendarWidgetReceiver
import com.arshadshah.nimaz.widget.hijricalendar.HijriCalendarWorker
import com.arshadshah.nimaz.widget.hijridate.HijriDateWidgetReceiver
import com.arshadshah.nimaz.widget.hijridate.HijriDateWorker
import com.arshadshah.nimaz.widget.khatam.KhatamWidgetReceiver
import com.arshadshah.nimaz.widget.khatam.KhatamWorker
import com.arshadshah.nimaz.widget.nextprayer.NextPrayerWidget
import com.arshadshah.nimaz.widget.nextprayer.NextPrayerWorker
import com.arshadshah.nimaz.widget.prayertimes.PrayerTimesWorker
import com.arshadshah.nimaz.widget.prayertracker.PrayerTrackerWidgetReceiver
import com.arshadshah.nimaz.widget.prayertracker.PrayerTrackerWorker
import com.arshadshah.nimaz.widget.nextprayer.NextPrayerWidgetReceiver
import com.arshadshah.nimaz.widget.prayertimes.PrayerTimesWidget
import com.arshadshah.nimaz.widget.prayertimes.PrayerTimesWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

/**
 * Schedules per-minute widget updates using AlarmManager.
 * WorkManager has a 15-minute minimum interval, so we use AlarmManager
 * for more frequent countdown refreshes.
 *
 * **One alarm serves both countdown widgets**, which is why [cancelIfUnused] exists and a plain
 * `cancel` no longer does: the two receivers share a request code, so the alarm they arm is the
 * same alarm, and the widget that was removed used to cancel the tick belonging to the one that
 * stayed. The surviving widget then fell back to its 15-minute worker and its countdown visibly
 * froze — the sort of thing that looks like the widget "sometimes not working".
 *
 * Alarms do not survive a reboot, and nothing re-armed this one, so the same freeze happened to
 * everybody on their next restart. [ensureScheduled] is the recovery, called from `BootReceiver`
 * and from every widget `onUpdate`.
 */
object WidgetUpdateScheduler {

    private const val ACTION_WIDGET_TICK = "com.arshadshah.nimaz.ACTION_WIDGET_TICK"
    private const val REQUEST_CODE = 9876
    private const val INTERVAL_MS = 60_000L // 1 minute

    /**
     * Arm the tick. Idempotent — `FLAG_UPDATE_CURRENT` reuses the one `PendingIntent`, so calling
     * this on every `onUpdate` re-arms a lost alarm without ever stacking a second one.
     */
    fun schedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = tickIntent(context)

        // Use setInexactRepeating for battery efficiency — close enough for countdown display
        alarmManager.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + INTERVAL_MS,
            INTERVAL_MS,
            pendingIntent
        )
    }

    /**
     * Arm the tick if either countdown widget is on a home screen.
     *
     * The counterpart to [cancelIfUnused], for the paths that know a widget might be placed but
     * not whether one is: boot, and a package update.
     */
    fun ensureScheduled(context: Context) {
        if (isAnyCountdownWidgetPlaced(context)) schedule(context)
        // Boot drops the midnight alarm too, and a time-zone or clock change moves midnight.
        if (isAnyWidgetPlaced(context)) scheduleMidnightRefresh(context)
    }

    /**
     * Cancel the tick, but only once **neither** countdown widget is placed.
     *
     * Called from a receiver's `onDisabled`, which runs after that provider's last instance is
     * gone — so the check below sees the truth about the other one.
     */
    fun cancelIfUnused(context: Context) {
        if (isAnyCountdownWidgetPlaced(context)) return
        cancel(context)
    }

    /**
     * The once-a-day refresh at local midnight (D7), delivered to [WidgetTickReceiver] under its
     * own action and request code, so it never replaces the per-minute tick or is replaced by it.
     *
     * Every widget shows something that belongs to a day — the tracker's weekday and five ticks,
     * the Hijri date, today's prayer times — and their periodic workers run every 30 minutes or
     * more, so for up to that long after midnight they drew yesterday. The tracker was the worst
     * of it: a tap marks a prayer for the *new* day while the widget still shows the old one.
     * `PrayerNotificationScheduler`'s 00:01 alarm is not a substitute — it is armed only while
     * prayer notifications are on and a location is set, and it never touched the widgets.
     */
    const val ACTION_MIDNIGHT_REFRESH = "com.arshadshah.nimaz.ACTION_WIDGET_MIDNIGHT_REFRESH"
    private const val MIDNIGHT_REQUEST_CODE = 9877

    /** How late the midnight refresh may land. Ten minutes is the shortest window Android 12+ honours. */
    private const val MIDNIGHT_WINDOW_MS = 10 * 60_000L

    /**
     * Arm the refresh for the next local midnight. Idempotent, like [schedule].
     *
     * `RTC`, not `RTC_WAKEUP`: a widget on a dark screen can wait, and the alarm is delivered as
     * soon as the device wakes. `setWindow` rather than `setExact`, so it needs no exact-alarm
     * permission; `set` alone is not enough, because an inexact one-off alarm armed in the
     * morning may legally be deferred by hours.
     */
    fun scheduleMidnightRefresh(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            .toInstant().toEpochMilli()
        alarmManager.setWindow(
            AlarmManager.RTC,
            nextMidnight,
            MIDNIGHT_WINDOW_MS,
            midnightIntent(context),
        )
    }

    /** Cancel the midnight refresh, but only once no widget of any kind is placed. */
    fun cancelMidnightRefreshIfUnused(context: Context) {
        if (isAnyWidgetPlaced(context)) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(midnightIntent(context))
    }

    /** What the midnight broadcast does: redraw every widget for the new day, then re-arm. */
    internal fun onMidnight(context: Context) {
        PrayerTrackerWorker.enqueueImmediateWork(context)
        HijriDateWorker.enqueueImmediateWork(context)
        HijriCalendarWorker.enqueueImmediateWork(context)
        PrayerTimesWorker.enqueueImmediateWork(context)
        NextPrayerWorker.enqueueImmediateWork(context)
        KhatamWorker.enqueueImmediateWork(context)
        scheduleMidnightRefresh(context)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(tickIntent(context))
    }

    /**
     * Compute a live countdown string from a target epoch.
     * Returns a formatted string like "2h 5m", "14m", or "<1m" — whole minutes, rounded up,
     * because the widget only redraws about once a minute (D8) — in the words [units] gives
     * (a [com.arshadshah.nimaz.widget.core.WidgetCountdownUnits] in the widget's language).
     */
    fun computeCountdown(
        targetEpochMillis: Long,
        units: CountdownUnits,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        if (targetEpochMillis <= 0L) return "—"
        val diff = targetEpochMillis - nowMillis
        // Round the milliseconds up as well, so 60.5 s left reads "2m", not "1m".
        return formatMinuteCountdown(countdownOf(Math.floorDiv(diff + 999, 1000L).seconds), units)
    }

    private fun tickIntent(context: Context): PendingIntent {
        val intent = Intent(context, WidgetTickReceiver::class.java).apply {
            action = ACTION_WIDGET_TICK
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun midnightIntent(context: Context): PendingIntent {
        val intent = Intent(context, WidgetTickReceiver::class.java).apply {
            action = ACTION_MIDNIGHT_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun isAnyCountdownWidgetPlaced(context: Context): Boolean =
        isAnyPlaced(context, COUNTDOWN_RECEIVERS)

    private fun isAnyWidgetPlaced(context: Context): Boolean =
        isAnyPlaced(context, ALL_RECEIVERS)

    private fun isAnyPlaced(context: Context, receivers: List<Class<*>>): Boolean = try {
        val manager = AppWidgetManager.getInstance(context)
        manager != null && receivers.any { receiver ->
            manager.getAppWidgetIds(ComponentName(context, receiver)).isNotEmpty()
        }
    } catch (e: Exception) {
        // A device without an AppWidget host, or a host that is not up yet. Assume placed: an
        // alarm that ticks for nothing costs a redraw a minute, a tick that never fires costs a
        // widget that stops updating.
        CrashReporter.recordException(e)
        true
    }

    /** The two widgets that draw a live countdown, and so need the one-minute tick. */
    private val COUNTDOWN_RECEIVERS: List<Class<*>> = listOf(
        NextPrayerWidgetReceiver::class.java,
        PrayerTimesWidgetReceiver::class.java,
    )

    /** Every widget, all of which show something that belongs to a day. */
    private val ALL_RECEIVERS: List<Class<*>> = COUNTDOWN_RECEIVERS + listOf(
        PrayerTrackerWidgetReceiver::class.java,
        HijriDateWidgetReceiver::class.java,
        HijriCalendarWidgetReceiver::class.java,
        KhatamWidgetReceiver::class.java,
    )
}

class WidgetTickReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == WidgetUpdateScheduler.ACTION_MIDNIGHT_REFRESH) {
            // Enqueueing work is quick and synchronous; the workers do the reading.
            try {
                WidgetUpdateScheduler.onMidnight(context)
            } catch (e: Exception) {
                CrashReporter.recordException(e)
                Log.e("WidgetTickReceiver", "Midnight widget refresh failed", e)
            }
            return
        }
        val pendingResult = goAsync()
        widgetScope(context).launch {
            // finish() in `finally`: the two catches only see `Exception`, so an Error — or the
            // scope being cancelled — skipped it, and a broadcast never finished keeps the process
            // flagged as busy until the system kills it for an ANR.
            try {
                refreshTickWidgets(
                    { NextPrayerWidget().updateAll(context) },
                    { PrayerTimesWidget().updateAll(context) },
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * The application scope, reached through [WidgetEntryPoint]: neither a widget nor this receiver is
 * an `@AndroidEntryPoint`, so they ask the graph rather than being injected.
 */
internal fun widgetScope(context: Context): CoroutineScope =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        .applicationScope()

/**
 * Runs each per-minute widget refresh in turn; one failing does not stop the next.
 *
 * Out of [WidgetTickReceiver] so the "one failure does not skip the rest" rule can be tested
 * without a `BroadcastReceiver.PendingResult`, which a JVM test cannot construct.
 */
internal suspend fun refreshTickWidgets(vararg refreshes: suspend () -> Unit) {
    refreshes.forEach { refresh ->
        try {
            refresh()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            Log.e("WidgetTickReceiver", "Failed to update a per-minute widget", e)
        }
    }
}
