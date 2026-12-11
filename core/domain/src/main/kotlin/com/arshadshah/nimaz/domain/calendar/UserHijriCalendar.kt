package com.arshadshah.nimaz.domain.calendar

import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator.HijriDate
import java.time.LocalDate

/**
 * The Hijri calendar **as this user keeps it** — the tabular (Umm al-Qura) calendar shifted by
 * their `hijriDayOffset`, the setting that matches a local moon sighting.
 *
 * The rule is the one `IslamicEventProjection.inYear` states: the Hijri date of Gregorian day
 * `g` is the tabular date of `g + offset`, so a Hijri day lands on its tabular Gregorian date
 * `− offset`. Calendar, Home and the widget applied it; the fasting tracker and the monthly
 * prayer table called [HijriDateCalculator] directly and did not — so a user who set +1 saw
 * "1 Ramadan" on Home while Fast Tracker still said Sha'ban, logged that day as a voluntary fast,
 * and never created the make-up fast a missed Ramadan day owes.
 *
 * Every function here takes the offset as a **required** parameter, with no default: the bug was
 * an offset nobody passed, and a default of zero is exactly how it went unnoticed.
 */
object UserHijriCalendar {

    /** The user's Hijri date for [date]. */
    fun hijriOf(date: LocalDate, offsetDays: Int): HijriDate =
        HijriDateCalculator.toHijri(date.plusDays(offsetDays.toLong()))

    /** True when [date] falls in Ramadan by the user's calendar. */
    fun isRamadan(date: LocalDate, offsetDays: Int): Boolean =
        hijriOf(date, offsetDays).month == RAMADAN

    /**
     * The Gregorian days of Ramadan [hijriYear] by the user's calendar, first to last inclusive.
     * Its length is the tabular month's: the offset moves the month, it does not resize it.
     */
    fun ramadanDays(hijriYear: Int, offsetDays: Int): ClosedRange<LocalDate> {
        val shift = offsetDays.toLong()
        return HijriDateCalculator.getFirstDayOfRamadan(hijriYear).minusDays(shift)..
            HijriDateCalculator.getLastDayOfRamadan(hijriYear).minusDays(shift)
    }

    /** Ramadan's index in the Hijri year. */
    const val RAMADAN = 9
}
