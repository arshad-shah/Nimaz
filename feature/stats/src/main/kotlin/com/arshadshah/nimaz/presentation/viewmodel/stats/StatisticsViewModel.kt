package com.arshadshah.nimaz.presentation.viewmodel.stats

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.ActivitySummary
import com.arshadshah.nimaz.domain.model.StatsArea
import com.arshadshah.nimaz.domain.model.StatsRangeKind
import com.arshadshah.nimaz.domain.usecase.StatisticsUseCases
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * The Statistics page: one window at a time, everything else assembled in
 * `ObserveActivitySummaryUseCase`.
 *
 * [StatisticsUiState.summary] is null only before the first figures arrive. Switching the range
 * keeps the previous figures on screen until the new ones land — every query is a local Room read,
 * so a skeleton between ranges would be a flash, not information.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatisticsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val useCases: StatisticsUseCases,
    private val telemetry: Telemetry,
    private val clock: Clock,
) : ViewModel() {

    /** The window the route asked for — the summary's, when a drill-down opened this one. */
    private val range = MutableStateFlow(StatsRangeKind.fromName(savedStateHandle.get<String>(RANGE_ARG)))
    private val attempt = MutableStateFlow(0)
    val uiState: StateFlow<StatisticsUiState> = combine(range, attempt) { kind, _ -> kind }
        .flatMapLatest { kind ->
            useCases.observeSummary(kind, LocalDate.now(clock), clock.zone)
                .map { summary -> StatisticsUiState(range = kind, summary = summary) }
                // A failure shows the error, never the previous range's figures under this
                // range's label: those would be wrong numbers with nothing saying so.
                .catchAndReport(telemetry, DOMAIN, "load") {
                    emit(StatisticsUiState(range = kind, error = UiError(R.string.stats_error)))
                }
        }
        .catchAndReport(telemetry, DOMAIN, "state")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StatisticsUiState(range = range.value))

    init {
        telemetry.featureUsed(DOMAIN, "open")
    }

    fun onEvent(event: StatisticsEvent) {
        when (event) {
            is StatisticsEvent.SetRange -> {
                if (event.range == range.value) return
                range.value = event.range
                telemetry.featureUsed(DOMAIN, "range_${event.range.name.lowercase()}")
            }
            is StatisticsEvent.AreaOpened ->
                telemetry.featureUsed(DOMAIN, "area_${event.area.name.lowercase()}")
            StatisticsEvent.Retry -> attempt.update { it + 1 }
        }
    }

    private companion object {
        const val DOMAIN = "statistics"

        /** `Route.Statistics.range`, as the navigation library puts it in the saved state. */
        const val RANGE_ARG = "range"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/**
 * @property summary null until the first figures arrive (the skeleton), or when loading failed
 *   with nothing to show (the error state).
 */
data class StatisticsUiState(
    val range: StatsRangeKind = StatsRangeKind.DEFAULT,
    val summary: ActivitySummary? = null,
    val error: UiError? = null,
) {
    val isLoading: Boolean get() = summary == null && error == null
}

sealed interface StatisticsEvent {
    data class SetRange(val range: StatsRangeKind) : StatisticsEvent

    /** Recorded only: the drill-down is navigation, owned by the graph. */
    data class AreaOpened(val area: StatsArea) : StatisticsEvent

    data object Retry : StatisticsEvent
}
