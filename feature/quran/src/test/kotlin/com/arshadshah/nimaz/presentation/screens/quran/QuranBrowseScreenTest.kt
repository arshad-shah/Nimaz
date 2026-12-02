package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.QuranSearchQuery
import com.arshadshah.nimaz.domain.model.QuranStructure
import com.arshadshah.nimaz.domain.model.QuranStructureFixture
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Browse, juz first, over the whole Qur'an as the shipped database lays it out
 * ([QuranStructureFixture]), with the real names of the surahs the assertions name.
 *
 * `QuranBrowseContent` is state-hoisted, so most of these drive it with a state built by the
 * same `QuranStructure` code the view model uses; the search tests drive the real view model,
 * so what is typed is what gets filtered. The view model's own behaviour is
 * `QuranBrowseViewModelTest` and `QuranBrowseFullQuranTest`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class QuranBrowseScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private var openedSurah: Int? = null
    private var openedAyah: Pair<Int, Int>? = null
    private var openedJuz: Int? = null
    private var openedPage: Int? = null
    private var wentBack = false
    private val queries = mutableListOf<String>()

    /** The fixture's surahs, with the real names of the few the assertions use. */
    private val surahs = QuranStructureFixture.surahs.map { surah ->
        val (english, arabic) = when (surah.number) {
            1 -> "Al-Fatiha" to "الفاتحة"
            2 -> "Al-Baqara" to "البقرة"
            3 -> "Aal-Imran" to "آل عمران"
            4 -> "An-Nisaa'" to "النساء"
            else -> return@map surah
        }
        surah.copy(nameEnglish = english, nameTransliteration = english, nameArabic = arabic)
    }

    private val loaded = QuranBrowseUiState(
        isLoading = false,
        rows = surahs,
        sections = QuranStructure.juzSections(
            surahs,
            QuranStructureFixture.pagination,
            QuranStructureFixture.juzHeadings,
        ),
        surahsByNumber = surahs.associateBy { it.number },
        juzHeadings = QuranStructureFixture.juzHeadings,
        pagination = QuranStructureFixture.pagination,
    )

    private fun render(state: QuranBrowseUiState) {
        composeRule.setThemedContent {
            QuranBrowseContent(
                state = state,
                onNavigateBack = { wentBack = true },
                onNavigateToSurah = { openedSurah = it },
                onNavigateToJuz = { openedJuz = it },
                onNavigateToPage = { openedPage = it },
                onNavigateToAyah = { surah, ayah -> openedAyah = surah to ayah },
                onQueryChange = { queries += it },
                onClearQuery = {},
            )
        }
    }

    /** Renders Browse on the real view model, so typing into the field filters the list. */
    private fun renderWithViewModel() {
        val useCases: QuranUseCases = mockk(relaxed = true)
        val settings: SettingsRepository = mockk(relaxed = true)
        every { settings.quranMushafScript } returns MutableStateFlow("MADANI")
        every { useCases.getSurahList() } returns flowOf(surahs)
        coEvery { useCases.getMushafPagination(any()) } returns QuranStructureFixture.pagination
        coEvery { useCases.getJuzHeadings() } returns QuranStructureFixture.juzHeadings
        val vm = QuranBrowseViewModel(useCases, settings, RecordingTelemetry())
        composeRule.setThemedContent {
            val state by vm.state.collectAsState()
            QuranBrowseContent(
                state = state,
                onNavigateBack = {},
                onNavigateToSurah = { openedSurah = it },
                onNavigateToJuz = { openedJuz = it },
                onNavigateToPage = { openedPage = it },
                onQueryChange = { vm.onEvent(QuranBrowseEvent.QueryChanged(it)) },
                onClearQuery = { vm.onEvent(QuranBrowseEvent.ClearQuery) },
            )
        }
        composeRule.waitForIdle()
    }

    private fun list() = composeRule.onNodeWithTag(ScreenTags.QuranSurahList)

    private fun scrollTo(text: String) = list().performScrollToNode(hasText(text))

    private fun header(juz: Int) = composeRule.onNodeWithTag(juzHeaderTag(juz))

    private fun SemanticsNode.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        return results.single()
    }

    /**
     * Nothing of [text] is cut: no line dropped or ellipsized, no line running past the text's
     * box, no line below it. (`hasVisualOverflow` alone reports a fitting single-line label as
     * overflowing whenever the label is narrower than the width it was offered.)
     */
    private fun assertNotClipped(text: String, node: SemanticsNode) {
        val layout = node.textLayout()
        assertWithMessage("$text: lines dropped").that(layout.multiParagraph.didExceedMaxLines).isFalse()
        assertWithMessage("$text: too tall").that(layout.didOverflowHeight).isFalse()
        (0 until layout.lineCount).forEach { line ->
            assertWithMessage("$text: line $line runs past its box")
                .that(layout.getLineRight(line)).isAtMost(layout.size.width + 0.5f)
            assertWithMessage("$text: line $line is ellipsized")
                .that(layout.isLineEllipsized(line)).isFalse()
        }
    }

    // ---- The juz sections ----

    @Test
    fun `the list opens on juz 1 with Al-Fatiha and Al-Baqara`() {
        render(loaded)

        header(1).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.quran_home_juz_indicator, 1)).assertIsDisplayed()
        composeRule.onNodeWithText("Al-Fatiha").assertIsDisplayed()
        composeRule.onNodeWithText("7 verses · page\u00A01").assertIsDisplayed()
        composeRule.onNodeWithText("verses 1–141 of 286 · pages\u00A02–21").assertIsDisplayed()
    }

    @Test
    fun `juz 3's slim header names it, and opens it`() {
        render(loaded)
        list().performScrollToKey("juz_3")

        composeRule.onNodeWithText(str(R.string.quran_home_juz_indicator, 3)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(str(R.string.quran_browse_juz_header_cd, 3))
            .assertIsDisplayed()
            .performClick()

        assertThat(openedJuz).isEqualTo(3)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp", fontScale = 1.0f)
    fun `the juz header is one slim line`() {
        render(loaded)

        val height = with(composeRule.density) {
            header(1).fetchSemanticsNode().boundsInRoot.height.toDp()
        }
        assertThat(height.value).isAtMost(56f)
        assertThat(height.value).isAtLeast(44f)
    }

    @Test
    fun `juz 3 picks up Al-Baqara at 2-253, and the row opens the surah there`() {
        render(loaded)
        scrollTo("2:253–286")

        composeRule.onNodeWithText("2:253–286").assertIsDisplayed()
        composeRule.onNodeWithText("pages\u00A042–49").assertIsDisplayed()
        // It sits under juz 3's heading.
        val headerBottom = header(3).fetchSemanticsNode().boundsInRoot.bottom
        val rowTop = composeRule.onNodeWithText("2:253–286").fetchSemanticsNode().boundsInRoot.top
        assertThat(rowTop).isAtLeast(headerBottom)

        composeRule.onNodeWithText("2:253–286").performClick()

        assertThat(openedAyah).isEqualTo(2 to 253)
    }

    @Test
    fun `Aal-Imran under juz 3 names the verses printed there`() {
        render(loaded)
        scrollTo("verses 1–92 of 200 · pages\u00A050–62")

        composeRule.onNodeWithText("verses 1–92 of 200 · pages\u00A050–62").assertIsDisplayed()
        composeRule.onNodeWithText("Aal-Imran").performClick()
        assertThat(openedSurah).isEqualTo(3)
    }

    @Test
    fun `a continued row says so`() {
        render(loaded)
        scrollTo("2:142–252")

        // Juz 2's row: the one carrying juz 2's verses.
        composeRule.onNode(
            hasText("2:142–252") and
                hasText(str(R.string.quran_browse_surah_continued, "Al-Baqara"))
        ).assertIsDisplayed()
    }

    @Test
    fun `a juz header stays pinned while its rows scroll under it`() {
        render(loaded)
        // Juz 30 is 37 rows: well taller than the screen.
        list().performScrollToKey("juz_rows_30")
        list().performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        val listTop = list().fetchSemanticsNode().boundsInRoot.top
        header(30).assertIsDisplayed()
        val headerTop = header(30).fetchSemanticsNode().boundsInRoot.top
        // Pinned: the card sits at the top of the list, below only the solid gap.
        val gap = with(composeRule.density) { 12.dp.toPx() }
        assertThat(headerTop - listTop).isWithin(2f).of(gap)
        // And it is juz 30's rows under it, well into the section.
        composeRule.onNodeWithText(str(R.string.quran_home_juz_indicator, 29)).assertDoesNotExist()
    }

    @Test
    fun `the info button is a 48dp target named for the surah`() {
        render(loaded)

        composeRule.onNodeWithContentDescription(str(R.string.quran_browse_about_surah, "Al-Baqara"))
            .assertTouchHeightIsEqualTo(48.dp)
            .assertTouchWidthIsEqualTo(48.dp)
    }

    // ---- Search ----

    @Test
    fun `searching 2 shows Al-Baqara's rows under juz 1, 2 and 3 only`() {
        renderWithViewModel()

        composeRule.onNodeWithText(str(R.string.quran_browse_search_hint)).performTextInput("2")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Al-Baqara").assertIsDisplayed()
        composeRule.onAllNodesWithText(str(R.string.quran_browse_surah_continued, "Al-Baqara"))
            .fetchSemanticsNodes().let { assertThat(it).hasSize(2) }
        composeRule.onNodeWithText("Al-Fatiha").assertDoesNotExist()
        header(1).assertExists()
        header(2).assertExists()
        header(3).assertExists()
        header(4).assertDoesNotExist()
    }

    @Test
    fun `searching Baqara finds the same rows by name`() {
        renderWithViewModel()

        composeRule.onNodeWithText(str(R.string.quran_browse_search_hint)).performTextInput("Baqara")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Al-Baqara").assertIsDisplayed()
        composeRule.onNodeWithText("Aal-Imran").assertDoesNotExist()
        header(4).assertDoesNotExist()
    }

    @Test
    fun `searching juz 15 shows juz 15 alone, with a way to open it`() {
        renderWithViewModel()

        composeRule.onNodeWithText(str(R.string.quran_browse_search_hint)).performTextInput("juz 15")
        composeRule.waitForIdle()

        header(15).assertIsDisplayed()
        header(1).assertDoesNotExist()
        header(16).assertDoesNotExist()
        composeRule.onNodeWithText(str(R.string.quran_browse_open_juz, 15)).performClick()
        assertThat(openedJuz).isEqualTo(15)
    }

    @Test
    fun `searching a page shows the juz holding it`() {
        renderWithViewModel()

        composeRule.onNodeWithText(str(R.string.quran_browse_search_hint)).performTextInput("page 299")
        composeRule.waitForIdle()

        // Page 299 is Al-Kahf, in juz 15.
        header(15).assertIsDisplayed()
        header(16).assertDoesNotExist()
        composeRule.onNodeWithText(str(R.string.quran_browse_open_page, 299)).assertIsDisplayed()
    }

    @Test
    fun `typing hands the query up rather than filtering in place`() {
        render(loaded)

        composeRule.onNodeWithText(str(R.string.quran_browse_search_hint)).performTextInput("cow")

        assertThat(queries).contains("cow")
    }

    @Test
    fun `a query naming a juz offers to open it`() {
        render(loaded.copy(query = "juz 15", jumpTarget = QuranSearchQuery.Juz(15)))

        composeRule.onNodeWithText(str(R.string.quran_browse_open_juz, 15)).performClick()

        assertThat(openedJuz).isEqualTo(15)
    }

    @Test
    fun `a query naming a page offers to open it`() {
        render(loaded.copy(query = "page 299", jumpTarget = QuranSearchQuery.Page(299)))

        composeRule.onNodeWithText(str(R.string.quran_browse_open_page, 299)).performClick()

        assertThat(openedPage).isEqualTo(299)
    }

    @Test
    fun `a query naming a surah number offers to open that surah`() {
        render(loaded.copy(query = "18", jumpTarget = QuranSearchQuery.SurahNumber(18)))

        composeRule.onNodeWithText(str(R.string.quran_home_surah_fallback, 18)).performClick()

        assertThat(openedSurah).isEqualTo(18)
    }

    @Test
    fun `a name query that matches nothing says so`() {
        render(QuranBrowseUiState(isLoading = false, query = "zzz"))

        composeRule.onNodeWithText(str(R.string.quran_browse_no_matches)).assertIsDisplayed()
    }

    @Test
    fun `a jump target is offered even when no row matches the words`() {
        render(
            QuranBrowseUiState(
                isLoading = false,
                query = "juz 15",
                jumpTarget = QuranSearchQuery.Juz(15),
            )
        )

        composeRule.onNodeWithText(str(R.string.quran_browse_no_matches)).assertDoesNotExist()
        composeRule.onNodeWithText(str(R.string.quran_browse_open_juz, 15)).assertIsDisplayed()
    }

    // ---- Loading and failure ----

    @Test
    fun `a first load shows neither an empty list nor a failure`() {
        render(QuranBrowseUiState(isLoading = true))

        composeRule.onNodeWithText(str(R.string.quran_browse_no_matches)).assertDoesNotExist()
    }

    @Test
    fun `a failed load is reported instead of an empty index`() {
        render(
            QuranBrowseUiState(
                isLoading = false,
                error = UiError(message = R.string.quran_browse_load_failed),
            )
        )

        composeRule.onNodeWithText(str(R.string.quran_browse_no_matches)).assertDoesNotExist()
        composeRule.onNodeWithText(str(R.string.quran_browse_load_failed)).assertIsDisplayed()
    }

    @Test
    fun `going back is the caller's business`() {
        render(loaded)

        composeRule.onNodeWithContentDescription(str(R.string.cd_back)).performClick()

        assertThat(wentBack).isTrue()
    }

    /**
     * A juz's heading joins its rows' card with no gap. A clickable card under 48dp is padded
     * out to a 48dp touch target, centred, so a 44dp heading left a 2dp band of the screen's
     * background under it — a thin dark line between heading and rows in the dark theme.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a juz heading meets its rows with no gap`() {
        render(loaded)

        listOf(1 to browseCellTag(1, 1), 2 to browseCellTag(2, 142)).forEach { (juz, firstRow) ->
            val heading = header(juz).fetchSemanticsNode().boundsInRoot
            val row = composeRule.onNodeWithTag(firstRow).fetchSemanticsNode().boundsInRoot
            assertWithMessage("gap under juz $juz's heading, px")
                .that(row.top - heading.bottom).isEqualTo(0f)
        }
    }

    // ---- Phone and tablet ----

    @Test
    @Config(qualifiers = "w840dp-h1200dp")
    fun `a tablet sets each juz's rows two to a line under a full-width header`() {
        render(loaded)

        val fatiha = composeRule.onNodeWithText("Al-Fatiha").fetchSemanticsNode().boundsInRoot
        val baqara = composeRule.onNodeWithText("Al-Baqara").fetchSemanticsNode().boundsInRoot
        assertThat(baqara.top).isEqualTo(fatiha.top)
        assertThat(baqara.left).isAtLeast(fatiha.right)
        // The header spans both columns.
        val headerBounds = header(1).fetchSemanticsNode().boundsInRoot
        assertThat(headerBounds.left).isAtMost(fatiha.left)
        assertThat(headerBounds.right).isAtLeast(baqara.right)
    }

    /**
     * On a tablet the two rows of a line are one height, so the line reads as one band and both
     * tap targets (and the selected highlight) fill it — a full surah row beside a slim
     * "continued" one used to stop a line short. Nothing may be cut to get there: every text in
     * every cell is checked for dropped or ellipsized lines, over all 30 juz.
     */
    @Test
    @Config(qualifiers = "w840dp-h1200dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a tablet line's two rows are one height and nothing in them is cut`() =
        assertTabletLinesEvenAndUncut()

    /** The same at large text, where more meta lines wrap and the pairs differ the most. */
    @Test
    @Config(qualifiers = "w840dp-h1200dp", fontScale = 1.3f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a tablet line's two rows stay one height at large text`() =
        assertTabletLinesEvenAndUncut()

    private fun assertTabletLinesEvenAndUncut() {
        render(loaded)

        val uneven = mutableListOf<String>()
        loaded.sections.forEach { section ->
            list().performScrollToKey("juz_rows_${section.juz}")
            section.segments.chunked(2).filter { it.size == 2 }.forEach { (a, b) ->
                val tagA = browseCellTag(a.surahNumber, a.firstAyah)
                val tagB = browseCellTag(b.surahNumber, b.firstAyah)
                val left = composeRule.onNodeWithTag(tagA).fetchSemanticsNode().boundsInRoot
                val right = composeRule.onNodeWithTag(tagB).fetchSemanticsNode().boundsInRoot
                assertThat(right.top).isEqualTo(left.top)
                if (left.height != right.height) {
                    uneven += "juz ${section.juz}: $tagA ${left.height} vs $tagB ${right.height}"
                }
                listOf(tagA, tagB).forEach { tag ->
                    composeRule.onAllNodes(
                        hasAnyAncestor(hasTestTag(tag)),
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes()
                        .filter { SemanticsActions.GetTextLayoutResult in it.config }
                        .forEach { node ->
                            // Dropped, ellipsized or cut-off lines. (Not `assertNotClipped`'s
                            // line-right check: a centred right-to-left name is laid out in a
                            // paragraph wider than its box, so that check misfires on it.)
                            val text = node.config[SemanticsProperties.Text].joinToString("")
                            val layout = node.textLayout()
                            assertWithMessage("$tag '$text': lines dropped")
                                .that(layout.multiParagraph.didExceedMaxLines).isFalse()
                            assertWithMessage("$tag '$text': too tall")
                                .that(layout.didOverflowHeight).isFalse()
                            (0 until layout.lineCount).forEach { line ->
                                assertWithMessage("$tag '$text': line $line ellipsized")
                                    .that(layout.isLineEllipsized(line)).isFalse()
                            }
                            assertWithMessage("$tag '$text': cut off by its cell")
                                .that(node.boundsInRoot.bottom)
                                .isAtMost(composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.bottom + 0.5f)
                        }
                }
            }
        }
        assertWithMessage("tablet lines whose two rows differ in height").that(uneven).isEmpty()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
    // Real text measurement: the legacy mode's fake font measures every string as one line.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a small phone at large text clips nothing`() {
        render(loaded)
        val rootWidth = composeRule.onNodeWithTag(ScreenTags.QuranSurahList)
            .fetchSemanticsNode().boundsInRoot.right

        listOf(
            "Al-Baqara",
            "verses 1–141 of 286 · pages\u00A02–21",
            str(R.string.quran_home_juz_indicator, 1),
        ).forEach { text ->
            val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            assertNotClipped(text, node)
            assertThat(node.boundsInRoot.right).isAtMost(rootWidth)
        }
        composeRule.onNodeWithContentDescription(str(R.string.quran_browse_about_surah, "Al-Baqara"))
            .assertTouchHeightIsEqualTo(48.dp)
            .assertTouchWidthIsEqualTo(48.dp)
            .fetchSemanticsNode().boundsInRoot.right.let { assertThat(it).isAtMost(rootWidth) }

        scrollTo("2:253–286")
        listOf(
            str(R.string.quran_browse_surah_continued, "Al-Baqara"),
            "2:253–286",
            "pages\u00A042–49",
        ).forEach { text ->
            val node = composeRule.onAllNodesWithText(text, useUnmergedTree = true)
                .fetchSemanticsNodes().last()
            assertNotClipped(text, node)
        }
    }
}
