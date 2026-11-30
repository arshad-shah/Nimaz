package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * The bead string's geometry, the 33-bead strand's layout and the drag rule, without a canvas
 * or a pointer.
 *
 * The strand is a real loop: counted beads stack above the gap, waiting beads below it, two gold
 * markers after the 11th and 22nd bead, and a head bead where the loop closes. Everything the
 * counter draws is "where along the string is item i for count k, drag progress p" — so the
 * promises are arithmetic, and these pin them. `TasbihBeadsTest` shows the result in pixels.
 */
class TasbihBeadGeometryTest {

    private val phone = BeadString(width = 1080f, height = 1200f, mirrored = false)

    // ── The string ─────────────────────────────────────────────────────────────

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

    // ── The strand ─────────────────────────────────────────────────────────────

    /** A 360dp phone's stage, in dp: the radius is 5% of the width, clamped to 13..19. */
    private val strand = BeadStrandLayout(length = 1026f, radius = 18f, pitch = 18f * 2.06f)

    private fun pose(k: Int, p: Float = 0f) = FloatArray(STRAND_ITEMS).also { strand.layout(k, p, it) }

    @Test
    fun `the bead radius is five percent of the stage width, clamped`() {
        assertThat(BeadStrandLayout.radiusFor(width = 360f, min = 13f, max = 19f)).isWithin(1e-4f).of(18f)
        assertThat(BeadStrandLayout.radiusFor(width = 200f, min = 13f, max = 19f)).isEqualTo(13f)
        // A 640dp tablet column does not grow beads to 32dp.
        assertThat(BeadStrandLayout.radiusFor(width = 640f, min = 13f, max = 19f)).isEqualTo(19f)
    }

    @Test
    fun `at count 0 the head is the first item above the gap on the counted arm`() {
        val s = pose(0)
        val above = (0 until STRAND_ITEMS).filter { s[it] > strand.gapCentre }
        val nearest = above.minBy { s[it] }

        assertThat(nearest).isEqualTo(HEAD_COUNTED)
        // ...just above the gap, not far up the string.
        assertThat(s[HEAD_COUNTED] - strand.top).isLessThan(strand.radius * 1.5f)
        // Every bead is still waiting below.
        for (bead in 0 until STRAND_BEADS) assertThat(s[bead]).isLessThan(strand.gapCentre)
    }

    @Test
    fun `at 31 the head has risen into view within three slots below the gap`() {
        val s = pose(31)

        assertThat(s[HEAD_WAITING]).isLessThan(strand.bottom)
        assertThat(strand.bottom - s[HEAD_WAITING]).isAtMost(3 * strand.pitch)
        // Only beads 31 and 32 are still waiting.
        val waiting = (0 until STRAND_BEADS).filter { s[it] < strand.gapCentre }
        assertThat(waiting).containsExactly(31, 32)
    }

    @Test
    fun `at 11 the first marker sits between beads 10 and 11, nearest the gap on the counted arm`() {
        val s = pose(11)
        val marker = markerItem(11)

        // Above the gap, below bead 10 (the newest counted bead), so the nearest item to the gap
        // on the counted arm.
        assertThat(s[marker]).isGreaterThan(strand.gapCentre)
        assertThat(s[marker]).isLessThan(s[10])
        val countedArm = (0 until STRAND_ITEMS).filter { s[it] > strand.gapCentre }
        assertThat(countedArm.minBy { s[it] }).isEqualTo(marker)
        // ...and bead 11 is the lead bead, waiting just below the gap.
        assertThat(s[11]).isEqualTo(strand.bottom)
    }

    @Test
    fun `a marker sits between bead m-1 and bead m wherever they are on the strand`() {
        for (k in 0..STRAND_BEADS) {
            val s = pose(k)
            for (m in STRAND_MARKERS) {
                val lo = minOf(s[m - 1], s[m])
                val hi = maxOf(s[m - 1], s[m])
                assertThat(s[markerItem(m)]).isIn(com.google.common.collect.Range.open(lo, hi))
            }
        }
    }

    @Test
    fun `counted beads stack above the gap and waiting beads below it, newest nearest the gap`() {
        for (k in 0 until STRAND_BEADS) {
            val s = pose(k)
            for (bead in 0 until k) assertThat(s[bead]).isAtLeast(strand.top)
            for (bead in k until STRAND_BEADS) assertThat(s[bead]).isAtMost(strand.bottom)
            if (k > 0) assertThat(s[k - 1]).isEqualTo(strand.top)
            assertThat(s[k]).isEqualTo(strand.bottom)
        }
    }

    @Test
    fun `no two items overlap at any count or drag progress`() {
        for (k in 0 until STRAND_BEADS) for (p in listOf(0f, 0.3f, 0.5f, 0.8f, 1f)) {
            val s = pose(k, p)
            val order = (0 until STRAND_ITEMS).sortedBy { s[it] }
            order.zipWithNext().forEach { (a, b) ->
                assertWithMessage("k=$k p=$p items $a,$b").that(s[b] - s[a])
                    .isAtLeast(strand.minSeparation(a, b) - 1e-3f)
            }
        }
    }

    @Test
    fun `beads on the same arm are packed bead to bead, or at the marker spacing`() {
        val s = pose(20)
        // Counted arm, oldest to newest: 0..19, with m11 between 10 and 11.
        for (bead in 0 until 19) {
            val step = s[bead] - s[bead + 1]
            if (bead + 1 in STRAND_MARKERS) {
                assertThat(step).isWithin(1e-3f).of(2 * strand.markerGap)
            } else {
                assertThat(step).isWithin(1e-3f).of(strand.pitch)
            }
        }
    }

    @Test
    fun `a full pull lands exactly where the next count rests, so commits are seamless`() {
        for (k in 0..31) {
            val pulled = pose(k, 1f)
            val next = pose(k + 1, 0f)
            for (i in 0 until STRAND_ITEMS) {
                assertWithMessage("k=$k item $i").that(pulled[i]).isWithin(1e-3f).of(next[i])
            }
        }
    }

    @Test
    fun `the lead bead crosses the gap with the pull and the waiting beads move up one place`() {
        val rest = pose(5)
        val half = pose(5, 0.5f)
        val pulled = pose(5, 1f)

        assertThat(half[5]).isWithin(1e-3f).of((strand.bottom + strand.top) / 2f)
        assertThat(pulled[5]).isWithin(1e-3f).of(strand.top)
        // Bead 6 takes the lead's old place.
        assertThat(pulled[6]).isWithin(1e-3f).of(rest[5])
    }

    @Test
    fun `bead positions follow count modulo 33, so a 99 or 100 target keeps one strand`() {
        assertThat(strandIndex(0)).isEqualTo(0)
        assertThat(strandIndex(33)).isEqualTo(0)
        assertThat(strandIndex(40)).isEqualTo(7)
        assertThat(strandIndex(99)).isEqualTo(0)
        assertThat(strandIndex(-1)).isEqualTo(32)
    }

    @Test
    fun `springs nearer the gap are stiffer, and the dragged bead stiffest`() {
        assertThat(springStiffness(rank = 0, dragged = false)).isWithin(1e-3f).of(520f)
        assertThat(springStiffness(rank = 5, dragged = false)).isWithin(1e-3f).of(520f / 1.9f)
        assertThat(springStiffness(rank = 0, dragged = true)).isEqualTo(1400f)
        assertThat(springStiffness(rank = 1, dragged = false))
            .isGreaterThan(springStiffness(rank = 2, dragged = false))
    }

    // ── The motion ─────────────────────────────────────────────────────────────

    @Test
    fun `the strand ripples - the bead nearest the gap reaches its place first`() {
        val motion = BeadStrandMotion()
        motion.snap(pose(5))
        val target = pose(6)
        val ranks = IntArray(STRAND_ITEMS).also { strand.ranks(6, it) }
        val before = motion.positions.copyOf()
        repeat(6) { motion.step(0.016f, target, ranks, lead = 6, dragging = false, reduced = false, epsilon = 0.3f) }

        // Waiting beads 6 (rank 0) and 20 (rank 14) move the same distance; the near one is further along.
        fun done(i: Int) = (motion.positions[i] - before[i]) / (target[i] - before[i])
        assertThat(done(7)).isGreaterThan(done(20))
        // ...and it settles.
        var steps = 0
        while (motion.step(0.016f, target, ranks, lead = 6, dragging = false, reduced = false, epsilon = 0.3f)) steps++
        assertThat(steps).isLessThan(400)
        for (i in 0 until STRAND_ITEMS) assertThat(motion.positions[i]).isWithin(0.5f).of(target[i])
    }

    @Test
    fun `with animations removed every item jumps to its place in one step`() {
        val motion = BeadStrandMotion()
        motion.snap(pose(5))
        val target = pose(6)
        val ranks = IntArray(STRAND_ITEMS).also { strand.ranks(6, it) }

        val moving = motion.step(0.016f, target, ranks, lead = 6, dragging = false, reduced = true, epsilon = 0.3f)

        assertThat(moving).isFalse()
        assertThat(motion.positions.toList()).isEqualTo(target.toList())
    }

    @Test
    fun `the head's glow fades out after a round`() {
        val motion = BeadStrandMotion()
        motion.snap(pose(0))
        motion.glow = 1f
        val target = pose(0)
        val ranks = IntArray(STRAND_ITEMS).also { strand.ranks(0, it) }

        assertThat(motion.step(0.016f, target, ranks, 0, false, false, 0.3f)).isTrue()
        assertThat(motion.glow).isLessThan(1f)
        repeat(100) { motion.step(0.016f, target, ranks, 0, false, false, 0.3f) }
        assertThat(motion.glow).isEqualTo(0f)
    }

    // ── The drag ───────────────────────────────────────────────────────────────

    private val drag = BeadDrag(
        from = Offset(0f, 100f),
        to = Offset(60f, 20f), // a chord 100 long, up and to the right
        travel = 200f,
        tapSlop = 10f,
    )
    private val along = Offset(0.6f, -0.8f)

    @Test
    fun `drag progress is the movement projected on the gap's direction`() {
        assertThat(drag.progress(along * 100f)).isWithin(1e-4f).of(0.5f)
        assertThat(drag.progress(along * 400f)).isEqualTo(1f)
        // Against the string clamps to zero.
        assertThat(drag.progress(along * -50f)).isEqualTo(0f)
    }

    @Test
    fun `a drag across the string makes no progress`() {
        val across = Offset(-along.y, along.x)
        assertThat(drag.progress(across * 80f)).isWithin(1e-4f).of(0f)
    }

    @Test
    fun `release commits past 35 percent, or on a tap, and springs back otherwise`() {
        // A tap: hardly moved.
        assertThat(drag.commits(progress = 0f, furthest = 4f)).isTrue()
        // A short drag along the string.
        assertThat(drag.commits(progress = 0.2f, furthest = 40f)).isFalse()
        // Past the threshold.
        assertThat(drag.commits(progress = 0.36f, furthest = 72f)).isTrue()
        assertThat(drag.commits(progress = COMMIT_PROGRESS, furthest = 70f)).isFalse()
        // Across the string: moved, no progress.
        assertThat(drag.commits(progress = 0f, furthest = 80f)).isFalse()
    }
}
