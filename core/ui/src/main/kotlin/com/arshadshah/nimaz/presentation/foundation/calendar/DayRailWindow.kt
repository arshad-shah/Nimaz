package com.arshadshah.nimaz.presentation.foundation.calendar

import java.time.LocalDate

/** How many days either side of the selected date a day rail shows — seven cells in all. */
const val DAY_RAIL_HALF_SPAN: Long = 3L

/**
 * The days a `NimazDayRail` shows: [halfSpan] either side of [selected], centred on it.
 *
 * Centred rather than anchored to a Monday-to-Sunday week, because the month grid under every rail
 * in the app starts its weeks on the **locale's** first day (`firstDayOfWeek`). A Monday-anchored
 * rail over a Sunday-first grid put the same seven days in two different weeks on one screen.
 * Centring also keeps the selection in the middle, so picking a day near either end of a week does
 * not bury it under a run of greyed-out future cells.
 *
 * Lives here, beside the calendar's own week arithmetic, so the trackers draw the same window —
 * and so a ViewModel loading the rail's records asks for exactly the days the rail will show.
 */
fun dayRailWindow(selected: LocalDate, halfSpan: Long = DAY_RAIL_HALF_SPAN): List<LocalDate> =
    (-halfSpan..halfSpan).map { selected.plusDays(it) }
