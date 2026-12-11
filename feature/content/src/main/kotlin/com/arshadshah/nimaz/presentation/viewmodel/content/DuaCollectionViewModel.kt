package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.DuaCategory
import com.arshadshah.nimaz.domain.repository.settings.DuaDisplaySettings
import com.arshadshah.nimaz.domain.usecase.DuaUseCases
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** The dua categories, in the order the reader chose — `Route.DuaHome`. */
@HiltViewModel
class DuaCollectionViewModel @Inject constructor(
    private val duaUseCases: DuaUseCases,
    private val duaSettings: DuaDisplaySettings,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(DuaCollectionUiState())
    val state: StateFlow<DuaCollectionUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun onEvent(event: DuaCollectionEvent) = when (event) {
        DuaCollectionEvent.ToggleCategoriesSort -> toggleCategoriesSort()
        DuaCollectionEvent.Retry -> load()
    }

    private fun load() {
        // Clearing the error matters: a retry that succeeded used to leave it set, and the
        // screen checks the error before the list, so the error stayed up over a loaded list.
        _state.update { it.copy(isLoading = true, error = null) }
        loadJob?.cancel()
        loadJob = launchSafely(
            telemetry,
            DOMAIN,
            "load_categories",
            onFailure = { throwable ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiError(
                            message = R.string.dua_collection_load_failed,
                            details = throwable.message,
                        ),
                    )
                }
            }
        ) {
            combine(
                duaUseCases.getAllCategories(),
                duaSettings.duaCategoriesSortAlphabetical,
            ) { categories, alphabetical ->
                DuaCollectionUiState(
                    categories = categories.sortedFor(alphabetical),
                    sortAlphabetical = alphabetical,
                    isLoading = false,
                )
            }.collect { _state.value = it }
        }
    }

    /**
     * `settingChanged`, not `featureUsed`: this writes a persisted preference, so it belongs on
     * the settings dashboard beside every other one, recording which way the sort landed.
     * Recorded after the write, because a failed write is not a setting change.
     */
    private fun toggleCategoriesSort() {
        val alphabetical = !_state.value.sortAlphabetical
        launchSafely(telemetry, DOMAIN, "toggle_category_sort") {
            duaSettings.setDuaCategoriesSortAlphabetical(alphabetical)
            telemetry.settingChanged(
                "dua_categories_sort",
                if (alphabetical) "alphabetical" else "curated",
            )
        }
    }

    private companion object {
        const val DOMAIN = AppAnalytics.Feature.DUA
    }
}

/** A–Z by lowercased English name, or the curated [DuaCategory.displayOrder]. */
internal fun List<DuaCategory>.sortedFor(alphabetical: Boolean): List<DuaCategory> =
    if (alphabetical) sortedBy { it.nameEnglish.lowercase() } else sortedBy { it.displayOrder }
