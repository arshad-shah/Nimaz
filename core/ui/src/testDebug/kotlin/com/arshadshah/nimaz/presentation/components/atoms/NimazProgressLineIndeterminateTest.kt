package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The indeterminate line — the progress-less overload of [NimazProgressLine].
 *
 * It must keep the determinate line's shape, so a bar that learns its progress part-way does
 * not change thickness, and it must tell a screen reader it is *indeterminate* rather than
 * claiming 0%. It animates forever, so the clock is pinned before the first composition (#604),
 * as for every spinner.
 */
@RunWith(RobolectricTestRunner::class)
class NimazProgressLineIndeterminateTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `the indeterminate line has the determinate line's thickness and full width`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setThemedContent {
            NimazProgressLine(
                modifier = Modifier.width(240.dp).testTag("line"),
                contentDescription = "buffering",
            )
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("line")
            .assertWidthIsEqualTo(240.dp)
            .assertHeightIsEqualTo(NimazProgressLineThickness)
    }

    @Test
    fun `the indeterminate line reports an indeterminate range`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setThemedContent {
            NimazProgressLine(contentDescription = "buffering")
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithContentDescription("buffering").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo.Indeterminate,
            )
        )
    }

    @Test
    fun `an undescribed indeterminate line still renders`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setThemedContent {
            NimazProgressLine(modifier = Modifier.testTag("line"))
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("line").assertHeightIsEqualTo(NimazProgressLineThickness)
    }
}
