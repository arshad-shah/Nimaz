package com.arshadshah.nimaz.presentation.screens.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.font.FontWeight
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.CityRegion
import com.arshadshah.nimaz.domain.model.LocationPickerTab
import com.arshadshah.nimaz.domain.model.SearchLocation
import com.arshadshah.nimaz.domain.model.citiesForRegion
import com.arshadshah.nimaz.domain.model.defaultPopularCities
import com.arshadshah.nimaz.presentation.viewmodel.location.CurrentLocationState
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationConfirmation
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationEvent
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationUiState
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Choosing where prayer times are calculated for — search, GPS, recents, and the curated
 * catalogue.
 *
 * This is the screen behind every prayer time in the app, so the failure mode is severe and
 * quiet: pick the wrong city and every time shifts, and nothing on any other screen says why.
 *
 * The GPS button carries the interesting logic. It takes one of two paths depending on whether
 * the permission is already held, and the callback treats **fine or coarse** as granted — an app
 * that demanded fine location would refuse to work for someone who granted approximate, whose
 * accuracy is far more than enough to calculate a prayer time. That callback body is reachable
 * only by answering the launcher from the test, so it is answered here rather than left uncovered.
 *
 * The other structural claim is the browse list: with no region filter the catalogue is *grouped*
 * under region headings, and with one selected it is a flat list of that region only. Getting that
 * backwards leaves either an unheaded wall of cities or a filter that filters nothing.
 *
 * Since the redesign the screen is two tabs under the search — "Your places" (where you are, GPS,
 * recents) and "Browse" (the catalogue) — and a query replaces both with its results. The old
 * teal card and its "Current" badge are gone: the current place is an ordinary row with a check,
 * and the chosen city carries the same selected state in every list it appears in.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h4000dp")
class LocationScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val state = MutableStateFlow(LocationUiState())
    private val events = mutableListOf<LocationEvent>()
    private val viewModel: LocationViewModel = mockk(relaxed = true) {
        every { this@mockk.state } returns this@LocationScreenTest.state
        every { onEvent(any()) } answers { events += firstArg<LocationEvent>() }
    }
    private var backs = 0
    private var activity: Activity? = null

    private fun setContent(uiState: LocationUiState = LocationUiState()) {
        state.value = uiState
        composeRule.setThemedContent {
            // `LocalActivity` rather than casting `LocalContext`: a Context is not always an
            // Activity, and lint rejects the cast.
            activity = androidx.activity.compose.LocalActivity.current
            LocationScreen(onNavigateBack = { backs++ }, viewModel = viewModel)
        }
    }

    private fun string(@StringRes res: Int, vararg args: Any): String =
        context.getString(res, *args)

    private fun grantLocationPermission() {
        shadowOf(context.applicationContext as android.app.Application)
            .grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    private val london = SearchLocation(
        name = "London",
        country = "United Kingdom",
        latitude = 51.5074,
        longitude = -0.1278,
        region = CityRegion.entries.first(),
        flag = "🇬🇧",
    )

    // ── Search ───────────────────────────────────────────────────────────────────────────────

    @Test
    fun `typing in the search bar reports each keystroke`() {
        // The bar puts its placeholder on the field as a `contentDescription` rather than as
        // text, which is the only way to address it.
        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.location_search_hint))
            .performTextInput("Lon")

        assertThat(events.filterIsInstance<LocationEvent.UpdateSearchQuery>()).isNotEmpty()
    }

    @Test
    fun `search results are listed under their own heading`() {
        setContent(LocationUiState(searchQuery = "London", searchResults = listOf(london)))

        // A sentence-case `NimazSectionHeader`, no longer an ALL-CAPS label.
        composeRule.onNodeWithText(string(R.string.location_search_results)).assertExists()
        composeRule.onAllNodesWithText("London").onFirst().assertExists()
    }

    @Test
    fun `picking a search result selects that location`() {
        setContent(LocationUiState(searchResults = listOf(london)))

        composeRule.onAllNodesWithText("London").onFirst().performClick()

        val event = events.filterIsInstance<LocationEvent.SelectLocation>().single()
        assertThat(event.location).isEqualTo(london)
    }

    @Test
    fun `a search query replaces the tabs with its results`() {
        // Otherwise the results the user asked for are followed by a hundred cities they did
        // not, and the first tap after a search is likely to land on the wrong one.
        setContent(LocationUiState(searchQuery = "Lon", searchResults = listOf(london)))

        composeRule.onNodeWithText(string(R.string.location_tab_places)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.location_tab_browse)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.location_use_current_location))
            .assertDoesNotExist()
    }

    @Test
    fun `the letters typed are highlighted in each result`() {
        setContent(LocationUiState(searchQuery = "lon", searchResults = listOf(london)))

        val text = composeRule.onAllNodesWithText("London", useUnmergedTree = true).onFirst()
            .fetchSemanticsNode().config[SemanticsProperties.Text].single()
        // Case-insensitive: "lon" marks the "Lon" of "London", in bold and the accent colour.
        val bold = text.spanStyles.filter { it.item.fontWeight == FontWeight.Bold }
        assertThat(bold.map { it.start to it.end }).containsExactly(0 to 3)
        assertThat(bold.single().item.color.value).isNotEqualTo(0UL)
    }

    @Test
    fun `a search that found nothing says so, but not while it is still waiting`() {
        // Before the debounced geocode answers, `searchedQuery` is the previous query: no
        // message, or it would flash after every keystroke.
        setContent(LocationUiState(searchQuery = "zzzz", searchedQuery = "zzz"))
        composeRule.onNodeWithText(string(R.string.no_results_format, "zzzz")).assertDoesNotExist()

        state.value = LocationUiState(searchQuery = "zzzz", searchedQuery = "zzzz")
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.no_results_format, "zzzz"), useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithText(string(R.string.location_tab_places)).assertDoesNotExist()
    }

    @Test
    fun `the tabs return once the search is cleared`() {
        setContent(LocationUiState(searchResults = emptyList()))

        composeRule.onNodeWithText(string(R.string.location_tab_places)).assertExists()
        composeRule.onNodeWithText(string(R.string.location_tab_browse)).assertExists()
    }

    // ── The tabs ─────────────────────────────────────────────────────────────────────────────

    @Test
    fun `Your places is the tab shown first`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.location_tab_places)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.location_tab_browse)).assertIsNotSelected()
        composeRule.onNodeWithText(string(R.string.location_use_current_location)).assertExists()
        composeRule.onNodeWithText(string(R.string.location_browse_by_region)).assertDoesNotExist()
    }

    @Test
    fun `tapping Browse asks for the Browse tab`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.location_tab_browse)).performClick()

        assertThat(events).contains(LocationEvent.SelectTab(LocationPickerTab.BROWSE))
    }

    @Test
    fun `the remembered tab is the one shown`() {
        // The ViewModel restores the last tab into the state (LocationViewModelTest); the screen
        // must open on whatever the state says, not on a tab of its own.
        setContent(LocationUiState(tab = LocationPickerTab.BROWSE))

        composeRule.onNodeWithText(string(R.string.location_tab_browse)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.location_browse_by_region)).assertExists()
        composeRule.onNodeWithText(string(R.string.location_use_current_location))
            .assertDoesNotExist()
    }

    @Test
    fun `tapping Your places from Browse asks for it`() {
        setContent(LocationUiState(tab = LocationPickerTab.BROWSE))

        composeRule.onNodeWithText(string(R.string.location_tab_places)).performClick()

        assertThat(events).contains(LocationEvent.SelectTab(LocationPickerTab.PLACES))
    }

    // ── Your places: the current place ───────────────────────────────────────────────────────

    @Test
    fun `the current place is a checked row with its country and coordinates`() {
        setContent(
            LocationUiState(
                currentLocation = CurrentLocationState.Set("Abbeyleix, Ireland", 52.9157, -7.3485)
            )
        )

        composeRule.onNodeWithText(string(R.string.location_section_yours)).assertExists()
        // The stored "City, Country" is split: the city is the title, the country leads the
        // subtitle beside short coordinates.
        composeRule.onNodeWithText("Abbeyleix", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Ireland · 52.92° N, 7.35° W", useUnmergedTree = true)
            .assertExists()
        // The row, not a badge, says it is the current one: selected, with a check.
        composeRule.onNode(hasText("Abbeyleix") and isSelected()).assertExists()
        // The badge is gone.
        composeRule.onNodeWithText("Current").assertDoesNotExist()
    }

    @Test
    fun `Use current location sits under the current place, with its subtitle`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.location_use_current_location), useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithText(string(R.string.location_use_gps_subtitle), useUnmergedTree = true)
            .assertExists()
    }

    /** S16: a place the geocoder could not name is shown with a localized label, not blank. */
    @Test
    fun `a set location with no name shows a localized label`() {
        setContent(
            LocationUiState(currentLocation = CurrentLocationState.Set("", 70.0, 25.0))
        )

        // The row (merged, and selected), not the "Your location" heading above it.
        composeRule.onNode(hasText(string(R.string.location_unnamed)) and isSelected())
            .assertExists()
    }

    @Test
    fun `an unset location says so rather than rendering an empty card`() {
        setContent(LocationUiState(currentLocation = CurrentLocationState.NotSet))

        composeRule.onNodeWithText(string(R.string.location_not_set), useUnmergedTree = true)
            .assertExists()
        // Nothing is current, so nothing is checked.
        composeRule.onNode(hasText(string(R.string.location_not_set)) and isSelected())
            .assertDoesNotExist()
    }

    @Test
    fun `a location being detected says it is detecting`() {
        setContent(LocationUiState(currentLocation = CurrentLocationState.Loading))

        composeRule.onNodeWithText(string(R.string.location_detecting), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `the chosen city is selected in the search results`() {
        // Matched on coordinates within a thousandth of a degree, not on the name — the
        // Geocoder and the curated catalogue spell the same place differently, and a name match
        // would leave the user's own city looking unselected in the list.
        val paris = SearchLocation("Paris", "France", 48.8566, 2.3522)
        setContent(
            LocationUiState(
                currentLocation = CurrentLocationState.Set("LONDON", 51.5074, -0.1278),
                searchQuery = "a",
                searchResults = listOf(london, paris),
            )
        )

        composeRule.onAllNodesWithText("London").onFirst().assertIsSelected()
        composeRule.onAllNodesWithText("Paris").onFirst().assertIsNotSelected()
    }

    @Test
    fun `the chosen city is selected in Recent`() {
        val cairo = SearchLocation("Cairo", "Egypt", 30.0444, 31.2357)
        setContent(
            LocationUiState(
                currentLocation = CurrentLocationState.Set("London, United Kingdom", 51.5074, -0.1278),
                recentLocations = listOf(london, cairo),
            )
        )

        // The last "London" is the Recent row; the first is the current place above it.
        composeRule.onAllNodesWithText("London").onLast().assertIsSelected()
        composeRule.onAllNodesWithText("Cairo").onFirst().assertIsNotSelected()
    }

    @Test
    fun `the chosen city is selected in Browse`() {
        val mecca = defaultPopularCities.first()
        val other = defaultPopularCities[1]
        setContent(
            LocationUiState(
                tab = LocationPickerTab.BROWSE,
                currentLocation = CurrentLocationState.Set(mecca.name, mecca.latitude, mecca.longitude),
            )
        )

        composeRule.onAllNodesWithText(mecca.name).onFirst().assertIsSelected()
        composeRule.onAllNodesWithText(other.name).onFirst().assertIsNotSelected()
    }

    // ── GPS ──────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `with permission already held, the GPS button detects straight away`() {
        grantLocationPermission()
        setContent()

        composeRule.onNodeWithText(string(R.string.location_use_current_location)).performClick()

        assertThat(events).contains(LocationEvent.UseCurrentGpsLocation)
    }

    @Test
    fun `without permission, the GPS button asks first and detects nothing yet`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.location_use_current_location)).performClick()

        assertThat(events.filterIsInstance<LocationEvent.UseCurrentGpsLocation>()).isEmpty()
        assertThat(shadowOf(activity).lastRequestedPermission).isNotNull()
    }

    @Test
    fun `granting coarse location alone is enough to detect`() {
        // Approximate location is far more accuracy than a prayer time needs. Requiring fine
        // location would refuse to work for someone who deliberately granted the coarser one —
        // and that arm of the callback is reachable only by answering the launcher.
        setContent()
        composeRule.onNodeWithText(string(R.string.location_use_current_location)).performClick()

        val request = shadowOf(activity).lastRequestedPermission
        activity!!.onRequestPermissionsResult(
            request.requestCode,
            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION),
            intArrayOf(PackageManager.PERMISSION_GRANTED),
        )
        composeRule.waitForIdle()

        assertThat(events).contains(LocationEvent.UseCurrentGpsLocation)
    }

    @Test
    fun `a denied permission detects nothing`() {
        setContent()
        composeRule.onNodeWithText(string(R.string.location_use_current_location)).performClick()

        val request = shadowOf(activity).lastRequestedPermission
        activity!!.onRequestPermissionsResult(
            request.requestCode,
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            intArrayOf(PackageManager.PERMISSION_DENIED, PackageManager.PERMISSION_DENIED),
        )
        composeRule.waitForIdle()

        assertThat(events.filterIsInstance<LocationEvent.UseCurrentGpsLocation>()).isEmpty()
    }

    @Test
    fun `the GPS button reports that it is working and cannot be tapped twice`() {
        // Two concurrent detections is two Geocoder round-trips racing to write the location.
        setContent(LocationUiState(isLoadingGps = true))

        composeRule.onNodeWithText(string(R.string.location_detecting_location), useUnmergedTree = true)
            .assertExists()
        composeRule.onAllNodesWithText(string(R.string.location_detecting_location)).onFirst()
            .performClick()

        assertThat(events).isEmpty()
    }

    // ── Recents and the catalogue ────────────────────────────────────────────────────────────

    @Test
    fun `recent locations get their own section, and only when there are some`() {
        setContent(LocationUiState(recentLocations = emptyList()))
        composeRule.onNodeWithText(string(R.string.location_recent)).assertDoesNotExist()
    }

    @Test
    fun `a recent location is offered and selectable`() {
        val cairo = SearchLocation("Cairo", "Egypt", 30.0444, 31.2357)
        setContent(LocationUiState(recentLocations = listOf(cairo)))

        composeRule.onNodeWithText(string(R.string.location_recent)).assertExists()
        composeRule.onAllNodesWithText("Cairo").onFirst().performClick()

        assertThat(events.filterIsInstance<LocationEvent.SelectLocation>().single().location)
            .isEqualTo(cairo)
    }

    @Test
    fun `Browse has a sentence-case header, the region chips and the cities grouped by region`() {
        setContent(LocationUiState(tab = LocationPickerTab.BROWSE, selectedRegion = null))

        composeRule.onNodeWithText(string(R.string.location_browse_by_region)).assertExists()
        composeRule.onNodeWithText(string(R.string.location_region_all)).assertExists()
        // Each region heads its own group: its name twice, once as a chip and once over the
        // group, and its cities follow. (Only the first group is composed in this viewport.)
        val (region, cities) = groupCitiesByRegionForTest().first()
        assertThat(composeRule.onAllNodesWithText(region.label).fetchSemanticsNodes()).hasSize(2)
        composeRule.onAllNodesWithText(cities.first().name).onFirst().assertExists()
    }

    private fun groupCitiesByRegionForTest() =
        com.arshadshah.nimaz.domain.model.groupCitiesByRegion(defaultPopularCities)

    @Test
    fun `selecting a region flattens the list to that region's cities`() {
        val region = defaultPopularCities.mapNotNull { it.region }.distinct().first()
        setContent(LocationUiState(tab = LocationPickerTab.BROWSE, selectedRegion = region))

        val inRegion = citiesForRegion(defaultPopularCities, region)
        val outOfRegion = defaultPopularCities.filter { it.region != null && it.region != region }

        assertThat(inRegion).isNotEmpty()
        composeRule.onAllNodesWithText(inRegion.first().name).onFirst().assertExists()
        if (outOfRegion.isNotEmpty()) {
            composeRule.onNodeWithText(outOfRegion.first().name).assertDoesNotExist()
        }
    }

    @Test
    fun `the All chip clears the region filter`() {
        val region = defaultPopularCities.mapNotNull { it.region }.distinct().first()
        setContent(LocationUiState(tab = LocationPickerTab.BROWSE, selectedRegion = region))

        composeRule.onNodeWithText(string(R.string.location_region_all)).performClick()

        assertThat(events.filterIsInstance<LocationEvent.SelectRegion>().single().region).isNull()
    }

    @Test
    fun `a region chip selects that region`() {
        setContent(LocationUiState(tab = LocationPickerTab.BROWSE))

        val region = CityRegion.entries.sortedBy { it.order }.first()
        composeRule.onAllNodesWithText(region.label).onFirst().performClick()

        assertThat(events.filterIsInstance<LocationEvent.SelectRegion>().single().region)
            .isEqualTo(region)
    }

    @Test
    fun `a city in Browse is selectable`() {
        val city = defaultPopularCities.first()
        setContent(LocationUiState(tab = LocationPickerTab.BROWSE))

        composeRule.onAllNodesWithText(city.name).onFirst().performClick()

        assertThat(events.filterIsInstance<LocationEvent.SelectLocation>().single().location)
            .isEqualTo(city)
    }

    // ── Confirming a choice ──────────────────────────────────────────────────────────────────

    @Test
    fun `choosing a city shows Location set to, and Undo asks for the previous place`() {
        setContent(
            LocationUiState(confirmation = LocationConfirmation(id = 1, placeName = "Dublin", canUndo = true))
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.location_set_to, "Dublin")).assertExists()
        composeRule.onNodeWithText(string(R.string.undo)).performClick()
        composeRule.waitForIdle()

        assertThat(events).contains(LocationEvent.UndoLocationChange)
        assertThat(events).contains(LocationEvent.ConfirmationShown)
        assertThat(events.indexOf(LocationEvent.UndoLocationChange))
            .isLessThan(events.indexOf(LocationEvent.ConfirmationShown))
    }

    @Test
    fun `a first place is confirmed without an Undo, and the confirmation is not repeated`() {
        setContent(
            LocationUiState(confirmation = LocationConfirmation(id = 1, placeName = "Dublin", canUndo = false))
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.location_set_to, "Dublin")).assertExists()
        composeRule.onNodeWithText(string(R.string.undo)).assertDoesNotExist()
        composeRule.mainClock.advanceTimeBy(10_000)
        composeRule.waitForIdle()

        assertThat(events).contains(LocationEvent.ConfirmationShown)
        assertThat(events).doesNotContain(LocationEvent.UndoLocationChange)
    }

    // ── Errors and navigation ────────────────────────────────────────────────────────────────

    @Test
    fun `an error is shown and then dismissed, so it cannot repeat`() {
        // The dismiss is what stops the snackbar re-showing on every recomposition for the rest
        // of the screen's life.
        setContent(LocationUiState(error = com.arshadshah.nimaz.core.ui.R.string.error_location_search_failed))
        composeRule.mainClock.advanceTimeBy(10_000)
        composeRule.waitForIdle()

        assertThat(events).contains(LocationEvent.DismissError)
    }

    // ── What scrolls ─────────────────────────────────────────────────────────────────────────

    /** Where [matcher]'s node sits on screen, or null when it is not composed at all. */
    private fun topOf(matcher: androidx.compose.ui.test.SemanticsMatcher): Float? =
        composeRule.onAllNodes(matcher).fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top

    @Test
    @Config(qualifiers = "w411dp-h800dp")
    fun `on Browse only the city list scrolls - search, tabs and chips stay put`() {
        // The owner, on 3.0.160: "in browse tab the whole page scrolls; it should just be the
        // horizontal list and vertical list that scrolls." Scrolled to the last city, the
        // search field, the tabs and the region chips must still be where they started.
        setContent(LocationUiState(tab = LocationPickerTab.BROWSE))
        val search = androidx.compose.ui.test.hasContentDescription(string(R.string.location_search_hint))
        val tabs = hasText(string(R.string.location_tab_places))
        val chips = hasText(string(R.string.location_region_all))
        val before = listOf(topOf(search), topOf(tabs), topOf(chips))
        assertThat(before).doesNotContain(null)

        val lastCity = groupCitiesByRegionForTest().last().second.last().name
        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(hasText(lastCity))
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(lastCity).onFirst().assertIsDisplayed()
        assertThat(listOf(topOf(search), topOf(tabs), topOf(chips))).isEqualTo(before)
        composeRule.onNode(search).assertIsDisplayed()
        composeRule.onNode(tabs).assertIsDisplayed()
        composeRule.onNode(chips).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h640dp")
    fun `on Your places the tabs stay put while the groups scroll`() {
        val recents = defaultPopularCities.take(5)
        setContent(LocationUiState(recentLocations = recents))
        val tabs = hasText(string(R.string.location_tab_places))
        val before = topOf(tabs)
        assertThat(before).isNotNull()

        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(hasText(recents.last().name))
        composeRule.waitForIdle()

        assertThat(topOf(tabs)).isEqualTo(before)
        composeRule.onNode(tabs).assertIsDisplayed()
    }

    @Test
    fun `the title is Location and the back button navigates back`() {
        setContent()

        composeRule.onAllNodesWithText(string(R.string.location)).onFirst().assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.cd_back)).performClick()

        assertThat(backs).isEqualTo(1)
    }
}
