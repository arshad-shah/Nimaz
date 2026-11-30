package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.QuranStructureFixture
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
 * Browse over the whole Qur'an, checked against the shipped content database's own page and
 * juz columns (via [QuranStructureFixture]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuranBrowseFullQuranTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun loaded(): QuranBrowseViewModel {
        val useCases: QuranUseCases = mockk(relaxed = true)
        val settings: SettingsRepository = mockk(relaxed = true)
        every { settings.quranMushafScript } returns MutableStateFlow("MADANI")
        every { useCases.getSurahList() } returns flowOf(QuranStructureFixture.surahs)
        coEvery { useCases.getMushafPagination(any()) } returns QuranStructureFixture.pagination
        return QuranBrowseViewModel(useCases, settings, RecordingTelemetry())
    }

    @Test
    fun `every surah's juz span matches the database`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        val actual = (1..114).map { it to vm.state.value.juzSpans[it] }
        val expected = QuranStructureFixture.expectedSurahSpans.map { it.surahNumber to it.juz }
        assertThat(actual).containsExactlyElementsIn(expected).inOrder()
    }

    @Test
    fun `a page query lists every surah printed on that page, for all 604 pages`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        val wrong = (1..604).mapNotNull { page ->
            vm.onEvent(QuranBrowseEvent.QueryChanged("page $page"))
            val listed = vm.state.value.rows.map { it.number }
            val expected = QuranStructureFixture.expectedSurahSpans
                .filter { page in it.pages }
                .map { it.surahNumber }
            "page $page: listed $listed, printed $expected".takeIf { listed != expected }
        }

        assertThat(wrong).isEmpty()
    }

    @Test
    fun `all 30 juz appear in the list exactly once, at the right surah and verse`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        val entries = com.arshadshah.nimaz.presentation.screens.quran.browseEntries(vm.state.value)
        // (juz, surah, verse) for every juz the list shows, wherever it shows it.
        val shown = entries.flatMap { entry ->
            when (entry) {
                is com.arshadshah.nimaz.presentation.screens.quran.BrowseEntry.JuzHeading ->
                    listOf(Triple(entry.juz, entry.beforeSurah, 1))

                is com.arshadshah.nimaz.presentation.screens.quran.BrowseEntry.SurahCard ->
                    entry.juzInside.map { Triple(it.juz, it.surahNumber, it.ayahNumber) }
                        .onEach { assertThat(it.second).isEqualTo(entry.surah.number) }
            }
        }

        assertThat(shown.map { it.first }).containsExactlyElementsIn(1..30).inOrder()
        assertThat(shown).containsExactlyElementsIn(
            QuranStructureFixture.expectedJuzStarts.map { Triple(it.juz, it.surahNumber, it.ayahNumber) }
        ).inOrder()
        // And every surah has its card, once.
        assertThat(
            entries.filterIsInstance<com.arshadshah.nimaz.presentation.screens.quran.BrowseEntry.SurahCard>()
                .map { it.surah.number }
        ).containsExactlyElementsIn(1..114).inOrder()
    }

    @Test
    fun `every surah's page span matches the database`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        val actual = (1..114).map { it to vm.state.value.surahSpans[it]?.pages }
        val expected = QuranStructureFixture.expectedSurahSpans.map { it.surahNumber to it.pages }
        assertThat(actual).containsExactlyElementsIn(expected).inOrder()
    }
}
