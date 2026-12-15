package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.text.FakeStringProvider
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.PageAyahRange
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
 * The reader view model's half of Go to: it holds the sheet, moves its target through
 * [ReaderGoTo], and fetches the target verse's text for the preview card. `ReaderGoToTest`
 * covers the mapping itself.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuranReaderViewModelGoToTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private lateinit var useCases: QuranUseCases
    private lateinit var settings: SettingsRepository

    private fun surah(number: Int, verses: Int) = Surah(
        number = number, nameArabic = "", nameEnglish = "S$number", nameTransliteration = "S$number",
        revelationType = RevelationType.MECCAN, ayahCount = verses, orderInMushaf = number,
    )

    private fun ayah(id: Int) = Ayah(
        id = id, surahNumber = 2, ayahNumber = id - 7, textArabic = "نص $id", textSimple = "",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = 1, sajdaType = null, sajdaNumber = null,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        useCases = mockk(relaxed = true)
        settings = mockk(relaxed = true)
        every { settings.quranMushafScript } returns MutableStateFlow(MushafScript.MADANI.name)
        every { settings.quranTranslatorId } returns MutableStateFlow("sahih_international")
        every { settings.showTranslation } returns MutableStateFlow(true)
        every { settings.showTransliteration } returns MutableStateFlow(false)
        every { settings.quranArabicFontSize } returns MutableStateFlow(28f)
        every { settings.quranArabicFont } returns MutableStateFlow("amiri")
        every { settings.quranTranslationFontSize } returns MutableStateFlow(16f)
        every { settings.continuousReading } returns MutableStateFlow(true)
        every { settings.keepScreenOn } returns MutableStateFlow(true)
        every { settings.selectedReciterId } returns MutableStateFlow(null)
        every { settings.showTajweed } returns MutableStateFlow(false)
        every { settings.tajweedUnderline } returns MutableStateFlow(false)
        every { useCases.getSurahList() } returns flowOf(listOf(surah(1, 7), surah(2, 286), surah(3, 200)))
        coEvery { useCases.getMushafPagination(any()) } answers {
            // Ten verses a page over the three surahs.
            MushafPagination.from(
                MushafScript.MADANI,
                (1..50).map { page -> PageAyahRange(page, (page - 1) * 10 + 1, page * 10, 10) },
            )
        }
        coEvery { useCases.getAyahById(any()) } answers { ayah(firstArg()) }
        coEvery { useCases.getAyahTranslation(any(), any()) } answers { "translation ${firstArg<Int>()}" }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = QuranReaderViewModel(
        useCases, mockk(relaxed = true), settings, mockk(relaxed = true), mockk(relaxed = true),
        telemetry, FakeStringProvider(),
    )

    @Test
    fun `opening the sheet sets it on the reading verse and loads that verse's text`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onEvent(ReaderGoToEvent.Open(readingAyahId = 12))
        advanceUntilIdle()

        val sheet = vm.readerState.value.goTo!!
        assertThat(sheet.target.surah to sheet.target.verse).isEqualTo(2 to 5)
        assertThat(sheet.target.page).isEqualTo(2)
        assertThat(sheet.totalPages).isEqualTo(50)
        assertThat(sheet.previewArabic).isEqualTo("نص 12")
        assertThat(sheet.previewTranslation).isEqualTo("translation 12")
        assertThat(telemetry.featureUsages.map { it.action }).contains("open_go_to")
    }

    @Test
    fun `moving the target loads the new verse's text`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ReaderGoToEvent.Open(readingAyahId = 12))
        advanceUntilIdle()

        vm.onEvent(ReaderGoToEvent.PageChanged(5))
        advanceUntilIdle()

        val sheet = vm.readerState.value.goTo!!
        assertThat(sheet.target.ayahId).isEqualTo(41)
        assertThat(sheet.previewArabic).isEqualTo("نص 41")
    }

    @Test
    fun `a verse that loads after the target moved on is not shown under the new one`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ReaderGoToEvent.Open(readingAyahId = 12))
        // Moved before verse 12's text has arrived.
        vm.onEvent(ReaderGoToEvent.VerseChanged(100))
        advanceUntilIdle()

        val sheet = vm.readerState.value.goTo!!
        assertThat(sheet.target.ayahId).isEqualTo(107)
        assertThat(sheet.previewArabic).isEqualTo("نص 107")
    }

    @Test
    fun `closing the sheet clears it`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ReaderGoToEvent.Open(readingAyahId = 12))
        advanceUntilIdle()

        vm.onEvent(ReaderGoToEvent.Close)
        advanceUntilIdle()

        assertThat(vm.readerState.value.goTo).isNull()
    }
}
