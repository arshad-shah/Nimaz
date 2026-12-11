package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazDividerTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `divider renders with defaults`() {
        composeRule.setThemedContent {
            NimazDivider(modifier = Modifier.testTag("divider"))
        }
        composeRule.onNodeWithTag("divider").assertExists()
    }

    @Test
    fun `divider renders with custom thickness and alpha`() {
        composeRule.setThemedContent {
            NimazDivider(
                modifier = Modifier.testTag("divider2"),
                thickness = 2.dp,
                alpha = 0.8f
            )
        }
        composeRule.onNodeWithTag("divider2").assertExists()
    }

    @Test
    fun `horizontal divider is as tall as its thickness`() {
        composeRule.setThemedContent {
            NimazDivider(modifier = Modifier.testTag("h"), thickness = 2.dp)
        }
        composeRule.onNodeWithTag("h").assertHeightIsEqualTo(2.dp)
    }

    @Test
    fun `vertical divider is as wide as its thickness and fills the bounded height`() {
        composeRule.setThemedContent {
            Row(modifier = Modifier.height(36.dp)) {
                NimazVerticalDivider(modifier = Modifier.testTag("v"), thickness = 1.dp, alpha = 0.5f)
            }
        }
        composeRule.onNodeWithTag("v")
            .assertWidthIsEqualTo(1.dp)
            .assertHeightIsEqualTo(36.dp)
    }

    @Test
    fun `vertical divider honours an explicit height`() {
        composeRule.setThemedContent {
            NimazVerticalDivider(modifier = Modifier.height(24.dp).testTag("v2"), thickness = 3.dp)
        }
        composeRule.onNodeWithTag("v2")
            .assertWidthIsEqualTo(3.dp)
            .assertHeightIsEqualTo(24.dp)
    }
}
