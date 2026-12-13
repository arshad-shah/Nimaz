package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextRange
import com.arshadshah.nimaz.domain.model.TafseerHighlight
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TafseerHighlightableTextGesturesTest {
    @get:Rule val composeRule = createComponentComposeRule()
    private val text = "Mercy بسم الله Mercy and peace."
    private var created: Pair<Int, Int>? = null
    private var edited: Long? = null
    private var selected = -1 to -1
    private val clearToken = mutableStateOf(0)
    private val size = mutableStateOf(16f)

    private fun render(highlights: List<TafseerHighlight> = emptyList()) {
        composeRule.setThemedContent {
            TafseerHighlightableText(
                text = text, highlights = highlights,
                onSelectionChange = { start, end -> selected = start to end },
                onHighlightTapped = { edited = it.id },
                clearSelectionToken = clearToken.value,
                onHighlightSelection = { start, end -> created = start to end },
                textSize = size.value,
            )
        }
    }
    private fun select(start: Int, end: Int) {
        composeRule.onNodeWithText(text).performSemanticsAction(SemanticsActions.SetSelection) {
            assertThat(it(start, end, false)).isTrue()
        }
        composeRule.waitForIdle()
    }
    /** Taps the middle of the character at [offset], wherever the layout put it. */
    private fun tapAt(offset: Int) {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val box = layouts.first().getBoundingBox(offset)
        composeRule.onNodeWithText(text).performTouchInput { click(box.center) }
    }

    private fun highlight() {
        val action = composeRule.onNodeWithText(text).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions].single()
        composeRule.runOnIdle { assertThat(action.action()).isTrue() }
    }

    @Test fun `repeated phrase and reversed selection retain exact offsets`() {
        render()
        val start = text.lastIndexOf("Mercy")
        select(start + 5, start)
        assertThat(selected).isEqualTo(start to start + 5)
        highlight()
        assertThat(created).isEqualTo(start to start + 5)
        composeRule.waitForIdle()
        assertThat(selected).isEqualTo(-1 to -1)
    }

    @Test fun `existing highlight opens shared editor and copy stays available`() {
        render(listOf(TafseerHighlight(7, 1, "ibn_kathir_en", 0, 5, "#FDE68A", null, 0, 0)))
        select(0, 5)
        val config = composeRule.onNodeWithText(text).fetchSemanticsNode().config
        assertThat(config.contains(SemanticsActions.CopyText)).isTrue()
        assertThat(config.contains(SemanticsActions.SetText)).isFalse()
        highlight()
        assertThat(edited).isEqualTo(7L)
        assertThat(created).isNull()
    }

    @Test fun `mixed Arabic selection survives typography changes and clears explicitly`() {
        render()
        val start = text.indexOf("بسم")
        val end = text.indexOf(" Mercy")
        select(start, end)
        composeRule.runOnIdle { size.value = 22f }
        composeRule.onNodeWithText(text).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(start, end)))
        composeRule.runOnIdle { clearToken.value++ }
        composeRule.onNodeWithText(text).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange.Zero))
        assertThat(selected).isEqualTo(-1 to -1)
    }

    /**
     * A real tap, not a semantics selection: an unfocused field's first tap only takes focus and
     * reports no cursor, so a test that set the selection directly passed while the device did
     * nothing (#799).
     */
    @Test fun `a tap on a highlight opens it`() {
        render(listOf(TafseerHighlight(7, 1, "ibn_kathir_en", 0, 5, "#FDE68A", null, 0, 0)))
        tapAt(2)
        composeRule.waitForIdle()
        assertThat(edited).isEqualTo(7L)
        assertThat(created).isNull()
    }

    @Test fun `a tap on plain text opens nothing`() {
        render(listOf(TafseerHighlight(7, 1, "ibn_kathir_en", 0, 5, "#FDE68A", null, 0, 0)))
        tapAt(text.lastIndexOf("peace") + 2)
        composeRule.waitForIdle()
        assertThat(edited).isNull()
    }

    @Test fun `a cursor is let go, never left in the read-only field`() {
        render(listOf(TafseerHighlight(7, 1, "ibn_kathir_en", 0, 5, "#FDE68A", null, 0, 0)))
        select(20, 20)
        // A cursor in a read-only field is what raised the stray "Select all" bubble (#800).
        composeRule.onNodeWithText(text).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange.Zero))
    }

    @Test fun `a tap on either edge of a highlight counts`() {
        val mark = TafseerHighlight(7, 1, "ibn_kathir_en", 6, 9, "#FDE68A", null, 0, 0)
        assertThat(tappedHighlight(listOf(mark), 6)).isEqualTo(mark)
        assertThat(tappedHighlight(listOf(mark), 9)).isEqualTo(mark)
        assertThat(tappedHighlight(listOf(mark), 5)).isNull()
        assertThat(tappedHighlight(listOf(mark), 10)).isNull()
    }
}
