package com.arshadshah.nimaz.domain.model

import java.time.LocalDate

/**
 * The windows the Statistics page offers. **Rolling**, ending today: the last 7, 30 and 365 days,
 * and everything since the first thing the user recorded.
 */
enum class StatsRangeKind(val days: Long?) {
    WEEK(7),
    MONTH(30),
    YEAR(365),
    ALL_TIME(null);

    companion object {
        val DEFAULT = MONTH

        fun fromName(name: String?): StatsRangeKind = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * One resolved window: [first] and [last] are both **inclusive** local days.
 *
 * For [StatsRangeKind.ALL_TIME], [first] is the day of the first record, or today when there is
 * none — never a made-up floor like "ten years ago".
 */
data class StatsRange(
    val kind: StatsRangeKind,
    val first: LocalDate,
    val last: LocalDate,
) {
    /** How many days the window covers, both ends included. */
    val dayCount: Long get() = last.toEpochDay() - first.toEpochDay() + 1

    companion object {
        fun of(kind: StatsRangeKind, today: LocalDate, firstRecord: LocalDate?): StatsRange {
            val first = when (val days = kind.days) {
                null -> minOf(firstRecord ?: today, today)
                else -> today.minusDays(days - 1)
            }
            return StatsRange(kind, first, today)
        }
    }
}

/** The five prayers' outcomes in a window. Sunrise is never counted. */
data class PrayerOutcomeCounts(
    val onTime: Int = 0,
    val late: Int = 0,
    val madeUp: Int = 0,
    val notPrayed: Int = 0,
) {
    /** Prayed in its time, on time or late. Made-up prayers are counted separately. */
    val prayed: Int get() = onTime + late
    val recorded: Int get() = onTime + late + madeUp + notPrayed

    operator fun plus(other: PrayerOutcomeCounts) = PrayerOutcomeCounts(
        onTime + other.onTime, late + other.late, madeUp + other.madeUp, notPrayed + other.notPrayed,
    )
}

/**
 * What the user recorded about their prayers in a window.
 *
 * [unrecorded] counts prayer times in the window, from the first record on and before today, that
 * have no record at all — shown as unrecorded, **never** as missed. [qadaOwed] is not windowed:
 * it is every prayer marked not prayed and not yet made up.
 */
data class PrayerStatsSummary(
    val total: PrayerOutcomeCounts,
    val byPrayer: Map<PrayerName, PrayerOutcomeCounts>,
    val inCongregation: Int,
    val daysWithAllFivePrayed: Int,
    val unrecorded: Int,
    val qadaOwed: Int,
)

/** One day's five prayers, for the month grid. A missing prayer has no record. */
data class PrayerDayRecord(
    val date: LocalDate,
    val statuses: Map<PrayerName, PrayerStatus>,
)

/** One Ramadan, by Hijri year. */
data class RamadanFasts(
    val hijriYear: Int,
    val fasted: Int,
    val excused: Int,
    val notFasted: Int,
)

/**
 * What the user recorded about fasting in a window. [makeupOwed] and [ramadans] are not windowed:
 * a debt is a debt whatever the range, and a Ramadan is one whole month.
 */
data class FastingStatsSummary(
    val fastedByType: Map<FastType, Int>,
    val excused: Int,
    val notFasted: Int,
    val makeupKept: Int,
    val makeupOwed: Int,
    val fidyaPaid: Int,
    val ramadans: List<RamadanFasts>,
) {
    val totalFasted: Int get() = fastedByType.values.sum()
}

/** The khatam the user is reading now. */
data class ActiveKhatamProgress(
    val id: Long,
    val name: String,
    val ayahsRead: Int,
) {
    val fraction: Float get() = (ayahsRead.toFloat() / Khatam.TOTAL_QURAN_AYAHS).coerceIn(0f, 1f)
}

/**
 * Qur'an activity in a window: what the reading log saw ([ayahsRead], [daysRead], [secondsRead],
 * [surahsTouched]), what the user ticked in a khatam ([khatamAyahsMarked]), and the khatams
 * themselves. The two are kept apart on purpose: a tick is a claim the user made, the log is what
 * the reader measured, and adding them would count a verse twice.
 */
data class QuranStatsSummary(
    val ayahsRead: Int,
    val daysRead: Int,
    val secondsRead: Long,
    val surahsTouched: Int,
    val khatamAyahsMarked: Int,
    val khatamsCompletedInRange: Int,
    val khatamsCompletedAllTime: Int,
    val activeKhatam: ActiveKhatamProgress?,
)

/** One dhikr's total in a window; [name] is null for the free counter. */
data class DhikrTotal(val name: String?, val count: Int)

data class TasbihStatsSummary(
    val totalCount: Int,
    val sessions: Int,
    val durationMillis: Long,
    val top: List<DhikrTotal>,
)

/** Everything the user has saved, all time. Counts only — never the text of a note. */
data class SavedStatsSummary(
    val verses: Int = 0,
    val verseNotes: Int = 0,
    val hadith: Int = 0,
    val duas: Int = 0,
    val names: Int = 0,
    val prophets: Int = 0,
    val tafseerHighlights: Int = 0,
    val tafseerNotes: Int = 0,
) {
    val total: Int
        get() = verses + hadith + duas + names + prophets + tafseerHighlights + tafseerNotes
}

data class LearningStatsSummary(
    val qaidaLessonsCompleted: Int,
    val qaidaLessonsTotal: Int,
    val qaidaStars: Int,
)

/**
 * Zakat in a window. Amounts are **per currency** and never added across currencies:
 * [paidByCurrency] maps an ISO 4217 code to what was paid in it.
 */
data class ZakatStatsSummary(
    val calculations: Int,
    val lastCalculatedAt: Long?,
    val paidByCurrency: Map<String, Double>,
    val unpaid: Int,
)

/**
 * What an area holds: [everUsed] false means the user has never recorded anything there, and the
 * page does not show it at all. [inRange] is null when the area was used, but not in this window.
 */
data class AreaStats<T>(
    val everUsed: Boolean,
    val inRange: T?,
)

/** The whole Statistics page for one window. */
data class ActivitySummary(
    val range: StatsRange,
    val prayer: AreaStats<PrayerStatsSummary>,
    val fasting: AreaStats<FastingStatsSummary>,
    val quran: AreaStats<QuranStatsSummary>,
    val tasbih: AreaStats<TasbihStatsSummary>,
    val saved: AreaStats<SavedStatsSummary>,
    val learning: AreaStats<LearningStatsSummary>,
    val zakat: AreaStats<ZakatStatsSummary>,
) {
    /** Nothing anywhere: the new-user state. */
    val isEmpty: Boolean
        get() = listOf(prayer, fasting, quran, tasbih, saved, learning, zakat).none { it.everUsed }
}

/** The areas, in the order the page shows them. Also the drill-down's route argument. */
enum class StatsArea {
    PRAYER, FASTING, QURAN, TASBIH, SAVED, LEARNING, ZAKAT;

    companion object {
        fun fromKey(key: String?): StatsArea? = entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
    }
}
