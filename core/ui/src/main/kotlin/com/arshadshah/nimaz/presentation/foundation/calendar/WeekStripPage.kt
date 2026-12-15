package com.arshadshah.nimaz.presentation.foundation.calendar

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How many days one page of a week strip shows. */
const val WEEK_STRIP_DAYS: Int = 7

/**
 * The days on [page] of a week strip that **ends on** [anchor] — page 0 is the anchor and the six
 * days before it, page 1 the seven before those, and so on back.
 *
 * Ends on the anchor (today, on the trackers) rather than centring on the selection or snapping to
 * a calendar week. The trackers log the past: a centred window spent three of its seven cells on
 * days that cannot be logged every time the screen opened on today, and a Monday-anchored week
 * spent up to six. Pages are rolling, so no page has a future day in it.
 *
 * Grew out of the centred `dayRailWindow` it replaces. Lives beside the calendar's own week
 * arithmetic so a ViewModel that loads a page's records asks for exactly the days the strip draws.
 */
fun weekStripPage(anchor: LocalDate, page: Int, days: Int = WEEK_STRIP_DAYS): List<LocalDate> {
    require(page >= 0) { "page must be 0 or more, was $page" }
    val last = anchor.minusDays(page.toLong() * days)
    return List(days) { last.minusDays((days - 1 - it).toLong()) }
}

/**
 * The page of a strip ending on [anchor] that holds [date]. A date on or after the anchor is on
 * page 0 — the strip has no page later than the anchor's.
 */
fun weekStripPageOf(anchor: LocalDate, date: LocalDate, days: Int = WEEK_STRIP_DAYS): Int {
    val back = ChronoUnit.DAYS.between(date, anchor)
    return if (back <= 0) 0 else (back / days).toInt()
}
