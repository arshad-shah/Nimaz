package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The sun in the Prayer Times sky never touches the clock or the countdown pill.
 *
 * The sun's x is the time of day and its y the altitude, so in the early afternoon its arc ran
 * straight through the centred clock: at 2:20 PM in Dublin the disk sat against "2:20 PM".
 *
 * The scene is laid out as the Prayer Times screen lays it out (411dp wide, 260dp tall, with the
 * glass top bar), the pills are measured, and the sun is placed at every ten minutes from before
 * sunrise to after sunset on three days: a Dublin winter day, a Dublin summer day and an equal
 * day. Its disk must not meet either pill at any of them, nor the top bar's location pill, which
 * the noon apex used to graze.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PrayerSkySunClearanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val status = "Maghrib in 1 h 50 m"

    /** Sunrise and sunset as fractions of the day. */
    private val days = mapOf(
        "Dublin, 30 Nov (8:19-16:10)" to (minutes(8, 19) to minutes(16, 10)),
        "Dublin, 21 Jun (4:57-21:57)" to (minutes(4, 57) to minutes(21, 57)),
        "equal day (6:00-18:00)" to (minutes(6, 0) to minutes(18, 0)),
    )

    @Test
    fun `at every time of day the sun's disk stays off the clock and the countdown pills`() {
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.DARK) {
                PrayerSkyScene(
                    timeOfDay = minutes(14, 20),
                    timeLabel = "2:20 PM",
                    statusLabel = status,
                    sunriseFraction = minutes(8, 19),
                    sunsetFraction = minutes(16, 10),
                    cloudsEnabled = false,
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                    navigation = PrayerSkyNavigation(
                        locationName = "Dublin, Ireland",
                        onBack = {},
                        onSettings = {},
                    ),
                    modifier = Modifier.fillMaxWidth().height(260.dp).testTag("scene"),
                )
            }
        }
        composeRule.waitForIdle()

        val scene = composeRule.onNodeWithTag("scene").fetchSemanticsNode().boundsInRoot
        val origin = scene.topLeft
        val size = Size(scene.width, scene.height)
        val labels = composeRule.onNodeWithTag(PrayerSkySceneTags.Labels).fetchSemanticsNode()
            .boundsInRoot.translate(-origin)
        val pills = listOf(
            "clock" to composeRule.onNodeWithTag(PrayerSkySceneTags.Time).fetchSemanticsNode()
                .boundsInRoot.translate(-origin),
            "countdown" to composeRule.onNodeWithText(status).fetchSemanticsNode()
                .boundsInRoot.translate(-origin),
        )

        // The bar's location pill: the noon apex used to graze it.
        val bar = composeRule.onNodeWithTag(PrayerSkySceneTags.Location).fetchSemanticsNode()
            .boundsInRoot.translate(-origin)

        val touching = mutableListOf<String>()
        days.forEach { (day, sun) ->
            val (sunrise, sunset) = sun
            var t = sunrise - 30 / MINUTES_PER_DAY
            while (t <= sunset + 30 / MINUTES_PER_DAY) {
                val disk = sunDisk(remapDayFraction(t, sunrise, sunset), size, keepClear = labels, below = bar.bottom)
                if (disk != null) {
                    if (disk.bounds.overlaps(bar)) touching += "$day at ${clock(t)}: sun ${disk.bounds.short()} meets the location pill ${bar.short()}"
                    pills.filter { (_, pill) -> disk.bounds.overlaps(pill) }.forEach { (name, _) ->
                        touching += "$day at ${clock(t)}: sun ${disk.bounds.short()} meets the $name ${pills.toMap().getValue(name).short()}"
                    }
                }
                t += 10 / MINUTES_PER_DAY
            }
        }
        assertWithMessage("times the sun touches a pill").that(touching).isEmpty()
    }

    private fun minutes(h: Int, m: Int): Float = (h * 60 + m) / MINUTES_PER_DAY

    private fun clock(t: Float): String {
        val total = (t * MINUTES_PER_DAY).toInt()
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun Rect.short() = "(%.0f,%.0f-%.0f,%.0f)".format(left, top, right, bottom)

    private companion object {
        const val MINUTES_PER_DAY = 1440f
    }
}
