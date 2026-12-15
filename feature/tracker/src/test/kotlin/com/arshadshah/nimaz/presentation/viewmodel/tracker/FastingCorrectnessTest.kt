package com.arshadshah.nimaz.presentation.viewmodel.tracker

import com.arshadshah.nimaz.core.common.toUtcMidnightMillis
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.model.ExemptionReason
import com.arshadshah.nimaz.domain.model.FastRecord
import com.arshadshah.nimaz.domain.model.FastStatus
import com.arshadshah.nimaz.domain.model.FastType
import com.arshadshah.nimaz.domain.model.FastingStats
import com.arshadshah.nimaz.domain.model.MakeupFast
import com.arshadshah.nimaz.domain.model.MakeupFastReason
import com.arshadshah.nimaz.domain.repository.FakeHijriSettings
import com.arshadshah.nimaz.domain.repository.FakeZakatSettings
import com.arshadshah.nimaz.domain.repository.FastingRepository
import com.arshadshah.nimaz.domain.repository.settings.ZakatSettings
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import com.arshadshah.nimaz.domain.usecase.FakePrayerTimetableRepository
import com.arshadshah.nimaz.domain.usecase.buildFastingUseCases
import com.arshadshah.nimaz.domain.usecase.buildPrayerUseCases
import com.arshadshah.nimaz.domain.usecase.fasting.CountUnloggedRamadanDaysUseCase
import com.arshadshah.nimaz.domain.usecase.fasting.GetDaysUntilAyyamAlBeedUseCase
import com.arshadshah.nimaz.domain.usecase.fasting.GetRamadanCountdownUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Fasting-tracker defects the 2026-12 audit found, each pinned by the scenario that exposed it:
 * a qada that outlived the "not fasted" that created it, a Ramadan that ignored the user's Hijri
 * offset, reads that finished out of order, collectors that piled up, and English stored as a
 * make-up reason.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FastingCorrectnessTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: FastingRepository
    private val prayers = FakePrayerTimetableRepository()

    /** A Ramadan comfortably in the future, so "today" never falls inside it by accident. */
    private val ramadanYear = HijriDateCalculator.toHijri(LocalDate.now()).year + 1
    private val tabularFirst: LocalDate = HijriDateCalculator.getFirstDayOfRamadan(ramadanYear)
    private val ramadanDay: LocalDate = tabularFirst.plusDays(9)
    /**
     * "Today" for most tests: two months **after** that Ramadan, so outside it, and late enough
     * that every day of it can be logged — the ViewModel refuses to write a day that has not
     * happened yet.
     */
    private val outsideToday: LocalDate = tabularFirst.plusMonths(2)

    private fun record(date: LocalDate, status: FastStatus, type: FastType = FastType.RAMADAN) =
        FastRecord(
            id = 1L,
            date = date.toUtcMidnightMillis(),
            hijriDate = null,
            hijriMonth = 9,
            hijriYear = ramadanYear,
            fastType = type,
            status = status,
            exemptionReason = null,
            suhoorTime = null,
            iftarTime = null,
            note = null,
            createdAt = 0L,
            updatedAt = 0L,
        )

    private fun stats(total: Int) = FastingStats(
        totalFasted = total, ramadanFasted = 0, voluntaryFasted = 0,
        pendingMakeupCount = 0, totalFidyaPaid = 0.0,
        currentStreak = 0, startDate = 0, endDate = 0,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk(relaxed = true)
        coEvery { repository.getFastRecordForDate(any()) } returns null
        every { repository.getFastRecordsInRange(any(), any()) } returns flowOf(emptyList())
        every { repository.getPendingMakeupFasts() } returns flowOf(emptyList())
        every { repository.getAllMakeupFasts() } returns flowOf(emptyList())
        coEvery { repository.getFastingStats(any(), any()) } returns stats(0)
        coEvery { repository.getRamadanFastedCount() } returns 0
        coEvery { repository.getVoluntaryFastCount() } returns 0
        coEvery { repository.getTotalFidyaPaid() } returns 0.0
        coEvery { repository.getMakeupFastCountForDate(any()) } returns 0
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        today: LocalDate = outsideToday,
        offset: Int = 0,
        zakat: ZakatSettings = FakeZakatSettings(),
    ): FastingViewModel {
        val provider = FakeTodayProvider(today)
        return FastingViewModel(
            buildFastingUseCases(repository),
            buildPrayerUseCases(prayers),
            provider,
            GetDaysUntilAyyamAlBeedUseCase(provider),
            GetRamadanCountdownUseCase(provider),
            CountUnloggedRamadanDaysUseCase(provider),
            FakeHijriSettings(offset),
            zakat,
            RecordingTelemetry(),
        )
    }

    // ── 1. The qada follows the day ─────────────────────────────────────

    @Test
    fun `a missed Ramadan day corrected to fasted withdraws the make-up fast it created`() = runTest {
        val epoch = ramadanDay.toUtcMidnightMillis()
        val vm = viewModel()
        advanceUntilIdle()

        vm.onEvent(FastingEvent.SetFastStatus(ramadanDay, FastStatus.NOT_FASTED))
        advanceUntilIdle()
        coVerify(exactly = 1) { repository.insertMakeupFast(any()) }
        coVerify(exactly = 0) { repository.deletePendingMakeupFastForDate(any()) }

        // The day now reads "not fasted"; the user corrects it.
        coEvery { repository.getFastRecordForDate(epoch) } returns
            record(ramadanDay, FastStatus.NOT_FASTED)
        coEvery { repository.getMakeupFastCountForDate(epoch) } returns 1

        vm.onEvent(FastingEvent.SetFastStatus(ramadanDay, FastStatus.FASTED))
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.deletePendingMakeupFastForDate(epoch) }
        coVerify(exactly = 1) { repository.insertMakeupFast(any()) }
    }

    @Test
    fun `clearing a missed Ramadan day withdraws its make-up fast too`() = runTest {
        val epoch = ramadanDay.toUtcMidnightMillis()
        coEvery { repository.getFastRecordForDate(epoch) } returns
            record(ramadanDay, FastStatus.EXEMPTED)

        val vm = viewModel()
        advanceUntilIdle()
        // Re-selecting the day's own status is tap-to-clear.
        vm.onEvent(FastingEvent.SetFastStatus(ramadanDay, FastStatus.EXEMPTED))
        advanceUntilIdle()

        coVerify { repository.deleteFastRecordByDate(epoch) }
        coVerify { repository.deletePendingMakeupFastForDate(epoch) }
    }

    @Test
    fun `a day that stays owed keeps its make-up fast`() = runTest {
        val epoch = ramadanDay.toUtcMidnightMillis()
        coEvery { repository.getFastRecordForDate(epoch) } returns
            record(ramadanDay, FastStatus.NOT_FASTED)

        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(FastingEvent.SaveExemption(ramadanDay, ExemptionReason.ILLNESS))
        advanceUntilIdle()

        coVerify(exactly = 0) { repository.deletePendingMakeupFastForDate(any()) }
    }

    // ── 2. The user's Hijri offset decides Ramadan ──────────────────────

    @Test
    fun `with offset +1 the eve of tabular Ramadan is day one`() = runTest {
        val vm = viewModel(today = tabularFirst.minusDays(1), offset = 1)
        advanceUntilIdle()

        assertThat(vm.ramadanState.value.isRamadan).isTrue()
        assertThat(vm.ramadanState.value.currentDay).isEqualTo(1)
    }

    @Test
    fun `with offset -1 the tabular first day is still Sha'ban`() = runTest {
        val vm = viewModel(today = tabularFirst, offset = -1)
        advanceUntilIdle()

        assertThat(vm.ramadanState.value.isRamadan).isFalse()
    }

    @Test
    fun `with offset +1 a missed fast on the eve of tabular Ramadan is a Ramadan debt`() = runTest {
        val eve = tabularFirst.minusDays(1)
        val written = slot<FastRecord>()

        val vm = viewModel(offset = 1)
        advanceUntilIdle()
        vm.onEvent(FastingEvent.SetFastStatus(eve, FastStatus.NOT_FASTED))
        advanceUntilIdle()

        coVerify { repository.insertFastRecord(capture(written)) }
        assertThat(written.captured.fastType).isEqualTo(FastType.RAMADAN)
        assertThat(written.captured.hijriMonth).isEqualTo(9)
        coVerify(exactly = 1) { repository.insertMakeupFast(any()) }
    }

    @Test
    fun `with offset -1 the tabular first day is a voluntary fast and owes nothing`() = runTest {
        val written = slot<FastRecord>()

        val vm = viewModel(offset = -1)
        advanceUntilIdle()
        vm.onEvent(FastingEvent.SetFastStatus(tabularFirst, FastStatus.NOT_FASTED))
        advanceUntilIdle()

        coVerify { repository.insertFastRecord(capture(written)) }
        assertThat(written.captured.fastType).isEqualTo(FastType.VOLUNTARY)
        coVerify(exactly = 0) { repository.insertMakeupFast(any()) }
    }

    // ── 7. One currency collector, however often the list reloads ───────

    @Test
    fun `reloading make-up fasts does not stack currency collectors`() = runTest {
        val currency = MutableStateFlow("USD")
        val zakat = mockk<ZakatSettings>(relaxed = true)
        every { zakat.zakatCurrency } returns currency

        val vm = viewModel(zakat = zakat)
        advanceUntilIdle()
        repeat(5) { vm.onEvent(FastingEvent.LoadMakeupFasts) }
        advanceUntilIdle()

        assertThat(currency.subscriptionCount.value).isEqualTo(1)
    }

    // ── 8. Latest selection wins ────────────────────────────────────────

    @Test
    fun `a slow read for an earlier day cannot overwrite the day selected after it`() = runTest {
        val monday = LocalDate.of(2025, 6, 9)
        val tuesday = monday.plusDays(1)
        coEvery { repository.getFastRecordForDate(monday.toUtcMidnightMillis()) } coAnswers {
            delay(5_000)
            record(monday, FastStatus.FASTED, FastType.VOLUNTARY)
        }
        coEvery { repository.getFastRecordForDate(tuesday.toUtcMidnightMillis()) } returns null

        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(FastingEvent.SelectDate(monday))
        vm.onEvent(FastingEvent.SelectDate(tuesday))
        advanceUntilIdle()

        val state = vm.trackerState.value
        assertThat(state.selectedDate).isEqualTo(tuesday)
        assertThat(state.selectedRecord).isNull()
    }

    @Test
    fun `a slow stats read for an abandoned period cannot overwrite the current one`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        // ALL_TIME is the slow one; THIS_MONTH answers at once.
        coEvery { repository.getFastingStats(any(), any()) } coAnswers {
            if (vm.statsState.value.period == FastingStatsPeriod.ALL_TIME) {
                delay(5_000)
                stats(999)
            } else {
                stats(3)
            }
        }
        vm.onEvent(FastingEvent.SetStatsPeriod(FastingStatsPeriod.ALL_TIME))
        dispatcher.scheduler.runCurrent()
        vm.onEvent(FastingEvent.SetStatsPeriod(FastingStatsPeriod.THIS_MONTH))
        advanceUntilIdle()

        assertThat(vm.statsState.value.period).isEqualTo(FastingStatsPeriod.THIS_MONTH)
        assertThat(vm.statsState.value.stats?.totalFasted).isEqualTo(3)
    }

    // ── 10. The reason is a key, not English ────────────────────────────

    @Test
    fun `a missed Ramadan fast is filed under a key rather than English text`() = runTest {
        val makeup = slot<MakeupFast>()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(FastingEvent.SetFastStatus(ramadanDay, FastStatus.NOT_FASTED))
        advanceUntilIdle()

        coVerify { repository.insertMakeupFast(capture(makeup)) }
        assertThat(makeup.captured.reason).isEqualTo(MakeupFastReason.MISSED_RAMADAN_KEY)
    }

    @Test
    fun `an exempt Ramadan fast is filed under the exemption's key`() = runTest {
        val makeup = slot<MakeupFast>()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(FastingEvent.SaveExemption(ramadanDay, ExemptionReason.TRAVEL))
        advanceUntilIdle()

        coVerify { repository.insertMakeupFast(capture(makeup)) }
        assertThat(makeup.captured.reason).isEqualTo("travel")
        assertThat(MakeupFastReason.parse(makeup.captured.reason))
            .isEqualTo(MakeupFastReason.Exempt(ExemptionReason.TRAVEL))
    }
}
