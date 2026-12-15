package com.arshadshah.nimaz.domain.model

data class Surah(
    val number: Int,
    val nameArabic: String,
    val nameEnglish: String,
    val nameTransliteration: String,
    val revelationType: RevelationType,
    val ayahCount: Int,
    val orderInMushaf: Int,
    val startPage: Int = 1,
    /**
     * How many rukūʿ (sections) the surah has, as a printed Mushaf states it in the surah's
     * heading ("ركوعاتها ٦"). From `surah_structure.ruku_count`; 0 when the content carries no
     * structure row for the surah, which the heading reads as "not known" and leaves out.
     */
    val rukuCount: Int = 0,
) {
    // Alias for backwards compatibility
    val numberOfAyahs: Int get() = ayahCount

    // No `juzStart`. The `surahs` table has no juz column, so the mapper filled the field with
    // a literal 1 for all 114 rows — which is why the Recommended strip said "Juz 1" under
    // Al-Kahf and Al-Mulk alike. The juz a surah opens in is the juz of its first verse, the
    // same in every edition (#812) — `QuranStructure.surahSpans` or `KhatamConstants.juzForAyahId`
    // answer it. Never `pagination.juzForPage(startPage)`: [startPage] is a *Madani* page number.
}

data class Ayah(
    val id: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val textArabic: String,
    val textSimple: String,
    val juzNumber: Int,
    val hizbNumber: Int,
    /** Global hizb-quarter index (1..240) this verse falls in; 0 when unknown. */
    val rubNumber: Int,
    val pageNumber: Int,
    val sajdaType: SajdaType?,
    val sajdaNumber: Int?,
    val translation: String? = null,
    val isBookmarked: Boolean = false,
    val transliteration: String? = null,
    val textTajweed: String? = null,
    /**
     * The rukūʿ this verse falls in, numbered **within its surah** the way a printed Mushaf
     * numbers them. Null when the `rukus` table has not been populated on this device.
     */
    val rukuNumber: Int? = null,
    /**
     * True when this verse *closes* its rukūʿ — which is where the ʿayn (ع) sits in a printed
     * Mushaf. The marker ends the section rather than announcing it, so Al-Fātiḥah, a single
     * rukūʿ over all seven verses, carries it on verse 7 and not on verse 1.
     *
     * This is the opposite convention to [isRubStart] below, and the two are genuinely
     * different: the ۞ opens a quarter, the ع closes a section.
     */
    val isRukuEnd: Boolean = false,
    /** True when this verse *opens* its hizb quarter — where the ۞ marker belongs. */
    val isRubStart: Boolean = false
) {
    // Aliases for backwards compatibility
    val numberInSurah: Int get() = ayahNumber
    val page: Int get() = pageNumber
    val juz: Int get() = juzNumber

    /**
     * Which quarter of [hizbNumber] this verse is in, 1..4 — 1 being the hizb's own opening.
     *
     * [rubNumber] counts quarters across the whole Quran (1..240), so reading it as a 1..4
     * quarter (which the reader did) labelled only the first four quarters in the book and
     * silently dropped the marker on the other 236.
     */
    val quarterInHizb: Int get() = if (rubNumber <= 0) 0 else ((rubNumber - 1) % 4) + 1

    /**
     * The hizb (1..60) that [quarterInHizb] is a quarter of, derived from the same counter so
     * the two can never disagree. Falls back to the verse's stored [hizbNumber] when no
     * quarter is known.
     */
    val hizbOfQuarter: Int get() = if (rubNumber <= 0) hizbNumber else ((rubNumber - 1) / 4) + 1
}

data class SurahWithAyahs(
    val surah: Surah,
    val ayahs: List<Ayah>
)

data class QuranBookmark(
    val id: Long,
    val ayahId: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahName: String? = null,
    val ayahText: String? = null,
    val note: String?,
    val color: String?,
    val createdAt: Long,
    val updatedAt: Long
)

/** The span of ayah ids that make up a single mushaf page. */
data class PageAyahRange(
    val page: Int,
    val minAyahId: Int,
    val maxAyahId: Int,
    val ayahCount: Int
)

data class ReadingProgress(
    val lastReadSurah: Int,
    val lastReadAyah: Int,
    val lastReadPage: Int,
    val lastReadJuz: Int,
    val totalAyahsRead: Int,
    val currentKhatmaCount: Int,
    val updatedAt: Long
) {
    // Aliases for backwards compatibility
    val lastSurah: Int get() = lastReadSurah
    val lastAyah: Int get() = lastReadAyah
}

/**
 * Pure progress maths for the "Continue Reading" card. Android-free so it can be unit
 * tested directly.
 *
 * The card labels itself with a surah name and "Verse N", so the progress it shows is
 * **progress through the current surah**, not through the whole Quran. The previous
 * implementation divided [ReadingProgress.totalAyahsRead] by 6236 — and nothing in the
 * app ever increments that counter, so it is permanently 0 and the bar always rendered 0%.
 */
object ReadingProgressCalculator {

    /**
     * Total pages in the standard Madani mushaf, used for the no-surah fallback. Kept in
     * sync with (and single-sourced from) [MushafScript.MADANI] so the 16-line IndoPak
     * edition's 548-page count lives in one place — see [MushafScript.INDOPAK_16].
     */
    val TOTAL_QURAN_PAGES: Int = MushafScript.MADANI.totalPages

    /**
     * Fraction (0f..1f) of the way through a surah, given the last-read ayah number and
     * the surah's ayah count. Returns 0f when the surah size is unknown/invalid.
     */
    fun surahFraction(ayahNumber: Int, surahAyahCount: Int): Float {
        if (surahAyahCount <= 0) return 0f
        return (ayahNumber.toFloat() / surahAyahCount).coerceIn(0f, 1f)
    }

    /**
     * Fallback used when the surah metadata has not loaded yet: position in the mushaf
     * by page number.
     *
     * [totalPages] is the *active* edition's page count — the 16-line IndoPak mushaf ends
     * at 548, so pinning this to the Madani 604 under-reported progress there (#325).
     */
    fun pageFraction(pageNumber: Int, totalPages: Int = TOTAL_QURAN_PAGES): Float {
        if (totalPages <= 0) return 0f
        return (pageNumber.toFloat() / totalPages).coerceIn(0f, 1f)
    }

    /**
     * Whole-percent label for a fraction.
     *
     * Rounds to nearest, but never reports 0% for genuine progress nor 100% before the
     * fraction actually reaches 1 — a reader one ayah in should not see "0%", and a
     * reader one ayah from the end should not see "100%".
     */
    fun percent(fraction: Float): Int {
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped <= 0f) return 0
        if (clamped >= 1f) return 100
        return Math.round(clamped * 100).coerceIn(1, 99)
    }
}

data class QuranFavorite(
    val ayahId: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val createdAt: Long
)

data class Translation(
    val id: Long,
    val ayahId: Int,
    val text: String,
    val languageCode: String,
    val translatorName: String,
    val translatorId: String
)

enum class RevelationType {
    MECCAN,
    MEDINAN;

    companion object {
        fun fromString(value: String): RevelationType {
            return when (value.lowercase()) {
                "meccan", "makkah", "makki" -> MECCAN
                "medinan", "madinah", "madani" -> MEDINAN
                else -> MECCAN
            }
        }
    }
}

enum class SajdaType {
    OBLIGATORY,
    RECOMMENDED;

    companion object {
        fun fromString(value: String?): SajdaType? {
            return when (value?.lowercase()) {
                "obligatory", "wajib" -> OBLIGATORY
                "recommended", "mustahab" -> RECOMMENDED
                else -> null
            }
        }
    }
}

data class QuranSearchResult(
    val ayah: Ayah,
    val surahName: String,
    val matchedText: String,
    val searchType: SearchType
)

enum class SearchType {
    ARABIC,
    TRANSLATION
}

data class SurahInfo(
    val description: String,
    val themes: List<String>
)

data class PageInfo(
    val number: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val juzNumber: Int
)
