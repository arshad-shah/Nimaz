package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazSettingsItemTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `renders title and subtitle with icon`() {
        composeRule.setThemedContent {
            NimazSettingsItem(
                title = "Calculation Method",
                subtitle = "Prayer settings",
                icon = Icons.Default.Notifications,
                tintIcon = true
            )
        }

        composeRule.onNodeWithText("Calculation Method").assertExists()
        composeRule.onNodeWithText("Prayer settings").assertExists()
    }

    @Test
    fun `falls back to value when subtitle is null`() {
        composeRule.setThemedContent {
            NimazSettingsItem(
                title = "High Latitude Method",
                value = "Middle of the Night"
            )
        }

        composeRule.onNodeWithText("Middle of the Night").assertExists()
    }

    @Test
    fun `onClick fires when clicked`() {
        var clicked = false
        composeRule.setThemedContent {
            NimazSettingsItem(
                title = "Navigate",
                onClick = { clicked = true },
                showArrow = true
            )
        }

        composeRule.onNodeWithText("Navigate").performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun `toggle row invokes onCheckedChange with inverted value`() {
        var newValue: Boolean? = null
        composeRule.setThemedContent {
            NimazSettingsItem(
                title = "Haptic Feedback",
                checked = true,
                onCheckedChange = { newValue = it }
            )
        }

        composeRule.onNodeWithText("Haptic Feedback").performClick()
        assertThat(newValue).isFalse()
    }

    @Test
    fun `trailing content is rendered`() {
        composeRule.setThemedContent {
            NimazSettingsItem(
                title = "Custom",
                trailingContent = { Text("TrailingMarker") }
            )
        }

        composeRule.onNodeWithText("TrailingMarker").assertIsDisplayed()
    }

    @Test
    fun `a switch row is announced as one switch that says on or off`() {
        var checked by mutableStateOf(true)
        composeRule.setThemedContent {
            NimazSettingsItem(
                title = "Haptic Feedback",
                subtitle = "Vibration on taps",
                checked = checked,
                onCheckedChange = { checked = it }
            )
        }

        // The row itself is the control: role Switch, state On, and its label is the title.
        val row = composeRule.onNode(isToggleable() and hasText("Haptic Feedback"), useUnmergedTree = false)
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        row.assertIsOn()
        // Exactly one toggleable node: the switch graphic must not be a second control.
        composeRule.onAllNodes(isToggleable()).assertCountEquals(1)

        row.performClick()
        composeRule.onNode(isToggleable()).assertIsOff()
    }

    @Test
    fun `a disabled switch row cannot be toggled`() {
        var changes = 0
        composeRule.setThemedContent {
            NimazSettingsItem(
                title = "Vibrate",
                checked = false,
                enabled = false,
                onCheckedChange = { changes++ }
            )
        }

        composeRule.onNode(isToggleable()).assertIsNotEnabled()
        composeRule.onNode(isToggleable()).performClick()
        composeRule.onNodeWithText("Vibrate").performClick()
        assertThat(changes).isEqualTo(0)
    }
}
