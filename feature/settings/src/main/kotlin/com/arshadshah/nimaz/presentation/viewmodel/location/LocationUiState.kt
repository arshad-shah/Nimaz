package com.arshadshah.nimaz.presentation.viewmodel.location

import com.arshadshah.nimaz.domain.model.CityRegion
import com.arshadshah.nimaz.domain.model.SearchLocation
import com.arshadshah.nimaz.domain.model.defaultPopularCities

data class LocationUiState(
    val searchQuery: String = "",
    val searchResults: List<SearchLocation> = emptyList(),
    val currentLocation: CurrentLocationState = CurrentLocationState.NotSet,
    val recentLocations: List<SearchLocation> = emptyList(),
    val popularCities: List<SearchLocation> = defaultPopularCities,
    val selectedRegion: CityRegion? = null,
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
