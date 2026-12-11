package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.monitoring.launchBestEffort
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.model.QaidaAudioState
import com.arshadshah.nimaz.domain.model.QaidaLearningSettings
import com.arshadshah.nimaz.domain.repository.QaidaJourneyRepository
import com.arshadshah.nimaz.domain.repository.QaidaLessonAudioRepository
import com.arshadshah.nimaz.domain.repository.QaidaPlayback
import kotlinx.coroutines.Job
import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaCourseProgress
import com.arshadshah.nimaz.domain.model.QaidaLessonContent
import com.arshadshah.nimaz.domain.model.QaidaLetter
import com.arshadshah.nimaz.domain.usecase.QaidaUseCases
import com.arshadshah.nimaz.domain.usecase.QaidaCellRecord
import com.arshadshah.nimaz.domain.usecase.QaidaLessonReview
import com.arshadshah.nimaz.domain.model.QaidaProgressRules
import kotlinx.coroutines.flow.first
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The state holder behind the Qaida Reader UI (epic #171, sub-issue F of #177).
 *
 * It wires together the domain "learning loop" ([QaidaUseCases]), the tap-to-hear engine
 * ([QaidaPlayback]), the lesson recordings ([QaidaLessonAudioRepository]) and the on-device
 * journey ([QaidaJourneyRepository]) — all ports, bound in `ContentAudioModule`.
 *
 * Completed playback credits listening; "I read it" credits practice.
 * Playback is stopped on lesson change and on [onCleared].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QaidaReaderViewModel @Inject constructor(
    private val qaidaUseCases: QaidaUseCases,
    private val audioManager: QaidaPlayback,
    private val lessonAudio: QaidaLessonAudioRepository,
    private val journey: QaidaJourneyRepository,
    private val telemetry: Telemetry,
) : ViewModel() {

    val settings: StateFlow<QaidaLearningSettings> = journey.settings
    private val _download = MutableStateFlow(QaidaDownloadState())
    val download: StateFlow<QaidaDownloadState> = _download.asStateFlow()
    private var downloadJob: Job? = null
    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    private val _resumeCellId = MutableStateFlow<Int?>(null)

    /** The cell the open lesson was last left on, read once when the lesson is opened. */
    val resumeCellId: StateFlow<Int?> = _resumeCellId.asStateFlow()

    private val sharing = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS)

    private val _selectedLessonId = MutableStateFlow<Int?>(null)

    /** The lesson currently open in the reader, or null before one is chosen. */
    val selectedLessonId: StateFlow<Int?> = _selectedLessonId.asStateFlow()

    /**
     * Whole-course rollup: every lesson with its gated status and stars, overall
     * completion and the "continue where you left off" pointer.
     */
    val courseProgress: StateFlow<QaidaCourseProgress?> =
        qaidaUseCases.getCourseProgress()
            .catchAndReport<QaidaCourseProgress?>(telemetry, AppAnalytics.Feature.QAIDA, "course_progress") { emit(null) }
            .stateIn(viewModelScope, sharing, null)

    /** The 29-letter reference table shown alongside the lessons. */
    val letters: StateFlow<List<QaidaLetter>> =
        qaidaUseCases.getLetters()
            .catchAndReport(telemetry, AppAnalytics.Feature.QAIDA, "letters") { emit(emptyList()) }
            .stateIn(viewModelScope, sharing, emptyList())

    /** The selected lesson's full content: ordered lines, each with its cells. */
    val lessonContent: StateFlow<QaidaLessonContent?> =
        _selectedLessonId.flatMapLatest { id ->
            if (id == null) flowOf(null)
            else qaidaUseCases.getLessonContent(id).catchAndReport(telemetry, AppAnalytics.Feature.QAIDA, "lesson_content") { emit(null) }
        }.stateIn(viewModelScope, sharing, null)

    /**
     * Cell ids already heard in the open lesson, so the reader can mark done
     * tiles and a returning learner can see where they left off.
     */
    val completedCellIds: StateFlow<Set<Int>> =
        _selectedLessonId.flatMapLatest { id ->
            if (id == null) flowOf(emptySet())
            else qaidaUseCases.observeCompletedCells(id).catchAndReport(telemetry, AppAnalytics.Feature.QAIDA, "completed_cells") { emit(emptySet()) }
        }.stateIn(viewModelScope, sharing, emptySet())

    /**
     * The open lesson's progress towards its third star (read it again on a later day), or null
     * while it is not complete.
     */
    val lessonReview: StateFlow<QaidaLessonReview?> =
        _selectedLessonId.flatMapLatest { id ->
            if (id == null) flowOf(null)
            else qaidaUseCases.observeLessonReview(id).catchAndReport(telemetry, AppAnalytics.Feature.QAIDA, "lesson_review") { emit(null) }
        }.stateIn(viewModelScope, sharing, null)

    private val _celebration = MutableStateFlow<QaidaCelebration?>(null)

    /**
     * A star just earned at two (the lesson finished) or three (reviewed on a later day), for the
     * lesson-complete moment. Set by the read that earned it, cleared by
     * [QaidaReaderEvent.DismissCelebration]; never set by opening a lesson already finished.
     */
    val celebration: StateFlow<QaidaCelebration?> = _celebration.asStateFlow()

    /** Raw audio engine state (loading/playing flags + current key). */
    val audioState: StateFlow<QaidaAudioState> = audioManager.state

    /**
     * The [QaidaCell] currently sounding, resolved from the audio engine's
     * current key against the loaded lesson content, so the UI can highlight it.
     */
    val playingCell: StateFlow<QaidaCell?> =
        combine(audioManager.state, lessonContent) { audio, content ->
            val key = audio.currentKey ?: return@combine null
            content?.lines
                ?.firstNotNullOfOrNull { line -> line.cells.firstOrNull { it.audioKey == key } }
        }.catchAndReport(telemetry, AppAnalytics.Feature.QAIDA, "playing_cell") { emit(null) }
            .stateIn(viewModelScope, sharing, null)

    /**
     * The open lesson's cells, flattened, kept current by [observeLoadedCells].
     *
     * A snapshot rather than a read of [lessonContent] at the moment a clip ends: that flow is
     * `WhileSubscribed`, so it is cold whenever no screen is collecting it — and audio outlives
     * the screen. Crediting progress must not depend on something being on screen.
     */
    private var loadedCells: List<QaidaCell> = emptyList()

    init {
        audioManager.setSlow(settings.value.slowPlayback)
        observeLoadedCells()
        observeHeardCells()
    }

    private fun observeLoadedCells() {
        launchSafely(telemetry, AppAnalytics.Feature.QAIDA, "observe_loaded_cells") {
            lessonContent.collect { content ->
                loadedCells = content?.lines?.flatMap { it.cells }.orEmpty()
                if (content != null) prepareAudio(content)
            }
        }
    }

    fun onEvent(event: QaidaReaderEvent) {
        when (event) {
            is QaidaReaderEvent.SelectLesson -> {
                telemetry.featureUsed(AppAnalytics.Feature.QAIDA, "select_lesson")
                selectLesson(event.lessonId)
            }

            is QaidaReaderEvent.CellTapped -> {
                telemetry.featureUsed(AppAnalytics.Feature.QAIDA, "play_cell")
                onCellTapped(event.cell)
            }

            is QaidaReaderEvent.PlayLine -> {
                telemetry.featureUsed(AppAnalytics.Feature.QAIDA, "play_line")
                playLine(event.lineId)
            }

            is QaidaReaderEvent.PlayLetter -> {
                telemetry.featureUsed(AppAnalytics.Feature.QAIDA, "play_letter")
                playLetter(event.letter)
            }
            is QaidaReaderEvent.PractisedCell -> {
                if (event.cell.lessonId != _selectedLessonId.value) return
                launchSafely(telemetry, AppAnalytics.Feature.QAIDA, "practice_cell") {
                    journey.setResume(event.cell.lessonId, event.cell.id)
                    celebrate(qaidaUseCases.markCellHeard.markPractised(event.cell.lessonId, event.cell.id))
                }
            }
            is QaidaReaderEvent.OpenCell -> {
                audioManager.stop()
                event.cell?.let(::savePosition)
            }
            QaidaReaderEvent.MeasureCache -> measureCache()
            QaidaReaderEvent.DismissCelebration -> _celebration.value = null
            is QaidaReaderEvent.SetSlow -> updateSettings(settings.value.copy(slowPlayback = event.enabled))
            is QaidaReaderEvent.SetTransliteration -> updateSettings(settings.value.copy(showTransliteration = event.enabled))
            QaidaReaderEvent.RetryAudio -> lessonContent.value?.let { prepareAudio(it, refresh = true) }
            QaidaReaderEvent.StopAudio -> audioManager.stop()
            QaidaReaderEvent.ClearAudio -> {
                downloadJob?.cancel()
                audioManager.stop()
                launchSafely(
                    telemetry, AppAnalytics.Feature.QAIDA, "clear_audio",
                    onFailure = { measureCache() },
                ) {
                    lessonAudio.clear()
                    _download.value = QaidaDownloadState()
                    measureCache()
                }
            }
            QaidaReaderEvent.ResetJourney -> {
                telemetry.featureUsed(AppAnalytics.Feature.QAIDA, "reset_journey")
                resetJourney()
            }
        }
    }

    private fun updateSettings(value: QaidaLearningSettings) {
        journey.updateSettings(value)
        audioManager.setSlow(value.slowPlayback)
    }

    private fun savePosition(cell: QaidaCell) = journey.setResume(cell.lessonId, cell.id)

    private fun measureCache() {
        launchBestEffort(telemetry, AppAnalytics.Feature.QAIDA, "cache_size") {
            _cacheBytes.value = lessonAudio.sizeBytes()
        }
    }

    /** Open a lesson, stopping any audio still playing from the previous one. */
    private fun selectLesson(lessonId: Int) {
        if (_selectedLessonId.value == lessonId) return
        audioManager.stop()
        downloadJob?.cancel()
        _download.value = QaidaDownloadState()
        _celebration.value = null
        _resumeCellId.value = journey.resumeCell(lessonId)
        _selectedLessonId.value = lessonId
    }

    /**
     * Handle a token tap: play its clip and mark it heard (which advances the
     * lesson's progress and may unlock the next lesson, per sub-issue E).
     */
    private fun onCellTapped(cell: QaidaCell) {
        audioManager.play(cell.audioKey)
        savePosition(cell)
        // Only actual playback completion credits listening. A tap can fail or be cancelled.
    }

    /**
     * Play a whole line back-to-back. Each cell is credited as **its own clip finishes**, by
     * [observeHeardCells] — not here.
     *
     * This used to write all of the line's marks immediately and unconditionally, decoupled
     * from playback: `playSequence` is fire-and-forget and nothing observed it. So tapping
     * "play line" on an eight-cell line and immediately opening another lesson (which calls
     * `audioManager.stop()`) recorded **all eight cells as heard** — enough, under
     * `QaidaProgressRules`, to complete the line, award its stars and unlock the next lesson,
     * for content the learner heard half a second of. The gating the whole Qaida progression
     * rests on was bypassable with one tap.
     */
    private fun playLine(lineId: Int) {
        val line = lessonContent.value?.lines?.firstOrNull { it.line.id == lineId } ?: return
        if (line.cells.isEmpty()) return
        audioManager.playSequence(line.cells.map { it.audioKey })
    }

    /**
     * Credits a cell once its clip has actually played to the end.
     *
     * Driven by [QaidaPlayback.completions], which emits only on a natural end — never on
     * [QaidaPlayback.stop], a lesson change, or a tap that replaces what is playing.
     *
     * Keyed against the loaded lesson so a clip cannot credit a cell from a lesson the learner
     * has left; the same resolution [playingCell] does for highlighting.
     */
    private fun observeHeardCells() {
        launchSafely(telemetry, AppAnalytics.Feature.QAIDA, "observe_heard_cells") {
            audioManager.completions.collect { key ->
                val cell = loadedCells.firstOrNull { it.audioKey == key } ?: return@collect
                celebrate(qaidaUseCases.markCellHeard(cell.lessonId, cell.id))
            }
        }
    }

    /** Shows the lesson-complete moment when [record] earned the second or third star. */
    private suspend fun celebrate(record: QaidaCellRecord?) {
        if (record == null || !record.celebrate) return
        val lessons = qaidaUseCases.getLessons().first().sortedBy { it.displayOrder }
        val index = lessons.indexOfFirst { it.id == record.lessonId }
        _celebration.value = QaidaCelebration(
            lessonId = record.lessonId,
            stars = record.starsAfter,
            cellsRead = record.completedCells,
            nextLessonId = lessons.getOrNull(index + 1)?.takeIf { index >= 0 }?.id,
            reviewed = record.starsAfter >= QaidaProgressRules.MAX_STARS,
        )
    }

    /** Play a single letter's clip from the letter explorer (no progress change). */
    private fun playLetter(letter: QaidaLetter) {
        audioManager.play(letter.audioKey)
    }

    /**
     * Wipe all Qaida progress and start the journey over from Lesson 1. The
     * course rollup is reactive, so the home screen refreshes itself once the
     * rows are cleared. Stops any audio first.
     */
    private fun resetJourney() {
        audioManager.stop()
        _selectedLessonId.value = null
        launchSafely(telemetry, AppAnalytics.Feature.QAIDA, "reset_journey") {
            qaidaUseCases.resetProgress()
            journey.reset()
        }
    }

    private fun prepareAudio(content: QaidaLessonContent, refresh: Boolean = false) {
        downloadJob?.cancel()
        downloadJob = launchSafely(
            telemetry, AppAnalytics.Feature.QAIDA, "prepare_audio",
            // Never leave the download spinner up: a failure shows the retry state instead.
            onFailure = {
                _download.value = QaidaDownloadState(failed = true)
                measureCache()
            },
        ) {
            _download.value = QaidaDownloadState(loading = true)
            val ready = lessonAudio.prepare(content, refresh) { done, total ->
                _download.value = QaidaDownloadState(loading = true, completed = done, total = total)
            }
            _download.value = QaidaDownloadState(ready = ready)
            measureCache()
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.stop()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** The lesson-complete moment: what was earned and where to go next. */
data class QaidaCelebration(
    val lessonId: Int,
    val stars: Int,
    val cellsRead: Int,
    /** The lesson after this one, now open; null after the last lesson. */
    val nextLessonId: Int?,
    /** True for the third star (a review on a later day), false for finishing the lesson. */
    val reviewed: Boolean,
)

/** User-facing status contains no server details or raw exceptions. */
data class QaidaDownloadState(
    val loading: Boolean = false,
    val ready: Boolean = false,
    val failed: Boolean = false,
    val completed: Int = 0,
    val total: Int = 0,
)
