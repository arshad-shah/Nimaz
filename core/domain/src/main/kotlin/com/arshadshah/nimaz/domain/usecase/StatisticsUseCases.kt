package com.arshadshah.nimaz.domain.usecase

import com.arshadshah.nimaz.domain.model.ActivitySummary
import com.arshadshah.nimaz.domain.model.AreaStats
import com.arshadshah.nimaz.domain.model.FastingStatsSummary
import com.arshadshah.nimaz.domain.model.PrayerDayRecord
import com.arshadshah.nimaz.domain.model.PrayerStatsSummary
import com.arshadshah.nimaz.domain.model.QuranStatsSummary
import com.arshadshah.nimaz.domain.model.SavedStatsSummary
import com.arshadshah.nimaz.domain.model.StatsRange
import com.arshadshah.nimaz.domain.model.StatsRangeKind
import com.arshadshah.nimaz.domain.model.TasbihStatsSummary
import com.arshadshah.nimaz.domain.model.ZakatHistoryEntry
import com.arshadshah.nimaz.domain.model.ZakatStatsSummary
import com.arshadshah.nimaz.domain.repository.StatisticsRepository
import com.arshadshah.nimaz.domain.repository.ZakatRepository
import com.arshadshah.nimaz.domain.repository.settings.ZakatSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** The Statistics page's reads. Everything here is read-only. */
data class StatisticsUseCases(
    val observeSummary: ObserveActivitySummaryUseCase,
    val observePrayerDays: ObservePrayerDaysUseCase,
)

/**
 * The whole Statistics page for a [StatsRangeKind], resolved against [today] in [zone].
 *
 * "All time" starts on the first day anything was recorded, so the window is re-resolved whenever
 * that changes — the first prayer a new user logs moves it.
 */
class ObserveActivitySummaryUseCase @Inject constructor(
    private val repository: StatisticsRepository,
    private val zakatRepository: ZakatRepository,
    private val zakatSettings: ZakatSettings,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(kind: StatsRangeKind, today: LocalDate, zone: ZoneId): Flow<ActivitySummary> =
        repository.observeFirstActivityDay()
            .distinctUntilChanged()
            .flatMapLatest { firstDay -> observe(StatsRange.of(kind, today, firstDay), today, zone) }

    private fun observe(range: StatsRange, today: LocalDate, zone: ZoneId): Flow<ActivitySummary> {
        val worship = combine(
            repository.observePrayer(range.first, range.last, today),
            repository.observeFasting(range.first, range.last),
            repository.observeQuran(range.first, range.last),
            repository.observeTasbih(range.first, range.last),
            repository.observeSaved(),
        ) { prayer, fasting, quran, tasbih, saved -> Worship(prayer, fasting, quran, tasbih, saved) }
        val zakat = combine(zakatRepository.getAllHistory(), zakatSettings.zakatCurrency) { history, currency ->
            zakatStats(history, range, zone, currency)
        }
        return combine(worship, repository.observeLearning(), zakat) { w, learning, zakatStats ->
            ActivitySummary(
                range = range,
                prayer = w.prayer,
                fasting = w.fasting,
                quran = w.quran,
                tasbih = w.tasbih,
                saved = w.saved,
                learning = learning,
                zakat = zakatStats,
            )
        }
    }

    private data class Worship(
        val prayer: AreaStats<PrayerStatsSummary>,
        val fasting: AreaStats<FastingStatsSummary>,
        val quran: AreaStats<QuranStatsSummary>,
        val tasbih: AreaStats<TasbihStatsSummary>,
        val saved: AreaStats<SavedStatsSummary>,
    )

    companion object {
        /**
         * Zakat in [range], **per currency**. A record saved before the currency was stored (`""`)
         * is read in [currentCurrency], as the zakat history screen reads it. Amounts in two
         * currencies are never added: there is no exchange rate on the device, and a sum of
         * rupees and dollars is not a number anyone paid.
         */
        fun zakatStats(
            history: List<ZakatHistoryEntry>,
            range: StatsRange,
            zone: ZoneId,
            currentCurrency: String,
        ): AreaStats<ZakatStatsSummary> {
            if (history.isEmpty()) return AreaStats(everUsed = false, inRange = null)
            fun inRange(millis: Long): Boolean {
                val day = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
                return !day.isBefore(range.first) && !day.isAfter(range.last)
            }
            val calculated = history.filter { inRange(it.calculatedAt) }
            val paid = history.filter { entry -> entry.isPaid && entry.paidAt?.let { inRange(it) } == true }
            if (calculated.isEmpty() && paid.isEmpty()) return AreaStats(everUsed = true, inRange = null)
            val byCurrency = paid
                .groupBy { it.currency.ifBlank { currentCurrency } }
                .mapValues { (_, entries) -> entries.sumOf { it.zakatDue } }
                .toSortedMap()
            return AreaStats(
                everUsed = true,
                inRange = ZakatStatsSummary(
                    calculations = calculated.size,
                    lastCalculatedAt = calculated.maxOfOrNull { it.calculatedAt },
                    paidByCurrency = byCurrency,
                    unpaid = calculated.count { !it.isPaid },
                ),
            )
        }
    }
}

/** One record per recorded day of the window, for the Prayer area's day grid. */
class ObservePrayerDaysUseCase @Inject constructor(private val repository: StatisticsRepository) {
    operator fun invoke(first: LocalDate, last: LocalDate): Flow<List<PrayerDayRecord>> =
        repository.observePrayerDays(first, last)
}
