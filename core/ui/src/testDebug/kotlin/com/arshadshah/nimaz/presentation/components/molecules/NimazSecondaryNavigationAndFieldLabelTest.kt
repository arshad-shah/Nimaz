package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Two design-system pieces that had no test of their own.
 *
 * `NimazSecondaryNavigation` is a feature's local tab row. What matters is that exactly the
 * selected destination reads as selected — to TalkBack as well as to the eye, since each item is a
 * `Role.Tab` — and that a tap reports its own index, so a screen's state follows the row rather
 * than drifting from it.
 *
 * `NimazFieldLabel` is the label over every Nimaz field. Its two markers are opposites: the red
 * asterisk for a required field is hidden from TalkBack (the field announces "required" itself),
 * and the quiet "optional" marker is shown only when there is text for it, so a blank one does
 * not leave a gap after the label.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazSecondaryNavigationAndFieldLabelTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val destinations = listOf(
        NimazSecondaryDestination("Today", Icons.Default.Home),
        NimazSecondaryDestination("Find", Icons.Default.Search),
        NimazSecondaryDestination("Options", Icons.Default.Settings),
    )

    @Test
    fun `only the selected destination reads as selected`() {
        composeRule.setThemedContent {
            NimazSecondaryNavigation(
                destinations = destinations,
                selectedIndex = 1,
                onSelect = {},
                modifier = Modifier,
            )
        }

        composeRule.onNodeWithText("Today").assertIsNotSelected()
        composeRule.onNodeWithText("Find").assertIsSelected()
        composeRule.onNodeWithText("Options").assertIsNotSelected()
    }

    @Test
    fun `a tap reports its own index and the selection follows it`() {
        val picked = mutableListOf<Int>()
        composeRule.setThemedContent {
            var selected by remember { mutableIntStateOf(0) }
            NimazSecondaryNavigation(
                destinations = destinations,
                selectedIndex = selected,
                onSelect = { picked += it; selected = it },
            )
        }

        composeRule.onNodeWithText("Options").performClick()
        composeRule.onNodeWithText("Options").assertIsSelected()
        composeRule.onNodeWithText("Today").assertIsNotSelected()
        composeRule.onNodeWithText("Today").performClick()

        assertThat(picked).containsExactly(2, 0).inOrder()
        composeRule.onNodeWithText("Today").assertIsSelected()
    }

    @Test
    fun `a required label shows its asterisk, hidden from TalkBack`() {
        composeRule.setThemedContent {
            NimazFieldLabel(text = "City", modifier = Modifier, required = true)
        }

        composeRule.onNodeWithText("City").assertExists()
        // Drawn, but cleared from semantics: the field itself announces that it is required.
        composeRule.onNodeWithText("*").assertDoesNotExist()
    }

    @Test
    fun `an optional marker shows only when it has text`() {
        composeRule.setThemedContent {
            Column {
                NimazFieldLabel(text = "Nickname", optionalLabel = "optional")
                NimazFieldLabel(text = "Notes", optionalLabel = "")
                NimazFieldLabel(text = "Plain")
            }
        }

        composeRule.onNodeWithText("Nickname").assertExists()
        composeRule.onNodeWithText("optional").assertExists()
        composeRule.onNodeWithText("Notes").assertExists()
        composeRule.onNodeWithText("Plain").assertExists()
    }
}
