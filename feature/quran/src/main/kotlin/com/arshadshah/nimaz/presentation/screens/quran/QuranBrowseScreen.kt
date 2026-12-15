package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.JuzSection
import com.arshadshah.nimaz.domain.model.JuzSegment
import com.arshadshah.nimaz.domain.model.QuranSearchQuery
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.atoms.ShamsaMedallion
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyStateContainer
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarLabel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarVariant
import com.arshadshah.nimaz.presentation.components.molecules.scrollbarLabelIndex
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazSearchBar
import com.arshadshah.nimaz.presentation.theme.AmiriFontFamily
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBrowseViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranRecitationViewModel

/** Between the parts of a meta line — punctuation, not prose, so it is not translated. */
private const val MetaSeparator = " · "

/** Wider than this, each juz's rows sit two to a line under its heading. */
private val TwoColumnMinWidth = 600.dp

/** The juz number tile in a heading. */
private val JuzTileSize = 28.dp

/**
 * A heading's tappable line is never shorter than this. It is the touch-target minimum on
 * purpose: a clickable card under 48dp is padded out to 48dp, centred, and that padding showed
 * as a 2dp band of the screen's background between the heading and its rows' card — a thin
 * dark line in the dark theme.
 */
private val JuzHeaderMinHeight = 48.dp

/** The gap above each heading; painted solid, so pinned rows never show through it. */
private val SectionGap = 12.dp

private val SectionCorner = 16.dp

/**
 * One place to find a place in the Qur'an: the 30 juz in order, each with the part of every
 * surah printed in it, and one field that understands a name, a number, `juz 15` and `page 299`.
 *
 * Each juz has a slim heading — its number, "Juz N" and its opening words — that stays pinned
 * while its rows scroll, and opens the juz when tapped. Under it, a surah that *begins* in the
 * juz gets its full row (medallion, names, Makkah/Madinah, verses and pages, the info button),
 * and a surah carried over from the juz before gets a slim "continued" row naming the verses
 * printed here, which opens the surah at the first of them. On a tablet the rows sit two to a
 * line under a full-width heading, so a juz is never split across columns.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranBrowseScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSurah: (Int) -> Unit,
    onNavigateToJuz: (Int) -> Unit,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Open a surah at a verse — a "continued" row opens the surah where this juz picks it up. */
    onNavigateToAyah: (surah: Int, ayah: Int) -> Unit = { surah, _ -> onNavigateToSurah(surah) },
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
    /** Open the reciter picker from the recitation sheet. */
    onNavigateToReciters: () -> Unit = {},
    /**
     * Whether this screen draws the recitation player. False only on a tablet whose detail
     * pane holds a reader, which draws the same player from the same `AudioState` — two side
     * by side is one too many. With an empty detail pane the list keeps it.
     */
    showPlayer: Boolean = true,
    viewModel: QuranBrowseViewModel = hiltViewModel(),
    /** The recitation the player reports on and controls; surah info's "Listen" starts it. */
    quranViewModel: QuranRecitationViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    QuranBrowseContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onNavigateToSurah = onNavigateToSurah,
        onNavigateToJuz = onNavigateToJuz,
        onNavigateToPage = onNavigateToPage,
        onNavigateToAyah = onNavigateToAyah,
        onQueryChange = { viewModel.onEvent(QuranBrowseEvent.QueryChanged(it)) },
        onClearQuery = { viewModel.onEvent(QuranBrowseEvent.ClearQuery) },
        initialInfoForSurah = initialInfoForSurah,
        onOpenBackground = onOpenBackground,
        onOpenPassages = onOpenPassages,
        onOpenSubjects = onOpenSubjects,
        selectedSurahNumber = selectedSurahNumber,
        topBarActions = topBarActions,
        bottomBar = {
            if (showPlayer) {
                BrowseRecitationPlayer(
                    quranViewModel = quranViewModel,
                    onNavigateToReciters = onNavigateToReciters,
                )
            }
        },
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
    onNavigateToAyah: (surah: Int, ayah: Int) -> Unit = { surah, _ -> onNavigateToSurah(surah) },
    initialInfoForSurah: Int? = null,
    onOpenBackground: (Int) -> Unit = {},
    onOpenPassages: (Int) -> Unit = {},
    onOpenSubjects: (Int) -> Unit = {},
    selectedSurahNumber: Int? = null,
    topBarActions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    var infoForSurah by rememberSaveable { mutableStateOf(initialInfoForSurah) }
    val listState = rememberLazyListState()

    NimazScreenScaffold(
        modifier = modifier,
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.quran_home_tab_browse),
                onBackClick = onNavigateBack,
                actions = topBarActions,
            )
        },
        bottomBar = bottomBar,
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
                    .padding(horizontal = NimazLayout.ScreenGutter, vertical = 8.dp),
            )

            val error = state.error
            when {
                error != null -> NimazErrorState(
                    title = stringResource(error.message),
                    message = error.details,
                    modifier = Modifier.fillMaxSize()
                )

                state.isLoading -> NimazLoadingState()

                state.sections.isEmpty() && state.jumpTarget == null -> NimazEmptyStateContainer(modifier = Modifier.padding(20.dp)) {
                    NimazEmptyState(
                        title = stringResource(R.string.quran_browse_no_matches),
                        message = stringResource(R.string.quran_browse_search_hint),
                        icon = Icons.Default.SearchOff,
                    )
                }

                else -> BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val twoColumns = maxWidth >= TwoColumnMinWidth
                    // Juz and surah of every row, in list order, for the drag bubble.
                    val labelRows = remember(state.sections) {
                        state.sections.flatMap { section ->
                            section.segments.map { section.juz to it.surahNumber }
                        }
                    }
                    NimazScrollbarBox(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        variant = NimazScrollbarVariant.FastScroll,
                        label = { progress ->
                            labelRows.getOrNull(scrollbarLabelIndex(progress, labelRows.size))
                                ?.let { (juz, surahNumber) ->
                                    val name = state.surahsByNumber[surahNumber]?.nameEnglish
                                        ?: stringResource(R.string.quran_home_surah_fallback, surahNumber)
                                    NimazScrollbarLabel(
                                        stringResource(R.string.quran_home_juz_indicator, juz) +
                                            MetaSeparator + name
                                    )
                                }
                        },
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(ScreenTags.QuranSurahList),
                            contentPadding = PaddingValues(
                                start = NimazLayout.ScreenGutter,
                                end = NimazLayout.ScreenGutter,
                                bottom = 24.dp,
                            ),
                        ) {
                            state.jumpTarget?.let { target ->
                                item(key = "jump", contentType = "jump") {
                                    JumpToCard(
                                        target = target,
                                        onNavigateToJuz = onNavigateToJuz,
                                        onNavigateToPage = onNavigateToPage,
                                        onNavigateToSurah = onNavigateToSurah,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                            }

                            state.sections.forEach { section ->
                                stickyHeader(key = "juz_${section.juz}", contentType = "juz") {
                                    JuzStickyHeader(
                                        section = section,
                                        onClick = { onNavigateToJuz(section.juz) },
                                    )
                                }
                                item(key = "juz_rows_${section.juz}", contentType = "rows") {
                                    JuzRowsGroup(
                                        section = section,
                                        surahsByNumber = state.surahsByNumber,
                                        twoColumns = twoColumns,
                                        selectedSurahNumber = selectedSurahNumber,
                                        onOpenSurah = onNavigateToSurah,
                                        onOpenAyah = onNavigateToAyah,
                                        onInfo = { infoForSurah = it },
                                    )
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

/** Test tag of the row for the part of surah [surah] that starts at verse [firstAyah]. */
internal fun browseCellTag(surah: Int, firstAyah: Int): String = "quran_browse_cell_${surah}_$firstAyah"

/** Test tag of juz [juz]'s heading — the tappable line, not the gap above it. */
internal fun juzHeaderTag(juz: Int): String = "quran_browse_juz_header_$juz"

/**
 * A juz's pinned heading: a small number tile, "Juz N", and its opening words. One slim line,
 * so the surah rows under it keep the room.
 *
 * The gap above the card is painted in the screen's background colour: pinned, the heading
 * then sits on a solid band and the rows scrolling under it never show through its corners.
 */
@Composable
private fun JuzStickyHeader(section: JuzSection, onClick: () -> Unit) {
    val description = stringResource(R.string.quran_browse_juz_header_cd, section.juz)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = SectionGap)
    ) {
        NimazCard(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(juzHeaderTag(section.juz))
                .semantics { contentDescription = description },
            shape = RoundedCornerShape(topStart = SectionCorner, topEnd = SectionCorner),
            colors = NimazCardDefaults.tone(NimazTone.NEUTRAL, NimazCardLevel.NESTED),
            elevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = JuzHeaderMinHeight)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The description says "Juz N"; the tile and the label would only repeat it.
                Box(
                    modifier = Modifier
                        .size(JuzTileSize)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .semantics { hideFromAccessibility() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = section.juz.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.quran_home_juz_indicator, section.juz),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.semantics { hideFromAccessibility() },
                )
                Spacer(modifier = Modifier.width(12.dp))
                ArabicText(
                    text = section.openingWords,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = AmiriFontFamily,
                        fontSize = 18.sp,
                        lineHeight = 26.sp,
                        // Absolute: the Arabic is laid out right-to-left, where End is the left.
                        textAlign = TextAlign.Right,
                    ),
                )
            }
        }
    }
}

/**
 * A juz's rows, in one card under its heading: on a phone one per line; on a tablet two per
 * line, paired in order, so the juz stays whole and reads left to right, top to bottom.
 */
@Composable
private fun JuzRowsGroup(
    section: JuzSection,
    surahsByNumber: Map<Int, Surah>,
    twoColumns: Boolean,
    selectedSurahNumber: Int?,
    onOpenSurah: (Int) -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    onInfo: (Int) -> Unit,
) {
    NimazCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = SectionCorner, bottomEnd = SectionCorner),
        colors = NimazCardDefaults.tone(NimazTone.NEUTRAL, NimazCardLevel.RAISED),
        elevation = 0.dp,
    ) {
        val lines = if (twoColumns) section.segments.chunked(2) else section.segments.map { listOf(it) }
        lines.forEachIndexed { index, line ->
            if (index > 0) NimazMenuDivider()
            val cells: @Composable () -> Unit = {
                line.forEach { segment ->
                    // Passes the line's height on to the row's card, so the whole band is the
                    // tap target and the selected highlight fills it.
                    Box(
                        modifier = Modifier.testTag(browseCellTag(segment.surahNumber, segment.firstAyah)),
                        propagateMinConstraints = true,
                    ) {
                        BrowseRow(
                            segment = segment,
                            surah = surahsByNumber[segment.surahNumber],
                            selected = selectedSurahNumber == segment.surahNumber,
                            onOpenSurah = onOpenSurah,
                            onOpenAyah = onOpenAyah,
                            onInfo = onInfo,
                        )
                    }
                }
            }
            if (twoColumns) {
                // An odd last row keeps its half width.
                EqualHeightLine(columns = 2, modifier = Modifier.fillMaxWidth(), content = cells)
            } else {
                Column(modifier = Modifier.fillMaxWidth()) { cells() }
            }
        }
    }
}

/**
 * One line of a tablet's two-column list: [columns] equal-width cells, each at least as tall as
 * the tallest, so a full surah row beside a slim "continued" one does not leave the line ragged.
 *
 * The cells' heights are a *minimum*, never a cap: each is measured with the tallest cell's
 * intrinsic height as its floor and no ceiling, and the line takes the tallest measured height.
 * If an intrinsic ever came out short of the real layout, the line would grow to fit and the
 * pair would differ — it could not cut text off, which is what `Modifier.height(IntrinsicSize.Max)`
 * would do in the same case.
 */
@Composable
private fun EqualHeightLine(
    columns: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        // Whole pixels, the remainder spread so the cells tile the line exactly.
        val cellWidths = (0 until columns).map { width * (it + 1) / columns - width * it / columns }
        val tallest = measurables.withIndex()
            .maxOfOrNull { (i, measurable) -> measurable.maxIntrinsicHeight(cellWidths[i]) } ?: 0
        val placeables = measurables.mapIndexed { i, measurable ->
            measurable.measure(
                Constraints(
                    minWidth = cellWidths[i],
                    maxWidth = cellWidths[i],
                    minHeight = tallest,
                ),
            )
        }
        val height = maxOf(placeables.maxOfOrNull { it.height } ?: 0, constraints.minHeight)
        layout(width, height) {
            var x = 0
            placeables.forEachIndexed { i, placeable ->
                placeable.placeRelative(x, 0)
                x += cellWidths[i]
            }
        }
    }
}

@Composable
private fun BrowseRow(
    segment: JuzSegment,
    surah: Surah?,
    selected: Boolean,
    onOpenSurah: (Int) -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    onInfo: (Int) -> Unit,
) {
    val name = surah?.nameEnglish
        ?: stringResource(R.string.quran_home_surah_fallback, segment.surahNumber)
    if (segment.opensSurah) {
        SurahStartRow(
            segment = segment,
            name = name,
            surah = surah,
            selected = selected,
            onClick = { onOpenSurah(segment.surahNumber) },
            onInfo = { onInfo(segment.surahNumber) },
        )
    } else {
        SurahContinuedRow(
            segment = segment,
            name = name,
            nameArabic = surah?.nameArabic.orEmpty(),
            onClick = { onOpenAyah(segment.surahNumber, segment.firstAyah) },
        )
    }
}

/** A row's whole-row tap target: the same flat, square [NimazCard] a `NimazMenuItem` is. */
@Composable
private fun RowCard(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    NimazCard(
        onClick = onClick,
        selected = selected,
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
        colors = NimazCardDefaults.selectable(
            container = Color.Transparent,
            content = MaterialTheme.colorScheme.onSurface,
            activeContainer = MaterialTheme.colorScheme.primaryContainer,
        ),
        elevation = 0.dp,
    ) { content() }
}

/**
 * "pages 2–49", or "page 1" for a single page — held together with no-break spaces, so a meta
 * line that wraps breaks before it rather than between "pages" and its numbers.
 */
@Composable
private fun pagesText(pages: IntRange): String =
    if (pages.first == pages.last) {
        stringResource(R.string.quran_browse_page_one, pages.first)
    } else {
        stringResource(R.string.quran_browse_pages_span, pages.first, pages.last)
    }.replace(' ', NoBreakSpace)

private const val NoBreakSpace = '\u00A0'

/**
 * A surah that begins in this juz: medallion, name and Arabic name, Makkah or Madinah, then
 * "286 verses · pages 2–49" — or, when it carries on into the next juz, the verses printed
 * here: "verses 1–141 of 286 · pages 2–21". The info button opens the surah's info sheet.
 */
@Composable
private fun SurahStartRow(
    segment: JuzSegment,
    name: String,
    surah: Surah?,
    selected: Boolean,
    onClick: () -> Unit,
    onInfo: () -> Unit,
) {
    RowCard(selected = selected, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(
                    start = NimazMenuDefaults.RowHorizontalPadding,
                    end = 4.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShamsaMedallion(number = segment.surahNumber, size = NimazMenuDefaults.IconWellSize)
            Spacer(modifier = Modifier.width(NimazMenuDefaults.IconTextGap))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // The name gives way ("…") before the Arabic does.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (surah != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        ArabicText(
                            text = surah.nameArabic,
                            size = ArabicTextSize.SMALL,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (surah != null) {
                        // Gold for the sanctuary at Makkah, green for Madinah.
                        val isMeccan = surah.revelationType == RevelationType.MECCAN
                        NimazBadge(
                            text = stringResource(
                                if (isMeccan) R.string.quran_home_makkah else R.string.quran_home_madinah
                            ),
                            size = NimazBadgeSize.SMALL,
                            tone = if (isMeccan) NimazTone.WARNING else NimazTone.SUCCESS,
                            emphasis = NimazBadgeEmphasis.SOFT,
                        )
                    }
                    val verses = if (segment.runsOn) {
                        stringResource(
                            R.string.quran_browse_verses_of,
                            segment.firstAyah,
                            segment.lastAyah,
                            segment.surahAyahCount,
                        )
                    } else {
                        pluralStringResource(
                            R.plurals.quran_browse_verses,
                            segment.surahAyahCount,
                            segment.surahAyahCount,
                        )
                    }
                    Text(
                        text = verses + MetaSeparator + pagesText(segment.pages),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        // Wraps rather than cuts off: on a narrow phone at large text the line
                        // beside the chip runs to a second line.
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            NimazIconButton(
                icon = Icons.Default.Info,
                onClick = onInfo,
                contentDescription = stringResource(R.string.quran_browse_about_surah, name),
                size = NimazIconButtonSize.LARGE,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

/**
 * A surah carried over from the juz before: "Al-Baqara continued", the Arabic name muted, then
 * the verses printed in this juz ("2:253–286", in the accent colour) and their pages. Tapping
 * it opens the surah at the first of those verses.
 */
@Composable
private fun SurahContinuedRow(
    segment: JuzSegment,
    name: String,
    nameArabic: String,
    onClick: () -> Unit,
) {
    RowCard(selected = false, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = NimazMenuDefaults.RowMinHeight)
                .padding(
                    horizontal = NimazMenuDefaults.RowHorizontalPadding,
                    vertical = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(NimazMenuDefaults.IconWellSize),
                contentAlignment = Alignment.Center,
            ) {
                NimazIcon(
                    imageVector = Icons.Default.SubdirectoryArrowRight,
                    contentDescription = null,
                    variant = NimazIconVariant.PRIMARY,
                    iconSize = 20.dp,
                )
            }
            Spacer(modifier = Modifier.width(NimazMenuDefaults.IconTextGap))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.quran_browse_surah_continued, name),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (nameArabic.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        ArabicText(
                            text = nameArabic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            style = TextStyle(
                                fontFamily = AmiriFontFamily,
                                fontSize = 18.sp,
                                lineHeight = 28.sp,
                            ),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // A verse reference — digits and punctuation, the same in every language.
                    Text(
                        text = "${segment.surahNumber}:${segment.firstAyah}–${segment.lastAyah}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Text(
                        text = pagesText(segment.pages),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The exact match a query named, offered above the list it also filtered. */
@Composable
private fun JumpToCard(
    target: QuranSearchQuery,
    onNavigateToJuz: (Int) -> Unit,
    onNavigateToPage: (Int) -> Unit,
    onNavigateToSurah: (Int) -> Unit,
    modifier: Modifier = Modifier,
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

    NimazCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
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
