package com.arshadshah.nimaz.domain.model

/**
 * The verses Verse of the Day chooses from: ones that stand on their own.
 *
 * It used to walk all 6,236 ayahs in mushaf order, one a day. A verse read in isolation, under a
 * heading that offers it as the day's verse, is a different thing from the same verse in its
 * passage: 17:63 — "Go, for whoever of them follows you, indeed Hell will be your recompense",
 * said to Iblis — came up as a Saturday's verse (#774). Narrative, legal detail, a line of
 * dialogue or half a sentence all read that way out of context.
 *
 * This is a curated list, not a filter, because "stands on its own" is a reading judgement no
 * rule over the text can make. **Owner: review and extend this list** — it is content, and a
 * starting set of widely quoted verses rather than a final one.
 */
object VerseOfTheDayPool {

    /** (surah, ayah) references, in the order the days walk them. */
    val references: List<Pair<Int, Int>> = listOf(
        2 to 152, 2 to 153, 2 to 186, 2 to 201, 2 to 255, 2 to 286,
        3 to 8, 3 to 26, 3 to 139, 3 to 159, 3 to 173, 3 to 190, 3 to 200,
        7 to 23, 9 to 51, 13 to 28, 14 to 7, 16 to 97, 16 to 128,
        18 to 10, 20 to 25, 20 to 114, 21 to 87, 23 to 118, 25 to 63,
        29 to 69, 33 to 41, 39 to 53, 40 to 60, 49 to 13, 50 to 16,
        55 to 13, 57 to 4, 64 to 11, 65 to 2, 65 to 3, 67 to 2,
        93 to 3, 93 to 5, 94 to 5, 94 to 6, 112 to 1,
    )

    /** [references] as global ayah ids (1..6236), the key `QuranRepository.getAyahById` takes. */
    val ayahIds: List<Int> by lazy { references.map { (surah, ayah) -> ayahId(surah, ayah) } }

    /** The global id of [surah]:[ayah] — the ayahs of every earlier surah, plus [ayah]. */
    fun ayahId(surah: Int, ayah: Int): Int {
        require(surah in 1..114) { "No surah $surah" }
        require(ayah in 1..SURAH_AYAH_COUNTS[surah - 1]) { "Surah $surah has no ayah $ayah" }
        return SURAH_AYAH_COUNTS.take(surah - 1).sum() + ayah
    }

    /** Ayah count of each of the 114 surahs, in mushaf order. Sums to 6,236. */
    internal val SURAH_AYAH_COUNTS = listOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109,
        123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60,
        34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
        54, 53, 89, 59, 37, 35, 38, 29, 18, 45,
        60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
        14, 11, 11, 18, 12, 12, 30, 52, 52, 44,
        28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
        29, 19, 36, 25, 22, 17, 19, 26, 30, 20,
        15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
        11, 8, 3, 9, 5, 4, 7, 3, 6, 3,
        5, 4, 5, 6,
    )
}
