package com.arshadshah.nimaz.domain.prayer

import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The numbers the "How prayer times work" screen prints. They are read from adhan2's own method
 * parameters — the ones [PrayerTimeCalculator] calculates with — so the table cannot drift from
 * the times. This test pins each one, so a library upgrade that changes a method shows up here
 * as a deliberate edit rather than as a help page that quietly disagrees with the app.
 */
class MethodTwilightTest {

    @Test
    fun `every method's Fajr and Isha is what adhan2 calculates with`() {
        val expected = mapOf(
            CalculationMethod.MUSLIM_WORLD_LEAGUE to MethodTwilight(18.0, 17.0, null, false),
            CalculationMethod.EGYPTIAN to MethodTwilight(19.5, 17.5, null, false),
            CalculationMethod.KARACHI to MethodTwilight(18.0, 18.0, null, false),
            CalculationMethod.UMM_AL_QURA to MethodTwilight(18.5, null, 90, false),
            CalculationMethod.DUBAI to MethodTwilight(18.2, 18.2, null, false),
            CalculationMethod.MOON_SIGHTING_COMMITTEE to MethodTwilight(18.0, 18.0, null, true),
            CalculationMethod.NORTH_AMERICA to MethodTwilight(15.0, 15.0, null, false),
            CalculationMethod.KUWAIT to MethodTwilight(18.0, 17.5, null, false),
            CalculationMethod.QATAR to MethodTwilight(18.0, null, 90, false),
            CalculationMethod.SINGAPORE to MethodTwilight(20.0, 18.0, null, false),
            CalculationMethod.TURKEY to MethodTwilight(18.0, 17.0, null, false),
        )
        // Every method the app offers, not a sample: a new enum entry must be added here too.
        assertThat(expected.keys).containsExactlyElementsIn(CalculationMethod.entries)
        CalculationMethod.entries.forEach { method ->
            assertThat(methodTwilight(method)).isEqualTo(expected[method])
        }
    }

    @Test
    fun `a high-latitude rule's share of the night is adhan2's own`() {
        // Half, a seventh, and the method's angle over 60 — for Muslim World League, 18/60 and 17/60.
        assertThat(highLatitudeNightShare(HighLatitudeRule.MIDDLE_OF_THE_NIGHT, CalculationMethod.MUSLIM_WORLD_LEAGUE))
            .isEqualTo(NightShare(fajr = 0.5, isha = 0.5))
        assertThat(highLatitudeNightShare(HighLatitudeRule.SEVENTH_OF_THE_NIGHT, CalculationMethod.MUSLIM_WORLD_LEAGUE))
            .isEqualTo(NightShare(fajr = 1.0 / 7, isha = 1.0 / 7))
        assertThat(highLatitudeNightShare(HighLatitudeRule.TWILIGHT_ANGLE, CalculationMethod.MUSLIM_WORLD_LEAGUE))
            .isEqualTo(NightShare(fajr = 18.0 / 60, isha = 17.0 / 60))
        assertThat(highLatitudeNightShare(HighLatitudeRule.TWILIGHT_ANGLE, CalculationMethod.NORTH_AMERICA))
            .isEqualTo(NightShare(fajr = 15.0 / 60, isha = 15.0 / 60))
    }
}
