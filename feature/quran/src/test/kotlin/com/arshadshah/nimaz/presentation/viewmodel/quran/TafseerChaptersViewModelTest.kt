package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import com.arshadshah.nimaz.domain.usecase.TafseerUseCases
import com.google.common.truth.Truth.assertThat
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
import io.mockk.coVerify
import io.mockk.coEvery
import com.arshadshah.nimaz.domain.usecase.TafseerNoteActions
import com.arshadshah.nimaz.domain.model.TafseerNoteItem

/**
 * `TafseerChaptersViewModel` had **zero instrumentation** — neither `AppAnalytics`
 * nor `CrashReporter` was imported — and its `.catch { }` did not even bind the
 * throwable. A failure loading the 114-surah list produced an empty screen with the
 * spinner turned off, no message, no Crashlytics record and no `app_error` event.
 *
 * The first test here could not pass before this change, because the state had no
 * `error` field at all. Refs #358, #359.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TafseerChaptersViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private lateinit var quranUseCases: QuranUseCases
    private lateinit var tafseerUseCases: TafseerUseCases

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        quranUseCases = mockk(relaxed = true)
        tafseerUseCases = mockk(relaxed = true)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = TafseerChaptersViewModel(quranUseCases, tafseerUseCases, telemetry, mockk(relaxed = true))

    @Test
    fun `a failing surah list surfaces an error instead of an empty screen`() = runTest {
        val boom = IllegalStateException("no such table: surah")
        every { quranUseCases.getSurahList() } returns flow { throw boom }
        every { tafseerUseCases.getTafseerNotes() } returns flowOf(emptyList())

        val state = viewModel().state
        advanceUntilIdle()

        assertThat(state.value.isLoading).isFalse()
        assertThat(state.value.error).isNotNull()
        // Identity is not asserted: coroutine stacktrace recovery hands the catch a
        // copy of the original throwable, so compare what survives that copy.
        assertThat(telemetry.exceptions.single()).hasMessageThat().isEqualTo(boom.message)
        assertThat(telemetry.errors.single().domain).isEqualTo("tafseer_chapters")
    }

    @Test
    fun `a successful load clears loading and reports no failure`() = runTest {
        val surahs = listOf(
            Surah(
                number = 1,
                nameArabic = "الفاتحة",
                nameEnglish = "The Opening",
                nameTransliteration = "Al-Fatihah",
                revelationType = RevelationType.MECCAN,
                ayahCount = 7,
                orderInMushaf = 1,
            )
        )
        every { quranUseCases.getSurahList() } returns flowOf(surahs)
        every { tafseerUseCases.getTafseerNotes() } returns flowOf(emptyList())

        val state = viewModel().state
        advanceUntilIdle()

        assertThat(state.value.surahs).hasSize(1)
        assertThat(state.value.isLoading).isFalse()
        assertThat(state.value.error).isNull()
        // No *failure* reported. There is now a usage signal, though: this screen logged
        // nothing at all while every sibling reader logged an open, so its metric read zero.
        assertThat(telemetry.errors).isEmpty()
        assertThat(telemetry.exceptions).isEmpty()
        assertThat(telemetry.featureUsages.map { it.action }).containsExactly("open")
    }

    private val note = TafseerNoteItem(
        highlightId = 7, surahNumber = 2, ayahNumber = 255, sourceLabel = "Ibn Kathir",
        color = "", note = "Ayat al-Kursi",
    )

    private fun eventViewModel(actions: TafseerNoteActions): TafseerChaptersViewModel {
        every { quranUseCases.getSurahList() } returns flowOf(emptyList())
        every { tafseerUseCases.getTafseerNotes() } returns flowOf(emptyList())
        return TafseerChaptersViewModel(quranUseCases, tafseerUseCases, telemetry, actions)
    }

    @Test
    fun `edit then save writes the note and closes the editor`() = runTest {
        val actions = mockk<TafseerNoteActions>(relaxed = true)
        val vm = eventViewModel(actions)

        vm.onEvent(TafseerChaptersEvent.Edit(note))
        assertThat(vm.state.value.editing).isEqualTo(note)
        vm.onEvent(TafseerChaptersEvent.Save("A reflection"))
        advanceUntilIdle()

        coVerify { actions.save(note, "A reflection") }
        assertThat(vm.state.value.editing).isNull()
        assertThat(vm.state.value.writing).isFalse()
    }

    @Test
    fun `delete offers undo, and undo restores the note`() = runTest {
        val actions = mockk<TafseerNoteActions>(relaxed = true)
        val vm = eventViewModel(actions)

        vm.onEvent(TafseerChaptersEvent.Delete(note))
        advanceUntilIdle()
        assertThat(vm.state.value.deleted).isEqualTo(note)

        vm.onEvent(TafseerChaptersEvent.Undo)
        advanceUntilIdle()
        coVerify { actions.restore(note) }
        assertThat(vm.state.value.deleted).isNull()
    }

    @Test
    fun `a failed write is shown and can be dismissed`() = runTest {
        val actions = mockk<TafseerNoteActions>(relaxed = true)
        coEvery { actions.delete(any()) } throws IllegalStateException("disk full")
        val vm = eventViewModel(actions)

        vm.onEvent(TafseerChaptersEvent.Delete(note))
        advanceUntilIdle()
        assertThat(vm.state.value.writeError).isNotNull()

        vm.onEvent(TafseerChaptersEvent.DismissWriteError)
        assertThat(vm.state.value.writeError).isNull()
        vm.onEvent(TafseerChaptersEvent.DismissUndo)
        assertThat(vm.state.value.deleted).isNull()
    }
}
