package com.arshadshah.nimaz.presentation.components.molecules

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.MushafLine
import com.arshadshah.nimaz.domain.model.MushafLineType
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * The 16-line page's verse band covers exactly the verse's words, on real layout rows.
 *
 * Each word is its own text node here, so the oracle is simply where each word of the verse was
 * placed — dev's mapping, a box behind every word whose `ayahId` is the verse. The band must
 * cover every one of them and nothing beyond the verse's first-to-last word on any row.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h1400dp-xhdpi")
class MushafLineHighlightTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val mark = Color(0xFFFF0000)
    private val tolerancePx = 8

    private val fatihah = Surah(1, "الفاتحة", "The Opening", "Al-Fatihah", RevelationType.MECCAN, 7, 1, 1)
    private val baqarah = Surah(2, "البقرة", "The Cow", "Al-Baqarah", RevelationType.MEDINAN, 286, 2, 2)

    private class WordBox(val ayahId: Int, val bounds: Rect)

    private fun render(lines: List<MushafLine>, ayahId: Int, playing: Boolean): Pair<Bitmap, List<List<WordBox>>> {
        var view: android.view.View? = null
        composeRule.setThemedContent {
            view = LocalView.current
            Box(Modifier.background(Color.White).width(411.dp)) {
                MushafLineLayout(
                    lines = lines,
                    surahMap = mapOf(1 to fatihah, 2 to baqarah),
                    onAyahClick = { _, _ -> },
                    highlightedAyahId = if (playing) ayahId else null,
                    selectedAyahId = if (playing) null else ayahId,
                    textColor = Color.Transparent,
                    highlightColor = mark,
                    selectedColor = mark,
                    basmalahColor = Color.Transparent,
                    divisionMarkerColor = Color.Transparent,
                )
            }
        }
        composeRule.waitForIdle()
        val root = view!!
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(bitmap))

        // Every word node, in composition order, paired with the layout's words in reading order.
        val ayahLines = lines.filter { it.type == MushafLineType.AYAH }
        val texts = ayahLines.flatMap { line -> line.words.map { it.text } }.toSet()
        val nodes = composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode().let { root ->
            val out = ArrayList<androidx.compose.ui.semantics.SemanticsNode>()
            fun walk(n: androidx.compose.ui.semantics.SemanticsNode) {
                val text = n.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }
                if (text != null && text in texts) out += n
                n.children.forEach(::walk)
            }
            walk(root)
            out
        }
        val words = ayahLines.flatMap { it.words }
        assertWithMessage("one text node per word").that(nodes.size).isEqualTo(words.size)
        var i = 0
        val boxes = ayahLines.map { line -> line.words.map { w -> WordBox(w.ayahId, nodes[i++].boundsInRoot) } }
        return bitmap to boxes
    }

    private fun isMark(pixel: Int): Boolean {
        val m = mark.toArgb()
        return abs(android.graphics.Color.red(pixel) - android.graphics.Color.red(m)) <= 40 &&
            android.graphics.Color.green(pixel) <= 60 && android.graphics.Color.blue(pixel) <= 60
    }

    private fun assertCoversExactlyTheVerse(lines: List<MushafLine>, ayahId: Int, playing: Boolean) {
        val (bitmap, rows) = render(lines, ayahId, playing)
        var rowsWithVerse = 0
        rows.forEachIndexed { row, words ->
            val top = words.minOf { it.bounds.top }.toInt()
            val bottom = words.maxOf { it.bounds.bottom }.toInt()
            val marked = (0 until bitmap.width).filter { x -> (top until bottom).any { y -> isMark(bitmap.getPixel(x, y)) } }.toSet()
            val mine = words.filter { it.ayahId == ayahId }
            if (mine.isEmpty()) {
                assertWithMessage("row $row holds none of verse $ayahId's words but is highlighted at x=${marked.minOrNull()}..${marked.maxOrNull()}")
                    .that(marked).isEmpty()
                return@forEachIndexed
            }
            rowsWithVerse++
            for (word in mine) {
                val inner = (word.bounds.left.toInt() + 2) until (word.bounds.right.toInt() - 2)
                val uncovered = inner.filter { it !in marked }
                assertWithMessage("row $row: verse $ayahId's word at x=${word.bounds.left}..${word.bounds.right} is not covered at ${uncovered.size} columns")
                    .that(uncovered).isEmpty()
            }
            val left = mine.minOf { it.bounds.left } - tolerancePx
            val right = mine.maxOf { it.bounds.right } + tolerancePx
            val stray = marked.filter { it < left || it > right }
            assertWithMessage("row $row highlights x=${stray.minOrNull()}..${stray.maxOrNull()} outside verse $ayahId's words ($left..$right)")
                .that(stray).isEmpty()
        }
        assertThat(rowsWithVerse).isAtLeast(1)
    }

    @Test
    fun `page 1, verse 7 selected - every word is covered and nothing else is`() =
        assertCoversExactlyTheVerse(indoPak16Page1, ayahId = 7, playing = false)

    @Test
    fun `page 1, verse 7 playing - every word is covered and nothing else is`() =
        assertCoversExactlyTheVerse(indoPak16Page1, ayahId = 7, playing = true)

    @Test
    fun `page 3, verse 2-7 over three rows - every word is covered and nothing else is`() {
        // Ayah 14 (2:7) starts with one word at the end of row 2, then fills rows 3 and 4.
        val rows = indoPak16Page3.filter { line -> line.words.any { it.ayahId == 14 } }
        assertThat(rows).hasSize(3)
        assertThat(rows.first().words.count { it.ayahId == 14 }).isEqualTo(1)
        assertCoversExactlyTheVerse(indoPak16Page3, ayahId = 14, playing = false)
    }
}
