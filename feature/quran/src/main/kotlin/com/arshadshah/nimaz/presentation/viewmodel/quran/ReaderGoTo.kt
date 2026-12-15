package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.domain.model.QuranCoordinates
import com.arshadshah.nimaz.domain.model.QuranPosition
import com.arshadshah.nimaz.domain.model.QuranSurahSearch
import com.arshadshah.nimaz.domain.model.Surah

/** The box of the Go to sheet the reader last changed, which the sheet outlines. */
enum class ReaderGoToBox { SURAH, VERSE, PAGE, JUZ, HIZB }

/**
 * The reader's Go to sheet while it is open: one target verse, seen on every axis at once.
 *
 * @property target the verse the sheet will go to, on every axis.
 * @property readingPosition where the reader was when the sheet opened — "Where I was".
 * @property totalPages the active edition's pages, the Page box's bound.
 * @property surahQuery what is typed in the surah box, or null while it shows the target's surah.
 * @property suggestions the surahs [surahQuery] matches.
 * @property previewArabic the target verse's text, once it has loaded.
 * @property previewTranslation its translation, when there is one.
 */
data class ReaderGoToState(
    val target: QuranPosition,
    val readingPosition: QuranPosition,
    val totalPages: Int,
    val activeBox: ReaderGoToBox = ReaderGoToBox.VERSE,
    val surahQuery: String? = null,
    val suggestions: List<Surah> = emptyList(),
    val previewArabic: String? = null,
    val previewTranslation: String? = null,
) {
    /** The target is the verse the reader is already on. */
    val isAtReadingPosition: Boolean get() = target.ayahId == readingPosition.ayahId
}

/** What the Go to sheet can ask of the reader's view model. */
sealed interface ReaderGoToEvent : QuranReaderEvent {
    /** Open the sheet on [readingAyahId], the verse the reader is on. */
    data class Open(val readingAyahId: Int) : ReaderGoToEvent

    /** Close it, whether the reader went somewhere or not. */
    data object Close : ReaderGoToEvent

    /** Something was typed in the surah box. */
    data class SurahQueryChanged(val query: String) : ReaderGoToEvent

    /** A surah was chosen from the suggestions: its first verse. */
    data class SurahPicked(val surahNumber: Int) : ReaderGoToEvent

    data class VerseChanged(val verse: Int) : ReaderGoToEvent
    data class PageChanged(val page: Int) : ReaderGoToEvent
    data class JuzChanged(val juz: Int) : ReaderGoToEvent
    data class HizbChanged(val hizb: Int) : ReaderGoToEvent

    /** "Where I was": put every box back on the reading position. */
    data object BackToReadingPosition : ReaderGoToEvent
}

/**
 * The Go to sheet's rules, kept out of the view model so they are tested as plain functions.
 *
 * Every box names one verse — a verse of the target's surah, the first verse of a page, a juz or
 * a hizb — and [QuranCoordinates.locate] reads every other box back off it, so changing any box
 * moves all of them together. Numbers out of range are clamped, never refused: typing page 900
 * lands on the last page, which is what the reader meant.
 */
internal object ReaderGoTo {

    /**
     * The sheet after [event]. Null for a closed sheet. [surahs] is the surah list, in order;
     * [coordinates] maps over it and the active edition's pages.
     */
    fun reduce(
        state: ReaderGoToState?,
        event: ReaderGoToEvent,
        coordinates: QuranCoordinates,
        surahs: List<Surah>,
    ): ReaderGoToState? {
        if (event is ReaderGoToEvent.Open) {
            val here = coordinates.locate(event.readingAyahId)
            return ReaderGoToState(target = here, readingPosition = here, totalPages = coordinates.totalPages)
        }
        if (event == ReaderGoToEvent.Close || state == null) return null
        return when (event) {
            is ReaderGoToEvent.SurahQueryChanged -> state.copy(
                activeBox = ReaderGoToBox.SURAH,
                surahQuery = event.query,
                suggestions = QuranSurahSearch.match(event.query, surahs),
            )

            is ReaderGoToEvent.SurahPicked ->
                state.moveTo(coordinates, coordinates.ayahId(event.surahNumber, 1), ReaderGoToBox.SURAH)

            is ReaderGoToEvent.VerseChanged -> state.moveTo(
                coordinates,
                coordinates.ayahId(state.target.surah, event.verse),
                ReaderGoToBox.VERSE,
            )

            is ReaderGoToEvent.PageChanged ->
                state.moveTo(coordinates, coordinates.firstAyahOfPage(event.page), ReaderGoToBox.PAGE)

            is ReaderGoToEvent.JuzChanged ->
                state.moveTo(coordinates, coordinates.firstAyahOfJuz(event.juz), ReaderGoToBox.JUZ)

            is ReaderGoToEvent.HizbChanged ->
                state.moveTo(coordinates, coordinates.firstAyahOfHizb(event.hizb), ReaderGoToBox.HIZB)

            ReaderGoToEvent.BackToReadingPosition ->
                state.moveTo(coordinates, state.readingPosition.ayahId, ReaderGoToBox.VERSE)

            is ReaderGoToEvent.Open, ReaderGoToEvent.Close -> state
        }
    }

    private fun ReaderGoToState.moveTo(
        coordinates: QuranCoordinates,
        ayahId: Int,
        box: ReaderGoToBox,
    ): ReaderGoToState {
        val moved = ayahId != target.ayahId
        return copy(
            target = coordinates.locate(ayahId),
            activeBox = box,
            surahQuery = null,
            suggestions = emptyList(),
            // The old verse's text must not sit under the new verse's reference while the new
            // text loads.
            previewArabic = previewArabic.takeUnless { moved },
            previewTranslation = previewTranslation.takeUnless { moved },
        )
    }
}
