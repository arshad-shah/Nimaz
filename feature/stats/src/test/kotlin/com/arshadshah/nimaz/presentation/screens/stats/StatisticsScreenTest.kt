package com.arshadshah.nimaz.presentation.screens.stats

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arshadshah.nimaz.core.common.formatCurrency
import com.arshadshah.nimaz.core.common.formatMediumDate
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.StatsArea
import com.arshadshah.nimaz.domain.model.StatsRangeKind
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import com.arshadshah.nimaz.presentation.viewmodel.stats.StatisticsEvent
import com.arshadshah.nimaz.presentation.viewmodel.stats.StatisticsUiState
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2400dp")
class StatisticsScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    private val events = mutableListOf<StatisticsEvent>()
    private val opened = mutableListOf<StatsArea>()
    private val navigated = mutableListOf<Route>()

    private fun show(state: StatisticsUiState, area: StatsArea? = null) {
        composeRule.setThemedContent {
            StatisticsContent(
                state = state,
                area = area,
                onEvent = { events += it },
                onNavigateBack = {},
                onOpenArea = { opened += it },
                onNavigate = { navigated += it },
            )
        }
    }

    @Test
    fun `loading shows the skeleton, never a blank screen`() {
        show(StatisticsUiState())

        composeRule.onNodeWithTag(StatisticsTags.Skeleton).assertIsDisplayed()
    }

    @Test
    fun `a new user gets one empty state that leads to the prayer tracker`() {
        show(StatisticsUiState(summary = StatsFixtures.empty()))

        composeRule.onNodeWithText(text(R.string.stats_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.stats_empty_action)).performClick()

        assertThat(navigated).containsExactly(Route.PrayerTracker)
    }

    @Test
    fun `only areas that were ever used appear, and one used but idle says so`() {
        show(StatisticsUiState(summary = StatsFixtures.partial()))

        composeRule.onNodeWithTag(StatisticsTags.areaCard(StatsArea.PRAYER)).assertIsDisplayed()
        composeRule.onNodeWithTag(StatisticsTags.areaCard(StatsArea.FASTING)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.stats_nothing_in_range)).assertIsDisplayed()
        composeRule.onNodeWithTag(StatisticsTags.areaCard(StatsArea.QURAN)).assertDoesNotExist()
        composeRule.onNodeWithTag(StatisticsTags.areaCard(StatsArea.ZAKAT)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.stats_footer)).assertIsDisplayed()
    }

    @Test
    fun `tapping a card opens its area`() {
        show(StatisticsUiState(summary = StatsFixtures.full()))

        composeRule.onNodeWithTag(StatisticsTags.areaCard(StatsArea.PRAYER)).performClick()

        assertThat(opened).containsExactly(StatsArea.PRAYER)
    }

    @Test
    fun `what is owed is a link to the list, not a failure count`() {
        show(StatisticsUiState(summary = StatsFixtures.full()))

        composeRule.onNodeWithText(text(R.string.stats_still_to_make_up, 5)).performClick()
        composeRule.onNodeWithTag(StatisticsTags.List)
            .performScrollToNode(hasText(text(R.string.stats_makeup_owed, 3)))
        composeRule.onNodeWithText(text(R.string.stats_makeup_owed, 3)).performClick()

        assertThat(navigated).containsExactly(Route.QadaPrayers, Route.MakeupFasts).inOrder()
    }

    @Test
    fun `picking a range is sent to the ViewModel`() {
        show(StatisticsUiState(summary = StatsFixtures.full()))

        composeRule.onNodeWithText(text(R.string.stats_range_year)).performClick()

        assertThat(events).containsExactly(StatisticsEvent.SetRange(StatsRangeKind.YEAR))
    }

    @Test
    fun `zakat paid is listed per currency`() {
        show(StatisticsUiState(summary = StatsFixtures.full()), area = StatsArea.ZAKAT)

        composeRule.onNodeWithText(formatCurrency(412.5, "EUR")).assertIsDisplayed()
        composeRule.onNodeWithText(formatCurrency(120.0, "GBP")).assertIsDisplayed()
    }

    @Test
    fun `each area's detail renders its own title`() {
        var area by mutableStateOf(StatsArea.PRAYER)
        composeRule.setThemedContent {
            StatisticsContent(StatisticsUiState(summary = StatsFixtures.full()), area, {}, {}, {}, {})
        }
        StatsArea.entries.forEach { next ->
            area = next
            composeRule.waitForIdle()
            composeRule.onNodeWithText(text(areaTitleRes(next))).assertIsDisplayed()
        }
    }

    @Test
    fun `the prayer detail separates unrecorded prayers from not prayed`() {
        show(StatisticsUiState(summary = StatsFixtures.full()), area = StatsArea.PRAYER)

        composeRule.onNodeWithTag(StatisticsTags.List)
            .performScrollToNode(hasText(context.resources.getQuantityString(R.plurals.stats_unrecorded, 8, 8)))
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.stats_unrecorded, 8, 8))
            .assertIsDisplayed()
    }

    @Test
    fun `an area never used shows its own empty state`() {
        show(StatisticsUiState(summary = StatsFixtures.empty()), area = StatsArea.QURAN)

        composeRule.onNodeWithText(text(R.string.stats_area_empty)).assertIsDisplayed()
    }

    @Test
    fun `an area with nothing in the range says so`() {
        show(StatisticsUiState(summary = StatsFixtures.partial()), area = StatsArea.FASTING)

        composeRule.onNodeWithText(text(R.string.stats_nothing_in_range)).assertIsDisplayed()
    }

    @Test
    fun `a failure offers a retry`() {
        show(StatisticsUiState(error = UiError(R.string.stats_error)))

        composeRule.onNodeWithText(text(R.string.try_again)).performClick()

        assertThat(events).containsExactly(StatisticsEvent.Retry)
    }

    @Test
    fun `all time is described from its first day`() {
        show(StatisticsUiState(range = StatsRangeKind.ALL_TIME, summary = StatsFixtures.full(StatsRangeKind.ALL_TIME)))

        composeRule.onNode(hasTestTag(StatisticsTags.RangeControl)).assertIsDisplayed()
        composeRule.onNodeWithText(
            text(R.string.stats_range_since, LocalDate.of(2025, 3, 1).formatMediumDate()),
        ).assertIsDisplayed()
    }
}
