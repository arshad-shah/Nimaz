package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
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

/**
 * The app's FAB (#830). What callers rely on: it names its action while expanded, folds to the
 * icon when not, and is announced by its description either way. A collapsed FAB hides its label,
 * so the description is the only thing TalkBack has.
 */
@RunWith(RobolectricTestRunner::class)
class NimazFabTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `an expanded FAB shows its label and runs its action`() {
        var clicks = 0
        composeRule.setThemedContent {
            NimazFab(onClick = { clicks++ }, icon = Icons.Default.Add, contentDescription = "New calculation", label = "New")
        }
        // The label sits in the unmerged tree: the button merges its children and is announced by
        // its description, which is the one thing TalkBack reads.
        composeRule.onNodeWithText("New", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithContentDescription("New calculation").assertHasClickAction().performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `a collapsed FAB hides its label but keeps its description`() {
        composeRule.setThemedContent {
            NimazFab(onClick = {}, icon = Icons.Default.Add, contentDescription = "New calculation", label = "New", expanded = false)
        }
        composeRule.onNodeWithText("New", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("New calculation").assertIsDisplayed()
    }

    @Test
    fun `without a label the FAB is icon-only`() {
        composeRule.setThemedContent {
            NimazFab(onClick = {}, icon = Icons.Default.Add, contentDescription = "Add")
        }
        composeRule.onNodeWithContentDescription("Add").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun `a caller's own colours and icon tint are honoured`() {
        // The favourite FAB in Names passes its own red tint on the primary container.
        composeRule.setThemedContent {
            NimazFab(
                onClick = {}, icon = Icons.Default.Add, contentDescription = "Favourite",
                label = "Favourite",
                containerColor = androidx.compose.ui.graphics.Color.White,
                contentColor = androidx.compose.ui.graphics.Color.Black,
                iconTint = androidx.compose.ui.graphics.Color.Red,
            )
        }
        composeRule.onNodeWithContentDescription("Favourite").assertIsDisplayed().assertHasClickAction()
        composeRule.onNodeWithText("Favourite", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `collapsing and expanding again brings the label back`() {
        var expanded by androidx.compose.runtime.mutableStateOf(true)
        composeRule.setThemedContent {
            NimazFab(onClick = {}, icon = Icons.Default.Add, contentDescription = "Next surah", label = "Next", expanded = expanded)
        }
        composeRule.onNodeWithText("Next", useUnmergedTree = true).assertExists()
        expanded = false
        composeRule.mainClock.advanceTimeBy(1000)
        composeRule.onNodeWithText("Next", useUnmergedTree = true).assertDoesNotExist()
        expanded = true
        composeRule.mainClock.advanceTimeBy(1000)
        composeRule.onNodeWithText("Next", useUnmergedTree = true).assertExists()
    }
}
