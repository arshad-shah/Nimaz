package com.arshadshah.nimaz.widget.core

import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.widget.nextprayer.NextPrayerEntry
import com.arshadshah.nimaz.widget.nextprayer.nextIndexAt
import com.arshadshah.nimaz.widget.prayertimes.PrayerTimesData
import com.arshadshah.nimaz.widget.prayertimes.nextPrayerIndex
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Both prayer widgets pick "next" at render time, through the app's one rule (`nextPrayerIndexAt`
 * in `:core:common`) under their own named presets (#717). This replaces `PrayerHighlightTest`,
 * which tested the widgets' private copy of that rule; the cases it pinned for the Prayer Times
 * widget are kept below, now against the function the widget actually calls, beside the Next
 * Prayer widget's two differences — Sunrise counts, and after Isha it rolls to tomorrow.
 */
class NextPrayerSelectionTest {

    // A representative day in chronological order.
    private val fajr = 1_000L
    private val sunrise = 1_500L
    private val dhuhr = 2_000L
    private val asr = 3_000L
    private val maghrib = 4_000L
    private val isha = 5_000L
    private val tomorrowsFajr = 9_000L

    private val grid = PrayerTimesData(
        fajrEpochMillis = fajr,
        dhuhrEpochMillis = dhuhr,
        asrEpochMillis = asr,
        maghribEpochMillis = maghrib,
        ishaEpochMillis = isha,
    )

    private fun entry(type: PrayerType, at: Long, isTomorrow: Boolean = false) =
        NextPrayerEntry(prayerName = type.displayName, epochMillis = at, isTomorrow = isTomorrow)

    private val schedule = listOf(
        entry(PrayerType.FAJR, fajr),
        entry(PrayerType.SUNRISE, sunrise),
        entry(PrayerType.DHUHR, dhuhr),
        entry(PrayerType.ASR, asr),
        entry(PrayerType.MAGHRIB, maghrib),
        entry(PrayerType.ISHA, isha),
        entry(PrayerType.FAJR, tomorrowsFajr, isTomorrow = true),
    )

    // ── Prayer Times widget ─────────────────────────────────────────────────────

    @Test
    fun `before fajr the grid highlights fajr`() {
        assertEquals(0, grid.nextPrayerIndex(nowMillis = 500L))
    }

    @Test
    fun `between dhuhr and asr the grid highlights asr`() {
        assertEquals(2, grid.nextPrayerIndex(nowMillis = 2_500L))
    }

    @Test
    fun `at the exact prayer instant the grid advances to the following prayer`() {
        // Dhuhr's countdown has hit zero, so Asr is now the next prayer.
        assertEquals(2, grid.nextPrayerIndex(nowMillis = 2_000L))
    }

    @Test
    fun `inside fajr the grid highlights dhuhr, because it has no sunrise`() {
        assertEquals(1, grid.nextPrayerIndex(nowMillis = 1_200L))
    }

    @Test
    fun `after isha the grid highlights nothing`() {
        assertEquals(-1, grid.nextPrayerIndex(nowMillis = 6_000L))
    }

    @Test
    fun `unknown (zero) epochs are never highlighted`() {
        assertEquals(-1, PrayerTimesData().nextPrayerIndex(nowMillis = 6_000L))
    }

    // ── Next Prayer widget ──────────────────────────────────────────────────────

    @Test
    fun `inside fajr the countdown names sunrise`() {
        assertEquals(1, schedule.nextIndexAt(nowMillis = 1_200L))
    }

    @Test
    fun `after isha the countdown rolls to tomorrow's fajr`() {
        val index = schedule.nextIndexAt(nowMillis = 6_000L)
        assertEquals(6, index)
        assertEquals(true, schedule[index].isTomorrow)
    }

    @Test
    fun `before isha the countdown names isha, not tomorrow`() {
        assertEquals(5, schedule.nextIndexAt(nowMillis = 4_500L))
    }

    @Test
    fun `past tomorrow's fajr too, there is nothing to name`() {
        assertEquals(-1, schedule.nextIndexAt(nowMillis = 10_000L))
    }
}
