package com.arshadshah.nimaz.presentation.viewmodel.help

sealed interface HelpEvent {
    data class Search(val query: String) : HelpEvent

    /** Re-runs the topic list after it failed. */
    data object Retry : HelpEvent
}

sealed interface HelpDocumentEvent {
    /** Re-runs the document's load after it failed. */
    data object Retry : HelpDocumentEvent
}
