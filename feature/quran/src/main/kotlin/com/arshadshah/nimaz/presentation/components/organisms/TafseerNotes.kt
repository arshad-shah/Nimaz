package com.arshadshah.nimaz.presentation.components.organisms

import com.arshadshah.nimaz.presentation.theme.NimazPalette
import androidx.compose.ui.graphics.Color
import com.arshadshah.nimaz.presentation.viewmodel.quran.TafseerChaptersEvent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.share.ContentShareManager
import com.arshadshah.nimaz.core.share.Shareables
import com.arshadshah.nimaz.domain.model.*
import com.arshadshah.nimaz.presentation.components.atoms.*
import com.arshadshah.nimaz.presentation.components.molecules.*
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.viewmodel.quran.TafseerChaptersViewModel

/**
 * A tafseer note as the same saved card Bookmarks uses: a reflection, or a highlight carrying
 * its quoted passage. The actions sit in the card's swipe tray; a long swipe deletes, which
 * every screen showing this card backs with Undo (`TafseerNotesFeedback`).
 *
 * @param showSource off where the surrounding sheet already names the tafseer, so it is not
 *   said twice (#800).
 */
@Composable
fun TafseerSavedNoteCard(
    note: TafseerNoteItem,
    surahName: String,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    showSource: Boolean = true,
) {
    val context = LocalContext.current
    SavedItemCard(
        title = stringResource(R.string.tafseer_note_location, surahName, note.ayahNumber),
        timestamp = note.createdAt,
        onClick = onOpen,
        badges = listOf(
            if (note.reflection != null) {
                SavedItemBadge(Icons.Default.EditNote, NimazPalette.Violet500, stringResource(R.string.tafseer_reflection))
            } else {
                SavedItemBadge(Icons.Default.BorderColor, highlightInk(note.color), stringResource(R.string.tafseer_highlight_note))
            },
        ),
        meta = if (showSource) listOf(note.sourceLabel) else emptyList(),
        quote = note.quote,
        note = note.note,
        actions = listOf(
            NimazMenuAction(stringResource(R.string.tafseer_open_passage), Icons.Default.MenuBook, onOpen),
            NimazMenuAction(stringResource(R.string.edit_note), Icons.Default.Edit, onEdit),
            NimazMenuAction(stringResource(R.string.share), Icons.Default.Share, {
                ContentShareManager.shareText(context, Shareables.tafseerNote(context, note, surahName))
            }),
            NimazMenuAction(stringResource(R.string.delete), Icons.Default.Delete, onDelete, destructive = true),
        ),
    )
}

/**
 * The ink for a highlight's kind tile. The highlight colours are pastels made to sit *behind*
 * text, so as an icon tint on a 14% wash of themselves they all but vanish; each gets the deep
 * shade of its own hue instead.
 */
internal fun highlightInk(hex: String): Color = when (hex.uppercase()) {
    "#FDE68A" -> NimazPalette.Amber600
    "#BBF7D0" -> NimazPalette.Green600
    "#BFDBFE" -> NimazPalette.Blue600
    "#FBCFE8" -> NimazPalette.Pink600
    "#FED7AA" -> NimazPalette.Orange600
    else -> NimazPalette.Amber600
}

/** All note-write feedback and editor state live here, shared by the index and reader. */
@Composable
fun TafseerNotesEditor(viewModel: TafseerChaptersViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.editing?.let { note ->
        val surah = state.surahs.firstOrNull { it.number == note.surahNumber }?.nameEnglish
            ?: note.surahNumber.toString()
        key(note.key) {
            NoteEditorSheet(
                subject = stringResource(R.string.tafseer_note_location, surah, note.ayahNumber) + " · " + note.sourceLabel,
                initialNote = note.note,
                onDismiss = { viewModel.onEvent(TafseerChaptersEvent.Edit(null)) },
                onSave = { it?.let { text -> viewModel.onEvent(TafseerChaptersEvent.Save(text)) } },
                fullScreen = true,
                saving = state.writing,
                error = state.writeError?.let { stringResource(it.message) },
                allowEmpty = false,
            )
        }
    }
}

@Composable
fun TafseerNotesFeedback(viewModel: TafseerChaptersViewModel, snackbar: SnackbarHostState) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val removed = stringResource(R.string.tafseer_note_deleted)
    val undo = stringResource(R.string.undo)
    LaunchedEffect(state.deleted) {
        if (state.deleted != null) {
            if (snackbar.showSnackbar(removed, undo) == SnackbarResult.ActionPerformed) viewModel.onEvent(TafseerChaptersEvent.Undo)
            else viewModel.onEvent(TafseerChaptersEvent.DismissUndo)
        }
    }
    val error = state.writeError
    val errorText = error?.let { stringResource(it.message) }
    LaunchedEffect(error, state.editing) {
        if (errorText != null && state.editing == null) {
            snackbar.showSnackbar(errorText)
            viewModel.onEvent(TafseerChaptersEvent.DismissWriteError)
        }
    }
}

/** The reader opens ONE notes list. It never nests the editor over that sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TafseerNotesSheet(
    surahNumber: Int,
    ayahId: Int,
    ayahNumber: Int,
    ayahStart: Int,
    ayahEnd: Int,
    source: TafseerSource,
    onDismiss: () -> Unit,
    onOpen: (TafseerNoteItem) -> Unit,
    viewModel: TafseerChaptersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notes = state.notes.filter {
        it.surahNumber == surahNumber && it.ayahNumber in ayahStart..ayahEnd && it.tafseerId == source.id
    }
    val snackbar = remember { SnackbarHostState() }
    TafseerNotesFeedback(viewModel, snackbar)
    if (state.editing == null) NimazBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.tafseer_tab_notes),
        subtitle = source.displayName,
        onClose = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        footer = {
            Column {
                SnackbarHost(snackbar)
                NimazSheetFooterButtons(
                    primaryText = stringResource(R.string.tafseer_note_add),
                    onPrimary = {
                        viewModel.onEvent(TafseerChaptersEvent.Edit(TafseerNote(0, ayahId, source.id, "", 0, 0).toNoteItem(surahNumber, ayahNumber)))
                    },
                    primaryEnabled = !state.isLoading && state.error == null,
                    secondaryText = stringResource(R.string.close),
                    onSecondary = onDismiss,
                )
            }
        },
    ) {
        // Bound once: `state.error` is a property from another module, so it does not smart-cast.
        val loadError = state.error
        when {
            state.isLoading -> NimazLoadingState()
            loadError != null -> Text(stringResource(loadError.message), color = MaterialTheme.colorScheme.error)
            notes.isEmpty() -> Text(stringResource(R.string.tafseer_no_notes), modifier = Modifier.padding(vertical = 20.dp))
            else -> notes.forEach { note ->
                TafseerSavedNoteCard(
                    note, state.surahs.firstOrNull { it.number == note.surahNumber }?.nameEnglish ?: note.surahNumber.toString(),
                    onOpen = { onOpen(note); onDismiss() },
                    onEdit = { viewModel.onEvent(TafseerChaptersEvent.Edit(note)) },
                    onDelete = { viewModel.onEvent(TafseerChaptersEvent.Delete(note)) },
                    showSource = false,
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
    TafseerNotesEditor(viewModel)
}
