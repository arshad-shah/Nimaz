package com.arshadshah.nimaz.presentation.viewmodel.quran

/** What the surah info sheet can ask of [SurahInfoViewModel]. */
sealed interface SurahInfoEvent {
    /** The sheet opened (or moved) on [surahNumber]: fetch its info and the structure tiles. */
    data class LoadSurahInfo(val surahNumber: Int) : SurahInfoEvent

    /** "Listen": the whole surah, continuously. */
    data class PlaySurahFromInfo(val surahNumber: Int) : SurahInfoEvent
}
