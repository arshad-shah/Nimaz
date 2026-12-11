package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Unit tests for the pure khatam progress maths.
 *
 * These exist because the previous implementation had no coverage at all, which is why a
 * stats function returning all zeros and a streak concept that was never implemented both
 * survived review.
 */
class KhatamProgressCalculatorTest {

    private val day = TimeUnit.DAYS.toMillis(1)

    /** A fixed "now" so tests never depend on the wall clock. */
    private val now = 1_700_000_000_000L

    private fun daysAgo(n: Int) = startOfDay(now) - n * day

    private fun startOfDay(ts: Long): Long {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = ts
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun logs(vararg daysAgoValues: Int) =
        daysAgoValues.map { DailyLogEntry(date = daysAgo(it), ayahsRead = 10) }

    // ---- daysActive ----

    @Test
    fun `days active is zero when never started`() {
        assertThat(KhatamProgressCalculator.daysActive(null, now)).isEqualTo(0)
    }

    @Test
    fun `days active floors at one on the first day`() {
        // Started an hour ago: less than a full day elapsed, but reading has begun.
        val started = now - TimeUnit.HOURS.toMillis(1)
        assertThat(KhatamProgressCalculator.daysActive(started, now)).isEqualTo(1)
    }

    @Test
    fun `days active counts whole elapsed days`() {
        assertThat(KhatamProgressCalculator.daysActive(now - 21 * day, now)).isEqualTo(21)
    }

    @Test
    fun `days active is zero for a future start date`() {
        assertThat(KhatamProgressCalculator.daysActive(now + 5 * day, now)).isEqualTo(0)
    }

    // ---- averagePace ----

    @Test
    fun `average pace divides read by days`() {
        assertThat(KhatamProgressCalculator.averagePace(600, 6)).isEqualTo(100f)
    }

    @Test
    fun `average pace is zero rather than dividing by zero`() {
        assertThat(KhatamProgressCalculator.averagePace(600, 0)).isEqualTo(0f)
    }

    // ---- paceStatus ----

    @Test
    fun `not started until at least one day is active`() {
        assertThat(KhatamProgressCalculator.paceStatus(0f, 20, 0))
            .isEqualTo(KhatamPace.NOT_STARTED)
    }

    @Test
    fun `a khatam created today is not started, not behind`() {
        // The day a plan is created counts as day one, so this used to fall through to BEHIND
        // and a khatam made seconds ago was reported in red as already behind pace.
        assertThat(KhatamProgressCalculator.paceStatus(0f, 20, 1))
            .isEqualTo(KhatamPace.NOT_STARTED)
    }

    @Test
    fun `the grace is one day only`() {
        assertThat(KhatamProgressCalculator.paceStatus(0f, 20, 2))
            .isEqualTo(KhatamPace.BEHIND)
    }

    @Test
    fun `meeting the target is on track`() {
        assertThat(KhatamProgressCalculator.paceStatus(20f, 20, 5))
            .isEqualTo(KhatamPace.ON_TRACK)
    }

    @Test
    fun `beating the target is on track`() {
        assertThat(KhatamProgressCalculator.paceStatus(45f, 20, 5))
            .isEqualTo(KhatamPace.ON_TRACK)
    }

    @Test
    fun `just under the target is only slightly behind`() {
        // 16 / 20 = 0.8, above the 0.75 tolerance.
        assertThat(KhatamProgressCalculator.paceStatus(16f, 20, 5))
            .isEqualTo(KhatamPace.SLIGHTLY_BEHIND)
    }

    @Test
    fun `well under the target is behind`() {
        assertThat(KhatamProgressCalculator.paceStatus(5f, 20, 5))
            .isEqualTo(KhatamPace.BEHIND)
    }

    @Test
    fun `a zero target cannot put the reader behind`() {
        assertThat(KhatamProgressCalculator.paceStatus(0f, 0, 5))
            .isEqualTo(KhatamPace.ON_TRACK)
    }

    // ---- estimatedDaysRemaining ----

    @Test
    fun `estimate uses actual pace when there is one`() {
        assertThat(KhatamProgressCalculator.estimatedDaysRemaining(1000, 100f, 20))
            .isEqualTo(10)
    }

    @Test
    fun `estimate falls back to the target before a pace exists`() {
        assertThat(KhatamProgressCalculator.estimatedDaysRemaining(1000, 0f, 100))
            .isEqualTo(10)
    }

    @Test
    fun `estimate rounds partial days up`() {
        // 101 ayahs at 100/day needs a second day, not 1.01 days.
        assertThat(KhatamProgressCalculator.estimatedDaysRemaining(101, 100f, 20))
            .isEqualTo(2)
    }

    @Test
    fun `estimate is null once nothing remains`() {
        assertThat(KhatamProgressCalculator.estimatedDaysRemaining(0, 100f, 20)).isNull()
    }

    // ---- currentStreak ----

    @Test
    fun `no logs means no streak`() {
        assertThat(KhatamProgressCalculator.currentStreak(emptyList(), now)).isEqualTo(0)
    }

    @Test
    fun `consecutive days ending today count`() {
        assertThat(KhatamProgressCalculator.currentStreak(logs(0, 1, 2), now)).isEqualTo(3)
    }

    @Test
    fun `a streak ending yesterday is still alive`() {
        // Today may simply not have happened yet — the streak should not be lost
        // just because the reader has not opened the app this morning.
        assertThat(KhatamProgressCalculator.currentStreak(logs(1, 2, 3), now)).isEqualTo(3)
    }

    @Test
    fun `a two day gap breaks the streak`() {
        assertThat(KhatamProgressCalculator.currentStreak(logs(2, 3, 4), now)).isEqualTo(0)
    }

    @Test
    fun `the streak stops at the first gap`() {
        // Read today, yesterday, then a gap, then more history.
        assertThat(KhatamProgressCalculator.currentStreak(logs(0, 1, 3, 4), now)).isEqualTo(2)
    }

    @Test
    fun `days with nothing read do not extend a streak`() {
        val entries = listOf(
            DailyLogEntry(daysAgo(0), 10),
            DailyLogEntry(daysAgo(1), 0),
            DailyLogEntry(daysAgo(2), 10),
        )
        assertThat(KhatamProgressCalculator.currentStreak(entries, now)).isEqualTo(1)
    }

    @Test
    fun `duplicate entries for one day count once`() {
        val entries = listOf(
            DailyLogEntry(daysAgo(0), 10),
            DailyLogEntry(daysAgo(0) + 3_600_000, 5),
            DailyLogEntry(daysAgo(1), 10),
        )
        assertThat(KhatamProgressCalculator.currentStreak(entries, now)).isEqualTo(2)
    }

    // ---- longestStreak ----

    @Test
    fun `longest streak finds the best run in history`() {
        // A 2-day run recently, and a 4-day run further back.
        assertThat(KhatamProgressCalculator.longestStreak(logs(0, 1, 5, 6, 7, 8)))
            .isEqualTo(4)
    }

    @Test
    fun `longest streak of isolated days is one`() {
        assertThat(KhatamProgressCalculator.longestStreak(logs(0, 3, 9))).isEqualTo(1)
    }

    @Test
    fun `longest streak with no logs is zero`() {
        assertThat(KhatamProgressCalculator.longestStreak(emptyList())).isEqualTo(0)
    }

    // ---- insights ----

    @Test
    fun `insights combine into a consistent view`() {
        val khatam = Khatam(
            id = 1,
            name = "Test",
            dailyTarget = 100,
            totalAyahsRead = 1000,
            startedAt = now - 10 * day, createdAt = 0L, updatedAt = 0L,
        )
        val juz = List(30) { i ->
            JuzProgressInfo(juzNumber = i + 1, totalAyahs = 200, readAyahs = if (i < 5) 200 else 0)
        }

        val insights = KhatamProgressCalculator.insights(khatam, logs(0, 1, 2), juz, now)

        assertThat(insights.daysActive).isEqualTo(10)
        assertThat(insights.averagePace).isEqualTo(100f)
        assertThat(insights.paceStatus).isEqualTo(KhatamPace.ON_TRACK)
        assertThat(insights.juzCompleted).isEqualTo(5)
        assertThat(insights.currentStreak).isEqualTo(3)
        assertThat(insights.remainingAyahs)
            .isEqualTo(Khatam.TOTAL_QURAN_AYAHS - 1000)
        assertThat(insights.projectedCompletionAt).isNotNull()
    }

    @Test
    fun `current juz is the first incomplete one, not completed plus one`() {
        val khatam = Khatam(id = 1, name = "Out of order", totalAyahsRead = 200,
            startedAt = now - 5 * day, createdAt = 0L, updatedAt = 0L)
        // Only the LAST juz is finished — reading out of order.
        val juz = List(30) { i ->
            JuzProgressInfo(juzNumber = i + 1, totalAyahs = 200,
                readAyahs = if (i == 29) 200 else 0)
        }

        val insights = KhatamProgressCalculator.insights(khatam, logs(0), juz, now)

        assertThat(insights.juzCompleted).isEqualTo(1)
        // completed + 1 would wrongly claim juz 2.
        assertThat(insights.currentJuz).isEqualTo(1)
    }

    @Test
    fun `current juz advances past finished juz read in order`() {
        val khatam = Khatam(id = 1, name = "In order", totalAyahsRead = 1400,
            startedAt = now - 7 * day, createdAt = 0L, updatedAt = 0L)
        val juz = List(30) { i ->
            JuzProgressInfo(juzNumber = i + 1, totalAyahs = 200,
                readAyahs = if (i < 7) 200 else 0)
        }

        val insights = KhatamProgressCalculator.insights(khatam, logs(0), juz, now)

        assertThat(insights.juzCompleted).isEqualTo(7)
        assertThat(insights.currentJuz).isEqualTo(8)
    }

    @Test
    fun `a finished khatam has no projected completion`() {
        val khatam = Khatam(
            id = 1,
            name = "Done",
            totalAyahsRead = Khatam.TOTAL_QURAN_AYAHS,
            startedAt = now - 30 * day, createdAt = 0L, updatedAt = 0L,
        )
        val juz = List(30) { i ->
            JuzProgressInfo(juzNumber = i + 1, totalAyahs = 200, readAyahs = 200)
        }

        val insights = KhatamProgressCalculator.insights(khatam, logs(0), juz, now)

        assertThat(insights.remainingAyahs).isEqualTo(0)
        assertThat(insights.estimatedDaysRemaining).isNull()
        assertThat(insights.projectedCompletionAt).isNull()
        assertThat(insights.juzCompleted).isEqualTo(30)
        // Nothing left incomplete, so it pins to the last juz rather than 31.
        assertThat(insights.currentJuz).isEqualTo(30)
    }

    // ---- juz mapping ----

    @Test
    fun `juz boundaries map ayah ids correctly`() {
        assertThat(KhatamConstants.juzForAyahId(1)).isEqualTo(1)
        assertThat(KhatamConstants.juzForAyahId(148)).isEqualTo(1)
        assertThat(KhatamConstants.juzForAyahId(149)).isEqualTo(2)
        assertThat(KhatamConstants.juzForAyahId(Khatam.TOTAL_QURAN_AYAHS)).isEqualTo(30)
    }

    @Test
    fun `out of range ayah ids have no juz`() {
        assertThat(KhatamConstants.juzForAyahId(0)).isNull()
        assertThat(KhatamConstants.juzForAyahId(Khatam.TOTAL_QURAN_AYAHS + 1)).isNull()
    }

    @Test
    fun `juz ranges cover every ayah exactly once`() {
        val covered = KhatamConstants.JUZ_AYAH_RANGES.sumOf { (start, end) -> end - start + 1 }
        assertThat(covered).isEqualTo(Khatam.TOTAL_QURAN_AYAHS)
        assertThat(KhatamConstants.JUZ_AYAH_RANGES).hasSize(Khatam.TOTAL_JUZ)
    }

    // ── Daily logs derived from read timestamps ─────────────────────────────────────────
    //
    // `khatam_daily_log` is written by exactly one function, `logDailyProgress`, and nothing
    // in the app ever calls it (its never-invoked use case was deleted). So the table was
    // always empty, `currentStreak` and `longestStreak` always computed from an empty list,
    // and the "streak" stat on the khatam detail screen was permanently 0 for every user.
    //
    // The data was there the whole time: `khatam_ayahs.read_at` is stamped on every mark and
    // travels over sync. Deriving the log from it makes the streak work for history already
    // on disk, rather than only for reading done after a fix ships.

    @Test
    fun `reading on several days produces one log entry per day`() {
        val logs = KhatamProgressCalculator.dailyLogsFrom(
            readAt = listOf(now, now + 1000, now - day, now - 2 * day, now - 2 * day)
        )

        assertThat(logs).hasSize(3)
        assertThat(logs.sumOf { it.ayahsRead }).isEqualTo(5)
    }

    @Test
    fun `ayahs read at different times of the same day count as one day`() {
        // Fajr and isha reading is one day's reading, not two. Anchored off the start of the
        // day so the pair stays inside it whatever the JVM's timezone — `now` itself is late
        // evening in UTC, and +8h there is genuinely the next day.
        val morning = startOfDay(now) + TimeUnit.HOURS.toMillis(6)
        val logs = KhatamProgressCalculator.dailyLogsFrom(
            readAt = listOf(morning, morning + TimeUnit.HOURS.toMillis(14))
        )

        assertThat(logs).hasSize(1)
        assertThat(logs.single().ayahsRead).isEqualTo(2)
    }

    @Test
    fun `a derived log yields the streak the detail screen shows`() {
        // Three consecutive days ending today.
        val logs = KhatamProgressCalculator.dailyLogsFrom(
            readAt = listOf(now, now - day, now - 2 * day)
        )

        assertThat(KhatamProgressCalculator.currentStreak(logs, now)).isEqualTo(3)
        assertThat(KhatamProgressCalculator.longestStreak(logs)).isEqualTo(3)
    }

    @Test
    fun `no reading at all is no logs, not a day with zero`() {
        assertThat(KhatamProgressCalculator.dailyLogsFrom(readAt = emptyList())).isEmpty()
    }

    @Test
    fun `logs synced from another device are kept alongside locally derived days`() {
        // Read-ayah rows sync with their read_at, but a peer on an older build may also send
        // rows in khatam_daily_log. Neither source is complete on its own.
        val logs = KhatamProgressCalculator.dailyLogsFrom(
            readAt = listOf(now),
            syncedLogs = listOf(DailyLogEntry(date = now - 5 * day, ayahsRead = 12))
        )

        assertThat(logs).hasSize(2)
        assertThat(logs.sumOf { it.ayahsRead }).isEqualTo(13)
    }

    @Test
    fun `a day counted by both sources takes the larger count, not the sum`() {
        // The same day arriving twice must not double — the synced row and the derived one
        // describe the same reading.
        val logs = KhatamProgressCalculator.dailyLogsFrom(
            readAt = listOf(now, now + 1000, now + 2000),
            syncedLogs = listOf(DailyLogEntry(date = now, ayahsRead = 10))
        )

        assertThat(logs).hasSize(1)
        assertThat(logs.single().ayahsRead).isEqualTo(10)
    }

    @Test
    fun `derived logs are ordered oldest first`() {
        val logs = KhatamProgressCalculator.dailyLogsFrom(
            readAt = listOf(now, now - 2 * day, now - day)
        )

        assertThat(logs.map { it.date }).isInOrder()
    }

    // ── daysAgainstPace ──────────────────────────────────────────────────

    @Test
    fun `being ahead is measured in days of the reader's own target`() {
        // 5 days at 20/day is 100 expected; 180 read is 80 surplus, four target-days of it.
        // Not four calendar days — the unit is the reader's target, which is the only thing
        // "4 days ahead" can honestly mean when everyone's target differs.
        assertThat(
            KhatamProgressCalculator.daysAgainstPace(
                totalAyahsRead = 180, daysActive = 5, dailyTarget = 20
            )
        ).isEqualTo(4)
    }

    @Test
    fun `being behind comes back negative rather than as a magnitude`() {
        // The sign is the caller's to interpret: a plural rule cannot take a negative count, so
        // the direction has to be legible here and turned into copy there.
        assertThat(
            KhatamProgressCalculator.daysAgainstPace(
                totalAyahsRead = 60, daysActive = 5, dailyTarget = 20
            )
        ).isEqualTo(-2)
    }

    @Test
    fun `a fraction of a day either way is on pace`() {
        // Truncating toward zero: one extra ayah is not "a day ahead", and one ayah short is not
        // "a day behind". Rounding away from zero would make the subtitle flicker every mark.
        assertThat(
            KhatamProgressCalculator.daysAgainstPace(101, daysActive = 5, dailyTarget = 20)
        ).isEqualTo(0)
        assertThat(
            KhatamProgressCalculator.daysAgainstPace(99, daysActive = 5, dailyTarget = 20)
        ).isEqualTo(0)
        assertThat(
            KhatamProgressCalculator.daysAgainstPace(100, daysActive = 5, dailyTarget = 20)
        ).isEqualTo(0)
    }

    @Test
    fun `nothing to measure against is null, not zero`() {
        // Zero means "measured, and exactly on pace" — a different statement from "there is no
        // pace yet", and the two get different copy on the More row.
        assertThat(KhatamProgressCalculator.daysAgainstPace(0, daysActive = 0, dailyTarget = 20))
            .isNull()
        assertThat(KhatamProgressCalculator.daysAgainstPace(100, daysActive = 5, dailyTarget = 0))
            .isNull()
    }

    @Test
    fun `a whole quran read on day one does not overflow`() {
        // 6236 ayahs against a target of 1 is 6235 days ahead. Absurd, and it must still be an
        // Int rather than wrapping — hence the Long multiply behind the subtraction.
        assertThat(
            KhatamProgressCalculator.daysAgainstPace(6236, daysActive = 1, dailyTarget = 1)
        ).isEqualTo(6235)
    }
    @Test
    fun `reading week fills missing dates and excludes older and future logs`() {
        val today = java.time.LocalDate.of(2026, 9, 28)
        val zone = java.time.ZoneId.systemDefault()
        fun stamp(offset: Long) = today.plusDays(offset).atStartOfDay(zone).toInstant().toEpochMilli()
        val week = KhatamProgressCalculator.readingWeek(listOf(
            DailyLogEntry(stamp(-7), 99), DailyLogEntry(stamp(-2), 7),
            DailyLogEntry(stamp(0), 20), DailyLogEntry(stamp(1), 99),
        ), stamp(0))
        assertThat(week.map { it.ayahsRead }).containsExactly(0, 0, 0, 0, 7, 0, 20).inOrder()
        assertThat(week.first().date).isEqualTo(stamp(-6))
        assertThat(KhatamProgressCalculator.readingWeek(emptyList(), stamp(0)).sumOf { it.ayahsRead }).isEqualTo(0)
    }

    @Test
    fun `reading week keeps all seven local dates over autumn clock change`() {
        val original = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Dublin"))
            val now = java.time.Instant.parse("2026-10-27T12:00:00Z").toEpochMilli()
            val week = KhatamProgressCalculator.readingWeek(emptyList(), now)
            assertThat(week.map { java.time.Instant.ofEpochMilli(it.date).atZone(java.time.ZoneId.systemDefault()).dayOfMonth })
                .containsExactly(21, 22, 23, 24, 25, 26, 27).inOrder()
        } finally {
            java.util.TimeZone.setDefault(original)
        }
    }

}
