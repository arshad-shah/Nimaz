package com.arshadshah.nimaz.presentation.foundation.calendar

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * The window a day rail draws.
 *
 * A Monday-anchored week used to sit over a month grid that starts on the locale's first day, so
 * the two put the same days in different weeks. The window is centred on the selection instead,
 * and that is what these pin.
 */
class DayRailWindowTest {

    @Test
    fun `the window is seven days centred on the selection`() {
        val selected = LocalDate.of(2026, 12, 17)

        val window = dayRailWindow(selected)

        assertThat(window).hasSize(7)
        assertThat(window[3]).isEqualTo(selected)
        assertThat(window.first()).isEqualTo(LocalDate.of(2026, 12, 14))
        assertThat(window.last()).isEqualTo(LocalDate.of(2026, 12, 20))
    }

    @Test
    fun `the window does not snap to a weekday`() {
        // A Sunday and the Monday after it get different windows — a week-anchored rail would
        // have given the Monday a window starting on itself.
        val sunday = LocalDate.of(2026, 12, 20)
        val monday = sunday.plusDays(1)

        assertThat(dayRailWindow(sunday).first()).isEqualTo(sunday.minusDays(3))
        assertThat(dayRailWindow(monday).first()).isEqualTo(monday.minusDays(3))
    }

    @Test
    fun `the window crosses a month and a year boundary without a gap`() {
        val window = dayRailWindow(LocalDate.of(2027, 1, 1))

        assertThat(window.zipWithNext().all { (a, b) -> b == a.plusDays(1) }).isTrue()
        assertThat(window.first()).isEqualTo(LocalDate.of(2026, 12, 29))
    }
}
