package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.LineType
import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaLine
import com.arshadshah.nimaz.domain.model.QaidaLineContent
import com.arshadshah.nimaz.domain.model.TokenType
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A lesson's lines, as the printed page lays them out. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h1600dp")
class QaidaLessonLinesTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun cell(id: Int, arabic: String, translit: String) = QaidaCell(
        id, 1, 1, id, arabic, translit, TokenType.SYLLABLE, "k$id", "", null, null, null,
    )

    private fun line(id: Int, type: LineType, instruction: String?, cells: List<QaidaCell>) =
        QaidaLineContent(QaidaLine(id, 1, id, type, instruction, null, id), cells)

    private val lines = listOf(
        line(1, LineType.HEADING, "Read these slowly", emptyList()),
        line(2, LineType.EXAMPLE, "Compare these two", listOf(cell(1, "مَدّ", "madd"), cell(2, "شَدّ", "shadd"))),
        line(3, LineType.PRACTICE, null, listOf(cell(3, "بَ", "ba"))),
    )

    private fun show(state: QaidaLinesState = QaidaLinesState(), onTap: (QaidaCell) -> Unit = {}, onPlay: (Int) -> Unit = {}) {
        composeRule.setThemedContent {
            LazyColumn {
                qaidaLessonLines(lines, state, onTap, onPlay, instruction = { it.instructionEnglish })
            }
        }
    }

    @Test
    fun `a heading line is its instruction and a cell line shows its own`() {
        show()
        composeRule.onNodeWithText("Read these slowly").assertExists()
        composeRule.onNodeWithText("Compare these two").assertExists()
        composeRule.onNodeWithText("Line 2").assertExists()
        composeRule.onNodeWithText("Line 3").assertExists()
        composeRule.onNodeWithText("Line 1").assertDoesNotExist()
    }

    @Test
    fun `tapping a cell hands it to the screen`() {
        var tapped: QaidaCell? = null
        show(onTap = { tapped = it })
        composeRule.onNodeWithText("ba").performClick()
        assertThat(tapped?.id).isEqualTo(3)
    }

    @Test
    fun `play line is offered only when the lesson's recordings are ready`() {
        var played: Int? = null
        show(QaidaLinesState(audioReady = true), onPlay = { played = it })
        composeRule.onAllNodesWithContentDescription("Play line")[0].performClick()
        assertThat(played).isEqualTo(2)
    }

    @Test
    fun `no recordings, no play line`() {
        show(QaidaLinesState(audioReady = false))
        composeRule.onNodeWithText("Play line", substring = true).assertDoesNotExist()
    }

    @Test
    fun `columns follow the width, the longest word and the text size`() {
        val syllables = (1..6).map { cell(it, "بَ", "ba") }
        // Short syllables get the 72dp floor: four fit a 340dp line, so six take two rows — of
        // three each, not four and two.
        assertThat(qaidaLineColumns(340.dp, syllables, 1f)).isEqualTo(3)
        // …six on a tablet's wider pane.
        assertThat(qaidaLineColumns(600.dp, syllables, 1.3f)).isEqualTo(6)
        // …and never more columns than cells, never fewer than one.
        assertThat(qaidaLineColumns(340.dp, syllables.take(3), 1f)).isEqualTo(3)
        val longWord = listOf(cell(1, "مُسْتَقِرّْ", "mustaqirr"), cell(2, "ٱلْمُسْتَقِيمَ", "al-mustaqeema"))
        assertThat(qaidaLineColumns(340.dp, longWord, 1.3f)).isEqualTo(1)
        assertThat(qaidaLineColumns(40.dp, syllables, 1f)).isEqualTo(1)
        assertThat(qaidaLineColumns(340.dp, emptyList(), 1f)).isEqualTo(1)
    }

    @Test
    fun `rows are balanced, so no cell is left alone on a row`() {
        val six = (1..6).map { cell(it, "بَ", "ba") }
        // 420dp fits five 72dp cells: the six of "The Letters" used to wrap as five and one.
        assertThat(qaidaLineColumns(420.dp, six, 1f)).isEqualTo(3)
        // Seven where five fit: four and three, not five and two.
        assertThat(qaidaLineColumns(420.dp, (1..7).map { cell(it, "بَ", "ba") }, 1f)).isEqualTo(4)
        // Everything fits in one row: unchanged.
        assertThat(qaidaLineColumns(600.dp, six, 1f)).isEqualTo(6)
    }
}
