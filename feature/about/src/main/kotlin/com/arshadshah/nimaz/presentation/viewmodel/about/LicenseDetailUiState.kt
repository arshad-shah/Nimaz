package com.arshadshah.nimaz.presentation.viewmodel.about

import com.arshadshah.nimaz.domain.model.OpenSourceLibrary
import com.arshadshah.nimaz.presentation.viewmodel.UiError

data class LicenseDetailUiState(
    val library: OpenSourceLibrary? = null,
    val isLoading: Boolean = true,
    val error: UiError? = null,
)
