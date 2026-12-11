package com.arshadshah.nimaz.presentation.viewmodel.calendar

import androidx.lifecycle.SavedStateHandle
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.model.IslamicEventType
import com.arshadshah.nimaz.domain.repository.FakeHijriSettings
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import com.arshadshah.nimaz.domain.usecase.IslamicEventUseCases
import com.arshadshah.nimaz.domain.usecase.calendar.BuildCalendarMonthUseCase
import com.arshadshah.nimaz.domain.usecase.calendar.BuildHijriMonthUseCase
import com.arshadshah.nimaz.domain.usecase.calendar.CalendarUseCases
import com.arshadshah.nimaz.domain.usecase.calendar.GetEventsForDateUseCase
import com.arshadshah.nimaz.domain.usecase.calendar.GetEventsForMonthUseCase
import com.arshadshah.nimaz.domain.usecase.calendar.GetUpcomingEventsUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * The rest of the calendar's behaviour: the upcoming list, stepping a month, a content fault,
 * and opening on a Hijri month (`Route.IslamicMonth`).
 *
 * `CalendarViewModelTest` pins the Gregorian grid and the month/title divergence that made it
 * stick.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarNavigationTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var useCases: IslamicEventUseCases
    private lateinit var viewModel: CalendarViewModel

    private val today = LocalDate.of(2026, 3, 20)

    private fun event(id: String, month: Int, day: Int) = IslamicEvent(
        id = id,
        nameArabic = "",
        nameEnglish = id,
        description = null,
        hijriMonth = month,
        hijriDay = day,
        eventType = IslamicEventType.HOLIDAY,
        isHoliday = true,
        isFastingDay = false,
        isNightOfPower = false,
        gregorianDate = null,
        year = null,
        notes = null,
        priority = 0,
    )

    private fun build(events: List<IslamicEvent> = emptyList()) {
        useCases = mockk(relaxed = true)
        coEvery { useCases.getAllEvents() } returns flowOf(events)
        newViewModel()
    }

    /** [route] is what type-safe navigation puts in the entry's handle for `Route.IslamicMonth`. */
    private fun newViewModel(
        route: Map<String, Any> = emptyMap(),
        hijriOffset: Int = 0,
    ) {
        val forDate = GetEventsForDateUseCase()
        viewModel = CalendarViewModel(
            useCases,
            CalendarUseCases(
                buildGregorianMonth = BuildCalendarMonthUseCase(forDate),
                buildHijriMonth = BuildHijriMonthUseCase(forDate),
                eventsForMonth = GetEventsForMonthUseCase(),
                upcomingEvents = GetUpcomingEventsUseCase(),
                eventsForDate = forDate,
            ),
            FakeTodayProvider(today),
            RecordingTelemetry(),
            dispatcher,
            FakeHijriSettings(hijriOffset),
            SavedStateHandle(route),
        )
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        build()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- Upcoming events ----

    @Test
    fun `an upcoming event is dated in the year it will actually happen`() = runTest(dispatcher) {
        build(listOf(event("eid-al-fitr", month = 10, day = 1)))
        advanceUntilIdle()

        val upcoming = viewModel.calendarState.value.upcomingEvents
        assertThat(upcoming).isNotEmpty()
        upcoming.forEach {
            assertThat(it.gregorianDate).isNotNull()
            assertThat(it.gregorianDate!!).isAtLeast(today)
        }
    }

    @Test
    fun `no events means an empty upcoming list`() = runTest(dispatcher) {
        advanceUntilIdle()

        assertThat(viewModel.calendarState.value.upcomingEvents).isEmpty()
    }

    // ---- Stepping a month ----

    @Test
    fun `stepping forward and back returns to the month it started on`() = runTest(dispatcher) {
        advanceUntilIdle()
        val start = viewModel.calendarState.value.currentMonth?.displayedMonth

        viewModel.onEvent(CalendarEvent.NavigateToNextMonth)
        advanceUntilIdle()
        assertThat(viewModel.calendarState.value.currentMonth?.displayedMonth).isNotEqualTo(start)

        viewModel.onEvent(CalendarEvent.NavigateToPreviousMonth)
        advanceUntilIdle()
        assertThat(viewModel.calendarState.value.currentMonth?.displayedMonth).isEqualTo(start)
    }

    @Test
    fun `steps taken before a grid is built are not lost`() = runTest(dispatcher) {
        // Each step is relative to the month last asked for, not the last one drawn: stepping
        // relative to the drawn grid dropped a tap that arrived mid-build, and a redraw (events
        // arriving, the day changing) landing mid-build put the grid back where it was.
        viewModel.onEvent(CalendarEvent.NavigateToNextMonth)
        viewModel.onEvent(CalendarEvent.NavigateToNextMonth)
        advanceUntilIdle()

        assertThat(viewModel.calendarState.value.currentMonth?.displayedMonth)
            .isEqualTo(YearMonth.from(today).plusMonths(2))
    }

    @Test
    fun `stepping a month before the grid exists still leaves a grid`() = runTest(dispatcher) {
        useCases = mockk(relaxed = true)
        coEvery { useCases.getAllEvents() } returns flow {
            throw IllegalStateException("no content")
        }
        newViewModel()
        // Deliberately without advanceUntilIdle: the grid has not been built yet.
        viewModel.onEvent(CalendarEvent.NavigateToNextMonth)
        viewModel.onEvent(CalendarEvent.NavigateToPreviousMonth)
        advanceUntilIdle()

        assertThat(viewModel.calendarState.value.currentMonth?.displayedMonth)
            .isEqualTo(YearMonth.from(today))
    }

    // ---- A content fault ----

    @Test
    fun `a failed event read costs the markers, not the grid`() = runTest(dispatcher) {
        // `loadToday()` used to run inside the events `try`, so a throw left `currentMonth` null
        // and the whole screen rendered nothing.
        useCases = mockk(relaxed = true)
        coEvery { useCases.getAllEvents() } returns flow { throw IllegalStateException("no content") }
        newViewModel()
        advanceUntilIdle()

        val state = viewModel.calendarState.value
        assertThat(state.currentMonth).isNotNull()
        assertThat(state.error).isNotNull()
    }

    // ---- Opening on a Hijri month (Route.IslamicMonth) ----

    @Test
    fun `opening on a hijri month shows the month its first day falls in, with that day selected`() =
        runTest(dispatcher) {
            newViewModel(route = mapOf("month" to 9, "year" to 1447))
            advanceUntilIdle()

            val state = viewModel.calendarState.value
            val selected = state.selectedDate
            assertThat(state.selectedHijriDate?.month).isEqualTo(9)
            assertThat(state.selectedHijriDate?.day).isEqualTo(1)
            assertThat(state.selectedHijriDate?.year).isEqualTo(1447)
            // The grid is the Gregorian month that day is in — not today's (March 2026).
            assertThat(state.currentMonth!!.days.any { it.gregorianDate == selected }).isTrue()
            assertThat(selected).isNotEqualTo(today)
        }

    @Test
    fun `opening on a hijri month honours the user's adjustment`() = runTest(dispatcher) {
        // The link was resolved before the adjustment was read, and the adjustment's redraw
        // then kept the *Gregorian* date — so with -1 set, a link to Ramadan selected 30 Sha'ban.
        newViewModel(route = mapOf("month" to 9, "year" to 1447), hijriOffset = -1)
        advanceUntilIdle()

        val state = viewModel.calendarState.value
        assertThat(state.selectedHijriDate?.day).isEqualTo(1)
        assertThat(state.selectedHijriDate?.month).isEqualTo(9)
        assertThat(state.selectedDate)
            .isEqualTo(HijriDateCalculator.toGregorian(1, 9, 1447).plusDays(1))
        assertThat(state.currentMonth!!.days.any { it.gregorianDate == state.selectedDate }).isTrue()
    }

    @Test
    fun `a hijri year the calendar cannot convert leaves the screen on today`() = runTest(dispatcher) {
        newViewModel(route = mapOf("month" to 9, "year" to 99999))
        advanceUntilIdle()

        assertThat(viewModel.calendarState.value.selectedDate).isEqualTo(today)
        assertThat(viewModel.calendarState.value.currentMonth?.displayedMonth)
            .isEqualTo(YearMonth.from(today))
    }

    @Test
    fun `without a hijri month in the route the calendar opens on today`() = runTest(dispatcher) {
        advanceUntilIdle()

        assertThat(viewModel.calendarState.value.selectedDate).isEqualTo(today)
    }
}
