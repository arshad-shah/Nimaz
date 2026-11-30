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
}
