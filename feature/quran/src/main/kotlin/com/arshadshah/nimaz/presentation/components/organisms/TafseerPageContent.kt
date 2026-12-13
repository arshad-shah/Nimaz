package com.arshadshah.nimaz.presentation.components.organisms

import com.arshadshah.nimaz.domain.model.TafseerPage
import com.arshadshah.nimaz.domain.model.splitTafseerIntoPages
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.QuranTopic
import com.arshadshah.nimaz.domain.model.TafseerHighlight
import com.arshadshah.nimaz.domain.model.TafseerSource
import com.arshadshah.nimaz.domain.model.TafseerText
import com.arshadshah.nimaz.domain.model.TranslationLanguage
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonType
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazChip
import com.arshadshah.nimaz.presentation.components.atoms.NimazChipVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedControl
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedPurpose
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.atoms.QuranOrnamentalDivider
import com.arshadshah.nimaz.presentation.components.atoms.asSegments
import com.arshadshah.nimaz.presentation.components.molecules.NimazBottomSheet
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceTile
import com.arshadshah.nimaz.presentation.components.molecules.NimazConfirmDialog
import com.arshadshah.nimaz.presentation.components.molecules.NimazFieldVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazReaderBottomBar
import com.arshadshah.nimaz.presentation.components.molecules.NimazSheetSectionLabel
import com.arshadshah.nimaz.presentation.components.molecules.NimazTextField
import com.arshadshah.nimaz.presentation.components.molecules.QuranFrame
import com.arshadshah.nimaz.presentation.components.molecules.QuranFrameVariant
import com.arshadshah.nimaz.presentation.components.molecules.TafseerHighlightableText
import com.arshadshah.nimaz.presentation.components.molecules.highlightColors
import com.arshadshah.nimaz.presentation.components.molecules.parseColor
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.theme.asTranslationText
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox

/**
 * What the highlight editor sheet is currently working on: a brand-new highlight
 * from a fresh text selection, or an existing highlight being edited.
 */
private sealed interface EditorTarget {
    data class New(val globalStart: Int, val globalEnd: Int, val snippet: String) : EditorTarget
    data class Existing(val highlight: TafseerHighlight, val snippet: String) : EditorTarget
}

private fun highlightsForPage(
    allHighlights: List<TafseerHighlight>,
    page: TafseerPage
): List<TafseerHighlight> {
    return allHighlights.mapNotNull { highlight ->
        val overlapStart = maxOf(highlight.startOffset, page.globalStartOffset)
        val overlapEnd = minOf(highlight.endOffset, page.globalEndOffset)
        if (overlapStart < overlapEnd) {
            highlight.copy(
                startOffset = overlapStart - page.globalStartOffset,
                endOffset = overlapEnd - page.globalStartOffset
            )
        } else null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TafseerPageContent(
    ayah: Ayah,
    tafseer: TafseerText?,
    highlights: List<TafseerHighlight>,
    selectedSource: TafseerSource,
    availableSources: Set<TafseerSource>,
    // Hoisted to the caller so it can survive an ayah-by-ayah swipe within the
    // same commentary block instead of reopening the block from page 1.
    currentContentPage: Int,
    onContentPageChanged: (Int) -> Unit,
    onSourceSwitch: (TafseerSource) -> Unit,
    onHighlightCreated: (startOffset: Int, endOffset: Int, color: String, note: String?) -> Unit,
    onHighlightUpdated: (highlightId: Long, color: String, note: String?) -> Unit,
    onHighlightDeleted: (highlightId: Long) -> Unit,
    onShare: () -> Unit,
    /**
     * The subjects the corpus files this verse under (schemaVersion 24). Shown as chips under
     * the verse, on the first content page only — they belong to the *verse*, and a block can
     * span nine of them.
     */
    topics: List<QuranTopic> = emptyList(),
    onTopicClick: (topicId: Int) -> Unit = {},
    /**
     * Language of the translation printed above the commentary — it decides the face, direction
     * and leading. Urdu is Nastaliq; without this the app's Latin body face carries no
     * Arabic-script glyphs at all and the system substitutes a Naskh fallback.
     */
    translationLanguage: TranslationLanguage = TranslationLanguage.ENGLISH,
    modifier: Modifier = Modifier,
    onNotesClick: () -> Unit = {},
    onSelectionActive: (Boolean) -> Unit = {},
    textSize: Float = 16f,
    /**
     * The verse's place in the surah, for verse-by-verse arrows. With [ayahCount] > 0 the bar's
     * arrows step through this commentary's pages and then on to the neighbouring verse
     * ([onPreviousAyah]/[onNextAyah]), and its position reads "255 / 286". Left at 0 the arrows
     * page the commentary only, as they did before.
     */
    ayahIndex: Int = 0,
    ayahCount: Int = 0,
    onPreviousAyah: () -> Unit = {},
    onNextAyah: () -> Unit = {},
) {
    var editorTarget by remember { mutableStateOf<EditorTarget?>(null) }

    // Live text selection (page-local to [currentContentPage]); -1 means none.
    var selStart by remember { mutableIntStateOf(-1) }
    var selEnd by remember { mutableIntStateOf(-1) }
    // Bumped to tell the text layer to drop its current selection.
    var clearSelectionToken by remember { mutableIntStateOf(0) }

    val tafseerPages = remember(tafseer?.text) {
        if (tafseer != null && tafseer.text.isNotBlank()) splitTafseerIntoPages(tafseer.text) else emptyList()
    }
    val totalContentPages = tafseerPages.size
    val tafseerFullText = tafseer?.text ?: ""
    // Guards a hoisted page index against a shorter page count after a source
    // switch or a block change that hasn't propagated a reset yet.
    val safeContentPage = currentContentPage.coerceIn(0, (totalContentPages - 1).coerceAtLeast(0))

    fun clearSelection() {
        selStart = -1
        selEnd = -1
        clearSelectionToken++
    }

    // Dismiss any in-progress selection when the page or ayah changes.
    LaunchedEffect(safeContentPage, tafseer?.id) { clearSelection() }


    val hasSelection = selStart in 0..tafseerFullText.length && selEnd > selStart
    // The selection in whole-text offsets, and the highlight it lands on, if any.
    val selectedPage = tafseerPages.getOrNull(safeContentPage)
    val selectionGlobal = selectedPage?.takeIf { hasSelection }?.let { page ->
        val s = selStart.coerceIn(0, page.text.length)
        val e = selEnd.coerceIn(s, page.text.length)
        (page.globalStartOffset + s) to (page.globalStartOffset + e)
    }
    val selectedHighlight = selectionGlobal?.let { (gs, ge) ->
        highlights.firstOrNull { it.startOffset < ge && it.endOffset > gs }
    }
    fun highlightSelection() {
        val (gs, ge) = selectionGlobal ?: return
        val existing = selectedHighlight
        editorTarget = if (existing != null) {
            val s = existing.startOffset.coerceIn(0, tafseerFullText.length)
            val e = existing.endOffset.coerceIn(s, tafseerFullText.length)
            EditorTarget.Existing(existing, tafseerFullText.substring(s, e))
        } else {
            EditorTarget.New(gs, ge, tafseerFullText.substring(gs.coerceAtMost(tafseerFullText.length), ge.coerceAtMost(tafseerFullText.length)))
        }
        clearSelection()
    }
    LaunchedEffect(hasSelection) { onSelectionActive(hasSelection) }

    val sources = TafseerSource.entries

    Column(modifier = modifier.fillMaxSize()) {
        // ── Source switcher (top) — the house segmented control ──
        if (sources.size > 1) {
            NimazSegmentedControl(
                options = sources.map { it.displayName }.asSegments(),
                selectedIndex = sources.indexOf(selectedSource).coerceAtLeast(0),
                onSelect = { onSourceSwitch(sources[it]) },
                purpose = NimazSegmentedPurpose.VIEW,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        // ── Scrollable Content ──
        Box(modifier = Modifier.weight(1f)) {
            val scrollbarScrollState = rememberScrollState()
            // A new page, or a new block, starts at its top. The scroll position used to carry
            // over, so reading to the end of a page and tapping Next opened the next one at its
            // end.
            LaunchedEffect(safeContentPage, tafseer?.id) { scrollbarScrollState.scrollTo(0) }
            NimazScrollbarBox(
                state = scrollbarScrollState,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(scrollbarScrollState)
                        .padding(bottom = 16.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                            // Arabic ayah text on first content page
                            if (safeContentPage == 0) {
                                ArabicText(
                                    text = ayah.textArabic,
                                    size = ArabicTextSize.LARGE,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp)
                                )
                                QuranOrnamentalDivider()

                                val translation = ayah.translation
                                if (!translation.isNullOrBlank()) {
                                    Text(
                                        text = translation,
                                        style = MaterialTheme.typography.bodyMedium
                                            .asTranslationText(translationLanguage),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp)
                                    )
                                    QuranOrnamentalDivider()
                                }

                                if (topics.isNotEmpty()) {
                                    AyahTopicChips(
                                        topics = topics,
                                        onTopicClick = onTopicClick,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }
                            }

                            if (safeContentPage > 0 && topics.isNotEmpty()) {
                                var expanded by remember { mutableStateOf(false) }
                                NimazButton(
                                    text = stringResource(R.string.quran_ayah_topics),
                                    onClick = { expanded = !expanded },
                                    variant = NimazButtonVariant.TEXT,
                                )
                                if (expanded) AyahTopicChips(topics, onTopicClick)
                            }

                            // Tafseer text
                            if (tafseerPages.isNotEmpty() && tafseer != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                // Says what it's showing: a block covers a contiguous ayah
                                // range, not just the ayah currently on screen (#329).
                                Text(
                                    text = if (tafseer.ayahStart == tafseer.ayahEnd) {
                                        stringResource(
                                            R.string.tafseer_commentary_range_single,
                                            tafseer.surahNumber,
                                            tafseer.ayahStart
                                        )
                                    } else {
                                        stringResource(
                                            R.string.tafseer_commentary_range_span,
                                            tafseer.surahNumber,
                                            tafseer.ayahStart,
                                            tafseer.ayahEnd
                                        )
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                // Discoverability hint for the long-press gesture. It sits above
                                // the commentary, not after it: once the bar grew verse arrows,
                                // a full page of commentary pushed a trailing hint off a phone's
                                // first screen.
                                if (highlights.isEmpty() && !hasSelection) {
                                    TafseerHighlightHint()
                                }
                                AnimatedContent(
                                    targetState = safeContentPage,
                                    transitionSpec = {
                                        if (targetState > initialState) {
                                            androidx.compose.animation.slideInHorizontally { it } togetherWith
                                                    androidx.compose.animation.slideOutHorizontally { -it }
                                        } else {
                                            androidx.compose.animation.slideInHorizontally { -it } togetherWith
                                                    androidx.compose.animation.slideOutHorizontally { it }
                                        }
                                    },
                                    label = "tafseer_page"
                                ) { pageIndex ->
                                    val animPage =
                                        tafseerPages[pageIndex.coerceIn(0, tafseerPages.lastIndex)]
                                    val animHighlights = highlightsForPage(highlights, animPage)

                                    TafseerHighlightableText(
                                        text = animPage.text,
                                        highlights = animHighlights,
                                        onSelectionChange = { start, end ->
                                            if (start < 0) {
                                                selStart = -1; selEnd = -1
                                            } else {
                                                selStart = start; selEnd = end
                                            }
                                        },
                                        onHighlightTapped = { tapped ->
                                            // Remapped to page-local; resolve the full highlight by id.
                                            val full = highlights.find { it.id == tapped.id }
                                            if (full != null) {
                                                val s =
                                                    full.startOffset.coerceIn(0, tafseerFullText.length)
                                                val e =
                                                    full.endOffset.coerceIn(s, tafseerFullText.length)
                                                editorTarget = EditorTarget.Existing(
                                                    highlight = full,
                                                    snippet = tafseerFullText.substring(s, e)
                                                )
                                                clearSelection()
                                            }
                                        },
                                        clearSelectionToken = clearSelectionToken,
                                        textSize = textSize,
                                        onHighlightSelection = { start, end ->
                                            val s = start.coerceIn(0, animPage.text.length)
                                            val e = end.coerceIn(s, animPage.text.length)
                                            if (s < e) editorTarget = EditorTarget.New(
                                                animPage.globalStartOffset + s,
                                                animPage.globalStartOffset + e,
                                                animPage.text.substring(s, e),
                                            )
                                        },
                                    )
                                }
                            } else {
                                TafseerEmptyState(
                                    selectedSource = selectedSource,
                                    availableSources = availableSources,
                                    onSourceSwitch = onSourceSwitch
                                )
                            }

                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        // ── Bottom bar (page nav + actions) — matches the Dua/Hadith readers ──
        // With a surah to move through, the arrows are the reader's way through the tafseer:
        // a long commentary's pages first, then on to the next verse, so a reader never has to
        // go back to the Quran to read the following ayah's commentary.
        val byAyah = ayahCount > 0
        val pageBack = safeContentPage > 0
        val pageOn = safeContentPage < totalContentPages - 1
        val pagePosition = stringResource(R.string.quran_home_page_format, safeContentPage + 1)
        // While words are selected, the bar *is* the selection's actions. The system menu
        // appends Highlight after Copy, Select all, Read aloud and every app that handles text,
        // so on most phones it was last or behind the overflow (#798).
        if (hasSelection) TafseerSelectionBar(
            editing = selectedHighlight != null,
            onHighlight = ::highlightSelection,
            onCancel = ::clearSelection,
        ) else NimazReaderBottomBar(
            currentPage = if (byAyah) ayahIndex else safeContentPage,
            pageCount = if (byAyah) ayahCount else totalContentPages,
            onPrev = {
                when {
                    pageBack -> onContentPageChanged(safeContentPage - 1)
                    byAyah && ayahIndex > 0 -> onPreviousAyah()
                }
            },
            onNext = {
                when {
                    pageOn -> onContentPageChanged(safeContentPage + 1)
                    byAyah && ayahIndex < ayahCount - 1 -> onNextAyah()
                }
            },
            prevContentDescription = stringResource(
                if (!byAyah || pageBack) R.string.cd_previous_page else R.string.cd_previous_ayah_audio
            ),
            nextContentDescription = stringResource(
                if (!byAyah || pageOn) R.string.cd_next_page else R.string.cd_next_ayah_audio
            ),
            canGoPrevious = pageBack || (byAyah && ayahIndex > 0),
            canGoNext = pageOn || (byAyah && ayahIndex < ayahCount - 1),
            indicator = if (byAyah) {
                val verse = "${ayah.ayahNumber} / $ayahCount"
                if (totalContentPages > 1) "$verse · $pagePosition" else verse
            } else {
                null
            },
        ) {
            NimazPillActionButton(
                icon = Icons.Outlined.EditNote,
                contentDescription = stringResource(R.string.cd_notes),
                onClick = onNotesClick
            )
            NimazPillActionButton(
                icon = Icons.Default.Share,
                contentDescription = stringResource(R.string.cd_share_tafseer),
                onClick = onShare
            )
        }
    }

    // ── Unified highlight editor sheet (create + edit in one step) ──
    editorTarget?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isEditing = target is EditorTarget.Existing
        val snippet = when (target) {
            is EditorTarget.New -> target.snippet
            is EditorTarget.Existing -> target.snippet
        }
        val initialColor = when (target) {
            is EditorTarget.New -> highlightColors.first().first
            is EditorTarget.Existing -> target.highlight.color
        }
        val initialNote = when (target) {
            is EditorTarget.New -> ""
            is EditorTarget.Existing -> target.highlight.note.orEmpty()
        }

        NimazBottomSheet(
            onDismissRequest = { editorTarget = null },
            sheetState = sheetState,
            title = stringResource(if (isEditing) R.string.tafseer_edit_highlight else R.string.tafseer_highlight),
            icon = Icons.Outlined.EditNote,
            onClose = { editorTarget = null },
            scrollable = true
        ) {
            HighlightEditorSheetContent(
                snippet = snippet,
                initialColor = initialColor,
                initialNote = initialNote,
                isEditing = isEditing,
                onSave = { color, note ->
                    when (target) {
                        is EditorTarget.New -> onHighlightCreated(
                            target.globalStart,
                            target.globalEnd,
                            color,
                            note.ifBlank { null }
                        )

                        is EditorTarget.Existing -> onHighlightUpdated(
                            target.highlight.id,
                            color,
                            note.ifBlank { null }
                        )
                    }
                    editorTarget = null
                    clearSelection()
                },
                onDelete = (target as? EditorTarget.Existing)?.let { existing ->
                    {
                        onHighlightDeleted(existing.highlight.id)
                        editorTarget = null
                    }
                },
                onCancel = { editorTarget = null }
            )
        }
    }

}

// ── Long-press discoverability hint ───────────────────────────────────────────

/**
 * The tafseer's bottom bar while words are selected: Highlight (or Edit highlight, when the
 * selection lands on one) as the primary action, and Cancel to let the selection go.
 */
@Composable
internal fun TafseerSelectionBar(
    editing: Boolean,
    onHighlight: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NimazButton(
            text = stringResource(R.string.cancel),
            onClick = onCancel,
            variant = NimazButtonVariant.OUTLINED,
            type = NimazButtonType.PILL,
            modifier = Modifier.weight(1f),
        )
        NimazButton(
            text = stringResource(if (editing) R.string.tafseer_edit_highlight else R.string.tafseer_highlight),
            onClick = onHighlight,
            variant = NimazButtonVariant.FILLED,
            type = NimazButtonType.PILL,
            leadingIcon = Icons.Outlined.EditNote,
            modifier = Modifier.weight(2f),
        )
    }
}

@Composable
private fun TafseerHighlightHint() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        NimazIcon(
            imageVector = Icons.Outlined.TouchApp,
            contentDescription = null,
            variant = NimazIconVariant.MUTED,
            iconSize = 16.dp
        )
        Text(
            text = stringResource(R.string.tafseer_highlight_hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ── Highlight editor (one-step colour + note) ─────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HighlightEditorSheetContent(
    snippet: String,
    initialColor: String,
    initialNote: String,
    isEditing: Boolean,
    onSave: (color: String, note: String) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedColor by remember(initialColor) { mutableStateOf(initialColor) }
    var noteText by remember(initialNote) { mutableStateOf(initialNote) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        // Highlighted snippet preview, tinted with the chosen colour.
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = parseColor(selectedColor).copy(alpha = 0.25f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (snippet.length > 200) snippet.take(200) + "…" else snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Colour picker (the previously-separate step, now inline). A choice made by eye, so
        // picture tiles: each colour a radio with its name under it, the chosen one outlined in
        // primary with the filled mark in its corner — the app's one look for a chosen picture.
        // Each tile is as wide as its name (64dp at least, so short names sit evenly) and the
        // row wraps rather than squeezing: five equal fifths cut "Merah jambu" to "Mer…" on a
        // 360dp phone at 130% text.
        NimazSheetSectionLabel(text = stringResource(R.string.tafseer_colour))
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(NimazChoiceDefaults.Gap),
            verticalArrangement = Arrangement.spacedBy(NimazChoiceDefaults.Gap),
        ) {
            highlightColors.forEach { (hex, name) ->
                NimazChoiceTile(
                    label = stringResource(name),
                    selected = hex == selectedColor,
                    onClick = { selectedColor = hex },
                    modifier = Modifier
                        .widthIn(min = 64.dp)
                        .width(IntrinsicSize.Max),
                    pictureModifier = Modifier.size(40.dp),
                    pictureShape = CircleShape,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(parseColor(hex)),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Note (optional).
        NimazTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = stringResource(R.string.tafseer_note_optional),
            variant = NimazFieldVariant.NOTE,
            placeholder = stringResource(R.string.tafseer_add_note),
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Actions: a high-emphasis primary "Save" (issue #208), plus delete when editing.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onDelete != null) {
                NimazButton(
                    text = stringResource(R.string.delete),
                    onClick = { showDeleteConfirm = true },
                    variant = NimazButtonVariant.DESTRUCTIVE,
                    type = NimazButtonType.PILL,
                    leadingIcon = Icons.Default.Delete,
                    modifier = Modifier.weight(1f)
                )
            } else {
                NimazButton(
                    text = stringResource(R.string.cancel),
                    onClick = onCancel,
                    variant = NimazButtonVariant.OUTLINED,
                    type = NimazButtonType.PILL,
                    modifier = Modifier.weight(1f)
                )
            }
            NimazButton(
                text = stringResource(R.string.save),
                onClick = { onSave(selectedColor, noteText) },
                variant = NimazButtonVariant.FILLED,
                type = NimazButtonType.PILL,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showDeleteConfirm && onDelete != null) {
        NimazConfirmDialog(
            title = stringResource(R.string.tafseer_delete_highlight_title),
            message = stringResource(R.string.tafseer_delete_highlight_message),
            confirmText = stringResource(R.string.delete),
            cancelText = stringResource(R.string.cancel),
            titleIcon = Icons.Default.Delete,
            isDestructive = true,
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

// ── Empty State ────────────────────────────────────────────────────────────────

@Composable
private fun TafseerEmptyState(
    selectedSource: TafseerSource,
    availableSources: Set<TafseerSource>,
    onSourceSwitch: (TafseerSource) -> Unit,
    modifier: Modifier = Modifier
) {
    val alternate = TafseerSource.entries
        .firstOrNull { it != selectedSource && it in availableSources }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(
                R.string.tafseer_no_commentary_format,
                selectedSource.displayName
            ),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (alternate != null) {
                stringResource(
                    R.string.tafseer_alternate_has_commentary_format,
                    alternate.displayName
                )
            } else {
                stringResource(R.string.tafseer_no_commentary_anywhere)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (alternate != null) {
            NimazButton(
                text = stringResource(R.string.tafseer_read_in_format, alternate.displayName),
                onClick = { onSourceSwitch(alternate) },
                variant = NimazButtonVariant.TEXT
            )
        }
    }
}


// ==================== PREVIEWS ====================

private val previewAyah = Ayah(
    id = 255,
    surahNumber = 2,
    ayahNumber = 255,
    textArabic = "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ",
    textSimple = "Allahu la ilaha illa huwa al-hayyu al-qayyum",
    juzNumber = 3,
    hizbNumber = 5,
    rubNumber = 20,
    pageNumber = 42,
    sajdaType = null,
    sajdaNumber = null,
    translation = "Allah - there is no deity except Him, the Ever-Living, the Sustainer of existence."
)

private val previewTafseer = TafseerText(
    id = 1L,
    surahNumber = 2,
    ayahStart = 255,
    ayahEnd = 255,
    tafseerId = "ibn_kathir_en",
    text = "This is Ayat al-Kursi, and great virtues have been narrated about it. " +
            "It contains the greatest name of Allah, by which when He is called, He " +
            "responds, and when He is asked, He gives. The ayah affirms the oneness " +
            "of Allah and His perfect, eternal attributes: He is the Ever-Living who " +
            "never dies, and the Sustainer who maintains all of creation. Neither " +
            "drowsiness nor sleep overtakes Him, for these are signs of imperfection " +
            "from which He is free."
)

private val previewHighlights = listOf(
    TafseerHighlight(
        id = 1L,
        ayahId = 255,
        tafseerId = "ibn_kathir_en",
        startOffset = 0,
        endOffset = 16,
        color = "#FDE68A",
        note = "Ayat al-Kursi",
        createdAt = 0L,
        updatedAt = 0L
    )
)

@Composable
private fun TafseerPageContentShowcase() {
    TafseerPageContent(
        ayah = previewAyah,
        tafseer = previewTafseer,
        highlights = previewHighlights,
        selectedSource = TafseerSource.IBN_KATHIR,
        availableSources = setOf(TafseerSource.IBN_KATHIR, TafseerSource.MAARIFUL_QURAN),
        currentContentPage = 0,
        onContentPageChanged = {},
        onSourceSwitch = {},
        onHighlightCreated = { _, _, _, _ -> },
        onHighlightUpdated = { _, _, _ -> },
        onHighlightDeleted = {},
        onShare = {}
    )
}

@Preview(showBackground = true, name = "TafseerPageContent — Light")
@Composable
private fun TafseerPageContentLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        TafseerPageContentShowcase()
    }
}

@Preview(showBackground = true, name = "TafseerPageContent — Dark")
@Composable
private fun TafseerPageContentDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        TafseerPageContentShowcase()
    }
}

/**
 * The subjects a verse is filed under, as chips.
 *
 * Capped at six. "Allah" and "Quran" are cited by hundreds of verses each, so a busy verse can
 * carry a dozen topics and the row would push the commentary itself off the first screen — the
 * chips are a doorway out of this verse, not the reason to be on it. They are ordered by how
 * many verses the subject covers, so the six shown are the substantial ones.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AyahTopicChips(
    topics: List<QuranTopic>,
    onTopicClick: (topicId: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.quran_ayah_topics),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            topics.take(MAX_AYAH_TOPICS).forEach { topic ->
                NimazChip(
                    text = topic.name,
                    onClick = { onTopicClick(topic.id) },
                    variant = NimazChipVariant.SUGGESTION
                )
            }
        }
    }
}

private const val MAX_AYAH_TOPICS = 6
