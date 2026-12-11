package com.arshadshah.nimaz.presentation.viewmodel.location

import kotlinx.coroutines.CancellationException
import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.model.Location
import com.arshadshah.nimaz.domain.model.LocationPickerTab
import com.arshadshah.nimaz.domain.model.SearchLocation
import com.arshadshah.nimaz.domain.model.isLocationSet
import com.arshadshah.nimaz.domain.model.mergeSearchResults
import com.arshadshah.nimaz.domain.model.searchCuratedCities
import com.arshadshah.nimaz.domain.repository.DeviceLocationRepository
import com.arshadshah.nimaz.domain.repository.PermissionChecker
import com.arshadshah.nimaz.domain.repository.settings.LocationPickerSettings
import com.arshadshah.nimaz.domain.repository.settings.LocationSettings
import com.arshadshah.nimaz.domain.usecase.PrayerUseCases
import com.arshadshah.nimaz.domain.usecase.notification.ChangeLocationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import java.util.TimeZone
import javax.inject.Inject

@HiltViewModel
class LocationViewModel @Inject constructor(
    private val deviceLocation: DeviceLocationRepository,
    private val permissions: PermissionChecker,
    private val locationSettings: LocationSettings,
    private val pickerSettings: LocationPickerSettings,
    private val prayerUseCases: PrayerUseCases,
    private val changeLocation: ChangeLocationUseCase,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(LocationUiState())
    val state: StateFlow<LocationUiState> = _state.asStateFlow()

    init {
        loadCurrentLocation()
        loadRecentLocations()
        loadLastTab()
    }

    fun onEvent(event: LocationEvent) {
        when (event) {
            is LocationEvent.UpdateSearchQuery -> {
                if (event.query.length >= 2) {
                    // The built-in cities answer at once, offline; the geocoder's places are
                    // merged in when it answers.
                    _state.update {
                        it.copy(searchQuery = event.query, searchResults = curatedMatches(event.query))
                    }
                    searchLocations(event.query)
                } else {
                    searchJob?.cancel()
                    _state.update {
                        it.copy(searchQuery = event.query, searchResults = emptyList(), isSearching = false)
                    }
                }
            }

            LocationEvent.Search -> {
                telemetry.featureUsed(DOMAIN, "search")
                searchLocations(_state.value.searchQuery)
            }

            LocationEvent.ClearSearch -> _state.update {
                it.copy(searchQuery = "", searchResults = emptyList())
            }

            is LocationEvent.SelectRegion -> {
                telemetry.featureUsed(DOMAIN, "filter_region")
                _state.update { it.copy(selectedRegion = event.region) }
            }

            is LocationEvent.SelectLocation -> {
                telemetry.featureUsed(DOMAIN, "select_location")
                selectLocation(event.location)
            }

            LocationEvent.UseCurrentGpsLocation -> {
                telemetry.featureUsed(DOMAIN, "use_gps")
                detectCurrentLocation()
            }

            LocationEvent.LoadCurrentLocation -> loadCurrentLocation()
            LocationEvent.DismissError -> _state.update { it.copy(error = null) }
            is LocationEvent.SelectTab -> selectTab(event.tab)
            LocationEvent.UndoLocationChange -> {
                telemetry.featureUsed(DOMAIN, "undo_location")
                undoLocationChange()
            }
            LocationEvent.ConfirmationShown -> _state.update { it.copy(confirmation = null) }
        }
    }

    private fun loadCurrentLocation() {
        launchSafely(telemetry, DOMAIN, "load_current_location") {
            try {
                val prefs = locationSettings.userPreferences.first()
                if (isLocationSet(prefs.latitude, prefs.longitude)) {
                    _state.update {
                        it.copy(
                            currentLocation = CurrentLocationState.Set(
                                // Empty when the place was never named; the screen shows its own label.
                                name = prefs.locationName,
                                latitude = prefs.latitude,
                                longitude = prefs.longitude
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                telemetry.failure(DOMAIN, "load_current", e)
                // Silently fail - location not set
            }
        }
    }

    /**
     * Opens on the tab the picker was last left on. One read, not a collection: once the user
     * taps a tab, the tap is the truth for this visit, and a late emission must not undo it.
     */
    private fun loadLastTab() {
        launchSafely(telemetry, DOMAIN, "load_last_tab") {
            val tab = pickerSettings.locationPickerTab.firstOrNull() ?: return@launchSafely
            if (!tabChosenThisVisit) _state.update { it.copy(tab = tab) }
        }
    }

    /** Set by the first tap on a tab, so a slow first read cannot override it. */
    private var tabChosenThisVisit = false

    private fun selectTab(tab: LocationPickerTab) {
        tabChosenThisVisit = true
        if (_state.value.tab != tab) telemetry.featureUsed(DOMAIN, "tab_${tab.name.lowercase()}")
        _state.update { it.copy(tab = tab) }
        launchSafely(telemetry, DOMAIN, "save_tab") { pickerSettings.setLocationPickerTab(tab) }
    }

    private fun loadRecentLocations() {
        launchSafely(telemetry, DOMAIN, "load_recent_locations") {
            try {
                // Ordered by the database, newest first. Taking the first five of
                // `getAllLocations()` — which sorts `isFavorite DESC, name ASC` — produced an
                // alphabetical "recent" row that a newly saved location never entered.
                prayerUseCases.getRecentLocations().collect { locations ->
                    val recentLocations = locations
                        .map { location ->
                            SearchLocation(
                                name = location.name,
                                country = location.country ?: "",
                                latitude = location.latitude,
                                longitude = location.longitude
                            )
                        }
                        // Deduplicate by coordinates rounded to 3 decimal places (~110m)
                        .distinctBy { loc ->
                            val roundedLat = "%.3f".format(loc.latitude)
                            val roundedLng = "%.3f".format(loc.longitude)
                            "$roundedLat,$roundedLng"
                        }
                        .take(5)
                    _state.update { it.copy(recentLocations = recentLocations) }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                telemetry.failure(DOMAIN, "load_recent", e)
                // Silently fail
            }
        }
    }

    /**
     * The in-flight geocode.
     *
     * `UpdateSearchQuery` fires per keystroke, and each call launched an unhandled coroutine, so
     * typing "london" put six network geocodes in the air with no ordering between them —
     * whichever resolved last won. The `lon` results (Lonavla, Long Beach) landing after the
     * `london` ones left the list describing a query the user had already finished typing, and
     * `isSearching` flickered false as soon as *any* of them returned. AP-7.1b, already fixed
     * this way in `HadithViewModel`.
     */
    private var searchJob: Job? = null

    private fun searchLocations(query: String) {
        if (query.length < 2) return

        searchJob?.cancel()
        searchJob = launchSafely(telemetry, DOMAIN, "search_locations") {
            // Inside the cancellable block, so it debounces and cancel-and-replaces with one
            // mechanism: a keystroke within the window kills the previous coroutine before it
            // has issued anything at all.
            delay(SEARCH_DEBOUNCE_MS)
            _state.update { it.copy(isSearching = true) }
            try {
                // No `withContext(Dispatchers.IO)` here any more. The geocode is dispatched
                // by `AndroidDeviceLocationRepository`, which is where the knowledge that it
                // blocks belongs — and a ViewModel that hardcodes a real dispatcher cannot be
                // driven by a test scheduler, which is half of why this debounce shipped
                // untested.
                // Built-in cities first, then the geocoder's places they do not already hold.
                // Only now — with both sources done — may an empty list mean "no results".
                val results = mergeSearchResults(curatedMatches(query), searchWithGeocoder(query))
                _state.update {
                    it.copy(searchResults = results, searchedQuery = query, isSearching = false)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                telemetry.failure(DOMAIN, "search", e)
                _state.update {
                    it.copy(
                        isSearching = false,
                        error = R.string.error_location_search_failed
                    )
                }
            }
        }
    }

    /** The built-in cities (the ones Browse lists) that [query] starts the name or country of. */
    private fun curatedMatches(query: String): List<SearchLocation> =
        searchCuratedCities(_state.value.popularCities, query)

    /**
     * What places match what the user typed.
     *
     * This was forty lines: build a `Geocoder` from an injected `Context`, branch on API 33,
     * wrap the listener form in `suspendCancellableCoroutine`, then flatten each `Address`
     * through a four-way name fallback — all of it duplicated verbatim in
     * `OnboardingViewModel`. It lives in `AndroidDeviceLocationRepository` now, so this asks a
     * question and the ViewModel can be constructed in a JVM test.
     */
    private suspend fun searchWithGeocoder(query: String): List<SearchLocation> =
        try {
            deviceLocation.search(query).distinctBy { "${it.name}, ${it.country}" }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            telemetry.failure(DOMAIN, "geocode_search", e)
            emptyList()
        }

    /**
     * The place that was current before the last city was chosen, for the snackbar's Undo.
     * Null when there was none, or once it has been used.
     */
    private var previousLocation: PreviousLocation? = null

    /** Numbers each confirmation, so choosing the same city twice still confirms twice. */
    private var confirmationCount = 0L

    private fun selectLocation(location: SearchLocation) {
        launchSafely(telemetry, DOMAIN, "select_location") {
            try {
                // Read before anything is written: this is what Undo puts back.
                val before = snapshotCurrentLocation()

                // Save to DataStore and re-arm today's alarms for the new place (S2).
                changeLocation(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    name = "${location.name}, ${location.country}"
                )

                // One transaction: clear the flag everywhere, then insert this place or
                // refresh the row already at these coordinates. Composing a `Location` here —
                // with `id = 0` against an autogenerate primary key — is what made every
                // selection insert a duplicate and left several rows flagged current.
                prayerUseCases.saveCurrentLocation(
                    name = location.name,
                    country = location.country,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    timezone = TimeZone.getDefault().id,
                )

                previousLocation = before
                _state.update {
                    it.copy(
                        currentLocation = CurrentLocationState.Set(
                            name = "${location.name}, ${location.country}",
                            latitude = location.latitude,
                            longitude = location.longitude
                        ),
                        searchQuery = "",
                        searchResults = emptyList(),
                        confirmation = LocationConfirmation(
                            id = ++confirmationCount,
                            placeName = location.name,
                            canUndo = before != null,
                        ),
                    )
                }
            } catch (e: Exception) {
                telemetry.failure(DOMAIN, "select_location", e)
                _state.update { it.copy(error = R.string.error_location_save_failed) }
            }
        }
    }

    /**
     * Where the app is set to right now: the preference the calculator reads, plus the
     * database row behind it when there is one (a GPS fix is stored as a preference only).
     */
    private suspend fun snapshotCurrentLocation(): PreviousLocation? {
        val prefs = locationSettings.userPreferences.first()
        if (!isLocationSet(prefs.latitude, prefs.longitude)) return null
        val row = try {
            prayerUseCases.getCurrentLocation().firstOrNull()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            telemetry.failure(DOMAIN, "snapshot_location_row", e)
            null
        }
        return PreviousLocation(
            name = prefs.locationName,
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            // Only the row for *these* coordinates; a stale flag elsewhere is not the place.
            row = row?.takeIf {
                kotlin.math.abs(it.latitude - prefs.latitude) < COORDINATE_MATCH &&
                    kotlin.math.abs(it.longitude - prefs.longitude) < COORDINATE_MATCH
            },
        )
    }

    /**
     * Puts back the place that was current before the last selection, the same two ways a
     * selection is written: the preference (through [changeLocation], so today's alarms are
     * re-armed for it) and, when it had one, the database row.
     */
    private fun undoLocationChange() {
        val previous = previousLocation ?: return
        // Taken before the coroutine starts, so a second tap finds nothing to undo.
        previousLocation = null
        launchSafely(telemetry, DOMAIN, "undo_location") {
            try {
                changeLocation(
                    latitude = previous.latitude,
                    longitude = previous.longitude,
                    name = previous.name,
                )
                previous.row?.let { row ->
                    prayerUseCases.saveCurrentLocation(
                        name = row.name,
                        country = row.country.orEmpty(),
                        latitude = row.latitude,
                        longitude = row.longitude,
                        timezone = row.timezone,
                    )
                }
                _state.update {
                    it.copy(
                        currentLocation = CurrentLocationState.Set(
                            name = previous.name,
                            latitude = previous.latitude,
                            longitude = previous.longitude,
                        ),
                        confirmation = null,
                    )
                }
            } catch (e: Exception) {
                telemetry.failure(DOMAIN, "undo_location", e)
                _state.update { it.copy(error = R.string.error_location_save_failed) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun detectCurrentLocation() {
        if (!hasLocationPermission()) {
            _state.update { it.copy(error = R.string.error_location_permission) }
            return
        }

        launchSafely(telemetry, DOMAIN, "detect_current_location") {
            _state.update { it.copy(isLoadingGps = true) }
            try {
                val location = getCurrentLocation()
                if (location != null) {
                    // Reverse geocode to get location name
                    val locationName = reverseGeocode(location.first, location.second)

                    // Save the location and re-arm today's alarms for it (S2).
                    changeLocation(
                        latitude = location.first,
                        longitude = location.second,
                        name = locationName
                    )

                    _state.update {
                        it.copy(
                            currentLocation = CurrentLocationState.Set(
                                name = locationName,
                                latitude = location.first,
                                longitude = location.second
                            ),
                            isLoadingGps = false
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isLoadingGps = false,
                            error = R.string.error_location_not_detected
                        )
                    }
                }
            } catch (e: Exception) {
                telemetry.failure(DOMAIN, "detect_gps", e)
                _state.update {
                    it.copy(
                        isLoadingGps = false,
                        error = R.string.error_location_not_detected
                    )
                }
            }
        }
    }

    private fun hasLocationPermission(): Boolean = permissions.hasLocationPermission()

    private suspend fun getCurrentLocation(): Pair<Double, Double>? =
        deviceLocation.currentCoordinates()?.let { it.latitude to it.longitude }

    private suspend fun reverseGeocode(latitude: Double, longitude: Double): String =
        try {
            deviceLocation.reverseGeocode(latitude, longitude) ?: UNKNOWN_LOCATION
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            telemetry.failure(DOMAIN, "reverse_geocode", e)
            UNKNOWN_LOCATION
        }
}

/** What Undo restores: the stored place, and its database row when it has one. */
private data class PreviousLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val row: Location?,
)

/** Degrees within which two coordinates are the same place (~110m), as the screen matches. */
private const val COORDINATE_MATCH = 0.001

/** Long enough that a fast typist issues one geocode, short enough to feel immediate. */
private const val SEARCH_DEBOUNCE_MS = 300L

/** The analytics feature name for everything in this ViewModel. */
private const val DOMAIN = AppAnalytics.Feature.LOCATION

/**
 * Stored when the geocoder has nothing to call a place. Empty, not an English "Unknown Location":
 * that literal was saved as the city name and shown on Home and the widgets in every language
 * (S16), while every reader already renders an empty name as its own localized label.
 */
private const val UNKNOWN_LOCATION = ""
