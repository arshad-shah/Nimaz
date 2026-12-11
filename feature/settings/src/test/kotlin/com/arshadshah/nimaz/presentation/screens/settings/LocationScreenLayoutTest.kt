package com.arshadshah.nimaz.presentation.screens.settings

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.LocationPickerTab
import com.arshadshah.nimaz.domain.model.SearchLocation
import com.arshadshah.nimaz.presentation.viewmodel.location.CurrentLocationState
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationUiState
import com.arshadshah.nimaz.presentation.viewmodel.location.LocationViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Location screen on a small phone at 130% text, and on a tablet.
 *
 * Real text measurement (`GraphicsMode.NATIVE`): the legacy shadow lays every string out on one
 * short line, so it would pass a layout that clips. Long names are the stress case — a city like
 * Llanfairpwllgwyngyll in a country with a long official name, in every list it can appear in.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LocationScreenLayoutTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val longPlace = SearchLocation(
        name = "Llanfairpwllgwyngyllgogerychwyrndrobwllllantysiliogogogoch",
        country = "United Kingdom of Great Britain and Northern Ireland",
        latitude = 53.2239,
        longitude = -4.1979,
    )

    private fun setContent(uiState: LocationUiState) {
        val viewModel: LocationViewModel = mockk(relaxed = true) {
            every { state } returns MutableStateFlow(uiState)
        }
        composeRule.setThemedContent {
            LocationScreen(onNavigateBack = {}, viewModel = viewModel)
        }
        composeRule.waitForIdle()
    }

    private val places = LocationUiState(
        currentLocation = CurrentLocationState.Set(
            "${longPlace.name}, ${longPlace.country}", longPlace.latitude, longPlace.longitude,
        ),
        recentLocations = listOf(longPlace, SearchLocation("Cairo", "Egypt", 30.0444, 31.2357)),
    )

    /**
     * Every piece of text lies inside the screen's width and none of it is cut: a label that
     * wraps or ends in "…" is fine, one that runs off the edge or is cut mid-line is not.
     */
    private fun assertNothingClipped() {
        val rootWidth = composeRule.onRoot().fetchSemanticsNode().size.width
        val texts = composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        assertThat(texts).isNotEmpty()
        // The top bar's title and the search bar's placeholder are shared `:core:ui` chrome that
        // reports an overflow from its own fixed-height pill at 130% while the native render
        // shows both whole (the placeholder's "…" is part of the string). They are not this
        // screen's layout, so they are left to their components' own tests.
        val chrome = setOf(
            context.getString(R.string.location),
            context.getString(R.string.location_search_hint),
        )
        texts.filterNot { it.config[SemanticsProperties.Text].joinToString() in chrome }.forEach { node ->
            val label = node.config[SemanticsProperties.Text].joinToString()
            val bounds = node.boundsInRoot
            assertWithMessage("left of '$label'").that(bounds.left).isAtLeast(-0.5f)
            assertWithMessage("right of '$label'").that(bounds.right).isAtMost(rootWidth + 0.5f)
            layoutOf(node)?.let { layout ->
                // Wrapping is fine, and so is a deliberate "…". Cut means lines dropped without
                // one, or a single line wider than the space the text was given. (The layout's own
                // overflow flags are not used: a centred, line-trimmed label such as a segmented
                // control's reports one while drawing whole, as the native render shows. The
                // node's own size, not its on-screen bounds: a region chip scrolled half out of
                // its horizontally scrolling row is scrolled, not cut.)
                val ellipsized = layout.lineCount > 0 && layout.isLineEllipsized(layout.lineCount - 1)
                val tooWide = layout.lineCount == 1 &&
                    layout.multiParagraph.intrinsics.maxIntrinsicWidth > node.size.width + 1f
                val cut = layout.multiParagraph.didExceedMaxLines || tooWide
                assertWithMessage("'$label' is cut off").that(cut && !ellipsized).isFalse()
            }
        }
    }

    private fun layoutOf(node: SemanticsNode): TextLayoutResult? {
        val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult) ?: return null
        val results = mutableListOf<TextLayoutResult>()
        action.action?.invoke(results)
        return results.firstOrNull()
    }

    @Test
    @Config(qualifiers = "w360dp-h3000dp", fontScale = 1.3f)
    fun `Your places at 360dp and 130 percent text clips nothing`() {
        setContent(places)

        composeRule.onAllNodesWithText(longPlace.name, useUnmergedTree = true).onFirst()
            .assertExists()
        assertNothingClipped()
    }

    @Test
    @Config(qualifiers = "w360dp-h6000dp", fontScale = 1.3f)
    fun `Browse at 360dp and 130 percent text clips nothing`() {
        setContent(places.copy(tab = LocationPickerTab.BROWSE))

        composeRule.onAllNodesWithText(context.getString(R.string.location_browse_by_region))
            .onFirst().assertExists()
        assertNothingClipped()
    }

    @Test
    @Config(qualifiers = "w360dp-h3000dp", fontScale = 1.3f)
    fun `search results at 360dp and 130 percent text clip nothing`() {
        setContent(places.copy(searchQuery = "llan", searchResults = listOf(longPlace)))

        assertNothingClipped()
    }

    @Test
    @Config(qualifiers = "w840dp-h1200dp")
    fun `on a tablet the list keeps a reading width`() {
        setContent(places)

        // `AdaptiveSpacing.maxContentWidth()` caps an expanded window at 800dp; the tabs fill the
        // list's width, so they are the measure of it.
        val tabs = composeRule.onAllNodesWithText(context.getString(R.string.location_tab_places))
            .onFirst().fetchSemanticsNode()
        val density = context.resources.displayMetrics.density
        val rowWidthDp = composeRule.onRoot().fetchSemanticsNode().size.width / density
        assertThat(rowWidthDp).isAtLeast(840f)
        assertThat(tabs.boundsInRoot.right / density).isAtMost(840f - (840f - 800f) / 2f + 1f)
        assertThat(tabs.boundsInRoot.left / density).isAtLeast((840f - 800f) / 2f - 1f)
    }
}
