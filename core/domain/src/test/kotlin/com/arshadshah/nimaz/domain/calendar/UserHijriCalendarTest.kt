package com.arshadshah.nimaz.domain.calendar

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.temporal.ChronoUnit

/**
 * The user's Hijri calendar around 1 Ramadan, at offsets −1, 0 and +1.
 *
 * Pinned against the projection Calendar already uses — `tabular − offset` — so the fasting
 * tracker and the monthly table cannot drift from it again.
 */
class UserHijriCalendarTest {

    private val year = 1447
    private val tabularFirst = HijriDateCalculator.getFirstDayOfRamadan(year)

    @Test
    fun `zero offset is the tabular calendar`() {
        assertThat(UserHijriCalendar.hijriOf(tabularFirst, 0))
            .isEqualTo(HijriDateCalculator.toHijri(tabularFirst))
        assertThat(UserHijriCalendar.ramadanDays(year, 0).start).isEqualTo(tabularFirst)
    }

    @Test
    fun `plus one starts Ramadan the day before the tabular calendar does`() {
        val eve = tabularFirst.minusDays(1)
        assertThat(UserHijriCalendar.isRamadan(eve, 1)).isTrue()
        assertThat(UserHijriCalendar.hijriOf(eve, 1).day).isEqualTo(1)
        assertThat(UserHijriCalendar.isRamadan(eve, 0)).isFalse()
        assertThat(UserHijriCalendar.ramadanDays(year, 1).start).isEqualTo(eve)
    }

    @Test
    fun `minus one starts Ramadan the day after the tabular calendar does`() {
        assertThat(UserHijriCalendar.isRamadan(tabularFirst, -1)).isFalse()
        assertThat(UserHijriCalendar.isRamadan(tabularFirst.plusDays(1), -1)).isTrue()
        assertThat(UserHijriCalendar.hijriOf(tabularFirst.plusDays(1), -1).day).isEqualTo(1)
        assertThat(UserHijriCalendar.ramadanDays(year, -1).start).isEqualTo(tabularFirst.plusDays(1))
    }

    @Test
    fun `the shifted month keeps the tabular length and agrees with hijriOf at both ends`() {
        listOf(-2, -1, 0, 1, 2).forEach { offset ->
            val days = UserHijriCalendar.ramadanDays(year, offset)
            assertThat(ChronoUnit.DAYS.between(days.start, days.endInclusive) + 1)
                .isEqualTo(HijriDateCalculator.getDaysInHijriMonth(year, 9).toLong())
            assertThat(UserHijriCalendar.hijriOf(days.start, offset).day).isEqualTo(1)
            assertThat(UserHijriCalendar.isRamadan(days.start.minusDays(1), offset)).isFalse()
            assertThat(UserHijriCalendar.isRamadan(days.endInclusive, offset)).isTrue()
            assertThat(UserHijriCalendar.isRamadan(days.endInclusive.plusDays(1), offset)).isFalse()
        }
    }
}
