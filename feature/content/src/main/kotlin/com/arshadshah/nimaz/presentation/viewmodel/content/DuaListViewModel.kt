package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.PerfMonitor
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.monitoring.traceFirstEmission
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Dua
import com.arshadshah.nimaz.domain.model.DuaCategory
import com.arshadshah.nimaz.domain.usecase.DuaUseCases
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * One list of duas: a category's (`Route.DuaCategory`, and the tablet detail pane of
 * `Route.DuaHome`) or an occasion's (`Route.DuaOccasion`).
 *
 * The list is asked for by event rather than read from `SavedStateHandle` because the same
 * screen also runs as a detail pane inside `Route.DuaHome`, whose entry carries no category id.
 * The event is idempotent, so the screen's `LaunchedEffect` re-firing when it re-enters
 * composition does not load the list again.
 */
@HiltViewModel
class DuaListViewModel @Inject constructor(
    private val duaUseCases: DuaUseCases,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(DuaListUiState())
    val state: StateFlow<DuaListUiState> = _state.asStateFlow()

    /** The list on screen. A Room flow never completes, so the previous one is cancelled. */
    private var request: DuaListEvent? = null
    private var job: Job? = null

    fun onEvent(event: DuaListEvent) {
        if (event == request && _state.value.error == null) return
        when (event) {
            is DuaListEvent.LoadCategory -> {
                telemetry.featureUsed(DOMAIN, "open_category")
                load(event, "load_category", category = { duaUseCases.getCategoryById(event.categoryId) }) {
                    duaUseCases.getDuasByCategory(event.categoryId)
                        .traceFirstEmission(telemetry, PerfMonitor.Traces.DUA_CHAPTER_LOAD)
                }
            }

            is DuaListEvent.LoadOccasion -> {
                telemetry.featureUsed(DOMAIN, "open_occasion")
                load(event, "load_occasion", category = { null }) {
                    duaUseCases.getDuasByOccasion(event.occasion)
                }
            }
        }
    }

    private fun load(
        event: DuaListEvent,
        type: String,
        category: suspend () -> DuaCategory?,
        duas: () -> Flow<List<Dua>>,
    ) {
        request = event
        _state.value = DuaListUiState()
        job?.cancel()
        job = launchSafely(
            telemetry,
            DOMAIN,
            type,
            onFailure = { throwable ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiError(
                            message = R.string.dua_category_load_failed,
                            details = throwable.message,
                        ),
                    )
                }
            }
        ) {
            val header = category()
            // A cancelled request still runs to its next suspension point; do not let it write.
            if (request != event) return@launchSafely
            _state.update { it.copy(category = header) }
            duas().collect { list -> _state.update { it.copy(duas = list, isLoading = false) } }
        }
    }

    private companion object {
        const val DOMAIN = AppAnalytics.Feature.DUA
    }
}
