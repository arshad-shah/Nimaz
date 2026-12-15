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
 * left each about 75dp, and "Made up" was cut to "Made u…"; the hand-rolled chips here then went
 * two by two. Since #830 the picker is `NimazOptionGroup`, the tracker's own, whose labels wrap to
 * a second line and then shrink instead of being cut — so the four stay one row, each a full
 * touch target that grows to fit its label. Truncation itself is checked by the renders that
 * shipped with the change; this pins the layout that makes room for it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h1400dp", fontScale = 1.3f)
class HomePrayerCardLargeTextTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun string(id: Int): String =
        ApplicationProvider.getApplicationContext<Application>().getString(id)

    @Test
    fun `at large text the four statuses stay one row of full-size buttons`() {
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
                onSetPrayerStatus = { _, _ -> },
            )
        }
        composeRule.onNodeWithText(PrayerType.DHUHR.displayName).performClick()

        val bounds = listOf(R.string.prayer_picker_on_time, R.string.late, R.string.missed, R.string.made_up)
            .map { composeRule.onNodeWithText(string(it)).getUnclippedBoundsInRoot() }
        // One row: every button starts on the same line, left to right.
        bounds.forEach { assertThat(it.top.value).isWithin(0.5f).of(bounds.first().top.value) }
        bounds.zipWithNext { a, b -> assertThat(b.left.value).isAtLeast(a.right.value) }
        // And every one is a full touch target, taller still where its label wraps.
        bounds.forEach { assertThat((it.bottom - it.top).value).isAtLeast(48f) }
    }
}
