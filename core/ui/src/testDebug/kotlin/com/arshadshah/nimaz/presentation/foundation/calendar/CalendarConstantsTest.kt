package com.arshadshah.nimaz.presentation.foundation.calendar

import com.google.common.truth.Truth.assertThat
import java.time.DayOfWeek
import java.time.YearMonth
import java.util.Locale
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CalendarConstantsTest {

    @Test
    fun `a week has seven days starting on the given day`() {
        assertThat(weekOrder(DayOfWeek.MONDAY)).hasSize(7)
        assertThat(weekOrder(DayOfWeek.MONDAY).first()).isEqualTo(DayOfWeek.MONDAY)
        assertThat(weekOrder(DayOfWeek.SUNDAY).last()).isEqualTo(DayOfWeek.SATURDAY)
    }

    @Test
    fun `English labels are the familiar uppercase abbreviations, Sunday first in the US`() {
        assertThat(weekOrder(firstDayOfWeek(Locale.US)).map { weekdayLabel(it, Locale.US) })
            .containsExactly("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT").inOrder()
    }

    @Test
    fun `German and Turkish weeks start on Monday and are not English`() {
        assertThat(firstDayOfWeek(Locale.GERMANY)).isEqualTo(DayOfWeek.MONDAY)
        assertThat(firstDayOfWeek(Locale.forLanguageTag("tr-TR"))).isEqualTo(DayOfWeek.MONDAY)
        assertThat(weekdayLabel(DayOfWeek.MONDAY, Locale.GERMANY)).isNotEqualTo("MON")
    }

    @Test
    fun `Friday is the emphasised day`() {
        assertThat(EMPHASISED_WEEKDAY).isEqualTo(DayOfWeek.FRIDAY)
    }

    @Test
    fun `a Monday-first grid puts the right number of leading days before the first`() {
        // 1 January 2026 is a Thursday: three leading days with a Monday start, four with Sunday.
        assertThat(buildCalendarDays(YearMonth.of(2026, 1), DayOfWeek.MONDAY).first().dayOfMonth)
            .isEqualTo(29)
        assertThat(buildCalendarDays(YearMonth.of(2026, 1), DayOfWeek.SUNDAY).first().dayOfMonth)
            .isEqualTo(28)
    }

    @Test
    fun `the default month title follows the locale`() {
        assertThat(YearMonth.of(2026, 1).formatDefault(Locale.GERMANY)).isEqualTo("Januar 2026")
        assertThat(YearMonth.of(2026, 1).formatDefault(Locale.US)).isEqualTo("January 2026")
    }
}
