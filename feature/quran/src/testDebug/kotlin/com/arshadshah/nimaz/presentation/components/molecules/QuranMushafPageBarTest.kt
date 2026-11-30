package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
// Robolectric's default window is 320dp wide, narrower than any phone this bar ships to; give
// the width tests room for the 411dp and 360dp bars they lay out.
@Config(qualifiers = "w420dp-h800dp")
class QuranMushafPageBarTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun ayah(
        id: Int,
        juzNumber: Int = 1,
        // The bar derives hizb from the 1..240 quarter counter, never from `hizbNumber` (which
        // holds the quarter index in the shipped data). Quarter 5 is the opening of hizb 2.
        rubNumber: Int = 5,
        pageNumber: Int = 15
    ) = Ayah(
        id = id,
        surahNumber = 2,
        ayahNumber = id,
        textArabic = "",
        textSimple = "",
        juzNumber = juzNumber,
        hizbNumber = 0,
        rubNumber = rubNumber,
        pageNumber = pageNumber,
        sajdaType = null,
        sajdaNumber = null
    )

    @Test
    fun `single page renders page label juz and hizb`() {
        composeRule.setThemedContent {
            MushafPageBar(
                pageNumber = 15,
                totalPages = 604,
                ayahs = listOf(ayah(id = 100, juzNumber = 1, rubNumber = 5)),
                isKhatamActive = false,
                khatamReadAyahIds = emptySet(),
                onKhatamTogglePage = {},
                onNavigatePrevious = {},
                onNavigateNext = {}
            )
        }
        composeRule.onNodeWithText("Page 15").assertExists()
        // Juz and hizb are one muted run appended to the page label, not separate chips.
        composeRule.onNodeWithText("Juz 1", substring = true).assertExists()
        composeRule.onNodeWithText("Hizb 2", substring = true).assertExists()
        composeRule.onNodeWithContentDescription("Next page").assertExists()
        composeRule.onNodeWithContentDescription("Previous page").assertExists()
    }

    @Test
    fun `two page spread renders range label`() {
        composeRule.setThemedContent {
            MushafPageBar(
                pageNumber = 14,
                secondPageNumber = 15,
                totalPages = 604,
                ayahs = listOf(ayah(id = 100)),
                isKhatamActive = false,
                khatamReadAyahIds = emptySet(),
                onKhatamTogglePage = {},
                onNavigatePrevious = {},
                onNavigateNext = {}
            )
        }
        composeRule.onNodeWithText("Pages 14–15").assertExists()
    }

    @Test
    fun `empty ayahs hides juz and hizb`() {
        composeRule.setThemedContent {
            MushafPageBar(
                pageNumber = 1,
                totalPages = 604,
                ayahs = emptyList(),
                isKhatamActive = true,
                khatamReadAyahIds = emptySet(),
                onKhatamTogglePage = {},
                onNavigatePrevious = {},
                onNavigateNext = {}
            )
        }
        composeRule.onNodeWithText("Page 1").assertExists()
        // juz/hizb are 0 -> not rendered
        composeRule.onNodeWithText("Juz 0", substring = true).assertDoesNotExist()
        // khatam active but ayahs empty -> toggle button not rendered
        composeRule.onNodeWithContentDescription("Mark page as read").assertDoesNotExist()
    }

    @Test
    fun `navigation enabled boundaries`() {
        composeRule.setThemedContent {
            MushafPageBar(
                pageNumber = 1,
                totalPages = 604,
                ayahs = listOf(ayah(id = 1)),
                isKhatamActive = false,
                khatamReadAyahIds = emptySet(),
                onKhatamTogglePage = {},
                onNavigatePrevious = {},
                onNavigateNext = {}
            )
        }
        // page 1 -> previous disabled, next enabled (1 < 604)
        composeRule.onNodeWithContentDescription("Previous page").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Next page").assertIsEnabled()
    }

    @Test
    fun `next disabled at last page and previous enabled`() {
        composeRule.setThemedContent {
            MushafPageBar(
                pageNumber = 604,
                totalPages = 604,
                ayahs = listOf(ayah(id = 6000, juzNumber = 30)),
                isKhatamActive = false,
                khatamReadAyahIds = emptySet(),
                onKhatamTogglePage = {},
                onNavigatePrevious = {},
                onNavigateNext = {}
            )
        }
        composeRule.onNodeWithContentDescription("Next page").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Previous page").assertIsEnabled()
    }

    @Test
    fun `navigation callbacks invoked`() {
        var prev = false
        var next = false
        composeRule.setThemedContent {
            MushafPageBar(
                pageNumber = 15,
                totalPages = 604,
                ayahs = listOf(ayah(id = 100)),
                isKhatamActive = false,
                khatamReadAyahIds = emptySet(),
                onKhatamTogglePage = {},
                onNavigatePrevious = { prev = true },
                onNavigateNext = { next = true }
            )
        }
        composeRule.onNodeWithContentDescription("Previous page").performClick()
        composeRule.onNodeWithContentDescription("Next page").performClick()
        assertThat(prev).isTrue()
        assertThat(next).isTrue()
    }

    @Test
    fun `khatam toggle unread page shows mark action and invokes callback`() {
        var toggled: List<Ayah>? = null
        val ayahs = listOf(ayah(id = 100), ayah(id = 101))
        composeRule.setThemedContent {
            MushafPageBar(
                pageNumber = 15,
                totalPages = 604,
                ayahs = ayahs,
                isKhatamActive = true,
                khatamReadAyahIds = emptySet(),
                onKhatamTogglePage = { toggled = it },
                onNavigatePrevious = {},
                onNavigateNext = {}
            )
        }
        composeRule.onNodeWithContentDescription("Mark page as read").assertExists()
        composeRule.onNodeWithContentDescription("Mark page as read").assertIsEnabled()
        composeRule.onNodeWithContentDescription("Mark page as read").performClick()
        assertThat(toggled).isEqualTo(ayahs)
    }

    @Test
    fun `khatam toggle on a fully read page offers to unmark it`() {
        // Q14: it used to disable itself here, so a page ticked by mistake could not be taken
        // back. It stays a button, says what tapping does, and still says the page is read.
        val ayahs = listOf(ayah(id = 100), ayah(id = 101))
        var toggled: List<Ayah>? = null
        composeRule.setThemedContent {
            MushafPageBar(
                pageNumber = 15,
                totalPages = 604,
                ayahs = ayahs,
                isKhatamActive = true,
                khatamReadAyahIds = setOf(100, 101),
                onKhatamTogglePage = { toggled = it },
                onNavigatePrevious = {},
                onNavigateNext = {}
            )
        }
        composeRule.onNodeWithContentDescription("Mark page as unread")
            .assertIsEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Page read"))
            .performClick()
        assertThat(toggled).isEqualTo(ayahs)
    }

    private fun renderPageBar(
        widthDp: Int,
        fontScale: Float = 1f,
        pageNumber: Int = 255,
        secondPageNumber: Int? = null,
        totalPages: Int = 604,
    ) {
        composeRule.setThemedContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale)
            ) {
                MushafPageBar(
                    pageNumber = pageNumber,
                    secondPageNumber = secondPageNumber,
                    totalPages = totalPages,
                    // Juz 13 · Hizb 26 (quarter 101), the owner's screenshot, with the khatam
                    // mark-read button showing: the widest the label ever has to be.
                    ayahs = listOf(ayah(id = 1750, juzNumber = 13, rubNumber = 101, pageNumber = 255)),
                    isKhatamActive = true,
                    khatamReadAyahIds = emptySet(),
                    onKhatamTogglePage = {},
                    onNavigatePrevious = {},
                    onNavigateNext = {},
                    modifier = Modifier.width(widthDp.dp).testTag(BAR),
                )
            }
        }
    }

    private val progressMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun `page progress runs the full width of the bar along its bottom edge`() {
        renderPageBar(widthDp = 411)
        val bar = composeRule.onNodeWithTag(BAR).fetchSemanticsNode().boundsInRoot
        val line = composeRule.onAllNodes(progressMatcher).fetchSemanticsNodes().single().boundsInRoot
        val px = composeRule.density.run { 1.dp.toPx() }

        assertThat(line.left).isWithin(0.5f).of(bar.left)
        assertThat(line.right).isWithin(0.5f).of(bar.right)
        assertThat(line.bottom).isWithin(0.5f).of(bar.bottom)
        // A hairline, not a band: 3dp tall.
        assertThat(line.height).isWithin(0.5f).of(3 * px)
        // And the arrows still sit above it at full 48dp, not squeezed by it.
        val next = composeRule.onNodeWithContentDescription("Next page")
            .fetchSemanticsNode().boundsInRoot
        assertThat(next.bottom).isAtMost(line.top)
        assertThat(next.height).isWithin(0.5f).of(48 * px)
    }

    @Test
    fun `page progress is the shown page over the edition's page count and is described`() {
        renderPageBar(widthDp = 411, pageNumber = 255)
        composeRule.onNodeWithContentDescription("Page 255 of 604 in the mushaf").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(current = 255f / 604f, range = 0f..1f),
            )
        )
    }

    @Test
    fun `a two page spread measures progress at its later page`() {
        renderPageBar(widthDp = 411, pageNumber = 14, secondPageNumber = 15, totalPages = 548)
        composeRule.onNodeWithContentDescription("Page 15 of 548 in the mushaf").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(current = 15f / 548f, range = 0f..1f),
            )
        )
    }

    @Test
    // Real font metrics: the legacy graphics mode measures text with a stub, which cannot say
    // whether a label fits.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `page juz and hizb are not clipped at 360dp and font scale 1_3`() {
        renderPageBar(widthDp = 360, fontScale = 1.3f)
        val bar = composeRule.onNodeWithTag(BAR).fetchSemanticsNode().boundsInRoot
        listOf("Page 255", "Juz 13 · Hizb 26").forEach { text ->
            val node = composeRule.onNodeWithText(text, substring = true).fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            // Not `hasVisualOverflow`: a single-line Text is laid out at its full slot width and
            // then shrunk to its glyphs, which reports a width "overflow" for any short label.
            // Cut means an ellipsis, a wrapped line, or glyphs past the drawn edge.
            assertWithMessage("\"$text\" is ellipsized").that(layout.isLineEllipsized(0)).isFalse()
            assertWithMessage("\"$text\" wrapped").that(layout.lineCount).isEqualTo(1)
            assertWithMessage("\"$text\" runs past its edge")
                .that(layout.getLineRight(0)).isAtMost(layout.size.width.toFloat())
            assertWithMessage("\"$text\" is cut vertically").that(layout.didOverflowHeight).isFalse()
            assertThat(node.boundsInRoot.top).isAtLeast(bar.top)
            assertThat(node.boundsInRoot.bottom).isAtMost(bar.bottom)
        }
    }

    @Test
    fun `page juz and hizb stay on one line at 411dp`() {
        renderPageBar(widthDp = 411)
        val page = composeRule.onNodeWithText("Page 255").fetchSemanticsNode().boundsInRoot
        val coordinates = composeRule.onNodeWithText(" · Juz 13 · Hizb 26").fetchSemanticsNode().boundsInRoot
        assertThat(coordinates.left).isAtLeast(page.right - 0.5f)
    }

    private companion object {
        const val BAR = "page_bar"
    }
}
