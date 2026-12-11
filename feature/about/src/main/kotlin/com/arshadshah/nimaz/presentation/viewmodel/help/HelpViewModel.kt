package com.arshadshah.nimaz.presentation.viewmodel.help

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.repository.settings.AppSettings
import com.arshadshah.nimaz.domain.usecase.HelpUseCases
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * Help home: the topic grid and search.
 *
 * A topic and a guide each have their own ViewModel ([HelpTopicViewModel], [HelpGuideViewModel]),
 * because each is its own destination. This one used to serve all three, so every topic or guide
 * opened also ran the topic-list query and the search pipeline for a grid nobody was looking at,
 * and one `Retry` event had to work out which of three surfaces had failed.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class HelpViewModel @Inject constructor(
    private val useCases: HelpUseCases,
    appSettings: AppSettings,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val language: Flow<String> = appSettings.helpLanguage(telemetry)

    private val query = MutableStateFlow("")

    /**
     * Bumped by [HelpEvent.Retry] to re-run the topics load. `language` is a preference, so when it
     * has not changed there is nothing to re-emit — without the tick a retry would do nothing.
     */
    private val retries = MutableStateFlow(0)

    private val _homeState = MutableStateFlow(HelpHomeUiState())
    val homeState: StateFlow<HelpHomeUiState> = _homeState.asStateFlow()

    init {
        // Topics re-resolve when the app language changes — or when a retry is asked for.
        launchSafely(telemetry, HELP_DOMAIN, "launch") {
            combine(language, retries) { lang, _ -> lang }
                .flatMapLatest { lang ->
                    // Guarded INSIDE flatMapLatest. Flow.catch completes the flow it is
                    // applied to, so catching outside ended the whole chain on the first
                    // transient failure and Help stayed empty for the ViewModel's life.
                    useCases.getTopics(lang)
                        .catchAndReport(telemetry, HELP_DOMAIN, "load_topics") { throwable ->
                            _homeState.update {
                                it.copy(
                                    isLoading = false,
                                    error = UiError(
                                        message = R.string.help_topics_load_failed,
                                        details = throwable.message,
                                    ),
                                )
                            }
                        }
                }
                .collect { topics ->
                    _homeState.update {
                        it.copy(topics = topics, isLoading = false, error = null)
                    }
                }
        }
        // Search results, debounced.
        launchSafely(telemetry, HELP_DOMAIN, "launch") {
            combine(query.debounce(SEARCH_DEBOUNCE_MS), language) { q, lang -> q to lang }
                .flatMapLatest { (q, lang) ->
                    if (q.isBlank()) {
                        flowOf(q to emptyList())
                    } else {
                        // Logged here, post-debounce: HelpScreen wires Search to
                        // onQueryChange, so logging in onEvent counted keystrokes.
                        // Length only — the query itself never reaches analytics.
                        telemetry.search(HELP_DOMAIN, q.trim().length)
                        useCases.search(q, lang)
                            .catchAndReport(telemetry, HELP_DOMAIN, "search") { emit(emptyList()) }
                            .map { results -> q to results }
                    }
                }
                .collect { (searchedQuery, results) ->
                    // isSearching is derived from the query these results are FOR, not from
                    // query.value at emission time — those are different flows and could
                    // disagree, rendering results under an already-cleared search box.
                    _homeState.update {
                        it.copy(results = results, isSearching = searchedQuery.isNotBlank())
                    }
                }
        }
    }

    fun onEvent(event: HelpEvent) {
        when (event) {
            is HelpEvent.Search -> {
                query.value = event.query
                _homeState.update { it.copy(query = event.query) }
            }

            HelpEvent.Retry -> {
                _homeState.update { it.copy(isLoading = true, error = null) }
                retries.update { it + 1 }
            }
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 200L
    }
}
