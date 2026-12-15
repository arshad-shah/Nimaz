package com.arshadshah.nimaz.presentation.viewmodel.quran

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.model.KhatamDetailSnapshot
import com.arshadshah.nimaz.domain.model.QuranTranslation
import com.arshadshah.nimaz.domain.repository.settings.QuranPreferences
import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.domain.usecase.KhatamUseCases
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * The Quran tab's home: the surah list, where the reader got to, the verse of the day, the
 * active khatam's card and the saved verses.
 *
 * Split out of `QuranViewModel` (#722), which was also the reader's ViewModel — so the Quran tab
 * carried the reader's page cache and audio machinery, and every reader push started this
 * screen's verse of the day and khatam card. Nothing here is the reader's, and the home
 * dispatches nothing back: it navigates, and the destinations it opens own their own state.
 */
@HiltViewModel
class QuranHomeViewModel @Inject constructor(
    private val quranUseCases: QuranUseCases,
    private val quranSettings: QuranPreferences,
    private val khatamUseCases: KhatamUseCases,
    private val telemetry: Telemetry,
    private val todayProvider: TodayProvider,
) : ViewModel() {

    private val _homeState = MutableStateFlow(QuranHomeUiState())
    val homeState: StateFlow<QuranHomeUiState> = _homeState.asStateFlow()

    private val _bookmarksState = MutableStateFlow(QuranBookmarksUiState())
    val bookmarksState: StateFlow<QuranBookmarksUiState> = _bookmarksState.asStateFlow()

    /** Finishes the active khatam once every verse in it is read; see [KhatamAutoCompleter]. */
    private val khatamCompleter = KhatamAutoCompleter(khatamUseCases)

    /**
     * Active khatam plus everything derived from it.
     *
     * MUST stay declared above `init`: property initialisers run in declaration order, so a
     * field declared below `init` is still null when `init` starts these collectors.
     *
     * `flatMapLatest`, not a nested `collect`: `collect` on a Room Flow never returns, so the
     * outer flow could never process a second emission and the card stayed pinned to the first
     * khatam until process death.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeKhatamStream: Flow<KhatamDetailSnapshot?> =
        khatamUseCases.observeActiveKhatam()
            .flatMapLatest { khatam ->
                if (khatam == null) flowOf(null)
                else khatamUseCases.observeKhatamDetail(khatam.id)
            }
            .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    init {
        loadSurahs()
        loadReadingProgress()
        loadBookmarks()
        observeMushafPagination()
        loadVerseOfTheDay()
        observeTranslationForVerseOfTheDay()
        observeActiveKhatam()
    }

    private fun loadSurahs() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "load_surahs") {
            val thematic = quranUseCases.hasThematicContent()
            _homeState.update { it.copy(hasThematicContent = thematic) }
        }
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "load_surahs") {
            // Collected directly. Wrapping it in `stateIn(…, emptyList())` first published the
            // seed — surahs = [], isLoading = false — before Room had produced a row, so the
            // list rendered its "nothing here" state for a frame on every cold open.
            quranUseCases.getSurahList()
                .collect { surahs ->
                    _homeState.update { state ->
                        state.copy(surahs = surahs, isLoading = false)
                    }
                }
        }
    }

    /**
     * Keeps the Page tab, its jump-to-page bound and khatam page progress on the active edition
     * (#270, #325) rather than on the Madani 604. See [mushafPaginationUpdates].
     */
    private fun observeMushafPagination() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "observe_mushaf_pagination") {
            mushafPaginationUpdates(quranSettings, quranUseCases).collect { (script, pagination) ->
                _homeState.update { it.copy(mushafScript = script, pagination = pagination) }
            }
        }
    }

    private fun loadVerseOfTheDay() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "load_verse_of_the_day") {
            // Read from where the preference is persisted, not off a state seeded with a
            // compiled-in default.
            val translatorId = quranSettings.quranTranslatorId.first()
            val epochDay = todayProvider.today().toEpochDay()
            val verse = quranUseCases.getVerseOfTheDay(epochDay, translatorId)
            _homeState.update {
                it.copy(
                    verseOfTheDay = verse,
                    verseOfTheDayLanguage = QuranTranslation.fromId(translatorId).language,
                )
            }
        }
    }

    /**
     * The verse of the day is a one-shot read of the translation preference, so a change to it
     * re-reads the verse. DataStore's first emission is hydration, not a change the user made,
     * and [loadVerseOfTheDay] has already covered it — hence the `drop(1)`.
     */
    private fun observeTranslationForVerseOfTheDay() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "observe_translation_for_verse") {
            quranSettings.quranTranslatorId
                .distinctUntilChanged()
                .drop(1)
                .collect { loadVerseOfTheDay() }
        }
    }

    private fun loadReadingProgress() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "load_reading_progress") {
            quranUseCases.getReadingProgress()
                .collect { progress ->
                    _homeState.update { it.copy(readingProgress = progress) }
                }
        }
    }

    private fun loadBookmarks() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "load_bookmarks") {
            quranUseCases.getBookmarks()
                .collect { bookmarks ->
                    _bookmarksState.update { it.copy(bookmarks = bookmarks, isLoading = false) }
                }
        }
    }

    private fun observeActiveKhatam() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "observe_active_khatam_for_home") {
            activeKhatamStream.collect { snapshot ->
                _homeState.update {
                    it.copy(
                        activeKhatam = snapshot?.khatam,
                        activeKhatamInsights = snapshot?.insights,
                        khatamReadAyahIds = snapshot?.readAyahIds ?: emptySet(),
                    )
                }
                khatamCompleter.onSnapshot(snapshot)
            }
        }
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "observe_active_khatam_for_home") {
            khatamUseCases.observeCompletedKhatams().collect { completed ->
                _homeState.update { it.copy(completedKhatamCount = completed.size) }
            }
        }
    }
}
