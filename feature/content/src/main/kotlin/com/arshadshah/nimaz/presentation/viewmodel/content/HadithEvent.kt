package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.domain.model.Hadith
import com.arshadshah.nimaz.domain.model.HadithGrade

/** The hadith collection — `Route.HadithHome`. */
sealed interface HadithCollectionEvent {
    /** The hadith of the day's bookmark. */
    data class ToggleBookmark(val hadith: Hadith) : HadithCollectionEvent
    data object Retry : HadithCollectionEvent
}

/** One book's chapters — `Route.HadithBook`, and the `Route.HadithHome` tablet pane. */
sealed interface HadithChaptersEvent {
    data class LoadBook(val bookId: String) : HadithChaptersEvent
}

/**
 * What the reader opens. Each hadith route states which it is, rather than the screen
 * inferring it from which strings were empty and whether an id contained an underscore.
 */
sealed interface HadithReaderTarget {
    /** A whole chapter, by its composite `bookId_chapterId` key. */
    data class Chapter(val chapterId: String) : HadithReaderTarget

    /** A hadith by database id (search, proofs, the hadith of the day), within its chapter. */
    data class ById(val hadithId: String) : HadithReaderTarget

    /** A hadith as a reader cites it — book plus number in book — as a bookmark stores it. */
    data class ByNumber(val bookId: String, val hadithNumber: Int) : HadithReaderTarget

    /** Every hadith of one grade, across the collections. */
    data class ByGrade(val grade: HadithGrade) : HadithReaderTarget
}

/** The hadith reader — the four hadith reader routes, and the `Route.HadithHome` pane. */
sealed interface HadithReaderEvent {
    data class Open(val target: HadithReaderTarget) : HadithReaderEvent
    data class ToggleBookmark(val hadith: Hadith) : HadithReaderEvent

    /** The pager settled on [index]; a content refresh keeps the reader there. */
    data class PageSettled(val index: Int) : HadithReaderEvent
    data object Retry : HadithReaderEvent
}
