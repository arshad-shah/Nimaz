package com.arshadshah.nimaz.presentation.viewmodel.settings

import app.cash.turbine.test
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerTimes
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.ResolvedLocation
import com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator
import com.arshadshah.nimaz.testing.SettingsViewModelHarness
import com.arshadshah.nimaz.testing.testLocation
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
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
 * The numbers the method and high-latitude sheets show beside each option, checked against the
 * real astronomy rather than a fake.
 *
 * The use case is wired straight to [PrayerTimeCalculator], the way `PrayerRepositoryImpl` wires
 * it, so "the sheet says Isha 6:16 under Karachi" is compared with what the calculator says for
 * Karachi — a preview that passed the wrong method through would show a plausible, wrong time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PrayerPreviewCalculatorTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val today = LocalDate.of(2026, 11, 30)
    private val harness = SettingsViewModelHarness(today = today)
    private val calculator = PrayerTimeCalculator()

    private val dublin = ResolvedLocation(latitude = 53.35, longitude = -6.26, name = "Dublin", isFallback = false)
    private val makkah = ResolvedLocation(latitude = 21.42, longitude = 39.83, name = "Makkah", isFallback = false)

    private val settings = MutableStateFlow(
        PrayerCalculationSettings(
            location = dublin,
            calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            asrCalculation = AsrCalculation.STANDARD,
            highLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
            adjustments = emptyMap(),
        )
    )

    /** What the calculator says for [s] on [date], as the repository maps it. */
    private fun real(date: LocalDate, s: PrayerCalculationSettings): Map<PrayerType, LocalDateTime> =
        calculator.getPrayerTimes(
            latitude = s.location.latitude,
            longitude = s.location.longitude,
            date = date,
            calculationMethod = s.calculationMethod,
            asrCalculation = s.asrCalculation,
            highLatitudeRule = s.highLatitudeRule,
            adjustments = s.adjustments,
        ).associate {
            it.type to java.time.Instant.ofEpochMilli(it.time.toEpochMilliseconds())
                .atZone(ZoneId.systemDefault()).toLocalDateTime()
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { harness.prayerUseCases.observeCalculationSettings() } returns settings
        every {
            harness.prayerUseCases.getPrayerTimesForDate.invoke(any<LocalDate>(), any<PrayerCalculationSettings>())
        } answers {
            val t = real(firstArg(), secondArg())
            PrayerTimes(
                fajr = t.getValue(PrayerType.FAJR),
                sunrise = t.getValue(PrayerType.SUNRISE),
                dhuhr = t.getValue(PrayerType.DHUHR),
                asr = t.getValue(PrayerType.ASR),
                maghrib = t.getValue(PrayerType.MAGHRIB),
                isha = t.getValue(PrayerType.ISHA),
                date = firstArg(),
                location = testLocation(),
            )
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `each method's Fajr and Isha are the calculator's for that method`() = runTest {
        harness.build().prayerPreview.test {
            val preview = awaitItem()
            CalculationMethod.entries.forEach { method ->
                val expected = real(today, settings.value.copy(calculationMethod = method))
                assertThat(preview.methodFajr[method]).isEqualTo(expected[PrayerType.FAJR])
                assertThat(preview.methodIsha[method]).isEqualTo(expected[PrayerType.ISHA])
            }
            // And the methods really do disagree, or the comparison would prove nothing.
            assertThat(preview.methodIsha.values.toSet().size).isGreaterThan(1)
        }
    }

    @Test
    fun `each high-latitude rule shows the calculator's Fajr and Isha on 21 June`() = runTest {
        harness.build().prayerPreview.test {
            val preview = awaitItem()
            val june21 = LocalDate.of(2026, 6, 21)
            HighLatitudeRule.entries.forEach { rule ->
                val expected = real(june21, settings.value.copy(highLatitudeRule = rule))
                assertThat(preview.highLatitudeTimes[rule])
                    .isEqualTo(expected.getValue(PrayerType.FAJR) to expected.getValue(PrayerType.ISHA))
            }
            // Dublin in June never gets fully dark, so the rules place Fajr and Isha differently.
            assertThat(preview.highLatitudeMatters).isTrue()
        }
    }

    @Test
    fun `near the equator every rule gives the same times, and the preview says the rule does not matter`() = runTest {
        settings.value = settings.value.copy(location = makkah)
        harness.build().prayerPreview.test {
            assertThat(awaitItem().highLatitudeMatters).isFalse()
        }
    }
}
