package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.MushafLine
import com.arshadshah.nimaz.domain.model.MushafLineType
import com.arshadshah.nimaz.domain.model.MushafWord
import com.arshadshah.nimaz.presentation.components.organisms.scaleDownToFitHeight
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A tap on a line-accurate page reports where the word is *drawn*, even when the page is drawn
 * scaled down to fit (`scaleDownToFitHeight`, which landscape always needs).
 *
 * The tap and the verse's bounds were converted to window coordinates as "the row's origin plus
 * the local offset", which ignores the layer's scale. In landscape the page is drawn at about a
 * third of its size, so the popup's beak landed ~700px right of the word on a Pixel 9, and the
 * popup sat beside the verse instead of above it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h400dp")
class MushafLineTapScaleTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun line(n: Int, ayahId: Int) = MushafLine(
        page = 1, lineNumber = n, type = MushafLineType.AYAH, surahId = 1,
        words = (1..3).map { MushafWord("l${n}w$it", ayahId, ayahId, it) },
    )

    @Test
    fun `a tap on a scaled page reports the word where it is drawn`() {
        // Twelve lines in a 120dp-high box: far taller than the box, so the page is scaled.
        val lines = (1..12).map { line(it, ayahId = if (it in 5..6) 2 else 1) }
        var tap: AyahTap? = null
        composeRule.setThemedContent {
            Box(Modifier.size(width = 600.dp, height = 120.dp)) {
                Column(Modifier.fillMaxWidth().scaleDownToFitHeight()) {
                    MushafLineLayout(
                        lines = lines,
                        surahMap = emptyMap(),
                        arabicFontFamily = FontFamily.Default,
                        onAyahClick = { _, t -> tap = t },
                    )
                }
            }
        }

        val word = composeRule.onNodeWithText("l5w2")
        val drawn: Rect = word.fetchSemanticsNode().boundsInWindow
        word.performClick()
        composeRule.waitForIdle()

        val reported = checkNotNull(tap) { "the tap was not reported" }
        // The beak points at the touched word, not at where it would be unscaled.
        assertThat(reported.x).isWithin(1f).of(drawn.center.x)
        assertThat(reported.y).isAtLeast(drawn.top - 1f)
        assertThat(reported.y).isAtMost(drawn.bottom + 1f)
        // The verse's bounds are the drawn bounds: they contain the word, and are no taller
        // than its two lines are drawn — not their unscaled height.
        val bounds = reported.highlightBounds
        assertThat(bounds.left).isAtMost(drawn.left + 1f)
        assertThat(bounds.right).isAtLeast(drawn.right - 1f)
        assertThat(bounds.top).isAtMost(drawn.top + 1f)
        assertThat(bounds.bottom).isAtLeast(drawn.bottom - 1f)
        assertThat(bounds.height).isAtMost(drawn.height * 2.5f)
    }
}
