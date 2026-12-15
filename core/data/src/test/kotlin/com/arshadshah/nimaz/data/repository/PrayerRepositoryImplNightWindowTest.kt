package com.arshadshah.nimaz.data.repository

import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import kotlin.time.Duration.Companion.minutes

/**
 * The night window is measured from the **same adjusted** Maghrib and Fajr the timetable shows
 * (#717).
 *
 * `getSunnahNightTimes` used to pass every setting to the calculator *except* the per-prayer
 * adjustments, so a reader who had moved Maghrib by twenty minutes saw the moved Maghrib on Home
 * while the last third of the night — the Tahajjud alarm, the night-worship screen — was still
 * measured from the astronomical one. Since the alarm scheduler now computes its worship times
 * through this repository, this is also the alarm path's pin.
 *
 * The calculator is real: the defect was in which arguments reached it, and a mocked calculator
 * would have answered whatever it was asked.
 */
class PrayerRepositoryImplNightWindowTest {

    private val date = LocalDate.of(2026, 3, 10)

    private fun repository(maghribMinutes: Int, fajrMinutes: Int): PrayerRepositoryImpl {
        val settings: SettingsRepository = mockk(relaxed = true) {
            every { latitude } returns flowOf(51.5074)
            every { longitude } returns flowOf(-0.1278)
            every { locationName } returns flowOf("London")
            every { calculationMethod } returns flowOf("MUSLIM_WORLD_LEAGUE")
            every { asrCalculation } returns flowOf("STANDARD")
            every { highLatitudeRule } returns flowOf("")
            every { fajrAdjustment } returns flowOf(fajrMinutes)
            every { sunriseAdjustment } returns flowOf(0)
            every { dhuhrAdjustment } returns flowOf(0)
            every { asrAdjustment } returns flowOf(0)
            every { maghribAdjustment } returns flowOf(maghribMinutes)
            every { ishaAdjustment } returns flowOf(0)
        }
        return PrayerRepositoryImpl(
            prayerDao = mockk(relaxed = true),
            locationDao = mockk(relaxed = true),
            prayerTimeCalculator = PrayerTimeCalculator(),
            settingsRepository = settings,
            todayProvider = FakeTodayProvider(date),
        )
    }

    @Test
    fun `a Maghrib and Fajr adjustment moves the night window`() = runTest {
        val plain = repository(maghribMinutes = 0, fajrMinutes = 0).getSunnahNightTimes(date)
        val adjusted = repository(maghribMinutes = 30, fajrMinutes = 30)
            .getSunnahNightTimes(date)

        // Both ends of the night move by thirty minutes, so every point inside it does too.
        assertThat(adjusted.middleOfTheNight - plain.middleOfTheNight).isEqualTo(30.minutes)
        assertThat(adjusted.lastThirdOfTheNight - plain.lastThirdOfTheNight).isEqualTo(30.minutes)
    }

    @Test
    fun `the last third is measured between the Maghrib and Fajr the timetable shows`() = runTest {
        val repo = repository(maghribMinutes = 12, fajrMinutes = -18)
        val settings = repo.observeCalculationSettings().first()

        val maghrib = repo.getDaySchedule(date, settings).single { it.type == PrayerType.MAGHRIB }.time
        val nextFajr = repo.getDaySchedule(date.plusDays(1), settings)
            .single { it.type == PrayerType.FAJR }.time
        val night = repo.getSunnahNightTimes(date, settings)

        val expectedLastThird = maghrib + (nextFajr - maghrib) * (2.0 / 3.0)
        // Rounded to the minute, as adhan2 rounds it.
        assertThat((night.lastThirdOfTheNight - expectedLastThird).absoluteValue)
            .isAtMost(1.minutes)
    }
}
