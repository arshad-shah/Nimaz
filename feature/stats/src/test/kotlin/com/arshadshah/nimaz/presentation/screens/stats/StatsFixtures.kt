package com.arshadshah.nimaz.presentation.screens.stats

import com.arshadshah.nimaz.domain.model.ActiveKhatamProgress
import com.arshadshah.nimaz.domain.model.ActivitySummary
import com.arshadshah.nimaz.domain.model.AreaStats
import com.arshadshah.nimaz.domain.model.DhikrTotal
import com.arshadshah.nimaz.domain.model.FastType
import com.arshadshah.nimaz.domain.model.FastingStatsSummary
import com.arshadshah.nimaz.domain.model.LearningStatsSummary
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerOutcomeCounts
import com.arshadshah.nimaz.domain.model.PrayerStatsSummary
import com.arshadshah.nimaz.domain.model.QuranStatsSummary
import com.arshadshah.nimaz.domain.model.RamadanFasts
import com.arshadshah.nimaz.domain.model.SavedStatsSummary
import com.arshadshah.nimaz.domain.model.StatsRange
import com.arshadshah.nimaz.domain.model.StatsRangeKind
import com.arshadshah.nimaz.domain.model.TasbihStatsSummary
import com.arshadshah.nimaz.domain.model.ZakatStatsSummary
import java.time.LocalDate

/** Sample figures for the Statistics page's tests — and, outside the repo, its renders. */
object StatsFixtures {
    val today: LocalDate = LocalDate.of(2026, 12, 15)

    fun range(kind: StatsRangeKind = StatsRangeKind.MONTH) =
        StatsRange.of(kind, today, firstRecord = LocalDate.of(2025, 3, 1))

    private fun <T> unused() = AreaStats<T>(everUsed = false, inRange = null)
    private fun <T> idle() = AreaStats<T>(everUsed = true, inRange = null)

    fun empty(kind: StatsRangeKind = StatsRangeKind.MONTH) = ActivitySummary(
        range = StatsRange.of(kind, today, null),
        prayer = unused(), fasting = unused(), quran = unused(), tasbih = unused(),
        saved = unused(), learning = unused(), zakat = unused(),
    )

    val prayer = PrayerStatsSummary(
        total = PrayerOutcomeCounts(onTime = 112, late = 19, madeUp = 4, notPrayed = 7),
        byPrayer = mapOf(
            PrayerName.FAJR to PrayerOutcomeCounts(onTime = 18, late = 6, madeUp = 2, notPrayed = 3),
            PrayerName.DHUHR to PrayerOutcomeCounts(onTime = 24, late = 3, notPrayed = 1),
            PrayerName.ASR to PrayerOutcomeCounts(onTime = 23, late = 4, madeUp = 1, notPrayed = 1),
            PrayerName.MAGHRIB to PrayerOutcomeCounts(onTime = 26, late = 2),
            PrayerName.ISHA to PrayerOutcomeCounts(onTime = 21, late = 4, madeUp = 1, notPrayed = 2),
        ),
        inCongregation = 23,
        daysWithAllFivePrayed = 17,
        unrecorded = 8,
        qadaOwed = 5,
    )

    val fasting = FastingStatsSummary(
        fastedByType = mapOf(FastType.VOLUNTARY to 6, FastType.MAKEUP to 2),
        excused = 1,
        notFasted = 1,
        makeupKept = 2,
        makeupOwed = 3,
        fidyaPaid = 0,
        ramadans = listOf(RamadanFasts(hijriYear = 1447, fasted = 26, excused = 4, notFasted = 0)),
    )

    val quran = QuranStatsSummary(
        ayahsRead = 412,
        daysRead = 19,
        secondsRead = 4 * 3600L + 20 * 60,
        surahsTouched = 11,
        khatamAyahsMarked = 380,
        khatamsCompletedInRange = 0,
        khatamsCompletedAllTime = 2,
        activeKhatam = ActiveKhatamProgress(id = 1, name = "Ramadan khatam", ayahsRead = 2310),
    )

    val tasbih = TasbihStatsSummary(
        totalCount = 3300,
        sessions = 31,
        durationMillis = 0,
        top = listOf(DhikrTotal("SubhanAllah", 1200), DhikrTotal("Alhamdulillah", 990), DhikrTotal(null, 140)),
    )

    val saved = SavedStatsSummary(verses = 14, verseNotes = 3, hadith = 6, duas = 9, names = 2, tafseerHighlights = 4)

    val learning = LearningStatsSummary(qaidaLessonsCompleted = 9, qaidaLessonsTotal = 30, qaidaStars = 22)

    val zakat = ZakatStatsSummary(
        calculations = 2,
        lastCalculatedAt = 0,
        paidByCurrency = sortedMapOf("EUR" to 412.5, "GBP" to 120.0),
        unpaid = 1,
    )

    fun full(kind: StatsRangeKind = StatsRangeKind.MONTH) = ActivitySummary(
        range = range(kind),
        prayer = AreaStats(true, prayer),
        fasting = AreaStats(true, fasting),
        quran = AreaStats(true, quran),
        tasbih = AreaStats(true, tasbih),
        saved = AreaStats(true, saved),
        learning = AreaStats(true, learning),
        zakat = AreaStats(true, zakat),
    )

    /** A new-ish user: prayer this month, a fast long ago, nothing else. */
    fun partial() = empty().copy(
        range = range(),
        prayer = AreaStats(true, prayer.copy(qadaOwed = 0)),
        fasting = idle(),
    )
}
