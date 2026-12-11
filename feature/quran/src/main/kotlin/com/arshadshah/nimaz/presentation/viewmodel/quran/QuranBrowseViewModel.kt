package com.arshadshah.nimaz.presentation.viewmodel.quran

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.model.JuzSection
import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.QuranSearchQuery
import com.arshadshah.nimaz.domain.model.QuranStructure
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahSpan
import com.arshadshah.nimaz.domain.repository.settings.QuranPreferences
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * Browse: the 30 juz in order, each with the surahs printed in it, and one field that also answers "juz 15" and
 * "page 299".
 *
 * The three tabs this replaces — Surah, Juz, Page — were three indexes of the same book, and a
 * reader had to decide which one their question belonged to before they could ask it. The
 * question is always "where is this"; [QuranSearchQuery] works out which kind of answer it is.
 */
@HiltViewModel
class QuranBrowseViewModel @Inject constructor(
    private val quranUseCases: QuranUseCases,
    private val quranSettings: QuranPreferences,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(QuranBrowseUiState())
    val state: StateFlow<QuranBrowseUiState> = _state.asStateFlow()

    /** Every surah, unfiltered, so a cleared query does not re-query the database. */
    private var allSurahs: List<Surah> = emptyList()

    /**
     * Whether the surah list has answered. The page mapping or the juz headings can arrive
     * first, and must not end the loading state with an empty list on screen.
     */
    private var surahsLoaded = false

    init {
        observeSurahs()
        observePagination()
        loadJuzHeadings()
    }

    fun onEvent(event: QuranBrowseEvent) {
        when (event) {
            is QuranBrowseEvent.QueryChanged -> applyQuery(event.text)
            QuranBrowseEvent.ClearQuery -> applyQuery("")
        }
    }

    private fun observeSurahs() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "browse_load_surahs") {
            quranUseCases.getSurahList()
                .catchAndReport(telemetry, AppAnalytics.Feature.QURAN, "browse_surahs") { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = UiError(
                                message = R.string.quran_browse_load_failed,
                                details = error.message,
                            ),
                        )
                    }
                }
                .collect { surahs ->
                    allSurahs = surahs.sortedBy { it.number }
                    surahsLoaded = true
                    _state.update { it.recompute(allSurahs, it.query) }
                }
        }
    }

    /**
     * The active edition's page mapping, re-derived when the script preference changes, so the
     * page on each row is the page that surah opens on in the mushaf the reader is reading.
     */
    private fun observePagination() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "browse_pagination") {
            quranSettings.quranMushafScript
                .map { MushafScript.fromName(it) }
                .distinctUntilChanged()
                .map { quranUseCases.getMushafPagination(it) }
                .collect { pagination ->
                    _state.update {
                        it.copy(pagination = pagination).recompute(allSurahs, it.query)
                    }
                }
        }
    }

    /**
     * The `juzs` table and each juz's opening words. Until (or unless) they arrive, the shipped
     * ranges stand in, so the index never loses a juz — only its Arabic words are missing.
     */
    private fun loadJuzHeadings() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "browse_juz_headings") {
            val headings = quranUseCases.getJuzHeadings()
            if (headings.size == Khatam.TOTAL_JUZ) {
                _state.update { it.copy(juzHeadings = headings).recompute(allSurahs, it.query) }
            }
        }
    }

    private fun applyQuery(raw: String) {
        _state.update { it.recompute(allSurahs, raw) }
        if (raw.isNotBlank()) {
            telemetry.search(AppAnalytics.Feature.QURAN, raw.trim().length)
        }
    }

    /**
     * Re-derives everything the query and the edition decide together: the visible rows, the
     * jump card, and the page each surah opens on.
     *
     * One function because the three genuinely move together — a script change re-pages every
     * row, and a page query is answered *from* those pages — and splitting them is how the two
     * halves fall out of step.
     */
    private fun QuranBrowseUiState.recompute(
        surahs: List<Surah>,
        raw: String,
    ): QuranBrowseUiState {
        val spans = QuranStructure.surahSpans(surahs, pagination)
        val parsed = QuranSearchQuery.parse(raw)
        val matching = filterRows(surahs, parsed, spans)
        val sections = QuranStructure.juzSections(surahs, pagination, juzHeadings)
        return copy(
            query = raw,
            isLoading = !surahsLoaded,
            error = null,
            surahSpans = spans,
            startPages = spans.mapValues { it.value.pages.first },
            juzSpans = spans.mapValues { it.value.juz },
            rows = matching,
            sections = filterSections(sections, parsed, matching.map { it.number }.toSet()),
            surahsByNumber = surahs.associateBy { it.number },
            // A name search is answered by the list itself; only a query naming a place gets
            // a jump card, and an empty field names nothing.
            jumpTarget = parsed.takeIf {
                it !is QuranSearchQuery.Empty && it !is QuranSearchQuery.Name
            },
        )
    }

    /**
     * The juz sections a query leaves, each holding only its matching rows; a section left
     * with none is dropped.
     *
     * - `juz 15` keeps that one juz, whole.
     * - `page 299` keeps the rows printed on that page, so the juz holding it — two juz where
     *   one ends on the page and the next begins.
     * - A surah name or number keeps that surah's rows: Al-Baqara's full row under juz 1 and
     *   its continued rows under juz 2 and 3.
     */
    private fun filterSections(
        sections: List<JuzSection>,
        query: QuranSearchQuery,
        matchingSurahs: Set<Int>,
    ): List<JuzSection> {
        val narrowed = when (query) {
            QuranSearchQuery.Empty -> return sections
            is QuranSearchQuery.Juz -> return sections.filter { it.juz == query.number }
            is QuranSearchQuery.Page -> sections.map { section ->
                section.copy(segments = section.segments.filter { query.number in it.pages })
            }

            is QuranSearchQuery.SurahNumber, is QuranSearchQuery.Name -> sections.map { section ->
                section.copy(segments = section.segments.filter { it.surahNumber in matchingSurahs })
            }
        }
        return narrowed.filter { it.segments.isNotEmpty() }
    }

    /**
     * What the list shows for a query.
     *
     * A juz query narrows to every surah *printed in* that juz, not only the ones that open in
     * it — `juz 2` is entirely inside Al-Baqarah, so the start-only version answered it with an
     * empty list. A page query narrows to every surah printed on that page — two, where one
     * ends and the next begins. A name matches the English name, the transliteration and the
     * Arabic, because a reader typing "Kahf" and a reader typing "الكهف" are asking the same
     * thing.
     */
    private fun filterRows(
        surahs: List<Surah>,
        query: QuranSearchQuery,
        spans: Map<Int, SurahSpan>,
    ): List<Surah> = when (query) {
        QuranSearchQuery.Empty -> surahs
        is QuranSearchQuery.Juz -> surahs.filter { spans[it.number]?.juz?.contains(query.number) == true }
        is QuranSearchQuery.SurahNumber -> surahs.filter { it.number == query.number }
        is QuranSearchQuery.Page -> surahs.filter { spans[it.number]?.pages?.contains(query.number) == true }
        is QuranSearchQuery.Name -> surahs.filter { surah ->
            surah.nameEnglish.contains(query.text, ignoreCase = true) ||
                    surah.nameTransliteration.contains(query.text, ignoreCase = true) ||
                    surah.nameArabic.contains(query.text)
        }
    }
}
