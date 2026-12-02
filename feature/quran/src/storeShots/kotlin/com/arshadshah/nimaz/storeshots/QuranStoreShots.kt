package com.arshadshah.nimaz.storeshots

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.QuranStructureFixture
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import com.arshadshah.nimaz.presentation.screens.quran.QuranBrowseContent
import com.arshadshah.nimaz.presentation.screens.quran.QuranReaderScreen
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranHomeUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReadingMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Store screenshots: a Mushaf page mid-recitation, and Browse by juz. Real surahs and a real page
 * from the shipped content ([QuranStoreData]); real Madani pagination ([QuranStructureFixture]).
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = StoreShots.QUALIFIERS)
class QuranStoreShots(private val locale: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun locales() = StoreShots.locales()
    }

    @get:Rule(order = 0) val localeRule = StoreShots.localeRule(locale)
    @get:Rule(order = 1) val rule = createComponentComposeRule()

    private val surahs = QuranStoreData.surahs
    private val pagination = QuranStructureFixture.pagination

    @Test
    fun mushaf() {
        val page = QuranStoreData.page
        val reciting = page.first { it.surahNumber == 67 && it.ayahNumber == 2 }
        val mulk = surahs.first { it.number == 67 }
        val viewModel: QuranViewModel = mockk(relaxed = true) {
            every { readerState } returns MutableStateFlow(
                QuranReaderUiState(
                    readingMode = ReadingMode.PAGE,
                    ayahs = page,
                    title = mulk.nameTransliteration,
                    isLoading = false,
                    pageCache = mapOf(QuranStoreData.PAGE to page),
                    mushafScript = MushafScript.MADANI,
                    pagination = pagination,
                )
            )
            every { homeState } returns MutableStateFlow(QuranHomeUiState(surahs = surahs, pagination = pagination))
            // Recitation under way: the verse being recited is the one highlighted on the page.
            every { audioState } returns MutableStateFlow(
                AudioState(
                    isPlaying = true,
                    isActive = true,
                    currentAyahId = reciting.id,
                    currentSurahNumber = 67,
                    duration = 412_000L,
                    position = 31_000L,
                    currentTitle = mulk.nameTransliteration,
                    currentAyahIndex = 1,
                    totalAyahs = mulk.ayahCount,
                )
            )
        }
        StoreShots.content(rule) {
            QuranReaderScreen(pageNumber = QuranStoreData.PAGE, onNavigateBack = {}, viewModel = viewModel)
        }
        StoreShots.capture(rule, locale, "mushaf")
    }

    @Test
    fun browse() {
        val useCases: QuranUseCases = mockk(relaxed = true)
        val settings: SettingsRepository = mockk(relaxed = true)
        every { settings.quranMushafScript } returns MutableStateFlow("MADANI")
        every { useCases.getSurahList() } returns flowOf(surahs)
        coEvery { useCases.getMushafPagination(any()) } returns pagination
        coEvery { useCases.getJuzHeadings() } returns QuranStructureFixture.juzHeadings
        val viewModel = QuranBrowseViewModel(useCases, settings, RecordingTelemetry())
        StoreShots.content(rule) {
            val state by viewModel.state.collectAsState()
            QuranBrowseContent(
                state = state,
                onNavigateBack = {}, onNavigateToSurah = {}, onNavigateToJuz = {}, onNavigateToPage = {},
                onQueryChange = {}, onClearQuery = {},
            )
        }
        StoreShots.capture(rule, locale, "browse")
    }
}
