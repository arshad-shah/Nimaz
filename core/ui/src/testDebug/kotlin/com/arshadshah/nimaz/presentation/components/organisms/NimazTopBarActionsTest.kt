package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.ui.test.assertIsNotEnabled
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

/** U22: a top bar shows at most two icons; the rest are in ⋮ with their labels. */
@RunWith(RobolectricTestRunner::class)
class NimazTopBarActionsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val tapped = mutableListOf<String>()

    private fun action(name: String, enabled: Boolean = true, destructive: Boolean = false) =
        NimazMenuAction(
            text = name,
            icon = when (name) {
                "Search" -> Icons.Default.Search
                "Bookmarks" -> Icons.Default.Bookmark
                "Delete" -> Icons.Default.Delete
                else -> Icons.Default.Sort
            },
            onClick = { tapped += name },
            enabled = enabled,
            destructive = destructive,
        )

    @Test
    fun `two actions are both icons and there is no overflow`() {
        composeRule.setThemedContent {
            Row { NimazTopBarActions(listOf(action("Search"), action("Bookmarks"))) }
        }

        composeRule.onNodeWithContentDescription("Search").performClick()
        composeRule.onNodeWithContentDescription("Bookmarks").performClick()
        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
        assertThat(tapped).containsExactly("Search", "Bookmarks").inOrder()
    }

    @Test
    fun `three or more keep the first as an icon and put the rest in the menu`() {
        composeRule.setThemedContent {
            Row {
                NimazTopBarActions(
                    listOf(
                        action("Search"),
                        action("Bookmarks"),
                        action("Sort", enabled = false),
                        action("Delete", destructive = true),
                    )
                )
            }
        }

        composeRule.onNodeWithContentDescription("Search").assertExists()
        composeRule.onNodeWithContentDescription("Bookmarks").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sort").assertExists()
        composeRule.onNodeWithText("Delete").assertExists()
        composeRule.onNodeWithText("Bookmarks").performClick()
        composeRule.waitForIdle()

        // The menu closed itself before running the action.
        composeRule.onNodeWithText("Delete").assertDoesNotExist()
        assertThat(tapped).containsExactly("Bookmarks")
    }

    @Test
    fun `a disabled menu action cannot be run`() {
        composeRule.setThemedContent {
            NimazOverflowMenu(actions = listOf(action("Sort", enabled = false), action("Delete")))
        }

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sort").performClick()
        composeRule.onNodeWithText("Delete").performClick()

        assertThat(tapped).containsExactly("Delete")
    }

    @Test
    fun `an empty list draws nothing`() {
        composeRule.setThemedContent { Row { NimazTopBarActions(emptyList()) } }

        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
    }
}
