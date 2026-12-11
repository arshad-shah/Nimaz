package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot
import kotlin.math.sqrt

/*
 * The 33-bead strand, as arithmetic: where each item sits along the string for a count and a
 * drag, how it springs there, and what a drag means. Nothing here draws or touches a pointer, so
 * all of it is pinned by `TasbihBeadGeometryTest` on the JVM; `TasbihBeads` only reads it.
 *
 * Positions are **arc lengths** along the string (see [BeadString]): larger is further up the
 * string, towards the counted end.
 */

/** Beads on the strand, whatever the dhikr's target: a 99 or 100 target keeps one 33-bead strand. */
internal const val STRAND_BEADS = 33

/** A marker bead sits after the 11th and 22nd bead: between bead index m-1 and m. */
internal val STRAND_MARKERS = intArrayOf(11, 22)

/** Item indices: 0..32 are the beads, then the two markers, then the head on each arm. */
internal const val HEAD_COUNTED = STRAND_BEADS + 2
internal const val HEAD_WAITING = STRAND_BEADS + 3
internal const val STRAND_ITEMS = STRAND_BEADS + 4

/** Release past this much of the pull and the bead is counted. */
internal const val COMMIT_PROGRESS = 0.35f

/** The item index of the marker that sits before bead [m] (11 or 22). */
internal fun markerItem(m: Int): Int = STRAND_BEADS + STRAND_MARKERS.indexOf(m)

/** Where on the strand a running total puts the beads: one bead per count, round after round. */
internal fun strandIndex(count: Int): Int = Math.floorMod(count, STRAND_BEADS)

/** Springs nearer the gap are stiffer, so the strand ripples outwards; the dragged bead stiffest. */
internal fun springStiffness(rank: Int, dragged: Boolean): Float =
    if (dragged) DRAGGED_STIFFNESS else BASE_STIFFNESS / (1f + 0.18f * rank)

private const val BASE_STIFFNESS = 520f
private const val DRAGGED_STIFFNESS = 1400f
private const val DAMPING_OF_CRITICAL = 0.72f

/**
 * Where every item rests for a count, on a string [length] long with beads of [radius] spaced
 * [pitch] apart (centre to centre).
 *
 * The gap sits at the middle of the string. Counted beads stack **above** it, the newest nearest;
 * waiting beads stack **below** it, the next to count nearest. Each arm is packed bead to bead
 * along the curve, so anything past a stage edge is simply off-screen. The head bead closes the
 * loop on both arms: after the oldest counted bead, and after the last waiting one.
 */
internal class BeadStrandLayout(val length: Float, val radius: Float, val pitch: Float) {

    val gapCentre = length * 0.5f
    /** Where the newest counted bead rests, and the next waiting bead. */
    val top = gapCentre + GAP_HALF * radius
    val bottom = gapCentre - GAP_HALF * radius
    /** Centre of a marker to the centre of the bead either side of it. */
    val markerGap = MARKER_GAP * radius
    private val headGap = HEAD_GAP * radius

    /** Rest pose for each count 0..33 (33 = every bead counted, the instant before a wrap). */
    private val rests = Array(STRAND_BEADS + 1) { FloatArray(STRAND_ITEMS) }
    private val rankTable = Array(STRAND_BEADS + 1) { IntArray(STRAND_ITEMS) }

    init {
        for (k in 0..STRAND_BEADS) rest(k, rests[k], rankTable[k])
    }

    /**
     * The pose for count [k] (0..32) with the lead bead pulled [p] of the way across, written into
     * [out]. A full pull is exactly the next count's rest, so a commit never jumps.
     */
    fun layout(k: Int, p: Float, out: FloatArray) {
        val a = rests[k]
        val b = rests[(k + 1).coerceAtMost(STRAND_BEADS)]
        val t = p.coerceIn(0f, 1f)
        for (i in 0 until STRAND_ITEMS) out[i] = a[i] + (b[i] - a[i]) * t
    }

    /** How far each item is from the gap, in items along its arm (0 = nearest). */
    fun ranks(k: Int, out: IntArray) {
        rankTable[k].copyInto(out)
    }

    /**
     * The closest two neighbouring items may sit, [lower] below [upper] on the string: each one's
     * reach towards the other. A head reaches far on its tassel side, barely on the other.
     */
    fun minSeparation(lower: Int, upper: Int): Float = reach(lower, up = true) + reach(upper, up = false)

    private fun reach(item: Int, up: Boolean): Float = when (item) {
        HEAD_COUNTED -> if (up) HEAD_LENGTH * radius else HEAD_BACK * radius
        HEAD_WAITING -> if (up) HEAD_BACK * radius else HEAD_LENGTH * radius
        in STRAND_BEADS until HEAD_COUNTED -> MARKER_SIZE * radius
        else -> radius
    }

    private fun rest(k: Int, s: FloatArray, rank: IntArray) {
        // Counted arm: newest (k-1) at the top of the gap, climbing to the oldest (0).
        var at = top
        var r = 0
        for (idx in k - 1 downTo 0) {
            val marker = markerAfter(idx)
            if (marker >= 0) {
                if (idx < k - 1) {
                    // Between two counted beads: widen that one step to fit it.
                    s[marker] = at - pitch + markerGap
                    at = s[marker] + markerGap
                } else {
                    // Its next bead is still waiting: it hangs just below the newest counted bead.
                    s[marker] = at - markerGap
                }
                rank[marker] = r
            }
            s[idx] = at
            rank[idx] = r++
            at += pitch
        }
        s[HEAD_COUNTED] = if (k == 0) top + HEAD_ALONE * radius else at - pitch + headGap
        rank[HEAD_COUNTED] = r

        // Waiting arm: the next bead (k) at the bottom of the gap, descending to the last (32).
        at = bottom
        r = 0
        for (idx in k until STRAND_BEADS) {
            s[idx] = at
            rank[idx] = r++
            at -= pitch
            val marker = markerAfter(idx)
            if (marker >= 0) {
                s[marker] = at + pitch - markerGap
                rank[marker] = r
                at = s[marker] - markerGap
            }
        }
        s[HEAD_WAITING] = if (k == STRAND_BEADS) bottom - HEAD_ALONE * radius else at + pitch - headGap
        rank[HEAD_WAITING] = r
    }

    /** The marker between bead [idx] and bead idx+1, or -1. */
    private fun markerAfter(idx: Int): Int {
        val m = STRAND_MARKERS.indexOf(idx + 1)
        return if (m < 0) -1 else STRAND_BEADS + m
    }

    companion object {
        /** Half the bare string between the two arms, in bead radii. */
        const val GAP_HALF = 3.2f
        /** Marker radius, in bead radii. */
        const val MARKER_SIZE = 0.55f
        const val MARKER_GAP = 1.58f
        /** Head anchor to the neighbouring bead's centre; the head reaches [HEAD_BACK] back. */
        const val HEAD_GAP = 1.25f
        const val HEAD_BACK = 0.2f
        /** The head's body plus tassel, from its anchor. */
        const val HEAD_LENGTH = 4.2f
        /** Where the head sits with no bead on its arm. */
        const val HEAD_ALONE = 0.9f
        /** Bead radius as a share of the stage width. */
        const val RADIUS_OF_WIDTH = 0.05f

        fun radiusFor(width: Float, min: Float, max: Float): Float =
            (width * RADIUS_OF_WIDTH).coerceIn(min, max)
    }
}

/**
 * Every item on a spring towards its target. Plain arrays and no allocation per frame: the
 * counter steps this from its frame loop and only the draw pass reads it.
 */
internal class BeadStrandMotion {
    val positions = FloatArray(STRAND_ITEMS)
    private val velocities = FloatArray(STRAND_ITEMS)

    /** The head's end-of-round glow, 1 to 0. */
    var glow = 0f

    fun snap(target: FloatArray) {
        target.copyInto(positions)
        velocities.fill(0f)
    }

    /**
     * Advance [dt] seconds towards [target]. [lead] is the bead being pulled; while [dragging] it
     * tracks the finger on the stiffest spring. Under [reduced] motion everything lands at once.
     * Returns whether anything is still moving (more than [epsilon] off, or faster than it).
     */
    fun step(
        dt: Float,
        target: FloatArray,
        ranks: IntArray,
        lead: Int,
        dragging: Boolean,
        reduced: Boolean,
        epsilon: Float,
    ): Boolean {
        if (reduced) {
            snap(target)
            glow = (glow - dt * GLOW_FADE).coerceAtLeast(0f)
            return glow > 0f
        }
        var moving = false
        val speedEpsilon = epsilon * 7f
        for (i in 0 until STRAND_ITEMS) {
            val k = springStiffness(ranks[i], dragged = dragging && i == lead)
            val c = 2f * sqrt(k) * DAMPING_OF_CRITICAL
            val a = k * (target[i] - positions[i]) - c * velocities[i]
            velocities[i] += a * dt
            positions[i] += velocities[i] * dt
            if (kotlin.math.abs(target[i] - positions[i]) > epsilon ||
                kotlin.math.abs(velocities[i]) > speedEpsilon
            ) {
                moving = true
            } else if (!dragging || i != lead) {
                positions[i] = target[i]
                velocities[i] = 0f
            }
        }
        if (glow > 0f) {
            glow = (glow - dt * GLOW_FADE).coerceAtLeast(0f)
            moving = true
        }
        return moving
    }

    private companion object {
        const val GLOW_FADE = 1.6f
    }
}

/**
 * What a gesture on the stage means. The lead bead's progress is the finger's movement projected
 * on the chord across the gap ([from] the bottom of the gap [to] its top), over [travel]; a drag
 * across or against the string makes none. On release it counts when the pull passed
 * [COMMIT_PROGRESS], or when the finger hardly moved at all (a tap, under [tapSlop]).
 */
internal class BeadDrag(from: Offset, to: Offset, private val travel: Float, private val tapSlop: Float) {
    private val unit: Offset = run {
        val d = to - from
        val m = hypot(d.x, d.y)
        if (m > 0f) Offset(d.x / m, d.y / m) else Offset(1f, 0f)
    }

    fun progress(total: Offset): Float =
        if (travel <= 0f) 0f else ((total.x * unit.x + total.y * unit.y) / travel).coerceIn(0f, 1f)

    fun commits(progress: Float, furthest: Float): Boolean =
        furthest < tapSlop || progress > COMMIT_PROGRESS
}
