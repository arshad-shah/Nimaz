package com.arshadshah.nimaz.domain.usecase.statistics

import com.arshadshah.nimaz.domain.model.AreaStats
import com.arshadshah.nimaz.domain.model.NisabType
import com.arshadshah.nimaz.domain.model.StatsRange
import com.arshadshah.nimaz.domain.model.StatsRangeKind
import com.arshadshah.nimaz.domain.model.ZakatHistoryEntry
import com.arshadshah.nimaz.domain.repository.FakeZakatSettings
import com.arshadshah.nimaz.domain.repository.StatisticsRepository
import com.arshadshah.nimaz.domain.repository.ZakatRepository
import com.arshadshah.nimaz.domain.usecase.ObserveActivitySummaryUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatisticsUseCasesTest {

    private val today = LocalDate.of(2026, 12, 15)
    private val zone = ZoneOffset.UTC

    // --- The window ---------------------------------------------------------------------------

    @Test
    fun `ranges are rolling and include today`() {
        val week = StatsRange.of(StatsRangeKind.WEEK, today, firstRecord = null)
        val month = StatsRange.of(StatsRangeKind.MONTH, today, firstRecord = null)
        val year = StatsRange.of(StatsRangeKind.YEAR, today, firstRecord = null)

        assertThat(week.first).isEqualTo(LocalDate.of(2026, 12, 9))
        assertThat(week.dayCount).isEqualTo(7)
        assertThat(month.dayCount).isEqualTo(30)
        assertThat(year.dayCount).isEqualTo(365)
        assertThat(listOf(week, month, year).map { it.last }.toSet()).containsExactly(today)
    }

    @Test
    fun `all time starts at the first record, or today for a new user`() {
        val first = LocalDate.of(2024, 3, 1)

        assertThat(StatsRange.of(StatsRangeKind.ALL_TIME, today, first).first).isEqualTo(first)
        assertThat(StatsRange.of(StatsRangeKind.ALL_TIME, today, null).first).isEqualTo(today)
        // A record dated in the future (a clock change) does not invert the window.
        assertThat(StatsRange.of(StatsRangeKind.ALL_TIME, today, today.plusDays(3)).first).isEqualTo(today)
    }

    @Test
    fun `the default range is a month, and an unknown stored name falls back to it`() {
        assertThat(StatsRangeKind.DEFAULT).isEqualTo(StatsRangeKind.MONTH)
        assertThat(StatsRangeKind.fromName("FORTNIGHT")).isEqualTo(StatsRangeKind.MONTH)
        assertThat(StatsRangeKind.fromName("YEAR")).isEqualTo(StatsRangeKind.YEAR)
    }

    // --- Zakat --------------------------------------------------------------------------------

    private fun entry(
        due: Double,
        currency: String,
        paidOn: LocalDate? = null,
        calculatedOn: LocalDate = today.minusDays(2),
    ) = ZakatHistoryEntry(
        calculatedAt = calculatedOn.atStartOfDay(zone).toInstant().toEpochMilli(),
        totalAssets = 0.0,
        totalLiabilities = 0.0,
        netWorth = 0.0,
        zakatDue = due,
        nisabType = NisabType.DEFAULT,
        nisabValue = 0.0,
        isPaid = paidOn != null,
        paidAt = paidOn?.atStartOfDay(zone)?.plusHours(9)?.toInstant()?.toEpochMilli(),
        currency = currency,
    )

    private val month = StatsRange.of(StatsRangeKind.MONTH, today, null)

    @Test
    fun `paid zakat is grouped by currency and never added across currencies`() {
        val stats = ObserveActivitySummaryUseCase.zakatStats(
            history = listOf(
                entry(100.0, "USD", paidOn = today.minusDays(1)),
                entry(50.0, "USD", paidOn = today),
                entry(2500.0, "PKR", paidOn = today.minusDays(3)),
                entry(70.0, "EUR"),
            ),
            range = month,
            zone = zone,
            currentCurrency = "USD",
        ).inRange!!

        assertThat(stats.paidByCurrency).containsExactly("PKR", 2500.0, "USD", 150.0)
        assertThat(stats.calculations).isEqualTo(4)
        assertThat(stats.unpaid).isEqualTo(1)
    }

    @Test
    fun `a record from before currencies were stored is read in the current currency`() {
        val stats = ObserveActivitySummaryUseCase.zakatStats(
            listOf(entry(10.0, "", paidOn = today), entry(5.0, "GBP", paidOn = today)),
            month, zone, currentCurrency = "GBP",
        ).inRange!!

        assertThat(stats.paidByCurrency).containsExactly("GBP", 15.0)
    }

    @Test
    fun `zakat outside the window, or none at all, is told apart`() {
        val old = today.minusDays(200)

        assertThat(ObserveActivitySummaryUseCase.zakatStats(emptyList(), month, zone, "USD"))
            .isEqualTo(AreaStats<Nothing>(everUsed = false, inRange = null))
        assertThat(
            ObserveActivitySummaryUseCase.zakatStats(
                listOf(entry(10.0, "USD", paidOn = old, calculatedOn = old)), month, zone, "USD",
            )
        ).isEqualTo(AreaStats<Nothing>(everUsed = true, inRange = null))
    }

    // --- The page -----------------------------------------------------------------------------

    private fun repository(firstDay: MutableStateFlow<LocalDate?>): StatisticsRepository = mockk {
        every { observeFirstActivityDay() } returns firstDay
        every { observePrayer(any(), any(), any()) } returns flowOf(AreaStats(false, null))
        every { observeFasting(any(), any()) } returns flowOf(AreaStats(false, null))
        every { observeQuran(any(), any()) } returns flowOf(AreaStats(false, null))
        every { observeTasbih(any(), any()) } returns flowOf(AreaStats(false, null))
        every { observeSaved() } returns flowOf(AreaStats(false, null))
        every { observeLearning() } returns flowOf(AreaStats(false, null))
    }

    private val zakatRepository: ZakatRepository = mockk {
        every { getAllHistory() } returns flowOf(emptyList())
    }

    @Test
    fun `a new user's page is empty`() = runTest {
        val useCase = ObserveActivitySummaryUseCase(repository(MutableStateFlow(null)), zakatRepository, FakeZakatSettings())

        val summary = useCase(StatsRangeKind.MONTH, today, zone).first()

        assertThat(summary.isEmpty).isTrue()
        assertThat(summary.range.dayCount).isEqualTo(30)
    }

    @Test
    fun `all time is re-resolved when the first record moves`() = runTest {
        val firstDay = MutableStateFlow<LocalDate?>(null)
        val useCase = ObserveActivitySummaryUseCase(repository(firstDay), zakatRepository, FakeZakatSettings())
        val flow = useCase(StatsRangeKind.ALL_TIME, today, zone)

        assertThat(flow.first().range.first).isEqualTo(today)
        firstDay.value = LocalDate.of(2025, 1, 1)
        assertThat(flow.first().range.first).isEqualTo(LocalDate.of(2025, 1, 1))
        assertThat(flow.take(1).toList().single().range.kind).isEqualTo(StatsRangeKind.ALL_TIME)
    }
}
