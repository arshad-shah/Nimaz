package com.arshadshah.nimaz.domain.usecase

import com.arshadshah.nimaz.domain.model.AsmaUlHusna
import com.arshadshah.nimaz.domain.model.AsmaUnNabi
import com.arshadshah.nimaz.domain.model.MatchStrictness
import com.arshadshah.nimaz.domain.model.Prophet
import com.arshadshah.nimaz.domain.repository.AsmaUlHusnaRepository
import com.arshadshah.nimaz.domain.repository.AsmaUnNabiRepository
import com.arshadshah.nimaz.domain.repository.ProphetRepository
import com.arshadshah.nimaz.domain.repository.settings.FakeSearchSettings
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * How much one search reads (C13).
 *
 * Every pass — the phrase, then each word — loaded all three name catalogues again, and each
 * source's query ran after the previous one finished: a "Broad" five-word search was up to 105
 * reads in a row. The catalogues are 99 + 99 + 25 rows and do not change between passes, so a
 * search reads each of them once.
 */
class SearchLibraryUseCaseLoadsTest {

    private val asmaRepo = mockk<AsmaUlHusnaRepository>()
    private val nabiRepo = mockk<AsmaUnNabiRepository>()
    private val prophetRepo = mockk<ProphetRepository>()

    private val quranUseCases = mockk<QuranUseCases>(relaxed = true)
    private val hadithUseCases = mockk<HadithUseCases>(relaxed = true)
    private val duaUseCases = mockk<DuaUseCases>(relaxed = true)

    private fun searchNames() = SearchNamesUseCase(
        AsmaUlHusnaUseCases(
            getAllNames = GetAllAsmaUlHusnaUseCase(asmaRepo),
            getNameById = GetAsmaUlHusnaByIdUseCase(asmaRepo),
            toggleFavorite = ToggleAsmaUlHusnaFavoriteUseCase(asmaRepo),
            getFavorites = GetFavoriteAsmaUlHusnaUseCase(asmaRepo),
        ),
        AsmaUnNabiUseCases(
            getAllNames = GetAllAsmaUnNabiUseCase(nabiRepo),
            getNameById = GetAsmaUnNabiByIdUseCase(nabiRepo),
            toggleFavorite = ToggleAsmaUnNabiFavoriteUseCase(nabiRepo),
            getFavorites = GetFavoriteAsmaUnNabiUseCase(nabiRepo),
        ),
        ProphetUseCases(
            getAllProphets = GetAllProphetsUseCase(prophetRepo),
            getProphetById = GetProphetByIdUseCase(prophetRepo),
            toggleFavorite = ToggleProphetFavoriteUseCase(prophetRepo),
            getFavorites = GetFavoriteProphetsUseCase(prophetRepo),
        ),
    )

    private val rahman = AsmaUlHusna(
        id = 1, number = 1, nameArabic = "ٱلرَّحْمَٰنُ", nameTransliteration = "Ar-Raḥmān",
        nameEnglish = "The Most Merciful", meaning = "mercy", explanation = "",
        benefits = "", quranReferences = emptyList(), usageInDua = "",
        displayOrder = 1, isFavorite = false,
    )

    @Test
    fun `a multi-word search reads each name catalogue once`() = runTest {
        every { asmaRepo.getAllNames() } returns flowOf(listOf(rahman))
        every { nabiRepo.getAllNames() } returns flowOf(emptyList<AsmaUnNabi>())
        every { prophetRepo.getAllProphets() } returns flowOf(emptyList<Prophet>())
        every { quranUseCases.searchQuran(any(), any(), any()) } returns flowOf(emptyList())
        every { quranUseCases.getSurahList.search(any(), any()) } returns flowOf(emptyList())
        every { hadithUseCases.searchHadiths(any(), any()) } returns flowOf(emptyList())
        every { duaUseCases.searchDuas(any(), any()) } returns flowOf(emptyList())

        val useCase = SearchLibraryUseCase(
            quranUseCases, hadithUseCases, duaUseCases, searchNames(),
            ObserveSearchPreferencesUseCase(FakeSearchSettings(strictness = MatchStrictness.BROAD.name)),
        )

        // The phrase, every word at once, and four words: six passes.
        val results = useCase("mercy patience gratitude forgiveness")

        verify(exactly = 1) { asmaRepo.getAllNames() }
        verify(exactly = 1) { nabiRepo.getAllNames() }
        verify(exactly = 1) { prophetRepo.getAllProphets() }
        // ...and the names still match, word by word.
        assertThat(results.names.map { it.id }).containsExactly(1)
    }

    @Test
    fun `the passes' database reads run together, not one after another`() = runTest {
        every { asmaRepo.getAllNames() } returns flowOf(emptyList<AsmaUlHusna>())
        every { nabiRepo.getAllNames() } returns flowOf(emptyList<AsmaUnNabi>())
        every { prophetRepo.getAllProphets() } returns flowOf(emptyList<Prophet>())
        // Each Qur'an read waits until all four passes (the phrase, every word at once, and each
        // word) have started theirs. Run in series, the first would wait forever and the timeout
        // below would fire.
        var started = 0
        val allStarted = CompletableDeferred<Unit>()
        every { quranUseCases.searchQuran(any(), any(), any()) } answers {
            flow {
                if (++started == 4) allStarted.complete(Unit)
                allStarted.await()
                emit(emptyList())
            }
        }
        every { quranUseCases.getSurahList.search(any(), any()) } returns flowOf(emptyList())
        every { hadithUseCases.searchHadiths(any(), any()) } returns flowOf(emptyList())
        every { duaUseCases.searchDuas(any(), any()) } returns flowOf(emptyList())
        val useCase = SearchLibraryUseCase(
            quranUseCases, hadithUseCases, duaUseCases, searchNames(),
            ObserveSearchPreferencesUseCase(FakeSearchSettings(strictness = MatchStrictness.BROAD.name)),
        )

        withTimeout(5_000) { useCase("patience hardship") }

        assertThat(started).isEqualTo(4)
    }

    @Test
    fun `pasted vocalised Arabic splits into whole words (C10)`() {
        // Vowel marks are not letters to a regex, so the word splitter cut at every one and
        // the per-word passes searched for fragments.
        assertThat(SearchLibraryUseCase.tokenize("ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"))
            .containsExactly("ٱلرَّحْمَٰنِ", "ٱلرَّحِيمِ")
    }

    @Test
    fun `unvocalised Arabic and English still split as before`() {
        assertThat(SearchLibraryUseCase.tokenize("الرحمن الرحيم")).containsExactly("الرحمن", "الرحيم")
        assertThat(SearchLibraryUseCase.tokenize("patience in hardship")).containsExactly("patience", "hardship")
    }
}
