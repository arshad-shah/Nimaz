package com.arshadshah.nimaz.domain.prayer

import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.CalculationMethod as AdhanMethod

/**
 * What a calculation method sets for Fajr and Isha, read from adhan2's own parameters — the ones
 * [PrayerTimeCalculator] calculates with — so a help page that prints these cannot disagree with
 * the times.
 *
 * - [fajrAngle]: degrees the sun is below the horizon when Fajr begins.
 * - [ishaAngle]: the same for Isha, or null when Isha is a fixed interval instead.
 * - [ishaMinutesAfterMaghrib]: that interval. adhan2 0.0.7 applies it all year; it has no Ramadan
 *   change.
 * - [seasonalLimits]: adhan2 also keeps Fajr and Isha within this method's own seasonal limits
 *   (the Moon Sighting Committee's), in place of the high-latitude rule.
 */
data class MethodTwilight(
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutesAfterMaghrib: Int?,
    val seasonalLimits: Boolean,
)

fun methodTwilight(method: CalculationMethod): MethodTwilight {
    val parameters = adhanMethodFor(method).parameters
    val interval = parameters.ishaInterval.takeIf { it > 0 }
    return MethodTwilight(
        fajrAngle = parameters.fajrAngle,
        ishaAngle = if (interval == null) parameters.ishaAngle else null,
        ishaMinutesAfterMaghrib = interval,
        seasonalLimits = parameters.method == AdhanMethod.MOON_SIGHTING_COMMITTEE,
    )
}

/** The share of the night (sunset to sunrise) a high-latitude rule caps Fajr and Isha at. */
data class NightShare(val fajr: Double, val isha: Double)

/**
 * adhan2's own night portions for [rule] under [method]: Fajr is never earlier than this share of
 * the night before sunrise, and Isha never later than this share after sunset.
 */
fun highLatitudeNightShare(rule: HighLatitudeRule, method: CalculationMethod): NightShare {
    val parameters = adhanMethodFor(method).parameters.copy(highLatitudeRule = rule.toAdhan())
    // The coordinates only choose a rule when none is set; one always is here.
    val portions = parameters.nightPortions(Coordinates(0.0, 0.0))
    return NightShare(fajr = portions.fajr, isha = portions.isha)
}
