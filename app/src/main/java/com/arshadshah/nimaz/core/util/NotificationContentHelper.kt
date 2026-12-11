package com.arshadshah.nimaz.core.util

import android.content.Context
import com.arshadshah.nimaz.core.common.formatClock
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.KhatamPace
import java.time.Clock
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeParseException

/**
 * Helper class for generating beautiful, engaging notification content
 * with Islamic greetings and contextual messages.
 */
object NotificationContentHelper {

    // Every line a user reads comes from string resources, so it follows the app's language.
    // These were English literals (D10): a Turkish or Malay user got an English notification
    // body under a translated title.

    private fun Context.pick(arrayRes: Int): String =
        resources.getStringArray(arrayRes).random()

    /**
     * Notification title for a prayer: the prayer name with its time appended so
     * the user reads *what* and *when* at a glance (e.g. "Fajr · 5:30 AM").
     * Replaces the previous long, random title phrases — tighter and consistent.
     */
    fun getPrayerTitle(context: Context, prayerName: String, prayerTime: String = ""): String {
        val name = prayerLabel(context, prayerName)
        return if (prayerTime.isNotBlank()) "$name · $prayerTime" else name
    }

    /**
     * The time to put in a prayer notification's title, from the alarm's `EXTRA_PRAYER_TIME`.
     *
     * The scheduler stores that extra as an ISO `LocalDateTime` ("2026-12-11T12:47:13.512"),
     * because the receiver also parses it to measure delivery latency. It went into the title
     * verbatim, so every prayer notification read "Dhuhr · 2026-12-11T12:47:13.512" (#695). It
     * is formatted here the way every other prayer time in the app is — [formatClock], in the
     * user's 12/24-hour setting and the default locale.
     *
     * Anything that is not an ISO date-time is returned as given: the "test all notifications"
     * action sends hand-written times ("05:30 AM") that are already for display.
     */
    fun displayPrayerTime(prayerTimeExtra: String, use24Hour: Boolean): String = try {
        LocalDateTime.parse(prayerTimeExtra).formatClock(use24Hour)
    } catch (_: DateTimeParseException) {
        prayerTimeExtra
    }

    /**
     * The prayer's name in the app's language, from a raw type/name string ("FAJR", "Fajr").
     * Anything that is not one of the six is title-cased as given.
     */
    fun prayerLabel(context: Context, prayerName: String): String = when (prayerName.uppercase()) {
        "FAJR" -> context.getString(R.string.prayer_fajr)
        "SUNRISE" -> context.getString(R.string.prayer_sunrise)
        "DHUHR" -> context.getString(R.string.prayer_dhuhr)
        "ASR" -> context.getString(R.string.prayer_asr)
        "MAGHRIB" -> context.getString(R.string.prayer_maghrib)
        "ISHA" -> context.getString(R.string.prayer_isha)
        else -> prayerName.lowercase().replaceFirstChar { it.uppercase() }
    }

    /**
     * A short reflection (hadith / aya / encouragement) shown on the expanded
     * notification, below the reminder line.
     */
    fun getPrayerMessage(context: Context, prayerName: String): String {
        return when (prayerName.uppercase()) {
            "FAJR" -> context.pick(R.array.notif_reflections_fajr)
            "SUNRISE" -> context.pick(R.array.notif_reflections_sunrise)
            "DHUHR" -> context.pick(R.array.notif_reflections_dhuhr)
            "ASR" -> context.pick(R.array.notif_reflections_asr)
            "MAGHRIB" -> context.pick(R.array.notif_reflections_maghrib)
            "ISHA" -> context.pick(R.array.notif_reflections_isha)
            else -> context.getString(
                R.string.notif_reflection_generic, prayerLabel(context, prayerName)
            )
        }
    }

    /**
     * Short, calm one-line reminder for the collapsed notification (and the
     * first line when expanded). No nested quotes — the time already lives in
     * the title, so this is purely the gentle nudge to pray.
     */
    fun getShortMessage(context: Context, prayerName: String): String {
        return when (prayerName.uppercase()) {
            "FAJR" -> context.getString(R.string.notif_short_fajr)
            "SUNRISE" -> context.getString(R.string.notif_short_sunrise)
            "DHUHR" -> context.getString(R.string.notif_short_dhuhr)
            "ASR" -> context.getString(R.string.notif_short_asr)
            "MAGHRIB" -> context.getString(R.string.notif_short_maghrib)
            "ISHA" -> context.getString(R.string.notif_short_isha)
            else -> context.getString(R.string.notif_short_generic, prayerLabel(context, prayerName))
        }
    }

    /**
     * Get a pre-reminder notification title.
     */
    fun getPreReminderTitle(context: Context, prayerName: String, minutesBefore: Int): String {
        return context.resources.getQuantityString(
            R.plurals.notif_pre_reminder_title,
            minutesBefore,
            prayerName,
            minutesBefore
        )
    }

    /**
     * Get a pre-reminder notification message.
     */
    fun getPreReminderMessage(context: Context, prayerName: String): String {
        return listOf(
            context.getString(R.string.notif_pre_reminder_1),
            context.getString(R.string.notif_pre_reminder_2),
            context.getString(R.string.notif_pre_reminder_3),
            context.getString(R.string.notif_pre_reminder_4)
        ).random()
    }

    /** Title for the weekly Friday (Jummah) reminder. */
    fun getFridayReminderTitle(context: Context): String =
        context.getString(R.string.notif_friday_title)

    /** Short one-line body for the Friday reminder. */
    fun getFridayReminderMessage(context: Context): String = listOf(
        context.getString(R.string.notif_friday_1),
        context.getString(R.string.notif_friday_2),
        context.getString(R.string.notif_friday_3)
    ).random()

    /** Title for the daily khatam reading reminder. */
    fun getKhatamReminderTitle(context: Context): String =
        context.getString(R.string.notif_khatam_title)

    /**
     * Body for the khatam reminder. The wording is chosen from [pace] so a reader who
     * has slipped gets a nudge to catch up rather than the same neutral line.
     */
    fun getKhatamReminderBody(
        context: Context,
        khatamName: String,
        ayahsToday: Int,
        pace: KhatamPace
    ): String = when (pace) {
        KhatamPace.ON_TRACK -> context.resources.getQuantityString(
            R.plurals.notif_khatam_body_on_track, ayahsToday, khatamName, ayahsToday
        )

        KhatamPace.BEHIND, KhatamPace.SLIGHTLY_BEHIND -> context.resources.getQuantityString(
            R.plurals.notif_khatam_body_behind, ayahsToday, khatamName, ayahsToday
        )

        KhatamPace.NOT_STARTED -> context.resources.getQuantityString(
            R.plurals.notif_khatam_body_generic, ayahsToday, khatamName, ayahsToday
        )
    }

    /** Expanded body for the Friday reminder — the Sunnah preparations. */
    fun getFridayReminderBigText(context: Context): String =
        context.getString(R.string.notif_friday_bigtext)

    /**
     * Get a contextual greeting based on time of day.
     *
     * @param clock where "now" comes from — the same seam `PrayerNotificationScheduler` takes.
     *   Read from the wall clock, a test of this exercised one of the five branches depending on
     *   the hour it ran, so `:app`'s coverage moved with the time of day. Tests pass a fixed
     *   clock; callers leave the default, which is read fresh on every call.
     */
    fun getTimeBasedGreeting(
        context: Context,
        clock: () -> Clock = { Clock.systemDefaultZone() },
    ): String {
        val hour = LocalTime.now(clock()).hour
        return when {
            hour < 6 -> context.getString(R.string.notif_greeting_predawn)
            hour < 12 -> context.getString(R.string.notif_greeting_morning)
            hour < 17 -> context.getString(R.string.notif_greeting_afternoon)
            hour < 20 -> context.getString(R.string.notif_greeting_evening)
            else -> context.getString(R.string.notif_greeting_night)
        }
    }

    /**
     * Generate daily summary notification content.
     */
    fun getDailySummaryContent(
        context: Context,
        prayedCount: Int,
        missedCount: Int,
        missedPrayers: List<String>
    ): DailySummaryContent {
        val totalPrayers = 5 // Excluding sunrise

        return when {
            prayedCount == totalPrayers -> {
                DailySummaryContent(
                    title = context.getString(R.string.notif_summary_title_all_complete),
                    message = context.pick(R.array.notif_summary_all_done_messages),
                    bigText = context.getString(R.string.notif_summary_big_all_done, totalPrayers),
                    isPositive = true
                )
            }

            missedCount == totalPrayers -> {
                DailySummaryContent(
                    title = context.getString(R.string.notif_summary_title_default),
                    message = context.pick(R.array.notif_summary_all_missed_messages),
                    bigText = context.getString(R.string.notif_summary_big_all_missed),
                    isPositive = false
                )
            }

            else -> {
                val missedList = missedPrayers.joinToString(", ")
                DailySummaryContent(
                    title = context.getString(R.string.notif_summary_title_default),
                    message = context.getString(
                        R.string.notif_summary_count,
                        prayedCount,
                        totalPrayers
                    ),
                    bigText = buildString {
                        append(
                            context.getString(
                                R.string.notif_summary_big_progress, prayedCount, totalPrayers
                            )
                        )
                        append("\n\n")
                        if (missedPrayers.isNotEmpty()) {
                            append(context.getString(R.string.notif_summary_big_missed, missedList))
                            append("\n\n")
                        }
                        append(context.pick(R.array.notif_summary_some_missed_messages))
                        append("\n\n")
                        append(context.getString(R.string.notif_summary_big_closing))
                    },
                    isPositive = prayedCount > missedCount
                )
            }
        }
    }

    data class DailySummaryContent(
        val title: String,
        val message: String,
        val bigText: String,
        val isPositive: Boolean
    )
}
