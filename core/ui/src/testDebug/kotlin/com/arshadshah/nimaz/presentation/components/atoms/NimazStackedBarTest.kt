package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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

    @Test
    fun `every parameter can be given, and a change in any of them redraws the bar`() {
        var segments by mutableStateOf(listOf(NimazBarSegment(3, Color.Green, "On time")))
        var height by mutableStateOf(10.dp)
        var track by mutableStateOf(Color.LightGray)
        var description by mutableStateOf<String?>(null)
        composeRule.setThemedContent {
            NimazStackedBar(
                segments = segments,
                modifier = Modifier.fillMaxWidth(),
                height = height,
                trackColor = track,
                contentDescription = description,
            )
        }
        composeRule.onNodeWithContentDescription("On time 3").assertIsDisplayed()

        segments = listOf(NimazBarSegment(4, Color.Green, "On time"), NimazBarSegment(1, Color.Gray, "Not prayed"))
        composeRule.onNodeWithContentDescription("On time 4, Not prayed 1").assertIsDisplayed()

        height = 6.dp
        track = Color.DarkGray
        description = "Fajr"
        composeRule.onNodeWithContentDescription("Fajr").assertIsDisplayed()
    }

    @Test
    fun `a parent recomposing with the same figures leaves the bar as it was`() {
        val segments = listOf(NimazBarSegment(2, Color.Green, "On time"))
        var tick by mutableIntStateOf(0)
        composeRule.setThemedContent {
            Text("tick $tick")
            NimazStackedBar(segments = segments)
        }
        tick++
        composeRule.onNodeWithText("tick 1").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("On time 2").assertIsDisplayed()
    }
}
