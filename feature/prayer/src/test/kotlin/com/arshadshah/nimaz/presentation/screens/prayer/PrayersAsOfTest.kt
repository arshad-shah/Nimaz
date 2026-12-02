package com.arshadshah.nimaz.presentation.screens.prayer

import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.time.Instant

/**
 * P13. Browsing another day still measured it against today's clock: yesterday read as six
 * passed prayers, and tomorrow highlighted Fajr as "next". On any day but today there is no
 * "now", so nothing is passed, current or next.
 */
class PrayersAsOfTest {

    private val today = LocalDate.of(2026, 3, 14)

    private fun at(date: LocalDate, hour: Int) =
        Instant.fromEpochMilliseconds(date.atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli())

    private fun day(date: LocalDate) = PrayerType.entries.mapIndexed { i, type ->
        PrayerTimeDisplay(type, type.displayName, at(date, 5 + i * 3))
    }

    private val now = at(today, 13)

    @Test
    fun `tomorrow has nothing passed and no next prayer`() {
        val rows = prayersAsOf(day(today.plusDays(1)), isToday = false, now = now)

        assertThat(rows.none { it.isPassed || it.isNext || it.isCurrent }).isTrue()
    }

    @Test
    fun `yesterday is not six passed prayers`() {
        val rows = prayersAsOf(day(today.minusDays(1)), isToday = false, now = now)

        assertThat(rows.none { it.isPassed || it.isNext || it.isCurrent }).isTrue()
    }

    @Test
    fun `today is still measured against the clock`() {
        val rows = prayersAsOf(day(today), isToday = true, now = now)

        assertThat(rows.count { it.isPassed }).isEqualTo(3)
        assertThat(rows.single { it.isNext }.type).isEqualTo(PrayerType.ASR)
    }
}
