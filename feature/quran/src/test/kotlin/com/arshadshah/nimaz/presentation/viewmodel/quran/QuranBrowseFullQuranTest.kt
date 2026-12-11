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
        coEvery { useCases.getJuzHeadings() } returns QuranStructureFixture.juzHeadings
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
    fun `the list is the 30 juz in order, 135 rows, every surah's full row once`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        val sections = vm.state.value.sections
        assertThat(sections.map { it.juz }).containsExactlyElementsIn(1..30).inOrder()
        val rows = sections.flatMap { it.segments }
        assertThat(rows).hasSize(135)
        assertThat(rows.filter { it.opensSurah }.map { it.surahNumber })
            .containsExactlyElementsIn(1..114).inOrder()
        // The juz each opens at is the juz the database says it opens at.
        assertThat(sections.map { Triple(it.juz, it.segments.first().surahNumber, it.segments.first().firstAyah) })
            .containsExactlyElementsIn(
                QuranStructureFixture.expectedJuzStarts.map { Triple(it.juz, it.surahNumber, it.ayahNumber) }
            ).inOrder()
        assertThat(sections.map { it.openingWords }).doesNotContain("")
    }

    @Test
    fun `a juz query shows that juz alone, whole`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        (1..30).forEach { juz ->
            vm.onEvent(QuranBrowseEvent.QueryChanged("juz $juz"))
            val sections = vm.state.value.sections
            assertThat(sections.map { it.juz }).containsExactly(juz)
            assertThat(sections.single().firstAyahId)
                .isEqualTo(QuranStructureFixture.juzRows[juz - 1].startAyahId)
        }
    }

    @Test
    fun `a page query shows the juz holding that page, with the rows printed on it`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        val wrong = (1..604).mapNotNull { page ->
            vm.onEvent(QuranBrowseEvent.QueryChanged("page $page"))
            val sections = vm.state.value.sections
            val juz = sections.map { it.juz }
            // The juz whose verses (`juzs` table) share any verse with the page (`ayahs.page`).
            val onPage = QuranStructureFixture.pageRanges.first { it.page == page }
            val expectedJuz = QuranStructureFixture.juzRows
                .filter { it.startAyahId <= onPage.maxAyahId && it.endAyahId >= onPage.minAyahId }
                .map { it.juz }
            val surahs = sections.flatMap { s -> s.segments.map { it.surahNumber } }.distinct()
            val printed = QuranStructureFixture.expectedSurahSpans.filter { page in it.pages }.map { it.surahNumber }
            "page $page: juz $juz (expected $expectedJuz), surahs $surahs (printed $printed)"
                .takeIf { juz != expectedJuz || surahs != printed || sections.any { s -> s.segments.any { page !in it.pages } } }
        }

        assertThat(wrong).isEmpty()
    }

    @Test
    fun `a surah number shows that surah's rows under each juz it runs through`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        vm.onEvent(QuranBrowseEvent.QueryChanged("2"))

        val sections = vm.state.value.sections
        assertThat(sections.map { it.juz }).containsExactly(1, 2, 3).inOrder()
        assertThat(sections.map { s -> s.segments.map { Triple(it.surahNumber, it.firstAyah, it.lastAyah) } })
            .containsExactly(
                listOf(Triple(2, 1, 141)),
                listOf(Triple(2, 142, 252)),
                listOf(Triple(2, 253, 286)),
            ).inOrder()
    }

    @Test
    fun `a name that matches nothing leaves no sections`() = runTest {
        val vm = loaded()
        advanceUntilIdle()

        vm.onEvent(QuranBrowseEvent.QueryChanged("zzzz"))

        assertThat(vm.state.value.sections).isEmpty()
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
