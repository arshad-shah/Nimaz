package com.arshadshah.nimaz.presentation.screens.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalConfiguration
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventBusy
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator.getHijriMonthName
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator.getHijriMonthNameArabic
import com.arshadshah.nimaz.core.common.formatWeekdayDayMonth
import com.arshadshah.nimaz.domain.model.CalendarMonth
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.model.IslamicEventType
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.molecules.IslamicEventCard
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorVariant
import com.arshadshah.nimaz.presentation.components.molecules.calendar.NimazCalendar
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.foundation.calendar.CalendarDayState
import com.arshadshah.nimaz.presentation.foundation.calendar.CalendarLegendItem
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isCompact
import com.arshadshah.nimaz.presentation.viewmodel.calendar.CalendarEvent
import com.arshadshah.nimaz.presentation.viewmodel.calendar.CalendarUiState
import com.arshadshah.nimaz.presentation.viewmodel.calendar.CalendarViewModel
import com.arshadshah.nimaz.presentation.viewmodel.calendar.EventsUiState
import java.time.YearMonth
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslamicCalendarScreen(
    onNavigateBack: () -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
    /** The Hijri month and year to open on, from `Route.IslamicMonth`; null opens on today. */
    openOnHijriMonth: Pair<Int, Int>? = null,
) {
    LaunchedEffect(openOnHijriMonth) {
        openOnHijriMonth?.let { (month, year) ->
            viewModel.onEvent(CalendarEvent.OpenHijriMonth(month, year))
        }
    }
    val state by viewModel.calendarState.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.islamic_calendar),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    NimazIconButton(
                        icon = Icons.Default.Today,
                        onClick = { viewModel.onEvent(CalendarEvent.LoadToday) },
                        contentDescription = stringResource(R.string.today),
                    )
                }
            )
        }
    ) { paddingValues ->
        val windowSizeClass = currentWindowSizeClass()

        if (windowSizeClass.isCompact) {
            CalendarCompactContent(
                state = state,
                eventsState = eventsState,
                viewModel = viewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            )
        } else {
            CalendarTabletContent(
                state = state,
                eventsState = eventsState,
                viewModel = viewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            )
        }
    }
}

@Composable
private fun CalendarCompactContent(
    state: CalendarUiState,
    eventsState: EventsUiState,
    viewModel: CalendarViewModel,
    modifier: Modifier = Modifier
) {
    val scrollbarState = rememberLazyListState()
    NimazScrollbarBox(
        state = scrollbarState,
        modifier = modifier,
    ) {
        LazyColumn(
            state = scrollbarState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = NimazLayout.ScreenGutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                CalendarSection(state = state, viewModel = viewModel)
            }
            if (eventsState.eventsForSelectedDate.isEmpty()) {
                item(key = "selected-day") { SelectedDayCard(state) }
            }
            if (eventsState.eventsForSelectedDate.isNotEmpty()) {
                item {
                    NimazSectionHeader(title = stringResource(R.string.events))
                }
                items(eventsState.eventsForSelectedDate, key = { "day:${it.id}" }) { event ->
                    IslamicEventCard(event = event)
                }
            }
            if (eventsState.upcomingEvents.isNotEmpty()) {
                item {
                    NimazSectionHeader(title = stringResource(R.string.upcoming_events))
                }
                items(eventsState.upcomingEvents.take(5), key = { "upcoming:${it.id}" }) { event ->
                    IslamicEventCard(event = event)
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun CalendarTabletContent(
    state: CalendarUiState,
    eventsState: EventsUiState,
    viewModel: CalendarViewModel,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .padding(horizontal = NimazLayout.ScreenGutter, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Left: Hero card + Calendar. Scrolls, so a landscape tablet never cuts off the last week
        // (U11) — the grid itself is width-capped inside NimazCalendar.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CalendarSection(state = state, viewModel = viewModel)
        }

        // Right: Events
        val scrollbarState = rememberLazyListState()
        NimazScrollbarBox(
            state = scrollbarState,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                state = scrollbarState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (eventsState.eventsForSelectedDate.isNotEmpty()) {
                    item {
                        NimazSectionHeader(title = stringResource(R.string.events))
                    }
                    items(eventsState.eventsForSelectedDate, key = { "day:${it.id}" }) { event ->
                        IslamicEventCard(event = event)
                    }
                }
                if (eventsState.eventsForSelectedDate.isEmpty() && eventsState.upcomingEvents.isNotEmpty()) {
                    item(key = "selected-day") { SelectedDayCard(state) }
                }
                if (eventsState.upcomingEvents.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        NimazSectionHeader(title = stringResource(R.string.upcoming_events))
                    }
                    items(eventsState.upcomingEvents.take(5), key = { "upcoming:${it.id}" }) { event ->
                        IslamicEventCard(event = event)
                    }
                }
                if (eventsState.eventsForSelectedDate.isEmpty() && eventsState.upcomingEvents.isEmpty()) {
                    item {
                        NimazSectionHeader(title = stringResource(R.string.events))
                    }
                    // The pane used to show only the word "Events" over nothing (U11).
                    item {
                        NimazEmptyState(
                            title = stringResource(R.string.calendar_no_events_title),
                            message = stringResource(R.string.calendar_no_events_message),
                            icon = Icons.Default.EventBusy,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun CalendarSection(
    state: CalendarUiState,
    viewModel: CalendarViewModel
) {
    // The grid draws with or without events, so a content-database fault costs the event
    // markers and nothing else. Before, it cost the whole screen: `loadToday()` ran inside
    // the events `try`, so a throw left `currentMonth` null and this rendered nothing at all.
    state.error?.let { error ->
        // SECTION, not a screen: the grid is still correct and still useful without its
        // event markers, so this sits above it rather than in place of it.
        NimazErrorState(
            title = stringResource(error.message),
            kind = error.kind,
            details = error.details,
            variant = NimazErrorVariant.SECTION,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    }

    state.currentMonth?.let { month ->
        val eventMap = remember(month.days) {
            month.days.associate { day -> day.gregorianDate to day.events }
        }

        NimazCalendar(
            // Both the grid and the header title come from `month`, so paging
            // can never move one without the other. Deriving the grid from
            // `selectedDate` here is what left it stuck on the current month.
            displayedMonth = month.displayedMonth ?: YearMonth.from(state.selectedDate),
            selectedDate = state.selectedDate,
            onDateSelected = { viewModel.onEvent(CalendarEvent.SelectDate(it)) },
            onPreviousMonth = { viewModel.onEvent(CalendarEvent.NavigateToPreviousMonth) },
            onNextMonth = { viewModel.onEvent(CalendarEvent.NavigateToNextMonth) },
            // Every Gregorian month spans two Hijri months; the header names both (C15).
            headerTitle = hijriSpanTitle(month, ::getHijriMonthName),
            headerSubtitle = {
                ArabicText(
                    text = hijriSpanTitle(month, ::getHijriMonthNameArabic, withYear = false),
                    size = ArabicTextSize.SMALL,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start
                )
            },
            dayStateProvider = { date ->
                val events = eventMap[date] ?: emptyList()
                // Dual-date overlay: every cell carries its Hijri day in the
                // top-end corner. The first day of a Hijri month is emphasized
                // (accent + bold) — the layout-stable month-start marker that
                // replaced the old top-stripe + short-name label.
                // Through the user's adjustment, like the rest of the screen (C6).
                val hijri = HijriDateCalculator.toHijri(date.plusDays(state.hijriDayOffset.toLong()))
                CalendarDayState(
                    indicatorColor = getEventDotColor(events),
                    secondaryLabel = hijri.day.toString(),
                    emphasizeSecondary = hijri.day == 1
                )
            },
            legendItems = listOf(
                CalendarLegendItem(
                    MaterialTheme.colorScheme.primary,
                    stringResource(R.string.month_start)
                ),
                CalendarLegendItem(NimazColors.Gold500, stringResource(R.string.eid)),
                CalendarLegendItem(NimazColors.Success, stringResource(R.string.holy_night)),
                CalendarLegendItem(NimazColors.Purple, stringResource(R.string.fasting))
            )
        )
    }
}

/**
 * The selected day's Gregorian and Hijri date, with "No events on this day" — tapping an
 * empty day used to show nothing at all, so it was unclear the tap had registered (C15).
 */
@Composable
private fun SelectedDayCard(state: CalendarUiState) {
    val hijri = state.selectedHijriDate ?: return
    val locale = LocalConfiguration.current.locales[0]
    NimazCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(
                    R.string.calendar_selected_day_format,
                    state.selectedDate.formatWeekdayDayMonth(locale),
                    "${hijri.day} ${getHijriMonthName(hijri.month)} ${hijri.year}",
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.calendar_day_no_events),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// --- Helper functions ---

/**
 * The Hijri month (or months) a Gregorian grid covers: "Jumada al-Awwal – Jumada al-Thani 1448",
 * or with both years when the grid crosses 1 Muharram. A month that sits inside one Hijri
 * month keeps its single name.
 */
internal fun hijriSpanTitle(
    month: CalendarMonth,
    name: (Int) -> String,
    withYear: Boolean = true,
): String {
    val first = month.days.firstOrNull()?.hijriDate
    val last = month.days.lastOrNull()?.hijriDate
    fun one(m: Int, y: Int) = if (withYear) "${name(m)} $y" else name(m)
    if (first == null || last == null) return one(month.hijriMonth, month.hijriYear)
    return when {
        first.month == last.month && first.year == last.year -> one(first.month, first.year)
        first.year == last.year ->
            if (withYear) "${name(first.month)} – ${name(last.month)} ${last.year}"
            else "${name(first.month)} – ${name(last.month)}"
        else -> "${one(first.month, first.year)} – ${one(last.month, last.year)}"
    }
}

private fun getEventDotColor(events: List<IslamicEvent>): Color? {
    val primaryEvent = events.firstOrNull() ?: return null
    return when (primaryEvent.eventType) {
        IslamicEventType.HOLIDAY -> NimazColors.Gold500
        IslamicEventType.NIGHT -> NimazColors.Success
        IslamicEventType.FAST -> NimazColors.Purple
        IslamicEventType.HISTORICAL -> NimazColors.Success
    }
}