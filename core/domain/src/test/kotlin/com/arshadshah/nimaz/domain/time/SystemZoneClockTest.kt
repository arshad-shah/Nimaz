package com.arshadshah.nimaz.domain.time

import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

/**
 * #696. `TimeModule` bound `Clock.systemDefaultZone()` as a singleton, which reads the zone once —
 * so after the phone moved time zone with the process alive, `SystemTodayProvider.today()`, the
 * widgets and Home went on computing the day in the zone the process started in.
 *
 * Kiritimati (UTC+14) and Pago Pago (UTC−11) are 25 hours apart, so they never share a date:
 * a provider that kept the first zone fails the second assertion at any hour of any day.
 */
class SystemZoneClockTest {

    private val originalZone: TimeZone = TimeZone.getDefault()
    private val kiritimati: ZoneId = ZoneId.of("Pacific/Kiritimati")
    private val pagoPago: ZoneId = ZoneId.of("Pacific/Pago_Pago")

    @After
    fun restoreZone() {
        TimeZone.setDefault(originalZone)
    }

    @Test
    fun `the zone follows the default zone after the clock is built`() {
        TimeZone.setDefault(TimeZone.getTimeZone(kiritimati))
        val clock: Clock = SystemZoneClock
        assertThat(clock.zone).isEqualTo(kiritimati)

        TimeZone.setDefault(TimeZone.getTimeZone(pagoPago))

        assertThat(clock.zone).isEqualTo(pagoPago)
    }

    @Test
    fun `today changes when the time zone changes under a live provider`() {
        TimeZone.setDefault(TimeZone.getTimeZone(kiritimati))
        val provider = SystemTodayProvider(SystemZoneClock)
        val before = provider.today()
        assertThat(before).isEqualTo(LocalDate.now(kiritimati))

        TimeZone.setDefault(TimeZone.getTimeZone(pagoPago))
        val after = provider.today()

        assertThat(after).isEqualTo(LocalDate.now(pagoPago))
        assertThat(after).isNotEqualTo(before)
    }

    @Test
    fun `the old binding is the trap this replaces`() {
        // Pinned so the reason for this class stays visible: the JDK clock keeps its first zone.
        TimeZone.setDefault(TimeZone.getTimeZone(kiritimati))
        val captured = Clock.systemDefaultZone()

        TimeZone.setDefault(TimeZone.getTimeZone(pagoPago))

        assertThat(captured.zone).isEqualTo(kiritimati)
    }

    @Test
    fun `withZone gives a clock fixed to the zone asked for`() {
        TimeZone.setDefault(TimeZone.getTimeZone(kiritimati))
        val fixedToPagoPago = SystemZoneClock.withZone(pagoPago)

        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Europe/London")))

        assertThat(fixedToPagoPago.zone).isEqualTo(pagoPago)
    }

    @Test
    fun `it reads the real instant`() {
        val before = System.currentTimeMillis()
        val read = SystemZoneClock.millis()
        val after = System.currentTimeMillis()

        assertThat(read).isAtLeast(before)
        assertThat(read).isAtMost(after)
        assertThat(SystemZoneClock.instant().toEpochMilli()).isAtLeast(before)
    }
}
