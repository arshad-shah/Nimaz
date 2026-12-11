package com.arshadshah.nimaz.presentation.viewmodel.calendar

import java.time.LocalDate

sealed interface CalendarEvent {
    data class SelectDate(val date: LocalDate) : CalendarEvent
    data object LoadToday : CalendarEvent
    data object NavigateToPreviousMonth : CalendarEvent
    data object NavigateToNextMonth : CalendarEvent
}
