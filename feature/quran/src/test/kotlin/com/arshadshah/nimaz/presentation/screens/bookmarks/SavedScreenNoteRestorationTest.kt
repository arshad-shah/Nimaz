package com.arshadshah.nimaz.presentation.screens.bookmarks

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.BookmarkType
import com.arshadshah.nimaz.domain.model.SavedKind
import com.arshadshah.nimaz.domain.model.UnifiedBookmark
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.presentation.viewmodel.quran.BookmarkStatsUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.BookmarksUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.BookmarksViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A half-written note survives the activity being recreated (#741).
 *
 * `NoteEditorSheet` already kept its draft in `rememberSaveable`, but Saved decided whether the
 * sheet existed at all with a plain `remember` — so a rotation dropped the open target, the
 * sheet was never composed again, and the saved draft had nothing to show it.
 */
@RunWith(RobolectricTestRunner::class)
class SavedScreenNoteRestorationTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val bookmark = UnifiedBookmark(
        id = "quran_1",
        type = BookmarkType.QURAN,
        kinds = setOf(SavedKind.BOOKMARK),
        title = "Al-Baqarah 2:255",
        subtitle = "a subtitle",
        arabicText = "نص",
        createdAt = 1_000,
        note = null,
        color = null,
        surahNumber = 2,
        ayahNumber = 255,
        hadithBookId = null,
        hadithNumber = null,
        duaId = null,
    )

    private val viewModel: BookmarksViewModel = mockk(relaxed = true) {
        every { bookmarksState } returns MutableStateFlow(
            BookmarksUiState(
                isLoading = false,
                allBookmarks = listOf(bookmark),
                filteredBookmarks = listOf(bookmark),
            )
        )
        every { statsState } returns MutableStateFlow(BookmarkStatsUiState(totalBookmarks = 1))
    }

    @Test
    fun `the note editor and its draft survive a recreation`() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            MaterialTheme {
                SavedScreen(
                    onNavigateBack = {},
                    onNavigateToQuranAyah = { _, _ -> },
                    onNavigateToHadith = { _, _ -> },
                    onNavigateToDua = {},
                    viewModel = viewModel,
                )
            }
        }

        // The card's Edit note, from its swipe tray (as TalkBack reaches it).
        runCardAction(str(R.string.edit_note))
        // The editor's field, not Saved's search box.
        val noteField =
            hasSetTextAction() and !hasContentDescription(str(R.string.bookmarks_search_placeholder))
        composeRule.onNode(noteField).performTextInput("Recite before sleeping")

        restoration.emulateSavedInstanceStateRestore()

        // Was: no editor at all after the restore — the reflection was gone without a prompt.
        composeRule.onNode(noteField).assertTextContains("Recite before sleeping")
    }

    private fun runCardAction(label: String) {
        val matcher = androidx.compose.ui.test.SemanticsMatcher("has custom action $label") { node ->
            node.config.getOrElse(androidx.compose.ui.semantics.SemanticsActions.CustomActions) { emptyList() }
                .any { it.label == label }
        }
        val actions = composeRule.onNode(matcher).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.CustomActions]
        composeRule.runOnIdle { actions.single { it.label == label }.action() }
        composeRule.waitForIdle()
    }

}
