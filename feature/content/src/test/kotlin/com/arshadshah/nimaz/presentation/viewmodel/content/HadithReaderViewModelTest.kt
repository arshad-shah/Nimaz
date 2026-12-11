package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Hadith
import com.arshadshah.nimaz.domain.model.HadithBookmark
import com.arshadshah.nimaz.domain.model.HadithGrade
import com.arshadshah.nimaz.domain.usecase.HadithUseCases
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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

/**
 * The hadith reader: every way in resolves to one chapter (or one grade) and an anchor.
 *
 * `getHadithsByChapter` is a Room flow, and a content-database swap re-emits it. The loader once
 * reset the reader to hadith 1 on every emission. The **anchor** — held by id, not index, and
 * moved by [HadithReaderEvent.PageSettled] — keeps the reader on the hadith it was on even when
 * the refresh inserts or removes rows above it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HadithReaderViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private val useCases: HadithUseCases = mockk(relaxed = true)
    private val chapterHadiths = MutableStateFlow((1..5).map { testHadith("h$it", it) })
    private val bookmarks = MutableStateFlow<List<HadithBookmark>>(emptyList())

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { useCases.getAllBookmarks() } returns bookmarks
        every { useCases.getHadithsByChapter("bukhari_1") } returns chapterHadiths
        coEvery { useCases.getChapterById("bukhari_1") } returns revelationChapter
        coEvery { useCases.getBookById("bukhari") } returns bukhariBook
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = HadithReaderViewModel(useCases, hadithSettings(), telemetry)

    private fun HadithReaderViewModel.open(target: HadithReaderTarget) {
        onEvent(HadithReaderEvent.Open(target))
        dispatcher.scheduler.advanceUntilIdle()
    }

    private val HadithReaderViewModel.current: Hadith
        get() = state.value.hadiths[state.value.currentHadithIndex]

    @Test
    fun `a chapter opens at the top, titled by its book and chapter`() = runTest {
        val vm = viewModel()
        vm.open(HadithReaderTarget.Chapter("bukhari_1"))

        assertThat(vm.state.value.currentHadithIndex).isEqualTo(0)
        assertThat(vm.state.value.book?.nameEnglish).isEqualTo("Sahih al-Bukhari")
        assertThat(vm.state.value.chapter?.nameEnglish).isEqualTo("Revelation")
        assertThat(vm.state.value.isLoading).isFalse()
    }

    @Test
    fun `opening a hadith by id lands on it within its chapter`() = runTest {
        coEvery { useCases.getHadithById("h3") } returns testHadith("h3", 3)
        val vm = viewModel()
        vm.open(HadithReaderTarget.ById("h3"))

        assertThat(vm.current.id).isEqualTo("h3")
        verify { useCases.getHadithsByChapter("bukhari_1") }
    }

    @Test
    fun `opening a hadith by number resolves its chapter through the composite key`() = runTest {
        coEvery { useCases.getHadithByNumber("bukhari", 4) } returns testHadith("h4", 4)
        val vm = viewModel()
        vm.open(HadithReaderTarget.ByNumber("bukhari", 4))

        assertThat(vm.current.id).isEqualTo("h4")
        assertThat(vm.state.value.chapter).isEqualTo(revelationChapter)
    }

    @Test
    fun `a hadith that is not there is an answer, not a failure`() = runTest {
        coEvery { useCases.getHadithByNumber("bukhari", 99) } returns null
        val vm = viewModel()
        vm.open(HadithReaderTarget.ByNumber("bukhari", 99))

        assertThat(vm.state.value.isLoading).isFalse()
        assertThat(vm.state.value.error?.kind).isEqualTo(NimazErrorKind.NOT_FOUND)
        assertThat(vm.state.value.error?.message).isEqualTo(R.string.hadith_not_found)
        assertThat(telemetry.errors).isEmpty()
    }

    @Test
    fun `a grade replaces the chapter it came from`() = runTest {
        every { useCases.getHadithsByGrade(HadithGrade.HASAN) } returns
            flowOf(listOf(testHadith("g1", 1), testHadith("g2", 2)))
        val vm = viewModel()
        vm.open(HadithReaderTarget.Chapter("bukhari_1"))
        vm.onEvent(HadithReaderEvent.PageSettled(3))
        vm.open(HadithReaderTarget.ByGrade(HadithGrade.HASAN))

        assertThat(vm.state.value.hadiths.map { it.id }).containsExactly("g1", "g2")
        assertThat(vm.state.value.chapter).isNull()
        assertThat(vm.state.value.book).isNull()
        assertThat(vm.state.value.currentHadithIndex).isEqualTo(0)
    }

    @Test
    fun `a content refresh keeps the reader on the hadith it settled on`() = runTest {
        val vm = viewModel()
        vm.open(HadithReaderTarget.Chapter("bukhari_1"))
        vm.onEvent(HadithReaderEvent.PageSettled(3))

        // A newly published hadith arrives at the top of the chapter.
        chapterHadiths.value = listOf(testHadith("h0", 0)) + (1..5).map { testHadith("h$it", it) }
        advanceUntilIdle()

        assertThat(vm.current.id).isEqualTo("h4")
    }

    @Test
    fun `a refresh that removes the anchored hadith falls back to the top`() = runTest {
        val vm = viewModel()
        vm.open(HadithReaderTarget.Chapter("bukhari_1"))
        vm.onEvent(HadithReaderEvent.PageSettled(3))

        chapterHadiths.value = listOf(testHadith("h1", 1), testHadith("h2", 2))
        advanceUntilIdle()

        assertThat(vm.state.value.currentHadithIndex).isEqualTo(0)
    }

    @Test
    fun `a page outside the list does not move the anchor`() = runTest {
        // The pager reports page 0 while the list is still empty.
        coEvery { useCases.getHadithById("h3") } returns testHadith("h3", 3)
        val vm = viewModel()
        vm.onEvent(HadithReaderEvent.PageSettled(0))
        vm.open(HadithReaderTarget.ById("h3"))
        vm.onEvent(HadithReaderEvent.PageSettled(42))

        assertThat(vm.current.id).isEqualTo("h3")
    }

    @Test
    fun `opening what is already open does not load it again`() = runTest {
        val vm = viewModel()
        vm.open(HadithReaderTarget.Chapter("bukhari_1"))
        vm.open(HadithReaderTarget.Chapter("bukhari_1"))

        coVerify(exactly = 1) { useCases.getChapterById("bukhari_1") }
    }

    @Test
    fun `retry re-opens what failed`() = runTest {
        every { useCases.getHadithsByChapter("bukhari_1") } returns
            flow { throw IllegalStateException("no such table") }
        val vm = viewModel()
        vm.open(HadithReaderTarget.Chapter("bukhari_1"))
        assertThat(vm.state.value.error?.message).isEqualTo(R.string.hadith_load_failed)

        every { useCases.getHadithsByChapter("bukhari_1") } returns chapterHadiths
        vm.onEvent(HadithReaderEvent.Retry)
        advanceUntilIdle()

        assertThat(vm.state.value.error).isNull()
        assertThat(vm.state.value.hadiths).hasSize(5)
    }

    @Test
    fun `a bookmark cites the hadith's number in the book, which is what reopens it`() = runTest {
        // The reader sent the number in the *chapter*, and `Route.HadithByNumber` resolves the
        // number in the book — so a bookmark made here reopened on a different hadith.
        val vm = viewModel()
        vm.onEvent(HadithReaderEvent.ToggleBookmark(testHadith("h2", number = 2, numberInBook = 52)))
        advanceUntilIdle()

        coVerify { useCases.toggleBookmark("h2", "bukhari", 52) }
    }

    @Test
    fun `bookmarks are live state`() = runTest {
        val vm = viewModel()
        vm.open(HadithReaderTarget.Chapter("bukhari_1"))
        assertThat(vm.state.value.isBookmarked(vm.current)).isFalse()

        bookmarks.value = listOf(
            HadithBookmark(
                id = 0, hadithId = "h1", bookId = "bukhari", hadithNumber = 1, note = null,
                color = null, createdAt = 0, updatedAt = 0,
            )
        )
        advanceUntilIdle()

        assertThat(vm.state.value.isBookmarked(vm.current)).isTrue()
    }
}
