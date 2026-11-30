package com.arshadshah.nimaz.presentation.viewmodel.location

import com.arshadshah.nimaz.domain.model.CityRegion
import com.arshadshah.nimaz.domain.model.LocationPickerTab
import com.arshadshah.nimaz.domain.model.SearchLocation
import com.arshadshah.nimaz.domain.model.defaultPopularCities

data class LocationUiState(
    val searchQuery: String = "",
    val searchResults: List<SearchLocation> = emptyList(),
    /**
     * The query the last finished geocode ran for. "No places found" is shown only when this
     * matches [searchQuery] — otherwise it would flash while the debounce waits after each key.
     */
    val searchedQuery: String? = null,
    val currentLocation: CurrentLocationState = CurrentLocationState.NotSet,
    val recentLocations: List<SearchLocation> = emptyList(),
    val popularCities: List<SearchLocation> = defaultPopularCities,
    val selectedRegion: CityRegion? = null,
    /** "Your places" or "Browse" — restored from the last visit once the preference is read. */
    val tab: LocationPickerTab = LocationPickerTab.DEFAULT,
    /** Set after a city is chosen, for the "Location set to …" snackbar; null once shown. */
    val confirmation: LocationConfirmation? = null,
    val isSearching: Boolean = false,
    val isLoadingGps: Boolean = false,
    /** A string resource, never raw exception text, so it is shown in the app's language (S16). */
    @androidx.annotation.StringRes val error: Int? = null
)

sealed interface CurrentLocationState {
    data object NotSet : CurrentLocationState
    data object Loading : CurrentLocationState
    data class Set(
        val name: String,
        val latitude: Double,
        val longitude: Double
    ) : CurrentLocationState
}

/**
 * What the "Location set to …" snackbar says after a city is chosen.
 *
 * @param id distinguishes two confirmations with the same text, so choosing the same city twice
 *   still shows the snackbar twice.
 * @param placeName the city's name, without its country.
 * @param canUndo false when nothing was set before — there is no place to go back to.
 */
data class LocationConfirmation(
    val id: Long,
    val placeName: String,
    val canUndo: Boolean,
)
