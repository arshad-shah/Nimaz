package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazProgressTrackTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `sizes are complete and ordered`() {
        assertThat(NimazProgressSize.entries).hasSize(3)
        assertThat(NimazProgressSize.THIN.height.value)
            .isLessThan(NimazProgressSize.MEDIUM.height.value)
        assertThat(NimazProgressSize.MEDIUM.height.value)
            .isLessThan(NimazProgressSize.THICK.height.value)
    }

    @Test
    fun `progress above one is coerced rather than thrown`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = 4.2f, contentDescription = "over")
        }
        composeRule.onNodeWithContentDescription("over").assertIsDisplayed()
    }

    @Test
    fun `negative progress is coerced rather than thrown`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = -1f, contentDescription = "under")
        }
        composeRule.onNodeWithContentDescription("under").assertIsDisplayed()
    }

    @Test
    fun `NaN progress renders as empty rather than crashing`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = Float.NaN, contentDescription = "nan")
        }
        composeRule.onNodeWithContentDescription("nan").assertIsDisplayed()
    }

    @Test
    fun `an infinite progress is coerced rather than thrown`() {
        composeRule.setThemedContent {
            NimazProgressTrack(
                progress = Float.POSITIVE_INFINITY,
                contentDescription = "infinite"
            )
        }
        composeRule.onNodeWithContentDescription("infinite").assertIsDisplayed()
    }

    @Test
    fun `an empty bar renders`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = 0f, contentDescription = "empty")
        }
        composeRule.onNodeWithContentDescription("empty").assertIsDisplayed()
    }

    @Test
    fun `a full bar renders`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = 1f, contentDescription = "full")
        }
        composeRule.onNodeWithContentDescription("full").assertIsDisplayed()
    }

    @Test
    fun `the gradient variant renders`() {
        composeRule.setThemedContent {
            NimazProgressTrack(
                progress = 0.4f,
                gradient = true,
                size = NimazProgressSize.THICK,
                contentDescription = "gradient"
            )
        }
        composeRule.onNodeWithContentDescription("gradient").assertIsDisplayed()
    }

    @Test
    fun `every tone renders`() {
        composeRule.setThemedContent {
            androidx.compose.foundation.layout.Column {
                NimazTone.entries.forEach { tone ->
                    NimazProgressTrack(progress = 0.5f, tone = tone)
                }
            }
        }
        composeRule.waitForIdle()
    }

    // Material 3 Expressive (#830): progress *toward* something waves; three cases stay flat.
    // The wavy bar is Material's indicator, which reports its value to accessibility; the flat
    // one is drawn by hand and does not, so ProgressBarRangeInfo tells the two apart.
    private val reportsProgress =
        androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
            androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo
        )

    private fun wavyBars() = composeRule.onAllNodes(reportsProgress).fetchSemanticsNodes().size

    @Test
    fun `a medium bar waves by default`() {
        composeRule.setThemedContent { NimazProgressTrack(progress = 0.5f) }
        assertThat(wavyBars()).isEqualTo(1)
    }

    @Test
    fun `a thick bar waves too`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = 0.5f, size = NimazProgressSize.THICK)
        }
        assertThat(wavyBars()).isEqualTo(1)
    }

    @Test
    fun `a thin bar stays flat`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = 0.5f, size = NimazProgressSize.THIN, contentDescription = "thin")
        }
        assertThat(wavyBars()).isEqualTo(0)
        composeRule.onNodeWithContentDescription("thin").assertIsDisplayed()
    }

    @Test
    fun `the gradient strip stays flat`() {
        composeRule.setThemedContent { NimazProgressTrack(progress = 0.5f, gradient = true) }
        assertThat(wavyBars()).isEqualTo(0)
    }

    @Test
    fun `a chart that opts out stays flat`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = 0.5f, wave = false, contentDescription = "count")
        }
        assertThat(wavyBars()).isEqualTo(0)
        composeRule.onNodeWithContentDescription("count").assertIsDisplayed()
    }

    @Test
    fun `a wavy bar keeps its content description`() {
        composeRule.setThemedContent {
            NimazProgressTrack(progress = 0.3f, contentDescription = "khatam")
        }
        composeRule.onNodeWithContentDescription("khatam").assertIsDisplayed()
    }
}
