package com.arshadshah.nimaz.domain.model

import java.text.Normalizer

/**
 * One verse located on every axis the reader's "Go to" sheet offers: its surah and verse, and
 * the page, juz and hizb it is printed in.
 *
 * @property verseCount the verses in [surah], which bounds the Verse box.
 */
data class QuranPosition(
    val ayahId: Int,
    val surah: Int,
    val verse: Int,
    val verseCount: Int,
    val page: Int,
    val juz: Int,
    val hizb: Int,
)

/**
 * The surah ↔ verse ↔ page ↔ juz ↔ hizb mapping behind the reader's linked "Go to" boxes.
 *
 * Every box names a verse: a surah and verse name one directly, and a page, juz or hizb names
 * the verse it opens on. Changing any box therefore moves one target verse, and every other box
 * is read back off that verse with [locate] — which is what keeps the five boxes agreeing with
 * each other whichever one was typed in.
 *
 * Pure, so the sheet's rules are unit-tested without a database. The parts come from the
 * sources the rest of the app already trusts: verse ids from the surah verse counts (a surah's
 * ids follow the ones before it, as in [QuranStructure.surahSpans]), pages from the active
 * edition's [MushafPagination], juz from [KhatamConstants.JUZ_AYAH_RANGES], and hizbs from
 * [HIZB_START_AYAH_IDS].
 *
 * @param surahAyahCounts the verse count of every surah, in order from Al-Fatiha.
 */
class QuranCoordinates(
    surahAyahCounts: List<Int>,
    private val pagination: MushafPagination,
) {
    private val counts: List<Int> = surahAyahCounts
    private val firstIds: IntArray = IntArray(counts.size).also { starts ->
        var next = 1
        counts.forEachIndexed { index, count ->
            starts[index] = next
            next += count
        }
    }

    /** The number of surahs this mapping knows. */
    val surahCount: Int get() = counts.size

    /** The verses in the whole Quran, as far as the surah counts say. */
    val totalAyahs: Int = counts.sum()

    /** Pages in the active edition: the Page box's bound. */
    val totalPages: Int get() = pagination.totalPages

    /** Whether there is anything to map: the surah list has loaded. */
    val isReady: Boolean get() = counts.isNotEmpty()

    /** The global id of verse [verse] of [surah], both clamped to what exists. */
    fun ayahId(surah: Int, verse: Int): Int {
        if (!isReady) return 1
        val s = surah.coerceIn(1, counts.size)
        return firstIds[s - 1] + verse.coerceIn(1, counts[s - 1]) - 1
    }

    /** The first verse printed on [page] of the active edition, clamped to its pages. */
    fun firstAyahOfPage(page: Int): Int =
        pagination.rangeFor(page.coerceIn(1, pagination.totalPages))?.minAyahId ?: 1

    /** The verse juz [juz] opens on, clamped to 1..30. */
    fun firstAyahOfJuz(juz: Int): Int =
        KhatamConstants.JUZ_AYAH_RANGES[juz.coerceIn(1, Khatam.TOTAL_JUZ) - 1].first

    /** The verse hizb [hizb] opens on, clamped to 1..60. */
    fun firstAyahOfHizb(hizb: Int): Int =
        HIZB_START_AYAH_IDS[hizb.coerceIn(1, TOTAL_HIZB) - 1]

    /**
     * [ayahId] on every axis. The page is 0 while the active edition's page ranges have not
     * loaded, rather than a guess: a wrong page number in a box is worse than an empty one.
     */
    fun locate(ayahId: Int): QuranPosition {
        val id = ayahId.coerceIn(1, totalAyahs.coerceAtLeast(1))
        val surahIndex = surahIndexOf(id)
        return QuranPosition(
            ayahId = id,
            surah = surahIndex + 1,
            verse = if (isReady) id - firstIds[surahIndex] + 1 else 1,
            verseCount = counts.getOrElse(surahIndex) { 1 },
            page = pagination.pageForAyah(id) ?: 0,
            juz = KhatamConstants.juzForAyahId(id) ?: 1,
            hizb = hizbOf(id),
        )
    }

    private fun surahIndexOf(ayahId: Int): Int {
        if (!isReady) return 0
        var low = 0
        var high = firstIds.size - 1
        while (low < high) {
            val mid = (low + high + 1) / 2
            if (firstIds[mid] <= ayahId) low = mid else high = mid - 1
        }
        return low
    }

    companion object {
        /** The Quran's hizbs: two to a juz. */
        const val TOTAL_HIZB: Int = 60

        /**
         * The verse each of the 60 hizbs opens on, as a global ayah id — the first quarter of
         * every hizb in the content database's `hizb_quarters` table. Reference data, held
         * here as [KhatamConstants.JUZ_AYAH_RANGES] holds the juz: every odd hizb opens its
         * juz, which `QuranCoordinatesTest` checks against that table.
         */
        val HIZB_START_AYAH_IDS: List<Int> = listOf(
            1, 82, 149, 210, 260, 308, 386, 464, 517, 581,
            641, 696, 751, 825, 900, 955, 1042, 1125, 1201, 1269,
            1328, 1390, 1479, 1557, 1649, 1726, 1803, 1952, 2030, 2128,
            2215, 2349, 2484, 2596, 2674, 2812, 2876, 3043, 3215, 3303,
            3386, 3491, 3564, 3630, 3733, 3933, 4090, 4174, 4265, 4349,
            4511, 4601, 4706, 4902, 5105, 5178, 5242, 5448, 5673, 5949,
        )

        /** The hizb (1..60) holding [ayahId]. */
        fun hizbOf(ayahId: Int): Int {
            val index = HIZB_START_AYAH_IDS.indexOfLast { it <= ayahId }
            return (index + 1).coerceAtLeast(1)
        }
    }
}

/**
 * The surahs a "Go to" search box offers for what has been typed.
 *
 * A number matches surahs whose number starts with it, so "36" finds Ya-Sin and "3" lists 3 and
 * 30–39. Anything else is matched against the surah's names with case, accents, hyphens and
 * spaces ignored — "kahf" finds Al-Kahf, "yasin" finds Ya-Sin and "ta ha" finds Ta-Ha — and a
 * name that *starts* with the text, once its "Al-" is set aside, is listed before one that only
 * contains it. Arabic is matched as typed. A blank query lists every surah.
 */
object QuranSurahSearch {

    fun match(query: String, surahs: List<Surah>): List<Surah> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return surahs
        if (trimmed.all { it.isDigit() }) {
            return surahs.filter { it.number.toString().startsWith(trimmed.trimStart('0').ifEmpty { "0" }) }
        }
        val wanted = normalise(trimmed)
        if (wanted.isEmpty()) {
            return surahs.filter { it.nameArabic.contains(trimmed) }
        }
        val scored = surahs.mapNotNull { surah ->
            val names = listOf(surah.nameTransliteration, surah.nameEnglish).map(::normalise)
            val bare = names.map { it.removeArticle() }
            when {
                bare.any { it.startsWith(wanted) } || names.any { it.startsWith(wanted) } -> 0 to surah
                names.any { it.contains(wanted) } -> 1 to surah
                surah.nameArabic.contains(trimmed) -> 1 to surah
                else -> null
            }
        }
        return scored.sortedWith(compareBy({ it.first }, { it.second.number })).map { it.second }
    }

    /** Lower case, accents and marks dropped, and only letters and digits kept. */
    fun normalise(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .filter { it in 'a'..'z' || it in '0'..'9' }

    private fun String.removeArticle(): String =
        ARTICLES.firstOrNull { startsWith(it) && length > it.length }?.let { removePrefix(it) } ?: this

    /** "Al-", and the assimilated forms the transliterations use ("An-Nisa", "Ash-Shams"). */
    private val ARTICLES = listOf("ash", "adh", "al", "an", "ar", "as", "at", "az", "ad")
}
