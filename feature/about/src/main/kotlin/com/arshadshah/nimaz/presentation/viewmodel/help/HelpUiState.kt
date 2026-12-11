package com.arshadshah.nimaz.presentation.viewmodel.help

import com.arshadshah.nimaz.domain.model.HelpSearchResult
import com.arshadshah.nimaz.domain.model.HelpTopic
import com.arshadshah.nimaz.presentation.viewmodel.UiError

data class HelpHomeUiState(
    val topics: List<HelpTopic> = emptyList(),
    val query: String = "",
    val results: List<HelpSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val isLoading: Boolean = true,
    val error: UiError? = null
)

/**
 * One help document — a topic or a guide — as its screen sees it.
 *
 * A null [content] with no [error] once loading is over means the document is genuinely absent;
 * the screen tells the two apart by checking [error] first.
 */
data class HelpDocumentUiState<T : Any>(
    val content: T? = null,
    val isLoading: Boolean = true,
    val error: UiError? = null
)
