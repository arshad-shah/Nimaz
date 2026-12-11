package com.arshadshah.nimaz.domain.usecase

import com.arshadshah.nimaz.domain.model.AsmaUlHusna
import com.arshadshah.nimaz.domain.model.AsmaUnNabi
import com.arshadshah.nimaz.domain.model.NameCatalog
import com.arshadshah.nimaz.domain.model.NameSearchResult
import com.arshadshah.nimaz.domain.model.Prophet
import com.arshadshah.nimaz.domain.search.matchesFolded
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * The three name catalogues, searched as one.
 *
 * **Why this is a filter and not a query.** The other library sources are tens of thousands of
 * rows and are searched through the database. These three are 99 + 99 + 25, they are already
 * held in memory by whatever screen is showing them, and none of the repositories has a search
 * method to call — so a `LIKE` round trip would be slower than the filter and would need three
 * new DAO queries to exist first.
 *
 * The matched fields are the same ones the Names screen's own filter uses (`CatalogSource.
 * matches`), so a query typed into the Names search box and the same query typed into global
 * search find the same names. Both go through [matchesFolded] (C7): vowel marks, alef forms
 * and Latin diacritics are folded away on both sides, so الرحمن finds ٱلرَّحْمَٰنُ and
 * "rahman" finds "Ar-Raḥmān".
 */
class SearchNamesUseCase @Inject constructor(
    private val asmaUlHusna: AsmaUlHusnaUseCases,
    private val asmaUnNabi: AsmaUnNabiUseCases,
    private val prophets: ProphetUseCases,
) {

    suspend operator fun invoke(query: String): List<NameSearchResult> {
        val term = query.trim()
        if (term.isBlank()) return emptyList()
        return forTerms(listOf(term)).getValue(term)
    }

    /**
     * The matches for each of [terms], reading each catalogue **once** (C13).
     *
     * Library search runs a phrase pass and a pass per word, and each pass used to call
     * [invoke] — three catalogue reads per pass, up to sixty-three for a broad query, for 223
     * rows that do not change between passes.
     */
    suspend fun forTerms(terms: List<String>): Map<String, List<NameSearchResult>> {
        val wanted = terms.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty()) return emptyMap()
        val ulHusna = asmaUlHusna.getAllNames().first()
        val unNabi = asmaUnNabi.getAllNames().first()
        val prophetList = prophets.getAllProphets().first()
        return wanted.associateWith { term ->
            buildList {
                ulHusna.forEach { if (it.matches(term)) add(it.toResult()) }
                unNabi.forEach { if (it.matches(term)) add(it.toResult()) }
                prophetList.forEach { if (it.matches(term)) add(it.toResult()) }
            }
        }
    }
}

private fun AsmaUlHusna.matches(q: String) =
    matchesFolded(q, nameArabic, nameTransliteration, nameEnglish, meaning)

private fun AsmaUnNabi.matches(q: String) =
    matchesFolded(q, nameArabic, nameTransliteration, nameEnglish, meaning)

private fun Prophet.matches(q: String) =
    matchesFolded(q, nameArabic, nameTransliteration, nameEnglish, titleEnglish)

private fun AsmaUlHusna.toResult() = NameSearchResult(
    catalog = NameCatalog.ASMA_UL_HUSNA,
    id = id,
    arabic = nameArabic,
    transliteration = nameTransliteration,
    english = nameEnglish,
    meaning = meaning,
)

private fun AsmaUnNabi.toResult() = NameSearchResult(
    catalog = NameCatalog.ASMA_UN_NABI,
    id = id,
    arabic = nameArabic,
    transliteration = nameTransliteration,
    english = nameEnglish,
    meaning = meaning,
)

private fun Prophet.toResult() = NameSearchResult(
    catalog = NameCatalog.PROPHETS,
    id = id,
    arabic = nameArabic,
    transliteration = nameTransliteration,
    english = nameEnglish,
    // A prophet has no "meaning"; the title is the equivalent line of context.
    meaning = titleEnglish,
)
