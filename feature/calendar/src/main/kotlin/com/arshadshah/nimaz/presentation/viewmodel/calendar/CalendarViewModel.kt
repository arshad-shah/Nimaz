package com.arshadshah.nimaz.presentation.viewmodel.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.common.DefaultDispatcher
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.model.HijriDate
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.repository.settings.HijriSettings
import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.domain.usecase.IslamicEventUseCases
import com.arshadshah.nimaz.domain.usecase.calendar.CalendarUseCases
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/**
 * Both calendar destinations: `Route.IslamicCalendar` opens on today, `Route.IslamicMonth`
 * (an announcement's `calendar/{month}/{year}`) on a Hijri month, read from [SavedStateHandle]
 * once, in `init`.
 */
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val islamicEventUseCases: IslamicEventUseCases,
    private val calendarUseCases: CalendarUseCases,
    private val todayProvider: TodayProvider,
    private val telemetry: Telemetry,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    private val hijriSettings: HijriSettings,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private var cachedEvents: List<IslamicEvent> = emptyList()

    /** The date every grid was last built for — the guard that makes rollover detectable. */
    private var renderedFor: LocalDate = todayProvider.today()

    /**
     * The month last asked for, which a redraw rebuilds. Not `currentMonth`: that lags its
     * build, so a redraw landing mid-build would put the grid back on the month before.
     */
    private var requestedMonth: YearMonth = YearMonth.from(renderedFor)

    /**
     * `Route.IslamicMonth`'s Hijri month and year, held until the user's Hijri adjustment is
     * first known. The link names a Hijri day; resolved before the adjustment, it lands a day
     * off once the adjustment arrives.
     */
    private var pendingHijriMonth: Pair<Int, Int>? =
        savedStateHandle.get<Int>("month")?.let { month ->
            savedStateHandle.get<Int>("year")?.let { year -> month to year }
        }

    // One handle per surface, per ARCHITECTURE §4.1: each is re-invoked as the user navigates.
    private var monthJob: Job? = null
    private var upcomingJob: Job? = null

    private val _calendarState =
        MutableStateFlow(CalendarUiState(selectedDate = todayProvider.today()))
    val calendarState: StateFlow<CalendarUiState> = _calendarState.asStateFlow()

    /**
     * The user's Hijri day adjustment (C6). Every Hijri date on this screen goes through it, as
     * it does on Home and the widgets.
     */
    private val offsetDays: Int get() = _calendarState.value.hijriDayOffset

    init {
        // Drawn first, and unconditionally. These need no events — a month grid is dates —
        // so running them inside the events `try` meant one content-database fault left the
        // whole screen blank: no grid, no message, no retry.
        loadToday()
        pendingHijriMonth?.let { (month, year) -> openHijriMonth(month, year) }
        observeEvents()
        observeDateRollover()
        observeHijriOffset()
    }

    private fun observeHijriOffset() {
        launchSafely(telemetry, DOMAIN, "observe_hijri_offset") {
            hijriSettings.hijriDayOffset.distinctUntilChanged().collect { offset ->
                val reopen = pendingHijriMonth.also { pendingHijriMonth = null }
                if (offset == offsetDays) return@collect
                _calendarState.update { it.copy(hijriDayOffset = offset) }
                redraw()
                reopen?.let { (month, year) -> openHijriMonth(month, year) }
            }
        }
    }

    /**
     * Collects the events instead of reading them once.
     *
     * `getAllEvents().first()` was a one-shot read of a reactive source, cached forever. After
     * `ContentArtifactInstaller` replaces the content database mid-session — explicitly
     * supported, see `SUBSYSTEMS.md` §5 — the calendar served the *old* event set until the
     * ViewModel was recreated.
     */
    private fun observeEvents() {
        launchSafely(telemetry, DOMAIN, "load_events") {
            islamicEventUseCases.getAllEvents()
                .catchAndReport(telemetry, DOMAIN, "load_events") { throwable ->
                    // Deliberately no fallback emission: there are no events to report, and
                    // emitting an empty list here would run the collector below and clear
                    // the very error just set.
                    _calendarState.update {
                        it.copy(
                            error = UiError(
                                message = R.string.calendar_events_load_failed,
                                details = throwable.message,
                            ),
                        )
                    }
                }
                .collect { events ->
                    cachedEvents = events
                    _calendarState.update { it.copy(error = null) }
                    redraw()
                }
        }
    }

    /**
     * Re-draws when the day changes underneath an open screen.
     *
     * `isToday` is baked into each `CalendarDay` when its month is generated, so a grid built
     * at 23:59 kept highlighting yesterday until the user navigated away and back.
     */
    private fun observeDateRollover() {
        launchSafely(telemetry, DOMAIN, "observe_today") {
            todayProvider.todayChanges.collect { today ->
                if (today == renderedFor && _calendarState.value.currentMonth != null) return@collect
                renderedFor = today
                redraw()
            }
        }
    }

    /** Re-issues everything scoped to "today" or to the current event set, as one unit. */
    private fun redraw() {
        navigateToMonth(requestedMonth)
        selectDate(_calendarState.value.selectedDate)
        loadUpcomingEvents()
    }

    fun onEvent(event: CalendarEvent) {
        when (event) {
            is CalendarEvent.SelectDate -> {
                telemetry.featureUsed(DOMAIN, "select_date")
                selectDate(event.date)
            }

            CalendarEvent.LoadToday -> loadToday()
            CalendarEvent.NavigateToPreviousMonth -> {
                telemetry.featureUsed(DOMAIN, "navigate_month")
                stepMonth(-1)
            }

            CalendarEvent.NavigateToNextMonth -> {
                telemetry.featureUsed(DOMAIN, "navigate_month")
                stepMonth(1)
            }
        }
    }

    private fun loadToday() {
        val today = todayProvider.today()
        renderedFor = today
        selectDate(today)
        navigateToMonth(YearMonth.from(today))
    }

    private fun selectDate(date: LocalDate) {
        val hijri = HijriDateCalculator.toHijri(date.plusDays(offsetDays.toLong()))
        val hijriDate = HijriDate(day = hijri.day, month = hijri.month, year = hijri.year)
        _calendarState.update {
            it.copy(
                selectedDate = date,
                selectedHijriDate = hijriDate,
                eventsForSelectedDate = calendarUseCases.eventsForDate(cachedEvents, hijriDate),
            )
        }
    }

    private fun stepMonth(by: Long) = navigateToMonth(requestedMonth.plusMonths(by))

    private fun navigateToMonth(month: YearMonth) {
        requestedMonth = month
        monthJob?.cancel()
        monthJob = launchSafely(telemetry, DOMAIN, "navigate_month") {
            // Off the main thread: a month is ~30 Hijri conversions.
            val calendarMonth = withContext(defaultDispatcher) {
                calendarUseCases.buildGregorianMonth(
                    month.monthValue, month.year, cachedEvents, renderedFor, offsetDays,
                )
            }
            _calendarState.update { it.copy(currentMonth = calendarMonth) }
        }
    }

    /**
     * The Gregorian month holding the 1st of Hijri [month] [year], with that day selected.
     *
     * `IslamicMonth(9, 1447)` used to render the calendar with its arguments read and thrown
     * away, so a link to Ramadan opened on whatever month today is. A Hijri year outside what
     * the calendar can convert leaves the screen on today rather than failing — the link is
     * content, and a typo in it must not cost the user the calendar.
     */
    private fun openHijriMonth(month: Int, year: Int) {
        val first = runCatching {
            HijriDateCalculator.toGregorian(1, month, year).minusDays(offsetDays.toLong())
        }.getOrNull() ?: return
        selectDate(first)
        navigateToMonth(YearMonth.from(first))
    }

    private fun loadUpcomingEvents() {
        upcomingJob?.cancel()
        upcomingJob = launchSafely(telemetry, DOMAIN, "load_upcoming") {
            val events = withContext(defaultDispatcher) {
                calendarUseCases.upcomingEvents(cachedEvents, renderedFor, offsetDays = offsetDays)
            }
            _calendarState.update { it.copy(upcomingEvents = events) }
        }
    }

    private companion object {
        private const val DOMAIN = AppAnalytics.Feature.CALENDAR
    }
}
