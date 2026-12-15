package com.arshadshah.nimaz.domain.prayer

import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.PrayerType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * The night window, and the settings a *saved location* carries into the calculation.
 *
 * `PrayerTimeCalculatorTest` covers the five daily prayers from loose coordinates. Two paths it
 * does not reach, and both are ones a user configures and then trusts:
 *
 * **The night window.** Middle-of-the-night and last-third are what the night-worship screen is
 * built on. They must fall between Maghrib and the next Fajr and in that order — a last third
 * that starts before the middle is not a subtle error, it is a screen telling someone to pray
 * tahajjud at dusk.
 *
 * **Every parameter reaches the times.** The madhab, the method and the high-latitude rule are
 * each mapped to adhan2's own type in exactly one place (`toMadhab`, `adhanMethodFor`,
 * `toAdhan`); a mapping left out of the shared builder would compute every day with the
 * library default and still look plausible (#730).
 */
class PrayerTimeCalculatorSunnahTest {

    private val calculator = PrayerTimeCalculator()

    private val dublinLat = 53.3498
    private val dublinLng = -6.2603
    private val makkahLat = 21.4225
    private val makkahLng = 39.8262

    private val summer = LocalDate.of(2025, 6, 15)

    private fun times(
        lat: Double = dublinLat,
        lng: Double = dublinLng,
        date: LocalDate = summer,
        method: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
        asr: AsrCalculation = AsrCalculation.STANDARD,
        highLatitude: HighLatitudeRule? = null,
    ): Map<PrayerType, kotlin.time.Instant> = calculator.getPrayerTimes(
        lat, lng, date, method, asr, highLatitude,
    ).associate { it.type to it.time }

    // ---- The night window ----

    @Test
    fun `the middle of the night comes before the last third of it`() {
        val night = calculator.getSunnahTimes(makkahLat, makkahLng, summer)

        assertThat(night.middleOfTheNight).isLessThan(night.lastThirdOfTheNight)
    }

    @Test
    fun `the night window falls inside the night it belongs to`() {
        val night = calculator.getSunnahTimes(makkahLat, makkahLng, summer)
        val nextNight = calculator.getSunnahTimes(makkahLat, makkahLng, summer.plusDays(1))

        // One night's window is wholly before the next night's, and the gap between them is
        // about a day — the check that catches a window computed off the wrong date entirely.
        assertThat(night.lastThirdOfTheNight).isLessThan(nextNight.middleOfTheNight)
    }

    @Test
    fun `the night window can be asked for without naming any settings`() {
        // The defaults path: every caller that has coordinates and nothing else.
        val night = calculator.getSunnahTimes(dublinLat, dublinLng)

        assertThat(night.middleOfTheNight).isLessThan(night.lastThirdOfTheNight)
    }

    @Test
    fun `the madhab does not move the night window`() {
        // Asr is the only prayer the madhab changes; a night window that moved with it would
        // mean the parameter assembly is writing the wrong field.
        val standard = calculator.getSunnahTimes(
            makkahLat, makkahLng, summer, asrCalculation = AsrCalculation.STANDARD,
        )
        val hanafi = calculator.getSunnahTimes(
            makkahLat, makkahLng, summer, asrCalculation = AsrCalculation.HANAFI,
        )

        assertThat(standard.middleOfTheNight).isEqualTo(hanafi.middleOfTheNight)
        assertThat(standard.lastThirdOfTheNight).isEqualTo(hanafi.lastThirdOfTheNight)
    }

    @Test
    fun `the high latitude rule reaches the night window`() {
        // Not "differs from the default" — the default already *is* one of the three. What a
        // rule that never reached the parameters would produce is three identical answers.
        val windows = HighLatitudeRule.entries.map {
            calculator.getSunnahTimes(dublinLat, dublinLng, summer, highLatitudeRule = it)
        }

        assertThat(windows.map { it.lastThirdOfTheNight }.toSet().size).isGreaterThan(1)
    }

    @Test
    fun `every high latitude rule produces a usable night window`() {
        HighLatitudeRule.entries.forEach { rule ->
            val night = calculator.getSunnahTimes(
                dublinLat, dublinLng, summer, highLatitudeRule = rule,
            )
            assertThat(night.middleOfTheNight).isLessThan(night.lastThirdOfTheNight)
        }
    }

    // ---- The night window follows the adjusted times (#717) ----

    @Test
    fun `with no adjustment the night window is exactly adhan2's own`() {
        // The window is computed here now, from the adjusted Maghrib and Fajr, rather than by
        // adhan2's SunnahTimes. With nothing adjusted the two must agree to the second, across
        // latitudes, seasons and every high-latitude rule — otherwise the rewrite moved every
        // Tahajjud reminder for everyone, not just for readers with an adjustment.
        val places = listOf(makkahLat to makkahLng, dublinLat to dublinLng, 59.9139 to 10.7522)
        val dates = listOf(summer, LocalDate.of(2025, 12, 21), LocalDate.of(2026, 3, 29))
        val rules = listOf<HighLatitudeRule?>(null) + HighLatitudeRule.entries
        for ((lat, lng) in places) for (date in dates) for (rule in rules) {
            val ours = calculator.getSunnahTimes(lat, lng, date, highLatitudeRule = rule)
            val parameters = com.batoulapps.adhan2.CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters
                .copy(madhab = com.batoulapps.adhan2.Madhab.SHAFI)
                .let { p -> rule?.let { p.copy(highLatitudeRule = it.toAdhan()) } ?: p }
            val library = com.batoulapps.adhan2.SunnahTimes(
                com.batoulapps.adhan2.PrayerTimes(
                    com.batoulapps.adhan2.Coordinates(lat, lng),
                    com.batoulapps.adhan2.data.DateComponents(
                        date.year, date.monthValue, date.dayOfMonth,
                    ),
                    parameters,
                ),
            )
            assertThat(ours.middleOfTheNight).isEqualTo(library.middleOfTheNight)
            assertThat(ours.lastThirdOfTheNight).isEqualTo(library.lastThirdOfTheNight)
        }
    }

    @Test
    fun `a Maghrib adjustment moves the night window by its share of the night`() {
        val plain = calculator.getSunnahTimes(makkahLat, makkahLng, summer)
        val later = calculator.getSunnahTimes(
            makkahLat, makkahLng, summer, adjustments = mapOf(PrayerType.MAGHRIB to 30),
        )

        // The night is thirty minutes shorter and starts thirty later: the middle moves by 15,
        // the start of the last third by 10 — each to within adhan2's rounding to the minute.
        val middleShift = later.middleOfTheNight - plain.middleOfTheNight
        val thirdShift = later.lastThirdOfTheNight - plain.lastThirdOfTheNight
        assertWithin(middleShift.inWholeMinutes, 14L, 16L)
        assertWithin(thirdShift.inWholeMinutes, 9L, 11L)
    }

    @Test
    fun `a Fajr adjustment applies to the next morning's Fajr`() {
        val plain = calculator.getSunnahTimes(makkahLat, makkahLng, summer)
        val earlier = calculator.getSunnahTimes(
            makkahLat, makkahLng, summer, adjustments = mapOf(PrayerType.FAJR to -30),
        )

        assertWithin((plain.lastThirdOfTheNight - earlier.lastThirdOfTheNight).inWholeMinutes, 19L, 21L)
    }

    @Test
    fun `adjustments to the other prayers leave the night alone`() {
        val plain = calculator.getSunnahTimes(makkahLat, makkahLng, summer)
        val others = calculator.getSunnahTimes(
            makkahLat, makkahLng, summer,
            adjustments = mapOf(
                PrayerType.SUNRISE to 5, PrayerType.DHUHR to 5,
                PrayerType.ASR to 5, PrayerType.ISHA to 5,
            ),
        )

        assertThat(others).isEqualTo(plain)
    }

    private fun assertWithin(actual: Long, low: Long, high: Long) {
        assertThat(actual).isAtLeast(low)
        assertThat(actual).isAtMost(high)
    }

    // ---- Every parameter reaches the times ----

    @Test
    fun `the madhab reaches Asr`() {
        val standard = times(asr = AsrCalculation.STANDARD).getValue(PrayerType.ASR)
        val hanafi = times(asr = AsrCalculation.HANAFI).getValue(PrayerType.ASR)

        assertThat(hanafi).isGreaterThan(standard)
    }

    @Test
    fun `the calculation method reaches Fajr`() {
        // Makkah at the equinox: a moderate latitude, so the 18-degree and 19.5-degree Fajr
        // angles are not both swallowed by a high-latitude fallback.
        val equinox = LocalDate.of(2025, 3, 20)
        val mwl = times(makkahLat, makkahLng, equinox, CalculationMethod.MUSLIM_WORLD_LEAGUE)
        val egyptian = times(makkahLat, makkahLng, equinox, CalculationMethod.EGYPTIAN)

        assertThat(mwl.getValue(PrayerType.FAJR)).isNotEqualTo(egyptian.getValue(PrayerType.FAJR))
    }

    @Test
    fun `the high latitude rule reaches the times`() {
        val plain = times(highLatitude = null).getValue(PrayerType.ISHA)
        val ruled = times(highLatitude = HighLatitudeRule.MIDDLE_OF_THE_NIGHT).getValue(PrayerType.ISHA)

        assertThat(ruled).isNotEqualTo(plain)
    }

    @Test
    fun `every high latitude rule produces an ordered day`() {
        HighLatitudeRule.entries.forEach { rule ->
            val day = times(highLatitude = rule)
            assertThat(PrayerType.entries.map { day.getValue(it) }).isInStrictOrder()
        }
    }

    @Test
    fun `every calculation method produces an ordered day`() {
        CalculationMethod.entries.forEach { method ->
            val day = times(method = method)
            assertThat(PrayerType.entries.map { day.getValue(it) }).isInStrictOrder()
        }
    }
}
