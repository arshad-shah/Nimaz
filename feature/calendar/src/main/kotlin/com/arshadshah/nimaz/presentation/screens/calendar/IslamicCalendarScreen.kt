package com.arshadshah.nimaz.presentation.screens.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.common.formatWeekdayDayMonth
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator.getHijriMonthName
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator.getHijriMonthNameArabic
import com.arshadshah.nimaz.domain.model.CalendarMonth
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.model.IslamicEventType
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.molecules.IslamicEventCard
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.nimazEmptyStateItem
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.molecules.calendar.NimazCalendar
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.foundation.calendar.CalendarDayState
import com.arshadshah.nimaz.presentation.foundation.calendar.CalendarLegendItem
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isCompact
import com.arshadshah.nimaz.presentation.viewmodel.calendar.CalendarEvent
import com.arshadshah.nimaz.presentation.viewmodel.calendar.CalendarUiState
import com.arshadshah.nimaz.presentation.viewmodel.calendar.CalendarViewModel
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslamicCalendarScreen(
    onNavigateBack: () -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.calendarState.collectAsStateWithLifecycle()
    val onEvent = viewModel::onEvent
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
                        onClick = { onEvent(CalendarEvent.LoadToday) },
                        contentDescription = stringResource(R.string.today),
                    )
                }
            )
        }
    ) { paddingValues ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
        if (currentWindowSizeClass().isCompact) {
            CalendarCompactContent(state, onEvent, modifier)
        } else {
            CalendarTabletContent(state, onEvent, modifier)
        }
    }
}

@Composable
private fun CalendarCompactContent(
    state: CalendarUiState,
    onEvent: (CalendarEvent) -> Unit,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    NimazScrollbarBox(state = listState, modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = NimazLayout.ScreenGutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { CalendarSection(state = state, onEvent = onEvent) }
            eventSections(state, emptyPaneListState = null, upcomingGap = 0.dp)
        }
    }
}

@Composable
private fun CalendarTabletContent(
    state: CalendarUiState,
    onEvent: (CalendarEvent) -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = NimazLayout.ScreenGutter, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Left: the grid. Scrolls, so a landscape tablet never cuts off the last week (U11) —
        // the grid itself is width-capped inside NimazCalendar.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CalendarSection(state = state, onEvent = onEvent)
        }

        // Right: the events.
        val listState = rememberLazyListState()
        NimazScrollbarBox(state = listState, modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                eventSections(state, emptyPaneListState = listState, upcomingGap = 8.dp)
            }
        }
    }
}

/**
 * The selected day's events (or the selected-day card when it has none), then up to five
 * upcoming ones. Both layouts list the same things; they differ in one arm.
 *
 * @param emptyPaneListState non-null when the events have a pane of their own (a tablet): with
 *   nothing at all to list, show a labelled empty state, centred in that pane, instead of the
 *   selected-day card — a heading over a blank half-screen reads as a broken pane (U11). The
 *   pane list's state is what lets the empty state centre below the heading.
 */
private fun LazyListScope.eventSections(
    state: CalendarUiState,
    emptyPaneListState: LazyListState?,
    upcomingGap: Dp,
) {
    val dayEvents = state.eventsForSelectedDate
    val upcoming = state.upcomingEvents.take(5)

    when {
        dayEvents.isNotEmpty() -> {
            item { NimazSectionHeader(title = stringResource(R.string.events)) }
            items(dayEvents, key = { "day:${it.id}" }) { IslamicEventCard(event = it) }
        }

        emptyPaneListState != null && upcoming.isEmpty() -> {
            item { NimazSectionHeader(title = stringResource(R.string.events)) }
            nimazEmptyStateItem(emptyPaneListState) {
                NimazEmptyState(
                    title = stringResource(R.string.calendar_no_events_title),
                    message = stringResource(R.string.calendar_no_events_message),
                    icon = Icons.Default.EventBusy,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        else -> item(key = "selected-day") { SelectedDayCard(state) }
    }
    if (upcoming.isNotEmpty()) {
        item {
            Spacer(modifier = Modifier.height(upcomingGap))
            NimazSectionHeader(title = stringResource(R.string.upcoming_events))
        }
        // Keyed apart from the day's list: an event can be in both (C1).
        items(upcoming, key = { "upcoming:${it.id}" }) { IslamicEventCard(event = it) }
    }
    item { Spacer(modifier = Modifier.height(16.dp)) }
}

@Composable
private fun CalendarSection(
    state: CalendarUiState,
    onEvent: (CalendarEvent) -> Unit,
) {
    // SECTION, not a screen: the grid draws with or without events, so a content-database
    // fault costs the event markers and nothing else.
    state.error?.let { error ->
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
            // can never move one without the other.
            displayedMonth = month.displayedMonth ?: YearMonth.from(state.selectedDate),
            selectedDate = state.selectedDate,
            onDateSelected = { onEvent(CalendarEvent.SelectDate(it)) },
            onPreviousMonth = { onEvent(CalendarEvent.NavigateToPreviousMonth) },
            onNextMonth = { onEvent(CalendarEvent.NavigateToNextMonth) },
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
                // Every cell — the adjacent months' too, which `month.days` does not hold —
                // carries its Hijri day, through the user's adjustment (C6). The 1st of a
                // Hijri month is emphasized: the layout-stable month-start marker.
                val hijri = HijriDateCalculator.toHijri(date.plusDays(state.hijriDayOffset.toLong()))
                CalendarDayState(
                    indicatorColor = eventDotColor(eventMap[date].orEmpty()),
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
    if (first == null || last == null) {
        return HijriDateCalculator.spanLabel(
            month.hijriMonth, month.hijriYear, month.hijriMonth, month.hijriYear, name, withYear,
        )
    }
    return HijriDateCalculator.spanLabel(first.month, first.year, last.month, last.year, name, withYear)
}

private fun eventDotColor(events: List<IslamicEvent>): Color? =
    when (events.firstOrNull()?.eventType) {
        null -> null
        IslamicEventType.HOLIDAY -> NimazColors.Gold500
        IslamicEventType.NIGHT, IslamicEventType.HISTORICAL -> NimazColors.Success
        IslamicEventType.FAST -> NimazColors.Purple
    }
