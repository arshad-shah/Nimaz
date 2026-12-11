package com.arshadshah.nimaz.presentation.screens.prayer

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.components.atoms.ProvideNimazClock
import com.arshadshah.nimaz.presentation.components.organisms.PrayerSkySceneTags
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import com.arshadshah.nimaz.presentation.viewmodel.prayer.PrayerTimesUiState
import com.arshadshah.nimaz.presentation.viewmodel.prayer.PrayerTimesViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/**
 * The place the times are for lives in the top bar — `[back] [location] [settings]` — and
 * nowhere near the sky's clock.
 *
 * On a 411dp phone the location pill used to sit on its own line under the bar, at the left,
 * while the time pill was centred in the sky: "Dublin, Ireland" ran into "2:20 PM". Both are
 * glass pills over the same sky, so nothing about either one looked wrong on its own.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-mdpi")
// Real text measurement: the overlap and the ellipsis are both about text widths.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrayerTimesLocationPillTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val today: LocalDate = LocalDate.now()
    private var locationOpens = 0
    private var settingsOpens = 0

    private fun str(@StringRes id: Int): String =
        ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun at(hour: Int, minute: Int): kotlin.time.Instant =
        kotlin.time.Instant.fromEpochMilliseconds(
            today.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        )

    private fun show(locationName: String = "Dublin, Ireland") {
        val state = MutableStateFlow(
            PrayerTimesUiState(
                locationName = locationName,
                selectedDate = today,
                isToday = true,
                prayers = listOf(
                    PrayerTimeDisplay(PrayerType.FAJR, "Fajr", at(5, 45)),
                    PrayerTimeDisplay(PrayerType.SUNRISE, "Sunrise", at(7, 12)),
                    PrayerTimeDisplay(PrayerType.DHUHR, "Dhuhr", at(12, 30)),
                    PrayerTimeDisplay(PrayerType.ASR, "Asr", at(15, 15)),
                    PrayerTimeDisplay(PrayerType.MAGHRIB, "Maghrib", at(17, 48)),
                    PrayerTimeDisplay(PrayerType.ISHA, "Isha", at(19, 18)),
                ),
                sunriseAt = at(7, 12),
                sunsetAt = at(17, 48),
                daylight = "10h 36m",
                methodLabel = "MWL",
            )
        )
        val viewModel: PrayerTimesViewModel = mockk(relaxed = true) {
            every { this@mockk.state } returns state
        }
        composeRule.setThemedContent {
            ProvideNimazClock(timeSource = { at(14, 20) }) {
                PrayerTimesScreen(
                    onNavigateBack = {},
                    onNavigateToSettings = { settingsOpens++ },
                    onNavigateToLocation = { locationOpens++ },
                    viewModel = viewModel,
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun bounds(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    private fun location() = composeRule.onNodeWithTag(PrayerSkySceneTags.Location)
    private fun time() = composeRule.onNodeWithTag(PrayerSkySceneTags.Time)
    private fun back() = composeRule.onNodeWithContentDescription(str(R.string.cd_back))
    private fun settings() = composeRule.onNodeWithContentDescription(str(R.string.settings))

    @Test
    fun `the location and the time do not overlap`() {
        show()
        val location = bounds(location())
        val time = bounds(time())
        assertThat(location.overlaps(time)).isFalse()
    }

    @Test
    fun `the location sits in the top bar, between back and settings`() {
        show()
        val location = bounds(location())
        val back = bounds(back())
        val settings = bounds(settings())

        // Same row: the pill's centre line is inside both buttons' heights.
        assertThat(location.center.y).isWithin(1f).of(back.center.y)
        assertThat(location.center.y).isWithin(1f).of(settings.center.y)
        // Between them, overlapping neither.
        assertThat(location.left).isAtLeast(back.right)
        assertThat(location.right).isAtMost(settings.left)
    }

    @Test
    fun `tapping the location opens location settings`() {
        show()
        location().performClick()
        assertThat(locationOpens).isEqualTo(1)
        assertThat(settingsOpens).isEqualTo(0)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi", fontScale = 1.3f)
    fun `at 360dp and large text a long city ellipsizes and settings stays on screen`() {
        show(locationName = "Makkah al-Mukarramah, Makkah Province, Saudi Arabia")

        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val location = bounds(location())
        val settings = bounds(settings())
        val back = bounds(back())

        assertThat(settings.right).isAtMost(root.right)
        assertThat(settings.width).isGreaterThan(0f)
        assertThat(location.left).isAtLeast(back.right)
        assertThat(location.right).isAtMost(settings.left)

        val text = composeRule.onNodeWithText(
            "Makkah al-Mukarramah, Makkah Province, Saudi Arabia",
            useUnmergedTree = true,
        )
        val results = mutableListOf<TextLayoutResult>()
        text.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!
            .invoke(results)
        val layout = results.single()
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.isLineEllipsized(0)).isTrue()
    }
}
