@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.data.audio.QaidaAudioManager
import com.arshadshah.nimaz.data.audio.QaidaAudioState
import com.arshadshah.nimaz.domain.model.QaidaLessonProgress
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.domain.repository.FakeQaidaRepository
import com.arshadshah.nimaz.domain.usecase.GetCourseProgressUseCase
import com.arshadshah.nimaz.domain.usecase.GetLessonProgressUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaCellUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLessonContentUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLessonsUseCase
import com.arshadshah.nimaz.domain.usecase.GetQaidaLettersUseCase
import com.arshadshah.nimaz.domain.usecase.MarkCellHeardUseCase
import com.arshadshah.nimaz.domain.usecase.ObserveCompletedCellsUseCase
import com.arshadshah.nimaz.domain.usecase.ObserveLessonReviewUseCase
import com.arshadshah.nimaz.domain.usecase.QaidaUseCases
import com.arshadshah.nimaz.domain.usecase.ResetQaidaProgressUseCase
import com.arshadshah.nimaz.domain.usecase.UnlockNextLessonUseCase
import com.arshadshah.nimaz.presentation.screens.qaida.qaidaCell
import com.arshadshah.nimaz.presentation.screens.qaida.qaidaLessonContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The lesson-complete moment, end to end over stored rows: the read that finishes a lesson
 * celebrates it once, with its stars and the lesson it opened; reading on does not celebrate
 * again; and a review on a later day celebrates the third star.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QaidaCelebrationTest {

    private val dispatcher = StandardTestDispatcher()
    private val one = qaidaLessonContent(
        lessonId = 1,
        cells = listOf(qaidaCell(id = 11, lessonId = 1), qaidaCell(id = 12, lessonId = 1)),
    )
    private val two = qaidaLessonContent(lessonId = 2, cells = listOf(qaidaCell(id = 21, lineId = 2, lessonId = 2)))
    private lateinit var repo: FakeQaidaRepository
    private val audio: QaidaAudioManager = mockk(relaxed = true)
    private val completions = MutableSharedFlow<String>(extraBufferCapacity = 8)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { audio.state } returns MutableStateFlow(QaidaAudioState())
        every { audio.completions } returns completions
        repo = FakeQaidaRepository(mapOf(1 to one, 2 to two.copy(lesson = two.lesson.copy(displayOrder = 2))))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(): QaidaReaderViewModel {
        val unlock = UnlockNextLessonUseCase(repo)
        val useCases = QaidaUseCases(
            getLessons = GetQaidaLessonsUseCase(repo),
            getLessonContent = GetQaidaLessonContentUseCase(repo),
            getLetters = GetQaidaLettersUseCase(repo),
            getCell = GetQaidaCellUseCase(repo),
            markCellHeard = MarkCellHeardUseCase(repo, unlock),
            unlockNextLesson = unlock,
            getLessonProgress = GetLessonProgressUseCase(repo),
            getCourseProgress = GetCourseProgressUseCase(repo),
            resetProgress = ResetQaidaProgressUseCase(repo),
            observeCompletedCells = ObserveCompletedCellsUseCase(repo),
            observeLessonReview = ObserveLessonReviewUseCase(repo),
        )
        return QaidaReaderViewModel(useCases, audio, RecordingTelemetry())
    }

    private fun read(vm: QaidaReaderViewModel, id: Int) =
        vm.onEvent(QaidaReaderEvent.PractisedCell(one.lines.first().cells.first { it.id == id }, confident = true))

    @Test
    fun `finishing a lesson celebrates two stars and the lesson it opened, once`() = runTest {
        val vm = vm()
        vm.onEvent(QaidaReaderEvent.SelectLesson(1))
        advanceUntilIdle()

        read(vm, 11)
        advanceUntilIdle()
        assertThat(vm.celebration.value).isNull() // one star at half: no fanfare

        read(vm, 12)
        advanceUntilIdle()
        val moment = vm.celebration.value!!
        assertThat(moment.stars).isEqualTo(2)
        assertThat(moment.cellsRead).isEqualTo(2)
        assertThat(moment.nextLessonId).isEqualTo(2)
        assertThat(moment.reviewed).isFalse()
        assertThat(repo.lessonRows.value.getValue(2).status).isEqualTo(LessonStatus.UNLOCKED)

        vm.onEvent(QaidaReaderEvent.DismissCelebration)
        read(vm, 11)
        advanceUntilIdle()
        assertThat(vm.celebration.value).isNull()
    }

    @Test
    fun `a clip played to the end can finish the lesson and celebrate too`() = runTest {
        val vm = vm()
        vm.onEvent(QaidaReaderEvent.SelectLesson(1))
        backgroundScope.launch { vm.lessonContent.collect {} }
        advanceUntilIdle()

        completions.emit(one.lines.first().cells[0].audioKey)
        completions.emit(one.lines.first().cells[1].audioKey)
        advanceUntilIdle()

        assertThat(vm.celebration.value?.stars).isEqualTo(2)
    }

    @Test
    fun `reviewing on a later day celebrates the third star, with no next lesson to offer after the last`() = runTest {
        // Lesson 2 (the last) was finished three days ago.
        val longAgo = System.currentTimeMillis() - 3 * 86_400_000L
        repo.upsertLessonProgress(
            QaidaLessonProgress(2, LessonStatus.COMPLETED, 2, 21, 1, 1, longAgo, completedAt = longAgo)
        )
        val vm = vm()
        vm.onEvent(QaidaReaderEvent.SelectLesson(2))
        backgroundScope.launch { vm.lessonReview.collect {} }
        advanceUntilIdle()
        assertThat(vm.lessonReview.value!!.open).isTrue()

        vm.onEvent(QaidaReaderEvent.PractisedCell(two.lines.first().cells.first(), confident = true))
        advanceUntilIdle()

        val moment = vm.celebration.value!!
        assertThat(moment.stars).isEqualTo(3)
        assertThat(moment.reviewed).isTrue()
        assertThat(moment.nextLessonId).isNull()
        assertThat(vm.lessonReview.value!!.earned).isTrue()
    }

    @Test
    fun `opening another lesson clears a celebration that was not dismissed`() = runTest {
        val vm = vm()
        vm.onEvent(QaidaReaderEvent.SelectLesson(1))
        advanceUntilIdle()
        read(vm, 11); read(vm, 12)
        advanceUntilIdle()
        assertThat(vm.celebration.value).isNotNull()

        vm.onEvent(QaidaReaderEvent.SelectLesson(2))
        assertThat(vm.celebration.value).isNull()
        assertThat(vm.lessonReview.value).isNull()
    }
}
