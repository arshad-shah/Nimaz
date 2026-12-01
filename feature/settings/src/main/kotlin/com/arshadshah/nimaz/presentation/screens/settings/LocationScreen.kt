package com.arshadshah.nimaz.presentation.screens.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.CityRegion
import com.arshadshah.nimaz.domain.model.LocationPickerTab
import com.arshadshah.nimaz.domain.model.SearchLocation
import com.arshadshah.nimaz.domain.model.citiesForRegion
import com.arshadshah.nimaz.domain.model.groupCitiesByRegion
import com.arshadshah.nimaz.presentation.components.atoms.ACCENT_WELL_ALPHA
import com.arshadshah.nimaz.presentation.components.atoms.NimazFilterChip
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWell
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedControl
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedPurpose
import com.arshadshah.nimaz.presentation.components.atoms.asSegments
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuItem
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazSearchBar
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import com.arshadshah.nimaz.presentation.viewmodel.location.CurrentLocationState
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationEvent
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationUiState
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationViewModel

/**
 * Where prayer times are calculated for.
 *
 * Search sits on top. Under it, two tabs: **Your places** — where you are now, "Use current
 * location" and recent places, so it stays short — and **Browse**, the curated catalogue grouped
 * by region. The picker reopens on the tab last used. A query replaces both tabs with its results.
 *
 * The chosen city is marked the same way in every list it can appear in (Recent, Browse, search
 * results): its name in the accent colour and a trailing check, and the row reports itself
 * selected to accessibility services. Choosing a city confirms with "Location set to …" and an
 * Undo that puts the previous place back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationScreen(
    onNavigateBack: () -> Unit,
    viewModel: LocationViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    var pendingLocationDetection by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted && pendingLocationDetection) {
            viewModel.onEvent(LocationEvent.UseCurrentGpsLocation)
            pendingLocationDetection = false
        }
    }

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    val errorText = state.error?.let { stringResource(it) }
    LaunchedEffect(errorText) {
        errorText?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onEvent(LocationEvent.DismissError)
        }
    }

    // "Location set to Dublin", with Undo when there was a place to go back to. Keyed on the
    // confirmation itself, so a second choice replaces the first snackbar rather than queueing.
    val confirmation = state.confirmation
    val confirmationText = confirmation?.let { stringResource(R.string.location_set_to, it.placeName) }
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(confirmation) {
        if (confirmation == null || confirmationText == null) return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val result = snackbarHostState.showSnackbar(
            message = confirmationText,
            actionLabel = if (confirmation.canUndo) undoLabel else null,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.onEvent(LocationEvent.UndoLocationChange)
        }
        viewModel.onEvent(LocationEvent.ConfirmationShown)
    }

    val onUseCurrentLocation: () -> Unit = {
        if (hasLocationPermission()) {
            viewModel.onEvent(LocationEvent.UseCurrentGpsLocation)
        } else {
            pendingLocationDetection = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }
    val onSelect: (SearchLocation) -> Unit = { viewModel.onEvent(LocationEvent.SelectLocation(it)) }

    NimazScreenScaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.location),
                onBackClick = onNavigateBack
            )
        }
    ) { paddingValues ->
        // Only the list scrolls. The search field, the tabs and — on Browse — the region chips
        // stay pinned above it (the chips scroll sideways on their own): the owner on 3.0.160,
        // "in browse tab the whole page scrolls; it should just be the horizontal list and
        // vertical list that scrolls."
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            Column(
                modifier = Modifier
                    .nimazContentWidth(AdaptiveSpacing.maxContentWidth())
                    .padding(horizontal = NimazLayout.ScreenGutter)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NimazSearchBar(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onEvent(LocationEvent.UpdateSearchQuery(it)) },
                    onSearch = {
                        focusManager.clearFocus()
                        viewModel.onEvent(LocationEvent.Search)
                    },
                    onClear = { viewModel.onEvent(LocationEvent.ClearSearch) },
                    isLoading = state.isSearching,
                    placeholder = stringResource(R.string.location_search_hint)
                )
                if (!state.isSearchActive) {
                    LocationTabs(
                        selected = state.tab,
                        onSelect = { viewModel.onEvent(LocationEvent.SelectTab(it)) },
                    )
                    if (state.tab == LocationPickerTab.BROWSE) {
                        NimazSectionHeader(title = stringResource(R.string.location_browse_by_region))
                        RegionFilterRow(
                            selectedRegion = state.selectedRegion,
                            onSelect = { viewModel.onEvent(LocationEvent.SelectRegion(it)) },
                        )
                    }
                }
            }

            // One list state per list, so switching tabs or searching starts each at its top.
            val listKey = when {
                state.isSearchActive -> "search"
                else -> state.tab.name
            }
            val scrollbarState = key(listKey) { rememberLazyListState() }
            NimazScrollbarBox(
                state = scrollbarState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                LazyColumn(
                    state = scrollbarState,
                    modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()),
                    contentPadding = PaddingValues(
                        start = NimazLayout.ScreenGutter,
                        end = NimazLayout.ScreenGutter,
                        top = 12.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.isSearchActive) {
                        searchResults(state, onSelect)
                    } else {
                        when (state.tab) {
                            LocationPickerTab.PLACES -> yourPlaces(state, onUseCurrentLocation, onSelect)
                            LocationPickerTab.BROWSE -> browse(state = state, onSelect = onSelect)
                        }
                    }
                }
            }
        }
    }
}

/**
 * A query replaces the tabs with its results. Results with no query count too: a search that
 * has answered is still on screen until it is cleared or a place is chosen.
 */
private val LocationUiState.isSearchActive: Boolean
    get() = searchQuery.isNotBlank() || searchResults.isNotEmpty()

@Composable
private fun LocationTabs(
    selected: LocationPickerTab,
    onSelect: (LocationPickerTab) -> Unit,
) {
    val tabs = LocationPickerTab.entries
    NimazSegmentedControl(
        options = tabs.map {
            stringResource(
                when (it) {
                    LocationPickerTab.PLACES -> R.string.location_tab_places
                    LocationPickerTab.BROWSE -> R.string.location_tab_browse
                }
            )
        }.asSegments(),
        selectedIndex = tabs.indexOf(selected),
        onSelect = { onSelect(tabs[it]) },
        purpose = NimazSegmentedPurpose.VIEW,
    )
}

// ── Search ──────────────────────────────────────────────────────────────────────────────────

private fun LazyListScope.searchResults(
    state: LocationUiState,
    onSelect: (SearchLocation) -> Unit,
) {
    if (state.searchResults.isNotEmpty()) {
        item(key = "results-header") {
            NimazSectionHeader(title = stringResource(R.string.location_search_results))
        }
        item(key = "results") {
            CityGroup(
                cities = state.searchResults,
                current = state.currentLocation,
                query = state.searchQuery,
                onSelect = onSelect,
            )
        }
    } else if (!state.isSearching && state.searchedQuery != null &&
        state.searchedQuery == state.searchQuery
    ) {
        item(key = "no-results") {
            NimazEmptyState(
                title = stringResource(R.string.no_results_format, state.searchQuery),
                message = stringResource(R.string.no_results_hint),
                icon = Icons.Default.SearchOff,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ── Your places ─────────────────────────────────────────────────────────────────────────────

private fun LazyListScope.yourPlaces(
    state: LocationUiState,
    onUseCurrentLocation: () -> Unit,
    onSelect: (SearchLocation) -> Unit,
) {
    item(key = "yours-header") {
        NimazSectionHeader(title = stringResource(R.string.location_section_yours))
    }
    item(key = "yours") {
        NimazMenuGroup {
            CurrentPlaceRow(state.currentLocation)
            NimazMenuDivider()
            UseCurrentLocationRow(isLoading = state.isLoadingGps, onClick = onUseCurrentLocation)
        }
    }
    if (state.recentLocations.isNotEmpty()) {
        item(key = "recent-header") {
            NimazSectionHeader(title = stringResource(R.string.location_recent))
        }
        item(key = "recent") {
            CityGroup(
                cities = state.recentLocations,
                current = state.currentLocation,
                onSelect = onSelect,
                fallbackIcon = Icons.Default.Public,
            )
        }
    }
}

/**
 * Where prayer times are calculated for now. Not a button — there is nothing to do by tapping
 * the place you are already set to — so it is a plain row in the group's geometry, marked
 * selected for accessibility services the way the chosen city is in the lists.
 */
@Composable
private fun CurrentPlaceRow(current: CurrentLocationState) {
    val isSet = current is CurrentLocationState.Set
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = NimazMenuDefaults.RowMinHeight)
            .semantics(mergeDescendants = true) { if (isSet) selected = true }
            .padding(
                horizontal = NimazMenuDefaults.RowHorizontalPadding,
                vertical = NimazMenuDefaults.RowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NimazIconWell(icon = Icons.Default.LocationOn, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(NimazMenuDefaults.IconTextGap))
        Column(modifier = Modifier.weight(1f)) {
            when (current) {
                is CurrentLocationState.Set -> {
                    val name = splitPlaceName(current.name)
                    val coordinates = formatCoordinates(current.latitude, current.longitude, decimals = 2)
                    Text(
                        text = name.place.ifEmpty { stringResource(R.string.location_unnamed) },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = name.country?.let { "$it · $coordinates" } ?: coordinates,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                CurrentLocationState.Loading -> Text(
                    text = stringResource(R.string.location_detecting),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                CurrentLocationState.NotSet -> Text(
                    text = stringResource(R.string.location_not_set),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (isSet) {
            Spacer(modifier = Modifier.width(8.dp))
            SelectedCheck()
        }
    }
}

@Composable
private fun UseCurrentLocationRow(isLoading: Boolean, onClick: () -> Unit) {
    NimazMenuItem(
        title = stringResource(
            if (isLoading) R.string.location_detecting_location
            else R.string.location_use_current_location
        ),
        subtitle = stringResource(R.string.location_use_gps_subtitle),
        icon = Icons.Default.MyLocation,
        iconTint = MaterialTheme.colorScheme.primary,
        // Two detections at once is two Geocoder round-trips racing to write the location.
        enabled = !isLoading,
        trailing = if (isLoading) {
            { NimazLoadingState(variant = NimazLoadingVariant.INLINE) }
        } else {
            null
        },
        onClick = onClick,
    )
}

// ── Browse ──────────────────────────────────────────────────────────────────────────────────

private fun LazyListScope.browse(
    state: LocationUiState,
    onSelect: (SearchLocation) -> Unit,
) {
    // The "Browse by region" header and the chips are pinned above the list, not items in it.
    if (state.selectedRegion == null) {
        // "All" → one group per region, each under its own heading.
        groupCitiesByRegion(state.popularCities).forEach { (region, cities) ->
            item(key = "region-header-${region.name}") {
                NimazSectionHeader(title = region.label)
            }
            item(key = "region-${region.name}") {
                CityGroup(cities = cities, current = state.currentLocation, onSelect = onSelect)
            }
        }
    } else {
        // One region → its cities alone; the selected chip already names it.
        item(key = "region-${state.selectedRegion.name}") {
            CityGroup(
                cities = citiesForRegion(state.popularCities, state.selectedRegion),
                current = state.currentLocation,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun RegionFilterRow(
    selectedRegion: CityRegion?,
    onSelect: (CityRegion?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NimazFilterChip(
            selected = selectedRegion == null,
            onClick = { onSelect(null) },
            label = stringResource(R.string.location_region_all),
        )
        CityRegion.entries.sortedBy { it.order }.forEach { region ->
            NimazFilterChip(
                selected = selectedRegion == region,
                onClick = { onSelect(region) },
                label = region.label,
            )
        }
    }
}

// ── City rows, shared by Recent, Browse and the search results ──────────────────────────────

@Composable
private fun CityGroup(
    cities: List<SearchLocation>,
    current: CurrentLocationState,
    onSelect: (SearchLocation) -> Unit,
    query: String = "",
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.LocationOn,
) {
    NimazMenuGroup {
        cities.forEachIndexed { index, city ->
            if (index > 0) NimazMenuDivider()
            CityRow(
                city = city,
                isSelected = isLocationSelected(current, city),
                query = query,
                fallbackIcon = fallbackIcon,
                onClick = { onSelect(city) },
            )
        }
    }
}

@Composable
private fun CityRow(
    city: SearchLocation,
    isSelected: Boolean,
    query: String,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    NimazMenuItem(
        title = highlightMatches(
            text = city.name,
            query = query,
            highlight = SpanStyle(color = accent, fontWeight = FontWeight.Bold),
            base = if (isSelected) SpanStyle(color = accent, fontWeight = FontWeight.SemiBold) else null,
        ),
        subtitle = city.country.ifEmpty { null },
        // A picker list: every row says whether it is the chosen one. The row's own `selected`
        // is not used, because it fills the row — the approved look is the accent name and a
        // check on an unfilled row, the same as the current place above.
        modifier = Modifier.semantics { selected = isSelected },
        leadingContent = { CityWell(city.flag, fallbackIcon) },
        trailingIcon = null,
        trailing = if (isSelected) {
            { SelectedCheck() }
        } else {
            null
        },
        onClick = onClick,
    )
}

/** The 40dp well a row leads with: the country's flag for curated cities, a glyph otherwise. */
@Composable
private fun CityWell(
    flag: String?,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    if (flag == null) {
        NimazIconWell(icon = fallbackIcon, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(NimazMenuDefaults.IconWellSize / 3))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = ACCENT_WELL_ALPHA)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = flag, style = MaterialTheme.typography.titleMedium)
    }
}

/** The chosen place's check, in the accent. Silent: the row already reports "selected". */
@Composable
private fun SelectedCheck() {
    NimazIcon(
        imageVector = Icons.Default.Check,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        iconSize = 22.dp,
    )
}

private fun isLocationSelected(
    currentLocation: CurrentLocationState,
    location: SearchLocation
): Boolean {
    return when (currentLocation) {
        is CurrentLocationState.Set -> {
            kotlin.math.abs(currentLocation.latitude - location.latitude) < 0.001 &&
                    kotlin.math.abs(currentLocation.longitude - location.longitude) < 0.001
        }

        else -> false
    }
}
