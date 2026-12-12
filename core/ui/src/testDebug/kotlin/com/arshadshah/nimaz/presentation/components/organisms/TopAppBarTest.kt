package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
class TopAppBarTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    // ── NimazTopAppBar ─────────────────────────────────────────────────────

    @Test
    fun `renders title`() {
        composeRule.setThemedContent {
            NimazTopAppBar(title = "Nimaz")
        }

        composeRule.onNodeWithText("Nimaz").assertExists()
    }

    @Test
    fun `renders subtitle when provided`() {
        composeRule.setThemedContent {
            NimazTopAppBar(
                title = "Nimaz",
                subtitle = "Next: Dhuhr at 12:30 PM"
            )
        }

        composeRule.onNodeWithText("Nimaz").assertExists()
        composeRule.onNodeWithText("Next: Dhuhr at 12:30 PM").assertExists()
    }

    @Test
    fun `does not render subtitle when null`() {
        composeRule.setThemedContent {
            NimazTopAppBar(
                title = "Nimaz",
                subtitle = null
            )
        }

        composeRule.onNodeWithText("Next: Dhuhr at 12:30 PM").assertDoesNotExist()
    }

    @Test
    fun `renders actions content`() {
        composeRule.setThemedContent {
            NimazTopAppBar(
                title = "Nimaz",
                actions = { Text("ActionLabel") }
            )
        }

        composeRule.onNodeWithText("ActionLabel").assertExists()
    }

    // ── NimazBackTopAppBar ─────────────────────────────────────────────────

    @Test
    fun `back bar renders title and back button`() {
        composeRule.setThemedContent {
            NimazBackTopAppBar(
                title = "Settings",
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Settings").assertExists()
        // Back icon contentDescription is the localized "Back"
        composeRule.onNodeWithContentDescription("Back").assertExists()
    }

    @Test
    fun `back button click fires onBackClick`() {
        var backClicked = false
        composeRule.setThemedContent {
            NimazBackTopAppBar(
                title = "Settings",
                onBackClick = { backClicked = true }
            )
        }

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertThat(backClicked).isTrue()
    }

    @Test
    fun `back bar renders subtitle when provided`() {
        composeRule.setThemedContent {
            NimazBackTopAppBar(
                title = "Settings",
                onBackClick = {},
                subtitle = "Customize your experience"
            )
        }

        composeRule.onNodeWithText("Customize your experience").assertExists()
    }

    /**
     * A screen passes an actions lambda whose menu is hidden while there is nothing to act on
     * (Saved with no bookmarks). The pill still drew: a 4dp sliver, 48dp tall, at the bar's end,
     * which read on a device as a scrollbar thumb beside the title (#778).
     */
    @Test
    fun `an actions slot that draws nothing leaves no pill behind`() {
        composeRule.setThemedContent {
            NimazBackTopAppBar(title = "Saved", onBackClick = {}, actions = {})
        }

        composeRule.onAllNodesWithTag(NimazTopAppBarActionsTag, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .forEach { assertThat(it.layoutInfo.isPlaced && it.size.width > 0).isFalse() }
    }

    @Test
    fun `an actions slot with a button keeps its pill`() {
        composeRule.setThemedContent {
            NimazBackTopAppBar(
                title = "Saved",
                onBackClick = {},
                actions = { Text("Edit", modifier = Modifier.size(48.dp)) },
            )
        }

        composeRule.onNodeWithTag(NimazTopAppBarActionsTag, useUnmergedTree = true).assertIsDisplayed()
    }
}
