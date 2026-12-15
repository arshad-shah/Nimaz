package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The mapping behind the reader's linked "Go to" boxes: a surah and verse, a page, a juz or a
 * hizb each name one verse, and every other box is read back off it.
 */
class QuranCoordinatesTest {

    /** The first 43 Madani pages, as the content database prints them. */
    private val madaniPageStarts = listOf(
        1, 8, 13, 24, 32, 37, 45, 56, 65, 69, 77, 84, 91, 96, 101, 109, 113, 120, 127, 134,
        142, 149, 153, 161, 171, 177, 184, 189, 194, 198, 204, 210, 218, 223, 227, 232, 238,
        241, 245, 253, 256, 260, 264,
    )

    private val pagination = MushafPagination.from(
        MushafScript.MADANI,
        madaniPageStarts.mapIndexed { index, first ->
            val last = madaniPageStarts.getOrNull(index + 1)?.minus(1) ?: 266
            PageAyahRange(page = index + 1, minAyahId = first, maxAyahId = last, ayahCount = last - first + 1)
        },
    )

    private val coordinates = QuranCoordinates(VerseOfTheDayPool.SURAH_AYAH_COUNTS, pagination)

    @Test
    fun `a surah and verse name one verse, and it is found on every axis`() {
        val throne = coordinates.locate(coordinates.ayahId(surah = 2, verse = 255))

        assertThat(throne).isEqualTo(
            QuranPosition(ayahId = 262, surah = 2, verse = 255, verseCount = 286, page = 42, juz = 3, hizb = 5)
        )
    }

    @Test
    fun `a page names the first verse printed on it`() {
        val pageFour = coordinates.locate(coordinates.firstAyahOfPage(4))

        assertThat(pageFour.surah).isEqualTo(2)
        assertThat(pageFour.verse).isEqualTo(17)
        assertThat(pageFour.page).isEqualTo(4)
    }

    @Test
    fun `a juz names the verse it opens on`() {
        val juzTwo = coordinates.locate(coordinates.firstAyahOfJuz(2))

        assertThat(juzTwo.surah to juzTwo.verse).isEqualTo(2 to 142)
        assertThat(juzTwo.juz).isEqualTo(2)
        // Juz 2 opens hizb 3: two hizbs to a juz.
        assertThat(juzTwo.hizb).isEqualTo(3)
    }

    @Test
    fun `a hizb names the verse it opens on, halfway through its juz`() {
        val hizbTwo = coordinates.locate(coordinates.firstAyahOfHizb(2))

        assertThat(hizbTwo.surah to hizbTwo.verse).isEqualTo(2 to 75)
        assertThat(hizbTwo.hizb).isEqualTo(2)
        assertThat(hizbTwo.juz).isEqualTo(1)
    }

    @Test
    fun `every odd hizb opens its juz`() {
        KhatamConstants.JUZ_AYAH_RANGES.forEachIndexed { index, (juzStart, _) ->
            assertThat(QuranCoordinates.HIZB_START_AYAH_IDS[index * 2]).isEqualTo(juzStart)
        }
        assertThat(QuranCoordinates.HIZB_START_AYAH_IDS).isInStrictOrder()
        assertThat(QuranCoordinates.HIZB_START_AYAH_IDS).hasSize(QuranCoordinates.TOTAL_HIZB)
    }

    @Test
    fun `out of range numbers are clamped rather than refused`() {
        // A verse past the surah's end is its last verse; the surah past 114 is An-Nas.
        assertThat(coordinates.locate(coordinates.ayahId(2, 999)).verse).isEqualTo(286)
        assertThat(coordinates.locate(coordinates.ayahId(200, 1)).surah).isEqualTo(114)
        assertThat(coordinates.ayahId(1, 0)).isEqualTo(1)
        assertThat(coordinates.firstAyahOfJuz(31)).isEqualTo(5673)
        assertThat(coordinates.firstAyahOfHizb(0)).isEqualTo(1)
        assertThat(coordinates.firstAyahOfPage(999)).isEqualTo(264)
        assertThat(coordinates.locate(9999).ayahId).isEqualTo(6236)
    }

    @Test
    fun `a verse beyond the loaded pages has no page, rather than a guessed one`() {
        assertThat(coordinates.locate(6236).page).isEqualTo(0)
        assertThat(coordinates.locate(6236).hizb).isEqualTo(60)
    }

    @Test
    fun `before the surah list loads there is nothing to map`() {
        val empty = QuranCoordinates(emptyList(), pagination)

        assertThat(empty.isReady).isFalse()
        assertThat(empty.ayahId(2, 255)).isEqualTo(1)
        assertThat(empty.locate(262).surah).isEqualTo(1)
    }

    // ---- Surah search ----

    private fun surah(number: Int, name: String, arabic: String = "") = Surah(
        number = number,
        nameArabic = arabic,
        nameEnglish = name,
        nameTransliteration = name,
        revelationType = RevelationType.MECCAN,
        ayahCount = 10,
        orderInMushaf = number,
    )

    private val surahs = listOf(
        surah(2, "Al-Baqara", "البقرة"),
        surah(3, "Aal-Imran"),
        surah(18, "Al-Kahf", "الكهف"),
        surah(20, "Ta-Ha"),
        surah(30, "Ar-Rum"),
        surah(36, "Yasin"),
        surah(55, "Ar-Rahman"),
        surah(114, "An-Nas"),
    )

    private fun search(query: String) = QuranSurahSearch.match(query, surahs).map { it.number }

    @Test
    fun `a name is found with its article, hyphen, accents and case ignored`() {
        assertThat(search("kahf")).containsExactly(18)
        assertThat(search("yasin")).containsExactly(36)
        assertThat(search("ta ha")).containsExactly(20)
        assertThat(search("Ár-Raḥmān")).containsExactly(55)
    }

    @Test
    fun `a number finds surahs whose number starts with it`() {
        assertThat(search("36")).containsExactly(36)
        assertThat(search("3")).containsExactly(3, 30, 36).inOrder()
        assertThat(search("036")).containsExactly(36)
    }

    @Test
    fun `a name that starts with the text comes before one that only contains it`() {
        // "ra" opens Ar-Rahman once its article is set aside, and is only inside Al-Baqara and
        // Aal-Imran, which therefore come after it although their numbers are lower.
        assertThat(search("ra")).containsExactly(55, 2, 3).inOrder()
    }

    @Test
    fun `arabic is matched as typed, and a blank box lists everything`() {
        assertThat(search("الكهف")).containsExactly(18)
        assertThat(search("  ")).hasSize(surahs.size)
        assertThat(search("zzz")).isEmpty()
    }
}
