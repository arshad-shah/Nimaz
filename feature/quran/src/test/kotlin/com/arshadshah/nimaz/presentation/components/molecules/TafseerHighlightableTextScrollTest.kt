package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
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
 * #800: a long-press that starts a selection must leave the page where it is.
 *
 * The geometry is the tafseer screen's: the commentary starts part-way down a scrolling column
 * and runs far past its bottom. Focusing the field asked the column to bring the *whole field*
 * into view, so the column scrolled the field's top edge up — on a Pixel 9, 366px — and the
 * word the finger was on slid away before the selection had even appeared.
 *
 * The test focuses the field directly rather than long-pressing it: focus is what made both
 * requests, the long-press is only how a finger delivers it, and a long-press here raises the
 * platform Magnifier — whose Robolectric shadow has no Surface and throws when it is dismissed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h800dp")
class TafseerHighlightableTextScrollTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    // Joined with newlines, not spaces: Robolectric's legacy graphics never wraps a paragraph, so
    // a space-joined commentary laid out as one 36px line, nothing scrolled, and the test passed
    // with the fix removed.
    private val commentary = List(60) {
        "These thanks are due to Allah's innumerable favors and bounties, that only He knows."
    }.joinToString("\n")

    @Test
    fun `the commentary taking focus, as a long-press gives it, does not scroll the page`() {
        val scroll = ScrollState(0)
        composeRule.setThemedContent {
            Column(Modifier.height(400.dp).verticalScroll(scroll)) {
                // The ayah, its translation and the topic chips above the commentary.
                Spacer(Modifier.height(300.dp))
                TafseerHighlightableText(
                    text = commentary,
                    highlights = emptyList(),
                    onSelectionChange = { _, _ -> },
                    onHighlightTapped = {},
                    clearSelectionToken = 0,
                    modifier = Modifier.testTag(FIELD),
                )
            }
        }

        // The field starts 300dp down a 400dp viewport: its first lines are on screen, its top
        // edge is not at the top, and the rest runs far below — the shape that scrolled.
        composeRule.onNodeWithTag(FIELD).requestFocus()
        composeRule.waitForIdle()

        assertThat(scroll.value).isEqualTo(0)
    }

    private companion object {
        const val FIELD = "tafseer-text"
    }
}
