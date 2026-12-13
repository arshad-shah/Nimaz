package com.arshadshah.nimaz.presentation.viewmodel.ai

data class AskUiState(
    val aiEnabled: Boolean = false,
    val hintDismissed: Boolean = false,
    val question: String = "",
    val recentQuestions: List<String> = emptyList(),
    val phase: AskPhase = AskPhase.Idle,
    /**
     * The AI's related search terms for the most recent answer. The Search
     * screen drives its results list from these (same single call — no extra
     * round-trip), so the list dynamically reflects what the AI judged relevant.
     */
    val relatedTerms: List<String> = emptyList(),
    /**
     * Counts answers, so the Search screen can tell a fresh answer's [relatedTerms] from the
     * same ones re-sent when its composition is rebuilt (#719) — two answers can share terms.
     */
    val answerSeq: Int = 0,
) {
    /**
     * The answer on screen is for a question that has since been edited (C9) — reading the
     * answer to one question over the results for another. Shown as out of date, with Ask again.
     */
    val isAnswerStale: Boolean
        get() = (phase as? AskPhase.Answer)?.question
            ?.let { answered -> answered.isNotEmpty() && question.trim() != answered }
            ?: false
}
