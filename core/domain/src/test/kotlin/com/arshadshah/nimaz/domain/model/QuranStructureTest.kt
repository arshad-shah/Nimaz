package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [QuranStructure] over the whole Qur'an, against the shipped database's own `ayahs.page` and
 * `ayahs.juz` columns ([QuranStructureFixture]) rather than a second copy of the arithmetic.
 */
class QuranStructureTest {

    private val spans = QuranStructure.surahSpans(
        QuranStructureFixture.surahs,
        QuranStructureFixture.pagination,
    )

    @Test
    fun `all 114 surahs have the page and juz span the database gives them`() {
        assertThat(spans.keys).containsExactlyElementsIn(1..114)
        val actual = spans.values.map { Triple(it.surahNumber, it.pages, it.juz) }
        val expected = QuranStructureFixture.expectedSurahSpans
            .map { Triple(it.surahNumber, it.pages, it.juz) }
        assertThat(actual).containsExactlyElementsIn(expected).inOrder()
    }

    @Test
    fun `the surahs' verses cover the Quran exactly once`() {
        val ordered = spans.values.sortedBy { it.surahNumber }
        assertThat(ordered.first().firstAyahId).isEqualTo(1)
        assertThat(ordered.last().lastAyahId).isEqualTo(Khatam.TOTAL_QURAN_AYAHS)
        ordered.zipWithNext().forEach { (a, b) ->
            assertThat(b.firstAyahId).isEqualTo(a.lastAyahId + 1)
        }
    }

    @Test
    fun `all 30 juz open at the surah and verse the database gives them`() {
        val starts = QuranStructure.juzStarts(QuranStructureFixture.surahs)

        assertThat(starts.map { Triple(it.juz, it.surahNumber, it.ayahNumber) })
            .containsExactlyElementsIn(
                QuranStructureFixture.expectedJuzStarts
                    .map { Triple(it.juz, it.surahNumber, it.ayahNumber) }
            ).inOrder()
    }

    @Test
    fun `a single-juz surah has a one-juz span`() {
        assertThat(spans.getValue(1).juz).isEqualTo(1..1)
        assertThat(spans.getValue(114).juz).isEqualTo(30..30)
        assertThat(spans.getValue(2).juz).isEqualTo(1..3)
        assertThat(spans.getValue(2).pages).isEqualTo(2..49)
        assertThat(spans.getValue(4).pages).isEqualTo(77..106)
    }

    @Test
    fun `a partial list falls back to pages rather than miscounting verses`() {
        val two = QuranStructureFixture.surahs.filter { it.number in setOf(17, 18) }

        val partial = QuranStructure.surahSpans(two, QuranStructureFixture.pagination)

        assertThat(partial.getValue(17).pages.first).isEqualTo(282)
        assertThat(QuranStructure.juzStarts(two)).isEmpty()
    }
}
