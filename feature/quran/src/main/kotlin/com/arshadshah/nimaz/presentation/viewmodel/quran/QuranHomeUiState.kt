package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.domain.model.KhatamInsights
import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.QuranBookmark
import com.arshadshah.nimaz.domain.model.ReadingProgress
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.TranslationLanguage

/** The Quran tab's home — everything [QuranHomeViewModel] publishes but the bookmarks. */
data class QuranHomeUiState(
    val surahs: List<Surah> = emptyList(),
    val readingProgress: ReadingProgress? = null,
    val activeKhatam: Khatam? = null,
    val activeKhatamInsights: KhatamInsights? = null,
    val khatamReadAyahIds: Set<Int> = emptySet(),
    val completedKhatamCount: Int = 0,
    val verseOfTheDay: Ayah? = null,
    /**
     * Language of the translation [verseOfTheDay] was fetched with, so its line is drawn in the
     * right face and direction (Urdu is Nastaliq, RTL; see
     * [com.arshadshah.nimaz.presentation.theme.asTranslationText]).
     */
    val verseOfTheDayLanguage: TranslationLanguage = TranslationLanguage.ENGLISH,
    // The active Mushaf edition, so the Page tab's jump-to-page validates against the right
    // page count (604 Uthmani vs 548 IndoPak-16, #270).
    val mushafScript: MushafScript = MushafScript.DEFAULT,
    /**
     * The active edition's page↔ayah mapping (#325). Drives the Page tab's tile count, its
     * juz sections, the surah→page badges and khatam page progress, so all of them reflow
     * when the Mushaf layout setting changes instead of staying pinned to the Madani 604.
     */
    val pagination: MushafPagination = MushafPagination.fallback(MushafScript.DEFAULT),
    /**
     * Whether this install's artifact carries the thematic layer, so the home screen offers a
     * way into it only where there is something behind the offer. False between the migration
     * that creates the tables and the schemaVersion 24 release that fills them.
     */
    val hasThematicContent: Boolean = false,
    val isLoading: Boolean = true,
)

data class QuranBookmarksUiState(
    val bookmarks: List<QuranBookmark> = emptyList(),
    val isLoading: Boolean = true
)
