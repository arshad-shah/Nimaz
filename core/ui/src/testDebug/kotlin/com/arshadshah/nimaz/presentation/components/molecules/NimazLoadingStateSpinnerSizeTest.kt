package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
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
import org.robolectric.annotation.Config

/**
 * `spinnerSize` — the override that lets an inline spinner stand in for a fixed-size control.
 *
 * The Qur'an player swaps its 24 dp play glyph for a spinner while audio buffers; the voice
 * picker swaps an 18 dp glyph. With the inline default of 16 dp the swap visibly shrinks the
 * control, so the override is pinned here at the sizes those callers pass. The spinner animates
 * forever, so the clock is pinned before the first composition (#604).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazLoadingStateSpinnerSizeTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `an inline spinner keeps its 16 dp default`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setThemedContent {
            NimazLoadingState(
                variant = NimazLoadingVariant.INLINE,
                modifier = Modifier.testTag("inline"),
            )
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("inline")
            .assertWidthIsEqualTo(16.dp)
            .assertHeightIsEqualTo(16.dp)
    }

    @Test
    fun `an inline spinner takes the size it is given`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setThemedContent {
            Column {
                NimazLoadingState(
                    variant = NimazLoadingVariant.INLINE,
                    spinnerSize = 24.dp,
                    modifier = Modifier.testTag("play"),
                )
                NimazLoadingState(
                    variant = NimazLoadingVariant.INLINE,
                    spinnerSize = 18.dp,
                    modifier = Modifier.testTag("voice"),
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("play")
            .assertWidthIsEqualTo(24.dp)
            .assertHeightIsEqualTo(24.dp)
        composeRule.onNodeWithTag("voice")
            .assertWidthIsEqualTo(18.dp)
            .assertHeightIsEqualTo(18.dp)
    }

    @Test
    fun `a section spinner can be resized too`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setThemedContent {
            NimazLoadingState(
                variant = NimazLoadingVariant.SECTION,
                spinnerSize = 24.dp,
                modifier = Modifier.testTag("section"),
            )
        }
        composeRule.mainClock.advanceTimeByFrame()
        // The section claims its vertical padding around the resized spinner: 24 + 2 × 32.
        composeRule.onNodeWithTag("section").assertHeightIsEqualTo(88.dp)
    }
}
