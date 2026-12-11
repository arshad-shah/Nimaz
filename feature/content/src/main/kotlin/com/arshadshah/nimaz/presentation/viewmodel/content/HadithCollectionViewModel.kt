package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchBestEffort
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

/** The six books, the hadith of the day and the bookmark count — `Route.HadithHome`. */
@HiltViewModel
class HadithCollectionViewModel @Inject constructor(
    private val hadithUseCases: HadithUseCases,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(HadithCollectionUiState())
    val state: StateFlow<HadithCollectionUiState> = _state.asStateFlow()

    private var booksJob: Job? = null

    init {
        loadBooks()
        loadHadithOfTheDay()
        observeBookmarkCount()
    }

    fun onEvent(event: HadithCollectionEvent) = when (event) {
        is HadithCollectionEvent.ToggleBookmark -> {
            telemetry.featureUsed(DOMAIN, "toggle_bookmark")
            toggleHadithBookmark(telemetry, hadithUseCases, event.hadith)
        }

        HadithCollectionEvent.Retry -> loadBooks()
    }

    private fun loadBooks() {
        _state.update { it.copy(isLoading = true, error = null) }
        booksJob?.cancel()
        booksJob = launchSafely(
            telemetry, DOMAIN, "load_all_books",
            onFailure = { throwable ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiError(
                            message = R.string.hadith_books_load_failed,
                            details = throwable.message,
                        ),
                    )
                }
            },
        ) {
            hadithUseCases.getAllBooks().collect { books ->
                _state.update { it.copy(books = books, isLoading = false) }
            }
        }
    }

    /**
     * Best-effort: the hadith of the day is one card on a screen whose real content is the book
     * list, so its failure is reported and dropped rather than replacing the whole screen.
     */
    private fun loadHadithOfTheDay() {
        launchBestEffort(telemetry, DOMAIN, "load_hadith_of_the_day") {
            val hadith = hadithUseCases.getHadithOfTheDay()
            _state.update { it.copy(hadithOfTheDay = hadith) }
        }
    }

    /** Best-effort, for the same reason: one stat tile is not worth the book list. */
    private fun observeBookmarkCount() {
        launchBestEffort(telemetry, DOMAIN, "load_bookmarks") {
            hadithUseCases.getAllBookmarks().collect { bookmarks ->
                _state.update { it.copy(bookmarkCount = bookmarks.size) }
            }
        }
    }

    private companion object {
        const val DOMAIN = AppAnalytics.Feature.HADITH
    }
}
