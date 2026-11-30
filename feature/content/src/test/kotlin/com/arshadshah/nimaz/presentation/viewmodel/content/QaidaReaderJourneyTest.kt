@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.arshadshah.nimaz.presentation.viewmodel.content

import app.cash.turbine.test
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.data.audio.QaidaAudioManager
import com.arshadshah.nimaz.data.audio.QaidaAudioState
import com.arshadshah.nimaz.data.audio.QaidaLessonAudioStore
import com.arshadshah.nimaz.data.qaida.QaidaJourneyStore
import com.arshadshah.nimaz.data.qaida.QaidaLearningSettings
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.domain.model.QaidaCourseProgress
import com.arshadshah.nimaz.domain.model.QaidaLessonState
import com.arshadshah.nimaz.domain.usecase.GetCourseProgressUseCase
import com.arshadshah.nimaz.domain.usecase.GetLessonProgressUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaCellUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLessonContentUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLessonsUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLettersUseCase
import com.arshadshah.nimaz.domain.usecase.MarkCellHeardUseCase
import com.arshadshah.nimaz.domain.usecase.ObserveCompletedCellsUseCase
import com.arshadshah.nimaz.domain.usecase.QaidaUseCases
import com.arshadshah.nimaz.domain.usecase.ResetQaidaProgressUseCase
import com.arshadshah.nimaz.domain.usecase.UnlockNextLessonUseCase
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
 * The reader's journey and lesson-audio wiring: review history, learning settings, the
 * per-lesson audio download and the events that drive them.
 *
 * `QaidaReaderViewModelTest` and `QaidaCourseWalkTest` build the ViewModel **without** a
 * [QaidaJourneyStore] or a [QaidaLessonAudioStore] — both are optional constructor parameters —
 * so every `journey?.` and `lessonAudio?.` call in it only ever took its null side, and the
 * practice, repeat, settings and audio-cache events were never sent at all. That is what this
 * suite covers, against both a present and an absent store, because the app always has one and
 * a preview or test never does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QaidaReaderJourneyTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var getLessonContent: GetQaidaLessonContentUseCase
    private lateinit var getCourseProgress: GetCourseProgressUseCase
    private lateinit var markCellHeard: MarkCellHeardUseCase
    private lateinit var resetProgress: ResetQaidaProgressUseCase
    private lateinit var useCases: QaidaUseCases
    private lateinit var audioManager: QaidaAudioManager
    private lateinit var completions: MutableSharedFlow<String>
    private lateinit var journey: QaidaJourneyStore
    private lateinit var journeySettings: MutableStateFlow<QaidaLearningSettings>
    private lateinit var journeyRevision: MutableStateFlow<Int>
    private lateinit var lessonAudio: QaidaLessonAudioStore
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
            unlockNextLesson = mockk<UnlockNextLessonUseCase>(relaxed = true),
            getLessonProgress = mockk<GetLessonProgressUseCase> {
                every { this@mockk.invoke(any()) } returns flowOf(lessonState(1))
            },
            getCourseProgress = getCourseProgress,
            resetProgress = resetProgress,
            observeCompletedCells = mockk<ObserveCompletedCellsUseCase>(relaxed = true),
        )
        every { getLessonContent.invoke(1) } returns flowOf(content)
        every { getLessonContent.invoke(2) } returns flowOf(qaidaLessonContent(lessonId = 2))
        every { getCourseProgress.invoke() } returns flowOf(course(nextLessonId = 1))

        audioManager = mockk(relaxed = true)
        completions = MutableSharedFlow(extraBufferCapacity = 8)
        every { audioManager.state } returns MutableStateFlow(QaidaAudioState())
        every { audioManager.completions } returns completions

        journeySettings = MutableStateFlow(QaidaLearningSettings(showTransliteration = true, slowPlayback = true))
        journeyRevision = MutableStateFlow(0)
        journey = mockk(relaxed = true)
        every { journey.settings } returns journeySettings
        every { journey.revision } returns journeyRevision
        every { journey.updateSettings(any()) } answers { journeySettings.value = firstArg() }

        lessonAudio = mockk(relaxed = true)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun withStores() =
        QaidaReaderViewModel(useCases, audioManager, RecordingTelemetry(), lessonAudio, journey)

    private fun withoutStores() = QaidaReaderViewModel(useCases, audioManager, RecordingTelemetry())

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

    @Test
    fun `without a journey store the toggles still apply for the session`() = runTest {
        val vm = withoutStores()
        assertThat(vm.settings.value).isEqualTo(QaidaLearningSettings())

        vm.onEvent(QaidaReaderEvent.SetSlow(true))
        vm.onEvent(QaidaReaderEvent.SetTransliteration(false))

        assertThat(vm.settings.value).isEqualTo(QaidaLearningSettings(showTransliteration = false, slowPlayback = true))
        verify { audioManager.setSlow(true) }
    }

    // ── Review history ───────────────────────────────────────────────────────

    @Test
    fun `due lessons and today's count follow the journey's revision`() = runTest {
        val due = MutableStateFlow(emptySet<Int>())
        val today = MutableStateFlow(0)
        every { journey.dueLessonIds(any()) } answers { due.value }
        every { journey.todayCount(any()) } answers { today.value }
        val vm = withStores()
        backgroundScope.launch { vm.dueLessons.collect {} }
        backgroundScope.launch { vm.todayCount.collect {} }
        advanceUntilIdle()
        assertThat(vm.dueLessons.value).isEmpty()
        assertThat(vm.todayCount.value).isEqualTo(0)

        // The store changing underneath is not enough: the ViewModel re-reads on a revision.
        due.value = setOf(3)
        today.value = 4
        advanceUntilIdle()
        assertThat(vm.dueLessons.value).isEmpty()

        journeyRevision.value = 1
        advanceUntilIdle()
        assertThat(vm.dueLessons.value).containsExactly(3)
        assertThat(vm.todayCount.value).isEqualTo(4)
    }

    @Test
    fun `without a journey nothing is due, nothing is counted and nothing is resumed`() = runTest {
        val vm = withoutStores()

        vm.dueLessons.test { assertThat(awaitItem()).isEmpty() }
        vm.todayCount.test { assertThat(awaitItem()).isEqualTo(0) }
        assertThat(vm.dueCells(1)).isEmpty()
        assertThat(vm.resumeCell(1)).isNull()
        // No store to talk to: these must be safe no-ops, not crashes.
        vm.refreshReview()
        vm.savePosition(alif)
        vm.onEvent(QaidaReaderEvent.CellTapped(alif))
        verify { audioManager.play(alif.audioKey) }
    }

    @Test
    fun `due cells, resume and refresh are answered by the journey`() = runTest {
        every { journey.dueCellIds(1, any()) } returns setOf(1, 2)
        every { journey.resumeCell(1) } returns 2
        val vm = withStores()

        assertThat(vm.dueCells(1)).containsExactly(1, 2)
        assertThat(vm.resumeCell(1)).isEqualTo(2)
        vm.refreshReview()
        verify { journey.refresh() }
    }

    @Test
    fun `tapping a cell saves it as the lesson's resume position`() = runTest {
        val vm = withStores()

        vm.onEvent(QaidaReaderEvent.CellTapped(alif))

        verify { audioManager.play(alif.audioKey) }
        verify { journey.setResume(1, alif.id) }
    }

    @Test
    fun `a clip that plays to the end counts toward today's activity`() = runTest {
        val vm = withStores()
        openLessonOne(vm)

        completions.emit(alif.audioKey)
        advanceUntilIdle()

        coVerify { markCellHeard.invoke(1, alif.id, any()) }
        verify { journey.recordActivity(alif.id, any()) }
        assertThat(vm.sessionHeard.value).containsExactly(alif.id)
    }

    @Test
    fun `practising a cell in the open lesson records the self-check and credits practice`() = runTest {
        val vm = withStores()
        openLessonOne(vm)

        vm.onEvent(QaidaReaderEvent.PractisedCell(alif, confident = true))
        advanceUntilIdle()

        verify { journey.record(1, alif.id, true, any()) }
        coVerify { markCellHeard.markPractised(1, alif.id, any()) }
    }

    @Test
    fun `practice without a journey store still credits the cell`() = runTest {
        val vm = withoutStores()
        openLessonOne(vm)

        vm.onEvent(QaidaReaderEvent.PractisedCell(alif, confident = false))
        advanceUntilIdle()

        coVerify { markCellHeard.markPractised(1, alif.id, any()) }
    }

    @Test
    fun `practice reported for a lesson that is no longer open is ignored`() = runTest {
        val vm = withStores()
        openLessonOne(vm)
        val elsewhere = qaidaCell(id = 9, lessonId = 2)

        vm.onEvent(QaidaReaderEvent.PractisedCell(elsewhere, confident = true))
        advanceUntilIdle()

        verify(exactly = 0) { journey.record(any(), any(), any(), any()) }
        coVerify(exactly = 0) { markCellHeard.markPractised(any(), any(), any()) }
    }

    @Test
    fun `resetting the journey clears progress and review history`() = runTest {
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
    fun `repeat plays the cell between one and three times`() = runTest {
        val vm = withoutStores()
        val key = alif.audioKey

        vm.onEvent(QaidaReaderEvent.RepeatCell(alif, times = 2))
        vm.onEvent(QaidaReaderEvent.RepeatCell(alif, times = 9))
        vm.onEvent(QaidaReaderEvent.RepeatCell(alif, times = 0))

        verify { audioManager.playSequence(listOf(key, key)) }
        verify { audioManager.playSequence(listOf(key, key, key)) }
        verify { audioManager.playSequence(listOf(key)) }
    }

    @Test
    fun `stop audio stops the player`() = runTest {
        val vm = withoutStores()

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
    fun `without a lesson audio store a lesson is simply not ready and the cache is empty`() = runTest {
        val vm = withoutStores()

        openLessonOne(vm)

        assertThat(vm.download.value).isEqualTo(QaidaDownloadState(ready = false))
        assertThat(vm.cacheBytes.value).isEqualTo(0L)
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

    @Test
    fun `clearing audio without a store still resets the state`() = runTest {
        val vm = withoutStores()

        vm.onEvent(QaidaReaderEvent.ClearAudio)
        advanceUntilIdle()

        assertThat(vm.download.value).isEqualTo(QaidaDownloadState())
        assertThat(vm.cacheBytes.value).isEqualTo(0L)
    }

    // ── Course walk edges ────────────────────────────────────────────────────

    @Test
    fun `resume with nothing left to continue reopens the first lesson`() = runTest {
        every { getCourseProgress.invoke() } returns flowOf(course(nextLessonId = null))
        val vm = withoutStores()
        backgroundScope.launch { vm.courseProgress.collect {} }
        advanceUntilIdle()

        vm.onEvent(QaidaReaderEvent.Resume)

        assertThat(vm.selectedLessonId.value).isEqualTo(1)
    }

    @Test
    fun `resume on an empty course selects nothing`() = runTest {
        every { getCourseProgress.invoke() } returns flowOf(course(nextLessonId = null, lessons = emptyList()))
        val vm = withoutStores()
        backgroundScope.launch { vm.courseProgress.collect {} }
        advanceUntilIdle()

        vm.onEvent(QaidaReaderEvent.Resume)

        assertThat(vm.selectedLessonId.value).isNull()
    }

    @Test
    fun `previous from the first lesson and next from the last stay put`() = runTest {
        val vm = withoutStores()
        backgroundScope.launch { vm.courseProgress.collect {} }
        vm.onEvent(QaidaReaderEvent.SelectLesson(1))
        advanceUntilIdle()

        vm.onEvent(QaidaReaderEvent.PreviousLesson)
        assertThat(vm.selectedLessonId.value).isEqualTo(1)

        vm.onEvent(QaidaReaderEvent.NextLesson)
        assertThat(vm.selectedLessonId.value).isEqualTo(2)
        vm.onEvent(QaidaReaderEvent.NextLesson)
        assertThat(vm.selectedLessonId.value).isEqualTo(2)

        vm.onEvent(QaidaReaderEvent.PreviousLesson)
        assertThat(vm.selectedLessonId.value).isEqualTo(1)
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
