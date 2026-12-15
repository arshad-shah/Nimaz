package com.arshadshah.nimaz.presentation.foundation.calendar

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * The pages a week strip draws: seven days ending on the anchor, then seven before those.
 *
 * A centred window spent three cells on the future every time a tracker opened on today, and a
 * Monday-anchored week spent up to six. These pin that no page reaches past the anchor.
 */
class WeekStripPageTest {

    private val today = LocalDate.of(2026, 12, 15) // a Tuesday

    @Test
    fun `page zero is the anchor and the six days before it`() {
        val page = weekStripPage(today, 0)

        assertThat(page).hasSize(7)
        assertThat(page.first()).isEqualTo(LocalDate.of(2026, 12, 9))
        assertThat(page.last()).isEqualTo(today)
    }

    @Test
    fun `each later page is the seven days before the previous one`() {
        val one = weekStripPage(today, 1)

        assertThat(one.last()).isEqualTo(weekStripPage(today, 0).first().minusDays(1))
        assertThat(one.first()).isEqualTo(LocalDate.of(2026, 12, 2))
    }

    @Test
    fun `a page does not snap to a weekday`() {
        // A Monday anchor and a Tuesday anchor give pages that start a day apart.
        assertThat(weekStripPage(today.minusDays(1), 0).first()).isEqualTo(LocalDate.of(2026, 12, 8))
    }

    @Test
    fun `a page crosses a month and a year boundary without a gap`() {
        val page = weekStripPage(LocalDate.of(2027, 1, 2), 0)

        assertThat(page.zipWithNext().all { (a, b) -> b == a.plusDays(1) }).isTrue()
        assertThat(page.first()).isEqualTo(LocalDate.of(2026, 12, 27))
    }

    @Test
    fun `the page of a date is the page that draws it`() {
        listOf(0L, 3L, 6L, 7L, 13L, 14L, 40L).forEach { back ->
            val date = today.minusDays(back)
            assertThat(weekStripPage(today, weekStripPageOf(today, date))).contains(date)
        }
    }

    @Test
    fun `a date after the anchor belongs to page zero`() {
        assertThat(weekStripPageOf(today, today.plusDays(3))).isEqualTo(0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `there is no page after today's`() {
        weekStripPage(LocalDate.of(2026, 8, 13), -1)
    }
}
