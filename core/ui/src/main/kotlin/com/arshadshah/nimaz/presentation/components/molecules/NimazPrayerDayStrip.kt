package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.common.dayFraction
import com.arshadshah.nimaz.core.common.formatClock
import com.arshadshah.nimaz.core.common.formatClockCompact
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDot
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotSpec
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.foundation.geometry.solarAltitude
import com.arshadshah.nimaz.presentation.foundation.tokens.localizedPrayerName
import com.arshadshah.nimaz.presentation.foundation.tokens.prayerShortNameRes
import com.arshadshah.nimaz.presentation.theme.LocalIsDarkTheme
import com.arshadshah.nimaz.presentation.theme.LocalUse24HourFormat
import com.arshadshah.nimaz.presentation.theme.NimazPalette
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.SkyColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * One prayer (or sunrise) on a [NimazPrayerDayStrip].
 *
 * @param position day fraction in `0f..1f` — 0f is 00:00, 1f is 24:00. Where the tick goes.
 * @param name the full name, spoken by TalkBack and used wherever there is room.
 * @param time the full clock time ("6:13 AM"), for the spoken description.
 * @param shortName the name under the strip, where six sit side by side ("Rise", "Mgrb").
 * @param shortTime the time under the strip ("6:13"); see `formatClockCompact`.
 * @param changed the latest settings change moved this time: its tick and its time are drawn in
 *   the accent gold, so a reader sees what a setting did without comparing numbers.
 * @param status what was recorded for this prayer, drawn as a status dot under its time — the
 *   Prayer Tracker's on time / late / not recorded / upcoming. `null` draws nothing, and when
 *   **every** point's status is `null` (Prayer Times, Prayer Settings) the dot row is not laid out
 *   at all, so the strip is exactly the height it always was. The dot is drawing only: say the
 *   status in the strip's `contentDescription`.
 */
data class NimazPrayerDayPoint(
    val position: Float,
    val name: String,
    val time: String,
    val shortName: String = name,
    val shortTime: String = time,
    val changed: Boolean = false,
    val status: NimazStatusDotSpec? = null,
)

/**
 * [type] at [at] as a strip point: its translated full and short names, its full and compact
 * times in the reader's 12/24-hour preference, and its place on the day.
 *
 * Prayer Times, Prayer Settings and the Prayer Tracker all draw the same six points; this is the
 * one place that decides what a point says, so the three strips cannot label Maghrib three ways.
 */
@Composable
fun prayerDayPoint(
    type: PrayerType,
    at: java.time.LocalTime,
    changed: Boolean = false,
    status: NimazStatusDotSpec? = null,
): NimazPrayerDayPoint {
    val use24Hour = LocalUse24HourFormat.current
    val name = localizedPrayerName(type)
    return NimazPrayerDayPoint(
        position = at.dayFraction(),
        name = name,
        time = at.formatClock(use24Hour),
        shortName = prayerShortNameRes(type.name)?.let { stringResource(it) } ?: name,
        shortTime = at.formatClockCompact(use24Hour),
        changed = changed,
        status = status,
    )
}

object NimazPrayerDayStripDefaults {
    /** The bar itself. */
    val BarHeight: Dp = 18.dp

    /** How far a tick reaches above and below the bar, so it reads as a mark *on* the day. */
    val TickOverhang: Dp = 3.dp

    /** The drawing: the bar plus a tick's overhang on both sides. */
    val StripHeight: Dp = BarHeight + TickOverhang * 2

    internal val TickWidth: Dp = 3.dp
    internal val NowRadius: Dp = 6.dp
    internal val NowRing: Dp = 2.dp
    internal val WindowStroke: Dp = 2.dp

    /** A point's status dot, under its time. The largest rung: it has to read at arm's length. */
    internal val StatusDotSize: NimazStatusDotSize = NimazStatusDotSize.LARGE

    /**
     * The accent gold for a time that moved, as **text**. The scheme's `secondary` is the brand
     * gold, which is legible on the dark card but washes out on a light one, so light theme takes
     * the deeper amber from the same family.
     */
    @Composable
    fun changedTextColor(): Color =
        if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.secondary else NimazPalette.Amber700

    /** The accent gold for marks drawn on the strip (ticks, the window, the "now" dot). */
    @Composable
    fun accent(): Color = MaterialTheme.colorScheme.secondary
}

/**
 * Where a day fraction falls on a strip [width] pixels wide, or `null` for a position that cannot
 * be drawn. The canvas and the tests both read this, so "the tick is where the day fraction says"
 * is checked against the same arithmetic that draws it.
 */
internal fun stripX(position: Float, width: Float): Float? =
    position.takeIf { it.isFinite() }?.coerceIn(0f, 1f)?.times(width)

/**
 * The window outline's spans in day fractions. A window that starts after it ends — Isha to the
 * next Fajr — crosses midnight, and is drawn as its two ends: evening to 24:00, 00:00 to morning.
 */
internal fun windowSpans(window: ClosedFloatingPointRange<Float>?): List<ClosedFloatingPointRange<Float>> {
    if (window == null) return emptyList()
    val from = window.start.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: return emptyList()
    val to = window.endInclusive.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: return emptyList()
    return when {
        from < to -> listOf(from..to)
        from > to -> listOf(from..1f, 0f..to)
        else -> emptyList()
    }
}

/**
 * Sky colour at a solar altitude: night deep blue, dawn and dusk the sunrise zenith, full day the
 * midday sky. The existing sky palette ([SkyColors]) rather than new colours, so the strip is the
 * same sky the Prayer Times hero paints.
 */
private fun skyAt(altitude: Float): Color = when {
    altitude <= -0.3f -> SkyColors.MidnightLower
    altitude <= 0f -> lerp(SkyColors.MidnightLower, SkyColors.SunriseZenith, (altitude + 0.3f) / 0.3f)
    altitude <= 0.35f -> lerp(SkyColors.SunriseZenith, SkyColors.AfternoonUpper, altitude / 0.35f)
    else -> lerp(SkyColors.AfternoonUpper, SkyColors.MiddayMid, ((altitude - 0.35f) / 0.65f).coerceAtMost(1f))
}

/** How many colour stops the day's gradient is built from. 48 is one every half hour. */
private const val SkySamples = 48

/**
 * A day's prayers on a midnight-to-midnight strip, over a row of their six times.
 *
 * The strip is the sky across 24 hours — dark at night, light by day, from the same sunrise and
 * sunset the times come from — with a tick at each prayer. Where the sun is, and which window the
 * reader is inside, are marked on it when the day is today. The Prayer Settings preview and the
 * Prayer Times window card are this one component.
 *
 * It replaced `NimazPrayerDayArc` (and its `NimazSolarArc` drawing): the arc carried the same
 * fractions, but at 160dp it pushed every setting below the fold, and its labels collided at
 * large font scales. A strip is the same information in a fifth of the height.
 *
 * @param contentDescription the whole drawing and its row of times as **one** spoken sentence —
 *   the times, and the window the reader is in. Six ticks and twelve labels read one by one are
 *   noise.
 * The Prayer Tracker is this one component too: its points carry a [NimazPrayerDayPoint.status],
 * drawn as a dot under each time. It replaced `NimazTimelineTrack`, a Fajr-to-Isha hairline that
 * drew the same day a second, different way.
 *
 * @param nowPosition where "now" is as a day fraction, or `null` on any day that is not today.
 * @param window the current prayer's window, outlined in gold; a start after its end crosses
 *   midnight (see [windowSpans]).
 * @param showTimes whether each prayer's time is printed under its name. The Prayer Tracker turns
 *   it off: its rows already print every time directly beneath the strip, so the card said each
 *   one twice. The times stay in [contentDescription] either way.
 */
@Composable
fun NimazPrayerDayStrip(
    points: List<NimazPrayerDayPoint>,
    sunriseFraction: Float,
    sunsetFraction: Float,
    contentDescription: String,
    modifier: Modifier = Modifier,
    nowPosition: Float? = null,
    window: ClosedFloatingPointRange<Float>? = null,
    showTimes: Boolean = true,
) {
    val accent = NimazPrayerDayStripDefaults.accent()
    val changedText = NimazPrayerDayStripDefaults.changedTextColor()
    // Near-white from the sky palette: the moon's lit edge. Reads on the night blue and on the
    // midday blue alike, which no single theme token does.
    val tickColor = SkyColors.MoonLitHighlight
    val ringColor = MaterialTheme.colorScheme.surface
    // Laid out only when some point carries one, so a strip without statuses is unchanged.
    val showStatus = points.any { it.status != null }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { this.contentDescription = contentDescription },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(NimazPrayerDayStripDefaults.StripHeight),
        ) {
            drawStrip(
                points = points,
                sunriseFraction = sunriseFraction,
                sunsetFraction = sunsetFraction,
                nowPosition = nowPosition,
                window = window,
                tickColor = tickColor,
                accent = accent,
                ringColor = ringColor,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            points.forEach { point ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = point.shortName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (point.changed) changedText else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    if (showTimes) {
                        Text(
                            text = point.shortTime,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (point.changed) changedText else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (showStatus) {
                        val dotModifier = Modifier.padding(top = 4.dp)
                        val status = point.status
                        if (status != null) {
                            NimazStatusDot(
                                spec = status,
                                modifier = dotModifier,
                                size = NimazPrayerDayStripDefaults.StatusDotSize,
                            )
                        } else {
                            // Sunrise has no status; the empty slot keeps the row's baseline.
                            Spacer(dotModifier.size(NimazPrayerDayStripDefaults.StatusDotSize.diameter))
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawStrip(
    points: List<NimazPrayerDayPoint>,
    sunriseFraction: Float,
    sunsetFraction: Float,
    nowPosition: Float?,
    window: ClosedFloatingPointRange<Float>?,
    tickColor: Color,
    accent: Color,
    ringColor: Color,
) {
    val overhang = NimazPrayerDayStripDefaults.TickOverhang.toPx()
    val barTop = overhang
    val barHeight = size.height - overhang * 2
    val radius = CornerRadius(barHeight / 2f)
    val bar = RoundRect(0f, barTop, size.width, barTop + barHeight, radius)

    // The sky, sampled from the sun's altitude so the light follows this day's sunrise and
    // sunset rather than a fixed 6-to-18 gradient.
    val stops = (0..SkySamples).map { i ->
        val t = i / SkySamples.toFloat()
        t to skyAt(solarAltitude(t, sunriseFraction, sunsetFraction))
    }.toTypedArray()
    val barPath = Path().apply { addRoundRect(bar) }
    drawPath(barPath, Brush.horizontalGradient(*stops))

    // The current window: an outline, so the sky under it still shows how light it is.
    val stroke = NimazPrayerDayStripDefaults.WindowStroke.toPx()
    clipPath(barPath) {
        windowSpans(window).forEach { span ->
            val left = stripX(span.start, size.width) ?: return@forEach
            val right = stripX(span.endInclusive, size.width) ?: return@forEach
            drawRoundRect(
                color = accent,
                topLeft = Offset(left + stroke / 2f, barTop + stroke / 2f),
                size = Size((right - left - stroke).coerceAtLeast(0f), barHeight - stroke),
                cornerRadius = radius,
                style = Stroke(width = stroke),
            )
        }
    }

    val tickWidth = NimazPrayerDayStripDefaults.TickWidth.toPx()
    points.forEach { point ->
        val x = stripX(point.position, size.width) ?: return@forEach
        drawRoundRect(
            color = if (point.changed) accent else tickColor,
            topLeft = Offset(x - tickWidth / 2f, 0f),
            size = Size(tickWidth, size.height),
            cornerRadius = CornerRadius(tickWidth / 2f),
        )
    }

    nowPosition?.let { stripX(it, size.width) }?.let { x ->
        val center = Offset(x, barTop + barHeight / 2f)
        val r = NimazPrayerDayStripDefaults.NowRadius.toPx()
        drawCircle(color = ringColor, radius = r, center = center)
        drawCircle(color = accent, radius = r - NimazPrayerDayStripDefaults.NowRing.toPx(), center = center)
    }
}

// ==================== PREVIEWS ====================

private val previewDay = listOf(
    NimazPrayerDayPoint(0.259f, "Fajr", "6:13 AM", shortTime = "6:13"),
    NimazPrayerDayPoint(0.347f, "Sunrise", "8:19 AM", "Rise", "8:19"),
    NimazPrayerDayPoint(0.513f, "Dhuhr", "12:19 PM", shortTime = "12:19"),
    NimazPrayerDayPoint(0.603f, "Asr", "2:29 PM", shortTime = "2:29", changed = true),
    NimazPrayerDayPoint(0.678f, "Maghrib", "4:17 PM", "Mgrb", "4:17"),
    NimazPrayerDayPoint(0.761f, "Isha", "6:16 PM", shortTime = "6:16"),
)

@Composable
private fun NimazPrayerDayStripShowcase() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        NimazPrayerDayStrip(previewDay, 0.347f, 0.678f, "Today's prayers")
        NimazPrayerDayStrip(
            previewDay.map { it.copy(changed = false) }, 0.347f, 0.678f, "Today's prayers",
            nowPosition = 0.62f, window = 0.603f..0.678f,
        )
        // The Prayer Tracker: the same strip, with what was recorded under each prayer.
        val statuses = listOf(
            NimazStatusDotSpec(NimazTone.SUCCESS),
            null,
            NimazStatusDotSpec(NimazTone.ACCENT),
            NimazStatusDotSpec(NimazTone.WARNING, NimazStatusDotStyle.OUTLINED),
            NimazStatusDotSpec(NimazTone.MUTED),
            NimazStatusDotSpec(NimazTone.MUTED),
        )
        NimazPrayerDayStrip(
            previewDay.zip(statuses) { point, status -> point.copy(changed = false, status = status) },
            0.347f, 0.678f, "Today's prayers",
            nowPosition = 0.62f, window = 0.603f..0.678f,
        )
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazPrayerDayStrip — Light")
@Composable
private fun NimazPrayerDayStripLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazPrayerDayStripShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazPrayerDayStrip — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun NimazPrayerDayStripDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazPrayerDayStripShowcase() }
}
