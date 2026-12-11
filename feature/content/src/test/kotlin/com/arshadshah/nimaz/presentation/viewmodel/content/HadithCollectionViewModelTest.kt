package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HadithBookmark
import com.arshadshah.nimaz.domain.usecase.HadithUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HadithCollectionViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private val useCases: HadithUseCases = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { useCases.getAllBooks() } returns flowOf(listOf(bukhariBook))
        every { useCases.getAllBookmarks() } returns flowOf(listOf(bookmark("1"), bookmark("2")))
        coEvery { useCases.getHadithOfTheDay() } returns testHadith("7", number = 3, numberInBook = 40)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = HadithCollectionViewModel(useCases, telemetry)

    @Test
    fun `the books, the hadith of the day and the bookmark count load on their own`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.state.value.books).containsExactly(bukhariBook)
        assertThat(vm.state.value.hadithOfTheDay?.id).isEqualTo("7")
        assertThat(vm.state.value.bookmarkCount).isEqualTo(2)
        assertThat(vm.state.value.isLoading).isFalse()
    }

    @Test
    fun `a failing book list is caught, reported, and a retry that succeeds clears it`() = runTest {
        every { useCases.getAllBooks() } returns flow { throw IllegalStateException("db locked") }
        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.state.value.isLoading).isFalse()
        assertThat(vm.state.value.error?.message).isEqualTo(R.string.hadith_books_load_failed)
        assertThat(vm.state.value.error?.details).isEqualTo("db locked")
        assertThat(telemetry.errors.map { it.type }).contains("load_all_books")

        every { useCases.getAllBooks() } returns flowOf(listOf(bukhariBook))
        vm.onEvent(HadithCollectionEvent.Retry)
        advanceUntilIdle()

        assertThat(vm.state.value.error).isNull()
        assertThat(vm.state.value.books).hasSize(1)
    }

    @Test
    fun `a failing hadith of the day leaves the book list standing`() = runTest {
        coEvery { useCases.getHadithOfTheDay() } throws IllegalStateException("boom")
        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.state.value.error).isNull()
        assertThat(vm.state.value.books).hasSize(1)
    }

    @Test
    fun `bookmarking the hadith of the day cites its number in the book`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onEvent(HadithCollectionEvent.ToggleBookmark(vm.state.value.hadithOfTheDay!!))
        advanceUntilIdle()

        coVerify { useCases.toggleBookmark("7", "bukhari", 40) }
    }

    private fun bookmark(id: String) = HadithBookmark(
        id = 0, hadithId = id, bookId = "bukhari", hadithNumber = 1, note = null, color = null,
        createdAt = 0, updatedAt = 0,
    )
}
