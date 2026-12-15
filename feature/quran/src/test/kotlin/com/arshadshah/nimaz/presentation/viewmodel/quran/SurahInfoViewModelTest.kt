package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahWithAyahs
import com.arshadshah.nimaz.domain.repository.QuranPlayback
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The surah info sheet's ViewModel: "Listen", the info row and the structure tiles.
 *
 * Moved here from the reader's event table when `QuranViewModel` was split (#722); the
 * assertions are the ones that were there. The span the sheet prints is pinned by
 * `SurahInfoSheetHostTest`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SurahInfoViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()

    private lateinit var useCases: QuranUseCases
    private lateinit var audioManager: QuranPlayback
    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        useCases = mockk(relaxed = true)
        audioManager = mockk(relaxed = true)
        settings = mockk(relaxed = true)
        every { settings.quranMushafScript } returns MutableStateFlow(MushafScript.MADANI.name)
        every { settings.quranTranslatorId } returns MutableStateFlow("sahih_international")
        coEvery { useCases.getMushafPagination(any()) } answers {
            MushafPagination.fallback(firstArg())
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = SurahInfoViewModel(useCases, audioManager, settings, telemetry)

    private val cave = Surah(
        number = 18,
        nameArabic = "الكهف",
        nameEnglish = "The Cave",
        nameTransliteration = "Al-Kahf",
        revelationType = RevelationType.MECCAN,
        ayahCount = 110,
        orderInMushaf = 18,
        startPage = 293,
    )

    private fun ayah(id: Int) = Ayah(
        id = id,
        surahNumber = 1,
        ayahNumber = id,
        textArabic = "نص $id",
        textSimple = "nass $id",
        juzNumber = 1,
        hizbNumber = 1,
        rubNumber = 0,
        pageNumber = id,
        sajdaType = null,
        sajdaNumber = null,
    )

    // ---- Starting a recitation ----

    @Test
    fun `playing a surah from its card fetches the whole surah and plays it continuously`() =
        runTest {
            every { useCases.getSurahWithAyahs(any(), any()) } returns MutableStateFlow(
                SurahWithAyahs(cave, listOf(ayah(1), ayah(2)))
            )
            val vm = viewModel()
            advanceUntilIdle()

            vm.onEvent(SurahInfoEvent.PlaySurahFromInfo(18))
            advanceUntilIdle()

            // A playlist, not one file: the player needs every verse to be able to roll on.
            verify { audioManager.setContinuousPlayback(true) }
            verify { audioManager.playSurah(eq(18), eq("The Cave"), match { it.size == 2 }) }
        }

    @Test
    fun `a surah the content database cannot answer for is not played`() = runTest {
        every { useCases.getSurahWithAyahs(any(), any()) } returns MutableStateFlow(null)
        val vm = viewModel()
        advanceUntilIdle()

        vm.onEvent(SurahInfoEvent.PlaySurahFromInfo(18))
        advanceUntilIdle()

        // An empty playlist starts a session that immediately ends, which on a device is a
        // notification that appears and vanishes.
        verify(exactly = 0) { audioManager.playSurah(any(), any(), any()) }
    }

    // ---- Surah info, Option B ----

    @Test
    fun `opening surah info loads the rukus and the surahs with a prostration, once`() = runTest {
        every { useCases.getSurahRukuCounts() } returns MutableStateFlow(mapOf(2 to 40, 96 to 1))
        every { useCases.getSajdaAyahs() } returns MutableStateFlow(
            listOf(ayah(6098).copy(surahNumber = 96, ayahNumber = 19))
        )
        val vm = viewModel()
        advanceUntilIdle()

        vm.onEvent(SurahInfoEvent.LoadSurahInfo(2))
        vm.onEvent(SurahInfoEvent.LoadSurahInfo(96))
        advanceUntilIdle()

        assertThat(vm.state.value.rukuCounts).containsExactly(2, 40, 96, 1)
        assertThat(vm.state.value.sajdahSurahs).containsExactly(96)
        verify(exactly = 1) { useCases.getSurahRukuCounts() }
    }

    @Test
    fun `a slow surah info read cannot overwrite the surah opened after it`() = runTest {
        val baqarah = com.arshadshah.nimaz.domain.model.SurahInfo("Al-Baqarah", listOf("law"))
        val imran = com.arshadshah.nimaz.domain.model.SurahInfo("Al-Imran", listOf("family"))
        coEvery { useCases.getSurahInfo.invoke(2) } coAnswers {
            kotlinx.coroutines.delay(5_000)
            baqarah
        }
        coEvery { useCases.getSurahInfo.invoke(3) } returns imran
        val vm = viewModel()
        advanceUntilIdle()

        vm.onEvent(SurahInfoEvent.LoadSurahInfo(2))
        vm.onEvent(SurahInfoEvent.LoadSurahInfo(3))
        advanceUntilIdle()

        assertThat(vm.state.value.surahInfo).isEqualTo(imran)
    }

    @Test
    fun `the sheet's surah list and span follow the content and the active edition`() = runTest {
        every { useCases.getSurahList() } returns MutableStateFlow(listOf(cave))
        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.state.value.surahs).containsExactly(cave)
        // The edition's real ranges, not only the fallback published while they load.
        coVerify { useCases.getMushafPagination(MushafScript.MADANI) }
    }
}
