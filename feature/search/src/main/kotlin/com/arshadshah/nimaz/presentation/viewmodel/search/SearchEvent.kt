package com.arshadshah.nimaz.presentation.viewmodel.search

sealed interface SearchEvent {
    data class UpdateQuery(val query: String) : SearchEvent
    data class SetFilter(val filter: SearchFilter) : SearchEvent

    /**
     * The scope the route opened this screen with (Duas → search is [SearchFilter.DUA]). Applied
     * once per screen entry: the screen re-sends it each time its composition is rebuilt — on
     * Back from a result, on rotation — and by then the reader may have chosen another (#719).
     */
    data class ApplyEntryFilter(val filter: SearchFilter) : SearchEvent
    data class SelectRecentSearch(val query: String) : SearchEvent
    data class RemoveRecentSearch(val query: String) : SearchEvent
    data object ExecuteSearch : SearchEvent
    data object ClearSearch : SearchEvent
    data object ClearRecentSearches : SearchEvent

    /**
<<<<<<< HEAD
     * Add matches for the AI's related search terms to the results list, after the user's own
     * keyword hits and de-duplicated against them (#729). Emitted by the Search screen after an
     * AI answer; [question] is the question answered, and terms for a question the user has
     * since edited are dropped. Purely local — no network call; the terms came with the answer.
     */
    data class ApplyAiTerms(val terms: List<String>, val question: String = "") : SearchEvent
=======
     * Replace the results list with matches for the AI's related search terms.
     * Emitted by the Search screen after an AI answer, so the list reflects what
     * the AI judged relevant. Purely local — no network call; the terms came
     * with the answer. [answerSeq] is [com.arshadshah.nimaz.presentation.viewmodel.ai.AskUiState.answerSeq]:
     * each answer's terms are applied once, however often the screen re-sends them (#719).
     */
    data class ApplyAiTerms(val terms: List<String>, val answerSeq: Int = 0) : SearchEvent
>>>>>>> fix/filters-worship
}
