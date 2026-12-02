package com.arshadshah.nimaz.presentation.foundation.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Pure date helpers for laying out and labelling the calendar grid. No Compose
 * or UI dependencies — easy to unit-test and reuse.
 */

/**
 * Builds the date grid for a month, including padding days from the previous
 * month to fill the first week. Returns 5 weeks (35 cells) for months that
 * fit, or 6 weeks (42 cells) for months that need the extra row — e.g. a
 * 31-day month starting on Friday/Saturday wraps over 6 weeks and the
 * previous hard-coded 35-cell list silently truncated the last days.
 */
internal fun buildCalendarDays(
    yearMonth: YearMonth,
    firstDayOfWeek: DayOfWeek = DayOfWeek.SUNDAY,
): List<LocalDate> {
    val firstOfMonth = yearMonth.atDay(1)
    // Days between the week's first day and the 1st, wrapping: Monday-first and the 1st on a
    // Thursday gives 3 leading days.
    val offset = (firstOfMonth.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val startDate = firstOfMonth.minusDays(offset.toLong())
    val totalDays = offset + yearMonth.lengthOfMonth()
    val weeks = ((totalDays + 6) / 7).coerceIn(5, 6)
    return List(weeks * 7) { startDate.plusDays(it.toLong()) }
}

/**
 * Default "Month Year" header title in [locale], e.g. "January 2026" / "Januar 2026".
 */
internal fun YearMonth.formatDefault(locale: Locale = Locale.getDefault()): String {
    val monthName = month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
        .replaceFirstChar { it.titlecase(locale) }
    return "$monthName $year"
}

/** The seven days of a week in display order, starting on [firstDayOfWeek]. */
internal fun weekOrder(firstDayOfWeek: DayOfWeek): List<DayOfWeek> =
    List(7) { firstDayOfWeek.plus(it.toLong()) }

/** The locale's first day of the week (Monday in Germany and Turkey, Sunday in the US). */
internal fun firstDayOfWeek(locale: Locale): DayOfWeek = WeekFields.of(locale).firstDayOfWeek

/** A short, uppercase weekday header label in [locale] ("MON", "MO", "LUN"). */
internal fun weekdayLabel(day: DayOfWeek, locale: Locale): String =
    day.getDisplayName(TextStyle.SHORT_STANDALONE, locale).uppercase(locale)
