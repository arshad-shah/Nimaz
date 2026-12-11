package com.arshadshah.nimaz.presentation.components.molecules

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
import org.robolectric.annotation.Config

/**
 * Q16: moving the recitation highlight must not lay the whole page out again.
 *
 * The highlight used to be a background span inside the page's text, so every new verse was a new
 * text — and a new measure of up to fifteen lines of Arabic — once per verse for the length of a
 * recitation. Drawn behind the text instead, a verse change is a redraw only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp")
class MushafHighlightRelayoutTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `stepping the highlight through the page re-measures the text zero times`() {
        var highlighted by mutableStateOf<Int?>(1)
        var layouts = 0
        val countLayout: (androidx.compose.ui.text.TextLayoutResult) -> Unit = { layouts++ }
        composeRule.setThemedContent {
            MushafContinuousText(
                ayahs = sampleFatihahAyahs,
                onAyahClick = { _, _ -> },
                highlightedAyahId = highlighted,
                onTextLayout = countLayout,
            )
        }
        composeRule.waitForIdle()
        val afterFirstLayout = layouts

        for (next in 2..7) {
            highlighted = next
            composeRule.waitForIdle()
        }

        println("Q16 text layouts for 6 verse changes: ${layouts - afterFirstLayout}")
        assertThat(layouts - afterFirstLayout).isEqualTo(0)
    }
}
