package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * [NimazPlayPauseButton] (#830): the player's one big control. What matters to a listener is that
 * the label says what a tap will do, that it never becomes a switch (TalkBack would say "on"),
 * and that the spinner holds the same footprint so the transport beside it never moves.
 */
@RunWith(RobolectricTestRunner::class)
class NimazPlayPauseButtonTest {
    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `paused it offers Play, and a tap reaches the caller`() {
        var taps = 0
        composeRule.setThemedContent {
            NimazPlayPauseButton(isPlaying = false, onClick = { taps++ })
        }
        composeRule.onNodeWithContentDescription("Play").performClick()
        assertThat(taps).isEqualTo(1)
    }

    @Test
    fun `playing it offers Pause`() {
        composeRule.setThemedContent {
            NimazPlayPauseButton(isPlaying = true, onClick = {})
        }
        composeRule.onNodeWithContentDescription("Pause").assertExists()
        composeRule.onNodeWithContentDescription("Play").assertDoesNotExist()
    }

    @Test
    fun `it is a button, never a switch`() {
        composeRule.setThemedContent {
            NimazPlayPauseButton(isPlaying = true, onClick = {})
        }
        composeRule.onNodeWithContentDescription("Pause", useUnmergedTree = false)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))
        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertExists()
    }

    @Test
    fun `the label follows the state as it changes`() {
        var playing by mutableStateOf(false)
        composeRule.setThemedContent {
            NimazPlayPauseButton(isPlaying = playing, onClick = { playing = !playing })
        }
        composeRule.onNodeWithContentDescription("Play").performClick()
        composeRule.onNodeWithContentDescription("Pause").performClick()
        composeRule.onNodeWithContentDescription("Play").assertExists()
    }

    @Test
    fun `playing and paused share one 56 by 48 footprint`() {
        var playing by mutableStateOf(false)
        composeRule.setThemedContent {
            NimazPlayPauseButton(isPlaying = playing, onClick = {}, modifier = Modifier.testTag("play"))
        }
        composeRule.onNodeWithTag("play")
            .assertWidthIsEqualTo(NimazPlayPauseDefaults.Width)
            .assertHeightIsEqualTo(NimazPlayPauseDefaults.Height)
        playing = true
        composeRule.onNodeWithTag("play")
            .assertWidthIsEqualTo(NimazPlayPauseDefaults.Width)
            .assertHeightIsEqualTo(NimazPlayPauseDefaults.Height)
    }

    @Test
    fun `while loading the spinner keeps the footprint and nothing can be tapped`() {
        var taps = 0
        composeRule.setThemedContent {
            NimazPlayPauseButton(
                isPlaying = false, isBusy = true, onClick = { taps++ },
                modifier = Modifier.testTag("play"),
            )
        }
        composeRule.onNodeWithTag("play")
            .assertWidthIsEqualTo(NimazPlayPauseDefaults.Width)
            .assertHeightIsEqualTo(NimazPlayPauseDefaults.Height)
        composeRule.onNodeWithContentDescription("Play").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Pause").assertDoesNotExist()
        assertThat(taps).isEqualTo(0)
    }
}
