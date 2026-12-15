package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The COMPACT stepper: two side by side in a sheet on a 360dp phone — the reader's Go to sets
 * Verse beside Page — with a three-digit value whole between 40dp buttons that still take 48dp taps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class NimazNumberStepperCompactTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `two fit side by side on a 360dp phone, values whole between the buttons`() {
        val pages = mutableListOf<Int>()
        composeRule.setThemedContent {
            // A sheet's 20dp sides, and the 8dp gap between the two boxes.
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NimazNumberStepper(
                    value = 286, onValueChange = {}, label = "Verse", minValue = 1, maxValue = 286,
                    variant = NimazNumberStepperVariant.SPREAD, size = NimazNumberStepperSize.COMPACT,
                    modifier = Modifier.weight(1f),
                )
                NimazNumberStepper(
                    value = 603, onValueChange = { pages += it }, label = "Page", minValue = 1, maxValue = 604,
                    variant = NimazNumberStepperVariant.SPREAD, size = NimazNumberStepperSize.COMPACT,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val pagePlus = composeRule.onNodeWithContentDescription("Increase Page", substring = true)
        val bounds = pagePlus.getUnclippedBoundsInRoot()
        // Drawn at 40dp; NimazIconButton keeps the touch target at 48dp around it.
        assertThat((bounds.right - bounds.left).value).isAtLeast(40f)
        assertThat(bounds.right.value).isAtMost(340.5f)

        // The value sits between the buttons, not under them.
        val value = composeRule.onNodeWithText("603").getUnclippedBoundsInRoot()
        val pageMinus = composeRule.onNodeWithContentDescription("Decrease Page", substring = true)
            .getUnclippedBoundsInRoot()
        assertThat(value.left.value).isAtLeast(pageMinus.right.value - 0.5f)
        assertThat(value.right.value).isAtMost(bounds.left.value + 0.5f)

        pagePlus.performClick()
        assertThat(pages).containsExactly(604)
    }

    @Test
    fun `a compact pill is inset less, because its buttons already are`() {
        assertThat(NimazNumberStepperDefaults.pillPadding(NimazNumberStepperSize.COMPACT))
            .isEqualTo(NimazNumberStepperDefaults.CompactPillPadding)
        assertThat(NimazNumberStepperDefaults.pillPadding(NimazNumberStepperSize.SMALL))
            .isEqualTo(NimazNumberStepperDefaults.PillPadding)
        assertThat(NimazNumberStepperSize.COMPACT.buttonSize).isEqualTo(40.dp)
    }
}
