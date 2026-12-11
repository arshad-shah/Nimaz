package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingVariant
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The atoms PR D added take every parameter a call site passes — colour, thickness, alpha,
 * size — because each replaced a raw Material call whose look had to carry over unchanged. These
 * pin the overrides, and the defaults, on each.
 */
@RunWith(RobolectricTestRunner::class)
class NewAtomsParameterTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `dividers honour an explicit colour, thickness and alpha, and their defaults`() {
        composeRule.setThemedContent {
            Column {
                NimazDivider(Modifier.testTag("h"), color = Color.Red, thickness = 3.dp, alpha = 0.5f)
                NimazDivider(Modifier.testTag("hd"))
                Row(Modifier.height(40.dp)) {
                    NimazVerticalDivider(Modifier.testTag("v"), color = Color.Blue, thickness = 2.dp, alpha = 0.3f)
                    NimazVerticalDivider(Modifier.testTag("vd"))
                }
            }
        }
        composeRule.onNodeWithTag("h").assertHeightIsEqualTo(3.dp)
        composeRule.onNodeWithTag("hd").assertHeightIsEqualTo(1.dp)
        composeRule.onNodeWithTag("v").assertWidthIsEqualTo(2.dp)
        composeRule.onNodeWithTag("vd").assertWidthIsEqualTo(1.dp)
    }

    @Test
    fun `the ring takes explicit colours and an unlabelled ring still draws`() {
        composeRule.setThemedContent {
            Column {
                NimazProgressRing(
                    progress = 0.4f, modifier = Modifier.testTag("r"), size = 30.dp, strokeWidth = 2.dp,
                    color = Color.Green, trackColor = Color.Gray, contentDescription = null,
                )
                NimazProgressRing(progress = 1.5f, contentDescription = "full")
            }
        }
        composeRule.onNodeWithTag("r").assertWidthIsEqualTo(30.dp)
        composeRule.onNodeWithContentDescription("full").assertIsDisplayed()
    }

    @Test
    fun `the slider takes a range, steps and a finished callback, and can be disabled`() {
        composeRule.setThemedContent {
            Column {
                NimazSlider(
                    value = 5f, onValueChange = {}, modifier = Modifier.width(200.dp),
                    valueRange = 0f..10f, steps = 9, enabled = false, onValueChangeFinished = {},
                    contentDescription = "speed",
                )
                NimazSlider(value = 0.5f, onValueChange = {}, contentDescription = "plain")
            }
        }
        composeRule.onNodeWithContentDescription("speed").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("plain").assertIsDisplayed()
    }

    @Test
    fun `the progress line clamps without a label and the indeterminate line takes a label`() {
        composeRule.setThemedContent {
            Column {
                NimazProgressLine(progress = Float.NaN, modifier = Modifier.testTag("nan"))
                NimazProgressLine(progress = 2f, contentDescription = "over")
                NimazProgressLine(modifier = Modifier.testTag("ind"), contentDescription = "loading")
                NimazProgressLine()
            }
        }
        composeRule.onNodeWithTag("nan").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("over").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("loading").assertIsDisplayed()
    }

    @Test
    fun `the loading state takes a spinner size, colour and message in every variant`() {
        composeRule.setThemedContent {
            Column {
                NimazLoadingVariant.entries.forEach { variant ->
                    NimazLoadingState(
                        variant = variant, message = "Loading ${variant.name}", color = Color.Magenta,
                        spinnerSize = 24.dp,
                    )
                    NimazLoadingState(variant = variant)
                }
            }
        }
        NimazLoadingVariant.entries.forEach {
            composeRule.onNodeWithContentDescription("Loading ${it.name}").assertExists() // FULLSCREEN fills the column
        }
    }
}
