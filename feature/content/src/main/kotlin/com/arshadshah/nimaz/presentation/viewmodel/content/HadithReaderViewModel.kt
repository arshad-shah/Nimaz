package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.PerfMonitor
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchBestEffort
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.monitoring.traceFirstEmission
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Hadith
import com.arshadshah.nimaz.domain.repository.settings.HadithDisplaySettings
import com.arshadshah.nimaz.domain.usecase.HadithUseCases
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * The hadith reader: a pager over a chapter, or over every hadith of a grade.
 *
 * Serves `Route.HadithChapter`, `HadithReader`, `HadithByNumber`, `HadithByGrade` and the
 * `Route.HadithHome` tablet pane — so the [HadithReaderTarget] arrives as an idempotent event
 * rather than from `SavedStateHandle` (docs/ARCHITECTURE.md §4.1).
 */
@HiltViewModel
class HadithReaderViewModel @Inject constructor(
    private val hadithUseCases: HadithUseCases,
    private val hadithSettings: HadithDisplaySettings,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(HadithReaderUiState())
    val state: StateFlow<HadithReaderUiState> = _state.asStateFlow()

    private var target: HadithReaderTarget? = null
    private var readerJob: Job? = null

    /**
     * The hadith the reader is on, by id. `getHadithsByChapter` is a Room flow, and a content
     * refresh re-emits it; held by id rather than index, the reader stays on the same hadith
     * even when the refresh inserts or removes rows above it.
     */
    private var anchorHadithId: String? = null

    init {
        observeHadithSettings()
        observeBookmarks()
    }

    fun onEvent(event: HadithReaderEvent) {
        when (event) {
            is HadithReaderEvent.Open ->
                if (event.target != target || _state.value.error != null) open(event.target)

            is HadithReaderEvent.ToggleBookmark -> {
                telemetry.featureUsed(DOMAIN, "toggle_bookmark")
                toggleHadithBookmark(telemetry, hadithUseCases, event.hadith)
            }

            is HadithReaderEvent.PageSettled -> {
                val hadith = _state.value.hadiths.getOrNull(event.index) ?: return
                anchorHadithId = hadith.id
                _state.update { it.copy(currentHadithIndex = event.index) }
            }

            HadithReaderEvent.Retry -> target?.let(::open)
        }
    }

    private fun open(target: HadithReaderTarget) {
        this.target = target
        val (action, type) = when (target) {
            is HadithReaderTarget.Chapter -> "open_reader" to "load_chapter"
            is HadithReaderTarget.ById -> "open_hadith" to "load_hadith_by_id"
            is HadithReaderTarget.ByNumber -> "open_hadith" to "load_hadith_by_number"
            is HadithReaderTarget.ByGrade -> "filter_by_grade" to "filter_by_grade"
        }
        telemetry.featureUsed(DOMAIN, action)
        anchorHadithId = null
        _state.update {
            it.copy(book = null, chapter = null, hadiths = emptyList(), isLoading = true, error = null)
        }
        readerJob?.cancel()
        readerJob = launchSafely(
            telemetry, DOMAIN, type,
            onFailure = { throwable ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiError(message = R.string.hadith_load_failed, details = throwable.message),
                    )
                }
            },
        ) {
            val hadiths = resolve(target)
            if (hadiths == null) {
                // A hadith that is not in the collection is an answer, not a failure: nothing is
                // reported to telemetry, but the reader is told, in their own language.
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiError(message = R.string.hadith_not_found, kind = NimazErrorKind.NOT_FOUND),
                    )
                }
                return@launchSafely
            }
            hadiths.collect { list ->
                // On the first emission the anchor is the requested hadith (or none: the top);
                // on a later one it is wherever the reader already is.
                val index = anchorHadithId
                    ?.let { id -> list.indexOfFirst { it.id == id } }
                    ?.takeIf { it >= 0 }
                    ?: 0
                anchorHadithId = list.getOrNull(index)?.id
                _state.update { it.copy(hadiths = list, isLoading = false, currentHadithIndex = index) }
            }
        }
    }

    /**
     * The list [target] opens, with the chapter header and the anchor set, or null when the
     * hadith it names does not exist. One path for every way in, so the composite chapter key
     * (`bookId_chapterId`) and the anchor cannot drift between them.
     */
    private suspend fun resolve(target: HadithReaderTarget): Flow<List<Hadith>>? {
        val (chapterId, focus) = when (target) {
            is HadithReaderTarget.ByGrade -> return hadithUseCases.getHadithsByGrade(target.grade)
            is HadithReaderTarget.Chapter -> target.chapterId to null
            is HadithReaderTarget.ById -> hadithUseCases.getHadithById(target.hadithId)
                ?.let { it.chapterKey to it.id } ?: return null
            is HadithReaderTarget.ByNumber ->
                hadithUseCases.getHadithByNumber(target.bookId, target.hadithNumber)
                    ?.let { it.chapterKey to it.id } ?: return null
        }
        anchorHadithId = focus
        val chapter = hadithUseCases.getChapterById(chapterId)
        // The book names the reader; the chapter goes underneath it.
        val book = chapter?.bookId?.let { hadithUseCases.getBookById(it) }
        _state.update { it.copy(book = book, chapter = chapter) }
        return hadithUseCases.getHadithsByChapter(chapterId)
            .traceFirstEmission(telemetry, PerfMonitor.Traces.HADITH_CHAPTER_LOAD)
    }

    private fun observeBookmarks() {
        launchBestEffort(telemetry, DOMAIN, "load_bookmarks") {
            hadithUseCases.getAllBookmarks().collect { bookmarks ->
                _state.update { state -> state.copy(bookmarkedIds = bookmarks.mapTo(HashSet()) { it.hadithId }) }
            }
        }
    }

    /** Mirrors the persisted hadith reading preferences, as the Quran and dua readers do. */
    private fun observeHadithSettings() {
        launchBestEffort(telemetry, DOMAIN, "observe_hadith_settings") {
            combine(
                combine(
                    hadithSettings.hadithArabicFont,
                    hadithSettings.hadithArabicFontSize,
                    hadithSettings.hadithTranslationFontSize,
                    ::Triple,
                ),
                combine(
                    hadithSettings.hadithShowArabic,
                    hadithSettings.hadithShowTranslation,
                    hadithSettings.hadithShowGrade,
                    hadithSettings.hadithShowChain,
                ) { arabic, translation, grade, chain -> listOf(arabic, translation, grade, chain) },
                ::Pair,
            ).collect { (display, shown) ->
                _state.update {
                    it.copy(
                        arabicFontId = display.first,
                        arabicFontSize = display.second,
                        fontSize = display.third,
                        showArabic = shown[0],
                        showTranslation = shown[1],
                        showGrade = shown[2],
                        showChain = shown[3],
                    )
                }
            }
        }
    }

    private companion object {
        const val DOMAIN = AppAnalytics.Feature.HADITH
    }
}

/**
 * A bookmark toggle, from the collection's hadith of the day or the reader. Both cite the hadith
 * by its number **in the book**, because that is what `Route.HadithByNumber` resolves a bookmark
 * against — the reader used to send the number in the *chapter*, so its bookmarks reopened on a
 * different hadith. Best-effort: the hadith on screen is still readable if the star fails.
 */
internal fun ViewModel.toggleHadithBookmark(
    telemetry: Telemetry,
    hadithUseCases: HadithUseCases,
    hadith: Hadith,
) {
    launchBestEffort(telemetry, AppAnalytics.Feature.HADITH, "toggle_bookmark") {
        hadithUseCases.toggleBookmark(hadith.id, hadith.bookId, hadith.hadithNumberInBook)
    }
}
