package com.arshadshah.nimaz.presentation.viewmodel.settings

import app.cash.turbine.test
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerTimes
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.ResolvedLocation
import com.arshadshah.nimaz.testing.SettingsViewModelHarness
import com.arshadshah.nimaz.testing.testLocation
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The prayer settings' live preview.
 *
 * It must be built from the same settings stream reminders read — so it can never show a time the
 * app will not use — and it must say *which* times the last change moved, which is how the screen
 * shows a reader what a setting does. The calculation itself is the domain's; here it is a fake
 * that moves Fajr with the method and Asr with the school, which is exactly the shape the real
 * astronomy has.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PrayerPreviewTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val today = LocalDate.of(2026, 9, 23)
    private val harness = SettingsViewModelHarness(today = today)

    private val dublin = ResolvedLocation(latitude = 53.35, longitude = -6.26, name = "Dublin", isFallback = false)
    private val settings = MutableStateFlow(
        PrayerCalculationSettings(
            location = dublin,
            calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            asrCalculation = AsrCalculation.STANDARD,
            highLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
            adjustments = emptyMap(),
        )
    )

    /** Every date the preview asked the calculator about. */
    private val longestDays = mutableListOf<LocalDate>()

    private fun at(h: Int, m: Int) = LocalDateTime.of(today.year, today.month, today.dayOfMonth, h, m)

    /**
     * Fajr moves with the method, Asr with the school, everything else stays. The times fall on
     * the [date] asked for, as the real calculator's do, so a new day's times are a day later.
     */
    private fun fakeTimes(s: PrayerCalculationSettings, date: LocalDate = today): PrayerTimes {
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
        fun on(h: Int, m: Int) = at(h, m).plusDays(days)
        return PrayerTimes(
            fajr = on(5, 13 + s.calculationMethod.ordinal),
            sunrise = on(7, 12),
            dhuhr = on(13, 17),
            asr = if (s.asrCalculation == AsrCalculation.HANAFI) on(17, 18) else on(16, 31),
            maghrib = on(19, 21),
            isha = on(21, 13),
            date = date,
            location = testLocation(),
        )
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { harness.prayerUseCases.observeCalculationSettings() } returns settings
        every {
            harness.prayerUseCases.getPrayerTimesForDate.invoke(any<LocalDate>(), any<PrayerCalculationSettings>())
        } answers {
            longestDays += firstArg<LocalDate>()
            fakeTimes(secondArg(), firstArg())
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the preview shows today's times under the stored settings, with nothing marked`() = runTest {
        harness.build().prayerPreview.test {
            // With an unconfined dispatcher the computed value lands before the seed is observed.
            val preview = awaitItem()
            assertThat(preview.times[PrayerType.FAJR]).isEqualTo(at(5, 13))
            assertThat(preview.times[PrayerType.ASR]).isEqualTo(at(16, 31))
            assertThat(preview.changed).isEmpty()
            assertThat(preview.locationName).isEqualTo("Dublin")
            assertThat(preview.latitude).isEqualTo(53.35)
        }
    }

    @Test
    fun `a change marks exactly the times it moved`() = runTest {
        harness.build().prayerPreview.test {
            awaitItem()
            settings.value = settings.value.copy(asrCalculation = AsrCalculation.HANAFI)
            val preview = awaitItem()
            assertThat(preview.times[PrayerType.ASR]).isEqualTo(at(17, 18))
            assertThat(preview.changed).containsExactly(PrayerType.ASR)
        }
    }

    @Test
    fun `the pickers get today's Fajr under every method and Asr under both schools`() = runTest {
        harness.build().prayerPreview.test {
            val preview = awaitItem()
            assertThat(preview.methodFajr.keys).containsExactlyElementsIn(CalculationMethod.entries)
            assertThat(preview.methodFajr[CalculationMethod.EGYPTIAN])
                .isEqualTo(at(5, 13 + CalculationMethod.EGYPTIAN.ordinal))
            assertThat(preview.asrTimes).containsExactly(
                AsrCalculation.STANDARD, at(16, 31),
                AsrCalculation.HANAFI, at(17, 18),
            )
        }
    }

    @Test
    fun `a change says how far each time it moved, and which way`() = runTest {
        harness.build().prayerPreview.test {
            awaitItem()
            settings.value = settings.value.copy(asrCalculation = AsrCalculation.HANAFI)
            // 16:31 to 17:18 is 47 minutes later.
            assertThat(awaitItem().moves).containsExactly(PrayerType.ASR, 47)
            settings.value = settings.value.copy(asrCalculation = AsrCalculation.STANDARD)
            assertThat(awaitItem().moves).containsExactly(PrayerType.ASR, -47)
        }
    }

    @Test
    fun `the method picker gets today's Isha under every method too`() = runTest {
        harness.build().prayerPreview.test {
            val preview = awaitItem()
            assertThat(preview.methodIsha.keys).containsExactlyElementsIn(CalculationMethod.entries)
            assertThat(preview.methodIsha[CalculationMethod.KARACHI]).isEqualTo(at(21, 13))
        }
    }

    @Test
    fun `the high-latitude picker gets Fajr and Isha under every rule on the longest day`() = runTest {
        harness.build().prayerPreview.test {
            val preview = awaitItem()
            // Dublin is north, so its longest day is 21 June.
            assertThat(preview.highLatitudeDate).isEqualTo(LocalDate.of(2026, 6, 21))
            assertThat(preview.highLatitudeTimes.keys).containsExactlyElementsIn(HighLatitudeRule.entries)
            assertThat(longestDays).contains(LocalDate.of(2026, 6, 21))
        }
    }

    @Test
    fun `south of the equator the longest day is 21 December`() = runTest {
        settings.value = settings.value.copy(location = dublin.copy(name = "Cape Town", latitude = -33.9))
        harness.build().prayerPreview.test {
            assertThat(awaitItem().highLatitudeDate).isEqualTo(LocalDate.of(2026, 12, 21))
        }
    }

    @Test
    fun `a fallback location is not named`() = runTest {
        // The screen would otherwise tell the reader about the latitude of a city they are not in.
        settings.value = settings.value.copy(location = dublin.copy(isFallback = true))
        harness.build().prayerPreview.test {
            val preview = awaitItem()
            assertThat(preview.locationName).isNull()
            assertThat(preview.isFallbackLocation).isTrue()
        }
    }

    @Test
    fun `midnight is a fresh start, not every prayer moving a day`() = runTest {
        // The new day's times are about 1440 minutes after yesterday's; that is the date turning,
        // not a setting moving them, so nothing is marked.
        harness.build().prayerPreview.test {
            awaitItem()
            harness.todayProvider.now = today.plusDays(1)
            val preview = awaitItem()
            assertThat(preview.times[PrayerType.FAJR]).isEqualTo(at(5, 13).plusDays(1))
            assertThat(preview.moves).isEmpty()
            assertThat(preview.changed).isEmpty()
        }
    }

    @Test
    fun `midnight also clears the highlight of yesterday's change`() = runTest {
        harness.build().prayerPreview.test {
            awaitItem()
            settings.value = settings.value.copy(asrCalculation = AsrCalculation.HANAFI)
            assertThat(awaitItem().changed).containsExactly(PrayerType.ASR)
            harness.todayProvider.now = today.plusDays(1)
            val preview = awaitItem()
            assertThat(preview.moves).isEmpty()
            assertThat(preview.changed).isEmpty()
        }
    }

    @Test
    fun `under the Moon Sighting Committee the rule is not said to change nothing, even in London`() = runTest {
        // adhan2 ignores the high-latitude rule for this method, so every rule gives the same
        // times — as the fake does — at 51.5 degrees north, where the rule would otherwise matter.
        settings.value = settings.value.copy(
            location = dublin.copy(name = "London", latitude = 51.51, longitude = -0.13),
            calculationMethod = CalculationMethod.MOON_SIGHTING_COMMITTEE,
        )
        harness.build().prayerPreview.test {
            val preview = awaitItem()
            assertThat(preview.highLatitudeMatters).isFalse()
            assertThat(preview.seasonalLimits).isTrue()
            assertThat(preview.ruleHasNoEffect).isFalse()
        }
    }

    @Test
    fun `under any other method, rules that agree do change nothing`() = runTest {
        harness.build().prayerPreview.test {
            val preview = awaitItem()
            assertThat(preview.seasonalLimits).isFalse()
            assertThat(preview.ruleHasNoEffect).isTrue()
        }
    }
}
