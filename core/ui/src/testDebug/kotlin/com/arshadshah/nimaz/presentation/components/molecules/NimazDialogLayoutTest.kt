package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A dialog on a tablet must not stretch across the screen, and a long body must scroll rather
 * than push the buttons off the bottom (U7).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-land")
class NimazDialogLayoutTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `a dialog on a tablet is at most 560dp wide`() {
        composeRule.setThemedContent {
            NimazDialog(title = "Delete 30 saved questions?", onDismiss = {}) {
                Text("This can't be undone.")
            }
        }

        // Bounds are relative to the dialog's own window, so the content's right edge is at most
        // the dialog's width. The old dialog was 92% of the screen: ~1,177dp here.
        val body = composeRule.onNodeWithText("This can't be undone.").getUnclippedBoundsInRoot()
        assertThat(body.right).isAtMost(560.dp)
    }

    @Test
    fun `thirty lines at double font size still leave the buttons on screen`() {
        composeRule.setThemedContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                NimazDialog(
                    title = "Delete 30 saved questions?",
                    onDismiss = {},
                    actions = {
                        NimazDialogCancelButton(onClick = {})
                        NimazDialogDestructiveButton(text = "Delete", onClick = {})
                    },
                ) {
                    repeat(30) { Text("what is sabr, question number $it") }
                }
            }
        }

        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertWidthIsAtLeast(1.dp)
    }

    @Test
    fun `an unwrapped body with no actions still scrolls and renders`() {
        composeRule.setThemedContent {
            NimazDialog(
                title = "Pick one",
                onDismiss = {},
                wrapContent = false,
                showCloseButton = false,
                accentColor = androidx.compose.ui.graphics.Color.Red,
                subtitle = "From the list",
            ) {
                repeat(40) { Text("Option $it") }
            }
        }

        composeRule.onNodeWithText("Pick one").assertIsDisplayed()
        composeRule.onNodeWithText("From the list").assertIsDisplayed()
        composeRule.onNodeWithText("Option 0").assertIsDisplayed()
    }

    @Test
    fun `confirm and info dialogs take their default labels from resources`() {
        composeRule.setThemedContent {
            NimazConfirmDialog(title = "Reset?", message = "Sure?", onConfirm = {}, onDismiss = {})
        }

        val context = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(com.arshadshah.nimaz.core.ui.R.string.cancel))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(com.arshadshah.nimaz.core.ui.R.string.dialog_confirm))
            .assertIsDisplayed()
    }
}
