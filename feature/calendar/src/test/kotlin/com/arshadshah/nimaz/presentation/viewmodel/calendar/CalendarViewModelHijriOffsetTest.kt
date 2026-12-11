package com.arshadshah.nimaz.presentation.viewmodel.calendar

import androidx.lifecycle.SavedStateHandle
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.model.IslamicEventType
import com.arshadshah.nimaz.domain.repository.settings.HijriSettings
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import com.arshadshah.nimaz.domain.usecase.IslamicEventUseCases
import com.arshadshah.nimaz.domain.usecase.calendar.BuildCalendarMonthUseCase
import com.arshadshah.nimaz.domain.usecase.calendar.BuildHijriMonthUseCase
import com.arshadshah.nimaz.domain.usecase.calendar.CalendarUseCases
import com.arshadshah.nimaz.domain.usecase.calendar.GetEventsForDateUseCase
import com.arshadshah.nimaz.domain.usecase.calendar.GetEventsForMonthUseCase
import com.arshadshah.nimaz.domain.usecase.calendar.GetUpcomingEventsUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The calendar honours the user's Hijri day adjustment (C6).
 *
 * With −1 set, the Hijri-date widget and Home said 14 Ramadan while the calendar said 15, and
 * Eid was marked a day early: the calendar was the one Hijri surface that never read
 * `hijriDayOffset`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelHijriOffsetTest {

    private val dispatcher = StandardTestDispatcher()
    private val tabular15Ramadan = HijriDateCalculator.toGregorian(15, 9, 1447)
    private val tabularEid = HijriDateCalculator.toGregorian(1, 10, 1447)
    private val offset = MutableStateFlow(-1)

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

    private lateinit var eventUseCases: IslamicEventUseCases

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        eventUseCases = mockk(relaxed = true)
        every { eventUseCases.getAllEvents() } returns MutableStateFlow(listOf(eid))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(today: java.time.LocalDate) = CalendarViewModel(
        eventUseCases,
        GetEventsForDateUseCase().let { forDate ->
            CalendarUseCases(
                buildGregorianMonth = BuildCalendarMonthUseCase(forDate),
                buildHijriMonth = BuildHijriMonthUseCase(forDate),
                eventsForMonth = GetEventsForMonthUseCase(),
                upcomingEvents = GetUpcomingEventsUseCase(),
                eventsForDate = forDate,
            )
        },
        FakeTodayProvider(today),
        RecordingTelemetry(),
        dispatcher,
        object : HijriSettings {
            override val hijriDayOffset = offset
        },
        SavedStateHandle(),
    )

    @Test
    fun `with -1 set, the tabular 15 Ramadan is shown as the 14th`() = runTest(dispatcher) {
        val vm = viewModel(tabular15Ramadan)
        advanceUntilIdle()

        assertThat(vm.calendarState.value.selectedHijriDate?.day).isEqualTo(14)
        val day = vm.calendarState.value.currentMonth!!.days.single {
            it.gregorianDate == tabular15Ramadan
        }
        assertThat(day.hijriDate.day).isEqualTo(14)
    }

    @Test
    fun `with -1 set, the tabular Eid day has no Eid and the next day does`() = runTest(dispatcher) {
        val vm = viewModel(tabularEid)
        advanceUntilIdle()

        assertThat(vm.calendarState.value.eventsForSelectedDate).isEmpty()

        vm.onEvent(CalendarEvent.SelectDate(tabularEid.plusDays(1)))
        advanceUntilIdle()

        assertThat(vm.calendarState.value.eventsForSelectedDate.map { it.id })
            .containsExactly("eid_al_fitr")
        assertThat(vm.calendarState.value.upcomingEvents.single().gregorianDate)
            .isEqualTo(tabularEid.plusDays(1))
    }

    @Test
    fun `changing the adjustment redraws the open calendar`() = runTest(dispatcher) {
        val vm = viewModel(tabular15Ramadan)
        advanceUntilIdle()

        offset.value = 0
        advanceUntilIdle()

        assertThat(vm.calendarState.value.selectedHijriDate?.day).isEqualTo(15)
        assertThat(
            vm.calendarState.value.currentMonth!!.days.single {
                it.gregorianDate == tabular15Ramadan
            }.hijriDate.day
        ).isEqualTo(15)
    }
}
