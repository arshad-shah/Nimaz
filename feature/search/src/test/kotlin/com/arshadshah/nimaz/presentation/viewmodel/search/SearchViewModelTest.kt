package com.arshadshah.nimaz.presentation.viewmodel.search

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.LibrarySearchResults
import com.arshadshah.nimaz.domain.model.QuranSearchResult
import com.arshadshah.nimaz.domain.model.SearchType
import com.arshadshah.nimaz.domain.model.UnifiedSearchResult
import com.arshadshah.nimaz.domain.model.LibrarySource
import com.arshadshah.nimaz.domain.repository.settings.FakeSearchSettings
import com.arshadshah.nimaz.domain.usecase.ObserveSearchPreferencesUseCase
import com.arshadshah.nimaz.domain.usecase.SearchLibraryUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private lateinit var searchLibrary: SearchLibraryUseCase

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        searchLibrary = mockk()
        coEvery { searchLibrary.invoke(any(), any()) } returns LibrarySearchResults.EMPTY
        coEvery { searchLibrary.byTerms(any(), any()) } returns LibrarySearchResults.EMPTY
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(settings: FakeSearchSettings = FakeSearchSettings()) =
        SearchViewModel(
            searchLibrary,
            ObserveSearchPreferencesUseCase(settings),
            RecordingTelemetry(),
        )

    @Test
    fun `typing a query runs the search without pressing enter`() = runTest {
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("noor"))
        advanceUntilIdle()
        // The search must have executed off the query change alone — no ExecuteSearch event.
        coVerify { searchLibrary.invoke("noor", any()) }
    }

    @Test
    fun `a non-blank query marks the state as searching before results arrive`() = runTest {
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("noor"))
        // Synchronously (before the debounce/search runs) the state must read as searching,
        // so the screen's empty state can't flash "no results" prematurely.
        assertThat(vm.searchState.value.isSearching).isTrue()
    }

    @Test
    fun `rapid typing debounces to a single search for the final query`() = runTest {
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("n"))
        vm.onEvent(SearchEvent.UpdateQuery("no"))
        vm.onEvent(SearchEvent.UpdateQuery("noor"))
        advanceUntilIdle()
        coVerify(exactly = 1) { searchLibrary.invoke("noor", any()) }
        coVerify(exactly = 0) { searchLibrary.invoke("n", any()) }
        coVerify(exactly = 0) { searchLibrary.invoke("no", any()) }
    }

    @Test
    fun `clearing the query stops searching and empties results`() = runTest {
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("noor"))
        advanceUntilIdle()
        vm.onEvent(SearchEvent.UpdateQuery(""))
        advanceUntilIdle()
        assertThat(vm.searchState.value.isSearching).isFalse()
        assertThat(vm.searchState.value.filteredResults).isEmpty()
    }

    @Test
    fun `AI terms run through the smart search`() = runTest {
        val vm = viewModel()
        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("patience", " sabr ", "")))
        advanceUntilIdle()
        coVerify { searchLibrary.byTerms(listOf("patience", "sabr"), any()) }
    }

<<<<<<< HEAD
    private fun ayah(id: Int) = QuranSearchResult(
        ayah = mockk<Ayah> { every { this@mockk.id } returns id },
        surahName = "",
        matchedText = "",
        searchType = SearchType.entries.first(),
    )

    private fun shownKeys(vm: SearchViewModel) =
        vm.searchState.value.filteredResults.map(UnifiedSearchResult::key)

    // #729: the AI's related terms used to *replace* the list, cancelling the keyword search —
    // so "2:255" showed Ayat al-Kursi, then the terms arrived and it was gone.
    @Test
    fun `AI terms add to the user's own keyword hits rather than replacing them`() = runTest {
        coEvery { searchLibrary.invoke("2:255", any()) } returns
            LibrarySearchResults(quran = listOf(ayah(262)))
        coEvery { searchLibrary.byTerms(any(), any()) } returns
            LibrarySearchResults(quran = listOf(ayah(1), ayah(262), ayah(2)))
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("2:255"))
        advanceUntilIdle()

        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("throne verse"), question = "2:255"))
        advanceUntilIdle()

        // The exact hit stays first; the AI's suggestions follow, once each.
        assertThat(shownKeys(vm)).containsExactly("quran:262", "quran:1", "quran:2").inOrder()
    }

    @Test
    fun `AI terms that arrive mid-debounce do not cancel the keyword search`() = runTest {
        coEvery { searchLibrary.invoke("2:255", any()) } returns
            LibrarySearchResults(quran = listOf(ayah(262)))
        coEvery { searchLibrary.byTerms(any(), any()) } returns
            LibrarySearchResults(quran = listOf(ayah(1)))
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("2:255"))
        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("throne verse"), question = "2:255"))
        advanceUntilIdle()

        assertThat(shownKeys(vm)).containsExactly("quran:262", "quran:1").inOrder()
    }

    @Test
    fun `AI terms for a question the user has since edited are dropped`() = runTest {
        coEvery { searchLibrary.invoke("2:255", any()) } returns
            LibrarySearchResults(quran = listOf(ayah(262)))
        coEvery { searchLibrary.byTerms(any(), any()) } returns
            LibrarySearchResults(quran = listOf(ayah(1)))
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("2:255"))
        advanceUntilIdle()

        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("patience"), question = "sabr"))
        advanceUntilIdle()

        assertThat(shownKeys(vm)).containsExactly("quran:262")
    }

    @Test
    fun `a new query drops the previous question's AI hits`() = runTest {
        coEvery { searchLibrary.invoke("2:255", any()) } returns
            LibrarySearchResults(quran = listOf(ayah(262)))
        coEvery { searchLibrary.invoke("noor", any()) } returns
            LibrarySearchResults(quran = listOf(ayah(2826)))
        coEvery { searchLibrary.byTerms(any(), any()) } returns
            LibrarySearchResults(quran = listOf(ayah(1)))
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("2:255"))
        advanceUntilIdle()
        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("throne verse"), question = "2:255"))
        advanceUntilIdle()

        vm.onEvent(SearchEvent.UpdateQuery("noor"))
        advanceUntilIdle()

        assertThat(shownKeys(vm)).containsExactly("quran:2826")
=======
    // ── route-scoped input is applied once per entry (#719) ───────────────────
    // The screen sends both from composition-keyed effects, and the composition is rebuilt on
    // Back from a result and on rotation while this ViewModel lives on.

    @Test
    fun `the route's filter is applied once, not again on re-entry`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(SearchEvent.ApplyEntryFilter(SearchFilter.DUA))
        assertThat(vm.searchState.value.selectedFilter).isEqualTo(SearchFilter.DUA)

        vm.onEvent(SearchEvent.SetFilter(SearchFilter.ALL))
        // Back from a hadith result: the screen's effect runs again.
        vm.onEvent(SearchEvent.ApplyEntryFilter(SearchFilter.DUA))
        advanceUntilIdle()

        assertThat(vm.searchState.value.selectedFilter).isEqualTo(SearchFilter.ALL)
    }

    @Test
    fun `an AI answer's terms are not re-applied over a newer typed query`() = runTest {
        val vm = viewModel()
        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("sabr"), answerSeq = 1))
        advanceUntilIdle()
        vm.onEvent(SearchEvent.UpdateQuery("patience"))
        advanceUntilIdle()

        // Back from a result: the screen's effect re-sends the same answer's terms.
        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("sabr"), answerSeq = 1))
        advanceUntilIdle()

        coVerify(exactly = 1) { searchLibrary.byTerms(listOf("sabr"), any()) }
    }

    @Test
    fun `a new answer's terms are applied even when they repeat the last`() = runTest {
        val vm = viewModel()
        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("sabr"), answerSeq = 1))
        advanceUntilIdle()
        vm.onEvent(SearchEvent.ApplyAiTerms(listOf("sabr"), answerSeq = 2))
        advanceUntilIdle()

        coVerify(exactly = 2) { searchLibrary.byTerms(listOf("sabr"), any()) }
>>>>>>> fix/filters-worship
    }

    /**
     * The count beside the results must be a count *of the results*. It reported
     * `filteredResults.size` while four sibling fields reported the unfiltered per-corpus
     * sizes, so narrowing to HADITH left a "40" from the Qur'an list sitting next to a list
     * of 3. Those four fields are gone; this pins the one that is left to the filtered list.
     */
    @Test
    fun `the result count follows the active filter`() = runTest {
        coEvery { searchLibrary.invoke(any(), any()) } returns LibrarySearchResults(
            quran = List(40) { mockk() },
            hadith = List(3) { mockk() },
        )
        val vm = viewModel()
        vm.onEvent(SearchEvent.UpdateQuery("noor"))
        advanceUntilIdle()
        assertThat(vm.statsState.value.totalResults).isEqualTo(43)

        vm.onEvent(SearchEvent.SetFilter(SearchFilter.HADITH))
        assertThat(vm.statsState.value.totalResults).isEqualTo(3)
        assertThat(vm.searchState.value.filteredResults).hasSize(3)
    }

    // ── the stored default scope ──────────────────────────────────────────────

    @Test
    fun `search opens on the filter the user made their default`() = runTest {
        val vm = viewModel(FakeSearchSettings(defaultScope = LibrarySource.HADITH.name))
        advanceUntilIdle()

        assertThat(vm.searchState.value.selectedFilter).isEqualTo(SearchFilter.HADITH)
    }

    @Test
    fun `no stored default leaves search on everything`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.searchState.value.selectedFilter).isEqualTo(SearchFilter.ALL)
    }

    @Test
    fun `a filter chosen on this screen wins over the stored default`() = runTest {
        // The preference is read asynchronously, so this is the race: opening search *from*
        // duas passes an initial filter, and the settings value must not land on top of it.
        // "Search duas", said now, beats "usually start on hadith", said once in settings.
        val vm = viewModel(FakeSearchSettings(defaultScope = LibrarySource.HADITH.name))
        vm.onEvent(SearchEvent.SetFilter(SearchFilter.DUA))
        advanceUntilIdle()

        assertThat(vm.searchState.value.selectedFilter).isEqualTo(SearchFilter.DUA)
    }
}
