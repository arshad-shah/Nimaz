package com.arshadshah.nimaz.presentation.viewmodel.content

data class CatalogListState<T>(
    val items: List<T> = emptyList(),
    val favorites: List<T> = emptyList(),
    val filteredItems: List<T> = emptyList(),
    val isLoading: Boolean = true,
    val searchQuery: String = "",
)

data class CatalogDetailState<T>(
    val item: T? = null,
    val isLoading: Boolean = true,
    /**
     * The read finished and there is no such entry — a bad link, or one a content update
     * removed (C12). The screen says so instead of spinning forever.
     */
    val notFound: Boolean = false,
    /** The read itself failed; the screen offers to try again (C12). */
    val failed: Boolean = false,
)
