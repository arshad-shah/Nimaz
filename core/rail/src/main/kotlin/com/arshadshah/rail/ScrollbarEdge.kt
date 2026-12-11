package com.arshadshah.rail

/**
 * How the thumb shares the screen edge with Android's back gesture.
 *
 * On gesture navigation (Android 10+) a swipe in from the left or right edge is *back*. A
 * vertical scrollbar lives on exactly that edge, so its thumb has to opt out of the gesture
 * (`systemGestureExclusion`) or the system steals every drag that starts on it. Opting out is
 * a loan the app takes from the user, and Android rations it:
 *
 *  - The system honours at most **200 dp of exclusion per side edge**, for the whole window.
 *    Anything past that is silently ignored — so a scrollbar that claims its full thumb on a
 *    short list can spend the entire budget and leave back unreachable along that edge.
 *  - The decision is made at **touch-down**. Exclusion added once a drag has started is too
 *    late, so "claim it only while dragging" never lets a drag begin at the edge at all.
 *  - The **bottom** edge (home / recents) cannot be excluded. A horizontal bar has nothing to
 *    gain there except the two corners, where it would only block back.
 */

/** Android's per-edge cap on gesture exclusion (`View.setSystemGestureExclusionRects`). */
internal const val MAX_EDGE_EXCLUSION_DP = 200f

/**
 * The span along the track, in px relative to the thumb's start, that the thumb claims from
 * the back gesture: centred on the thumb, never longer than [capPx]. Returns `null` for a
 * thumb too small to claim anything.
 */
internal fun edgeExclusionSpan(thumbLength: Float, capPx: Float): ClosedFloatingPointRange<Float>? {
    if (!thumbLength.isFinite() || !capPx.isFinite() || thumbLength <= 0f || capPx <= 0f) return null
    val claimed = minOf(thumbLength, capPx)
    val start = (thumbLength - claimed) / 2f
    return start..(start + claimed)
}

/**
 * Whether the thumb claims the edge from the back gesture right now.
 *
 * Called on every recomposition that changes one of the inputs; the result decides whether
 * `systemGestureExclusion` is in the thumb's modifier chain at the moment the next finger
 * lands.
 *
 * Only asked for a vertical bar that can scroll; a horizontal bar never claims the edge.
 *
 * @param visible  the thumb is drawn and touchable (an auto-hidden bar is not).
 * @param dragging the user is holding the thumb right now.
 * @param scrolling the list is moving (a fling, a programmatic scroll, or a drag of the list).
 * @param alwaysVisible the style keeps the bar on screen even at rest.
 */
internal fun claimsBackEdge(
    visible: Boolean,
    dragging: Boolean,
    scrolling: Boolean,
    alwaysVisible: Boolean,
): Boolean {
    if (dragging) return true // never let back steal a drag already under way
    if (!visible) return false // an auto-hidden bar has nothing to grab
    // An always-visible bar at rest is permanent furniture: claiming the edge there would take
    // back away along it for as long as the screen is open. Yield it; the 48 dp touch target still
    // reaches past the system's edge zone, so the thumb stays grabbable from its inner side.
    // While the list moves, the user is mid-navigation of the list, so the thumb takes the edge.
    return !alwaysVisible || scrolling
}
