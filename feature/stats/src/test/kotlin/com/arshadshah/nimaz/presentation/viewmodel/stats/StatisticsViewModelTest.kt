package com.arshadshah.nimaz.presentation.viewmodel.stats

import androidx.lifecycle.SavedStateHandle
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.monitoring.TelemetryCall
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.ActivitySummary
import com.arshadshah.nimaz.domain.model.StatsArea
import com.arshadshah.nimaz.domain.model.StatsRangeKind
import com.arshadshah.nimaz.domain.usecase.ObserveActivitySummaryUseCase
import com.arshadshah.nimaz.domain.usecase.StatisticsUseCases
import com.arshadshah.nimaz.presentation.screens.stats.StatsFixtures
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModelTest {

    private val telemetry = RecordingTelemetry()
    private val clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC)
    private val observe: ObserveActivitySummaryUseCase = mockk()

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(range: String? = null) = StatisticsViewModel(
        savedStateHandle = SavedStateHandle(mapOf("range" to range)),
        useCases = StatisticsUseCases(observeSummary = observe, observePrayerDays = mockk()),
        telemetry = telemetry,
        clock = clock,
    )

    private fun stub(kind: StatsRangeKind, flow: Flow<ActivitySummary>) {
        every { observe(kind, StatsFixtures.today, ZoneOffset.UTC) } returns flow
    }

    @Test
    fun `it opens on a month, loading until the figures arrive`() = runTest(dispatcher) {
        val source = MutableSharedFlow<ActivitySummary>()
        stub(StatsRangeKind.MONTH, source)
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        assertThat(vm.uiState.value.isLoading).isTrue()
        assertThat(vm.uiState.value.range).isEqualTo(StatsRangeKind.MONTH)
        source.emit(StatsFixtures.full())
        assertThat(vm.uiState.value.summary).isEqualTo(StatsFixtures.full())
        assertThat(vm.uiState.value.isLoading).isFalse()
    }

    @Test
    fun `a drill-down opens on the range the summary was showing`() = runTest(dispatcher) {
        stub(StatsRangeKind.YEAR, flowOf(StatsFixtures.full(StatsRangeKind.YEAR)))
        val vm = viewModel(range = "YEAR")
        backgroundScope.launch { vm.uiState.collect {} }

        assertThat(vm.uiState.value.range).isEqualTo(StatsRangeKind.YEAR)
        assertThat(vm.uiState.value.summary?.range?.kind).isEqualTo(StatsRangeKind.YEAR)
    }

    @Test
    fun `changing the range reloads for it and records the choice`() = runTest(dispatcher) {
        stub(StatsRangeKind.MONTH, flowOf(StatsFixtures.full()))
        stub(StatsRangeKind.WEEK, flowOf(StatsFixtures.full(StatsRangeKind.WEEK)))
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        vm.onEvent(StatisticsEvent.SetRange(StatsRangeKind.WEEK))
        vm.onEvent(StatisticsEvent.SetRange(StatsRangeKind.WEEK))

        assertThat(vm.uiState.value.summary?.range?.kind).isEqualTo(StatsRangeKind.WEEK)
        assertThat(telemetry.featureUsages)
            .containsExactly(
                TelemetryCall.FeatureUsed("statistics", "open"),
                TelemetryCall.FeatureUsed("statistics", "range_week"),
            ).inOrder()
    }

    @Test
    fun `opening an area is recorded by name, never with a figure`() = runTest(dispatcher) {
        stub(StatsRangeKind.MONTH, flowOf(StatsFixtures.full()))
        val vm = viewModel()

        vm.onEvent(StatisticsEvent.AreaOpened(StatsArea.FASTING))

        assertThat(telemetry.featureUsages.last()).isEqualTo(TelemetryCall.FeatureUsed("statistics", "area_fasting"))
    }

    @Test
    fun `a failed load shows the error, and retry loads again`() = runTest(dispatcher) {
        var calls = 0
        every { observe(StatsRangeKind.MONTH, any(), any()) } answers {
            calls++
            if (calls == 1) flow { throw IllegalStateException("disk") } else flowOf(StatsFixtures.full())
        }
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        assertThat(vm.uiState.value.error?.message).isEqualTo(R.string.stats_error)
        assertThat(vm.uiState.value.summary).isNull()
        assertThat(telemetry.exceptions).isNotEmpty()

        vm.onEvent(StatisticsEvent.Retry)

        assertThat(vm.uiState.value.error).isNull()
        assertThat(vm.uiState.value.summary).isEqualTo(StatsFixtures.full())
    }

    @Test
    fun `a failed reload never leaves the last range's figures under the new range`() = runTest(dispatcher) {
        stub(StatsRangeKind.MONTH, flowOf(StatsFixtures.full()))
        stub(StatsRangeKind.YEAR, flow { throw IllegalStateException("disk") })
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        vm.onEvent(StatisticsEvent.SetRange(StatsRangeKind.YEAR))

        assertThat(vm.uiState.value.range).isEqualTo(StatsRangeKind.YEAR)
        assertThat(vm.uiState.value.summary).isNull()
        assertThat(vm.uiState.value.error).isNotNull()
        verify { observe(StatsRangeKind.YEAR, any(), any()) }
    }
}
