package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.usecase.HadithUseCases
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * One book's chapters — `Route.HadithBook`, and the tablet detail pane of `Route.HadithHome`,
 * which is why the book arrives as an idempotent event (docs/ARCHITECTURE.md §4.1).
 */
@HiltViewModel
class HadithChaptersViewModel @Inject constructor(
    private val hadithUseCases: HadithUseCases,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(HadithChaptersUiState())
    val state: StateFlow<HadithChaptersUiState> = _state.asStateFlow()

    private var loadedBookId: String? = null
    private var job: Job? = null

    fun onEvent(event: HadithChaptersEvent) = when (event) {
        is HadithChaptersEvent.LoadBook -> loadBook(event.bookId)
    }

    private fun loadBook(bookId: String) {
        if (bookId == loadedBookId && _state.value.error == null) return
        telemetry.featureUsed(DOMAIN, "open_book")
        loadedBookId = bookId
        _state.value = HadithChaptersUiState()
        job?.cancel()
        job = launchSafely(
            telemetry,
            DOMAIN,
            "load_book",
            onFailure = { throwable ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiError(
                            message = R.string.hadith_chapters_load_failed,
                            details = throwable.message,
                        ),
                    )
                }
            },
        ) {
            val book = hadithUseCases.getBookById(bookId)
            if (loadedBookId != bookId) return@launchSafely
            _state.update { it.copy(book = book) }
            hadithUseCases.getChaptersByBook(bookId).collect { chapters ->
                _state.update { it.copy(chapters = chapters, isLoading = false) }
            }
        }
    }

    private companion object {
        const val DOMAIN = AppAnalytics.Feature.HADITH
    }
}

