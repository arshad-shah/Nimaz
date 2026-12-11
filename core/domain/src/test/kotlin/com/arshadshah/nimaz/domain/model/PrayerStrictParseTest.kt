package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The strict parsers say "I don't know this" instead of guessing.
 *
 * `fromString` maps anything unknown to FAJR / PENDING, which is the right reading for a row
 * this build wrote and the wrong one for input from another device: the sync importer used it
 * implicitly and wrote a newer build's prayer over this device's Fajr.
 */
class PrayerStrictParseTest {

    @Test
    fun `every prayer and its legacy spelling parse strictly`() {
        PrayerName.entries.forEach { assertThat(PrayerName.fromStringOrNull(it.name)).isEqualTo(it) }
        assertThat(PrayerName.fromStringOrNull("zuhr")).isEqualTo(PrayerName.DHUHR)
        assertThat(PrayerName.fromStringOrNull("Maghrib")).isEqualTo(PrayerName.MAGHRIB)
    }

    @Test
    fun `an unknown prayer is null strictly and Fajr leniently`() {
        assertThat(PrayerName.fromStringOrNull("duha")).isNull()
        assertThat(PrayerName.fromStringOrNull("")).isNull()
        assertThat(PrayerName.fromString("duha")).isEqualTo(PrayerName.FAJR)
    }

    @Test
    fun `every status and its legacy spelling parse strictly`() {
        PrayerStatus.entries.forEach { assertThat(PrayerStatus.fromStringOrNull(it.name)).isEqualTo(it) }
        assertThat(PrayerStatus.fromStringOrNull("notprayed")).isEqualTo(PrayerStatus.NOT_PRAYED)
    }

    @Test
    fun `an unknown status is null strictly and pending leniently`() {
        assertThat(PrayerStatus.fromStringOrNull("excused")).isNull()
        assertThat(PrayerStatus.fromString("excused")).isEqualTo(PrayerStatus.PENDING)
    }
}
