package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Browse's juz-first index, [QuranStructure.juzSections], over the whole Qur'an.
 *
 * The expected figures come from the shipped database as exported into [QuranStructureFixture]:
 * the `juzs` table for each juz's verses, and `ayahs.page` (the `P` rows) for pages, which this
 * test reads with its own lookup rather than through [MushafPagination].
 */
class QuranJuzSectionsTest {

    private val sections = QuranStructure.juzSections(
        QuranStructureFixture.surahs,
        QuranStructureFixture.pagination,
        QuranStructureFixture.juzHeadings,
    )

    /** Global ayah id → page, straight from the `P` rows. */
    private fun pageOf(ayahId: Int): Int =
        QuranStructureFixture.pageRanges.first { ayahId in it.minAyahId..it.maxAyahId }.page

    /** Global ayah id of verse 1 of each surah. */
    private val firstIdOfSurah: Map<Int, Int> = run {
        var next = 1
        QuranStructureFixture.surahs.associate { surah ->
            (surah.number to next).also { next += surah.ayahCount }
        }
    }

    private val segments get() = sections.flatMap { it.segments }

    @Test
    fun `there are 30 sections, in order, carrying the juzs table's verses`() {
        assertThat(sections.map { it.juz }).containsExactlyElementsIn(1..30).inOrder()
        assertThat(sections.map { Triple(it.juz, it.firstAyahId, it.lastAyahId) })
            .containsExactlyElementsIn(
                QuranStructureFixture.juzRows.map { Triple(it.juz, it.startAyahId, it.endAyahId) }
            ).inOrder()
    }

    @Test
    fun `each juz's rows cover exactly its verses, with no gap and no overlap`() {
        sections.forEach { section ->
            val rows = section.segments
            assertThat(rows.first().firstAyahId).isEqualTo(section.firstAyahId)
            assertThat(rows.last().lastAyahId).isEqualTo(section.lastAyahId)
            rows.zipWithNext().forEach { (a, b) ->
                assertThat(b.firstAyahId).isEqualTo(a.lastAyahId + 1)
            }
            rows.forEach { row ->
                // A row's verse numbers name the same verses as its global ids.
                val base = firstIdOfSurah.getValue(row.surahNumber) - 1
                assertThat(row.firstAyahId).isEqualTo(base + row.firstAyah)
                assertThat(row.lastAyahId).isEqualTo(base + row.lastAyah)
            }
        }
        assertThat(sections.first().firstAyahId).isEqualTo(1)
        assertThat(sections.last().lastAyahId).isEqualTo(Khatam.TOTAL_QURAN_AYAHS)
    }

    @Test
    fun `every surah has exactly one full row, in the juz holding its first verse`() {
        val full = sections.flatMap { section ->
            section.segments.filter { it.opensSurah }.map { section.juz to it.surahNumber }
        }
        assertThat(full.map { it.second }).containsExactlyElementsIn(1..114).inOrder()
        val juzOfFirstVerse = QuranStructureFixture.expectedSurahSpans.associate {
            it.surahNumber to it.juz.first
        }
        full.forEach { (juz, surah) -> assertThat(juz).isEqualTo(juzOfFirstVerse[surah]) }
    }

    @Test
    fun `there are 135 rows, as in data-v11`() {
        assertThat(segments).hasSize(135)
    }

    @Test
    fun `the continued rows are exactly the ones not starting at verse 1`() {
        val continued = segments.filterNot { it.opensSurah }
        assertThat(continued).hasSize(21)
        continued.forEach { assertThat(it.firstAyah).isGreaterThan(1) }
        // Each one picks up exactly where the same surah left off in the juz before.
        sections.zipWithNext().forEach { (before, after) ->
            val first = after.segments.first()
            if (!first.opensSurah) {
                val last = before.segments.last()
                assertThat(last.surahNumber).isEqualTo(first.surahNumber)
                assertThat(first.firstAyah).isEqualTo(last.lastAyah + 1)
            }
        }
    }

    @Test
    fun `every row's pages run from its first verse's page to its last verse's page`() {
        segments.forEach { row ->
            assertThat(row.pages).isEqualTo(pageOf(row.firstAyahId)..pageOf(row.lastAyahId))
        }
        sections.forEach { section ->
            assertThat(section.pages)
                .isEqualTo(pageOf(section.firstAyahId)..pageOf(section.lastAyahId))
        }
    }

    @Test
    fun `juz 3 is the end of Al-Baqara and the first 92 verses of Aal-Imran`() {
        val juz3 = sections[2]
        assertThat(juz3.pages).isEqualTo(42..62)
        assertThat(juz3.segments.map { listOf(it.surahNumber, it.firstAyah, it.lastAyah) })
            .containsExactly(listOf(2, 253, 286), listOf(3, 1, 92)).inOrder()
        assertThat(juz3.segments.map { it.pages }).containsExactly(42..49, 50..62).inOrder()
        assertThat(juz3.segments[1].surahAyahCount).isEqualTo(200)
        assertThat(juz3.segments[1].runsOn).isTrue()
    }

    @Test
    fun `a surah whose last page is shared with the next keeps that page`() {
        // An-Nisa ends on page 106, where Al-Ma'ida opens.
        val nisa = sections[5].segments.first { it.surahNumber == 4 }
        assertThat(nisa.pages.last).isEqualTo(106)
    }

    @Test
    fun `a juz is named by the first two words of its opening verse, without the rub marker`() {
        val words = sections.associate { it.juz to it.openingWords }
        // Escaped, because the same letters typed by hand can order their marks differently.
        assertThat(words[1]).isEqualTo("\u0627\u0644\u0653\u0645\u0653") // الٓمٓ
        assertThat(words[2]).isEqualTo(SAYAQULU_AL_SUFAHA)
        assertThat(words[3]).isEqualTo(
            "\u062a\u0650\u0644\u0652\u0643\u064e \u0671\u0644\u0631\u0651\u064f\u0633\u064f\u0644\u064f"
        )
        assertThat(words[26]).isEqualTo("\u062d\u0645\u0653") // حمٓ
        // A pause mark is not a word either: juz 14 opens "الٓر ۚ تِلْكَ".
        assertThat(words[14]).isEqualTo("\u0627\u0644\u0653\u0631 \u062a\u0650\u0644\u0652\u0643\u064e")
        words.values.forEach {
            assertThat(it).doesNotContain(RUB)
            assertThat(it).isNotEmpty()
        }
    }

    @Test
    fun `opening words drop tokens with no letters`() {
        assertThat(QuranStructure.openingWords("$RUB $SAYAQULU_AL_SUFAHA \u0645\u0650\u0646\u064e \u06da"))
            .isEqualTo(SAYAQULU_AL_SUFAHA)
        assertThat(QuranStructure.openingWords("")).isEmpty()
    }

    @Test
    fun `juz 1 is named by Al-Baqara's first verse`() {
        assertThat(QuranStructure.namingAyahId(JuzRange(1, 1, 148))).isEqualTo(8)
        assertThat(QuranStructure.namingAyahId(JuzRange(2, 149, 259))).isEqualTo(149)
        QuranStructureFixture.juzRows.forEach {
            assertThat(QuranStructure.namingAyahId(JuzRange(it.juz, it.startAyahId, it.endAyahId)))
                .isEqualTo(it.namingAyahId)
        }
    }

    @Test
    fun `the default juz ranges are the juzs table`() {
        assertThat(QuranStructure.defaultJuzRanges()).isEqualTo(QuranStructureFixture.juzRanges)
    }

    @Test
    fun `a partial surah list has no sections`() {
        val two = QuranStructureFixture.surahs.take(2)
        assertThat(
            QuranStructure.juzSections(two, QuranStructureFixture.pagination, QuranStructureFixture.juzHeadings)
        ).isEmpty()
    }

    private companion object {
        /** The rub-al-hizb marker that opens most juz in the Uthmani text. */
        const val RUB = "\u06de"

        /** سَيَقُولُ ٱلسُّفَهَآءُ — juz 2's opening words as the database spells them. */
        const val SAYAQULU_AL_SUFAHA =
            "\u0633\u064e\u064a\u064e\u0642\u064f\u0648\u0644\u064f " +
                "\u0671\u0644\u0633\u0651\u064f\u0641\u064e\u0647\u064e\u0627\u0653\u0621\u064f"
    }
}
