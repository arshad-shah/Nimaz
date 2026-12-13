package com.arshadshah.nimaz.widget.hijridate

import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.domain.calendar.UserHijriCalendar
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate

/**
 * What the Hijri-date widget shows.
 *
 * `HijriDateWorker.doWork()` returns early when no widget is placed, which is always the case on
 * a test device, so none of this was covered by `WidgetWorkersTest` (#474).
 */
class HijriDateWidgetDataSourceTest {

    private val settings: SettingsRepository = mockk(relaxed = true)
    private val todayProvider: TodayProvider = mockk(relaxed = true)

    /** A Wednesday, so the weekday label is unambiguous. */
    private val wednesday = LocalDate.of(2026, 8, 12)

    private fun dataSource() = HijriDateWidgetDataSource(settings, todayProvider)

    private fun given(offset: Int) {
        every { settings.hijriDayOffset } returns flowOf(offset)
        every { todayProvider.today() } returns wednesday
    }

    @Test
    fun `with no offset the Gregorian half is today`() = runTest {
        given(offset = 0)

        val data = dataSource().load()

        assertThat(data.gregorianDayOfWeek).isEqualTo("Wednesday")
        assertThat(data.gregorianDate).isEqualTo("12 Aug")
    }

    @Test
    fun `the Hijri half is populated`() = runTest {
        given(offset = 0)

        val data = dataSource().load()

        assertThat(data.hijriDay).isIn(1..30)
        assertThat(data.hijriMonth).isNotEmpty()
        assertThat(data.hijriYear).isGreaterThan(1400)
    }

    /**
     * `hijriDayOffset` is a moon-sighting correction to the *Hijri* date. It used to be added to
     * the Gregorian date beside it too, so a user who set +1 saw tomorrow's weekday and date — a
     * date the phone knows exactly (#715, née #509).
     */
    @Test
    fun `the offset moves the Hijri half and leaves the Gregorian half on today`() = runTest {
        given(offset = 1)

        val data = dataSource().load()

        assertThat(data.gregorianDayOfWeek).isEqualTo("Wednesday")
        assertThat(data.gregorianDate).isEqualTo("12 Aug")
        assertThat(data.hijriDay).isEqualTo(UserHijriCalendar.hijriOf(wednesday, 1).day)
    }

    @Test
    fun `a negative offset leaves the Gregorian half on today too`() = runTest {
        given(offset = -1)

        val data = dataSource().load()

        assertThat(data.gregorianDayOfWeek).isEqualTo("Wednesday")
        assertThat(data.gregorianDate).isEqualTo("12 Aug")
    }
}
