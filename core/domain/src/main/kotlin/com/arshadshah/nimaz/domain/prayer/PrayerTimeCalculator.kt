package com.arshadshah.nimaz.domain.prayer

import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.PrayerTime
import com.arshadshah.nimaz.domain.model.PrayerType
import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.data.DateComponents
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import com.batoulapps.adhan2.CalculationMethod as AdhanMethod
import com.batoulapps.adhan2.HighLatitudeRule as AdhanHighLatitudeRule
import com.batoulapps.adhan2.PrayerTimes as AdhanPrayerTimes

/** Sunnah night instants (adhan2), UTC [Instant]s in the same units as [PrayerTime.time]. */
data class SunnahTimeInstants(
    val middleOfTheNight: Instant,
    val lastThirdOfTheNight: Instant
)

@Singleton
class PrayerTimeCalculator @Inject constructor() {

    /**
     * Simple method to get prayer times using just coordinates
     * Uses default calculation method (Muslim World League) and current timezone
     */
    fun getPrayerTimes(
        latitude: Double,
        longitude: Double,
        date: LocalDate = LocalDate.now(),
        calculationMethod: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
        asrCalculation: AsrCalculation = AsrCalculation.STANDARD,
        highLatitudeRule: HighLatitudeRule? = null,
        adjustments: Map<PrayerType, Int> = emptyMap()
    ): List<PrayerTime> {
        val coordinates = Coordinates(latitude, longitude)
        val dateComponents = DateComponents(date.year, date.monthValue, date.dayOfMonth)

        val parameters = buildParameters(calculationMethod, asrCalculation, highLatitudeRule)

        val adhanTimes = AdhanPrayerTimes(coordinates, dateComponents, parameters)

        fun adjustTime(instant: Instant, prayerType: PrayerType): Instant {
            val adj = adjustments[prayerType] ?: 0
            return if (adj != 0) {
                Instant.fromEpochMilliseconds(instant.toEpochMilliseconds() + adj * 60_000L)
            } else {
                instant
            }
        }

        return listOf(
            PrayerTime(PrayerType.FAJR, adjustTime(adhanTimes.fajr, PrayerType.FAJR)),
            PrayerTime(PrayerType.SUNRISE, adjustTime(adhanTimes.sunrise, PrayerType.SUNRISE)),
            PrayerTime(PrayerType.DHUHR, adjustTime(adhanTimes.dhuhr, PrayerType.DHUHR)),
            PrayerTime(PrayerType.ASR, adjustTime(adhanTimes.asr, PrayerType.ASR)),
            PrayerTime(PrayerType.MAGHRIB, adjustTime(adhanTimes.maghrib, PrayerType.MAGHRIB)),
            PrayerTime(PrayerType.ISHA, adjustTime(adhanTimes.isha, PrayerType.ISHA))
        )
    }

    /**
     * The Sunnah night times for [date]: the middle of the night and the start of the last third,
     * measured from this day's Maghrib to the next day's Fajr — so both land in the early hours of
     * the *following* morning. Drives the Tahajjud/Qiyam reminder and the night-worship screen.
     *
     * **Measured from the adjusted times, not the raw ones** (#717). This used to hand adhan2's
     * own `SunnahTimes` the unadjusted `PrayerTimes`, so a reader who had moved Maghrib or Fajr by
     * a few minutes saw those times on Home while the night they framed was still measured from
     * the astronomical ones: the Tahajjud alarm and the night-worship screen drifted by up to
     * the adjustment. The arithmetic is adhan2's — night length in whole seconds, half and
     * two-thirds of it truncated to a second, the result rounded to the nearest minute — so with
     * no adjustment the instants are exactly the library's (`PrayerTimeCalculatorSunnahTest`
     * pins that equivalence).
     */
    fun getSunnahTimes(
        latitude: Double,
        longitude: Double,
        date: LocalDate = LocalDate.now(),
        calculationMethod: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
        asrCalculation: AsrCalculation = AsrCalculation.STANDARD,
        highLatitudeRule: HighLatitudeRule? = null,
        adjustments: Map<PrayerType, Int> = emptyMap(),
    ): SunnahTimeInstants {
        val coordinates = Coordinates(latitude, longitude)
        val parameters = buildParameters(calculationMethod, asrCalculation, highLatitudeRule)
        fun adhanTimesOn(day: LocalDate) = AdhanPrayerTimes(
            coordinates,
            DateComponents(day.year, day.monthValue, day.dayOfMonth),
            parameters,
        )

        val maghrib = adhanTimesOn(date).maghrib.adjustedBy(adjustments[PrayerType.MAGHRIB])
        val nextFajr = adhanTimesOn(date.plusDays(1)).fajr.adjustedBy(adjustments[PrayerType.FAJR])
        val nightSeconds = (nextFajr.toEpochMilliseconds() - maghrib.toEpochMilliseconds()) / 1000

        fun intoTheNight(fraction: Double): Instant =
            (maghrib + (nightSeconds * fraction).toInt().seconds).roundedToNearestMinute()

        return SunnahTimeInstants(
            middleOfTheNight = intoTheNight(1.0 / 2.0),
            lastThirdOfTheNight = intoTheNight(2.0 / 3.0),
        )
    }

    private fun Instant.adjustedBy(minutes: Int?): Instant =
        if (minutes == null || minutes == 0) this else this + minutes.minutes

    /** adhan2's `CalendarUtil.roundedMinute(NEAREST)`: 30 seconds and over round up. */
    private fun Instant.roundedToNearestMinute(): Instant {
        val minuteStart = Math.floorDiv(epochSeconds, 60L) * 60L
        val seconds = epochSeconds - minuteStart
        return Instant.fromEpochSeconds(if (seconds >= 30) minuteStart + 60 else minuteStart)
    }

    /** Shared adhan2 [CalculationParameters] builder (method + madhab + optional high-lat rule). */
    private fun buildParameters(
        calculationMethod: CalculationMethod,
        asrCalculation: AsrCalculation,
        highLatitudeRule: HighLatitudeRule?
    ): CalculationParameters {
        val parameters = adhanMethodFor(calculationMethod).parameters.copy(
            madhab = asrCalculation.toMadhab()
        )
        return highLatitudeRule?.let { parameters.copy(highLatitudeRule = it.toAdhan()) } ?: parameters
    }
}

/** Single mapping from our [CalculationMethod] to the adhan2 library method. */
internal fun adhanMethodFor(method: CalculationMethod): AdhanMethod = when (method) {
    CalculationMethod.MUSLIM_WORLD_LEAGUE -> AdhanMethod.MUSLIM_WORLD_LEAGUE
    CalculationMethod.EGYPTIAN -> AdhanMethod.EGYPTIAN
    CalculationMethod.KARACHI -> AdhanMethod.KARACHI
    CalculationMethod.UMM_AL_QURA -> AdhanMethod.UMM_AL_QURA
    CalculationMethod.DUBAI -> AdhanMethod.DUBAI
    CalculationMethod.MOON_SIGHTING_COMMITTEE -> AdhanMethod.MOON_SIGHTING_COMMITTEE
    CalculationMethod.NORTH_AMERICA -> AdhanMethod.NORTH_AMERICA
    CalculationMethod.KUWAIT -> AdhanMethod.KUWAIT
    CalculationMethod.QATAR -> AdhanMethod.QATAR
    CalculationMethod.SINGAPORE -> AdhanMethod.SINGAPORE
    CalculationMethod.TURKEY -> AdhanMethod.TURKEY
}

/** Our [AsrCalculation] as adhan2's madhab: the one place the mapping is written (#730). */
internal fun AsrCalculation.toMadhab(): Madhab = when (this) {
    AsrCalculation.STANDARD -> Madhab.SHAFI
    AsrCalculation.HANAFI -> Madhab.HANAFI
}

/** Our [HighLatitudeRule] as adhan2's: the one place the mapping is written (#730). */
internal fun HighLatitudeRule.toAdhan(): AdhanHighLatitudeRule = when (this) {
    HighLatitudeRule.MIDDLE_OF_THE_NIGHT -> AdhanHighLatitudeRule.MIDDLE_OF_THE_NIGHT
    HighLatitudeRule.SEVENTH_OF_THE_NIGHT -> AdhanHighLatitudeRule.SEVENTH_OF_THE_NIGHT
    HighLatitudeRule.TWILIGHT_ANGLE -> AdhanHighLatitudeRule.TWILIGHT_ANGLE
}
