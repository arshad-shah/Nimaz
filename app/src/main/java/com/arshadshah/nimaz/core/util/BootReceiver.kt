package com.arshadshah.nimaz.core.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.arshadshah.nimaz.R
import com.arshadshah.nimaz.core.common.ApplicationScope
import com.arshadshah.nimaz.core.common.LocaleHelper
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.core.monitoring.runCatchingCancellable
import com.arshadshah.nimaz.data.audio.AdhanAudioManager
import com.arshadshah.nimaz.data.audio.AdhanDownloadService
import com.arshadshah.nimaz.data.audio.AdhanPlaybackService
import com.arshadshah.nimaz.data.audio.AdhanSound
import com.arshadshah.nimaz.core.datastore.PreferencesDataStore
import com.arshadshah.nimaz.domain.model.KhatamProgressCalculator
import com.arshadshah.nimaz.domain.model.PrayerAlertStyle
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.repository.KhatamRepository
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazPalette
import com.arshadshah.nimaz.presentation.theme.color
import com.arshadshah.nimaz.widget.WidgetUpdateScheduler
import androidx.compose.ui.graphics.toArgb
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * BroadcastReceiver that handles prayer notifications, boot events, and daily summaries.
 * Features enhanced notification layouts with Islamic greetings and motivational messages.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var preferencesDataStore: PreferencesDataStore

    @Inject
    lateinit var prayerNotificationScheduler: PrayerNotificationScheduler

    @Inject
    lateinit var prayerRepository: PrayerRepository

    @Inject
    lateinit var prayerRescheduler: PrayerRescheduler

    @Inject
    lateinit var khatamRepository: KhatamRepository

    @Inject
    lateinit var adhanAudioManager: AdhanAudioManager

    /** Told when the zone or the clock changes, so `todayChanges` collectors re-read the date. */
    @Inject
    lateinit var todayProvider: TodayProvider

    /**
     * Where [onReceive] runs its work. The application scope (fix 10 of the audit) rather than a
     * scope of its own: a receiver instance is thrown away after every broadcast, so a scope built
     * here was never cancelled anyway — and one built here ran on real threads that no test could
     * drive. Tests set a `TestScope` and `advanceUntilIdle()` instead of sleeping.
     */
    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    /**
     * Hands the work to a coroutine **inside a `goAsync()` window**, and finishes it in `finally`.
     *
     * Every branch reads DataStore or the database before it can post anything, so the work
     * cannot run on the main thread — but a receiver that merely launches a coroutine and returns
     * tells Android it is done. On a dozing phone the process can then be frozen or killed before
     * the notification is posted: a dropped prayer alert, a silent adhan, or a reboot that never
     * re-arms (S4). `goAsync()` keeps the broadcast — and the process — alive until [finish];
     * [RECEIVER_BUDGET_MS] keeps a stuck read from holding it past Android's limit.
     *
     * `goAsync()` returns null when `onReceive` is called directly rather than by the system
     * (some tests do), which is why the result is nullable.
     */
    override fun onReceive(context: Context, intent: Intent) {
        val pending: PendingResult? = goAsync()
        applicationScope.launch {
            try {
                withTimeout(RECEIVER_BUDGET_MS) { handle(context, intent) }
            } catch (timeout: TimeoutCancellationException) {
                // An expected outcome, not a crash: a stuck read ran out the broadcast budget.
                // TimeoutCancellationException is a CancellationException, so it is caught by
                // name here — the catch-all below would otherwise record it as an exception.
                CrashReporter.log("BootReceiver ${intent.action} did not complete within ${RECEIVER_BUDGET_MS}ms")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                CrashReporter.log("BootReceiver ${intent.action} did not complete")
                CrashReporter.recordException(e)
            } finally {
                pending?.finish()
            }
        }
    }

    private suspend fun handle(context: Context, intent: Intent) {
        when (intent.action) {
            // LOCKED_BOOT_COMPLETED is deliberately absent: Android sends it only to a
            // direct-boot-aware receiver, and this one reads DataStore, which lives in
            // credential-encrypted storage and cannot be read before the first unlock. The
            // quickboot spellings are registered in the manifest; before S5 they were handled
            // here and never registered, so they never arrived.
            Intent.ACTION_BOOT_COMPLETED,
            ACTION_QUICKBOOT_POWERON,
            ACTION_HTC_QUICKBOOT_POWERON -> {
                AppAnalytics.logNotificationReschedule(trigger = "boot")
                reschedulePrayerNotifications()
                // Widget periodic work is WorkManager's and survives the reboot on its own; the
                // per-minute countdown alarm is ours and does not. Nothing re-armed it, so the
                // countdown widgets stopped ticking at the first restart after they were placed
                // and never started again.
                WidgetUpdateScheduler.ensureScheduled(context)
            }

            // Every armed alarm is a wall-clock instant computed in one time zone. A new zone or
            // a changed clock leaves them wrong, and exact alarms being allowed again means the
            // inexact fallback can be replaced with the real thing (S5).
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                AppAnalytics.logNotificationReschedule(trigger = "time_change")
                // The date may have moved with the zone: wake every `todayChanges` collector now
                // rather than at the midnight of the zone it last computed in (#696).
                todayProvider.recheck()
                reschedulePrayerNotifications()
                WidgetUpdateScheduler.ensureScheduled(context)
            }

            PrayerNotificationScheduler.ACTION_MIDNIGHT_RESCHEDULE -> {
                AppAnalytics.logNotificationReschedule(trigger = "midnight")
                reschedulePrayerNotifications()
            }

            PrayerNotificationScheduler.ACTION_PRAYER_NOTIFICATION -> {
                handlePrayerNotification(context, intent)
            }

            PrayerNotificationScheduler.ACTION_DAILY_SUMMARY -> {
                handleDailySummary(context, intent)
            }

            PrayerNotificationScheduler.ACTION_FRIDAY_REMINDER -> {
                handleFridayReminder(context)
            }

            PrayerNotificationScheduler.ACTION_KHATAM_REMINDER -> {
                handleKhatamReminder(context)
            }

            PrayerNotificationScheduler.ACTION_WORSHIP_REMINDER -> {
                handleWorshipReminder(context, intent)
            }
        }
    }

    /**
     * Re-arm today's notifications, on both a reboot and the midnight chain.
     *
     * These used to be two separate methods — twenty-odd lines written out twice, differing only
     * in whether past prayers were marked missed first. Marking is no longer something the
     * midnight chain does: a prayer nobody logged is not a prayer the user missed, and confirming
     * one missed is now an explicit action in the prayer tracker. With that difference gone, both
     * call sites are this one method. See [PrayerRescheduler].
     */
    private suspend fun reschedulePrayerNotifications() {
        prayerRescheduler.rescheduleToday()
    }

    private suspend fun handlePrayerNotification(context: Context, intent: Intent) {
        val prayerName =
            intent.getStringExtra(PrayerNotificationScheduler.EXTRA_PRAYER_NAME) ?: "Prayer"
        val prayerTime = intent.getStringExtra(PrayerNotificationScheduler.EXTRA_PRAYER_TIME) ?: ""
        val prayerType = intent.getStringExtra(PrayerNotificationScheduler.EXTRA_PRAYER_TYPE) ?: ""
        val isPreReminder =
            intent.getBooleanExtra(PrayerNotificationScheduler.EXTRA_IS_PRE_REMINDER, false)

        val isFajr = prayerType.equals("FAJR", ignoreCase = true)
        val isSunrise = prayerType.equals("SUNRISE", ignoreCase = true)

        // Gap between when this notification was scheduled to fire and now. A large
        // value points to Doze / battery-optimization delaying delivery — the main
        // "notifications don't fire on time" failure mode.
        val deliveryLatencySeconds = deliveryLatencySeconds(prayerTime)

        // What the title shows. The extra stays ISO for the latency above; the title gets it in
        // the user's clock format (#695). 12-hour until the preference is read, so the fallback
        // in the catch below is formatted too.
        var displayTime = NotificationContentHelper.displayPrayerTime(prayerTime, use24Hour = false)

        try {
            val prayerNotificationEnabled = isPrayerNotificationEnabled(prayerType)
            if (!prayerNotificationEnabled) {
                AppAnalytics.logNotificationSuppressed(prayerType, reason = "prayer_disabled")
                return
            }

            // A preference that cannot be read costs the 24-hour format, never the notification.
            val use24Hour = runCatchingCancellable {
                preferencesDataStore.use24HourFormat.first()
            }.getOrDefault(false)
            displayTime = NotificationContentHelper.displayPrayerTime(prayerTime, use24Hour)

            // Honor Do Not Disturb: when the pref is on and the system is in a DND
            // mode, silence the adhan audio — the (silent) visual notification is
            // still posted; the OS suppresses its channel sound under DND.
            val respectDnd = preferencesDataStore.adhanRespectDnd.first()
            val isDndActive =
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager)
                    .currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_ALL
            val dndBlocksAdhan = respectDnd && isDndActive

            val vibrationEnabled = preferencesDataStore.notificationVibration.first()

            if (isPreReminder) {
                // The lead time rides on the alarm, because it is now per prayer — a
                // global read here would put the wrong number in the text.
                val reminderMinutes = intent.getIntExtra(
                    PrayerNotificationScheduler.EXTRA_REMINDER_MINUTES,
                    preferencesDataStore.notificationReminderMinutes.first()
                )
                showEnhancedPreReminderNotification(
                    context,
                    prayerName,
                    prayerType,
                    reminderMinutes,
                    vibrationEnabled
                )
                AppAnalytics.logNotificationDisplayed(
                    prayerType = prayerType,
                    isPreReminder = true,
                    adhanPlayed = false,
                    dndBlocked = false,
                    deliveryLatencySeconds = deliveryLatencySeconds,
                )
                return
            }

            val globalAdhanEnabled = preferencesDataStore.adhanEnabled.first()
            val alertStyle = preferencesDataStore.prayerAlertStyle(prayerType).first()
            val selectedAdhan = preferencesDataStore.selectedAdhanSound.first()

            // The per-prayer alert style decides what this prayer does. Both rules live
            // on PrayerAlertStyle so the scheduler, this receiver and the tests read the
            // same one rather than three copies that can drift apart.
            val wantsAdhan = alertStyle.playsAdhan(globalAdhanEnabled, isSunrise)
            val muted = alertStyle.isMuted(isSunrise)

            // DND gates only the audio — the visual notification still shows.
            val shouldPlayAdhan = wantsAdhan && !dndBlocksAdhan
            val shouldPlayBeep = globalAdhanEnabled && isSunrise && !dndBlocksAdhan

            // Get notification content for merging into adhan service notification
            val notifTitle = NotificationContentHelper.getPrayerTitle(context, prayerType, displayTime)
            val notifMessage = NotificationContentHelper.getShortMessage(context, prayerType)
            val notifColor = getPrayerColor(prayerType)

            var adhanPlayed = false

            if (shouldPlayAdhan) {
                val adhanSound = AdhanSound.fromName(selectedAdhan)
                // Check for the specific variant needed, or accept beep as fallback
                val hasCorrectVariant = adhanAudioManager.isDownloaded(adhanSound, isFajr)
                val hasBeepFallback =
                    adhanAudioManager.isDownloaded(AdhanSound.SIMPLE_BEEP, false)
                val hasAdhan = hasCorrectVariant || hasBeepFallback

                // If the correct variant is missing, schedule a re-download for next time
                if (!hasCorrectVariant) {
                    android.util.Log.w(
                        "BootReceiver",
                        "Missing ${adhanSound.name} variant (isFajr=$isFajr), triggering re-download"
                    )
                    AdhanDownloadService.downloadSelected(context, adhanSound)
                    AppAnalytics.logAdhanFileMissing(
                        adhanSound = adhanSound.name,
                        isFajr = isFajr
                    )
                }

                if (hasAdhan) {
                    // Adhan service notification serves as both prayer + adhan notification
                    adhanPlayed = AdhanPlaybackService.playAdhan(
                        context = context,
                        adhanSound = adhanSound,
                        isFajr = isFajr,
                        prayerName = prayerName,
                        prayerType = prayerType,
                        prayerTime = prayerTime,
                        notificationTitle = notifTitle,
                        notificationMessage = notifMessage,
                        notificationColor = notifColor,
                        vibrate = vibrationEnabled,
                    )
                    // Refused when an inexact alarm delivered this (#739): post the prayer with
                    // its channel's sound rather than drop it.
                    if (!adhanPlayed) {
                        showEnhancedPrayerNotification(
                            context = context,
                            prayerName = prayerName,
                            prayerType = prayerType,
                            prayerTime = displayTime,
                            adhanEnabled = false,
                            vibrationEnabled = vibrationEnabled,
                        )
                    }
                } else {
                    // Adhan file not available, show standalone notification
                    showEnhancedPrayerNotification(
                        context = context,
                        prayerName = prayerName,
                        prayerType = prayerType,
                        prayerTime = displayTime,
                        adhanEnabled = false,
                        vibrationEnabled = vibrationEnabled,
                        muted = muted
                    )
                }
            } else if (shouldPlayBeep) {
                val beepSound = AdhanSound.SIMPLE_BEEP
                if (adhanAudioManager.isDownloaded(beepSound, false)) {
                    adhanPlayed = AdhanPlaybackService.playAdhan(
                        context = context,
                        adhanSound = beepSound,
                        isFajr = false,
                        prayerName = prayerName,
                        prayerType = prayerType,
                        prayerTime = prayerTime,
                        notificationTitle = notifTitle,
                        notificationMessage = notifMessage,
                        notificationColor = notifColor,
                        vibrate = vibrationEnabled,
                    )
                    // Refused when an inexact alarm delivered this (#739): post the prayer with
                    // its channel's sound rather than drop it.
                    if (!adhanPlayed) {
                        showEnhancedPrayerNotification(
                            context = context,
                            prayerName = prayerName,
                            prayerType = prayerType,
                            prayerTime = displayTime,
                            adhanEnabled = false,
                            vibrationEnabled = vibrationEnabled,
                        )
                    }
                } else {
                    showEnhancedPrayerNotification(
                        context = context,
                        prayerName = prayerName,
                        prayerType = prayerType,
                        prayerTime = displayTime,
                        adhanEnabled = false,
                        vibrationEnabled = vibrationEnabled
                    )
                }
            } else {
                // No adhan — a plain prayer notification, silent if the user asked for it.
                showEnhancedPrayerNotification(
                    context = context,
                    prayerName = prayerName,
                    prayerType = prayerType,
                    prayerTime = displayTime,
                    adhanEnabled = false,
                    vibrationEnabled = vibrationEnabled,
                    muted = muted
                )
            }

            AppAnalytics.logNotificationDisplayed(
                prayerType = prayerType,
                isPreReminder = false,
                adhanPlayed = adhanPlayed,
                dndBlocked = dndBlocksAdhan,
                deliveryLatencySeconds = deliveryLatencySeconds,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            CrashReporter.recordException(e)
            showEnhancedPrayerNotification(
                context,
                prayerName,
                prayerType,
                displayTime,
                false,
                true
            )
            AppAnalytics.logError("notification_display", e.javaClass.simpleName, e.message)
            AppAnalytics.logNotificationDisplayed(
                prayerType = prayerType,
                isPreReminder = isPreReminder,
                adhanPlayed = false,
                dndBlocked = false,
                deliveryLatencySeconds = deliveryLatencySeconds,
            )
        }
    }

    /**
     * Seconds between the time a notification was scheduled to fire and now.
     * Returns null when the scheduled time can't be parsed (e.g. the human-readable
     * time strings used by the manual test notifications).
     */
    private fun deliveryLatencySeconds(scheduledTimeIso: String): Long? = runCatching {
        val scheduled = java.time.LocalDateTime.parse(scheduledTimeIso)
        java.time.Duration.between(scheduled, java.time.LocalDateTime.now()).seconds
    }.getOrNull()

    private suspend fun isPrayerNotificationEnabled(prayerType: String): Boolean {
        return when (prayerType.uppercase()) {
            "FAJR" -> preferencesDataStore.fajrNotificationEnabled.first()
            "SUNRISE" -> preferencesDataStore.sunriseNotificationEnabled.first()
            "DHUHR" -> preferencesDataStore.dhuhrNotificationEnabled.first()
            "ASR" -> preferencesDataStore.asrNotificationEnabled.first()
            "MAGHRIB" -> preferencesDataStore.maghribNotificationEnabled.first()
            "ISHA" -> preferencesDataStore.ishaNotificationEnabled.first()
            else -> true
        }
    }

    /**
     * Show an enhanced pre-reminder notification with motivational content.
     */
    private fun showEnhancedPreReminderNotification(
        context: Context,
        prayerName: String,
        prayerType: String,
        minutesBefore: Int,
        vibrationEnabled: Boolean
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        val mainIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val openPendingIntent = mainIntent?.let {
            PendingIntent.getActivity(
                context,
                (prayerName + "_reminder").hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val title =
            NotificationContentHelper.getPreReminderTitle(
                context,
                // The extra carries the English name (it also keys the notification id); the
                // title shows the name in the app's language.
                NotificationContentHelper.prayerLabel(context, prayerType.ifEmpty { prayerName }),
                minutesBefore,
            )
        val message = NotificationContentHelper.getPreReminderMessage(context, prayerName)
        val bigText = "$message\n\n${NotificationContentHelper.getTimeBasedGreeting(context)}"

        val notification =
            NotificationCompat.Builder(
                context,
                PrayerNotificationScheduler.channelForPrayer(vibrationEnabled)
            )
                .setSmallIcon(R.drawable.ic_stat_nimaz)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .apply {
                    // Pre-O: channel has no effect, so also clear the vibration pattern.
                    if (!vibrationEnabled) {
                        setVibrate(longArrayOf(0L))
                    }
                }
                .build()

        notificationManager.notify((prayerName + "_reminder").hashCode(), notification)
    }

    /**
     * Show an enhanced prayer notification with Islamic greetings and motivational messages.
     */
    private fun showEnhancedPrayerNotification(
        context: Context,
        prayerName: String,
        prayerType: String,
        /** Already formatted for display — see [NotificationContentHelper.displayPrayerTime]. */
        prayerTime: String,
        adhanEnabled: Boolean = false,
        vibrationEnabled: Boolean = true,
        muted: Boolean = false
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        // Create intent to open app and stop adhan
        val mainIntent =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                putExtra(EXTRA_STOP_ADHAN, true)
            }
        val openPendingIntent = mainIntent?.let {
            PendingIntent.getActivity(
                context,
                prayerName.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        // Create intent to stop adhan when notification is dismissed
        val dismissIntent = Intent(context, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_STOP
        }
        val dismissPendingIntent = PendingIntent.getService(
            context,
            prayerName.hashCode() + 1000,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Get enhanced content. The time now lives in the title, so the body is
        // just the calm reminder plus a short reflection when expanded.
        val title = NotificationContentHelper.getPrayerTitle(context, prayerType, prayerTime)
        val shortMessage = NotificationContentHelper.getShortMessage(context, prayerType)
        val reflection = NotificationContentHelper.getPrayerMessage(context, prayerType)
        val bigText = "$shortMessage\n\n$reflection"

        val channelId = if (adhanEnabled) {
            PrayerNotificationScheduler.channelForAdhan(vibrationEnabled)
        } else {
            PrayerNotificationScheduler.channelForPrayer(vibrationEnabled, muted = muted)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_nimaz)
            .setContentTitle(title)
            .setContentText(shortMessage)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(bigText)
                    .setBigContentTitle(title)
            )
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .setPriority(
                // A silenced prayer must not push a heads-up banner over what the user is
                // doing. The channel already decides this on Android 8+, but the priority
                // is what older builds and some launchers read.
                if (muted) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH
            )
            .setCategory(
                if (muted) NotificationCompat.CATEGORY_REMINDER
                else NotificationCompat.CATEGORY_ALARM
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColorized(true)
            .setColor(getPrayerColor(prayerType))
            .apply {
                if (muted) {
                    setSilent(true)
                } else if (!vibrationEnabled) {
                    setVibrate(longArrayOf(0L))
                }
                // Add action to mark prayer as done (optional future feature)
                // addAction(R.drawable.ic_check, "Prayed", markPrayedIntent)
            }
            .build()

        notificationManager.notify(prayerName.hashCode(), notification)
    }

    /**
     * Handle the daily summary notification at 11 PM.
     */
    private suspend fun handleDailySummary(context: Context, intent: Intent) {
        try {
            // Check if notifications are enabled
            val prefs = preferencesDataStore.userPreferences.first()
            if (!prefs.prayerNotificationsEnabled) return

            // The day the summary is about, which the alarm carries: it fires after Isha, and
            // under the high-latitude rules that is after midnight (#737). An alarm armed by an
            // older version carries none, and means today.
            val day = intent.getLongExtra(PrayerNotificationScheduler.EXTRA_SUMMARY_DATE, Long.MIN_VALUE)
                .takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
            val todayEpoch = day
                .atStartOfDay()
                .toEpochSecond(ZoneOffset.UTC) * 1000

            val prayerRecords = prayerRepository.getPrayerRecordsForDate(todayEpoch).first()

            // Count prayed and missed (excluding Sunrise)
            val mainPrayers = prayerRecords.filter { it.prayerName != PrayerName.SUNRISE }
            val prayedCount =
                mainPrayers.count { it.status.countsAsPrayed }
            val missedCount =
                mainPrayers.count { it.status == PrayerStatus.MISSED || it.status == PrayerStatus.NOT_PRAYED }
            val missedPrayers = mainPrayers
                .filter { it.status == PrayerStatus.MISSED || it.status == PrayerStatus.NOT_PRAYED }
                .map { NotificationContentHelper.prayerLabel(context, it.prayerName.name) }

            // Get notification content
            val summaryContent = NotificationContentHelper.getDailySummaryContent(
                context = context,
                prayedCount = prayedCount,
                missedCount = missedCount,
                missedPrayers = missedPrayers
            )

            showDailySummaryNotification(context, summaryContent)
            AppAnalytics.logDailySummaryShown(
                prayedCount = prayedCount,
                missedCount = missedCount
            )

        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            CrashReporter.recordException(e)
            AppAnalytics.logError("daily_summary", e.javaClass.simpleName, e.message)
        }
    }

    /**
     * Show the daily summary notification.
     */
    private fun showDailySummaryNotification(
        context: Context,
        content: NotificationContentHelper.DailySummaryContent
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        val mainIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val openPendingIntent = mainIntent?.let {
            PendingIntent.getActivity(
                context,
                "daily_summary".hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        // Choose color based on positive/negative outcome
        val notificationColor = if (content.isPositive) {
            NimazColors.Success.toArgb() // Brand green for positive
        } else {
            NimazColors.Warning.toArgb() // Brand amber for needs improvement
        }

        val notification = NotificationCompat.Builder(
            context,
            PrayerNotificationScheduler.CHANNEL_ID_DAILY_SUMMARY
        )
            .setSmallIcon(R.drawable.ic_stat_nimaz)
            .setContentTitle(content.title)
            .setContentText(content.message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(content.bigText)
                    .setBigContentTitle(content.title)
            )
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setColorized(true)
            .setColor(notificationColor)
            .build()

        notificationManager.notify("daily_summary".hashCode(), notification)
    }

    /**
     * Post the weekly Friday (Jummah) reminder. Re-checks that notifications and the
     * Friday reminder are still enabled, and honours Do Not Disturb.
     */
    private suspend fun handleFridayReminder(context: Context) {
        try {
            val prefs = preferencesDataStore.userPreferences.first()
            if (!prefs.prayerNotificationsEnabled) return
            if (!preferencesDataStore.fridayReminderEnabled.first()) return

            // The Friday reminder has no adhan audio, so it always posts; the OS
            // silences its channel sound under Do Not Disturb.
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val vibrationEnabled = preferencesDataStore.notificationVibration.first()

            val mainIntent =
                context.packageManager.getLaunchIntentForPackage(context.packageName)
            val openPendingIntent = mainIntent?.let {
                PendingIntent.getActivity(
                    context,
                    "friday_reminder".hashCode(),
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            val title = NotificationContentHelper.getFridayReminderTitle(context)
            val message = NotificationContentHelper.getFridayReminderMessage(context)
            val bigText = NotificationContentHelper.getFridayReminderBigText(context)

            val notification = NotificationCompat.Builder(
                context,
                PrayerNotificationScheduler.channelForPrayer(vibrationEnabled)
            )
                .setSmallIcon(R.drawable.ic_stat_nimaz)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(bigText).setBigContentTitle(title)
                )
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setColorized(true)
                .setColor(NimazPalette.Teal600.toArgb())
                .apply { if (!vibrationEnabled) setVibrate(longArrayOf(0L)) }
                .build()

            notificationManager.notify("friday_reminder".hashCode(), notification)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            CrashReporter.recordException(e)
            AppAnalytics.logError("friday_reminder", e.javaClass.simpleName, e.message)
        }
    }

    /**
     * Post the daily khatam reading reminder. Silently does nothing when the reminder is
     * off or there is no active khatam — there is nothing meaningful to nudge about.
     */
    private suspend fun handleKhatamReminder(context: Context) {
        try {
            // Re-apply the saved locale first: below API 33 the per-app locale is
            // process-local and set asynchronously by AppInitializer, so an alarm
            // that cold-starts the process would otherwise format this notification
            // in the system language rather than the user's chosen one.
            val langCode = preferencesDataStore.appLanguage.first()
            if (langCode.isNotEmpty()) {
                LocaleHelper.reconcile(context, langCode)
            }

            if (!preferencesDataStore.khatamReminderEnabled.first()) return

            val khatam = khatamRepository.observeActiveKhatam().first() ?: return

            val daysActive = KhatamProgressCalculator.daysActive(khatam.startedAt)
            val averagePace =
                KhatamProgressCalculator.averagePace(khatam.totalAyahsRead, daysActive)
            val pace = KhatamProgressCalculator.paceStatus(
                averagePace = averagePace,
                dailyTarget = khatam.dailyTarget,
                daysActive = daysActive
            )

            // What to read today: the daily target, plus the accumulated shortfall
            // when behind so the number actually gets them back on pace. Never more
            // than what is left of the Quran.
            val shortfall =
                (khatam.dailyTarget * daysActive - khatam.totalAyahsRead).coerceAtLeast(0)
            val ayahsToday = (khatam.dailyTarget + shortfall)
                .coerceAtMost(khatam.remainingAyahs)
                .coerceAtLeast(0)

            val title = NotificationContentHelper.getKhatamReminderTitle(context)
            val body = NotificationContentHelper.getKhatamReminderBody(
                context = context,
                khatamName = khatam.name,
                ayahsToday = ayahsToday,
                pace = pace
            )

            val vibrationEnabled = preferencesDataStore.notificationVibration.first()

            val mainIntent =
                context.packageManager.getLaunchIntentForPackage(context.packageName)
            val openPendingIntent = mainIntent?.let {
                PendingIntent.getActivity(
                    context,
                    "khatam_reminder".hashCode(),
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            val notification = NotificationCompat.Builder(
                context,
                PrayerNotificationScheduler.CHANNEL_ID_KHATAM
            )
                .setSmallIcon(R.drawable.ic_stat_nimaz)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(body).setBigContentTitle(title)
                )
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .apply { if (!vibrationEnabled) setVibrate(longArrayOf(0L)) }
                .build()

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            notificationManager.notify("khatam_reminder".hashCode(), notification)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            CrashReporter.recordException(e)
            AppAnalytics.logError("khatam_reminder", e.javaClass.simpleName, e.message)
        }
    }

    /**
     * Post an extended worship reminder (Tahajjud, Suhoor, Iftar, adhkar, …). Re-checks the
     * per-type preference at fire time, re-applies the saved locale (so a cold-process alarm
     * formats in the user's language), and posts a gentle nudge on the worship channel.
     */
    private suspend fun handleWorshipReminder(context: Context, intent: Intent) {
        val typeName = intent.getStringExtra(PrayerNotificationScheduler.EXTRA_WORSHIP_TYPE) ?: return
        val subKey = intent.getStringExtra(PrayerNotificationScheduler.EXTRA_WORSHIP_SUBKEY)
        val type = runCatching {
            com.arshadshah.nimaz.domain.model.WorshipReminderType.valueOf(typeName)
        }.getOrNull() ?: return

        try {
            val langCode = preferencesDataStore.appLanguage.first()
            if (langCode.isNotEmpty()) LocaleHelper.reconcile(context, langCode)

            val prefs = preferencesDataStore.userPreferences.first()
            if (!prefs.prayerNotificationsEnabled) return
            if (!preferencesDataStore.worshipReminderEnabled(type.key).first()) return

            val title = WorshipReminderContent.title(context, type, subKey)
            val body = WorshipReminderContent.body(context, type, subKey)
            val vibrationEnabled = preferencesDataStore.notificationVibration.first()

            // Carries the reminder's type so a tap opens what it is about — the morning
            // adhkar, the night-worship hub, the fasting tracker — rather than Home. The
            // Home card has always gone there; the notification only ever opened the app.
            val mainIntent =
                context.packageManager.getLaunchIntentForPackage(context.packageName)
                    ?.putExtra(EXTRA_OPEN_WORSHIP, type.key)
            val openPendingIntent = mainIntent?.let {
                PendingIntent.getActivity(
                    context,
                    ("worship_" + type.key).hashCode(),
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            val notification = NotificationCompat.Builder(
                context,
                PrayerNotificationScheduler.CHANNEL_ID_WORSHIP
            )
                .setSmallIcon(R.drawable.ic_stat_nimaz)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(body).setBigContentTitle(title)
                )
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setColor(NimazPalette.Teal600.toArgb())
                .apply { if (!vibrationEnabled) setVibrate(longArrayOf(0L)) }
                .build()

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            notificationManager.notify(("worship_" + type.key).hashCode(), notification)
            AppAnalytics.logFeatureUsed("worship_reminder", type.key)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            CrashReporter.recordException(e)
            AppAnalytics.logError("worship_reminder", e.javaClass.simpleName, e.message)
        }
    }

    /**
     * Get a color for the prayer notification based on prayer type.
     */
    private fun getPrayerColor(prayerType: String): Int {
        return when (prayerType.uppercase()) {
            // The same per-prayer accents the in-app prayer cards draw (NimazColors.PrayerColors).
            "FAJR" -> PrayerName.FAJR.color().toArgb()
            "SUNRISE" -> PrayerName.SUNRISE.color().toArgb()
            "DHUHR" -> PrayerName.DHUHR.color().toArgb()
            "ASR" -> PrayerName.ASR.color().toArgb()
            "MAGHRIB" -> PrayerName.MAGHRIB.color().toArgb()
            "ISHA" -> PrayerName.ISHA.color().toArgb()
            else -> NimazPalette.Teal600.toArgb() // Brand teal - default
        }
    }

    companion object {
        /**
         * How long one broadcast may hold its `goAsync()` window. Android allows ~10 s for a
         * foreground broadcast before it reports an ANR (background ones get longer); staying
         * under the shorter limit is safe for both.
         */
        const val RECEIVER_BUDGET_MS = 9_000L

        const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"

        const val EXTRA_STOP_ADHAN = "stop_adhan"

        /** A worship reminder's `WorshipReminderType.key`, on the intent its notification opens. */
        const val EXTRA_OPEN_WORSHIP = "open_worship"
    }
}
