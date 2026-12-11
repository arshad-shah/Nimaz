package com.arshadshah.nimaz.presentation.screens.tasbih

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.theme.BeadColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Hand-drawn tasbih (misbaha): a real 33-bead loop across the stage.
 *
 * One smooth string runs **off-screen at the bottom-left to off-screen at the top-right**
 * (mirrored for a left-handed user). Counted beads stack above a gap in the middle, the newest
 * nearest it; waiting beads stack below it, the next to count nearest. Each arm is packed bead to
 * bead, so the picture changes with the count: the counted side fills, the waiting side thins.
 * Gold marker beads sit after the 11th and 22nd bead, and a long gold head bead with a tassel
 * closes the loop — just above the gap at the start of a round, rising into view below it near
 * the end. A 99, 100 or 1000 target keeps one 33-bead strand ([strandIndex]).
 *
 * Every item is on a spring towards where [BeadStrandLayout] puts it, stiffer near the gap, so a
 * count ripples down the strand rather than jumping. **The whole stage is the tap target**: a tap
 * counts one; a drag along the string pulls the next bead after the finger and counts one on
 * release past [COMMIT_PROGRESS], otherwise springs back; a drag across or against the string
 * counts nothing. Under "remove animations" every item lands at once.
 *
 * Controlled: [count] (the running total) is the source of truth and each gesture calls
 * [onIncrement] once. The springs run in a frame loop that writes plain arrays and invalidates
 * only the draw pass, so a count recomposes this once and its animation recomposes nothing.
 */
@Composable
internal fun TasbihBeads(
    count: Int,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    design: BeadDesign = BeadDesigns.Default,
    leftHanded: Boolean = false,
    reducedMotion: Boolean = rememberReducedMotion(),
    state: BeadStrandState = remember { BeadStrandState() },
) {
    val increment by rememberUpdatedState(onIncrement)
    val currentCount = rememberUpdatedState(count)
    SideEffect { state.compositions++ }

    val density = LocalDensity.current
    val size = state.size
    val geometry = remember(size, leftHanded, density, design.pack) {
        if (size.width <= 0 || size.height <= 0) {
            null
        } else with(density) {
            StrandGeometry(
                width = size.width.toFloat(),
                height = size.height.toFloat(),
                mirrored = leftHanded,
                radius = BeadStrandLayout.radiusFor(size.width.toFloat(), MIN_RADIUS.toPx(), MAX_RADIUS.toPx()),
                pack = design.pack,
                tapSlop = TAP_SLOP.toPx(),
                epsilon = SETTLE.toPx(),
            )
        }
    }
    SideEffect { state.geometry = geometry }

    LaunchedEffect(state, reducedMotion) {
        snapshotFlow { StrandKey(currentCount.value, state.progress, state.dragging, state.geometry) }
            .collectLatest { key ->
                val g = key.geometry ?: return@collectLatest
                state.sync(key.count, g)
                var last = 0L
                do {
                    val moving = withFrameNanos { now ->
                        val dt = if (last == 0L) FRAME_SECONDS else ((now - last) / 1e9f).coerceIn(0f, MAX_STEP)
                        last = now
                        state.advance(dt, reducedMotion, g)
                    }
                } while (moving)
                // A committed bead waits on the counted side for the new count. If none comes (the
                // increment was dropped), it goes back rather than sitting there for good.
                if (state.held && !state.dragging) {
                    delay(HOLD_MILLIS)
                    state.release()
                }
            }
    }

    val countLabel = stringResource(R.string.tap_to_count)

    Canvas(
        modifier = modifier
            .onSizeChanged { state.size = it }
            // The string's ends lie outside the stage on purpose; on a tablet, where the stage is
            // narrower than the window, they are cut at the stage's edges rather than left
            // hanging in the margin.
            .clipToBounds()
            .semantics {
                role = Role.Button
                contentDescription = countLabel
                onClick { state.commit(increment); true }
            }
            .pointerInput(state) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val g = state.geometry ?: return@awaitEachGesture
                    var furthest = 0f
                    var progress = 0f
                    var released = false
                    state.dragging = true
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                released = true
                                break
                            }
                            val total = change.position - down.position
                            furthest = maxOf(furthest, total.getDistance())
                            progress = g.drag.progress(total)
                            state.progress = progress
                            if (progress > 0f) change.consume()
                        }
                    } finally {
                        state.dragging = false
                        if (released && g.drag.commits(progress, furthest)) {
                            state.commit(increment)
                        } else {
                            state.progress = 0f
                        }
                    }
                }
            }
    ) {
        state.frame.intValue // the frame loop's tick: redraw, never recompose
        val g = state.geometry ?: return@Canvas
        drawStrand(g, state, design)
    }
}

private val MIN_RADIUS = 13.dp
private val MAX_RADIUS = 19.dp
private val TAP_SLOP = 10.dp
private val SETTLE = 0.3.dp
private const val FRAME_SECONDS = 0.016f
private const val MAX_STEP = 0.032f
private const val HOLD_MILLIS = 400L

private data class StrandKey(val count: Int, val progress: Float, val dragging: Boolean, val geometry: StrandGeometry?)

/** Everything the strand needs that depends only on the stage's size and handedness. */
internal class StrandGeometry(
    width: Float,
    height: Float,
    mirrored: Boolean,
    val radius: Float,
    pack: Float,
    val tapSlop: Float,
    val epsilon: Float,
) {
    val string = BeadString(width, height, mirrored)
    val layout = BeadStrandLayout(string.length, radius, radius * pack)
    val path: Path = string.path()
    val drag = BeadDrag(
        from = string.point(layout.bottom),
        to = string.point(layout.top),
        travel = layout.top - layout.bottom + layout.pitch,
        tapSlop = tapSlop,
    )
}

/**
 * The strand's live state: the drag, the springs and the frame tick. Hoisted so a test can see
 * how often the counter recomposed ([compositions]) against how many frames it animated ([frame]).
 */
@Stable
internal class BeadStrandState {
    var size by mutableStateOf(IntSize.Zero)
    var geometry by mutableStateOf<StrandGeometry?>(null)

    /** How far the lead bead is pulled across the gap, 0..1. */
    var progress by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)

    /** A bead was committed and is waiting on the counted side for the new count. */
    var held by mutableStateOf(false)
        private set

    /** Bumped once per animation frame; only the draw pass reads it. */
    val frame = mutableIntStateOf(0)

    val motion = BeadStrandMotion()
    var compositions = 0

    /** The count the strand is drawn for, and the geometry its springs were last snapped to. */
    var shownCount = 0
        private set
    private var synced = false
    private var snappedTo: StrandGeometry? = null
    private val target = FloatArray(STRAND_ITEMS)
    private val ranks = IntArray(STRAND_ITEMS)

    fun commit(increment: () -> Unit) {
        progress = 1f
        held = true
        increment()
    }

    fun release() {
        held = false
        progress = 0f
    }

    /** Take in a new [count]: the next bead is pulled on springs; a new round or a reset snaps. */
    fun sync(count: Int, g: StrandGeometry) {
        if (!synced || snappedTo !== g) {
            synced = true
            snappedTo = g
            shownCount = count
            g.layout.layout(strandIndex(count), if (held) progress else 0f, target)
            motion.snap(target)
            return
        }
        if (count == shownCount) return
        val previous = shownCount
        shownCount = count
        release()
        val sameRound = count > previous &&
            Math.floorDiv(count, STRAND_BEADS) == Math.floorDiv(previous, STRAND_BEADS)
        if (!sameRound) {
            g.layout.layout(strandIndex(count), 0f, target)
            motion.snap(target)
            // A round completed by counting (not a reset or an undo): the head glows.
            if (count > previous && count - previous <= STRAND_BEADS) motion.glow = 1f
        }
    }

    /** One frame of the springs; true while anything is still moving. */
    fun advance(dt: Float, reduced: Boolean, g: StrandGeometry): Boolean {
        val k = strandIndex(shownCount)
        g.layout.layout(k, progress, target)
        g.layout.ranks(k, ranks)
        val moving = motion.step(dt, target, ranks, lead = k, dragging = dragging, reduced = reduced, epsilon = g.epsilon)
        frame.intValue++
        return moving
    }
}

/**
 * Reads the system's "remove animations" setting (animator duration scale 0). Read once per
 * composition of the counter; it changes from Settings, which recreates the activity anyway.
 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * The string's geometry: a cubic Bézier sampled to an arc-length table, so beads are placed by
 * distance along the curve and slide along it rather than cutting the corner.
 *
 * The control points are the approved prototype's: the curve starts 45% of the width *left* of
 * the stage below its bottom and ends 45% *right* of it above its top, so both ends are well
 * off-screen and there is room along it for a whole 33-bead arm. Mirrored, it runs bottom-right
 * to top-left.
 */
internal class BeadString(val width: Float, val height: Float, mirrored: Boolean) {

    /** The four control points, in stage pixels. */
    val controls: List<Offset> = listOf(
        Offset(-0.45f * width, 1.25f * height),
        Offset(0.25f * width, 0.68f * height),
        Offset(0.72f * width, 0.34f * height),
        Offset(1.45f * width, -0.22f * height),
    ).map { if (mirrored) Offset(width - it.x, it.y) else it }

    val start: Offset get() = controls.first()
    val end: Offset get() = controls.last()

    private val xs = FloatArray(SAMPLES + 1)
    private val ys = FloatArray(SAMPLES + 1)
    private val cum = FloatArray(SAMPLES + 1)

    /** Arc length of the whole curve, on-screen and off. */
    val length: Float

    /** Arc length at which the curve first comes into the stage, and last leaves it. */
    val enter: Float
    val exit: Float

    init {
        val (p0, p1, p2, p3) = controls
        for (i in 0..SAMPLES) {
            val t = i.toFloat() / SAMPLES
            val u = 1f - t
            val a = u * u * u
            val b = 3f * u * u * t
            val c = 3f * u * t * t
            val d = t * t * t
            xs[i] = a * p0.x + b * p1.x + c * p2.x + d * p3.x
            ys[i] = a * p0.y + b * p1.y + c * p2.y + d * p3.y
            cum[i] = if (i == 0) 0f else cum[i - 1] + hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
        }
        length = cum[SAMPLES]
        val inside = (0..SAMPLES).filter { xs[it] in 0f..width && ys[it] in 0f..height }
        enter = inside.firstOrNull()?.let { cum[it] } ?: 0f
        exit = inside.lastOrNull()?.let { cum[it] } ?: length
    }

    /** The point [s] pixels along the curve, clamped to its ends. */
    fun point(s: Float): Offset {
        if (s <= 0f) return Offset(xs[0], ys[0])
        if (s >= length) return Offset(xs[SAMPLES], ys[SAMPLES])
        var lo = 0
        var hi = SAMPLES
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (cum[mid] < s) lo = mid else hi = mid
        }
        val seg = cum[hi] - cum[lo]
        val f = if (seg > 0f) (s - cum[lo]) / seg else 0f
        return Offset(lerp(xs[lo], xs[hi], f), lerp(ys[lo], ys[hi], f))
    }

    /** The cord as a path, including the parts that run off the stage. */
    fun path(): Path = Path().apply {
        moveTo(xs[0], ys[0])
        for (i in 1..SAMPLES) lineTo(xs[i], ys[i])
    }

    private companion object {
        const val SAMPLES = 256
    }
}

private fun DrawScope.drawStrand(g: StrandGeometry, state: BeadStrandState, design: BeadDesign) {
    val r = g.radius
    drawPath(g.path, color = design.cord, style = Stroke(width = r * 0.16f, cap = StrokeCap.Round))

    val s = state.motion.positions
    val lead = strandIndex(state.shownCount)
    fun visible(i: Int) = s[i] >= 0f && s[i] <= g.string.length

    // Beads first, the lead last so it passes over its neighbours mid-pull; markers and the
    // head never overlap a bead, so their order is free.
    for (i in 0 until STRAND_BEADS) {
        if (i == lead || !visible(i)) continue
        drawStrandBead(g.string.point(s[i]), r, design)
    }
    for (m in STRAND_MARKERS) {
        val i = markerItem(m)
        if (visible(i)) design.drawBead(this, g.string.point(s[i]), r * BeadStrandLayout.MARKER_SIZE, design.accent)
    }
    if (visible(HEAD_COUNTED)) drawHead(g, s[HEAD_COUNTED], up = true, glow = state.motion.glow, design = design)
    if (visible(HEAD_WAITING)) drawHead(g, s[HEAD_WAITING], up = false, glow = state.motion.glow, design = design)
    if (lead in 0 until STRAND_BEADS && visible(lead)) drawStrandBead(g.string.point(s[lead]), r, design)
}

private fun DrawScope.drawStrandBead(center: Offset, r: Float, design: BeadDesign) {
    drawCircle(Color.Black.copy(alpha = 0.35f), r, center + Offset(0f, r * 0.12f))
    design.drawBead(this, center, r, design.resting)
}

/**
 * The head bead: a long gold body with a three-strand tassel, pointing away from its bead along
 * the string ([up] on the counted arm). After a round it glows briefly.
 */
private fun DrawScope.drawHead(g: StrandGeometry, at: Float, up: Boolean, glow: Float, design: BeadDesign) {
    val r = g.radius
    val c = g.string.point(at)
    val ahead = g.string.point(at + if (up) r * 2.4f else -r * 2.4f)
    val degrees = Math.toDegrees(atan2((ahead.y - c.y).toDouble(), (ahead.x - c.x).toDouble())).toFloat()
    val gold = design.accent
    withTransform({
        translate(c.x, c.y)
        rotate(degrees, pivot = Offset.Zero)
    }) {
        if (glow > 0f) {
            drawOval(
                color = gold[1].copy(alpha = glow * 0.45f),
                topLeft = Offset(r - r * 2.4f, -r * 1.4f),
                size = Size(r * 4.8f, r * 2.8f),
            )
        }
        drawRoundRect(
            brush = Brush.verticalGradient(gold, startY = -r * 0.62f, endY = r * 0.62f),
            topLeft = Offset(-r * BeadStrandLayout.HEAD_BACK, -r * 0.62f),
            size = Size(r * 2.6f, r * 1.24f),
            cornerRadius = CornerRadius(r * 0.6f),
        )
        val knot = Offset(r * 2.4f, 0f)
        for (end in listOf(Offset(r * 4.0f, -r * 0.7f), Offset(r * 4.2f, 0f), Offset(r * 4.0f, r * 0.7f))) {
            drawLine(gold[1], knot, end, strokeWidth = r * 0.11f, cap = StrokeCap.Round)
        }
    }
}

// Preview

@Preview(
    name = "Tasbih Beads",
    widthDp = 360,
    heightDp = 520,
    showBackground = true,
    backgroundColor = 0xFF0B100E
)
@Composable
private fun TasbihBeadsPreview() {
    var count by remember { mutableIntStateOf(20) }
    Box(
        modifier = Modifier
            .background(BeadColors.TrayBackground)
            .size(360.dp, 520.dp)
    ) {
        TasbihBeads(
            count = count,
            onIncrement = { count++ },
            design = BeadDesigns.Wood,
            modifier = Modifier.fillMaxSize()
        )
    }
}
