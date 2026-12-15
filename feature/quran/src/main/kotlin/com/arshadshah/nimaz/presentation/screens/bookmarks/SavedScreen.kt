package com.arshadshah.nimaz.presentation.screens.bookmarks

import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.IconButtonDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.share.ContentShareManager
import com.arshadshah.nimaz.core.share.Shareables
import com.arshadshah.nimaz.domain.model.BookmarkType
import com.arshadshah.nimaz.domain.model.SavedKind
import com.arshadshah.nimaz.domain.model.UnifiedBookmark
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedControl
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedPurpose
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedWidth
import com.arshadshah.nimaz.presentation.components.atoms.asSegments
import com.arshadshah.nimaz.presentation.components.molecules.NimazDialog
import com.arshadshah.nimaz.presentation.components.molecules.NimazDialogCancelButton
import com.arshadshah.nimaz.presentation.components.molecules.NimazDialogDestructiveButton
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownChoiceList
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownChoiceRow
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownMenu
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownRow
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyStateContainer
import com.arshadshah.nimaz.presentation.components.molecules.nimazEmptyStateItem
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NoteEditorSheet
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazMenuAction
import com.arshadshah.nimaz.presentation.components.organisms.NimazSearchBar
import com.arshadshah.nimaz.presentation.components.organisms.SavedItemBadge
import com.arshadshah.nimaz.presentation.components.organisms.SavedItemCard
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazPalette
import com.arshadshah.nimaz.presentation.viewmodel.quran.BookmarkSortOrder
import com.arshadshah.nimaz.presentation.viewmodel.quran.BookmarkStatsUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.BookmarksEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.BookmarksViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

/**
 * Everything the user has marked, whatever it is about.
 *
 * App-wide, and always was: the store is one `bookmarks` table keyed by `(kind, target_id)`, so
 * the Qur'an section's own "Favorites" tab and this screen were two views of overlapping rows
 * with no way to see them together. Two axes now — **what** (Qur'an / Hadith / Dua) and **how**
 * (bookmarked / favourited / annotated) — because those are the two questions a reader arrives
 * with, and one of them had no answer at all before: a note was invisible unless you happened to
 * open the row that carried it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(
    onNavigateBack: () -> Unit,
    onNavigateToQuranAyah: (Int, Int) -> Unit,
    onNavigateToHadith: (String, Int) -> Unit,
    onNavigateToDua: (String) -> Unit,
    viewModel: BookmarksViewModel = hiltViewModel(),
    /**
     * The source to open filtered to — `QuranSaved` opens on the Qur'an, `HadithBookmarks` on
     * hadith. Null is `AllBookmarks`: everything. The reader can change it like any other filter.
     */
    initialFilter: BookmarkType? = null,
) {
    // Re-runs on Back and rotation; the ViewModel applies the entry filter once (#719).
    LaunchedEffect(initialFilter) {
        if (initialFilter != null) viewModel.onEvent(BookmarksEvent.ApplyEntryFilter(initialFilter))
    }
    val state by viewModel.bookmarksState.collectAsStateWithLifecycle()
    val statsState by viewModel.statsState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }

    // The bookmark whose note is being edited (null = no editor showing), held as its id in
    // rememberSaveable and re-read from the list: the bookmark itself in plain remember was
    // dropped by a rotation, closing the editor on a half-written note (#741). The overflow
    // menu is an anchored dropdown owned by each card.
    var noteTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    val noteTarget = noteTargetId?.let { id -> state.allBookmarks.firstOrNull { it.id == id } }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Drive the Undo snackbar off the most recently deleted bookmark.
    val removedMessage = stringResource(R.string.bookmark_removed)
    val undoLabel = stringResource(R.string.undo)
    val deletedId = state.recentlyDeleted?.id
    LaunchedEffect(deletedId) {
        if (deletedId != null) {
            val result = snackbarHostState.showSnackbar(
                message = removedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.onEvent(BookmarksEvent.UndoDelete)
            } else {
                viewModel.onEvent(BookmarksEvent.DismissUndo)
            }
        }
    }

    // A failed write goes to the same snackbar, and only there: the bookmarks on screen
    // are still correct, so a delete that did not go through must not take the list with
    // it. No action — there is nothing useful to offer beyond trying again by hand.
    val writeError = state.writeError
    // Resolved in composition, not with `context.getString` inside the effect. A Context read
    // through LocalContext.current does not re-resolve when the configuration changes, so a
    // locale or font-scale change would leave the snackbar reading from the old resources —
    // which is what `LocalContextGetResourceValueCall` is pointing at. The Undo snackbar above
    // already does it this way; this is the same shape, with a @StringRes that varies.
    val writeErrorMessage = writeError?.let { stringResource(it.message) }
    LaunchedEffect(writeError) {
        if (writeErrorMessage != null) {
            snackbarHostState.showSnackbar(
                message = writeErrorMessage,
                duration = SnackbarDuration.Short,
            )
            viewModel.onEvent(BookmarksEvent.DismissWriteError)
        }
    }

    if (showClearAllDialog) {
        ClearAllBookmarksDialog(
            total = statsState.totalBookmarks,
            onConfirm = { viewModel.onEvent(BookmarksEvent.ClearAllBookmarks) },
            onDismiss = { showClearAllDialog = false },
        )
    }

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.saved),
                subtitle = if (statsState.totalBookmarks > 0) {
                    stringResource(R.string.bookmarks_count, statsState.totalBookmarks)
                } else null,
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (state.allBookmarks.isNotEmpty()) {
                        // Three controls, because there are three jobs. One menu holding the
                        // corpus filter, the sort order *and* an irreversible wipe made the
                        // reader read a list of unrelated options to find any of them, and put
                        // "Clear everything saved" one slip below "A–Z".
                        // Tinted while a corpus is chosen, so a filtered list never looks like an
                        // empty one.
                        NimazIconButton(
                            icon = Icons.Default.FilterList,
                            onClick = { filterMenuExpanded = true },
                            contentDescription = stringResource(R.string.saved_show),
                            colors = if (state.selectedFilter != null) {
                                IconButtonDefaults.iconButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                null
                            },
                        )
                        NimazDropdownMenu(
                            expanded = filterMenuExpanded,
                            onDismissRequest = { filterMenuExpanded = false },
                        ) {
                            // Each row carries its count, which is what the corpus tab strip
                            // was really for — telling you there is nothing under Hadith
                            // before you tap it.
                            NimazDropdownChoiceList(items = savedCorpusOptions(statsState)) { (type, label) ->
                                NimazDropdownChoiceRow(
                                    text = label,
                                    selected = state.selectedFilter == type,
                                    onClick = {
                                        filterMenuExpanded = false
                                        viewModel.onEvent(BookmarksEvent.SetFilter(type))
                                    },
                                )
                            }
                        }

                        NimazIconButton(
                            icon = Icons.AutoMirrored.Filled.Sort,
                            onClick = { sortMenuExpanded = true },
                            contentDescription = stringResource(R.string.bookmarks_sort),
                        )
                        NimazDropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                        ) {
                            NimazDropdownChoiceList(items = BookmarkSortOrder.entries) { order ->
                                NimazDropdownChoiceRow(
                                    text = stringResource(order.labelRes()),
                                    selected = state.sortOrder == order,
                                    onClick = {
                                        sortMenuExpanded = false
                                        viewModel.onEvent(BookmarksEvent.SetSortOrder(order))
                                    },
                                )
                            }
                        }

                        NimazIconButton(
                            icon = Icons.Default.MoreVert,
                            onClick = { overflowExpanded = true },
                            contentDescription = stringResource(R.string.cd_more_options),
                        )
                        NimazDropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false },
                        ) {
                            NimazDropdownRow(
                                text = stringResource(R.string.bookmarks_clear_all),
                                leadingIcon = Icons.Filled.DeleteSweep,
                                destructive = true,
                                onClick = {
                                    overflowExpanded = false
                                    showClearAllDialog = true
                                },
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        val readError = state.error
        when {
            state.isLoading && state.allBookmarks.isEmpty() -> {
                NimazLoadingState(modifier = Modifier.padding(paddingValues))
            }

            // Before the empty branch: an empty list is also what a failed load leaves
            // behind, and "no bookmarks yet" is a painful thing to tell someone who has
            // saved a hundred of them.
            readError != null -> NimazErrorState(
                title = stringResource(readError.message),
                message = stringResource(R.string.bookmarks_load_failed_body),
                kind = readError.kind,
                details = readError.details,
                primaryAction = NimazErrorDefaults.retry(
                    onRetry = { viewModel.onEvent(BookmarksEvent.Retry) },
                    label = stringResource(R.string.try_again),
                ),
                modifier = Modifier.padding(paddingValues),
            )

            // Centred and wrapping its content, as Khatam's is. The card took `fillMaxSize`, so
            // the message sat at the top of a white card running to the bottom of the screen.
            state.allBookmarks.isEmpty() -> NimazEmptyStateContainer(
                modifier = Modifier
                    .padding(paddingValues)
                    .padding(20.dp),
            ) {
                NimazEmptyState(
                    title = stringResource(R.string.no_bookmarks_yet),
                    message = stringResource(R.string.no_bookmarks_hint),
                    icon = Icons.Default.Bookmark,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
            }

            else -> {
                val scrollbarState = rememberLazyListState()
                NimazScrollbarBox(
                    state = scrollbarState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                ) {
                    LazyColumn(
                        state = scrollbarState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = SavedListGutter, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            NimazSearchBar(
                                query = state.searchQuery,
                                onQueryChange = {
                                    viewModel.onEvent(BookmarksEvent.SetSearchQuery(it))
                                },
                                onClear = { viewModel.onEvent(BookmarksEvent.SetSearchQuery("")) },
                                placeholder = stringResource(R.string.bookmarks_search_placeholder)
                            )
                        }

                        // **One** tab row. Kind and corpus are still independent axes — "my notes
                        // on hadith" is a real question — but two stacked segmented strips above a
                        // search field is three rows of chrome before a single result, and on a
                        // phone both scrolled horizontally with their ends cut off. Kind stays on
                        // screen because it is the axis people actually browse by; corpus moves
                        // into the app-bar menu beside sort, where it is one tap away and states
                        // its current value.
                        item {
                            SavedKindTabs(
                                selectedKind = state.selectedKind,
                                allCount = statsState.totalBookmarks,
                                bookmarkCount = statsState.bookmarkCount,
                                favouriteCount = statsState.favouriteCount,
                                noteCount = statsState.noteCount,
                                onKindSelected = { viewModel.onEvent(BookmarksEvent.SetKind(it)) }
                            )
                        }

                        if (state.filteredBookmarks.isEmpty()) {
                            // Centred in the space under the search field and tabs, which stay put.
                            nimazEmptyStateItem(scrollbarState) {
                                NimazEmptyState(
                                    title = stringResource(R.string.bookmarks_no_matches),
                                    message = stringResource(R.string.bookmarks_no_matches_hint),
                                    icon = Icons.Default.Bookmark,
                                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                                        .copy(alpha = 0.5f),
                                )
                            }
                        }

                        items(
                            items = state.filteredBookmarks,
                            key = { it.id }
                        ) { bookmark ->
                            BookmarkSavedCard(
                                bookmark = bookmark,
                                onClick = {
                                    bookmark.navigate(
                                        onNavigateToQuranAyah,
                                        onNavigateToHadith,
                                        onNavigateToDua
                                    )
                                },
                                onDelete = { viewModel.onEvent(BookmarksEvent.DeleteBookmark(bookmark.id)) },
                                onEditNote = { noteTargetId = bookmark.id },
                                onShare = {
                                    ContentShareManager.shareText(
                                        context,
                                        Shareables.bookmark(
                                            context,
                                            title = bookmark.title,
                                            arabicText = bookmark.arabicText,
                                            note = bookmark.note,
                                        )
                                    )
                                },
                            )
                        }

                        item { Spacer(modifier = Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }

    // Note editor sheet.
    noteTarget?.let { target ->
        NoteEditorSheet(
            subject = target.title,
            initialNote = target.note,
            onDismiss = { noteTargetId = null },
            onSave = { note ->
                viewModel.onEvent(BookmarksEvent.EditNote(target.id, note))
                noteTargetId = null
            }
        )
    }
}

/**
 * The **how** axis: bookmarked, favourited, annotated.
 *
 * Favouriting only exists for the Qur'an, so this row is honest about being a Qur'an-heavy
 * filter — the count says so rather than the label needing to.
 */
@Composable
private fun SavedKindTabs(
    selectedKind: SavedKind?,
    allCount: Int,
    bookmarkCount: Int,
    favouriteCount: Int,
    noteCount: Int,
    onKindSelected: (SavedKind?) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        "${stringResource(R.string.all)}  $allCount",
        "${stringResource(R.string.bookmarks)}  $bookmarkCount",
        "${stringResource(R.string.favorites)}  $favouriteCount",
        "${stringResource(R.string.notes)}  $noteCount",
    )
    val selectedIndex = when (selectedKind) {
        null -> 0
        SavedKind.BOOKMARK -> 1
        SavedKind.FAVOURITE -> 2
        SavedKind.NOTE -> 3
    }
    NimazSegmentedControl(
        options = tabs.asSegments(),
        selectedIndex = selectedIndex,
        onSelect = { index ->
            onKindSelected(
                when (index) {
                    1 -> SavedKind.BOOKMARK
                    2 -> SavedKind.FAVOURITE
                    3 -> SavedKind.NOTE
                    else -> null
                }
            )
        },
        width = NimazSegmentedWidth.WRAP,
        purpose = NimazSegmentedPurpose.VIEW,
        // The list pads its items by [SavedListGutter], so a scroll row inside it ends 20 dp short
        // of the screen and sliced the tray's rounded end off mid-cell. The row bleeds out to both
        // screen edges instead and puts the gutter back *inside* the scroll: at rest the tray
        // starts where every other row does, and its end always has the same 20 dp of air — it
        // fits on a 411 dp phone, and on a narrower one (or in German) it scrolls rather than
        // being cut.
        modifier = modifier
            .layout { measurable, constraints ->
                val bleed = SavedListGutter.roundToPx()
                val width = constraints.maxWidth + bleed * 2
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
            }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = SavedListGutter)
    )
}

/** The Saved list's side gutter, shared by the list and the tab row that bleeds through it. */
private val SavedListGutter = 20.dp

/**
 * The corpus rows for the app-bar menu: every type, each with its count.
 *
 * A list rather than a segmented strip because it lives in a menu now — see the note at the
 * call site for why the second tab row went away.
 */
@Composable
private fun savedCorpusOptions(
    stats: BookmarkStatsUiState,
): List<Pair<BookmarkType?, String>> = listOf(
    null to "${stringResource(R.string.all)}  ${stats.totalBookmarks}",
    BookmarkType.QURAN to "${stringResource(R.string.quran_type)}  ${stats.quranCount}",
    BookmarkType.HADITH to "${stringResource(R.string.hadith_type)}  ${stats.hadithCount}",
    BookmarkType.DUA to "${stringResource(R.string.dua_type)}  ${stats.duaCount}",
)

@Composable
private fun BookmarkSavedCard(
    bookmark: UnifiedBookmark,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onEditNote: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typeLabel = bookmark.type.label()
    SavedItemCard(
        title = bookmark.title,
        timestamp = bookmark.createdAt,
        onClick = onClick,
        // A verse can be bookmarked *and* favourited *and* annotated — the store keeps two
        // flags and a note on one row — so the card carries every kind it has: the first as its
        // tile, the second as the tile's corner mark.
        badges = bookmark.kinds.sortedBy { it.ordinal }.map { it.badge() },
        // The corpus, and the source when it says more than the corpus does, as quiet meta.
        meta = listOfNotNull(
            typeLabel,
            bookmark.subtitle.takeIf { it.isNotBlank() && !it.equals(typeLabel, ignoreCase = true) },
        ),
        arabicText = bookmark.arabicText,
        note = bookmark.note,
        // A long swipe deletes: the screen backs it with the Undo snackbar.
        actions = listOf(
            NimazMenuAction(
                text = stringResource(R.string.edit_note),
                icon = Icons.Default.Edit,
                onClick = onEditNote,
            ),
            NimazMenuAction(
                text = stringResource(R.string.share),
                icon = Icons.Default.Share,
                onClick = onShare,
            ),
            NimazMenuAction(
                text = stringResource(R.string.delete),
                icon = Icons.Default.Delete,
                onClick = onDelete,
                destructive = true,
            ),
        ),
        modifier = modifier,
    )
}

/** A kind as the card's tile: its icon, its colour, its name. */
@Composable
private fun SavedKind.badge(): SavedItemBadge = SavedItemBadge(
    icon = when (this) {
        SavedKind.BOOKMARK -> Icons.Default.Bookmark
        SavedKind.FAVOURITE -> Icons.Default.Favorite
        SavedKind.NOTE -> Icons.Default.EditNote
    },
    tint = accent(),
    label = stringResource(labelRes()),
)

/** The colour a kind is marked with — the same three the ayah action sheet uses. */
@Composable
private fun SavedKind.accent(): Color = when (this) {
    SavedKind.BOOKMARK -> NimazColors.QuranColors.BookmarkPrimary
    SavedKind.FAVOURITE -> NimazPalette.Red500
    SavedKind.NOTE -> NimazPalette.Violet500
}

@StringRes
private fun SavedKind.labelRes(): Int = when (this) {
    SavedKind.BOOKMARK -> R.string.saved_kind_bookmark
    SavedKind.FAVOURITE -> R.string.saved_kind_favourite
    SavedKind.NOTE -> R.string.saved_kind_note
}

/**
 * The label for a sort order. Lives here rather than on the enum so the enum stays a
 * plain domain-shaped value with no Android dependency.
 */
@StringRes
private fun BookmarkSortOrder.labelRes(): Int = when (this) {
    BookmarkSortOrder.DATE_NEWEST -> R.string.bookmarks_sort_newest
    BookmarkSortOrder.DATE_OLDEST -> R.string.bookmarks_sort_oldest
    BookmarkSortOrder.TYPE -> R.string.bookmarks_sort_type
    BookmarkSortOrder.ALPHABETICAL -> R.string.bookmarks_sort_alphabetical
}

/**
 * Confirmation for clearing every bookmark.
 *
 * Destructive, irreversible, and — by decision — **not undoable**: the dialog is the
 * safety net, so it names exactly what disappears rather than saying "are you sure".
 * Quran, Hadith and Dua bookmarks all go, which is not obvious from a button on a
 * screen that is currently filtered to one of them.
 */
@Composable
private fun ClearAllBookmarksDialog(
    total: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    NimazDialog(
        title = stringResource(R.string.bookmarks_clear_all_title),
        titleIcon = Icons.Filled.DeleteSweep,
        accentColor = MaterialTheme.colorScheme.error,
        onDismiss = onDismiss,
        actions = {
            NimazDialogCancelButton(onClick = onDismiss)
            NimazDialogDestructiveButton(
                text = stringResource(R.string.bookmarks_clear_all_confirm),
                onClick = {
                    onConfirm()
                    onDismiss()
                },
            )
        },
    ) {
        Text(
            text = stringResource(R.string.bookmarks_clear_all_body, total),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---- UnifiedBookmark presentation helpers ----

/** Badge tone per bookmark type — mirrors the old primary/tertiary/secondary trio. */

@Composable
private fun BookmarkType.label(): String = when (this) {
    BookmarkType.QURAN -> stringResource(R.string.quran_type)
    BookmarkType.HADITH -> stringResource(R.string.hadith_type)
    BookmarkType.DUA -> stringResource(R.string.dua_type)
}

private fun UnifiedBookmark.navigate(
    onNavigateToQuranAyah: (Int, Int) -> Unit,
    onNavigateToHadith: (String, Int) -> Unit,
    onNavigateToDua: (String) -> Unit
) {
    // Bound to locals: `UnifiedBookmark` lives in :core:domain now, and Kotlin will not smart-cast
    // a public property declared in another module.
    val surah = surahNumber
    val ayah = ayahNumber
    val bookId = hadithBookId
    val hadithNo = hadithNumber
    when (type) {
        BookmarkType.QURAN -> if (surah != null && ayah != null) {
            onNavigateToQuranAyah(surah, ayah)
        }

        BookmarkType.HADITH -> if (bookId != null && hadithNo != null) {
            onNavigateToHadith(bookId, hadithNo)
        }

        BookmarkType.DUA -> duaId?.let(onNavigateToDua)
    }
}
