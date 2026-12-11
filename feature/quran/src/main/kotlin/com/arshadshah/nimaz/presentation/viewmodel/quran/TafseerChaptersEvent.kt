package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.domain.model.TafseerNoteItem

/** Everything the Tafseer chapters and notes surfaces can ask [TafseerChaptersViewModel] to do. */
sealed interface TafseerChaptersEvent {
    /** Open the editor on [note], or close it with null. Ignored while a write is in flight. */
    data class Edit(val note: TafseerNoteItem?) : TafseerChaptersEvent
    /** Save [text] into the note being edited. Blank text is ignored. */
    data class Save(val text: String) : TafseerChaptersEvent
    data class Delete(val note: TafseerNoteItem) : TafseerChaptersEvent
    /** Restore the note deleted last. */
    data object Undo : TafseerChaptersEvent
    data object DismissUndo : TafseerChaptersEvent
    data object DismissWriteError : TafseerChaptersEvent
}
