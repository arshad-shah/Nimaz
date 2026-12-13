package com.arshadshah.nimaz.presentation.viewmodel.search

sealed interface SearchEvent {
    data class UpdateQuery(val query: String) : SearchEvent
    data class SetFilter(val filter: SearchFilter) : SearchEvent
    data class SelectRecentSearch(val query: String) : SearchEvent
    data class RemoveRecentSearch(val query: String) : SearchEvent
    data object ExecuteSearch : SearchEvent
    data object ClearSearch : SearchEvent
    data object ClearRecentSearches : SearchEvent

    /**
     * Add matches for the AI's related search terms to the results list, after the user's own
     * keyword hits and de-duplicated against them (#729). Emitted by the Search screen after an
     * AI answer; [question] is the question answered, and terms for a question the user has
     * since edited are dropped. Purely local — no network call; the terms came with the answer.
     */
    data class ApplyAiTerms(val terms: List<String>, val question: String = "") : SearchEvent
}
