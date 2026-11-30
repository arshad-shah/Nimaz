package com.arshadshah.nimaz.presentation.viewmodel.location

import com.arshadshah.nimaz.domain.model.CityRegion
import com.arshadshah.nimaz.domain.model.LocationPickerTab
import com.arshadshah.nimaz.domain.model.SearchLocation

sealed interface LocationEvent {
    data class UpdateSearchQuery(val query: String) : LocationEvent
    data object Search : LocationEvent
    data object ClearSearch : LocationEvent
    data class SelectLocation(val location: SearchLocation) : LocationEvent
    data class SelectRegion(val region: CityRegion?) : LocationEvent
    data object UseCurrentGpsLocation : LocationEvent
    data object LoadCurrentLocation : LocationEvent
    data object DismissError : LocationEvent

    /** Shows [tab] ("Your places" or "Browse") and remembers it for the next visit. */
    data class SelectTab(val tab: LocationPickerTab) : LocationEvent

    /** The snackbar's Undo: puts back the place that was current before the last selection. */
    data object UndoLocationChange : LocationEvent

    /** The "Location set to …" snackbar has been shown (and closed), so it must not repeat. */
    data object ConfirmationShown : LocationEvent
}
