package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.remember
import com.arshadshah.nimaz.domain.model.JuzStart
import com.arshadshah.nimaz.domain.model.Surah
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.domain.model.QuranSearchQuery
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.SurahListItem
import com.arshadshah.nimaz.presentation.components.organisms.NimazSearchBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.getJuzName
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarLabel
import com.arshadshah.nimaz.presentation.components.molecules.scrollbarLabelIndex

/**
 * One place to find a place in the Qur'an.
 *
 * Surah, Juz and Page were three tabs answering the same question, and the reader had to pick
 * which kind of answer they wanted before they could ask. Here there is one list, in mushaf
 * order, sectioned by juz, and one field that understands a name, a number, `juz 15` and
 * `page 299` alike. Page stops being a browse tab because it never was an index — it was the
 * door to a different *reading mode*, which lives in the reader now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranBrowseScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSurah: (Int) -> Unit,
    onNavigateToJuz: (Int) -> Unit,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Raise the surah-info sheet on arrival. Carries the published announcement key
     * `quran/surah/{n}/info`, which lost its screen when surah info became a sheet.
     */
    initialInfoForSurah: Int? = null,
    onOpenBackground: (Int) -> Unit = {},
    onOpenPassages: (Int) -> Unit = {},
    onOpenSubjects: (Int) -> Unit = {},
    /** Highlighted row on a tablet's list pane; null on a phone. */
    selectedSurahNumber: Int? = null,
    /** Extra top-bar actions — the tablet's shortcuts to search, saved verses and khatam. */
    topBarActions: @Composable RowScope.() -> Unit = {},
    viewModel: QuranBrowseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    QuranBrowseContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onNavigateToSurah = onNavigateToSurah,
        onNavigateToJuz = onNavigateToJuz,
        onNavigateToPage = onNavigateToPage,
        onQueryChange = { viewModel.onEvent(QuranBrowseEvent.QueryChanged(it)) },
        onClearQuery = { viewModel.onEvent(QuranBrowseEvent.ClearQuery) },
        initialInfoForSurah = initialInfoForSurah,
        onOpenBackground = onOpenBackground,
        onOpenPassages = onOpenPassages,
        onOpenSubjects = onOpenSubjects,
        selectedSurahNumber = selectedSurahNumber,
        topBarActions = topBarActions,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun QuranBrowseContent(
    state: QuranBrowseUiState,
    onNavigateBack: () -> Unit,
    onNavigateToSurah: (Int) -> Unit,
    onNavigateToJuz: (Int) -> Unit,
    onNavigateToPage: (Int) -> Unit,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
    initialInfoForSurah: Int? = null,
    onOpenBackground: (Int) -> Unit = {},
    onOpenPassages: (Int) -> Unit = {},
    onOpenSubjects: (Int) -> Unit = {},
    selectedSurahNumber: Int? = null,
    topBarActions: @Composable RowScope.() -> Unit = {},
) {
    var infoForSurah by rememberSaveable { mutableStateOf(initialInfoForSurah) }
    val gridState = rememberLazyGridState()

    NimazScreenScaffold(
        modifier = modifier,
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.quran_home_tab_browse),
                onBackClick = onNavigateBack,
                actions = topBarActions,
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            NimazSearchBar(
                query = state.query,
                onQueryChange = onQueryChange,
                onClear = onClearQuery,
                placeholder = stringResource(R.string.quran_browse_search_hint),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            val error = state.error
            when {
                error != null -> NimazErrorState(
                    title = stringResource(error.message),
                    message = error.details,
                    modifier = Modifier.fillMaxSize()
                )

                state.isLoading -> NimazLoadingState()

                state.rows.isEmpty() && state.jumpTarget == null -> NimazEmptyState(
                    title = stringResource(R.string.quran_browse_no_matches),
                    message = stringResource(R.string.quran_browse_search_hint),
                    icon = Icons.Default.SearchOff,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                )

                else -> BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    // Two columns of the same cards on a tablet; one on a phone and in a
                    // tablet's narrow list pane.
                    val columns = if (maxWidth >= 600.dp) 2 else 1
                    val entries = remember(state) { browseEntries(state) }
                    NimazScrollbarBox(
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        variant = NimazScrollbarVariant.FastScroll,
                        label = { progress ->
                            state.rows.getOrNull(scrollbarLabelIndex(progress, state.rows.size))?.let {
                                NimazScrollbarLabel("${it.number}. ${it.nameTransliteration}")
                            }
                        },
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            state = gridState,
                            modifier = Modifier.fillMaxSize().testTag(ScreenTags.QuranSurahList),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.jumpTarget?.let { target ->
                                item(key = "jump", span = { GridItemSpan(maxLineSpan) }) {
                                    JumpToCard(
                                        target = target,
                                        onNavigateToJuz = onNavigateToJuz,
                                        onNavigateToPage = onNavigateToPage,
                                        onNavigateToSurah = onNavigateToSurah,
                                    )
                                }
                            }

                            entries.forEach { entry ->
                                when (entry) {
                                    is BrowseEntry.JuzHeading -> item(
                                        key = "juz_${entry.juz}_${entry.beforeSurah}",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        JuzSectionHeader(juz = entry.juz)
                                    }

                                    is BrowseEntry.SurahCard -> item(key = entry.surah.number) {
                                        val surah = entry.surah
                                        SurahListItem(
                                            surah = surah,
                                            onClick = { onNavigateToSurah(surah.number) },
                                            onInfoClick = { infoForSurah = surah.number },
                                            isSelected = selectedSurahNumber == surah.number,
                                            pages = state.surahSpans[surah.number]?.pages
                                                ?: (state.startPages[surah.number] ?: surah.startPage)
                                                    .let { it..it },
                                            juzInside = entry.juzInside,
                                            onJuzClick = onNavigateToJuz,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    infoForSurah?.let { surahNumber ->
        SurahInfoSheetHost(
            surahNumber = surahNumber,
            onDismiss = { infoForSurah = null },
            onReadSurah = {
                infoForSurah = null
                onNavigateToSurah(surahNumber)
            },
            onOpenBackground = { infoForSurah = null; onOpenBackground(it) },
            onOpenPassages = { infoForSurah = null; onOpenPassages(it) },
            onOpenSubjects = { infoForSurah = null; onOpenSubjects(it) },
        )
    }
}

/** One thing in Browse's list: a juz heading, or a surah's card. */
internal sealed interface BrowseEntry {
    /** A juz that opens at the top of [beforeSurah], printed above its card. */
    data class JuzHeading(val juz: Int, val beforeSurah: Int) : BrowseEntry

    /** A surah, with the juz that open partway through it shown inside its card. */
    data class SurahCard(val surah: Surah, val juzInside: List<JuzStart>) : BrowseEntry
}

/**
 * Browse's list, in order: each juz once — as a heading above the surah it opens at the top of,
 * or as a line inside the card of the surah it opens partway through (juz 2 at 2:142).
 *
 * Headings used to be printed only where the juz a surah *opens in* changed from the row
 * before, so a juz that opens mid-surah never appeared: juz 2 and juz 5 were missing from the
 * index. Until the whole surah list has loaded (and in tests that give it only a few surahs)
 * there are no verse-accurate juz starts, and the old page-based heading rule is used.
 */
internal fun browseEntries(state: QuranBrowseUiState): List<BrowseEntry> {
    if (state.juzStarts.isEmpty()) {
        return buildList {
            state.rows.forEachIndexed { index, surah ->
                val juz = state.juzSpans[surah.number]?.first ?: 1
                val previous = state.rows.getOrNull(index - 1)
                    ?.let { state.juzSpans[it.number]?.first }
                if (previous != juz) add(BrowseEntry.JuzHeading(juz, surah.number))
                add(BrowseEntry.SurahCard(surah, emptyList()))
            }
        }
    }
    val opening = state.juzOpeningSurah
    val inside = state.juzInsideSurah
    return buildList {
        state.rows.forEach { surah ->
            opening[surah.number]?.let { add(BrowseEntry.JuzHeading(it, surah.number)) }
            add(BrowseEntry.SurahCard(surah, inside[surah.number].orEmpty()))
        }
    }
}

/**
 * Where a juz begins, named the way a printed mushaf names it — by its opening words.
 *
 * The number alone is an index entry; the Arabic is what a reader recognises, and it is the
 * one thing the old Juz *tab* had that folding it into this list would otherwise have cost.
 */
@Composable
private fun JuzSectionHeader(juz: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.quran_home_juz_indicator, juz),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        ArabicText(
            text = getJuzName(juz),
            size = ArabicTextSize.SMALL,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The exact match a query named, offered above the list it also filtered. */
@Composable
private fun JumpToCard(
    target: QuranSearchQuery,
    onNavigateToJuz: (Int) -> Unit,
    onNavigateToPage: (Int) -> Unit,
    onNavigateToSurah: (Int) -> Unit,
) {
    val (label, icon, onClick) = when (target) {
        is QuranSearchQuery.Juz -> Triple(
            stringResource(R.string.quran_browse_open_juz, target.number),
            Icons.Default.Layers,
        ) { onNavigateToJuz(target.number) }

        is QuranSearchQuery.Page -> Triple(
            stringResource(R.string.quran_browse_open_page, target.number),
            Icons.AutoMirrored.Filled.MenuBook,
        ) { onNavigateToPage(target.number) }

        is QuranSearchQuery.SurahNumber -> Triple(
            stringResource(R.string.quran_home_surah_fallback, target.number),
            Icons.AutoMirrored.Filled.MenuBook,
        ) { onNavigateToSurah(target.number) }

        // Empty and Name never reach here — the ViewModel only sets a jump target for a query
        // that names a place. `when` must still be exhaustive.
        else -> return
    }

    NimazCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NimazIcon(
                imageVector = icon,
                contentDescription = null,
                variant = NimazIconVariant.PRIMARY,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            NimazIcon(
                imageVector = NimazIcons.Forward,
                contentDescription = null,
                variant = NimazIconVariant.MUTED,
            )
        }
    }
}
