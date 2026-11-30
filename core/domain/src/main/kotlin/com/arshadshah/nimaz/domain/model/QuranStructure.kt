package com.arshadshah.nimaz.domain.model

/**
 * Where one surah sits in a mushaf edition: its verses (as global ayah ids), the pages it is
 * printed on, and the juz it runs through.
 */
data class SurahSpan(
    val surahNumber: Int,
    val firstAyahId: Int,
    val lastAyahId: Int,
    val pages: IntRange,
    val juz: IntRange,
)

/** The verse a juz opens on. */
data class JuzStart(
    val juz: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val ayahId: Int,
) {
    /** A juz that opens at the top of a surah, rather than partway through one. */
    val opensSurah: Boolean get() = ayahNumber == 1
}

/** One row of the content database's `juzs` table: the verses a juz holds, as global ayah ids. */
data class JuzRange(
    val juz: Int,
    val firstAyahId: Int,
    val lastAyahId: Int,
)

/** A juz's verses and the words it opens with, which is how a printed mushaf names it. */
data class JuzHeading(
    val juz: Int,
    val firstAyahId: Int,
    val lastAyahId: Int,
    /** The first two words of the verse the juz is named by; empty until the text has loaded. */
    val openingWords: String,
)

/**
 * The part of one surah that is printed in one juz: a row in Browse.
 *
 * [firstAyah]/[lastAyah] are verse numbers within the surah; [firstAyahId]/[lastAyahId] are the
 * same verses as global ids. [pages] runs from the page of the first verse to the page of the
 * last, so a page the next surah also starts on is included.
 */
data class JuzSegment(
    val surahNumber: Int,
    val firstAyah: Int,
    val lastAyah: Int,
    val surahAyahCount: Int,
    val firstAyahId: Int,
    val lastAyahId: Int,
    val pages: IntRange,
) {
    /** This juz holds the surah's first verse: Browse gives it the full row. */
    val opensSurah: Boolean get() = firstAyah == 1

    /** The surah starts here and carries on into the next juz. */
    val runsOn: Boolean get() = opensSurah && lastAyah < surahAyahCount
}

/** One juz in Browse: its heading, its pages, and the part of each surah printed in it. */
data class JuzSection(
    val juz: Int,
    val firstAyahId: Int,
    val lastAyahId: Int,
    val openingWords: String,
    val pages: IntRange,
    val segments: List<JuzSegment>,
)

/**
 * The surah ↔ page ↔ juz figures every index of the Qur'an needs, worked out in one place.
 *
 * Pure, and in the domain, because Browse, surah info and the tests that check both over the
 * whole Qur'an must agree. Two rules that were each wrong somewhere before:
 *
 * - **A surah's last page is the page its last verse is on**, not "the page before the next
 *   surah opens". Most surahs end on the page the next one starts on, so the old rule cut the
 *   shared page off: An-Nisa read 77–105 and a search for page 106 did not find it.
 * - **A juz is placed by verse, not by page.** A juz that opens partway through a surah (juz 2
 *   at 2:142) belongs inside that surah; filing it by the page it opens on made it vanish from a
 *   list headed only where a surah starts.
 *
 * [surahs] must be the surahs in order from Al-Fatiha, because a surah's ayah ids are counted
 * from the verse counts of the ones before it. A list that does not start at 1 or skips a surah
 * is answered from pages alone (see [surahSpans]).
 */
object QuranStructure {

    /** Surah number → its span in [pagination]. */
    fun surahSpans(surahs: List<Surah>, pagination: MushafPagination): Map<Int, SurahSpan> {
        if (surahs.isEmpty()) return emptyMap()
        val contiguous = surahs.withIndex().all { (index, surah) -> surah.number == index + 1 }
        var firstAyahId = 1
        return surahs.mapIndexed { index, surah ->
            val first = firstAyahId
            val last = first + surah.ayahCount - 1
            firstAyahId += surah.ayahCount
            val startPage = if (contiguous) {
                pagination.pageForAyah(first) ?: surah.startPage
            } else {
                surah.startPage
            }
            val endPage = (if (contiguous) pagination.pageForAyah(last) else null)
                // Before the edition's ranges load (or for a partial list) the page the next
                // surah opens on is the best bound there is.
                ?: (surahs.getOrNull(index + 1)?.startPage?.minus(1) ?: pagination.totalPages)
            val pages = startPage..endPage.coerceAtLeast(startPage)
            val juz = if (contiguous) {
                val firstJuz = KhatamConstants.juzForAyahId(first) ?: 1
                firstJuz..(KhatamConstants.juzForAyahId(last) ?: firstJuz).coerceAtLeast(firstJuz)
            } else {
                val firstJuz = pagination.juzForPage(pages.first)
                firstJuz..pagination.juzForPage(pages.last).coerceAtLeast(firstJuz)
            }
            surah.number to SurahSpan(surah.number, first, last, pages, juz)
        }.toMap()
    }

    /**
     * Where each of the 30 juz opens, as a surah and verse. Empty unless [surahs] is the whole
     * Qur'an in order, because the verse is found by counting through every surah before it.
     */
    fun juzStarts(surahs: List<Surah>): List<JuzStart> {
        val contiguous = surahs.withIndex().all { (index, surah) -> surah.number == index + 1 }
        if (!contiguous || surahs.sumOf { it.ayahCount } < Khatam.TOTAL_QURAN_AYAHS) {
            return emptyList()
        }
        var firstAyahId = 1
        val firstIds = surahs.map { surah -> firstAyahId.also { firstAyahId += surah.ayahCount } }
        return KhatamConstants.JUZ_AYAH_RANGES.mapIndexed { index, (startAyahId, _) ->
            val surahIndex = firstIds.indexOfLast { it <= startAyahId }
            JuzStart(
                juz = index + 1,
                surahNumber = surahs[surahIndex].number,
                ayahNumber = startAyahId - firstIds[surahIndex] + 1,
                ayahId = startAyahId,
            )
        }
    }

    /**
     * Global id of Al-Baqara 2:1. Printed mushafs name juz 1 by it (الٓمٓ), not by Al-Fatiha,
     * which stands before the juz names begin.
     */
    private const val AL_BAQARA_FIRST_AYAH_ID = 8

    /** The verse a juz is named by: its first verse, except juz 1 (see [AL_BAQARA_FIRST_AYAH_ID]). */
    fun namingAyahId(range: JuzRange): Int =
        if (range.juz == 1) AL_BAQARA_FIRST_AYAH_ID else range.firstAyahId

    /**
     * The first [count] words of a verse's text. A token with no letter in it is not a word: that
     * drops the rub marker `۞` that opens most juz and the pause marks (`ۚ`, `ۖ`…) between words.
     */
    fun openingWords(text: String, count: Int = 2): String =
        text.split(Regex("\\s+"))
            .filter { token -> token.any { it.isLetter() } }
            .take(count)
            .joinToString(" ")

    /**
     * The 30 juz ranges the content database's `juzs` table ships, for use before (or without)
     * a read of it. [KhatamConstants.JUZ_AYAH_RANGES] holds the same figures, and
     * `QuranJuzSectionsTest` checks them against the exported table.
     */
    fun defaultJuzRanges(): List<JuzRange> =
        KhatamConstants.JUZ_AYAH_RANGES.mapIndexed { index, (first, last) ->
            JuzRange(index + 1, first, last)
        }

    /**
     * Browse's juz-first index: one [JuzSection] per heading, each holding the part of every
     * surah printed in that juz, in order. A surah that crosses a juz boundary gives one
     * segment on each side, so the segments of a section cover its verses exactly.
     *
     * Empty unless [surahs] is the whole Qur'an in order, since verse numbers are counted
     * through every surah before.
     */
    fun juzSections(
        surahs: List<Surah>,
        pagination: MushafPagination,
        headings: List<JuzHeading>,
    ): List<JuzSection> {
        val contiguous = surahs.withIndex().all { (index, surah) -> surah.number == index + 1 }
        if (!contiguous || surahs.sumOf { it.ayahCount } < Khatam.TOTAL_QURAN_AYAHS) {
            return emptyList()
        }
        var next = 1
        val firstIds = surahs.map { surah -> next.also { next += surah.ayahCount } }

        // Before the edition's page ranges load, a verse is placed on its surah's opening page.
        fun page(ayahId: Int): Int = pagination.pageForAyah(ayahId)
            ?: surahs[firstIds.indexOfLast { it <= ayahId }.coerceAtLeast(0)].startPage

        return headings.sortedBy { it.juz }.map { heading ->
            val segments = surahs.indices.mapNotNull { index ->
                val surah = surahs[index]
                val surahFirst = firstIds[index]
                val surahLast = surahFirst + surah.ayahCount - 1
                val first = maxOf(surahFirst, heading.firstAyahId)
                val last = minOf(surahLast, heading.lastAyahId)
                if (first > last) return@mapNotNull null
                JuzSegment(
                    surahNumber = surah.number,
                    firstAyah = first - surahFirst + 1,
                    lastAyah = last - surahFirst + 1,
                    surahAyahCount = surah.ayahCount,
                    firstAyahId = first,
                    lastAyahId = last,
                    pages = page(first)..page(last).coerceAtLeast(page(first)),
                )
            }
            val firstPage = page(heading.firstAyahId)
            JuzSection(
                juz = heading.juz,
                firstAyahId = heading.firstAyahId,
                lastAyahId = heading.lastAyahId,
                openingWords = heading.openingWords,
                pages = firstPage..page(heading.lastAyahId).coerceAtLeast(firstPage),
                segments = segments,
            )
        }
    }
}
