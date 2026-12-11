package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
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
 * The two overloads PR D split `NimazSettingsItem` into: a plain row, and a toggle row whose
 * `checked` and `onCheckedChange` are non-null, so a switch can no longer be half-configured.
 * Each is exercised with every optional parameter set, and with none.
 */
@RunWith(RobolectricTestRunner::class)
class NimazSettingsItemOverloadsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `the toggle overload reports its state and flips it`() {
        var flipped: Boolean? = null
        composeRule.setThemedContent {
            Column {
                NimazSettingsItem(
                    title = "Adhan", checked = true, onCheckedChange = { flipped = it },
                    modifier = Modifier.testTag("on"), subtitle = "Plays at prayer time",
                    icon = Icons.Default.Notifications, iconTint = Color.Red, iconBackground = Color.Gray,
                    tintIcon = true, value = "On", enabled = true,
                )
                NimazSettingsItem(title = "Vibrate", checked = false, onCheckedChange = {}, modifier = Modifier.testTag("off"))
                NimazSettingsItem(title = "Locked", checked = false, onCheckedChange = {}, enabled = false, modifier = Modifier.testTag("locked"))
            }
        }
        composeRule.onNodeWithTag("on", useUnmergedTree = false).assertIsOn()
        composeRule.onNodeWithTag("off").assertIsOff()
        composeRule.onNodeWithTag("locked").assertIsNotEnabled()
        composeRule.onNodeWithTag("on").performClick()
        assertThat(flipped).isFalse()
    }

    @Test
    fun `the plain overload shows value, arrow and trailing content, and clicks`() {
        var clicks = 0
        composeRule.setThemedContent {
            Column {
                NimazSettingsItem(
                    title = "Language", subtitle = "App language", icon = Icons.Default.Notifications,
                    iconTint = Color.Blue, iconBackground = Color.LightGray, tintIcon = true,
                    value = "English", onClick = { clicks++ }, showArrow = true, enabled = true,
                )
                NimazSettingsItem(title = "With trailing", trailingContent = { Text("custom") })
                NimazSettingsItem(title = "Disabled", onClick = {}, enabled = false, modifier = Modifier.testTag("dis"))
                NimazSettingsItem(title = "Bare")
            }
        }
        composeRule.onNodeWithText("English").assertIsDisplayed()
        composeRule.onNodeWithText("custom").assertIsDisplayed()
        composeRule.onNodeWithText("Bare").assertIsDisplayed()
        composeRule.onNodeWithText("Language").performClick()
        assertThat(clicks).isEqualTo(1)
    }
}
