package com.arshadshah.nimaz.presentation.viewmodel.content

import app.cash.turbine.test
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.QaidaAudioState
import com.arshadshah.nimaz.domain.model.QaidaLearningSettings
import com.arshadshah.nimaz.domain.repository.QaidaJourneyRepository
import com.arshadshah.nimaz.domain.repository.QaidaLessonAudioRepository
import com.arshadshah.nimaz.domain.repository.QaidaPlayback
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.domain.model.QaidaCourseProgress
import com.arshadshah.nimaz.domain.model.QaidaLessonState
import com.arshadshah.nimaz.domain.usecase.GetCourseProgressUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaCellUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLessonContentUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLessonsUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLettersUseCase
import com.arshadshah.nimaz.domain.usecase.MarkCellHeardUseCase
import com.arshadshah.nimaz.domain.usecase.ObserveCompletedCellsUseCase
import com.arshadshah.nimaz.domain.usecase.QaidaUseCases
import com.arshadshah.nimaz.domain.usecase.ResetQaidaProgressUseCase
import com.arshadshah.nimaz.presentation.screens.qaida.qaidaCell
import com.arshadshah.nimaz.presentation.screens.qaida.qaidaLesson
import com.arshadshah.nimaz.presentation.screens.qaida.qaidaLessonContent
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The reader's journey and lesson-audio wiring: resume positions, learning settings, the
 * per-lesson audio download and the events that drive them.
 *
 * The three engines are ports (`QaidaPlayback`, `QaidaLessonAudioRepository`,
 * `QaidaJourneyRepository`), mocked here. They used to be concrete classes, two of them
 * nullable so a test could leave them out — which gave the ViewModel a second code path.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QaidaReaderJourneyTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var getLessonContent: GetQaidaLessonContentUseCase
    private lateinit var getCourseProgress: GetCourseProgressUseCase
    private lateinit var markCellHeard: MarkCellHeardUseCase
    private lateinit var resetProgress: ResetQaidaProgressUseCase
    private lateinit var useCases: QaidaUseCases
    private lateinit var audioManager: QaidaPlayback
    private lateinit var completions: MutableSharedFlow<String>
    private lateinit var journey: QaidaJourneyRepository
    private lateinit var journeySettings: MutableStateFlow<QaidaLearningSettings>
    private lateinit var lessonAudio: QaidaLessonAudioRepository
    private lateinit var withStoresVm: QaidaReaderViewModel

    private val content = qaidaLessonContent(lessonId = 1)
    private val alif = content.lines.first().cells[0]

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        getLessonContent = mockk()
        getCourseProgress = mockk()
        markCellHeard = mockk(relaxed = true)
        resetProgress = mockk(relaxed = true)
        useCases = QaidaUseCases(
            getLessons = mockk<GetQaidaLessonsUseCase>(relaxed = true),
            getLessonContent = getLessonContent,
            getLetters = mockk<GetQaidaLettersUseCase> { every { this@mockk.invoke() } returns flowOf(emptyList()) },
            getCell = mockk<GetQaidaCellUseCase>(relaxed = true),
            markCellHeard = markCellHeard,
            getCourseProgress = getCourseProgress,
            resetProgress = resetProgress,
            observeCompletedCells = mockk<ObserveCompletedCellsUseCase>(relaxed = true),
            observeLessonReview = mockk<com.arshadshah.nimaz.domain.usecase.ObserveLessonReviewUseCase>(relaxed = true),
        )
        every { getLessonContent.invoke(1) } returns flowOf(content)
        every { getLessonContent.invoke(2) } returns flowOf(qaidaLessonContent(lessonId = 2))
        every { getCourseProgress.invoke() } returns flowOf(course(nextLessonId = 1))

        audioManager = mockk(relaxed = true)
        completions = MutableSharedFlow(extraBufferCapacity = 8)
        every { audioManager.state } returns MutableStateFlow(QaidaAudioState())
        every { audioManager.completions } returns completions

        journeySettings = MutableStateFlow(QaidaLearningSettings(showTransliteration = true, slowPlayback = true))
        journey = mockk(relaxed = true)
        every { journey.settings } returns journeySettings
        every { journey.updateSettings(any()) } answers { journeySettings.value = firstArg() }

        lessonAudio = mockk(relaxed = true)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun withStores() =
        QaidaReaderViewModel(useCases, audioManager, lessonAudio, journey, RecordingTelemetry())

    /** Opens lesson 1 and keeps [QaidaReaderViewModel.lessonContent] hot, as the screen does. */
    private fun TestScope.openLessonOne(vm: QaidaReaderViewModel) {
        backgroundScope.launch { vm.lessonContent.collect {} }
        vm.onEvent(QaidaReaderEvent.SelectLesson(1))
        advanceUntilIdle()
    }

    // ── Learning settings ────────────────────────────────────────────────────

    @Test
    fun `settings come from the journey store and the saved slow speed reaches the player at start`() = runTest {
        val vm = withStores()

        assertThat(vm.settings.value).isEqualTo(QaidaLearningSettings(showTransliteration = true, slowPlayback = true))
        verify { audioManager.setSlow(true) }
    }

    @Test
    fun `slow and transliteration toggles are saved to the journey and slow reaches the player`() = runTest {
        val vm = withStores()

        vm.onEvent(QaidaReaderEvent.SetSlow(false))
        vm.onEvent(QaidaReaderEvent.SetTransliteration(false))

        verify { journey.updateSettings(QaidaLearningSettings(showTransliteration = true, slowPlayback = false)) }
        verify { journey.updateSettings(QaidaLearningSettings(showTransliteration = false, slowPlayback = false)) }
        verify { audioManager.setSlow(false) }
        assertThat(vm.settings.value).isEqualTo(QaidaLearningSettings(showTransliteration = false, slowPlayback = false))
    }

    // ── Where the learner is ─────────────────────────────────────────────────

    @Test
    fun `opening a lesson reads where it was left off from the journey`() = runTest {
        every { journey.resumeCell(1) } returns 2
        val vm = withStores()

        vm.onEvent(QaidaReaderEvent.SelectLesson(1))

        assertThat(vm.resumeCellId.value).isEqualTo(2)
    }

    @Test
    fun `moving the cell sheet stops the audio and keeps the place, and closing it keeps it`() =
        runTest {
            val vm = withStores()

            vm.onEvent(QaidaReaderEvent.OpenCell(alif))
            vm.onEvent(QaidaReaderEvent.OpenCell(null))

            verify(exactly = 2) { audioManager.stop() }
            verify(exactly = 1) { journey.setResume(1, alif.id) }
        }

    @Test
    fun `the settings sheet measures the recordings cache`() = runTest {
        coEvery { lessonAudio.sizeBytes() } returns 512L
        val vm = withStores()

        vm.onEvent(QaidaReaderEvent.MeasureCache)
        advanceUntilIdle()

        assertThat(vm.cacheBytes.value).isEqualTo(512L)
    }

    @Test
    fun `tapping a cell saves it as the lesson's resume position`() = runTest {
        val vm = withStores()

        vm.onEvent(QaidaReaderEvent.CellTapped(alif))

        verify { audioManager.play(alif.audioKey) }
        verify { journey.setResume(1, alif.id) }
    }

    @Test
    fun `a clip that plays to the end credits the cell it played`() = runTest {
        val vm = withStores()
        openLessonOne(vm)

        completions.emit(alif.audioKey)
        advanceUntilIdle()

        coVerify { markCellHeard.invoke(1, alif.id, any()) }
    }

    @Test
    fun `reading a cell in the open lesson saves it as the resume position and credits practice`() = runTest {
        val vm = withStores()
        openLessonOne(vm)

        vm.onEvent(QaidaReaderEvent.PractisedCell(alif))
        advanceUntilIdle()

        verify { journey.setResume(1, alif.id) }
        coVerify { markCellHeard.markPractised(1, alif.id, any()) }
    }

    @Test
    fun `practice reported for a lesson that is no longer open is ignored`() = runTest {
        val vm = withStores()
        openLessonOne(vm)
        val elsewhere = qaidaCell(id = 9, lessonId = 2)

        vm.onEvent(QaidaReaderEvent.PractisedCell(elsewhere))
        advanceUntilIdle()

        verify(exactly = 0) { journey.setResume(2, any()) }
        coVerify(exactly = 0) { markCellHeard.markPractised(any(), any(), any()) }
    }

    @Test
    fun `resetting the journey clears progress and resume positions`() = runTest {
        val vm = withStores()
        openLessonOne(vm)

        vm.onEvent(QaidaReaderEvent.ResetJourney)
        advanceUntilIdle()

        assertThat(vm.selectedLessonId.value).isNull()
        coVerify { resetProgress.invoke() }
        verify { journey.reset() }
    }

    // ── Playback controls ────────────────────────────────────────────────────

    @Test
    fun `stop audio stops the player`() = runTest {
        val vm = withStores()

        vm.onEvent(QaidaReaderEvent.StopAudio)

        verify { audioManager.stop() }
    }

    // ── Lesson audio download ────────────────────────────────────────────────

    @Test
    fun `opening a lesson prepares its audio and reports progress then ready`() = runTest {
        val states = mutableListOf<QaidaDownloadState>()
        coEvery { lessonAudio.prepare(content, false, any()) } coAnswers {
            val onProgress = thirdArg<(Int, Int) -> Unit>()
            onProgress(1, 2)
            states += withStoresVm.download.value
            true
        }
        coEvery { lessonAudio.sizeBytes() } returns 2048L
        withStoresVm = withStores()

        openLessonOne(withStoresVm)

        assertThat(states).containsExactly(QaidaDownloadState(loading = true, completed = 1, total = 2))
        assertThat(withStoresVm.download.value).isEqualTo(QaidaDownloadState(ready = true))
        assertThat(withStoresVm.cacheBytes.value).isEqualTo(2048L)
    }

    @Test
    fun `a failed download says failed and keeps the lesson practisable`() = runTest {
        coEvery { lessonAudio.prepare(any(), any(), any()) } throws IOException("http_500")
        val vm = withStores()

        openLessonOne(vm)

        assertThat(vm.download.value).isEqualTo(QaidaDownloadState(failed = true))
        assertThat(vm.lessonContent.value?.lesson?.id).isEqualTo(1)
    }

    @Test
    fun `retry re-downloads the open lesson, bypassing the cache`() = runTest {
        coEvery { lessonAudio.prepare(any(), any(), any()) } returns false
        val vm = withStores()
        openLessonOne(vm)

        vm.onEvent(QaidaReaderEvent.RetryAudio)
        advanceUntilIdle()

        coVerify { lessonAudio.prepare(content, true, any()) }
    }

    @Test
    fun `retry with no lesson open does nothing`() = runTest {
        val vm = withStores()

        vm.onEvent(QaidaReaderEvent.RetryAudio)
        advanceUntilIdle()

        coVerify(exactly = 0) { lessonAudio.prepare(any(), any(), any()) }
    }

    @Test
    fun `clearing audio stops playback, empties the cache and resets the download state`() = runTest {
        coEvery { lessonAudio.prepare(any(), any(), any()) } returns true
        coEvery { lessonAudio.sizeBytes() } returnsMany listOf(4096L, 0L)
        val vm = withStores()
        openLessonOne(vm)
        assertThat(vm.download.value.ready).isTrue()
        assertThat(vm.cacheBytes.value).isEqualTo(4096L)

        vm.onEvent(QaidaReaderEvent.ClearAudio)
        advanceUntilIdle()

        coVerify { lessonAudio.clear() }
        verify(atLeast = 1) { audioManager.stop() }
        assertThat(vm.download.value).isEqualTo(QaidaDownloadState())
        assertThat(vm.cacheBytes.value).isEqualTo(0L)
    }

    // ── Fixtures ─────────────────────────────────────────────────────────────

    private fun lessonState(id: Int, status: LessonStatus = LessonStatus.IN_PROGRESS) = QaidaLessonState(
        lesson = qaidaLesson(id = id),
        status = status,
        stars = 0,
        completedCells = 0,
        totalCells = 2,
        completionFraction = 0f,
        lastCellId = null,
    )

    private fun course(
        nextLessonId: Int?,
        lessons: List<QaidaLessonState> = listOf(lessonState(1), lessonState(2, LessonStatus.UNLOCKED)),
    ) = QaidaCourseProgress(
        lessons = lessons,
        completedLessons = 0,
        totalLessons = lessons.size,
        totalStars = 0,
        maxStars = lessons.size * 3,
        totalCellsHeard = 0,
        overallFraction = 0f,
        nextLessonId = nextLessonId,
    )
}
