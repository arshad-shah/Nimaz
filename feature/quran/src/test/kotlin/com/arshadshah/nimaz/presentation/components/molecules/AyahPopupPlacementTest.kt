package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Where the verse popup goes, as arithmetic.
 *
 * The old tooltip anchored to the tapped *line's* centre and was always as wide as the page less
 * 32dp: on a verse running over several lines it sat on top of the rest of the verse, and its
 * beak pointed at the middle of the screen rather than at the word touched. Each case below is
 * one of those, in a 411 × 700 container with a 268 × 60 popup (five 48dp buttons, 4dp apart,
 * inside 6dp) — the real sizes at mdpi.
 */
class AyahPopupPlacementTest {

    private val popup = Size(268f, 60f)
    private val container = Size(411f, 700f)

    @Test
    fun `a verse with room above it gets the popup above it, 12 clear of its highlight`() {
        val verse = Rect(left = 20f, top = 300f, right = 390f, bottom = 380f)

        val p = popupPlacement(verse, tapX = 200f, popupSize = popup, containerSize = container)

        assertThat(p.side).isEqualTo(PopupSide.ABOVE)
        assertThat(p.y).isEqualTo(300f - 12f - 60f)
        assertThat(p.y + popup.height).isAtMost(verse.top)
        // Centred on the tap.
        assertThat(p.x).isEqualTo(200f - 134f)
        assertThat(p.beakX).isEqualTo(134f)
    }

    @Test
    fun `with no room above, it goes below and never over the verse`() {
        val verse = Rect(left = 20f, top = 30f, right = 390f, bottom = 150f)

        val p = popupPlacement(verse, tapX = 200f, popupSize = popup, containerSize = container)

        assertThat(p.side).isEqualTo(PopupSide.BELOW)
        assertThat(p.y).isEqualTo(150f + 12f)
        assertThat(p.y).isAtLeast(verse.bottom)
    }

    @Test
    fun `near the right edge it slides left to stay 8 in, and the beak still points at the tap`() {
        val verse = Rect(left = 20f, top = 300f, right = 400f, bottom = 340f)

        val p = popupPlacement(verse, tapX = 395f, popupSize = popup, containerSize = container)

        assertThat(p.x).isEqualTo(411f - 8f - 268f)
        // The beak is on the touched word, as far as the popup's rounded end allows (30 = h/2).
        assertThat(p.x + p.beakX).isEqualTo(p.x + 268f - 30f)
    }

    @Test
    fun `near the left edge it is clamped 8 in and the beak stays inside the rounded end`() {
        val verse = Rect(left = 0f, top = 300f, right = 400f, bottom = 340f)

        val p = popupPlacement(verse, tapX = 2f, popupSize = popup, containerSize = container)

        assertThat(p.x).isEqualTo(8f)
        assertThat(p.beakX).isEqualTo(30f)
    }

    @Test
    fun `a verse that fills the page leaves only the top edge, with no beak`() {
        val verse = Rect(left = 0f, top = 40f, right = 411f, bottom = 680f)

        val p = popupPlacement(verse, tapX = 200f, popupSize = popup, containerSize = container)

        assertThat(p.side).isEqualTo(PopupSide.EDGE)
        assertThat(p.y).isEqualTo(0f)
    }

    @Test
    fun `on a 360 phone the five-button popup fits between the margins`() {
        val narrow = Size(360f, 700f)
        val verse = Rect(left = 10f, top = 300f, right = 350f, bottom = 340f)

        val p = popupPlacement(verse, tapX = 180f, popupSize = popup, containerSize = narrow)

        assertThat(p.x).isAtLeast(8f)
        assertThat(p.x + popup.width).isAtMost(360f - 8f)
    }

    @Test
    fun `a container narrower than the popup centres it rather than pinning one side`() {
        val tiny = Size(250f, 700f)
        val verse = Rect(left = 0f, top = 300f, right = 250f, bottom = 340f)

        val p = popupPlacement(verse, tapX = 10f, popupSize = popup, containerSize = tiny)

        assertThat(p.x).isEqualTo((250f - 268f) / 2f)
    }
}
