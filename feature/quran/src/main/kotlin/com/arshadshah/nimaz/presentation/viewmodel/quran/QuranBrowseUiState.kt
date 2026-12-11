package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.domain.model.JuzHeading
import com.arshadshah.nimaz.domain.model.JuzSection
import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.QuranSearchQuery
import com.arshadshah.nimaz.domain.model.QuranStructure
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahSpan
import com.arshadshah.nimaz.presentation.viewmodel.UiError

/**
 * Browse, juz first: the 30 juz in order, each holding the part of every surah printed in it.
 *
 * [sections] is what the screen draws, already narrowed by the query. [rows] is the plain list
 * of surahs the query matches; the screen does not draw it, but it is the one answer to "which
 * surahs did that find" a test can assert on without walking sections.
 */
data class QuranBrowseUiState(
    val query: String = "",
    val isLoading: Boolean = true,
    /** Every surah the query matches, in order. */
    val rows: List<Surah> = emptyList(),
    /**
     * The juz sections to show, narrowed by the query. A section with no matching row is left
     * out, so a search never shows an empty juz heading. Empty until the whole surah list has
     * loaded, because a segment's verses are counted through every surah before it.
     */
    val sections: List<JuzSection> = emptyList(),
    /** Surah number → surah, for the rows' names; every surah, not only the matching ones. */
    val surahsByNumber: Map<Int, Surah> = emptyMap(),
    /**
     * What the query resolved to when it named a *place* rather than filtered the list —
     * `juz 15`, `page 299`, a surah number. Drives the jump-to card above the list. Null for a
     * name search, which the list itself answers.
     */
    val jumpTarget: QuranSearchQuery? = null,
    /** The page each surah opens on **in the active edition**. A view of [surahSpans]. */
    val startPages: Map<Int, Int> = emptyMap(),
    /** Surah number → every juz it occupies, in the active edition. A view of [surahSpans]. */
    val juzSpans: Map<Int, IntRange> = emptyMap(),
    /**
     * Surah number → its verses, its pages (first to last, the shared last page included) and
     * its juz, in the active edition — see `QuranStructure`.
     */
    val surahSpans: Map<Int, SurahSpan> = emptyMap(),
    /**
     * The 30 juz from the content database's `juzs` table, with their opening words. Starts as
     * the shipped ranges with no words, so the index is whole before the text has been read.
     */
    val juzHeadings: List<JuzHeading> = QuranStructure.defaultJuzRanges().map {
        JuzHeading(it.juz, it.firstAyahId, it.lastAyahId, openingWords = "")
    },
    val pagination: MushafPagination = MushafPagination.fallback(MushafScript.DEFAULT),
    val error: UiError? = null,
)
