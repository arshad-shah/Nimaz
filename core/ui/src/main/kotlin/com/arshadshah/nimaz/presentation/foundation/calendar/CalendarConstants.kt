package com.arshadshah.nimaz.presentation.foundation.calendar

/**
 * Static, non-UI constants for the calendar component.
 */

/**
 * The weekday the header emphasises, as a nod to Jumu'ah. Weekday labels themselves come from
 * the app's locale ([weekdayLabel]) and the week starts on the locale's first day
 * ([firstDayOfWeek]) — they used to be a fixed English, Sunday-first list (U10).
 */
internal val EMPHASISED_WEEKDAY: java.time.DayOfWeek = java.time.DayOfWeek.FRIDAY
