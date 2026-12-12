package com.arshadshah.nimaz.presentation.screens.prayer

import android.content.Context
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.common.formatClock
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.Location
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerTimes
import com.arshadshah.nimaz.presentation.model.PrayerDisplayStatus
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

/**
 * The tracker's day card draws the day on the Prayer Times strip, with what was recorded under
 * each prayer. The dots are pixels the semantics tree cannot see (the strip's own art test pins
 * them), so this pins the half a TalkBack user meets: one sentence that still leads with the
 * recorded count and now says each prayer's status — and none for Sunrise.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class PrayerTrackerDayCardTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val date: LocalDate = LocalDate.of(2026, 12, 11)

    private val location = Location(
        id = 1, name = "Test",
        latitude = 0.0, longitude = 0.0,
        timezone = "UTC",
        country = null, city = null,
        isCurrentLocation = true, isFavorite = false,
        calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
        asrCalculation = AsrCalculation.STANDARD,
        highLatitudeRule = null, fajrAngle = null, ishaAngle = null,
    )

    private val times = PrayerTimes(
        fajr = date.atTime(5, 0),
        sunrise = date.atTime(6, 30),
        dhuhr = date.atTime(12, 15),
        asr = date.atTime(15, 0),
        maghrib = date.atTime(17, 45),
        isha = date.atTime(19, 15),
        date = date,
        location = location,
    )

    private val statuses = mapOf(
        PrayerName.FAJR to PrayerDisplayStatus.PRAYED,
        PrayerName.DHUHR to PrayerDisplayStatus.NOT_RECORDED,
        PrayerName.ASR to PrayerDisplayStatus.UPCOMING,
        PrayerName.MAGHRIB to PrayerDisplayStatus.UPCOMING,
        PrayerName.ISHA to PrayerDisplayStatus.UPCOMING,
    )

    private fun setContent() {
        composeRule.setThemedContent {
            PrayerTrackerDayCard(
                selectedDate = date,
                statuses = statuses,
                times = times,
                now = date.atTime(13, 0),
                streak = 0,
                expandedPrayer = null,
                onExpandedChange = {},
                onSetStatus = { _, _ -> },
                onBackToToday = {},
            )
        }
    }

    /** "Fajr 5:00 AM" as the strip says it: translated name, the reader's 12-hour clock. */
    private fun said(prayer: Int, hour: Int, minute: Int) =
        "${context.getString(prayer)} ${LocalTime.of(hour, minute).formatClock(use24Hour = false)}"

    @Test
    fun `the day is the prayer strip, spoken with the recorded count and each prayer's status`() {
        setContent()

        val count = context.getString(R.string.prayer_recorded_count_format, 1, 5)
        composeRule.onNodeWithContentDescription(count, substring = true).assertExists()

        // Fajr was prayed on time; Dhuhr has passed unrecorded; Asr is still to come.
        val onTime = context.getString(R.string.on_time)
        val notRecorded = context.getString(R.string.prayer_status_not_recorded)
        val upcoming = context.getString(R.string.upcoming)
        composeRule.onNodeWithContentDescription(
            "${said(R.string.prayer_fajr, 5, 0)}, $onTime", substring = true,
        ).assertExists()
        composeRule.onNodeWithContentDescription(
            "${said(R.string.prayer_dhuhr, 12, 15)}, $notRecorded", substring = true,
        ).assertExists()
        composeRule.onNodeWithContentDescription(
            "${said(R.string.prayer_asr, 15, 0)}, $upcoming", substring = true,
        ).assertExists()
    }

    @Test
    fun `sunrise is on the strip but carries no status`() {
        setContent()

        // Straight on to the next prayer: no ", <status>" after Sunrise's time.
        composeRule.onNodeWithContentDescription(
            "${said(R.string.prayer_sunrise, 6, 30)}; ", substring = true,
        ).assertExists()
    }
}
