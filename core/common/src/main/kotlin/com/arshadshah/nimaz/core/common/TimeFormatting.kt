package com.arshadshah.nimaz.core.common

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Canonical wall-clock time formatting for on-screen display.
 *
 * Nimaz is used worldwide, so time is rendered in the device's **default
 * locale**: the am/pm marker and the digits follow the user's locale (e.g.
 * Arabic-Indic numerals "٣:٤٥ م" on an Arabic device). 12-hour ("3:45 PM") by
 * default, 24-hour ("15:45") when [use24Hour] is true — pass the user's
 * `use24HourFormat` preference.
 *
 * This replaces the dozen-odd copy-pasted `String.format("%d:%02d %s", …,
 * "AM"/"PM")` helpers and ad-hoc `DateTimeFormatter.ofPattern("h:mm a",
 * Locale.US/ENGLISH)` instances that previously hardcoded English am/pm.
 *
 * The formatter is built per call so it always reflects the *current* default
 * locale (it can change at runtime without the process restarting).
 */
fun formatClockTime(hour: Int, minute: Int, use24Hour: Boolean): String =
    LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)).formatClock(use24Hour)

/** Format a [LocalTime] for display — see [formatClockTime]. */
fun LocalTime.formatClock(use24Hour: Boolean): String = format(clockFormatter(use24Hour))

/** Format a [LocalDateTime]'s time-of-day for display — see [formatClockTime]. */
fun LocalDateTime.formatClock(use24Hour: Boolean): String = format(clockFormatter(use24Hour))

/**
 * The clock without its am/pm marker — "6:13" rather than "6:13 AM" — for a row of the day's six
 * times laid side by side, where the order already says morning from evening and six markers do
 * not fit a phone. Anywhere a time stands alone, use [formatClock].
 */
fun LocalTime.formatClockCompact(use24Hour: Boolean): String =
    format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm"))

/**
 * This wall-clock time as a fraction of its day: 0f at 00:00, 1f at 24:00, to the minute.
 *
 * The x-axis of `NimazPrayerDayStrip`, and the sky's time of day. Prayer Times, Prayer Settings
 * and the Prayer Tracker each kept a private copy of this one line; it lives here so the three
 * strips cannot place the same prayer in three different places.
 */
fun LocalTime.dayFraction(): Float = (hour * 60 + minute) / 1440f

private fun clockFormatter(use24Hour: Boolean): DateTimeFormatter =
    DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a")

/**
 * Format an elapsed length in minutes as "13h 45m" — used for fasting length
 * (Fajr → Maghrib). This is a duration, not a clock time, so it is independent
 * of the 12/24-hour preference.
 */
fun formatFastLength(minutes: Int): String =
    "${minutes / 60}h ${"%02d".format(minutes % 60)}m"
