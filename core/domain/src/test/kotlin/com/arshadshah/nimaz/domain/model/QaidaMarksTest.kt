package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The Qaida colours only the mark a lesson teaches. These tests run the rule over **every cell
 * the app ships** — `qaida_cells_data_v11.tsv` is the whole `qaida_cells` table of the pinned
 * data-v11 artifact (id, lesson, highlight group, Arabic), checked row for row against it — so a
 * lesson whose marks stop being found fails here, not on a child's screen.
 */
class QaidaMarksTest {

    private data class Cell(val id: Int, val lesson: Int, val group: String?, val text: String)

    private val cells: List<Cell> by lazy {
        val stream = checkNotNull(javaClass.classLoader.getResourceAsStream("qaida/qaida_cells_data_v11.tsv"))
        stream.bufferedReader(Charsets.UTF_8).readLines()
            .filterNot { it.startsWith("#") || it.isBlank() }
            .map { line ->
                val (id, lesson, group, text) = line.split('\t')
                Cell(id.toInt(), lesson.toInt(), group.ifEmpty { null }, text)
            }
    }

    private fun lesson(n: Int) = cells.filter { it.lesson == n }

    @Test
    fun `the fixture is the whole shipped course`() {
        assertThat(cells).hasSize(525)
        assertThat(cells.map { it.lesson }.toSet()).isEqualTo((1..17).toSet())
    }

    @Test
    fun `every group the content ships is either taught or deliberately plain`() {
        val unknown = cells.mapNotNull { it.group }.toSet().filter { QaidaMarks.forGroup(it) == null }
        // `word` (lesson 17) is the only shipped group that teaches no single mark.
        assertThat(unknown).containsExactly("word")
    }

    @Test
    fun `every cell with a taught mark shows it at least once`() {
        val missing = cells.filter { QaidaMarks.forGroup(it.group) != null }
            .filter { QaidaMarks.highlights(it.text, it.group).isEmpty() }
        assertThat(missing).isEmpty()
    }

    @Test
    fun `lesson 4 colours exactly the one short vowel on each cell`() {
        lesson(4).forEach { cell ->
            val marks = QaidaMarks.highlights(cell.text, cell.group)
            assertThat(marks).hasSize(1)
            val expected = mapOf("fatha" to 'َ', "kasra" to 'ِ', "damma" to 'ُ')[cell.group]
            assertThat(cell.text[marks.single()]).isEqualTo(expected)
        }
        assertThat(QaidaMarks.taughtIn(lesson(4).map { it.group }))
            .containsExactly(QaidaMark.FATHA, QaidaMark.KASRA, QaidaMark.DAMMA).inOrder()
    }

    @Test
    fun `lesson 5 colours its tanween, in the vowel's family`() {
        val taught = QaidaMarks.taughtIn(lesson(5).map { it.group })
        assertThat(taught).containsExactly(QaidaMark.FATHATAYN, QaidaMark.KASRATAYN, QaidaMark.DAMMATAYN).inOrder()
        assertThat(taught.map { it.family })
            .containsExactly(QaidaMarkFamily.A, QaidaMarkFamily.I, QaidaMarkFamily.U).inOrder()
        lesson(5).forEach { assertThat(QaidaMarks.highlights(it.text, it.group)).hasSize(1) }
    }

    @Test
    fun `fatha, kasra and damma are three families - damma no longer shares fatha's`() {
        assertThat(setOf(QaidaMark.FATHA.family, QaidaMark.KASRA.family, QaidaMark.DAMMA.family)).hasSize(3)
    }

    @Test
    fun `lesson 7 colours the standing mark and not the fatha beside it`() {
        // هَٰذَا carries two fathas and one dagger alif; only the dagger alif is the lesson.
        val haadhaa = lesson(7).single { it.text == "هَٰذَا" }
        val marks = QaidaMarks.highlights(haadhaa.text, haadhaa.group)
        assertThat(marks.map { haadhaa.text[it] }).containsExactly('ٰ')
        // The standing kasra and inverted damma sit outside the old U+064B..U+0652 range.
        assertThat(QaidaMarks.highlights("بٖ", "standing_kasra")).containsExactly(1)
        assertThat(QaidaMarks.highlights("بٗ", "inverted_damma")).containsExactly(1)
    }

    @Test
    fun `lesson 8 colours the madd letter and the soft letter`() {
        assertThat(QaidaMarks.highlights("بَا", "madd")).containsExactly(2)
        assertThat(QaidaMarks.highlights("بُو", "madd")).containsExactly(2)
        assertThat(QaidaMarks.highlights("بِي", "madd")).containsExactly(2)
        assertThat(QaidaMarks.highlights("بَوْ", "leen")).containsExactly(2)
        assertThat(QaidaMarks.highlights("بَيْ", "leen")).containsExactly(2)
        // A waw that carries its own vowel is a consonant, not a madd letter.
        assertThat(QaidaMarks.highlights("بَوَ", "madd")).isEmpty()
        lesson(8).forEach { assertThat(QaidaMarks.highlights(it.text, it.group)).hasSize(1) }
    }

    @Test
    fun `lessons 10 to 16 colour the sukoon, shadda or madd they name`() {
        mapOf(10 to 'ْ', 11 to 'ْ', 13 to 'ّ', 14 to 'ّ', 15 to 'ّ').forEach { (n, mark) ->
            lesson(n).forEach { cell ->
                val chars = QaidaMarks.highlights(cell.text, cell.group).map { cell.text[it] }.toSet()
                assertThat(chars).containsExactly(mark)
            }
        }
        // Lesson 16's long vowel is written آ.
        lesson(16).forEach { cell ->
            assertThat(QaidaMarks.highlights(cell.text, cell.group).map { cell.text[it] }).contains('آ')
        }
    }

    @Test
    fun `lesson 12 leaves the word without a shadda plain, as the contrast needs`() {
        val nazala = lesson(12).single { it.text == "نَزَلَ" }
        assertThat(QaidaMarks.highlights(nazala.text, nazala.group)).isEmpty()
        val nazzala = lesson(12).single { it.text == "نَزَّلَ" }
        assertThat(QaidaMarks.highlights(nazzala.text, nazzala.group).map { nazzala.text[it] }).containsExactly('ّ')
    }

    @Test
    fun `lesson 3 colours the elongation of the disjoined letters`() {
        lesson(3).forEach { cell ->
            val chars = QaidaMarks.highlights(cell.text, cell.group).map { cell.text[it] }.toSet()
            assertThat(chars).isNotEmpty()
            assertThat(chars - setOf('ٓ', 'ٰ')).isEmpty()
        }
    }

    @Test
    fun `lessons that teach no single mark colour nothing`() {
        listOf(1, 2, 6, 9, 17).forEach { n ->
            lesson(n).forEach { assertThat(QaidaMarks.highlights(it.text, it.group)).isEmpty() }
            assertThat(QaidaMarks.taughtIn(lesson(n).map { it.group })).isEmpty()
        }
    }

    @Test
    fun `an unknown group falls back to a vowel it names, or to nothing`() {
        assertThat(QaidaMarks.forGroup("Lesson 4 - KASRA marks")).isEqualTo(QaidaMark.KASRA)
        assertThat(QaidaMarks.forGroup(" Damma ")).isEqualTo(QaidaMark.DAMMA)
        assertThat(QaidaMarks.forGroup("long fatha")).isEqualTo(QaidaMark.FATHA)
        assertThat(QaidaMarks.forGroup("sun letters")).isNull()
        assertThat(QaidaMarks.forGroup("  ")).isNull()
        assertThat(QaidaMarks.forGroup(null)).isNull()
        assertThat(QaidaMarks.highlights("بَ", null as QaidaMark?)).isEmpty()
    }
}
