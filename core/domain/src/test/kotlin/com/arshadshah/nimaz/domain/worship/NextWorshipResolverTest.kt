package com.arshadshah.nimaz.domain.worship

import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.domain.model.resolveLocation
import com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.FakePrayerTimetableRepository
import com.arshadshah.nimaz.domain.usecase.prayerCalculationSettings
import java.time.ZoneId
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test

/**
 * Integration test for [NextWorshipResolver] using the REAL [PrayerTimeCalculator] (behind
 * [FakePrayerTimetableRepository]) and a mocked [SettingsRepository] for the worship toggles.
 * Verifies enabled-filtering, the "near" window, nearest selection, and that the calculation
 * settings come from the repository rather than being re-read by hand (#717).
 */
class NextWorshipResolverTest {

    private lateinit var settings: SettingsRepository
    private lateinit var prayers: FakePrayerTimetableRepository
    private lateinit var resolver: NextWorshipResolver

    // Makkah — always yields sensible prayer/sunnah times.
    private val makkah = prayerCalculationSettings(latitude = 21.4225, longitude = 39.8262, name = "Makkah")

    @Before
    fun setUp() {
        settings = mockk(relaxed = true)
        every { settings.hijriDayOffset } returns flowOf(0)
        every { settings.worshipReminderEnabled(any()) } returns flowOf(false)
        every { settings.worshipReminderOffset(any(), any()) } answers { flowOf(secondArg()) }
        every { settings.worshipReminderMode(any(), any()) } answers { flowOf(secondArg()) }
        prayers = FakePrayerTimetableRepository(makkah)
        resolver = NextWorshipResolver(prayers, settings)
    }

    @Test
    fun `returns null when nothing enabled`() = runBlocking {
        val now = LocalDate.of(2026, 3, 10).atTime(21, 0)
        assertThat(resolver.nearest(now)).isNull()
    }

    @Test
    fun `returns null when no location`() = runBlocking {
        // What the repository hands back for an unset (0, 0): the fallback city, flagged.
        prayers.setSettings(makkah.copy(location = resolveLocation(0.0, 0.0)))
        every { settings.worshipReminderEnabled(WorshipReminderType.TAHAJJUD.key) } returns flowOf(true)
        assertThat(resolver.nearest(LocalDate.of(2026, 3, 10).atTime(21, 0))).isNull()
    }

    @Test
    fun `surfaces the enabled Tahajjud reminder in the evening`() = runBlocking {
        every { settings.worshipReminderEnabled(WorshipReminderType.TAHAJJUD.key) } returns flowOf(true)
        // 22:00 — the last third (early morning) is within the 14h near-window.
        val occ = resolver.nearest(LocalDate.of(2026, 3, 10).atTime(22, 0))
        assertThat(occ).isNotNull()
        assertThat(occ!!.type).isEqualTo(WorshipReminderType.TAHAJJUD)
        assertThat(occ.triggerAt).isGreaterThan(LocalDate.of(2026, 3, 10).atTime(22, 0))
    }

    @Test
    fun `an open window is surfaced as active rather than treated as spent`() = runBlocking {
        // Morning adhkar fires after Fajr (~05:30) and — with the window model — stays *active*
        // until Dhuhr. At 06:00 its trigger has passed but the window is open, so it must be
        // surfaced as the active occurrence. (Before the fix this returned null, and the resolver
        // filled the slot with the opposite adhkar card for the rest of the day.)
        every { settings.worshipReminderEnabled(WorshipReminderType.ADHKAR_MORNING.key) } returns flowOf(true)
        val now = LocalDate.of(2026, 3, 10).atTime(6, 0)
        val occ = resolver.nearest(now)
        assertThat(occ).isNotNull()
        assertThat(occ!!.type).isEqualTo(WorshipReminderType.ADHKAR_MORNING)
        assertThat(occ.isActiveAt(now)).isTrue()
    }

    @Test
    fun `Tahajjud is timed from the adjusted night the repository computes`() = runBlocking {
        // #717: this resolver used to ask the calculator for the night window without the
        // adjustments, while Home showed the adjusted Maghrib. Now it reads the repository's
        // settings and night, so a Maghrib adjustment reaches the Tahajjud time.
        every { settings.worshipReminderEnabled(WorshipReminderType.TAHAJJUD.key) } returns flowOf(true)
        val now = LocalDate.of(2026, 3, 10).atTime(22, 0)
        val plain = resolver.nearest(now)!!

        val adjusted = makkah.copy(adjustments = mapOf(PrayerType.MAGHRIB to 30, PrayerType.FAJR to 30))
        prayers.setSettings(adjusted)
        val moved = resolver.nearest(now)!!

        val expected = prayers.getSunnahNightTimes(LocalDate.of(2026, 3, 10), adjusted)
            .lastThirdOfTheNight.let {
                java.time.Instant.ofEpochMilli(it.toEpochMilliseconds())
                    .atZone(ZoneId.systemDefault()).toLocalDateTime()
            }
        assertThat(moved.eventAt).isEqualTo(expected)
        assertThat(java.time.Duration.between(plain.eventAt, moved.eventAt).toMinutes()).isEqualTo(30)
    }

    // Note: the zone-independent "window closes → correct filtering / no inversion" trajectory is
    // covered exhaustively by WorshipDayWalkTest against a synthetic day. This integration test
    // stays with the single instant it can assert robustly given its real Makkah times.
}
