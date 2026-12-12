package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotSpec
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The strip as a reader of the accessibility tree meets it: one sentence, not six ticks and
 * twelve labels. The drawing itself is checked in [NimazPrayerDayStripArtTest]; the arithmetic
 * both share in [windowSpans] and [stripX] here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazPrayerDayStripTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val day = listOf(
        NimazPrayerDayPoint(0.25f, "Fajr", "6:00 AM", shortTime = "6:00"),
        NimazPrayerDayPoint(0.33f, "Sunrise", "7:55 AM", shortName = "Rise", shortTime = "7:55"),
        NimazPrayerDayPoint(0.52f, "Dhuhr", "12:29 PM", shortTime = "12:29"),
        NimazPrayerDayPoint(0.65f, "Asr", "3:36 PM", shortTime = "3:36"),
        NimazPrayerDayPoint(0.75f, "Maghrib", "6:00 PM", shortName = "Mgrb", shortTime = "6:00"),
        NimazPrayerDayPoint(0.85f, "Isha", "8:24 PM", shortTime = "8:24"),
    )

    @Test
    fun `the strip and its six times speak as one sentence`() {
        composeRule.setThemedContent {
            NimazPrayerDayStrip(
                points = day,
                sunriseFraction = 0.33f,
                sunsetFraction = 0.75f,
                contentDescription = "Prayer times: Fajr 6:00 AM. You are in the window of Asr",
            )
        }

        composeRule.onNodeWithContentDescription("You are in the window of Asr", substring = true)
            .assertExists()
        // The row under the strip is drawn, but not read out label by label.
        composeRule.onAllNodesWithText("Rise").assertCountEquals(0)
        composeRule.onAllNodesWithText("12:29").assertCountEquals(0)
    }

    @Test
    fun `a tick's x is its day fraction of the width`() {
        assertThat(stripX(0.25f, 400f)).isEqualTo(100f)
        assertThat(stripX(1.4f, 400f)).isEqualTo(400f)
        assertThat(stripX(Float.NaN, 400f)).isNull()
    }

    @Test
    fun `a window inside the day is one span, one across midnight is two`() {
        assertThat(windowSpans(0.65f..0.75f)).containsExactly(0.65f..0.75f)
        assertThat(windowSpans(0.85f..0.25f)).containsExactly(0.85f..1f, 0f..0.25f).inOrder()
        assertThat(windowSpans(null)).isEmpty()
        assertThat(windowSpans(0.5f..0.5f)).isEmpty()
        assertThat(windowSpans(Float.NaN..0.5f)).isEmpty()
    }

    @Test
    fun `statuses add one dot row and nothing else, and no statuses add nothing`() {
        val tracked = day.mapIndexed { i, point ->
            // Sunrise (index 1) has no status, as in the tracker.
            if (i == 1) point else point.copy(status = NimazStatusDotSpec(NimazTone.SUCCESS))
        }
        composeRule.setThemedContent {
            Column {
                NimazPrayerDayStrip(day, 0.33f, 0.75f, contentDescription = "plain")
                NimazPrayerDayStrip(tracked, 0.33f, 0.75f, contentDescription = "tracked")
            }
        }

        val plain = composeRule.onNodeWithContentDescription("plain").getBoundsInRoot()
        val withStatus = composeRule.onNodeWithContentDescription("tracked").getBoundsInRoot()
        // The row is the dot plus its 4dp gap; a statusless strip lays none of it out, which is
        // how Prayer Times and Prayer Settings stay the height they were.
        assertThat((withStatus.height - plain.height).value)
            .isWithin(0.5f).of((NimazPrayerDayStripDefaults.StatusDotSize.diameter + 4.dp).value)
    }
}
