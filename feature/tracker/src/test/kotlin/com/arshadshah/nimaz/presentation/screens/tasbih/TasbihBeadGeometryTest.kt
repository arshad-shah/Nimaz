package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The bead string's geometry and its gesture rule, without a canvas or a pointer.
 *
 * The design's two promises are both arithmetic: the string runs **off both edges** of the stage
 * (no side inset, so it reads as one real string), and **one gesture counts at most one bead**.
 * The pixel and touch tests in `TasbihBeadsTest` show the result; these pin the rules behind it.
 */
class TasbihBeadGeometryTest {

    private val phone = BeadString(width = 1080f, height = 1200f, mirrored = false)

    @Test
    fun `the string starts off the stage at the bottom-left and leaves off it at the top-right`() {
        assertThat(phone.start.x).isLessThan(0f)
        assertThat(phone.start.y).isGreaterThan(phone.height / 2f)
        assertThat(phone.end.x).isGreaterThan(phone.width)
        assertThat(phone.end.y).isLessThan(phone.height / 2f)
    }

    @Test
    fun `a left-handed string starts off the right edge and leaves off the left`() {
        val mirrored = BeadString(width = 1080f, height = 1200f, mirrored = true)

        assertThat(mirrored.start.x).isGreaterThan(mirrored.width)
        assertThat(mirrored.end.x).isLessThan(0f)
    }

    @Test
    fun `the visible string spans the stage's whole width`() {
        // Where it enters and leaves the stage are its left and right edges, not an inset.
        assertThat(phone.point(phone.enter).x).isWithin(phone.width * 0.02f).of(0f)
        assertThat(phone.point(phone.exit).x).isWithin(phone.width * 0.02f).of(phone.width)
    }

    @Test
    fun `along the string is up and to the right`() {
        val d = phone.direction
        assertThat(d.x).isGreaterThan(0f)
        assertThat(d.y).isLessThan(0f)
    }

    /** Bead radius as the counter draws it: a fraction of the stage, capped at 22 (dp). */
    private fun radius(w: Float, h: Float) = minOf(minOf(w, h) * BeadDesigns.Wood.beadFraction, 22f)

    @Test
    fun `there is bare string between the two stacks on a phone, a tablet and a short stage`() {
        // Sizes in dp: a 411dp phone's stage, a 640dp tablet column, and a landscape phone.
        for ((w, h) in listOf(411f to 480f, 640f to 700f, 700f to 160f)) {
            val string = BeadString(w, h, mirrored = false)
            val r = radius(w, h)
            val layout = BeadLayout(string, r, r * BeadDesigns.Wood.pack)

            assertThat(layout.perStack).isAtLeast(1)
            assertThat(layout.perStack).isAtMost(MAX_BEADS_PER_STACK)
            assertThat(layout.gap).isGreaterThan(r * 2f)
        }
    }

    @Test
    fun `a phone shows a few beads at each end`() {
        val string = BeadString(411f, 480f, mirrored = false)
        val r = radius(411f, 480f)
        val layout = BeadLayout(string, r, r * BeadDesigns.Wood.pack)

        assertThat(layout.perStack).isAtLeast(4)
    }

    private fun gesture() = BeadGesture(phone.direction, threshold = 60f, touchSlop = 20f)

    @Test
    fun `a press that does not move is a tap`() {
        val g = gesture()
        assertThat(g.move(Offset(2f, -1f))).isFalse()
        assertThat(g.isTapOnRelease()).isTrue()
    }

    @Test
    fun `a drag along the string counts once, however far it goes`() {
        val g = gesture()
        val step = phone.direction * 25f
        val counts = (1..40).count { g.move(step) }

        assertThat(counts).isEqualTo(1)
        // ...and is not also a tap when it lifts.
        assertThat(g.isTapOnRelease()).isFalse()
    }

    @Test
    fun `a drag against the string or across it counts nothing`() {
        val backwards = gesture()
        val back = (1..10).count { backwards.move(phone.direction * -25f) }
        assertThat(back).isEqualTo(0)
        assertThat(backwards.isTapOnRelease()).isFalse()

        val across = gesture()
        val normal = Offset(-phone.direction.y, phone.direction.x)
        val side = (1..10).count { across.move(normal * 25f) }
        assertThat(side).isEqualTo(0)
        assertThat(across.isTapOnRelease()).isFalse()
    }

    @Test
    fun `the slide eases out past its slot and settles back`() {
        assertThat(BeadOvershoot.transform(0f)).isWithin(1e-4f).of(0f)
        assertThat(BeadOvershoot.transform(1f)).isWithin(1e-4f).of(1f)
        val peak = (1..99).maxOf { BeadOvershoot.transform(it / 100f) }
        assertThat(peak).isGreaterThan(1f)
        assertThat(peak).isAtMost(1.04f)
    }
}
