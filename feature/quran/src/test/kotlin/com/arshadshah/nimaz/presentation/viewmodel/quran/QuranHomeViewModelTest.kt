package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.domain.model.KhatamDetailSnapshot
import com.arshadshah.nimaz.domain.model.KhatamInsights
import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import com.arshadshah.nimaz.domain.usecase.KhatamUseCases
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * The Quran tab's home ViewModel, split out of `QuranViewModel` (#722).
 *
 * The two surah-list tests moved here from `QuranReaderHydrationTest` unchanged: they are about
 * what the *home* list shows before Room answers. The rest pin what the home kept when the
 * reader stopped carrying it — the verse of the day and its translation, the edition's
 * pagination, and finishing a khatam.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuranHomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var useCases: QuranUseCases
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var khatamUseCases: KhatamUseCases

    private val translator = MutableStateFlow("en.sahih")
    private val script = MutableStateFlow(MushafScript.MADANI.name)
    private val activeKhatam = MutableStateFlow<Khatam?>(null)
    private val readAyahIds = MutableStateFlow(emptySet<Int>())

    private val surahs = listOf(
        surah(1, "The Opening", "Al-Fatihah", "الفاتحة"),
        surah(2, "The Cow", "Al-Baqarah", "البقرة"),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        useCases = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        khatamUseCases = mockk(relaxed = true)
        every { settingsRepository.quranTranslatorId } returns translator
        every { settingsRepository.quranMushafScript } returns script
        every { useCases.getSurahList() } returns flowOf(surahs)
        coEvery { useCases.getMushafPagination(any()) } answers {
            MushafPagination.fallback(firstArg())
        }
        every { khatamUseCases.observeActiveKhatam() } returns activeKhatam
        every { khatamUseCases.observeKhatamDetail(any()) } answers {
            val id = firstArg<Long>()
            MutableStateFlow(
                activeKhatam.value?.takeIf { it.id == id }?.let {
                    KhatamDetailSnapshot(
                        khatam = it,
                        juzProgress = emptyList(),
                        dailyLogs = emptyList(),
                        insights = KhatamInsights(),
                        readAyahIds = readAyahIds.value,
                    )
                }
            )
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = QuranHomeViewModel(
        useCases,
        settingsRepository,
        khatamUseCases,
        RecordingTelemetry(),
        FakeTodayProvider(LocalDate.of(2026, 3, 1)),
    )

    // R1 — the home list must stay on its skeleton until Room answers.

    @Test
    fun `the surah list is still loading before Room has emitted`() = runTest {
        every { useCases.getSurahList() } returns flow {
            delay(100)
            emit(surahs)
        }

        val vm = viewModel()
        advanceTimeBy(50)

        // `stateIn(…, SharingStarted.Eagerly, emptyList())` published its seed here — an empty
        // list with `isLoading = false`, which Quran Home renders as "nothing here" — one or
        // more frames before the database produced a single row.
        assertThat(vm.homeState.value.isLoading).isTrue()
        assertThat(vm.homeState.value.surahs).isEmpty()
    }

    @Test
    fun `the surah list resolves once Room emits`() = runTest {
        every { useCases.getSurahList() } returns flow {
            delay(100)
            emit(surahs)
        }

        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.homeState.value.isLoading).isFalse()
        assertThat(vm.homeState.value.surahs.map { it.number }).containsExactly(1, 2)
    }

    // ---- What the home kept (#722) ----

    @Test
    fun `the verse of the day is read once, in the persisted translation`() = runTest {
        viewModel()
        advanceUntilIdle()

        // Hydration is not a change: the first emission must not re-read the verse.
        coVerify(exactly = 1) { useCases.getVerseOfTheDay(any(), any()) }
        coVerify { useCases.getVerseOfTheDay(LocalDate.of(2026, 3, 1).toEpochDay(), "en.sahih") }
    }

    @Test
    fun `changing the translation re-reads the verse of the day in it`() = runTest {
        viewModel()
        advanceUntilIdle()

        translator.value = "urdu_jalandhry"
        advanceUntilIdle()

        coVerify(exactly = 2) { useCases.getVerseOfTheDay(any(), any()) }
        coVerify { useCases.getVerseOfTheDay(any(), "urdu_jalandhry") }
    }

    @Test
    fun `the Page tab follows the active edition`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        script.value = MushafScript.INDOPAK_16.name
        advanceUntilIdle()

        assertThat(vm.homeState.value.mushafScript).isEqualTo(MushafScript.INDOPAK_16)
        coVerify { useCases.getMushafPagination(MushafScript.INDOPAK_16) }
    }

    @Test
    fun `a khatam with every verse read is completed, once`() = runTest {
        readAyahIds.value = (1..Khatam.TOTAL_QURAN_AYAHS).toSet()
        activeKhatam.value =
            Khatam(id = 7, name = "Ramadan", isActive = true, createdAt = 0L, updatedAt = 0L)

        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.homeState.value.activeKhatam?.id).isEqualTo(7)
        coVerify(exactly = 1) { khatamUseCases.completeKhatam(7) }
    }
}

private fun surah(number: Int, english: String, transliteration: String, arabic: String) = Surah(
    number = number,
    nameArabic = arabic,
    nameEnglish = english,
    nameTransliteration = transliteration,
    revelationType = RevelationType.MECCAN,
    ayahCount = 7,
    orderInMushaf = number,
    startPage = number,
)
