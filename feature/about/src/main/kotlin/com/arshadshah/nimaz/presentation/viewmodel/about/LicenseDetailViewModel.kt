package com.arshadshah.nimaz.presentation.viewmodel.about

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.usecase.licenses.LicensesUseCases
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * One library's licence — the `Route.LicenseDetail` back-stack entry.
 *
 * Reads its coordinate from the route (type-safe navigation stores each argument under its
 * property name) and loads once, in `init`. Read-only, so no event: there is nothing to retry —
 * a library missing from the bundled list will be missing next time too.
 */
@HiltViewModel
class LicenseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val useCases: LicensesUseCases,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(LicenseDetailUiState())
    val state: StateFlow<LicenseDetailUiState> = _state.asStateFlow()

    init {
        val coordinate = savedStateHandle.get<String>(ARG_COORDINATE).orEmpty()
        launchSafely(
            telemetry, LicensesViewModel.DOMAIN, "load_library",
            onFailure = { throwable ->
                _state.value = LicenseDetailUiState(
                    isLoading = false,
                    error = UiError(
                        message = R.string.licenses_load_failed,
                        kind = NimazErrorKind.GENERIC,
                        details = throwable.message,
                    ),
                )
            },
        ) {
            val library = useCases.getLibrary(coordinate)
            // A missing coordinate is a real answer, not a thrown failure: nothing went wrong,
            // the library simply is not there. Reported to the reader, not to telemetry.
            _state.value = LicenseDetailUiState(
                library = library,
                isLoading = false,
                error = if (library == null) NOT_FOUND else null,
            )
        }
    }

    internal companion object {
        /** `Route.LicenseDetail.coordinate` — the key type-safe navigation stores it under. */
        const val ARG_COORDINATE = "coordinate"

        private val NOT_FOUND = UiError(
            message = R.string.license_detail_library_not_found,
            kind = NimazErrorKind.NOT_FOUND,
        )
    }
}
