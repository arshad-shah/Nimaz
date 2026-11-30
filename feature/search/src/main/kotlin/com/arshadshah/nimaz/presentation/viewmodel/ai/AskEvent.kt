package com.arshadshah.nimaz.presentation.viewmodel.ai

sealed interface AskEvent {
    data class UpdateQuestion(val question: String) : AskEvent
    data object Submit : AskEvent
    data object Clear : AskEvent
    data object DismissHint : AskEvent
    data class SelectRecent(val question: String) : AskEvent
    /** Forget one remembered question — the recent list's remove button (C8). */
    data class RemoveRecentQuestion(val question: String) : AskEvent
    /** Forget every remembered question — the recent list's Clear (C8). */
    data object ClearRecentQuestions : AskEvent
}
