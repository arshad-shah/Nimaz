package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazStackedBarTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `it speaks each non-zero part, in order, when no description is given`() {
        composeRule.setThemedContent {
            NimazStackedBar(
                segments = listOf(
                    NimazBarSegment(20, Color.Green, "On time"),
                    NimazBarSegment(0, Color.Yellow, "Late"),
                    NimazBarSegment(2, Color.Gray, "Not prayed"),
                ),
            )
        }
        composeRule.onNodeWithContentDescription("On time 20, Not prayed 2").assertIsDisplayed()
    }

    @Test
    fun `a given description replaces the generated one`() {
        composeRule.setThemedContent {
            NimazStackedBar(
                segments = listOf(NimazBarSegment(5, Color.Green, "Fasted")),
                contentDescription = "Ramadan 1447",
            )
        }
        composeRule.onNodeWithContentDescription("Ramadan 1447").assertIsDisplayed()
    }

    @Test
    fun `an empty bar draws the track rather than failing on a zero weight`() {
        composeRule.setThemedContent {
            NimazStackedBar(
                segments = listOf(NimazBarSegment(0, Color.Green, "On time")),
                contentDescription = "empty",
            )
        }
        composeRule.onNodeWithContentDescription("empty").assertIsDisplayed()
    }
}
