package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.PageAyahRange
import com.arshadshah.nimaz.domain.model.QuranCoordinates
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The Go to sheet's linked boxes: whichever box changes, the target moves to the verse it names
 * and every other box follows.
 */
class ReaderGoToTest {

    private fun surah(number: Int, name: String, verses: Int) = Surah(
        number = number,
        nameArabic = "",
        nameEnglish = name,
        nameTransliteration = name,
        revelationType = RevelationType.MECCAN,
        ayahCount = verses,
        orderInMushaf = number,
    )

    // Al-Fatiha and Al-Baqara, with their first 42 Madani pages.
    private val surahs = listOf(surah(1, "Al-Fatiha", 7), surah(2, "Al-Baqara", 286), surah(3, "Aal-Imran", 200))
    private val pageStarts = listOf(
        1, 8, 13, 24, 32, 37, 45, 56, 65, 69, 77, 84, 91, 96, 101, 109, 113, 120, 127, 134,
        142, 149, 153, 161, 171, 177, 184, 189, 194, 198, 204, 210, 218, 223, 227, 232, 238,
        241, 245, 253, 256, 260,
    )
    private val coordinates = QuranCoordinates(
        surahs.map { it.ayahCount },
        MushafPagination.from(
            MushafScript.MADANI,
            pageStarts.mapIndexed { i, first ->
                val last = pageStarts.getOrNull(i + 1)?.minus(1) ?: 263
                PageAyahRange(i + 1, first, last, last - first + 1)
            },
        ),
    )

    private fun open(at: Int = 12) = reduce(null, ReaderGoToEvent.Open(at))!!

    private fun reduce(state: ReaderGoToState?, event: ReaderGoToEvent) =
        ReaderGoTo.reduce(state, event, coordinates, surahs)

    @Test
    fun `the sheet opens on the reading position`() {
        val sheet = open(at = 12)

        assertThat(sheet.target).isEqualTo(sheet.readingPosition)
        assertThat(sheet.target.surah to sheet.target.verse).isEqualTo(2 to 5)
        assertThat(sheet.isAtReadingPosition).isTrue()
        assertThat(sheet.totalPages).isEqualTo(42)
    }

    @Test
    fun `a page moves the target to the page's first verse, and the other boxes follow`() {
        val sheet = reduce(open(), ReaderGoToEvent.PageChanged(4))!!

        assertThat(sheet.target.ayahId).isEqualTo(24)
        assertThat(sheet.target.surah to sheet.target.verse).isEqualTo(2 to 17)
        assertThat(sheet.target.juz).isEqualTo(1)
        assertThat(sheet.target.hizb).isEqualTo(1)
        assertThat(sheet.activeBox).isEqualTo(ReaderGoToBox.PAGE)
        assertThat(sheet.isAtReadingPosition).isFalse()
    }

    @Test
    fun `a juz moves the target to the verse it opens on`() {
        val sheet = reduce(open(), ReaderGoToEvent.JuzChanged(3))!!

        assertThat(sheet.target.surah to sheet.target.verse).isEqualTo(2 to 253)
        assertThat(sheet.target.page).isEqualTo(42)
        assertThat(sheet.target.hizb).isEqualTo(5)
        assertThat(sheet.activeBox).isEqualTo(ReaderGoToBox.JUZ)
    }

    @Test
    fun `a hizb moves the target to the verse it opens on`() {
        val sheet = reduce(open(), ReaderGoToEvent.HizbChanged(2))!!

        assertThat(sheet.target.surah to sheet.target.verse).isEqualTo(2 to 75)
        assertThat(sheet.target.juz).isEqualTo(1)
        assertThat(sheet.target.page).isEqualTo(11)
        assertThat(sheet.activeBox).isEqualTo(ReaderGoToBox.HIZB)
    }

    @Test
    fun `a verse stays in the target's surah and is clamped to it`() {
        val sheet = reduce(open(), ReaderGoToEvent.VerseChanged(255))!!
        assertThat(sheet.target.ayahId).isEqualTo(262)
        assertThat(sheet.target.page).isEqualTo(42)
        assertThat(sheet.target.juz).isEqualTo(3)

        val clamped = reduce(sheet, ReaderGoToEvent.VerseChanged(999))!!
        assertThat(clamped.target.verse).isEqualTo(286)
        assertThat(clamped.target.surah).isEqualTo(2)
        assertThat(reduce(sheet, ReaderGoToEvent.VerseChanged(0))!!.target.verse).isEqualTo(1)
    }

    @Test
    fun `typing a surah lists the matches without moving the target`() {
        val start = open()
        val searching = reduce(start, ReaderGoToEvent.SurahQueryChanged("baq"))!!

        assertThat(searching.suggestions.map { it.number }).containsExactly(2)
        assertThat(searching.surahQuery).isEqualTo("baq")
        assertThat(searching.target).isEqualTo(start.target)
        assertThat(searching.activeBox).isEqualTo(ReaderGoToBox.SURAH)
        assertThat(reduce(start, ReaderGoToEvent.SurahQueryChanged("3"))!!.suggestions.map { it.number })
            .containsExactly(3)
    }

    @Test
    fun `picking a surah goes to its first verse and ends the search`() {
        val searching = reduce(open(), ReaderGoToEvent.SurahQueryChanged("fat"))
        val picked = reduce(searching, ReaderGoToEvent.SurahPicked(1))!!

        assertThat(picked.target.ayahId).isEqualTo(1)
        assertThat(picked.surahQuery).isNull()
        assertThat(picked.suggestions).isEmpty()
    }

    @Test
    fun `where I was puts every box back`() {
        val moved = reduce(open(at = 12), ReaderGoToEvent.JuzChanged(3))
        val back = reduce(moved, ReaderGoToEvent.BackToReadingPosition)!!

        assertThat(back.target.ayahId).isEqualTo(12)
        assertThat(back.isAtReadingPosition).isTrue()
    }

    @Test
    fun `moving drops the old preview, staying keeps it`() {
        val loaded = open().copy(previewArabic = "old", previewTranslation = "old text")

        val moved = reduce(loaded, ReaderGoToEvent.PageChanged(10))!!
        assertThat(moved.previewArabic).isNull()
        assertThat(moved.previewTranslation).isNull()

        val stayed = reduce(loaded, ReaderGoToEvent.BackToReadingPosition)!!
        assertThat(stayed.previewArabic).isEqualTo("old")
    }

    @Test
    fun `closing, or an event on a closed sheet, leaves no sheet`() {
        assertThat(reduce(open(), ReaderGoToEvent.Close)).isNull()
        assertThat(reduce(null, ReaderGoToEvent.PageChanged(3))).isNull()
    }
}
