package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.molecules.calendar.NimazCalendar
import com.arshadshah.nimaz.presentation.foundation.calendar.CalendarDayState
import com.arshadshah.nimaz.presentation.foundation.calendar.CalendarLegendItem
import com.arshadshah.nimaz.presentation.foundation.calendar.SelectionStyle
import java.time.LocalDate
import java.time.YearMonth

/**
 * A month, in a sheet, for getting to a day: the tracker's [NimazCalendar] — its own day states
 * and legend — opened from a button instead of sitting under the day being logged.
 *
 * A tap on a day reports it through [onDateSelected]; the caller selects the day and closes the
 * sheet. A day after [maxDate] cannot be picked, and the month after [maxDate]'s is not paged to:
 * the trackers log what has happened.
 *
 * Kept a sheet, not a route: like the trackers' note and exemption sheets, which month is showing
 * is screen state nothing else needs to know about.
 *
 * @param headerSubtitleText the month's summary under its title ("3 complete days", "4 fasted").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NimazMonthSheet(
    isVisible: Boolean,
    displayedMonth: YearMonth,
    selectedDate: LocalDate,
    maxDate: LocalDate,
    onMonthChange: (YearMonth) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dayStateProvider: (LocalDate) -> CalendarDayState = { CalendarDayState() },
    legendItems: List<CalendarLegendItem> = emptyList(),
    headerSubtitleText: String? = null,
) {
    if (!isVisible) return

    NimazBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        // Fully open: a month grid and its legend are taller than half a phone.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        NimazCalendar(
            displayedMonth = displayedMonth,
            selectedDate = selectedDate,
            onDateSelected = { date -> if (!date.isAfter(maxDate)) onDateSelected(date) },
            onPreviousMonth = { onMonthChange(displayedMonth.minusMonths(1)) },
            onNextMonth = {
                if (displayedMonth < YearMonth.from(maxDate)) onMonthChange(displayedMonth.plusMonths(1))
            },
            nextMonthEnabled = displayedMonth < YearMonth.from(maxDate),
            dayStateProvider = dayStateProvider,
            legendItems = legendItems,
            selectionStyle = SelectionStyle.BORDER,
            headerSubtitleText = headerSubtitleText,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}
