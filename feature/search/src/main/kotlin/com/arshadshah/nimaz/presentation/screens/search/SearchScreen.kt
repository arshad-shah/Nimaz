package com.arshadshah.nimaz.presentation.screens.search

import androidx.compose.foundation.background
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.CitationId
import com.arshadshah.nimaz.domain.model.ContentTarget
import com.arshadshah.nimaz.domain.model.NameCatalog
import com.arshadshah.nimaz.domain.model.Proof
import com.arshadshah.nimaz.domain.model.ProofSource
import com.arshadshah.nimaz.domain.model.TranslationLanguage
import com.arshadshah.nimaz.domain.model.UnifiedSearchResult
import com.arshadshah.nimaz.domain.search.ArabicSearchNormaliser
import com.arshadshah.nimaz.domain.search.isArabicScript
import com.arshadshah.nimaz.domain.search.looksLikeUrdu
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeShape
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWell
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWellSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownChoiceList
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownChoiceRow
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownMenu
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingVariant
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazSearchBar
import com.arshadshah.nimaz.presentation.theme.asArabicLabel
import com.arshadshah.nimaz.presentation.theme.asTranslationText
import com.arshadshah.nimaz.presentation.viewmodel.ai.AskEvent
import com.arshadshah.nimaz.presentation.viewmodel.ai.AskPhase
import com.arshadshah.nimaz.presentation.viewmodel.ai.AskViewModel
import com.arshadshah.nimaz.presentation.viewmodel.search.SearchEvent
import com.arshadshah.nimaz.presentation.viewmodel.search.SearchFilter
import com.arshadshah.nimaz.presentation.viewmodel.search.SearchViewModel
import com.arshadshah.nimaz.presentation.viewmodel.search.accepts
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onNavigateBack: () -> Unit,
    onNavigateToQuranAyah: (Int, Int) -> Unit,
    onNavigateToSurah: (Int) -> Unit,
    onNavigateToHadith: (String, String) -> Unit,
    onNavigateToDua: (String) -> Unit,
    onNavigateToName: (NameCatalog, Int) -> Unit,
    initialFilter: SearchFilter? = null,
    enableAsk: Boolean = false,
    onNavigateToSearchSettings: () -> Unit = {},
    onNavigateToProof: (ContentTarget) -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel(),
    askViewModel: AskViewModel = hiltViewModel(),
) {
    val state by viewModel.searchState.collectAsStateWithLifecycle()
    val statsState by viewModel.statsState.collectAsStateWithLifecycle()
    val askState by askViewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    // Scope the search (e.g. to duas) when launched from a section screen. This effect re-runs
    // on Back and rotation; the ViewModel applies the entry filter once (#719).
    LaunchedEffect(initialFilter) {
        if (initialFilter != null) {
            viewModel.onEvent(SearchEvent.ApplyEntryFilter(initialFilter))
        }
    }

<<<<<<< HEAD
    // When the AI answers it also returns related search terms — add what they find to the
    // results list, after the user's own keyword hits (#729), with no extra call. The answered
    // question travels with them so terms for an edited question are dropped. Only on global
    // search with AI enabled.
    LaunchedEffect(askState.relatedTerms) {
        if (enableAsk && askState.relatedTerms.isNotEmpty()) {
            val answered = (askState.phase as? AskPhase.Answer)?.question.orEmpty()
            viewModel.onEvent(SearchEvent.ApplyAiTerms(askState.relatedTerms, answered))
=======
    // When the AI answers it also returns related search terms — drive the
    // results list from them so the list dynamically shows what the AI judged
    // relevant (no extra call). Only on global search with AI enabled.
    // Keyed on the answer, and applied once per answer by the ViewModel (#719).
    LaunchedEffect(askState.answerSeq, askState.relatedTerms) {
        if (enableAsk && askState.relatedTerms.isNotEmpty()) {
            viewModel.onEvent(SearchEvent.ApplyAiTerms(askState.relatedTerms, askState.answerSeq))
>>>>>>> fix/filters-worship
        }
    }

    val askEnabled = enableAsk && askState.aiEnabled
    val answerPhase = if (enableAsk) askState.phase as? AskPhase.Answer else null
    var filterMenuExpanded by remember { mutableStateOf(false) }
    val filterLabels = mapOf(
        SearchFilter.ALL to stringResource(R.string.all),
        SearchFilter.QURAN to stringResource(R.string.quran),
        SearchFilter.HADITH to stringResource(R.string.hadith),
        SearchFilter.DUA to stringResource(R.string.duas),
        SearchFilter.NAMES to stringResource(R.string.names_title),
    )

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.search_title),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (state.query.isNotEmpty() || answerPhase != null) {
                        Box {
                            NimazIconButton(
                                icon = Icons.Default.FilterList,
                                onClick = { filterMenuExpanded = true },
                                contentDescription = stringResource(R.string.cd_filter),
                                style = if (state.selectedFilter != SearchFilter.ALL) {
                                    NimazIconButtonStyle.FILLED_TONAL
                                } else {
                                    NimazIconButtonStyle.STANDARD
                                },
                                modifier = Modifier.semantics {
                                    stateDescription = filterLabels.getValue(state.selectedFilter)
                                },
                            )
                            NimazDropdownMenu(
                                expanded = filterMenuExpanded,
                                onDismissRequest = { filterMenuExpanded = false },
                            ) {
                                NimazDropdownChoiceList(items = SearchFilter.entries) { filter ->
                                    val count = state.allResults.count { filter.accepts(it) }
                                    val name = filterLabels.getValue(filter)
                                    NimazDropdownChoiceRow(
                                        text = if (count > 0) "$name  $count" else name,
                                        selected = state.selectedFilter == filter,
                                        onClick = {
                                            filterMenuExpanded = false
                                            viewModel.onEvent(SearchEvent.SetFilter(filter))
                                        },
                                    )
                                }
                            }
                        }
                    }
                    NimazIconButton(
                        icon = Icons.Default.Tune,
                        onClick = onNavigateToSearchSettings,
                        contentDescription = stringResource(R.string.search_settings),
                    )
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // The search bar stays pinned above the list; the source filter is
            // available from the top bar without taking a row of result space.
            // A single bar drives both keyword search and
            // — when the user has opted into AI answers on global search — the
            // "Ask with Proof" question: keyword results update as-you-type, the
            // AI ask fires only from the Ask pill / IME action.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
            ) {
                NimazSearchBar(
                    query = state.query,
                    onQueryChange = {
                        viewModel.onEvent(SearchEvent.UpdateQuery(it))
                        // Keep the AI question in sync so a submit uses the current text;
                        // emptying the bar also clears any lingering AI answer.
                        if (enableAsk) {
                            if (it.isBlank()) askViewModel.onEvent(AskEvent.Clear)
                            else askViewModel.onEvent(AskEvent.UpdateQuestion(it))
                        }
                    },
                    placeholder = stringResource(
                        if (askEnabled) R.string.search_or_ask_placeholder
                        else R.string.search_placeholder
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    showClearButton = state.query.isNotEmpty(),
                    onClear = {
                        viewModel.onEvent(SearchEvent.ClearSearch)
                        if (enableAsk) askViewModel.onEvent(AskEvent.Clear)
                    },
                    onSearch = { viewModel.onEvent(SearchEvent.ExecuteSearch) },
                    showAskButton = enableAsk,
                    askEnabled = askState.aiEnabled,
                    onAsk = { askViewModel.onEvent(AskEvent.Submit) },
                )
            }

            val scrollbarState = rememberLazyListState()
            NimazScrollbarBox(
                state = scrollbarState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                LazyColumn(
                    state = scrollbarState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // AI-off discovery card — global search, resting state only.
                    if (enableAsk && !askState.aiEnabled && !askState.hintDismissed &&
                        state.query.isEmpty()
                    ) {
                        item(key = "ai_discover") {
                            AskDiscoveryCard(
                                onOpenSettings = onNavigateToSearchSettings,
                                onDismiss = { askViewModel.onEvent(AskEvent.DismissHint) },
                            )
                        }
                    }

                    // The AI hero card for the current phase (thinking / answer / error).
                    if (askEnabled) {
                        when (val phase = askState.phase) {
                            AskPhase.Idle -> Unit
                            AskPhase.Loading -> item(key = "ai_card") { AskLoadingCard() }
                            is AskPhase.Answer -> item(key = "ai_card") {
                                // An edited question leaves this answer about the old one (C9):
                                // say which question it answers, dim it, and offer to ask again.
                                val stale = askState.isAnswerStale
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (stale) {
                                        StaleAnswerNotice(
                                            answeredQuestion = phase.question,
                                            onAskAgain = { askViewModel.onEvent(AskEvent.Submit) },
                                        )
                                    }
                                    Box(modifier = Modifier.alpha(if (stale) 0.55f else 1f)) {
                                        AskAnswerCard(answer = phase.answer, confidence = phase.confidence)
                                    }
                                }
                            }

                            is AskPhase.Error -> item(key = "ai_card") {
                                AskErrorCard(
                                    error = phase.error,
                                    onRetry = { askViewModel.onEvent(AskEvent.Submit) },
                                )
                            }
                        }
                    }

                    if (answerPhase != null) {
                        // Answer state: ONE merged list scoped by the top-bar filter —
                        // cited proofs first (marked "Cited"), then the related
                        // results driven by the AI's terms. A related result that is
                        // also cited is dropped so nothing appears twice. While the
                        // AI-terms lookup is still running, the keyword results the
                        // user was already looking at stay on screen below the cited
                        // rows and are swapped in place when it lands — the list
                        // never blanks into a separate loading stage.
                        val citedVisible = answerPhase.proofs
                            .filter { it.source.matchesFilter(state.selectedFilter) }
                        val citedIds = answerPhase.proofs.map { it.citationId }.toSet()
                        val related = state.filteredResults
                            .filterNot { it.citationKey() in citedIds }

                        if (!state.isSearching) {
                            item {
                                Text(
                                    text = stringResource(
                                        R.string.search_answer_count_format,
                                        citedVisible.size + related.size,
                                        citedVisible.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(citedVisible, key = { it.citationId }) { proof ->
                            CitedProofCard(
                                proof = proof,
                                query = state.query,
                                onClick = { onNavigateToProof(proof.target) }
                            )
                        }

                        items(related, key = { it.key }) { result ->
                            UnifiedResultCard(
                                result = result,
                                query = state.query,
                                onNavigateToQuranAyah = onNavigateToQuranAyah,
                                onNavigateToSurah = onNavigateToSurah,
                                onNavigateToHadith = onNavigateToHadith,
                                onNavigateToDua = onNavigateToDua,
                                onNavigateToName = onNavigateToName,
                            )
                        }

                        if (state.isSearching && related.isEmpty()) {
                            item { SearchingIndicator() }
                        }
                    } else if (state.query.isEmpty()) {
                        // Resting: example questions to ask (AI on), then recent
                        // searches and questions merged into one list.
                        if (askEnabled) {
                            item {
                                SectionHeader(title = stringResource(R.string.search_try_asking))
                            }
                            item {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        stringResource(R.string.ask_example_1),
                                        stringResource(R.string.ask_example_2),
                                        stringResource(R.string.ask_example_3),
                                        stringResource(R.string.ask_example_4),
                                    ).forEach { example ->
                                        NimazBadge(
                                            text = example,
                                            icon = Icons.Default.AutoAwesome,
                                            shape = NimazBadgeShape.ROUNDED,
                                            size = NimazBadgeSize.LARGE,
                                            colors = NimazBadgeDefaults.colors(
                                                tone = NimazTone.ACCENT,
                                                emphasis = NimazBadgeEmphasis.OUTLINED
                                            ),
                                            onClick = {
                                                viewModel.onEvent(SearchEvent.UpdateQuery(example))
                                                askViewModel.onEvent(AskEvent.SelectRecent(example))
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        val mergedRecent =
                            if (askEnabled) {
                                (state.recentSearches + askState.recentQuestions).distinct().take(10)
                            } else {
                                state.recentSearches
                            }
                        if (mergedRecent.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = stringResource(R.string.search_recent),
                                    actionLabel = stringResource(R.string.cd_clear),
                                    onAction = {
                                        viewModel.onEvent(SearchEvent.ClearRecentSearches)
                                        // The list shows remembered AI questions too, so Clear
                                        // has to forget those as well (C8).
                                        if (enableAsk) askViewModel.onEvent(AskEvent.ClearRecentQuestions)
                                    }
                                )
                            }
                            items(mergedRecent, key = { it }) { recentSearch ->
                                RecentSearchItem(
                                    query = recentSearch,
                                    onClick = {
                                        viewModel.onEvent(SearchEvent.SelectRecentSearch(recentSearch))
                                        if (enableAsk) {
                                            askViewModel.onEvent(AskEvent.UpdateQuestion(recentSearch))
                                        }
                                    },
                                    onRemove = {
                                        viewModel.onEvent(SearchEvent.RemoveRecentSearch(recentSearch))
                                        if (enableAsk) {
                                            askViewModel.onEvent(AskEvent.RemoveRecentQuestion(recentSearch))
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        // Typing: keyword results as-you-type (also the fallback list
                        // while an ask is loading or errored).
                        if (askEnabled && askState.phase is AskPhase.Idle) {
                            item {
                                Text(
                                    text = stringResource(R.string.search_typing_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (state.isSearching) {
                            item { SearchingIndicator() }
                        }

                        // A failed search is a SECTION inside the list, not a screen: the query
                        // box above it must stay usable, since trying different words is the
                        // other thing a reader can do here. Before the no-results branch, which
                        // is otherwise what a failure renders as.
                        val searchError = state.error
                        if (!state.isSearching && searchError != null) {
                            item {
                                NimazErrorState(
                                    title = stringResource(searchError.message),
                                    message = stringResource(R.string.search_failed_body),
                                    kind = searchError.kind,
                                    details = searchError.details,
                                    variant = NimazErrorVariant.SECTION,
                                    primaryAction = NimazErrorDefaults.retry(
                                        onRetry = { viewModel.onEvent(SearchEvent.ExecuteSearch) },
                                        label = stringResource(R.string.try_again),
                                    ),
                                )
                            }
                        }

                        if (!state.isSearching && searchError == null &&
                            state.filteredResults.isNotEmpty()
                        ) {
                            item {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.search_matches_format,
                                        statsState.totalResults,
                                        statsState.totalResults
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(state.filteredResults, key = { it.key }) { result ->
                            UnifiedResultCard(
                                result = result,
                                query = state.query,
                                onNavigateToQuranAyah = onNavigateToQuranAyah,
                                onNavigateToSurah = onNavigateToSurah,
                                onNavigateToHadith = onNavigateToHadith,
                                onNavigateToDua = onNavigateToDua,
                                onNavigateToName = onNavigateToName,
                            )
                        }

                        if (!state.isSearching && searchError == null &&
                            state.filteredResults.isEmpty()
                        ) {
                            item {
                                NimazEmptyState(
                                    title = stringResource(R.string.no_results_format, state.query),
                                    message = stringResource(R.string.no_results_hint),
                                    icon = Icons.Default.Search,
                                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Source accents: Qur'an = teal (primary), Hadith = gold (secondary), Dua = deep purple (tertiary). */
@Composable
private fun sourceAccent(source: ProofSource): Color = when (source) {
    ProofSource.QURAN -> MaterialTheme.colorScheme.primary
    ProofSource.HADITH -> MaterialTheme.colorScheme.secondary
    ProofSource.DUA -> MaterialTheme.colorScheme.tertiary
}

private fun sourceIcon(source: ProofSource): ImageVector = when (source) {
    ProofSource.QURAN -> Icons.AutoMirrored.Filled.MenuBook
    ProofSource.HADITH -> Icons.Default.Book
    ProofSource.DUA -> Icons.Default.Mosque
}

private fun ProofSource.matchesFilter(filter: SearchFilter): Boolean = when (filter) {
    SearchFilter.ALL -> true
    SearchFilter.QURAN -> this == ProofSource.QURAN
    SearchFilter.HADITH -> this == ProofSource.HADITH
    SearchFilter.DUA -> this == ProofSource.DUA
    // The AI cites verses, hadiths and duas; it has no name citations, so narrowing to
    // Names hides the cited-proof strip rather than filtering it to nothing.
    SearchFilter.NAMES -> false
}

/**
 * The citation id this result would carry if the AI cited it — used to drop
 * results that already appear as cited proofs. Surah results have no citation
 * form, so they never dedup away.
 */
private fun UnifiedSearchResult.citationKey(): String? = when (this) {
    is UnifiedSearchResult.QuranResult ->
        CitationId.Quran(result.ayah.surahNumber, result.ayah.ayahNumber).raw

    is UnifiedSearchResult.HadithResult -> CitationId.Hadith(result.hadith.id).raw
    is UnifiedSearchResult.DuaResult -> CitationId.Dua(result.dua.id).raw
    is UnifiedSearchResult.SurahResult -> null
    is UnifiedSearchResult.NameResult -> null
}

@Composable
private fun SearchingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        NimazLoadingState(variant = NimazLoadingVariant.SECTION)
    }
}

/**
 * The shared [NimazSectionHeader] (U20) — it was a bare `Text` with no heading role — with its
 * action as a design-system text button rather than a hand-made `Surface`.
 */
@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    NimazSectionHeader(
        title = title,
        modifier = modifier.fillMaxWidth(),
        trailingContent = if (actionLabel != null && onAction != null) {
            {
                NimazButton(
                    text = actionLabel,
                    onClick = onAction,
                    variant = NimazButtonVariant.TEXT,
                    size = NimazButtonSize.SMALL,
                )
            }
        } else {
            null
        },
    )
}

/** "Answer for “…”" over an answer whose question has since been edited, with Ask again (C9). */
@Composable
private fun StaleAnswerNotice(answeredQuestion: String, onAskAgain: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.ask_answer_for_format, answeredQuestion),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        NimazButton(
            text = stringResource(R.string.ask_again),
            onClick = onAskAgain,
            variant = NimazButtonVariant.QUIET,
            size = NimazButtonSize.SMALL,
            leadingIcon = Icons.Default.Refresh,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentSearchItem(
    query: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    NimazCard(
        style = NimazCardStyle.ELEVATED,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        tone = NimazTone.NEUTRAL
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 2.dp, bottom = 2.dp, end = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NimazIcon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                variant = NimazIconVariant.MUTED,
                size = NimazIconSize.MEDIUM
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = query,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            // A real 48dp button that names what it removes (U16). The 24dp one sat inside a
            // tappable card, so a slightly-off tap ran the search instead.
            NimazIconButton(
                icon = Icons.Default.Close,
                onClick = onRemove,
                contentDescription = stringResource(R.string.search_remove_recent_format, query),
                size = NimazIconButtonSize.SMALL,
            )
        }
    }
}

@Composable
private fun UnifiedResultCard(
    result: UnifiedSearchResult,
    query: String,
    onNavigateToQuranAyah: (Int, Int) -> Unit,
    onNavigateToSurah: (Int) -> Unit,
    onNavigateToHadith: (String, String) -> Unit,
    onNavigateToDua: (String) -> Unit,
    onNavigateToName: (NameCatalog, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    when (result) {
        is UnifiedSearchResult.QuranResult -> SearchResultCard(
            icon = sourceIcon(ProofSource.QURAN),
            iconColor = sourceAccent(ProofSource.QURAN),
            type = stringResource(R.string.quran_type),
            title = stringResource(
                R.string.surah_result_format,
                result.result.ayah.surahNumber,
                result.result.ayah.ayahNumber
            ),
            subtitle = result.result.surahName,
            highlightedText = result.result.matchedText,
            query = query,
            onClick = {
                onNavigateToQuranAyah(
                    result.result.ayah.surahNumber,
                    result.result.ayah.ayahNumber
                )
            },
            modifier = modifier
        )

        is UnifiedSearchResult.SurahResult -> SurahSearchResultCard(
            surah = result.surah,
            onClick = { onNavigateToSurah(result.surah.number) },
            modifier = modifier
        )

        is UnifiedSearchResult.HadithResult -> SearchResultCard(
            icon = sourceIcon(ProofSource.HADITH),
            iconColor = sourceAccent(ProofSource.HADITH),
            type = stringResource(R.string.hadith_type),
            title = stringResource(
                R.string.hadith_result_format,
                result.result.hadith.hadithNumber
            ),
            subtitle = result.result.bookName,
            highlightedText = result.result.matchedText,
            query = query,
            onClick = {
                onNavigateToHadith(
                    result.result.hadith.bookId,
                    result.result.hadith.id
                )
            },
            modifier = modifier
        )

        is UnifiedSearchResult.DuaResult -> SearchResultCard(
            icon = sourceIcon(ProofSource.DUA),
            iconColor = sourceAccent(ProofSource.DUA),
            type = stringResource(R.string.dua_type),
            title = result.result.dua.titleEnglish,
            subtitle = result.result.categoryName,
            highlightedText = result.result.matchedText,
            query = query,
            onClick = { onNavigateToDua(result.result.dua.id) },
            modifier = modifier
        )

        is UnifiedSearchResult.NameResult -> SearchResultCard(
            icon = Icons.Default.AutoAwesome,
            iconColor = MaterialTheme.colorScheme.tertiary,
            // The tag says which catalogue, because "Names" alone would not tell you
            // whether you are looking at a Name of Allah or a prophet.
            type = stringResource(nameCatalogLabel(result.result.catalog)),
            title = result.result.transliteration.ifBlank { result.result.english },
            subtitle = result.result.arabic,
            // The Arabic name, in a face that has the glyphs for it.
            subtitleStyle = MaterialTheme.typography.labelSmall.asArabicLabel(),
            highlightedText = result.result.meaning,
            query = query,
            onClick = { onNavigateToName(result.result.catalog, result.result.id) },
            modifier = modifier
        )
    }
}

@androidx.annotation.StringRes
private fun nameCatalogLabel(catalog: NameCatalog): Int = when (catalog) {
    NameCatalog.ASMA_UL_HUSNA -> R.string.names_tab_allah
    NameCatalog.ASMA_UN_NABI -> R.string.names_tab_prophet
    NameCatalog.PROPHETS -> R.string.names_tab_prophets
}

/**
 * A record the AI cited in its answer, rendered with the same shared result
 * card as every other result — identical title, subtitle, source tag and
 * English snippet as the keyword equivalent — just marked "Cited" and sorted
 * to the top. Tapping deep-links into the reader like any keyword result.
 */
@Composable
private fun CitedProofCard(
    proof: Proof,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (proof) {
        is Proof.Quran -> SearchResultCard(
            icon = sourceIcon(ProofSource.QURAN),
            iconColor = sourceAccent(ProofSource.QURAN),
            type = stringResource(R.string.quran_type),
            title = stringResource(
                R.string.surah_result_format,
                proof.surahNumber,
                proof.ayahNumber
            ),
            subtitle = proof.surahName,
            highlightedText = proof.displayText,
            query = query,
            onClick = onClick,
            cited = true,
            modifier = modifier
        )

        is Proof.Hadith -> SearchResultCard(
            icon = sourceIcon(ProofSource.HADITH),
            iconColor = sourceAccent(ProofSource.HADITH),
            type = stringResource(R.string.hadith_type),
            title = stringResource(R.string.hadith_result_format, proof.hadithNumber),
            subtitle = proof.bookName,
            highlightedText = proof.displayText,
            query = query,
            onClick = onClick,
            cited = true,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SurahSearchResultCard(
    surah: com.arshadshah.nimaz.domain.model.Surah,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = sourceAccent(ProofSource.QURAN)
    NimazCard(
        style = NimazCardStyle.FILLED,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = surah.number.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = surah.nameEnglish,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.surah_ayahs_format,
                        surah.numberOfAyahs,
                        surah.nameTransliteration,
                        surah.numberOfAyahs
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ArabicText(
                text = surah.nameArabic,
                size = ArabicTextSize.SMALL,
                color = accent
            )
        }
    }
}

/**
 * The single result-card component shared by keyword results, cited proofs and
 * AI-related results. [cited] adds a solid teal "Cited" chip next to the source
 * tag and a teal left edge; everything else — badge, title, subtitle, source
 * tag, highlighted snippet — is identical across the three uses, so cited rows
 * read as part of the same list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchResultCard(
    icon: ImageVector,
    iconColor: Color,
    type: String?,
    title: String,
    subtitle: String?,
    highlightedText: String,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cited: Boolean = false,
    subtitleStyle: TextStyle = MaterialTheme.typography.labelSmall,
) {
    NimazCard(
        style = NimazCardStyle.FILLED,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            if (cited) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                NimazIconWell(
                    icon = icon,
                    color = iconColor,
                    size = NimazIconWellSize.STANDARD,
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (type != null) {
                            NimazBadge(
                                text = type,
                                shape = NimazBadgeShape.ROUNDED,
                                size = NimazBadgeSize.SMALL,
                                colors = NimazBadgeDefaults.feature(
                                    color = iconColor,
                                    emphasis = NimazBadgeEmphasis.SOFT
                                )
                            )
                        }
                        if (cited) {
                            NimazBadge(
                                text = stringResource(R.string.search_cited_chip),
                                icon = Icons.Default.FormatQuote,
                                shape = NimazBadgeShape.ROUNDED,
                                size = NimazBadgeSize.SMALL,
                                colors = NimazBadgeDefaults.colors(
                                    tone = NimazTone.ACCENT,
                                    emphasis = NimazBadgeEmphasis.FILLED
                                ),
                                modifier = Modifier.padding(start = if (type != null) 6.dp else 0.dp)
                            )
                        }
                    }

                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = subtitleStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    HighlightedText(
                        text = highlightedText,
                        query = query,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

/**
 * A result's matched text with every query word highlighted — and starting near the first one.
 *
 * Three things the old version got wrong, each of which made a correct result look like a
 * wrong one:
 *  - **It only found the whole query, as typed.** "patience hardship" highlighted nothing in a
 *    verse with both words apart, and a plain-typed الله never matches the vowelled ٱللَّهُ in
 *    the text. Matching now goes through the same folding and word forms as the index
 *    ([ArabicSearchNormaliser.highlightRanges]), so what is highlighted is what matched.
 *  - **It always showed the start.** With two lines visible, a match in the third sentence of
 *    a long hadith was never on screen. The snippet now opens a little before the first hit.
 *  - **It drew Arabic and Urdu in the Latin body face**, which has none of their glyphs. The
 *    face now follows the script of the text.
 */
@Composable
private fun HighlightedText(
    text: String,
    query: String,
    style: TextStyle,
    maxLines: Int = Int.MAX_VALUE
) {
    val scriptStyle = when {
        text.none { it.isArabicScript() } -> style
        looksLikeUrdu(text) -> style.asTranslationText(TranslationLanguage.URDU)
        else -> style.asArabicLabel()
    }
    val highlight = SpanStyle(
        fontWeight = FontWeight.Bold,
        background = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
    )
    val annotated = remember(text, query, highlight) {
        val ranges = ArabicSearchNormaliser.highlightRanges(text, query)
        val from = snippetStart(text, ranges.firstOrNull()?.first ?: 0, maxLines)
        buildAnnotatedString {
            if (from > 0) append("… ")
            var cursor = from
            for (range in ranges) {
                if (range.last < from) continue
                val start = maxOf(range.first, from)
                append(text.substring(cursor, start))
                withStyle(highlight) { append(text.substring(start, range.last + 1)) }
                cursor = range.last + 1
            }
            append(text.substring(cursor))
        }
    }

    Text(
        text = annotated,
        style = scriptStyle,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Where to start showing [text] so that a hit at [firstHit] is on screen in [maxLines] lines.
 *
 * Only moves when the hit would otherwise be past roughly what two lines hold, and then backs
 * up to a word start about [SNIPPET_LEAD] characters before it, so the hit reads with its
 * context rather than as the first word of a fragment.
 */
private fun snippetStart(text: String, firstHit: Int, maxLines: Int): Int {
    if (maxLines == Int.MAX_VALUE || firstHit <= maxLines * CHARS_PER_LINE - SNIPPET_LEAD) return 0
    var start = (firstHit - SNIPPET_LEAD).coerceAtLeast(0)
    while (start > 0 && !text[start - 1].isWhitespace()) start--
    return start
}

/** A conservative count of characters in one line of a result card's snippet. */
private const val CHARS_PER_LINE = 45

/** How much context to keep in front of the first highlighted word. */
private const val SNIPPET_LEAD = 30
