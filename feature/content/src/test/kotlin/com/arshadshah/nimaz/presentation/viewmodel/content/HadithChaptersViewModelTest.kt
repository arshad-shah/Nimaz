package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HadithChapter
import com.arshadshah.nimaz.domain.usecase.HadithUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HadithChaptersViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private val useCases: HadithUseCases = mockk(relaxed = true)
    private val bukhariChapters = MutableStateFlow(listOf(revelationChapter))
    private val muslimChapters = MutableStateFlow(listOf(revelationChapter.copy(id = "muslim_1", bookId = "muslim")))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { useCases.getBookById(any()) } answers { bukhariBook.copy(id = firstArg()) }
        every { useCases.getChaptersByBook("bukhari") } returns bukhariChapters
        every { useCases.getChaptersByBook("muslim") } returns muslimChapters
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = HadithChaptersViewModel(useCases, telemetry)

    @Test
    fun `a book loads its header and its chapters, once however often it is asked for`() = runTest {
        val vm = viewModel()
        vm.onEvent(HadithChaptersEvent.LoadBook("bukhari"))
        vm.onEvent(HadithChaptersEvent.LoadBook("bukhari"))
        advanceUntilIdle()

        assertThat(vm.state.value.book?.id).isEqualTo("bukhari")
        assertThat(vm.state.value.chapters.map(HadithChapter::id)).containsExactly("bukhari_1")
        verify(exactly = 1) { useCases.getChaptersByBook("bukhari") }
    }

    @Test
    fun `a previously opened book cannot overwrite the one on screen`() = runTest {
        val vm = viewModel()
        vm.onEvent(HadithChaptersEvent.LoadBook("bukhari"))
        advanceUntilIdle()
        vm.onEvent(HadithChaptersEvent.LoadBook("muslim"))
        advanceUntilIdle()

        bukhariChapters.value = listOf(revelationChapter, revelationChapter.copy(id = "bukhari_2"))
        advanceUntilIdle()

        assertThat(vm.state.value.chapters.map(HadithChapter::id)).containsExactly("muslim_1")
    }

    @Test
    fun `a failing chapter list says so as detail, and asking again retries it`() = runTest {
        every { useCases.getChaptersByBook("bukhari") } returns
            flow { throw IllegalStateException("no such table") }
        val vm = viewModel()
        vm.onEvent(HadithChaptersEvent.LoadBook("bukhari"))
        advanceUntilIdle()

        assertThat(vm.state.value.isLoading).isFalse()
        assertThat(vm.state.value.error?.message).isEqualTo(R.string.hadith_chapters_load_failed)
        assertThat(vm.state.value.error?.details).isEqualTo("no such table")

        every { useCases.getChaptersByBook("bukhari") } returns bukhariChapters
        vm.onEvent(HadithChaptersEvent.LoadBook("bukhari"))
        advanceUntilIdle()

        assertThat(vm.state.value.error).isNull()
        assertThat(vm.state.value.chapters).hasSize(1)
    }
}
