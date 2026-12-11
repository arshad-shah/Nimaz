package com.arshadshah.nimaz.presentation.screens.tasbih

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipe
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The bead strand, drawn for real and read back off a bitmap.
 *
 * Beads mode is one of the two ways the tasbih counts, and it is **entirely** `Canvas` geometry:
 * no text, nothing an `onNodeWith…` finder can reach. Composing the tree runs the
 * `Canvas(modifier)` call and none of `drawStrand`, so every line of the strand — the arc-length
 * table, the 33-bead loop, its markers and head — would be unexecuted without a real draw.
 *
 * What that hides is not cosmetic. The string runs **bottom-left → top-right**, off both edges, by
 * default and mirrors for a left-handed user, which is a setting with no other visible confirmation: get the
 * mirror wrong and the beads advance the wrong way for exactly the users who asked for it. The
 * design registry is the same shape of problem — six materials, one `byKey` lookup, and a
 * fallback that silently returns wood for anything it does not recognise.
 *
 * The technique is #604's playbook item 5: draw the `ComposeView` into a **software**
 * `android.graphics.Canvas`, which makes Compose's `RenderNodeLayer` invoke the draw block
 * directly instead of replaying a render node. `@GraphicsMode(NATIVE)` because the assertions are
 * about pixels — under the legacy shadow canvas every draw is a no-op and the bitmap comes back
 * blank whether the strand worked or not. One draw per test, so a comparison of two renders has
 * to be two tests feeding one helper.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class TasbihBeadsTest {

    // The v1 rule rather than the shared `createComponentComposeRule()`: this needs the
    // activity's own view to draw into a bitmap, which the shared fixture's rule type does not
    // expose.
    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun draw(content: @Composable () -> Unit): Bitmap {
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) { content() }
            }
        }
        composeRule.waitForIdle()
        return snapshot()
    }

    private fun snapshot(): Bitmap {
        val root: View = composeRule.activity
            .findViewById<ViewGroup>(android.R.id.content)
            .getChildAt(0)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        return bitmap
    }

    private fun strand(
        count: Int = 7,
        design: BeadDesign = BeadDesigns.Wood,
        leftHanded: Boolean = false,
        onIncrement: () -> Unit = {},
    ): Bitmap = draw {
        TasbihBeads(
            count = count,
            onIncrement = onIncrement,
            design = design,
            leftHanded = leftHanded,
            reducedMotion = true,
            modifier = Modifier.fillMaxSize(),
        )
    }

    /** Pixels in the top half's left or right quarter-screen that are not the backdrop. */
    private fun Bitmap.inkInTopQuadrant(right: Boolean): Int {
        val w = width / 2
        val h = height / 2
        val pixels = IntArray(w * h)
        getPixels(pixels, 0, w, if (right) w else 0, 0, w, h)
        return pixels.count { it != android.graphics.Color.BLACK }
    }

    /** Pixels in the given half that are not the black backdrop — i.e. strand actually painted. */
    private fun Bitmap.inkInHalf(rightHalf: Boolean): Int {
        val half = width / 2
        val left = if (rightHalf) half else 0
        val pixels = IntArray(half * height)
        getPixels(pixels, 0, half, left, 0, half, height)
        return pixels.count { it != android.graphics.Color.BLACK }
    }

    private fun Bitmap.ink(): Int = inkInHalf(false) + inkInHalf(true)

    /** Mean colour of everything painted, as (r, g, b). Ignores the backdrop. */
    private fun Bitmap.paintedColour(): Triple<Double, Double, Double> {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        val painted = pixels.filter { it != android.graphics.Color.BLACK }
        check(painted.isNotEmpty()) { "nothing was painted" }
        return Triple(
            painted.map { android.graphics.Color.red(it).toDouble() }.average(),
            painted.map { android.graphics.Color.green(it).toDouble() }.average(),
            painted.map { android.graphics.Color.blue(it).toDouble() }.average(),
        )
    }

    @Test
    fun `the strand paints beads across the whole surface`() {
        val bitmap = strand()

        // Edge to edge is the design: the loop is hidden and the visible strand runs off both
        // sides, so a render confined to one half means the geometry collapsed.
        assertThat(bitmap.inkInHalf(rightHalf = false)).isGreaterThan(0)
        assertThat(bitmap.inkInHalf(rightHalf = true)).isGreaterThan(0)
    }

    @Test
    fun `a right-handed string climbs to the top-right, where the counted beads stack`() {
        val bitmap = strand(count = 7)

        // The string enters bottom-left and leaves top-right, so the top-left quarter of the
        // stage is bare and the counted stack sits in the top-right one. This is the reference
        // the mirrored case below is measured against.
        assertThat(bitmap.inkInTopQuadrant(right = true))
            .isGreaterThan(bitmap.inkInTopQuadrant(right = false))
    }

    @Test
    fun `a left-handed string climbs the other way`() {
        val bitmap = strand(count = 7, leftHanded = true)

        // The mirror is the whole of what `tasbihLeftHanded` does to the string, and nothing
        // else on the screen reports which way the beads advance.
        assertThat(bitmap.inkInTopQuadrant(right = false))
            .isGreaterThan(bitmap.inkInTopQuadrant(right = true))
    }

    @Test
    fun `wood beads are painted in wood colours`() {
        val (r, g, b) = strand(design = BeadDesigns.Wood).paintedColour()

        // Warm: red dominates. The check that matters is against jade below — a `drawBead` that
        // ignored the design's stops would paint every material identically.
        assertThat(r).isGreaterThan(b)
        assertThat(r).isGreaterThan(g)
    }

    @Test
    fun `jade beads are painted in jade colours`() {
        val (r, g, _) = strand(design = BeadDesigns.Jade).paintedColour()

        assertThat(g).isGreaterThan(r)
    }

    @Test
    fun `an unknown design key falls back to the default rather than failing`() {
        // A persisted key from a design that has since been removed must not leave the counter
        // blank — `byKey` is the only thing standing between that and an empty screen.
        assertThat(BeadDesigns.byKey("no-such-material")).isSameInstanceAs(BeadDesigns.Default)
        assertThat(BeadDesigns.byKey(null)).isSameInstanceAs(BeadDesigns.Default)
        assertThat(BeadDesigns.byKey("jade")).isSameInstanceAs(BeadDesigns.Jade)
        assertThat(BeadDesigns.all.map { it.key }).containsNoDuplicates()
    }

    @Test
    fun `a tap on the strand counts one bead`() {
        var increments = 0
        strand(onIncrement = { increments++ })

        composeRule.onRoot().performClick()
        composeRule.waitForIdle()

        // A press with no movement is a tap, and one gesture is one bead — this is the beads-mode
        // equivalent of the classic circle's tap, and it writes to Room the same way.
        assertThat(increments).isEqualTo(1)
    }

    @Test
    fun `a tap near any corner of the stage counts one bead`() {
        // The whole stage is the tap target, not the beads: a tap well away from the string
        // still counts. Four corners, four taps, four beads.
        var increments = 0
        strand(onIncrement = { increments++ })

        composeRule.onRoot().performTouchInput { click(Offset(left + 4f, top + 4f)) }
        composeRule.onRoot().performTouchInput { click(Offset(right - 4f, top + 4f)) }
        composeRule.onRoot().performTouchInput { click(Offset(left + 4f, bottom - 4f)) }
        composeRule.onRoot().performTouchInput { click(Offset(right - 4f, bottom - 4f)) }
        composeRule.waitForIdle()

        assertThat(increments).isEqualTo(4)
    }

    @Test
    fun `a swipe along the string counts one bead however far it goes`() {
        var increments = 0
        strand(onIncrement = { increments++ })

        // The string climbs bottom-left to top-right, so a swipe that way is a bead pushed along
        // it. One gesture is one bead however far it travels — a swipe that counted by distance
        // would run the tasbih up by ten on one long stroke.
        composeRule.onRoot().performTouchInput {
            swipe(
                start = Offset(left + width * 0.1f, bottom - height * 0.2f),
                end = Offset(right - width * 0.1f, top + height * 0.2f),
                durationMillis = 300,
            )
        }
        composeRule.waitForIdle()

        assertThat(increments).isEqualTo(1)
    }

    @Test
    fun `a swipe against the string counts nothing`() {
        var increments = 0
        strand(onIncrement = { increments++ })

        // A finger that moves the wrong way is not a tap and not a push: it must not count.
        composeRule.onRoot().performTouchInput {
            swipe(
                start = Offset(right - width * 0.2f, top + height * 0.3f),
                end = Offset(left + width * 0.2f, bottom - height * 0.3f),
                durationMillis = 300,
            )
        }
        composeRule.waitForIdle()

        assertThat(increments).isEqualTo(0)
    }

    @Test
    fun `the beads are announced as a button that counts`() {
        var increments = 0
        strand(onIncrement = { increments++ })

        // The live region for the count is the chip's (TasbihScreenTest pins it); the stage is
        // the button TalkBack activates.
        composeRule.onNode(
            androidx.compose.ui.test.SemanticsMatcher.expectValue(
                androidx.compose.ui.semantics.SemanticsProperties.Role,
                androidx.compose.ui.semantics.Role.Button,
            )
        ).assertExists()

        // TalkBack cannot tap a canvas at a point; the stage is a button whose action counts.
        composeRule.onNode(
            androidx.compose.ui.test.hasContentDescription(
                androidx.test.core.app.ApplicationProvider
                    .getApplicationContext<android.content.Context>()
                    .getString(com.arshadshah.nimaz.core.ui.R.string.tap_to_count)
            )
        ).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)

        assertThat(increments).isEqualTo(1)
    }

    /**
     * Renders the string at 1, raises it to 2 (which pulls the next bead across the gap), and
     * captures it five frames (~80ms) into the springs and again once everything has settled.
     */
    private fun midFlightThenSettled(reducedMotion: Boolean): Pair<Bitmap, Bitmap> {
        val count = androidx.compose.runtime.mutableIntStateOf(1)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    TasbihBeads(
                        count = count.intValue,
                        onIncrement = {},
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.runOnUiThread { count.intValue = 2 }
        // Frame by frame, idling between: the state write, the recomposition, the effect's
        // launch and the animation's first frame each need their own turn of the loop.
        repeat(6) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        val midFlight = snapshot()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        return midFlight to snapshot()
    }

    @Test
    fun `a counted bead slides along the string rather than jumping`() {
        val (midFlight, settled) = midFlightThenSettled(reducedMotion = false)

        // Five frames in, the springs are still carrying the bead across the gap, so the frame
        // differs from the one it settles into.
        assertThat(midFlight.sameAs(settled)).isFalse()
    }

    @Test
    fun `with animations removed a counted bead jumps straight to its stack`() {
        val (midFlight, settled) = midFlightThenSettled(reducedMotion = true)

        // "Remove animations" is a request not to move things across the screen: the very next
        // frame is already the settled one.
        assertThat(midFlight.sameAs(settled)).isTrue()
    }

    // ── The pull ───────────────────────────────────────────────────────────────

    private val strandState = BeadStrandState()

    /** Composes a live (animated) strand with a hoisted state, counting increments. */
    private fun liveStrand(count: Int = 5, onIncrement: () -> Unit = {}) {
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    TasbihBeads(
                        count = count,
                        onIncrement = onIncrement,
                        reducedMotion = false,
                        state = strandState,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** The unit vector across the gap, and how far a full pull travels, in pixels. */
    private fun pullAxis(): Pair<Offset, Float> {
        val g = checkNotNull(strandState.geometry)
        val a = g.string.point(g.layout.bottom)
        val b = g.string.point(g.layout.top)
        val d = b - a
        return d / d.getDistance() to (g.layout.top - g.layout.bottom + g.layout.pitch)
    }

    /** Drags from the stage's centre [fraction] of a full pull along the string, in [steps] moves. */
    private fun pull(fraction: Float, steps: Int = 12, release: Boolean = true) {
        val (unit, travel) = pullAxis()
        val step = unit * (travel * fraction / steps)
        composeRule.onRoot().performTouchInput {
            down(center)
            repeat(steps) { moveBy(step, delayMillis = 32) }
            if (release) up()
        }
    }

    @Test
    fun `a slow drag past a third of the way counts one`() {
        var increments = 0
        liveStrand(onIncrement = { increments++ })

        pull(fraction = 0.6f)
        composeRule.waitForIdle()

        assertThat(increments).isEqualTo(1)
    }

    @Test
    fun `a short drag along the string counts nothing and springs back`() {
        var increments = 0
        liveStrand(onIncrement = { increments++ })

        pull(fraction = 0.2f)
        composeRule.waitForIdle()

        assertThat(increments).isEqualTo(0)
        assertThat(strandState.progress).isEqualTo(0f)
        // Bead 5 is back at the bottom of the gap.
        val g = checkNotNull(strandState.geometry)
        assertThat(strandState.motion.positions[5]).isWithin(1f).of(g.layout.bottom)
    }

    @Test
    fun `the next bead follows the finger along the string`() {
        liveStrand()
        composeRule.mainClock.autoAdvance = false

        pull(fraction = 0.5f, release = false)
        repeat(30) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        val g = checkNotNull(strandState.geometry)
        assertThat(strandState.dragging).isTrue()
        assertThat(strandState.progress).isWithin(0.05f).of(0.5f)
        // The lead bead has tracked the finger to about halfway across the gap...
        val halfway = (g.layout.bottom + g.layout.top) / 2f
        assertThat(strandState.motion.positions[5]).isWithin(g.radius).of(halfway)
        // ...and the bead behind it has moved up after it.
        assertThat(strandState.motion.positions[6]).isGreaterThan(g.layout.bottom - g.layout.pitch + 1f)
        composeRule.onRoot().performTouchInput { up() }
    }

    @Test
    fun `a count recomposes the strand once and its animation recomposes nothing`() {
        val count = androidx.compose.runtime.mutableIntStateOf(5)
        composeRule.setContent {
            MaterialTheme {
                TasbihBeads(
                    count = count.intValue,
                    onIncrement = { count.intValue++ },
                    reducedMotion = false,
                    state = strandState,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        val compositions = strandState.compositions
        val frames = strandState.frame.intValue

        repeat(5) {
            composeRule.onRoot().performClick()
            composeRule.waitForIdle()
        }

        assertThat(count.intValue).isEqualTo(10)
        // One recomposition per count: the springs only invalidate the draw pass...
        assertThat(strandState.compositions - compositions).isAtMost(5)
        // ...through the frame tick, which advanced many times to carry five beads across.
        // (Robolectric runs no draw pass unless the view is drawn into a canvas, so the tick is
        // what is counted here; the draw lambda is its only reader.)
        assertThat(strandState.frame.intValue - frames).isAtLeast(25)
    }

    @Test
    fun `fast taps each count at once and the springs chase`() {
        val count = androidx.compose.runtime.mutableIntStateOf(5)
        composeRule.setContent {
            MaterialTheme {
                TasbihBeads(
                    count = count.intValue,
                    onIncrement = { count.intValue++ },
                    reducedMotion = false,
                    state = strandState,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        repeat(4) {
            composeRule.onRoot().performClick()
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        // Every tap counted immediately, while the strand is still moving.
        assertThat(count.intValue).isEqualTo(9)
        val g = checkNotNull(strandState.geometry)
        assertThat(strandState.motion.positions[8]).isLessThan(g.layout.top - 1f)

        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertThat(strandState.motion.positions[8]).isWithin(0.5f).of(g.layout.top)
    }

    @Test
    fun `completing a round snaps to the new round and the head glows`() {
        val count = androidx.compose.runtime.mutableIntStateOf(32)
        composeRule.setContent {
            MaterialTheme {
                TasbihBeads(
                    count = count.intValue,
                    onIncrement = { count.intValue++ },
                    reducedMotion = false,
                    state = strandState,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { count.intValue = 33 }
        repeat(3) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        val g = checkNotNull(strandState.geometry)
        // Round two starts with every bead waiting and the head just above the gap: no frame
        // of 33 beads swinging round the loop.
        assertThat(strandState.motion.positions[0]).isWithin(0.5f).of(g.layout.bottom)
        assertThat(strandState.motion.positions[HEAD_COUNTED]).isGreaterThan(g.layout.top)
        assertThat(strandState.motion.glow).isGreaterThan(0f)
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertThat(strandState.motion.glow).isEqualTo(0f)
    }
}
