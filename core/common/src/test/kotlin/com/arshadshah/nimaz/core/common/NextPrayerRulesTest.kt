package com.arshadshah.nimaz.core.common

import com.arshadshah.nimaz.domain.model.PrayerType
import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.junit.Test

/**
 * The one "which prayer is next" rule, and the two ways surfaces may differ on top of it (#717).
 *
 * There used to be three implementations: `nextPrayerIndexAt` for Home, the widgets' own
 * `nextPrayerIndex`, and an inline `firstOrNull { it > now }` in the Next Prayer widget's data
 * source. The rules they disagreed on — does Sunrise count, and what comes after Isha — were
 * implied by which entries each caller put in its list. They are parameters now, so these tests
 * pin each surface's behaviour by name on the **same** day: a change to one surface's rules shows
 * up here as a change to that preset, not as a quiet divergence between two copies.
 */
class NextPrayerRulesTest {

    private val fajr = Instant.parse("2026-03-14T05:00:00Z")
    private val sunrise = Instant.parse("2026-03-14T06:30:00Z")
    private val dhuhr = Instant.parse("2026-03-14T12:00:00Z")
    private val asr = Instant.parse("2026-03-14T15:30:00Z")
    private val maghrib = Instant.parse("2026-03-14T18:00:00Z")
    private val isha = Instant.parse("2026-03-14T19:30:00Z")
    private val tomorrowsFajr = fajr + 1.days

    private val today = listOf(
        PrayerSlot(fajr, PrayerType.FAJR),
        PrayerSlot(sunrise, PrayerType.SUNRISE),
        PrayerSlot(dhuhr, PrayerType.DHUHR),
        PrayerSlot(asr, PrayerType.ASR),
        PrayerSlot(maghrib, PrayerType.MAGHRIB),
        PrayerSlot(isha, PrayerType.ISHA),
    )

    /** Today closed by tomorrow's first prayer — the Next Prayer widget's persisted schedule. */
    private val todayThenTomorrow = today + PrayerSlot(tomorrowsFajr, PrayerType.FAJR, isTomorrow = true)

    private fun next(slots: List<PrayerSlot>, now: Instant, rules: NextPrayerRules) =
        nextPrayerIndexAt(slots, now, rules)

    // ── The shared core ─────────────────────────────────────────────────────────

    @Test
    fun `every preset agrees in the middle of the day`() {
        listOf(
            NextPrayerRules.Timetable,
            NextPrayerRules.NextPrayerWidget,
            NextPrayerRules.PrayerTimesWidget,
        ).forEach { rules ->
            assertThat(next(todayThenTomorrow, dhuhr + 1.minutes, rules)).isEqualTo(3)
        }
    }

    @Test
    fun `a prayer's own instant counts as started under every preset`() {
        assertThat(next(today, dhuhr, NextPrayerRules.Timetable)).isEqualTo(3)
        assertThat(next(today, dhuhr, NextPrayerRules.NextPrayerWidget)).isEqualTo(3)
        assertThat(next(today, dhuhr, NextPrayerRules.PrayerTimesWidget)).isEqualTo(3)
    }

    @Test
    fun `an unknown instant is never chosen`() {
        // The widgets persist 0L for "not computed"; the epoch is always in the past.
        val unknown = List(5) { PrayerSlot(Instant.fromEpochMilliseconds(0L), PrayerType.DHUHR) }
        assertThat(next(unknown, dhuhr, NextPrayerRules.PrayerTimesWidget)).isEqualTo(-1)
        assertThat(next(unknown, dhuhr, NextPrayerRules.NextPrayerWidget)).isEqualTo(-1)
    }

    @Test
    fun `the instants-only overload is the timetable preset`() {
        val instants = today.map { it.at }
        listOf(fajr - 1.minutes, sunrise - 1.minutes, dhuhr, isha + 1.hours).forEach { now ->
            assertThat(nextPrayerIndexAt(instants, now))
                .isEqualTo(next(today, now, NextPrayerRules.Timetable))
        }
    }

    // ── Sunrise ─────────────────────────────────────────────────────────────────

    @Test
    fun `inside Fajr the Next Prayer widget names Sunrise`() {
        assertThat(next(todayThenTomorrow, fajr + 10.minutes, NextPrayerRules.NextPrayerWidget))
            .isEqualTo(1)
    }

    @Test
    fun `inside Fajr the Prayer Times widget skips Sunrise and highlights Dhuhr`() {
        // Even when Sunrise is in the list: the rule, not the caller's list, decides.
        assertThat(next(today, fajr + 10.minutes, NextPrayerRules.PrayerTimesWidget)).isEqualTo(2)
    }

    @Test
    fun `the timetable lists Sunrise, so it can be next there`() {
        assertThat(next(today, fajr + 10.minutes, NextPrayerRules.Timetable)).isEqualTo(1)
    }

    // ── After Isha ──────────────────────────────────────────────────────────────

    @Test
    fun `after Isha the Next Prayer widget rolls to tomorrow's Fajr`() {
        assertThat(next(todayThenTomorrow, isha + 1.hours, NextPrayerRules.NextPrayerWidget))
            .isEqualTo(6)
    }

    @Test
    fun `after Isha the Prayer Times widget highlights nothing, even with tomorrow in the list`() {
        assertThat(next(todayThenTomorrow, isha + 1.hours, NextPrayerRules.PrayerTimesWidget))
            .isEqualTo(-1)
        assertThat(next(todayThenTomorrow, isha + 1.hours, NextPrayerRules.Timetable))
            .isEqualTo(-1)
    }

    @Test
    fun `before Isha tomorrow's Fajr is never the answer`() {
        assertThat(next(todayThenTomorrow, maghrib + 1.minutes, NextPrayerRules.NextPrayerWidget))
            .isEqualTo(5)
    }

    @Test
    fun `each preset is the behaviour its surface had`() {
        // The presets are exactly the behaviours the two widget copies had, pinned explicitly:
        // Next Prayer — Sunrise counts, rolls over; Prayer Times — neither.
        assertThat(NextPrayerRules.NextPrayerWidget)
            .isEqualTo(NextPrayerRules(countSunrise = true, rollToTomorrow = true))
        assertThat(NextPrayerRules.PrayerTimesWidget)
            .isEqualTo(NextPrayerRules(countSunrise = false, rollToTomorrow = false))
        assertThat(NextPrayerRules.Timetable)
            .isEqualTo(NextPrayerRules(countSunrise = true, rollToTomorrow = false))
    }
}
