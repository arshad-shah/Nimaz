package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.TafseerNoteItem
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.presentation.theme.NimazPalette
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The tafseer notes' card (#801, now [SavedItemCard] with a swipe tray) and the bar that
 * replaces the reader's bottom bar while words are selected (#798).
 */
@RunWith(RobolectricTestRunner::class)
class TafseerNotesCardsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val note = TafseerNoteItem(
        highlightId = 3, surahNumber = 1, ayahNumber = 2, sourceLabel = "Ibn Kathir",
        color = "#BBF7D0", note = "Gratitude for unseen favours", createdAt = 0, quote = "innumerable",
    )
    private var deleted = 0

    private fun hasCustomAction(label: String) = SemanticsMatcher("has custom action $label") { node ->
        node.config.getOrElse(SemanticsActions.CustomActions) { emptyList() }.any { it.label == label }
    }

    @Test
    fun `a note card carries its actions in the tray, Delete among them`() {
        composeRule.setThemedContent {
            TafseerSavedNoteCard(note, "Al-Fatiha", onOpen = {}, onEdit = {}, onDelete = { deleted++ })
        }

        val actions = composeRule.onNode(hasCustomAction(str(R.string.delete))).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        assertThat(actions.map { it.label }).containsExactly(
            str(R.string.tafseer_open_passage), str(R.string.edit_note), str(R.string.share), str(R.string.delete),
        ).inOrder()
        composeRule.runOnIdle { actions.last().action() }
        assertThat(deleted).isEqualTo(1)
    }

    /** The notes sheet already names the tafseer in its subtitle; the card said it again (#800). */
    @Test
    fun `the source is left out where the sheet already names it`() {
        composeRule.setThemedContent {
            TafseerSavedNoteCard(note, "Al-Fatiha", onOpen = {}, onEdit = {}, onDelete = {}, showSource = false)
        }

        composeRule.onNodeWithText("Ibn Kathir", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("innumerable").assertIsDisplayed()
    }

    /** Highlight colours are pastels: as an icon tint on their own 14% wash they vanished. */
    @Test
    fun `each highlight colour has a deep ink for its tile`() {
        assertThat(highlightInk("#BBF7D0")).isEqualTo(NimazPalette.Green600)
        assertThat(highlightInk("#fde68a")).isEqualTo(NimazPalette.Amber600)
        assertThat(highlightInk("#123456")).isEqualTo(NimazPalette.Amber600)
    }

    @Test
    fun `the selection bar says Highlight, or Edit highlight on an existing one`() {
        var highlighted = 0
        var cancelled = 0
        composeRule.setThemedContent {
            TafseerSelectionBar(editing = false, onHighlight = { highlighted++ }, onCancel = { cancelled++ })
        }

        composeRule.onNodeWithText(str(R.string.tafseer_highlight)).performClick()
        composeRule.onNodeWithText(str(R.string.cancel)).performClick()

        assertThat(highlighted).isEqualTo(1)
        assertThat(cancelled).isEqualTo(1)
    }

    @Test
    fun `on an existing highlight the bar offers to edit it`() {
        composeRule.setThemedContent {
            TafseerSelectionBar(editing = true, onHighlight = {}, onCancel = {})
        }

        composeRule.onNodeWithText(str(R.string.tafseer_edit_highlight)).assertIsDisplayed()
    }
}
