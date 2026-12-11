package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.domain.model.QuranStructureFixture
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuranJuzGridTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `renders juz medallions and names`() {
        composeRule.setThemedContent {
            JuzGrid(onNavigateToJuz = {}, juzHeadings = QuranStructureFixture.juzHeadings)
        }

        // Medallion numbers (Column is not lazy — all 30 compose).
        composeRule.onNodeWithText("1").assertExists()
        composeRule.onNodeWithText("2").assertExists()
        composeRule.onNodeWithText("5").assertExists()
        // Juz names — the opening words of each juz's first verse, from the data.
        composeRule.onNodeWithText("الٓمٓ").assertExists()   // juz 1 (2:1)
        composeRule.onNodeWithText("حمٓ").assertExists()     // juz 26 (46:1, a verse of its own)
    }

    /**
     * Each juz is named by the opening words of its first verse, as the shipped Qur'an text
     * prints them: the first two words, without the rub marker or pause marks — and juz 1 by
     * 2:1, الٓمٓ, as printed mushafs name it. Worked out here straight from the fixture's
     * exported text, not through the app's own helper, so it is a second opinion.
     */
    @Test
    fun `every juz is named by the first two words of its first verse`() {
        val expected = QuranStructureFixture.juzRows.associate { row ->
            row.juz to row.namingAyahOpening.split(Regex("\\s+"))
                .filter { token -> token.any { it.isLetter() } }
                .take(2)
                .joinToString(" ")
        }
        assertThat(expected).hasSize(30)
        assertThat(expected[1]).isEqualTo("الٓمٓ")

        composeRule.setThemedContent {
            JuzGrid(onNavigateToJuz = {}, juzHeadings = QuranStructureFixture.juzHeadings)
        }

        val shown = (1..30).associateWith { juz ->
            composeRule.onNodeWithTag(juzGridNameTag(juz), useUnmergedTree = true)
                .fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("")
        }
        val wrong = (1..30).filter { shown[it] != expected[it] }
            .map { "juz $it: shows '${shown[it]}', verse opens '${expected[it]}'" }
        assertWithMessage("juz names that disagree with the Qur'an text").that(wrong).isEmpty()
        // No rub marker, sajdah sign or pause mark (U+06D6–U+06DC) in any name.
        val marks = setOf('\u06DE', '\u06E9') + ('\u06D6'..'\u06DC')
        assertThat(shown.values.filter { name -> name.any { it in marks } }).isEmpty()
    }

    @Test
    fun `renders page range badges for a juz`() {
        composeRule.setThemedContent {
            JuzGrid(onNavigateToJuz = {})
        }

        // Page range renders as separate cutout badges. Juz 3 spans pages 42–61
        // (both > 30, so unambiguous vs. the 1..30 medallion numbers).
        composeRule.onNodeWithText("42").assertExists()
        composeRule.onNodeWithText("61").assertExists()
    }

    @Test
    fun `clicking a juz cell invokes onNavigateToJuz with its number`() {
        var navigatedTo = -1
        composeRule.setThemedContent {
            JuzGrid(onNavigateToJuz = { navigatedTo = it })
        }

        composeRule.onNodeWithText("3").performClick()
        assertThat(navigatedTo).isEqualTo(3)
    }

    @Test
    fun `renders with selected juz highlighted`() {
        composeRule.setThemedContent {
            JuzGrid(onNavigateToJuz = {}, selectedJuzNumber = 2)
        }

        // Selection only changes styling; the cell still renders its number.
        composeRule.onNodeWithText("2").assertExists()
    }

    @Test
    fun `renders with khatam active`() {
        composeRule.setThemedContent {
            JuzGrid(
                onNavigateToJuz = {},
                isKhatamActive = true,
                khatamReadAyahIds = setOf(1, 2, 3)
            )
        }

        composeRule.onNodeWithText("1").assertExists()
    }

    @Test
    fun `page range badges follow the active edition`() {
        // A 300-page edition: juz 2 can no longer start on the Madani page 22 (#325).
        val pagination = paginationOf(300)
        assertThat(pagination.juzStartPage(2)).isNotEqualTo(22)

        composeRule.setThemedContent {
            JuzGrid(onNavigateToJuz = {}, pagination = pagination)
        }

        // Page numbers repeat across the 30 cards (one juz's end page is often the next
        // one's start), so match on "at least one node" rather than exactly one.
        fun textCount(text: String) =
            composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size

        assertThat(textCount(pagination.juzStartPage(2).toString())).isAtLeast(1)
        assertThat(textCount("300")).isAtLeast(1)   // juz 30 ends the mushaf
        assertThat(textCount("604")).isEqualTo(0)   // …never the Madani total
    }
}
