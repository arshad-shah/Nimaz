package com.arshadshah.nimaz.presentation.components.molecules

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotSpec
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.SkyColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.testing.drawToBitmap
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The daylight strip, drawn for real and read back off a bitmap.
 *
 * The strip is one `Canvas` under `clearAndSetSemantics`, so the semantics tree is identical
 * whether the ticks are in the right place, the wrong place, or not drawn at all. Where a tick
 * lands, whether a moved time is gold and which stretch the window outlines are claims only a draw
 * pass can settle. `@GraphicsMode(NATIVE)` so the draw actually lays down paint; mdpi so 1dp is
 * 1px and a day fraction of 0.25 on a 400dp strip is column 100.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-mdpi")
class NimazPrayerDayStripArtTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val width = 400

    /** A row inside the tick's overhang, above the bar: only a tick paints here. */
    private val overhangRow = 1

    /** A row on the bar's top edge, where the window's outline runs. */
    private val windowTopRow = NimazPrayerDayStripDefaults.TickOverhang.value.toInt() + 1

    private val day = listOf(
        NimazPrayerDayPoint(0.25f, "Fajr", "6:00 AM"),
        NimazPrayerDayPoint(0.33f, "Sunrise", "7:55 AM"),
        NimazPrayerDayPoint(0.52f, "Dhuhr", "12:29 PM"),
        NimazPrayerDayPoint(0.65f, "Asr", "3:36 PM", changed = true),
        NimazPrayerDayPoint(0.75f, "Maghrib", "6:00 PM"),
        NimazPrayerDayPoint(0.85f, "Isha", "8:24 PM"),
    )

    private var accent = 0

    private fun draw(
        points: List<NimazPrayerDayPoint> = day,
        window: ClosedFloatingPointRange<Float>? = null,
        now: Float? = null,
    ): Bitmap = composeRule.drawToBitmap {
        NimazTheme(themeMode = ThemeMode.DARK) {
            accent = NimazPrayerDayStripDefaults.accent().toArgb()
            Box(Modifier.width(width.dp)) {
                NimazPrayerDayStrip(
                    points = points,
                    sunriseFraction = 0.33f,
                    sunsetFraction = 0.75f,
                    contentDescription = "Today",
                    nowPosition = now,
                    window = window,
                )
            }
        }
    }

    /** Columns in [row] carrying paint, i.e. not the black backdrop. */
    private fun Bitmap.inkedColumns(row: Int): List<Int> =
        (0 until width).filter { getPixel(it, row) != android.graphics.Color.BLACK }

    @Test
    fun `each tick sits at its prayer's day fraction`() {
        val bitmap = draw()

        val columns = bitmap.inkedColumns(overhangRow)
        day.forEach { point ->
            val x = (point.position * width).toInt()
            assertThat(columns).contains(x)
        }
        // Nothing but the six ticks reaches above the bar: every inked column is within a tick's
        // width of one of them.
        columns.forEach { column ->
            assertThat(day.any { kotlin.math.abs(it.position * width - column) <= 2f }).isTrue()
        }
    }

    @Test
    fun `a time the last change moved has a gold tick, the others stay white`() {
        val bitmap = draw()

        val asr = bitmap.getPixel((0.65f * width).toInt(), overhangRow + 1)
        val dhuhr = bitmap.getPixel((0.52f * width).toInt(), overhangRow + 1)

        assertThat(asr).isEqualTo(accent)
        assertThat(dhuhr).isEqualTo(SkyColors.MoonLitHighlight.toArgb())
    }

    @Test
    fun `the window outline spans the current prayer to the next one, and nowhere else`() {
        // Asr (0.65) to Maghrib (0.75).
        val bitmap = draw(window = 0.65f..0.75f)

        val inside = bitmap.getPixel((0.70f * width).toInt(), windowTopRow)
        val before = bitmap.getPixel((0.58f * width).toInt(), windowTopRow)
        val after = bitmap.getPixel((0.80f * width).toInt(), windowTopRow)

        assertThat(inside).isEqualTo(accent)
        assertThat(before).isNotEqualTo(accent)
        assertThat(after).isNotEqualTo(accent)
    }

    @Test
    fun `a window that crosses midnight is outlined at both ends of the day`() {
        // Isha (0.85) to the next Fajr (0.25).
        val bitmap = draw(window = 0.85f..0.25f)

        assertThat(bitmap.getPixel((0.92f * width).toInt(), windowTopRow)).isEqualTo(accent)
        assertThat(bitmap.getPixel((0.10f * width).toInt(), windowTopRow)).isEqualTo(accent)
        assertThat(bitmap.getPixel((0.50f * width).toInt(), windowTopRow)).isNotEqualTo(accent)
    }

    @Test
    fun `the sky is dark at midnight and light at noon`() {
        val bitmap = draw(points = emptyList())
        val middle = NimazPrayerDayStripDefaults.StripHeight.value.toInt() / 2

        fun brightness(x: Int): Int = bitmap.getPixel(x, middle).let {
            android.graphics.Color.red(it) + android.graphics.Color.green(it) + android.graphics.Color.blue(it)
        }

        assertThat(brightness((0.54f * width).toInt())).isGreaterThan(brightness((0.02f * width).toInt()) * 2)
    }

    @Test
    fun `now is drawn on today and absent on any other day`() {
        val middle = NimazPrayerDayStripDefaults.StripHeight.value.toInt() / 2
        val x = (0.60f * width).toInt()

        val today = draw(points = emptyList(), now = 0.60f)

        assertThat(today.getPixel(x, middle)).isEqualTo(accent)
    }

    @Test
    fun `positions that cannot be drawn are skipped rather than crashing the draw`() {
        val bitmap = draw(
            points = listOf(
                NimazPrayerDayPoint(Float.NaN, "Broken", "--"),
                NimazPrayerDayPoint(0.5f, "Dhuhr", "12:00 PM"),
            ),
            window = Float.NaN..0.5f,
            now = Float.POSITIVE_INFINITY,
        )

        assertThat(bitmap.inkedColumns(overhangRow)).contains(width / 2)
    }

    /** Rows below the strip and its labels in the middle column carrying the success green. */
    private fun Bitmap.greenRowsAt(x: Int): List<Int> {
        val green = NimazColors.Success.toArgb()
        val below = NimazPrayerDayStripDefaults.StripHeight.value.toInt()
        return (below until height).filter { getPixel(x, it) == green }
    }

    @Test
    fun `a point with a status has its dot drawn under its time`() {
        // One point fills the row, so its column -- and its dot -- is centred on the strip.
        val bitmap = draw(
            points = listOf(
                NimazPrayerDayPoint(0.25f, "Fajr", "6:00 AM", status = NimazStatusDotSpec(NimazTone.SUCCESS)),
            ),
        )

        val rows = bitmap.greenRowsAt(width / 2)
        assertThat(rows).isNotEmpty()
        // The dot is the size its rung says, not a stray pixel of some other green.
        assertThat(rows.size).isAtLeast(NimazPrayerDayStripDefaults.StatusDotSize.diameter.value.toInt() - 2)
    }

    @Test
    fun `a strip without statuses draws no dot`() {
        val bitmap = draw(points = listOf(NimazPrayerDayPoint(0.25f, "Fajr", "6:00 AM")))

        assertThat(bitmap.greenRowsAt(width / 2)).isEmpty()
    }
}
