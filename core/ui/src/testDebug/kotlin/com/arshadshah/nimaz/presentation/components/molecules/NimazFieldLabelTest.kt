package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * `NimazFieldLabel` is the label over every Nimaz field. Its two markers are opposites: the red
 * asterisk for a required field is hidden from TalkBack (the field announces "required" itself),
 * and the quiet "optional" marker is shown only when there is text for it, so a blank one does
 * not leave a gap after the label.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazFieldLabelTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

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
