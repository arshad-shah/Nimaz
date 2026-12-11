package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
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
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazProgressLineTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val isProgress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun `fills the container's full width at the line thickness`() {
        composeRule.setThemedContent {
            NimazProgressLine(
                progress = 0.3f,
                contentDescription = "line",
                modifier = Modifier.width(240.dp),
            )
        }
        composeRule.onNodeWithContentDescription("line")
            .assertWidthIsEqualTo(240.dp)
            .assertHeightIsEqualTo(NimazProgressLineThickness)
    }

    @Test
    fun `a described line reports its fraction as a determinate range`() {
        composeRule.setThemedContent {
            NimazProgressLine(progress = 0.25f, contentDescription = "line")
        }
        composeRule.onNodeWithContentDescription("line").assert(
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
                NimazProgressLine(progress = Float.NaN, contentDescription = "nan")
                NimazProgressLine(progress = 4f, contentDescription = "over")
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

    @Test
    fun `without a description the line is decorative`() {
        composeRule.setThemedContent { NimazProgressLine(progress = 0.5f) }
        assertThat(composeRule.onAllNodes(isProgress).fetchSemanticsNodes()).isEmpty()
    }
}
