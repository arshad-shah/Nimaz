package com.arshadshah.nimaz.domain.time

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The system clock, in whatever time zone the device is in **now**.
 *
 * `Clock.systemDefaultZone()` reads `ZoneId.systemDefault()` once, when it is built. `TimeModule`
 * binds the app's `Clock` as a singleton, so that one read happened at process start: a traveller
 * who flew London → Kuala Lumpur with the process alive kept London's date in
 * `SystemTodayProvider.today()`, the widgets and Home until the process died (#696).
 * `PrayerNotificationScheduler` already avoided the trap by taking `() -> Clock`; this makes the
 * bound `Clock` itself safe, so every injectee is.
 *
 * [getZone] is re-read on every call; [withZone] returns an ordinary fixed-zone system clock,
 * because a caller that names a zone wants that zone, not the device's.
 */
object SystemZoneClock : Clock() {

    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()

    override fun millis(): Long = System.currentTimeMillis()

    override fun toString(): String = "SystemZoneClock"
}
