package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.domain.reading.VisibleAyah

/** What the reader can ask of [QuranReaderViewModel]. */
sealed interface QuranReaderEvent {
    data class LoadSurah(val surahNumber: Int) : QuranReaderEvent
    data class LoadJuz(val juzNumber: Int) : QuranReaderEvent
    data class LoadPage(val pageNumber: Int) : QuranReaderEvent

    /**
     * Fetch a page's ayahs into [QuranReaderUiState.pageCache] without making it the page the
     * reader is *on*. The pager keeps neighbouring pages composed so a swipe lands on content
     * that is already there; those neighbours must not retitle the reader or move the saved
     * reading position, which is what [LoadPage] does.
     */
    data class PrefetchPage(val pageNumber: Int) : QuranReaderEvent

    /** Load the line-accurate 16-line IndoPak layout for a page (used by the 16-line view). */
    data class LoadMushafPageLayout(val pageNumber: Int) : QuranReaderEvent
    data class ToggleBookmark(val ayahId: Int, val surahNumber: Int, val ayahNumber: Int) :
        QuranReaderEvent

    data class ToggleFavorite(val ayahId: Int, val surahNumber: Int, val ayahNumber: Int) :
        QuranReaderEvent

    /**
     * Where the reader is. Saved once they settle; [saveNow] is for the report made on leaving,
     * which cannot wait for the reader to settle.
     */
    data class UpdateReadingPosition(
        val surah: Int,
        val ayah: Int,
        val page: Int,
        val juz: Int,
        val saveNow: Boolean = false,
    ) : QuranReaderEvent

    data object ToggleTranslation : QuranReaderEvent

    /**
     * The verses now on screen, in reading order — for the Qur'an reading log, which decides from
     * these and the time between reports which verses were actually read (`QuranReadingDetector`).
     */
    data class VisibleAyahsChanged(val ayahs: List<VisibleAyah>) : QuranReaderEvent

    /** The reader left the foreground (another app, screen off, or closed): stop the reading clock. */
    data object ReaderPaused : QuranReaderEvent

    /** The reader is in the foreground again. */
    data object ReaderResumed : QuranReaderEvent

    // Audio events. The plain transport controls are [QuranRecitationEvent]s, which are reader
    // events too; these two need the reader's own state to decide what to play.
    data class PlayAyahAudio(val ayahGlobalId: Int, val surahNumber: Int, val ayahNumber: Int) :
        QuranReaderEvent

    /**
     * Play the opening ayah in [reciterId] so the user can hear a reciter before choosing
     * them, without changing the persisted selection.
     *
     * The reciter screen used to reach through the ViewModel and call
     * `quranViewModel.audioManager.setReciter(...)` itself. That is the UI mutating the audio
     * engine directly — the exact coupling `ARCHITECTURE.md` §9 permits for *observing*
     * `audioState` and not for driving it, and it is untestable from a ViewModel test.
     */
    data class PreviewReciter(val reciterId: String) : QuranReaderEvent

    /**
     * Write (or clear, with null) the reader's note on a verse.
     *
     * A note lives on the verse's bookmark row, so writing one on an unbookmarked verse
     * creates the mark — which is what a reader means by writing a note about a verse.
     */
    data class SetAyahNote(
        val ayahId: Int,
        val surahNumber: Int,
        val ayahNumber: Int,
        val note: String?,
    ) : QuranReaderEvent

    data class ToggleKhatamAyah(val ayahId: Int) : QuranReaderEvent
    data class MarkSurahAsReadForKhatam(val surahNumber: Int) : QuranReaderEvent

    data class TogglePageKhatam(val ayahIds: List<Int>) : QuranReaderEvent
}
