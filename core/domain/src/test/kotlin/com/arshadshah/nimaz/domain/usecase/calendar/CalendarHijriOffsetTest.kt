package com.arshadshah.nimaz.domain.usecase.calendar

import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.model.IslamicEventType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The user's Hijri day adjustment, applied to the calendar (C6).
 *
 * `hijriDayOffset` corrects the tabular date for local moon sighting. The widget, Home and the
 * fasting tab already honour it, so with −1 set they said 14 Ramadan while the calendar said
 * 15 and drew Eid a day early. An offset `o` means the Hijri date of Gregorian day `g` is the
 * tabular date of `g + o`, so an event on Hijri day `H` falls on `tabular(H) − o`.
 */
class CalendarHijriOffsetTest {

    private val forDate = GetEventsForDateUseCase()
    private val buildMonth = BuildCalendarMonthUseCase(forDate)
    private val buildHijriMonth = BuildHijriMonthUseCase(forDate)
    private val eventsForMonth = GetEventsForMonthUseCase()
    private val upcoming = GetUpcomingEventsUseCase()

    /** The Gregorian day the tabular calendar calls 15 Ramadan 1447. */
    private val tabular15Ramadan = HijriDateCalculator.toGregorian(15, 9, 1447)
    private val tabularEid = HijriDateCalculator.toGregorian(1, 10, 1447)

    private val eid = IslamicEvent(
        id = "eid_al_fitr",
        nameArabic = "",
        nameEnglish = "Eid al-Fitr",
        description = null,
        hijriMonth = 10,
        hijriDay = 1,
        eventType = IslamicEventType.HOLIDAY,
        isHoliday = true,
        isFastingDay = false,
        isNightOfPower = false,
        gregorianDate = null,
        year = null,
        notes = null,
        priority = 0,
    )

    @Test
    fun `with -1 the month grid calls the tabular 15 Ramadan the 14th`() {
        val month = buildMonth(
            tabular15Ramadan.monthValue, tabular15Ramadan.year, emptyList(), tabular15Ramadan,
            offsetDays = -1,
        )

        val day = month.days.single { it.gregorianDate == tabular15Ramadan }
        assertThat(day.hijriDate.day).isEqualTo(14)
        assertThat(day.hijriDate.month).isEqualTo(9)
    }

    @Test
    fun `with no offset the grid is the tabular calendar`() {
        val month = buildMonth(
            tabular15Ramadan.monthValue, tabular15Ramadan.year, emptyList(), tabular15Ramadan,
        )

        assertThat(month.days.single { it.gregorianDate == tabular15Ramadan }.hijriDate.day)
            .isEqualTo(15)
    }

    @Test
    fun `with -1 Eid's marker moves to the day after the tabular Eid`() {
        val month = buildMonth(
            tabularEid.monthValue, tabularEid.year, listOf(eid), tabularEid, offsetDays = -1,
        )

        assertThat(month.days.single { it.gregorianDate == tabularEid }.events).isEmpty()
        assertThat(month.days.single { it.gregorianDate == tabularEid.plusDays(1) }.events)
            .containsExactly(eid)
    }

    @Test
    fun `with +1 a Hijri month's days start one Gregorian day earlier`() {
        val days = buildHijriMonth(9, 1447, emptyList(), tabular15Ramadan, offsetDays = 1)

        assertThat(days.first().gregorianDate)
            .isEqualTo(HijriDateCalculator.toGregorian(1, 9, 1447).minusDays(1))
    }

    @Test
    fun `the month's event list dates Eid by the adjusted calendar`() {
        val result = eventsForMonth(tabularEid.monthValue, tabularEid.year, listOf(eid), offsetDays = -1)

        assertThat(result.single().gregorianDate).isEqualTo(tabularEid.plusDays(1))
    }

    @Test
    fun `upcoming dates Eid by the adjusted calendar`() {
        val result = upcoming(listOf(eid), tabular15Ramadan, offsetDays = -1)

        assertThat(result.single().gregorianDate).isEqualTo(tabularEid.plusDays(1))
    }

    @Test
    fun `with -1, Eid is still upcoming on the tabular Eid day itself`() {
        // On the tabular Eid the adjusted calendar is still in Ramadan: Eid is tomorrow.
        val result = upcoming(listOf(eid), tabularEid, offsetDays = -1)

        assertThat(result.single().gregorianDate).isEqualTo(tabularEid.plusDays(1))
    }
}
