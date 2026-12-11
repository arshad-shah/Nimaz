package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The bare slider atom — the Qur'an player's scrubber and the track inside every settings slider.
 *
 * What the scrubber depends on is the split between [NimazSlider]'s two callbacks: the value
 * streams through `onValueChange` while the thumb moves, and the seek is committed once, in
 * `onValueChangeFinished`. A slider that dropped the second callback would leave the player
 * never seeking at all.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazSliderTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `setting the value reports it and then reports the drag finished`() {
        val events = mutableListOf<String>()
        composeRule.setThemedContent {
            NimazSlider(
                value = 0.2f,
                onValueChange = { events += "change:$it" },
                onValueChangeFinished = { events += "finished" },
                contentDescription = "Playback position",
            )
        }

        composeRule.onNodeWithContentDescription("Playback position")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.75f) }

        assertThat(events).contains("change:0.75")
        assertThat(events.last()).isEqualTo("finished")
    }

    @Test
    fun `the slider reports its value within its range`() {
        composeRule.setThemedContent {
            NimazSlider(
                value = 24f,
                onValueChange = {},
                valueRange = 18f..42f,
                contentDescription = "Arabic size",
            )
        }

        composeRule.onNodeWithContentDescription("Arabic size").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(current = 24f, range = 18f..42f),
            )
        )
    }

    @Test
    fun `a disabled slider is not enabled`() {
        composeRule.setThemedContent {
            NimazSlider(
                value = 0.5f,
                onValueChange = {},
                enabled = false,
                contentDescription = "Disabled",
            )
        }

        composeRule.onNodeWithContentDescription("Disabled").assertIsNotEnabled()
    }

    @Test
    fun `an undescribed slider still renders and is enabled`() {
        composeRule.setThemedContent {
            NimazSlider(
                value = 0.5f,
                onValueChange = {},
                steps = 3,
                modifier = Modifier.testTag("slider"),
            )
        }

        composeRule.onNodeWithTag("slider").assertIsEnabled()
    }
}
