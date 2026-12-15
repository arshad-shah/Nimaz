package com.arshadshah.nimaz.data.repository

import com.arshadshah.nimaz.core.common.MILLIS_PER_DAY
import com.arshadshah.nimaz.core.common.toUtcMidnightMillis
import com.arshadshah.nimaz.data.local.database.dao.QaidaDao
import com.arshadshah.nimaz.data.local.user.BookmarkCountRow
import com.arshadshah.nimaz.data.local.user.BookmarkKind
import com.arshadshah.nimaz.data.local.user.FastCountRow
import com.arshadshah.nimaz.data.local.user.PrayerStatusCountRow
import com.arshadshah.nimaz.data.local.user.RamadanCountRow
import com.arshadshah.nimaz.data.local.user.StatisticsDao
import com.arshadshah.nimaz.data.local.user.StatusCountRow
import com.arshadshah.nimaz.domain.model.ActiveKhatamProgress
import com.arshadshah.nimaz.domain.model.AreaStats
import com.arshadshah.nimaz.domain.model.DhikrTotal
import com.arshadshah.nimaz.domain.model.FastStatus
import com.arshadshah.nimaz.domain.model.FastType
import com.arshadshah.nimaz.domain.model.FastingStatsSummary
import com.arshadshah.nimaz.domain.model.LearningStatsSummary
import com.arshadshah.nimaz.domain.model.MakeupFastStatus
import com.arshadshah.nimaz.domain.model.PrayerDayRecord
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerOutcomeCounts
import com.arshadshah.nimaz.domain.model.PrayerStatsSummary
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.QuranStatsSummary
import com.arshadshah.nimaz.domain.model.RamadanFasts
import com.arshadshah.nimaz.domain.model.SavedStatsSummary
import com.arshadshah.nimaz.domain.model.TasbihStatsSummary
import com.arshadshah.nimaz.domain.repository.StatisticsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns [StatisticsDao]'s rows into the page's domain models. Every `*Row` stays inside this file:
 * `PublicApiHasNoPersistenceTypesTest` holds the public surface to domain types.
 *
 * The zone comes from the injected [Clock], so "a day" here is the same local day every tracker
 * writes — and a test can pin it.
 */
@Singleton
class StatisticsRepositoryImpl @Inject constructor(
    private val dao: StatisticsDao,
    private val qaidaDao: QaidaDao,
    private val clock: Clock,
) : StatisticsRepository {

    override fun observeFirstActivityDay(): Flow<LocalDate?> = combine(
        dao.observeFirstPrayerDay(),
        dao.observeFirstFastDay(),
        dao.observeFirstTasbihDay(),
        dao.observeFirstReadingDay(),
        combine(dao.observeFirstKhatamMarkMillis(), dao.observeFirstZakatMillis()) { a, b -> a to b },
    ) { prayer, fast, tasbih, reading, (khatamMark, zakat) ->
        listOfNotNull(
            prayer?.let(::dayOf), fast?.let(::dayOf), tasbih?.let(::dayOf), reading?.let(::dayOf),
            khatamMark?.let(::localDayOf), zakat?.let(::localDayOf),
        ).minOrNull()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePrayer(
        first: LocalDate,
        last: LocalDate,
        today: LocalDate,
    ): Flow<AreaStats<PrayerStatsSummary>> {
        val start = first.toUtcMidnightMillis()
        val end = last.toUtcMidnightMillis()
        val unrecorded = dao.observeFirstPrayerDay().flatMapLatest { firstRecord ->
            // Only days that have fully passed, from the first record on: a prayer later today is
            // not unrecorded yet, and nobody is told they "missed" the years before they installed.
            val from = firstRecord?.let { maxOf(dayOf(it), first) }
            val to = minOf(last, today.minusDays(1))
            if (from == null || from.isAfter(to)) {
                flow { emit(0) }
            } else {
                val slots = (to.toEpochDay() - from.toEpochDay() + 1) * PRAYERS_PER_DAY
                dao.observeRecordedPrayerCount(from.toUtcMidnightMillis(), to.toUtcMidnightMillis())
                    .map { recorded -> (slots - recorded).toInt().coerceAtLeast(0) }
            }
        }
        return combine(
            dao.observePrayerStatusCounts(start, end),
            dao.observeDaysWithAllFivePrayed(start, end),
            unrecorded,
            dao.observeQadaOwed(),
            dao.observeFirstPrayerDay(),
        ) { rows, allFive, unrecordedCount, qadaOwed, firstRecord ->
            if (firstRecord == null) return@combine AreaStats(everUsed = false, inRange = null)
            if (rows.isEmpty()) return@combine AreaStats(everUsed = true, inRange = null)
            val byPrayer = rows
                .groupBy { PrayerName.fromStringOrNull(it.prayerName) }
                .filterKeys { it != null && it != PrayerName.SUNRISE }
                .map { (name, group) -> name!! to group.toOutcomes() }
                .toMap()
            AreaStats(
                everUsed = true,
                inRange = PrayerStatsSummary(
                    total = byPrayer.values.fold(PrayerOutcomeCounts()) { acc, c -> acc + c },
                    byPrayer = byPrayer,
                    inCongregation = rows
                        .filter { it.isJamaah && PrayerStatus.fromString(it.status).countsAsPrayed }
                        .sumOf { it.count },
                    daysWithAllFivePrayed = allFive,
                    unrecorded = unrecordedCount,
                    qadaOwed = qadaOwed,
                ),
            )
        }
    }

    override fun observePrayerDays(first: LocalDate, last: LocalDate): Flow<List<PrayerDayRecord>> =
        dao.observePrayerDays(first.toUtcMidnightMillis(), last.toUtcMidnightMillis()).map { rows ->
            rows.groupBy { it.date }.map { (date, dayRows) ->
                PrayerDayRecord(
                    date = dayOf(date),
                    statuses = dayRows.mapNotNull { row ->
                        val name = PrayerName.fromStringOrNull(row.prayerName) ?: return@mapNotNull null
                        val status = PrayerStatus.fromStringOrNull(row.status) ?: return@mapNotNull null
                        name to status
                    }.toMap(),
                )
            }
        }

    override fun observeFasting(first: LocalDate, last: LocalDate): Flow<AreaStats<FastingStatsSummary>> {
        val start = first.toUtcMidnightMillis()
        val end = last.toUtcMidnightMillis()
        return combine(
            dao.observeFastCounts(start, end),
            dao.observeRamadanCounts(),
            dao.observeMakeupStatusCounts(),
            dao.observeMakeupKept(instantStart(first), instantStart(last.plusDays(1))),
            dao.observeFirstFastDay(),
        ) { counts, ramadans, makeup, makeupKept, firstFast ->
            val makeupByStatus = makeup.toMakeupCounts()
            if (firstFast == null && makeupByStatus.isEmpty()) {
                return@combine AreaStats(everUsed = false, inRange = null)
            }
            if (counts.isEmpty() && makeupKept == 0) return@combine AreaStats(everUsed = true, inRange = null)
            AreaStats(everUsed = true, inRange = counts.toFastingSummary(ramadans, makeupByStatus, makeupKept))
        }
    }

    override fun observeQuran(first: LocalDate, last: LocalDate): Flow<AreaStats<QuranStatsSummary>> {
        val start = first.toUtcMidnightMillis()
        val end = last.toUtcMidnightMillis()
        val from = instantStart(first)
        val until = instantStart(last.plusDays(1))
        val reading = combine(
            dao.observeReadingTotals(start, end),
            dao.observeReadingSeconds(start, end),
            dao.observeReadingDayCount(start, end),
        ) { totals, seconds, days -> Triple(totals, seconds, days) }
        val khatam = combine(
            dao.observeKhatamAyahsMarked(from, until),
            dao.observeKhatamsCompleted(from, until),
            dao.observeKhatamsCompletedAllTime(),
            dao.observeActiveKhatam(),
        ) { marked, completed, completedAllTime, active -> KhatamFigures(marked, completed, completedAllTime, active) }
        return combine(
            reading,
            khatam,
            dao.observeFirstReadingDay(),
            dao.observeKhatamCount(),
        ) { (totals, seconds, days), k, firstReading, khatamCount ->
            if (firstReading == null && khatamCount == 0) return@combine AreaStats(everUsed = false, inRange = null)
            val active = k.active?.let { ActiveKhatamProgress(it.id, it.name, it.ayahsRead) }
            val anythingInRange = totals.ayahs > 0 || seconds > 0 || k.marked > 0 || k.completed > 0
            if (!anythingInRange && active == null) return@combine AreaStats(everUsed = true, inRange = null)
            AreaStats(
                everUsed = true,
                inRange = QuranStatsSummary(
                    ayahsRead = totals.ayahs,
                    daysRead = days,
                    secondsRead = seconds,
                    surahsTouched = totals.surahs,
                    khatamAyahsMarked = k.marked,
                    khatamsCompletedInRange = k.completed,
                    khatamsCompletedAllTime = k.completedAllTime,
                    activeKhatam = active,
                ),
            )
        }
    }

    override fun observeTasbih(first: LocalDate, last: LocalDate): Flow<AreaStats<TasbihStatsSummary>> {
        val start = first.toUtcMidnightMillis()
        val end = last.toUtcMidnightMillis()
        return combine(
            dao.observeTasbihTotals(start, end),
            dao.observeTopDhikr(start, end, TOP_DHIKR),
            dao.observeFirstTasbihDay(),
        ) { totals, top, firstDay ->
            when {
                firstDay == null -> AreaStats(everUsed = false, inRange = null)
                totals.sessions == 0 -> AreaStats(everUsed = true, inRange = null)
                else -> AreaStats(
                    everUsed = true,
                    inRange = TasbihStatsSummary(
                        totalCount = totals.total,
                        sessions = totals.sessions,
                        durationMillis = totals.duration,
                        top = top.map { DhikrTotal(it.name?.takeIf(String::isNotBlank), it.total) },
                    ),
                )
            }
        }
    }

    override fun observeSaved(): Flow<AreaStats<SavedStatsSummary>> = combine(
        dao.observeBookmarkCounts(),
        dao.observeTafseerHighlightCount(),
        dao.observeTafseerNoteCount(),
    ) { bookmarks, highlights, notes ->
        val summary = bookmarks.toSavedSummary(highlights, notes)
        val any = summary.total > 0 || summary.verseNotes > 0
        AreaStats(everUsed = any, inRange = summary.takeIf { any })
    }

    override fun observeLearning(): Flow<AreaStats<LearningStatsSummary>> =
        combine(dao.observeQaidaTotals(), flow { emit(qaidaDao.lessonCount()) }) { qaida, lessons ->
            if (qaida.started == 0) {
                AreaStats(everUsed = false, inRange = null)
            } else {
                AreaStats(
                    everUsed = true,
                    inRange = LearningStatsSummary(
                        qaidaLessonsCompleted = qaida.completed,
                        qaidaLessonsTotal = lessons,
                        qaidaStars = qaida.stars,
                    ),
                )
            }
        }

    private fun dayOf(utcMidnightMillis: Long): LocalDate =
        LocalDate.ofEpochDay(Math.floorDiv(utcMidnightMillis, MILLIS_PER_DAY))

    private fun localDayOf(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(clock.zone).toLocalDate()

    private fun instantStart(day: LocalDate): Long = day.atStartOfDay(clock.zone).toInstant().toEpochMilli()

    private data class KhatamFigures(
        val marked: Int,
        val completed: Int,
        val completedAllTime: Int,
        val active: com.arshadshah.nimaz.data.local.user.ActiveKhatamRow?,
    )

    private companion object {
        const val PRAYERS_PER_DAY = 5L
        const val TOP_DHIKR = 5
    }
}

private fun List<PrayerStatusCountRow>.toOutcomes(): PrayerOutcomeCounts =
    fold(PrayerOutcomeCounts()) { acc, row ->
        when (PrayerStatus.fromStringOrNull(row.status)) {
            PrayerStatus.PRAYED -> acc.copy(onTime = acc.onTime + row.count)
            PrayerStatus.LATE -> acc.copy(late = acc.late + row.count)
            PrayerStatus.QADA -> acc.copy(madeUp = acc.madeUp + row.count)
            PrayerStatus.MISSED -> acc.copy(notPrayed = acc.notPrayed + row.count)
            else -> acc
        }
    }

private fun List<StatusCountRow>.toMakeupCounts(): Map<MakeupFastStatus, Int> =
    groupBy { MakeupFastStatus.fromString(it.status) }.mapValues { (_, rows) -> rows.sumOf { it.count } }

private fun List<FastCountRow>.toFastingSummary(
    ramadans: List<RamadanCountRow>,
    makeup: Map<MakeupFastStatus, Int>,
    makeupKept: Int,
): FastingStatsSummary {
    val fasted = filter { FastStatus.fromStringOrNull(it.status) == FastStatus.FASTED }
        .groupBy { FastType.fromString(it.fastType) }
        .mapValues { (_, rows) -> rows.sumOf { it.count } }
    fun countOf(status: FastStatus) = filter { FastStatus.fromStringOrNull(it.status) == status }.sumOf { it.count }
    return FastingStatsSummary(
        fastedByType = fasted,
        excused = countOf(FastStatus.EXEMPTED),
        notFasted = countOf(FastStatus.NOT_FASTED) + countOf(FastStatus.MAKEUP_DUE),
        makeupKept = makeupKept,
        makeupOwed = makeup[MakeupFastStatus.PENDING] ?: 0,
        fidyaPaid = makeup[MakeupFastStatus.FIDYA_PAID] ?: 0,
        ramadans = ramadans.groupBy { it.hijriYear }.map { (year, rows) ->
            fun of(status: FastStatus) = rows.filter { FastStatus.fromStringOrNull(it.status) == status }.sumOf { it.count }
            RamadanFasts(
                hijriYear = year,
                fasted = of(FastStatus.FASTED),
                excused = of(FastStatus.EXEMPTED),
                notFasted = of(FastStatus.NOT_FASTED) + of(FastStatus.MAKEUP_DUE),
            )
        }.sortedByDescending { it.hijriYear },
    )
}

private fun List<BookmarkCountRow>.toSavedSummary(highlights: Int, notes: Int): SavedStatsSummary {
    fun saved(vararg kinds: String) = filter { it.kind in kinds }.sumOf { it.saved }
    return SavedStatsSummary(
        verses = saved(BookmarkKind.AYAH),
        verseNotes = filter { it.kind == BookmarkKind.AYAH }.sumOf { it.noted },
        hadith = saved(BookmarkKind.HADITH),
        duas = saved(BookmarkKind.DUA),
        names = saved(BookmarkKind.ASMA_UL_HUSNA, BookmarkKind.ASMA_UN_NABI),
        prophets = saved(BookmarkKind.PROPHET),
        tafseerHighlights = highlights,
        tafseerNotes = notes,
    )
}
