package com.arshadshah.nimaz.presentation.foundation.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign

/**
 * Whether a bar above scrolling content is shown in full or folded away, driven by the content's
 * scroll: reading on (scrolling down) folds it, scrolling back up brings it back.
 *
 * The bar is not hidden over the content — the caller lays the bar out above the content and
 * gives it less height while [collapsed], so the content takes the room it frees and nothing is
 * ever drawn over the text. The reader's position row is the first user
 * (`NimazReaderPositionRow`); any reader whose top furniture should step aside while reading can
 * take the same state.
 *
 * Attach [nestedScrollConnection] to an ancestor of the scrolling content with
 * `Modifier.nestedScroll`. A scroll only counts once it has travelled [threshold] in one
 * direction, so the small back-and-forth of a finger at rest does not flicker the bar.
 */
@Stable
class NimazCollapseOnScrollState internal constructor(
    initiallyCollapsed: Boolean,
    private val thresholdPx: Float,
) {
    /** True while the bar is folded away. */
    var collapsed: Boolean by mutableStateOf(initiallyCollapsed)
        private set

    /** Scroll travel in the current direction, in px: negative while reading on. */
    private var travel = 0f

    /** Show the bar in full — after a jump, say, so the reader sees where they landed. */
    fun expand() {
        collapsed = false
        travel = 0f
    }

    /** Fold the bar away. */
    fun collapse() {
        collapsed = true
        travel = 0f
    }

    /** Fold or unfold: a tap on a Mushaf page, which has no vertical scroll to do it. */
    fun toggle() {
        if (collapsed) expand() else collapse()
    }

    /**
     * The content moved by [dy] px: negative when it scrolled on, towards its end. Internal so
     * a test can drive it without a real fling.
     */
    internal fun onScrolled(dy: Float) {
        if (dy == 0f) return
        if (travel != 0f && sign(dy) != sign(travel)) travel = 0f
        travel += dy
        if (abs(travel) < thresholdPx) return
        val readingOn = travel < 0f
        if (readingOn != collapsed) collapsed = readingOn
        travel = 0f
    }

    /** Watches what the content actually scrolled, after it has scrolled. */
    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            onScrolled(consumed.y)
            return Offset.Zero
        }
    }

    internal companion object {
        fun saver(thresholdPx: Float): Saver<NimazCollapseOnScrollState, Boolean> = Saver(
            save = { it.collapsed },
            restore = { NimazCollapseOnScrollState(it, thresholdPx) },
        )
    }
}

/**
 * Remembers a [NimazCollapseOnScrollState], kept across a rotation.
 *
 * @param threshold how far the content must scroll one way before the bar changes.
 */
@Composable
fun rememberNimazCollapseOnScroll(
    initiallyCollapsed: Boolean = false,
    threshold: Dp = 12.dp,
): NimazCollapseOnScrollState {
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    return rememberSaveable(thresholdPx, saver = NimazCollapseOnScrollState.saver(thresholdPx)) {
        NimazCollapseOnScrollState(initiallyCollapsed, thresholdPx)
    }
}

/**
 * Calls [onTap] for a tap that nothing inside this element used — a tap on a Mushaf page's
 * margin or heading, but not one on a verse, which opens that verse's popup instead. Watches the
 * gesture after its children have seen it and never consumes it, so the page's own taps, long
 * presses and the pager's swipe all work as before.
 */
fun Modifier.onUnconsumedTap(onTap: () -> Unit): Modifier =
    pointerInput(onTap) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            if (down.isConsumed) return@awaitEachGesture
            // Null when the up was consumed (a verse took the tap) or the finger was dragged
            // off; both are someone else's gesture.
            val up = waitForUpOrCancellation(pass = PointerEventPass.Final) ?: return@awaitEachGesture
            if ((up.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                return@awaitEachGesture
            }
            onTap()
        }
    }
