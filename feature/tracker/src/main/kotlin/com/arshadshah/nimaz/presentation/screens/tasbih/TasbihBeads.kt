package com.arshadshah.nimaz.presentation.screens.tasbih

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.theme.BeadColors
import kotlin.math.hypot

/** How many beads each stack shows at most — "a few at each end". */
internal const val MAX_BEADS_PER_STACK = 6

/** How long a bead takes to slide from the lower stack to the upper one. */
internal const val BEAD_TRAVEL_MILLIS = 300

/**
 * Ease-out with a slight overshoot: the bead runs a few percent past its slot and settles back.
 * The same curve as the approved design (`1 + 2.2(k-1)^3 + 1.2(k-1)^2`, capped at 1.04).
 */
internal val BeadOvershoot = Easing { k ->
    val x = k - 1f
    (1f + 2.2f * x * x * x + 1.2f * x * x).coerceAtMost(1.04f)
}

/**
 * Hand-drawn tasbih (misbaha), edge to edge.
 *
 * One smooth string runs the full width of the stage: it **enters off-screen at the bottom-left
 * and leaves off-screen at the top-right** (mirrored for a left-handed user), so it reads as one
 * real string rather than a stick in the middle. The beads still to count stack at the lower end,
 * the counted ones at the upper end, with open string between the two.
 *
 * Counting is deliberately forgiving: **the whole stage is the tap target**. A tap anywhere counts
 * exactly one, and a drag along the string counts exactly one per gesture once it passes a small
 * threshold, however far it goes. A drag across or against the string counts nothing. The bead
 * then slides from the lower stack to the upper one along the curve, easing out with a slight
 * overshoot; under "remove animations" it jumps.
 *
 * Controlled: [count] is the source of truth (from the ViewModel) and each gesture calls
 * [onIncrement]. The look is supplied by a pluggable [design] (see [BeadDesigns]).
 */
@Composable
fun TasbihBeads(
    count: Int,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    targetCount: Int = 33,
    design: BeadDesign = BeadDesigns.Default,
    leftHanded: Boolean = false,
    reducedMotion: Boolean = rememberReducedMotion(),
) {
    val target = targetCount.coerceAtLeast(1)
    val increment by rememberUpdatedState(onIncrement)

    // The count whose two stacks are drawn at rest. While a bead is in the air it is the count
    // *before* the tap, minus the bead that is travelling.
    var shown by remember { mutableIntStateOf(count) }
    var inAir by remember { mutableStateOf(false) }
    val travel = remember { Animatable(1f) }

    LaunchedEffect(count, reducedMotion) {
        if (count > shown && !reducedMotion) {
            // A burst of taps cancels the previous slide; the newest bead is the one that moves.
            shown = count - 1
            inAir = true
            travel.snapTo(0f)
            try {
                travel.animateTo(1f, tween(BEAD_TRAVEL_MILLIS, easing = BeadOvershoot))
            } finally {
                inAir = false
                shown = count
            }
        } else {
            // A reset, an undo, a lap jump or reduced motion: the stacks jump to the new count.
            travel.snapTo(1f)
            inAir = false
            shown = count
        }
    }

    val countLabel = stringResource(R.string.tap_to_count)
    val dragThreshold = with(LocalDensity.current) { DRAG_THRESHOLD.toPx() }

    Canvas(
        modifier = modifier
            // The string's ends lie outside the stage on purpose; on a tablet, where the stage is
            // narrower than the window, they are cut at the stage's edges rather than left
            // hanging in the margin.
            .clipToBounds()
            .semantics {
                role = Role.Button
                contentDescription = countLabel
                onClick { increment(); true }
            }
            .pointerInput(leftHanded, dragThreshold) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val string = BeadString(size.width.toFloat(), size.height.toFloat(), leftHanded)
                    val decision = BeadGesture(string.direction, dragThreshold, viewConfiguration.touchSlop)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (decision.move(change.positionChange())) {
                            change.consume()
                            increment()
                        }
                    }
                    if (decision.isTapOnRelease()) increment()
                }
            }
    ) {
        drawBeadString(
            string = BeadString(size.width, size.height, leftHanded),
            shown = shown,
            target = target,
            design = design,
            inAir = inAir,
            travel = travel.value,
            maxRadius = MAX_BEAD_RADIUS.toPx(),
        )
    }
}

private val DRAG_THRESHOLD = 24.dp
private val MAX_BEAD_RADIUS = 22.dp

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
 * Decides what one gesture on the stage is: a tap, one drag along the string, or neither.
 *
 * Pure so the rule can be tested without a pointer: **at most one count per gesture.** A drag
 * counts the moment its travel *along* the string passes [threshold]; anything that moves past
 * [touchSlop] without doing that (across the string, or backwards) is not a tap either, so it
 * counts nothing.
 */
internal class BeadGesture(
    private val direction: Offset,
    private val threshold: Float,
    private val touchSlop: Float,
) {
    private var total = Offset.Zero
    private var counted = false
    private var moved = false

    /** Feed one movement; true exactly once, when this gesture becomes a counting drag. */
    fun move(delta: Offset): Boolean {
        if (counted) return false
        total += delta
        val along = total.x * direction.x + total.y * direction.y
        if (along > threshold) {
            counted = true
            return true
        }
        if (total.getDistance() > touchSlop) moved = true
        return false
    }

    /** On release: a press that neither counted as a drag nor wandered off is a tap. */
    fun isTapOnRelease(): Boolean = !counted && !moved
}

/**
 * The string's geometry: a cubic Bézier sampled to an arc-length table, so beads are placed by
 * distance along the curve and slide along it rather than cutting the corner.
 *
 * The control points are the approved design's: the curve starts 12% of the width *left* of the
 * stage near the bottom and ends 12% *right* of it near the top, so both ends are off-screen and
 * there is no side inset. Mirrored, it runs bottom-right to top-left.
 */
internal class BeadString(val width: Float, val height: Float, mirrored: Boolean) {

    /** The four control points, in stage pixels. */
    val controls: List<Offset> = listOf(
        Offset(-0.12f * width, 0.86f * height),
        Offset(0.30f * width, 0.62f * height),
        Offset(0.62f * width, 0.42f * height),
        Offset(1.12f * width, 0.12f * height),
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
        var i = 1
        while (i < SAMPLES && cum[i] < s) i++
        val seg = cum[i] - cum[i - 1]
        val f = if (seg > 0f) (s - cum[i - 1]) / seg else 0f
        return Offset(lerp(xs[i - 1], xs[i], f), lerp(ys[i - 1], ys[i], f))
    }

    /** Unit vector from where the string enters the stage to where it leaves: "along the string". */
    val direction: Offset
        get() {
            val a = point(enter)
            val b = point(exit)
            val m = hypot(b.x - a.x, b.y - a.y)
            return if (m > 0f) Offset((b.x - a.x) / m, (b.y - a.y) / m) else Offset(1f, 0f)
        }

    /** The cord as a path, including the parts that run off the stage. */
    fun path(): Path = Path().apply {
        moveTo(xs[0], ys[0])
        for (i in 1..SAMPLES) lineTo(xs[i], ys[i])
    }

    private companion object {
        const val SAMPLES = 96
    }
}

/**
 * Where the beads sit for a given count: the arc-length position of every bead in each stack.
 *
 * The lower stack (still to count) is anchored where the string enters the stage and grows up
 * the string; the upper stack (counted) is anchored where it leaves and grows down. Each shows at
 * most [MAX_BEADS_PER_STACK] — fewer when the stage is too short to keep a visible gap of string
 * between them.
 */
internal class BeadLayout(string: BeadString, radius: Float, pack: Float) {
    private val lowAnchor = string.enter + radius * 0.25f
    private val highAnchor = string.exit - radius * 0.25f
    private val spacing = pack

    /** Beads per stack that still leave at least two bead-spaces of bare string in the middle. */
    val perStack: Int = run {
        val span = highAnchor - lowAnchor
        val fit = ((span - 2f * spacing) / (2f * spacing)).toInt() + 1
        fit.coerceIn(1, MAX_BEADS_PER_STACK)
    }

    /** Arc length of lower-stack bead [i] (0 = the one at the edge). */
    fun lower(i: Int): Float = lowAnchor + i * spacing

    /** Arc length of upper-stack bead [j] (0 = the one at the edge). */
    fun upper(j: Int): Float = highAnchor - j * spacing

    /** The bare string between the two full stacks, in pixels. */
    val gap: Float get() = upper(perStack - 1) - lower(perStack - 1)
}

private fun DrawScope.drawBeadString(
    string: BeadString,
    shown: Int,
    target: Int,
    design: BeadDesign,
    inAir: Boolean,
    travel: Float,
    maxRadius: Float,
) {
    val radius = (minOf(size.width, size.height) * design.beadFraction).coerceAtMost(maxRadius)
    val layout = BeadLayout(string, radius, radius * design.pack)
    val k = layout.perStack

    drawPath(
        string.path(),
        color = design.cord,
        style = Stroke(width = radius * 0.16f, cap = StrokeCap.Round),
    )

    val done = Math.floorMod(shown, target)
    val left = target - done
    val lowerCount = minOf(left, k)
    val upperCount = minOf(done, k)
    // The imame (leader bead) is the last bead of the lap; it shows at the bottom of the lower
    // stack once the lap is nearly done. Small targets skip it, or every bead would be one.
    fun isImame(rank: Int) = target >= 7 && rank == target - 1

    fun bead(s: Float, colors: List<Color>, scale: Float = 1f) {
        val c = string.point(s)
        drawCircle(Color.Black.copy(alpha = 0.35f), radius * scale, c + Offset(0f, radius * 0.12f))
        design.drawBead(this, c, radius * scale, colors)
    }

    // Upper stack: counted beads.
    for (j in 0 until upperCount) bead(layout.upper(j), design.resting)

    // Lower stack: beads still to count. Bead i's rank in the lap counts down from the top.
    val restingLower = if (inAir) lowerCount - 1 else lowerCount
    for (i in 0 until restingLower) {
        val rank = done + (lowerCount - 1 - i)
        bead(layout.lower(i), if (isImame(rank)) design.imame else design.resting)
    }

    // The bead in the air: from the top of the lower stack to the next free upper slot, warming
    // to the design's gold mid-flight.
    if (inAir && lowerCount > 0) {
        val from = layout.lower(lowerCount - 1)
        val to = layout.upper(minOf(done, k - 1))
        val s = from + (to - from) * travel
        val warmth = (1f - kotlin.math.abs(2f * travel - 1f)).coerceIn(0f, 1f)
        val colors = List(3) { i -> androidx.compose.ui.graphics.lerp(design.resting[i], design.active[i], warmth) }
        bead(s, colors, 1f + 0.08f * warmth)
    }
}

// Preview

@Preview(
    name = "Tasbih Beads",
    widthDp = 360,
    heightDp = 420,
    showBackground = true,
    backgroundColor = 0xFF0B100E
)
@Composable
private fun TasbihBeadsPreview() {
    var count by remember { mutableIntStateOf(7) }
    Box(
        modifier = Modifier
            .background(BeadColors.TrayBackground)
            .size(360.dp, 420.dp)
    ) {
        TasbihBeads(
            count = count,
            onIncrement = { count++ },
            targetCount = 33,
            design = BeadDesigns.Wood,
            modifier = Modifier.fillMaxSize()
        )
    }
}
