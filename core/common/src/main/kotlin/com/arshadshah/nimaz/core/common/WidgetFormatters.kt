package com.arshadshah.nimaz.core.common

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Clock formatting shared by the prayer widgets, rendered in the device's
 * default locale (localized am/pm marker and digits — Nimaz is worldwide).
 *
 * @param includeAmPm when true, appends the locale's am/pm marker (used by the
 *        next-prayer widget); when false, returns a bare "h:mm" (used by the
 *        compact prayer-times grid). Ignored when [use24Hour] is true.
 * @param use24Hour the user's 24-hour-clock preference; renders "HH:mm".
 */
fun formatWidgetTime(
    hour: Int,
    minute: Int,
    includeAmPm: Boolean = false,
    use24Hour: Boolean = false,
): String {
    if (use24Hour || includeAmPm) return formatClockTime(hour, minute, use24Hour)
    // 12-hour without the am/pm marker — the grid is too narrow for it.
    return LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        .format(DateTimeFormatter.ofPattern("h:mm"))
}

/**
 * The words a countdown is written in. `:core:common` sits below every resource module, so it
 * cannot read a string itself: the widgets build this from their own `strings.xml` (in each
 * shipped language) and hand it in, and [formatWidgetCountdown] only does the arithmetic.
 */
interface CountdownUnits {
    /** "2h 5m" — [hours] whole hours and [minutes] minutes. */
    fun hoursAndMinutes(hours: Long, minutes: Long): String

    /** "14m" — under an hour. */
    fun minutes(minutes: Long): String

    /** "<1m" — something left, but less than a minute. */
    val underAMinute: String
}

/**
 * Format a remaining duration (in whole seconds) as a compact countdown such as "2h 5m", "14m"
 * or "<1m", in the words [units] supplies. Non-positive durations render as an em dash.
 *
 * **Minute precision, rounded up (D8).** The widgets redraw about once a minute, so the seconds
 * figure this used to show ("14m 37s") sat still and was wrong by up to a minute. Rounding up
 * keeps the countdown from ever claiming less time than is left — "16m" with 15m 42s to go, and
 * never "0m" while the prayer is still ahead: anything under a minute reads "<1m".
 */
fun formatWidgetCountdown(totalSeconds: Long, units: CountdownUnits): String {
    if (totalSeconds <= 0L) return "—"
    if (totalSeconds < 60L) return units.underAMinute
    val totalMinutes = (totalSeconds + 59) / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) units.hoursAndMinutes(hours, minutes) else units.minutes(minutes)
}
