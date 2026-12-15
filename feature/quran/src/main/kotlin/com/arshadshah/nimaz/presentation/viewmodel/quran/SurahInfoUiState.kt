package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahInfo

/**
 * What the surah info sheet shows, from [SurahInfoViewModel].
 *
 * The thematic counts (summary, sections, passages, subjects) are `SurahThematicViewModel`'s;
 * this is the surah itself, its span in the active edition and the structure tiles.
 */
data class SurahInfoUiState(
    /** The surah list, which the sheet resolves its surah and its page/juz span from. */
    val surahs: List<Surah> = emptyList(),
    /** The active edition's page↔ayah mapping, so the span is the edition the user reads. */
    val pagination: MushafPagination = MushafPagination.fallback(MushafScript.DEFAULT),
    /**
     * Surah number → how many rukūʿ it has, for surah info's tiles. Loaded the first time surah
     * info opens; empty until then, or on a device whose structure table has not been filled.
     */
    val rukuCounts: Map<Int, Int> = emptyMap(),
    /** The surahs with a verse of prostration, for surah info's Sajdah chip. */
    val sajdahSurahs: Set<Int> = emptySet(),
    /** The info row for the surah last asked for, or null while it loads. */
    val surahInfo: SurahInfo? = null,
)
