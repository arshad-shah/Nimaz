package com.arshadshah.nimaz.presentation.components.organisms

import android.app.Application
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P15 on the narrowest phone at the largest text the app supports. Four options in one row
 * left each about 75dp, and "Made up" was cut to "Made u…". On a narrow phone or with large
 * text the options go two by two, so every label is shown whole.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h1400dp", fontScale = 1.3f)
class HomePrayerCardLargeTextTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun string(id: Int): String =
        ApplicationProvider.getApplicationContext<Application>().getString(id)

    @Test
    fun `at large text the four statuses wrap into two rows`() {
        val now = Clock.System.now()
        val prayers = PrayerType.entries.mapIndexed { index, type ->
            PrayerTimeDisplay(
                type = type,
                name = type.displayName,
                timeAt = now - (6 - index).hours,
                isPassed = true,
                prayerStatus = PrayerStatus.NOT_PRAYED,
            )
        }
        composeRule.setThemedContent {
            HomePrayerCard(
                prayers = prayers,
                onSettingsClick = {},
                onTrackerClick = {},
                onTogglePrayer = {},
                onSetPrayerStatus = { _, _ -> },
            )
        }
        composeRule.onNodeWithText(PrayerType.DHUHR.displayName).performClick()

        val onTime = composeRule.onNodeWithText(string(R.string.on_time)).getUnclippedBoundsInRoot()
        val madeUp = composeRule.onNodeWithText(string(R.string.made_up)).getUnclippedBoundsInRoot()
        // Two rows: the second pair sits wholly below the first.
        assertThat(madeUp.top.value).isAtLeast(onTime.bottom.value)
        // And a cell is wide enough for "Made up" at 1.3×: well over the ~75dp a row of four left.
        assertThat((madeUp.right - madeUp.left).value).isAtLeast(120f)
    }
}
