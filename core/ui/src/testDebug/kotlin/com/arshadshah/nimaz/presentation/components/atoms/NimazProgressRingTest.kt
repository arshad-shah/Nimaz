package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The determinate ring. What callers rely on is its **size** — it sits behind a fixed-size
 * medallion, so a ring that ignored `size` would draw over or inside the thing it rings — and
 * the clamp, because a khatam fraction computed from a zero denominator is `NaN`.
 */
@RunWith(RobolectricTestRunner::class)
class NimazProgressRingTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `the ring is drawn at the size it is given`() {
        composeRule.setThemedContent {
            NimazProgressRing(progress = 0.5f, size = 52.dp, contentDescription = "ring")
        }
        composeRule.onNodeWithContentDescription("ring")
            .assertWidthIsEqualTo(52.dp)
            .assertHeightIsEqualTo(52.dp)
    }

    @Test
    fun `the ring reports its fraction as a determinate range`() {
        composeRule.setThemedContent {
            NimazProgressRing(progress = 0.25f, contentDescription = "ring")
        }
        composeRule.onNodeWithContentDescription("ring").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(current = 0.25f, range = 0f..1f),
            )
        )
    }

    @Test
    fun `out of range and NaN progress are clamped rather than thrown`() {
        composeRule.setThemedContent {
            Column {
                NimazProgressRing(progress = Float.NaN, contentDescription = "nan")
                NimazProgressRing(progress = 3f, strokeWidth = 6.dp, contentDescription = "over")
                NimazProgressRing(progress = -1f)
            }
        }
        composeRule.onNodeWithContentDescription("nan").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(current = 0f, range = 0f..1f),
            )
        )
        composeRule.onNodeWithContentDescription("over").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(current = 1f, range = 0f..1f),
            )
        )
    }
}
