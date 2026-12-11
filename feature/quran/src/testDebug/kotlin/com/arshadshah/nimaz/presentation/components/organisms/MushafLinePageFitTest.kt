package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.toSize
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.model.MushafLineType
import com.arshadshah.nimaz.domain.model.MushafPageLayout
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.presentation.components.molecules.indoPak16Page3
import com.arshadshah.nimaz.presentation.screens.quran.QuranReaderScreen
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBookmarksUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranHomeUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReadingMode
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
 * A 16-line page shows all sixteen lines inside its frame, on a 411×891dp phone, in the reader.
 *
 * The page sized its text to the width only and scrolled whatever did not fit. Page 3 fitted
 * with a few dp to spare until the page bar above it grew, after which the sixteenth line sat
 * under the frame's foot — a page you have to scroll is not the printed page a hifz reader
 * relies on.
 */
@RunWith(RobolectricTestRunner::class)
// Real text measurement: the question is how tall sixteen lines of Arabic are.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MushafLinePageFitTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val viewModel: QuranViewModel = mockk(relaxed = true) {
        every { readerState } returns MutableStateFlow(
            QuranReaderUiState(
                isLoading = false,
                readingMode = ReadingMode.PAGE,
                mushafScript = MushafScript.INDOPAK_16,
                mushafPageLayoutCache = mapOf(3 to MushafPageLayout(page = 3, lines = indoPak16Page3)),
            )
        )
        every { bookmarksState } returns MutableStateFlow(QuranBookmarksUiState())
        every { audioState } returns MutableStateFlow(AudioState())
        every { homeState } returns MutableStateFlow(QuranHomeUiState())
    }

    /** Where a node really is, not clipped by the page it may be overflowing. */
    private fun SemanticsNode.unclipped(): Rect = Rect(positionInRoot, size.toSize())

    @Test
    fun `all sixteen lines of page 3 lie inside the page frame`() {
        composeRule.setThemedContent {
            QuranReaderScreen(surahNumber = null, pageNumber = 3, onNavigateBack = {}, viewModel = viewModel)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)

        val nodes = ArrayList<SemanticsNode>()
        fun walk(n: SemanticsNode) {
            nodes += n
            n.children.forEach(::walk)
        }
        walk(composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        fun text(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

        // The frame's foot: the page-number pill, which sits on the keyline under the text.
        val pill = nodes.filter { text(it) == "3" }.maxBy { it.unclipped().top }.unclipped()

        val lines = indoPak16Page3.filter { it.type == MushafLineType.AYAH }
        assertThat(lines).hasSize(16)
        val byText = nodes.groupBy { text(it) }
        lines.forEach { line ->
            // A line's words, matched by text; a word that repeats elsewhere on the page is
            // checked at every place it occurs, which only makes the check stricter.
            val bottom = line.words.flatMap { w -> byText[w.text].orEmpty() }.maxOf { it.unclipped().bottom }
            assertWithMessage("line ${line.lineNumber} ends at y=$bottom, below the top of the frame's foot at y=${pill.top}")
                .that(bottom).isAtMost(pill.top)
        }

        // And it fits by its own spacing, not by being drawn smaller: at this size the page has
        // room for all sixteen lines at full width, so nothing is scaled. (Scaling down is for
        // real overflow on short screens; it once ran here at 0.96 and visibly shrank the text.)
        val word = byText.getValue(lines.first().words.first().text).first()
        val coords = word.layoutInfo.coordinates
        val drawnWidth = coords.localToRoot(Offset(coords.size.width.toFloat(), 0f)).x -
            coords.localToRoot(Offset.Zero).x
        assertWithMessage("page drawn at ${drawnWidth / coords.size.width} of its size")
            .that(drawnWidth / coords.size.width).isWithin(0.001f).of(1f)
    }
}
