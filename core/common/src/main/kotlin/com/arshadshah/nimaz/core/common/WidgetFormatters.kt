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
 * shipped language) and hand it in, and [formatMinuteCountdown] only does the arithmetic.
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
 * Write [parts] as a compact countdown such as "2h 5m", "14m" or "<1m", in the words [units]
 * supplies. An elapsed countdown renders as an em dash.
 *
 * **Minute precision, rounded up (D8).** The widgets redraw about once a minute, so the seconds
 * figure they used to show ("14m 37s") sat still and was wrong by up to a minute. The rounding is
 * [minuteCountdown]'s, the same rule the in-app countdowns use with seconds hidden (#726) — this
 * function only picks the words.
 */
fun formatMinuteCountdown(parts: CountdownParts, units: CountdownUnits): String =
    when (val countdown = minuteCountdown(parts)) {
        MinuteCountdown.Elapsed -> "—"
        MinuteCountdown.UnderAMinute -> units.underAMinute
        is MinuteCountdown.Minutes -> units.minutes(countdown.minutes)
        is MinuteCountdown.HoursAndMinutes -> units.hoursAndMinutes(countdown.hours, countdown.minutes)
    }
